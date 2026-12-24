package com.craftflowtechnologies.meetingmind.feature.prayer

import androidx.compose.foundation.horizontalScroll
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.craftflowtechnologies.meetingmind.ai.voice.PreacherStyle
import com.craftflowtechnologies.meetingmind.ai.voice.VoiceGender
import com.craftflowtechnologies.meetingmind.core.prayer.PrayMode
import com.craftflowtechnologies.meetingmind.core.prayer.PraySetup
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerStyle
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayData
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayLantern
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayLevels
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayLight
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayPlace
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayTurns
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldView
import com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite
import com.craftflowtechnologies.meetingmind.ui.theme.PrayRoomColors
import kotlinx.coroutines.launch

/* Pray with me as a place (design/faith-world-v2): the same choices and controls, over the prayer clearing. */

private val Night = PrayRoomColors.Dusk
private val Gold = PrayRoomColors.Gold

internal fun prayPlace(style: PrayerStyle) = when (style) {
    PrayerStyle.CONVERSATIONAL -> PrayPlace.FIRE
    PrayerStyle.ACTS -> PrayPlace.ACTS
    PrayerStyle.PSALMS -> PrayPlace.PSALMS
    PrayerStyle.LITURGICAL -> PrayPlace.LITURGICAL
    PrayerStyle.QUIET -> PrayPlace.QUIET
}

internal fun prayTurns(mode: PrayMode) = when (mode) {
    PrayMode.FOR_ME -> PrayTurns.FOR_ME
    PrayMode.TAKE_TURNS -> PrayTurns.TAKE_TURNS
    PrayMode.ONE_AT_A_TIME -> PrayTurns.ONE_AT_A_TIME
    PrayMode.LISTEN -> PrayTurns.LISTEN
    else -> PrayTurns.TOGETHER
}

/** The clearing. Levels are read by the scene each frame, so talking doesn't rebuild it. */
@Composable
internal fun PrayClearing(data: PrayData, levels: PrayLevels, cardShare: Float, modifier: Modifier = Modifier, onTap: (WorldTap) -> Unit) {
    val scene = remember(data) { PrayScene(data, levels) }
    WorldView(scene, modifier, cardShare = cardShare, onTap = onTap)
}

private enum class PrayTab(val label: String) { HOW("How"), WHERE("Where"), BRING("Bring"), VOICE("Voice") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayWorldSetup(ui: PrayUi, startMode: PrayMode?, onNavigateBack: () -> Unit, onOpenSettings: () -> Unit, onShortWays: () -> Unit = {}, onGarden: () -> Unit = {}, onReminders: () -> Unit = {}, onStart: (PraySetup, String) -> Unit) {
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(startMode ?: PrayMode.TOGETHER) }
    var style by rememberSaveable { mutableStateOf(PrayerStyle.CONVERSATIONAL) }
    var about by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf(listOf<String>()) }
    var withDevotional by rememberSaveable { mutableStateOf(false) }
    var voiceStyle by rememberSaveable { mutableStateOf(PreacherStyle.GENTLE_FRIEND) }
    var gender by rememberSaveable { mutableStateOf(VoiceGender.FEMALE) }
    var tab by rememberSaveable { mutableStateOf(PrayTab.HOW) }
    val levels = remember { PrayLevels() }

    fun begin() {
        val setup = PraySetup(
            mode = mode, style = style, about = about,
            requests = ui.requests.filter { it.first in chosen }.map { it.second },
            devotional = if (withDevotional) listOfNotNull(ui.devotional, ui.devotionalPrayer?.let { "Its prayer: $it" }).joinToString("\n").ifBlank { null } else null,
            worship = null,
            persona = voiceStyle.style
        )
        onStart(setup, if (gender == VoiceGender.MALE) voiceStyle.male else voiceStyle.female)
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) begin() }
    fun start() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin()
        else mic.launch(Manifest.permission.RECORD_AUDIO)
    }
    fun toggle(id: String) { chosen = if (id in chosen) chosen - id else chosen + id }

    // Lanterns already brought come first, so what was chosen is always in the clearing.
    val data = PrayData(
        place = prayPlace(style), turns = prayTurns(mode),
        lanterns = ui.requests.sortedByDescending { it.first in chosen }.take(4).map { PrayLantern(it.first, it.second, it.first in chosen) },
        devotional = if (ui.devotional != null) withDevotional else null,
        heart = about
    )
    // A short phone keeps more of the clearing in view.
    val body = (LocalConfiguration.current.screenHeightDp * .26f).coerceIn(150f, 216f)
    var height by remember { mutableIntStateOf(1) }
    var sheet by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().background(Night).onSizeChanged { height = maxOf(1, it.height) }.testTag("pray_setup")) {
        PrayClearing(data, levels, sheet.toFloat() / height, Modifier.fillMaxSize()) { tap ->
            when (tap.kind) {
                WorldTap.Kind.LANTERN -> { toggle(tap.id); tab = PrayTab.BRING }
                WorldTap.Kind.BOOK -> { withDevotional = !withDevotional; tab = PrayTab.BRING }
                WorldTap.Kind.PAGE -> tab = PrayTab.BRING
                WorldTap.Kind.ORB -> tab = PrayTab.VOICE
                else -> Unit
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Night.copy(alpha = 0.85f), Color.Transparent))).statusBarsPadding().padding(start = 6.dp, end = 6.dp, bottom = 16.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = FixedWhite) }
            Column(Modifier.weight(1f).padding(top = 6.dp)) {
                Text("Pray with me", fontSize = 24.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, color = FixedWhite)
                Text("Out loud, at your pace, in the way you pray.", fontSize = 12.sp, color = FixedWhite.copy(alpha = 0.75f))
            }
            com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH, tint = FixedWhite)
        }
        Column(Modifier.align(Alignment.BottomCenter).onSizeChanged { sheet = it.height }.navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (ui.available == false) {
                Surface(shape = RoundedCornerShape(20.dp), color = PrayRoomColors.Sheet, modifier = Modifier.padding(bottom = 8.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Live prayer isn't set up on this build", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = FixedWhite)
                        Text("This build has no connection to MeetingMind's AI service. You can add your own Gemini key in Settings.", fontSize = 13.sp, lineHeight = 18.sp, color = FixedWhite.copy(alpha = 0.7f))
                        Text("Open Settings", color = Gold, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onOpenSettings).padding(vertical = 10.dp))
                    }
                }
            }
            Row(Modifier.padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DarkChip("Ten short ways", false, onShortWays)
                DarkChip("Prayers you’ve prayed", false, onGarden)
                DarkChip("Reminders", false, onReminders)
            }
            Surface(shape = RoundedCornerShape(24.dp), color = PrayRoomColors.Sheet) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PrayTab.entries.forEach { t ->
                            val on = t == tab
                            val count = if (t == PrayTab.BRING) chosen.size + (if (withDevotional) 1 else 0) else 0
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (on) Gold else Color.Transparent)
                                    .clickable(role = Role.Tab) { tab = t }.semantics { selected = on }.heightIn(min = 40.dp).testTag("pray_tab_${t.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) { Text(if (count > 0) "${t.label} · $count" else t.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Night else FixedWhite.copy(alpha = 0.7f)) }
                        }
                    }
                    Column(Modifier.fillMaxWidth().height(body.dp).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 12.dp)) {
                        when (tab) {
                            PrayTab.HOW -> {
                                Label("How would you like to pray?")
                                PrayMode.prayerModes.forEach { m -> ModeRow(m, mode == m) { mode = m } }
                            }
                            PrayTab.WHERE -> {
                                Label("Style")
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrayerStyle.entries.forEach { s -> DarkChip(s.label, style == s) { style = s } }
                                }
                                Text("Each way of praying has its own place.", fontSize = 13.sp, color = FixedWhite.copy(alpha = 0.6f), modifier = Modifier.padding(top = 12.dp))
                            }
                            PrayTab.BRING -> {
                                if (ui.requests.isNotEmpty()) {
                                    Label("From your prayer list")
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ui.requests.take(12).forEach { (id, title) -> DarkChip(title, id in chosen) { toggle(id) } }
                                    }
                                }
                                if (ui.devotional != null) {
                                    Spacer(Modifier.height(10.dp))
                                    DarkChip("Pray from today's devotional", withDevotional) { withDevotional = !withDevotional }
                                }
                                Label("What's on your heart? (optional)")
                                OutlinedTextField(
                                    value = about, onValueChange = { about = it.take(800) }, minLines = 2,
                                    placeholder = { Text("e.g. My mum's surgery on Friday", color = FixedWhite.copy(alpha = 0.4f)) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FixedWhite, unfocusedTextColor = FixedWhite, focusedBorderColor = Gold, unfocusedBorderColor = FixedWhite.copy(alpha = 0.25f), cursorColor = Gold),
                                    modifier = Modifier.fillMaxWidth().testTag("pray_about")
                                )
                            }
                            PrayTab.VOICE -> {
                                PreacherStyle.entries.groupBy { it.tradition }.forEach { (tradition, styles) ->
                                    Text(tradition, fontSize = 12.sp, color = FixedWhite.copy(alpha = 0.5f), modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        styles.forEach { s -> DarkChip(s.label, voiceStyle == s) { voiceStyle = s } }
                                    }
                                }
                                Text(voiceStyle.line, fontSize = 13.sp, color = Gold.copy(alpha = 0.85f), fontStyle = FontStyle.Italic, modifier = Modifier.padding(top = 8.dp))
                                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VoiceGender.entries.forEach { g -> DarkChip(g.label, gender == g) { gender = g } }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            HoldToBegin(enabled = ui.available == true, onBegin = ::start)
            Text(
                "Your voice is sent to Gemini only during this conversation. Nothing is kept unless you save it at the end.",
                fontSize = 11.sp, lineHeight = 15.sp, color = FixedWhite.copy(alpha = 0.75f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 8.dp, end = 8.dp)
            )
        }
    }
}

/** Press and hold to light the way in. A screen reader's double tap begins at once. */
@Composable
private fun HoldToBegin(enabled: Boolean, onBegin: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val begin by rememberUpdatedState(onBegin)
    Box(
        Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(50)).background(if (enabled) Gold else PrayRoomColors.Unlit)
            .drawBehind { drawRect(PrayRoomColors.Kindle, size = Size(size.width * progress.value, size.height)) }
            .pointerInput(enabled) {
                if (enabled) detectTapGestures(onPress = {
                    val hold = scope.launch { progress.animateTo(1f, tween(900, easing = LinearEasing)); begin() }
                    tryAwaitRelease()
                    hold.cancel()
                    scope.launch { progress.snapTo(0f) }
                })
            }
            .semantics {
                role = Role.Button
                if (enabled) onClick("Begin praying") { begin(); true }
            }
            .testTag("pray_begin"),
        contentAlignment = Alignment.Center
    ) { Text("Hold to begin praying", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) Night else FixedWhite.copy(alpha = 0.5f)) }
}
