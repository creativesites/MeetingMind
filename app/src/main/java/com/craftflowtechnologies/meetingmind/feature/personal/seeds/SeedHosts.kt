package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.feature.personal.GardenRequests
import com.craftflowtechnologies.meetingmind.feature.personal.PlantSource
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalClipPlayer
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVoiceRecorder
import com.craftflowtechnologies.meetingmind.feature.personal.journal.PageMedia
import com.craftflowtechnologies.meetingmind.feature.personal.journal.PageMediaKind
import com.craftflowtechnologies.meetingmind.feature.personal.journal.VoiceRecUi
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/** A short voice note for a seed: asks for the microphone, records to a scratch file, keeps or drops it. */
private class SeedVoice(private val recorder: JournalVoiceRecorder, private val scratch: () -> File) {
    var ui by mutableStateOf(VoiceRecUi())
    var file: File? = null

    fun start() {
        val f = scratch()
        file = f
        ui = if (recorder.start(f)) VoiceRecUi(recording = true) else { f.delete(); VoiceRecUi(denied = true) }
    }

    /** The kept file and its length, or null. */
    fun stop(keep: Boolean): Pair<File, Long>? {
        val f = file
        file = null
        if (!ui.recording) { ui = VoiceRecUi(); return null }
        val ms = if (keep) recorder.stop() else { recorder.cancel(); null }
        ui = VoiceRecUi()
        if (f == null || ms == null) { f?.delete(); return null }
        return f to ms
    }
}

@Composable
private fun rememberSeedVoice(vm: SeedViewModel, onKept: (File, Long) -> Unit): Pair<SeedVoice, () -> Unit> {
    val context = LocalContext.current
    val voice = remember { SeedVoice(JournalVoiceRecorder(context), vm::scratchVoice) }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voice.start() else voice.ui = VoiceRecUi(denied = true)
    }
    LaunchedEffect(voice.ui.recording) {
        val started = System.currentTimeMillis()
        while (voice.ui.recording) {
            voice.ui = voice.ui.copy(elapsedMs = System.currentTimeMillis() - started)
            if (voice.ui.elapsedMs >= JournalVoiceRecorder.MAX_VOICE_MS) { voice.stop(true)?.let { (f, ms) -> onKept(f, ms) }; break }
            delay(250)
        }
    }
    DisposableEffect(Unit) { onDispose { voice.stop(false) } }
    val begin = {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) voice.start() else mic.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    return voice to begin
}

/** Plant a seed, for the nav graph. Opens the seed's card once planted. */
@Composable
fun PlantSeedHost(onBack: () -> Unit, onPlanted: (String) -> Unit, vm: SeedViewModel = viewModel(), startVoice: Boolean = false) {
    val seeds by vm.seeds.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var photo by remember { mutableStateOf<Uri?>(null) }
    var kept by remember { mutableStateOf<Pair<File, Long>?>(null) }
    var planting by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) photo = uri }
    val (voice, beginVoice) = rememberSeedVoice(vm) { f, ms -> kept?.first?.delete(); kept = f to ms }
    // Came from "Say a seed": start listening once, not again after rotation or coming back.
    var listened by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startVoice) { if (startVoice && !listened) { listened = true; beginVoice() } }
    val autoWrite by vm.autoWrite.collectAsState()
    PlantSeedScreen(
        autoWrite = autoWrite,
        onAutoWrite = vm::setAutoWrite,
        knownTags = vm.knownTags(seeds.orEmpty()),
        photo = photo,
        voice = voice.ui,
        voiceKept = kept?.second,
        dark = MM.colors.isDark,
        onBack = { kept?.first?.delete(); onBack() },
        onPhoto = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onClearPhoto = { photo = null },
        onVoice = { if (!voice.ui.recording) beginVoice() },
        onStopVoice = { keep -> voice.stop(keep)?.let { (f, ms) -> kept?.first?.delete(); kept = f to ms } },
        onClearVoice = { kept?.first?.delete(); kept = null },
        onPlant = { form ->
            if (planting) return@PlantSeedScreen
            planting = true
            scope.launch {
                val id = runCatching { vm.plant(form.copy(photo = photo, voice = kept?.first)) }.getOrNull()
                planting = false
                if (id != null) onPlanted(id)
            }
        }
    )
}

/** A seed, opened, for the nav graph. */
@Composable
fun SeedCardHost(noteId: String, onBack: () -> Unit, onOpenNote: (String) -> Unit, onGrow: () -> Unit, vm: SeedViewModel = viewModel()) {
    val seeds by vm.seeds.collectAsStateWithLifecycle()
    val seed = seeds?.firstOrNull { it.id == noteId }
    val writing by vm.writing.collectAsState()
    val player = remember { JournalClipPlayer() }
    val clip by player.state.collectAsState()
    LaunchedEffect(clip.playing) { while (clip.playing != null) { player.tick(); delay(250) } }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && seed != null) vm.water(seed, null, uri, null)
    }
    val (voice, beginVoice) = rememberSeedVoice(vm) { f, _ -> seed?.let { vm.water(it, null, null, f) } }
    if (seeds == null) return
    if (seed == null) { SeedGone(MM.colors.isDark, onBack); return }
    SeedCardScreen(
        writing = writing,
        onWriteOut = { path, ms -> vm.writeOut(seed.id, path, ms) },
        onEditWords = { path, text -> vm.editWords(seed.id, path, text) },
        seed = seed,
        dark = MM.colors.isDark,
        voice = voice.ui,
        playing = clip.playing,
        onBack = onBack,
        onWater = { vm.water(seed, it, null, null) },
        onWaterPhoto = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onWaterVoice = { if (!voice.ui.recording) beginVoice() },
        onStopVoice = { keep -> voice.stop(keep)?.let { (f, _) -> vm.water(seed, null, null, f) } },
        onPlay = { path -> player.toggle(PageMedia(path, PageMediaKind.VOICE, path)) },
        onGrow = {
            GardenRequests.plantFrom.value = PlantSource(seed.id, seed.title)
            onGrow()
        },
        onTask = { vm.makeTask(seed.id) },
        onLetGo = { vm.letGo(seed.id); onBack() },
        onOpenNote = { onOpenNote(seed.id) }
    )
}
