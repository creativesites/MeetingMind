package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.RecordingContext
import com.craftflowtechnologies.meetingmind.core.audio.RecordingState
import com.craftflowtechnologies.meetingmind.feature.recording.RecordingViewModel
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

/** Where a spoken page is: ready to listen, listening, being written, or written and waiting to be kept. */
enum class SpeakStage { READY, LISTENING, WRITING, DONE, FAILED }

/** The four things Zuri does while writing, ticked off as the processing moves on. */
val SpeakSteps = listOf("Listening back", "Tidying your words", "Finding the day in it", "Writing your page")

/** How far the writing has got (0 to 4 steps done) from the processing's percent. */
fun speakStepsDone(percent: Int, finished: Boolean): Int = when {
    finished -> 4
    percent >= 96 -> 3
    percent >= 70 -> 2
    percent >= 25 -> 1
    else -> 0
}

/** What to tell the person when the microphone can't be used: refused, or it would not start. Null: nothing to say. */
fun speakMicNotice(refused: Boolean, startFailed: Boolean): String? = when {
    refused -> "Zuri needs the microphone to hear you. Allow it for MeetingMind in Settings, under Permissions, then come back."
    startFailed -> "The microphone didn't start. If another app is using it (a call or a voice recorder), close that and try again."
    else -> null
}

/**
 * Speak a page: the person talks, Zuri listens, then writes the page from the recording (in the
 * processing worker, so leaving the screen loses nothing), and the person circles a mood and keeps it.
 */
@Composable
fun JournalSpeakHost(
    prompt: String?,
    recorder: RecordingViewModel,
    journal: JournalViewModel,
    onClose: () -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenSetup: () -> Unit
) {
    val context = LocalContext.current
    val db = remember { MeetMindDatabase.getInstance(context) }
    val prefs by recorder.preferencesState.collectAsState()
    val recState by recorder.state.collectAsState()
    val amplitude by recorder.amplitude.collectAsState()
    val durationMs by recorder.durationMs.collectAsState()
    val helpers by journal.helpers.collectAsStateWithLifecycle()
    val state by journal.state.collectAsStateWithLifecycle()
    var meetingId by rememberSaveable { mutableStateOf<String?>(null) }
    var started by rememberSaveable { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    val waves = remember { mutableStateListOf<Float>() }
    var hasMic by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    // No question is put to them unless they came with one: the page is theirs to start.
    val question = prompt ?: "Say what’s on your mind."
    val title = prompt ?: remember { JournalDates.title(LocalDate.now()) }

    fun start() {
        started = true
        recorder.startRecording(
            title,
            RecordingContext(recordingType = RecordingType.JOURNAL, speakerCountPreference = 1, title = title, language = prefs.selectedLanguage)
        )
    }
    var micRefused by rememberSaveable { mutableStateOf(false) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMic = granted; micRefused = !granted
        if (granted) start()
    }
    // Coming back from Settings with the microphone allowed clears the note.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMic) micRefused = false
        onPauseOrDispose { }
    }
    LaunchedEffect(amplitude, recState) { if (recState == RecordingState.RECORDING) { waves += amplitude.coerceIn(0f, 1f); if (waves.size > 48) waves.removeAt(0) } }

    val job by remember(meetingId) { meetingId?.let { db.processingJobDao().getJobForMeeting(it) } ?: flowOf(null) }.collectAsState(initial = null)
    val entry = meetingId?.let { id -> state.entries.firstOrNull { it.audio?.meetingId == id } }
    val written = entry != null && !entry.writing && entry.paragraphs.isNotEmpty()
    val stage = when {
        failed != null || job?.isFailed == true -> SpeakStage.FAILED
        job?.isCompleted == true && entry != null && entry.paragraphs.isEmpty() && entry.audio?.processing != true -> SpeakStage.FAILED
        meetingId != null && written -> SpeakStage.DONE
        meetingId != null -> SpeakStage.WRITING
        started && (recState == RecordingState.RECORDING || recState == RecordingState.PAUSED) -> SpeakStage.LISTENING
        else -> SpeakStage.READY
    }
    val recording = recState == RecordingState.RECORDING || recState == RecordingState.PAUSED
    BackHandler { if (recording && durationMs >= 2_000) confirmLeave = true else { if (recording) recorder.discardRecording(); onClose() } }

    val remarkContext = androidx.compose.ui.platform.LocalContext.current
    val teaTable: com.craftflowtechnologies.meetingmind.feature.personal.tea.TeaViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    JournalSpeakContent(
        stage = stage,
        prompt = question,
        durationMs = durationMs,
        paused = recState == RecordingState.PAUSED,
        waves = waves.toList(),
        stepsDone = speakStepsDone(job?.progressPercent ?: 0, job?.isCompleted == true || written),
        entry = entry,
        phoneOnly = helpers?.phoneOnly == true,
        failure = failed ?: job?.errorMessage,
        micNotice = speakMicNotice(micRefused, started && meetingId == null && recState == RecordingState.FAILED),
        onOpenAppSettings = {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        },
        animate = rememberSystemAnimationScale() > 0f,
        dark = MM.colors.isDark,
        onStart = { if (hasMic) start() else askMic.launch(Manifest.permission.RECORD_AUDIO) },
        onPause = { if (recState == RecordingState.RECORDING) recorder.pauseRecording() else recorder.resumeRecording() },
        onDone = {
            recorder.finishRecording(
                onComplete = { id, path, ms ->
                    meetingId = id
                    journal.startWriting(id, path, ms) { error -> failed = error }
                },
                onDiscardedOrEmpty = { onClose() }
            )
        },
        onClose = { if (recording && durationMs >= 2_000) confirmLeave = true else { if (recording) recorder.discardRecording(); onClose() } },
        onMood = { m -> entry?.let { journal.setMood(it.id, m) } },
        onEdit = { text -> entry?.let { journal.editPage(it.id, text) } },
        onKeep = { m ->
            entry?.let {
                journal.keepSpoken(it.id, m)
                noteRemark(remarkContext, it.id, it.paragraphs.joinToString("\n"), m ?: it.mood, journal.state.value.entries)
                if (teaTable.reads == com.craftflowtechnologies.meetingmind.feature.personal.tea.TeaReads.JOURNAL) teaTable.stock(
                    com.craftflowtechnologies.meetingmind.feature.personal.tea.teaMaterial(
                        journal.state.value.entries, JournalLock.hidesJournal.value, teaTable.reads, emptyList()
                    )
                )
                onOpenPage(it.id)
            }
        },
        onOpenSetup = onOpenSetup
    )
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave without keeping this?") },
            text = { Text("What you've said so far will be thrown away.") },
            confirmButton = { TextButton(onClick = { confirmLeave = false; recorder.discardRecording(); onClose() }, modifier = Modifier.testTag("journal_speak_discard")) { Text("Throw it away") } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Keep talking") } }
        )
    }
}

/** The Speak screen as drawn, for every stage. Stateless, so each stage is screenshot-tested. */
@Composable
fun JournalSpeakContent(
    stage: SpeakStage,
    prompt: String,
    durationMs: Long,
    paused: Boolean,
    waves: List<Float>,
    stepsDone: Int,
    entry: JournalEntry?,
    phoneOnly: Boolean,
    failure: String?,
    animate: Boolean,
    dark: Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onDone: () -> Unit,
    onClose: () -> Unit,
    onMood: (JournalMood?) -> Unit,
    onEdit: (String) -> Unit,
    onKeep: (JournalMood?) -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
    micNotice: String? = null,
    onOpenAppSettings: () -> Unit = {}
) {
    val c = JournalColors.ui(dark)
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_speak_${stage.name.lowercase()}")) {
        JournalTopBar(if (stage == SpeakStage.DONE) "Your page" else "Speak a page", c, onClose)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (stage) {
                SpeakStage.READY, SpeakStage.LISTENING -> {
                    Listening(stage, prompt, durationMs, paused, waves, phoneOnly, animate, c, onStart, onPause, onDone)
                    if (stage == SpeakStage.READY && micNotice != null) {
                        Text(micNotice, color = c.ink, fontFamily = InterFamily, fontSize = 15.sp, lineHeight = 22.sp,
                            modifier = Modifier.testTag("journal_speak_mic_notice").semantics { liveRegion = LiveRegionMode.Polite })
                        JournalPill("Open settings", c, "journal_speak_open_settings", PillKind.QUIET, onClick = onOpenAppSettings)
                    }
                }
                SpeakStage.WRITING -> Writing(stepsDone, phoneOnly, animate, c)
                SpeakStage.DONE -> entry?.let { Done(it, c, onMood, onEdit, onKeep) }
                SpeakStage.FAILED -> Failed(failure, c, onOpenSetup)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Listening(
    stage: SpeakStage, prompt: String, durationMs: Long, paused: Boolean, waves: List<Float>, phoneOnly: Boolean, animate: Boolean,
    c: JournalUi, onStart: () -> Unit, onPause: () -> Unit, onDone: () -> Unit
) {
    val listening = stage == SpeakStage.LISTENING
    Text(prompt, color = if (c.isDark) c.inkSoft else JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 30.sp, lineHeight = 33.sp, modifier = Modifier.padding(top = 8.dp))
    Text(
        if (listening) "Take your time. Say it however it comes; Zuri will tidy it into a page." else "Tap the microphone and talk. Zuri writes it up as a page in your journal.",
        color = c.inkSoft, fontFamily = InterFamily, fontSize = 15.sp, lineHeight = 22.sp
    )
    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
        val pulse = if (animate && listening && !paused) {
            rememberInfiniteTransition(label = "rings").animateFloat(1f, 1.18f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "ring").value
        } else 1f
        if (listening) Box(Modifier.size(200.dp).scale(pulse).clip(CircleShape).background(c.accentSoft))
        Box(
            Modifier.size(132.dp).clip(CircleShape).background(if (listening) c.accent else c.gold)
                .clickable(enabled = !listening, role = Role.Button, onClickLabel = "Start speaking", onClick = onStart)
                .testTag("journal_speak_start"),
            contentAlignment = Alignment.Center
        ) {
            if (listening) {
                Text(JournalViewModel.clock(durationMs), color = c.onAccent, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 28.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = if (paused) "Paused" else "Listening" })
            } else Icon(Icons.Outlined.Mic, contentDescription = null, tint = c.onGold, modifier = Modifier.size(52.dp))
        }
    }
    if (listening) {
        Canvas(Modifier.fillMaxWidth().height(56.dp)) {
            val n = 48; val step = size.width / n; val mid = size.height / 2
            waves.takeLast(n).forEachIndexed { i, a ->
                val h = (0.12f + a * 0.88f) * size.height / 2
                drawLine(c.accent, Offset(i * step + step / 2, mid - h), Offset(i * step + step / 2, mid + h), step * 0.5f, StrokeCap.Round)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            JournalPill(if (paused) "Go on" else "Pause", c, "journal_speak_pause", PillKind.QUIET, if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, onClick = onPause)
            JournalPill("Done, write my page", c, "journal_speak_done", PillKind.GOLD, Icons.Outlined.Check, enabled = durationMs >= 1_000, onClick = onDone)
        }
    }
    PrivacyLine(phoneOnly, c)
}

@Composable
private fun PrivacyLine(phoneOnly: Boolean, c: JournalUi) {
    Text(
        if (phoneOnly) "Private: Zuri writes your page on this phone. Nothing leaves it."
        else "Private: your page is written the same way as your notes. Only you can read it.",
        color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.5.sp, lineHeight = 18.sp
    )
}

@Composable
private fun Writing(stepsDone: Int, phoneOnly: Boolean, animate: Boolean, c: JournalUi) {
    Text("Zuri is writing your page", color = c.ink, fontFamily = FrauncesFamily, fontSize = 26.sp, modifier = Modifier.padding(top = 12.dp))
    Text("You can leave; the page will be waiting in your journal.", color = c.inkSoft, fontFamily = InterFamily, fontSize = 15.sp)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(16.dp).testTag("journal_speak_steps"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SpeakSteps.forEachIndexed { i, label ->
            val done = i < stepsDone
            val now = i == stepsDone
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(if (done) c.accent else c.chip), contentAlignment = Alignment.Center) {
                    when {
                        done -> Icon(Icons.Outlined.Check, contentDescription = "Done", tint = c.onAccent, modifier = Modifier.size(16.dp))
                        now && animate -> CircularProgressIndicator(Modifier.size(16.dp), color = c.accent, strokeWidth = 2.dp)
                    }
                }
                Text(label, color = if (done || now) c.ink else c.inkSoft, fontFamily = InterFamily, fontSize = 15.sp, fontWeight = if (now) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
    PrivacyLine(phoneOnly, c)
}

@Composable
private fun Done(entry: JournalEntry, c: JournalUi, onMood: (JournalMood?) -> Unit, onEdit: (String) -> Unit, onKeep: (JournalMood?) -> Unit) {
    var mood by rememberSaveable(entry.id) { mutableStateOf(entry.mood ?: entry.suggestedMood) }
    var editing by rememberSaveable(entry.id) { mutableStateOf(false) }
    var text by rememberSaveable(entry.id) { mutableStateOf(entry.text) }
    val ink = remember(entry.id) { Animatable(0f) }
    LaunchedEffect(entry.id) { ink.animateTo(1f, tween(900)) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.paper).padding(18.dp).alpha(0.35f + 0.65f * ink.value), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(entry.date.format(DayLong), color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.5.sp)
        Text(entry.title, color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 22.sp, modifier = Modifier.testTag("journal_done_title"))
        if (editing) {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp).testTag("journal_done_editor"),
                textStyle = MM.type.body.copy(color = c.paperInk),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.paperRule)
            )
        } else entry.paragraphs.forEach { p ->
            Text(p, color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 17.sp, lineHeight = 26.sp)
        }
        if (!entry.byZuri) Text("Kept as you said it, lightly tidied.", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp)
    }
    JournalLabel("How did today feel?", c)
    MoodChips(mood, entry.suggestedMood, c, "journal_done_mood") { mood = it; onMood(it) }
    entry.day?.takeUnless { it.isEmpty }?.let { d ->
        JournalLabel("The day, drawn out", c)
        if (d.grateful.isNotEmpty()) MomentLine("Grateful", d.grateful, c)
        if (d.onMind.isNotEmpty()) MomentLine("On your mind", d.onMind, c)
        if (d.people.isNotEmpty()) MomentLine("People", d.people, c)
        if (d.todos.isNotEmpty()) MomentLine("To do", d.todos, c)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (editing) JournalPill("Save the words", c, "journal_done_save", PillKind.QUIET, Icons.Outlined.Check) { onEdit(text); editing = false }
        else JournalPill("Edit", c, "journal_done_edit", PillKind.QUIET, Icons.Outlined.Edit) { text = entry.text; editing = true }
        JournalPill("Keep this page", c, "journal_done_keep", PillKind.GOLD) {
            if (editing) { onEdit(text); editing = false }
            onKeep(mood)
        }
    }
}

@Composable
internal fun MomentLine(label: String, items: List<String>, c: JournalUi) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = c.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        ChipRow(items, c)
    }
}

@Composable
private fun Failed(message: String?, c: JournalUi, onOpenSetup: () -> Unit) {
    Text("The page couldn't be written", color = c.ink, fontFamily = FrauncesFamily, fontSize = 24.sp, modifier = Modifier.padding(top = 12.dp))
    Text(
        (message?.takeIf { it.isNotBlank() } ?: "Something went wrong while listening back.") + " Your recording is kept in your journal; you can try again from there.",
        color = c.inkSoft, fontFamily = InterFamily, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Start
    )
    JournalPill("Open Setup", c, "journal_speak_setup", PillKind.QUIET, onClick = onOpenSetup)
}
