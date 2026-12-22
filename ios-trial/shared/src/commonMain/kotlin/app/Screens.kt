package trial.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiLog
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import com.craftflowtechnologies.meetingmind.core.ui.mm.InsetPanel
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenScene
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Plant
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.feature.personal.garden.rememberGardenTime
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPhase
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.craftflowtechnologies.meetingmind.ui.theme.ThemeMode
import com.craftflowtechnologies.meetingmind.ui.theme.isDark
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import kotlinx.coroutines.delay

/** The whole trial app. [openFirst] is a recording to show straight away. */
@Composable
fun TrialApp(trial: Trial, openFirst: String? = null) {
    val dark = ThemeMode.SYSTEM.isDark()
    var open by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(openFirst) { if (openFirst != null) open = openFirst }
    val meetings by trial.meetings.collectAsState(emptyList())
    MeetMindTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(MM.colors.background)) {
            val meeting = meetings.find { it.id == open }
            if (meeting == null) HomeScreen(trial, meetings, dark, onOpen = { open = it })
            else TranscriptScreen(trial, meeting, onBack = { open = null })
        }
    }
}

@Composable
private fun HomeScreen(trial: Trial, meetings: List<MeetingEntity>, dark: Boolean, onOpen: (String) -> Unit) {
    val activity by trial.activity.collectAsState()
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(bottom = insets.calculateBottomPadding() + MM.space.xl)
    ) {
        item("garden") { Garden(dark, topInset = insets.calculateTopPadding()) }
        item("record") { RecordCard(trial, activity, Modifier.padding(MM.space.l)) }
        activity.problem?.let { problem ->
            item("problem") {
                InsetPanel(Modifier.padding(horizontal = MM.space.l)) {
                    Text(problem, style = MM.type.body, color = MM.colors.danger)
                    TextAction("OK", onClick = trial::clearProblem)
                }
            }
        }
        item("heading") { SectionHeader("Recordings", Modifier.padding(horizontal = MM.space.l), count = meetings.size) }
        if (meetings.isEmpty()) item("empty") {
            Text(
                "Nothing here yet. Record something short first, then try an hour with the screen locked.",
                Modifier.padding(horizontal = MM.space.l), style = MM.type.secondary, color = MM.colors.inkSecondary
            )
        }
        items(meetings, key = { it.id }) { meeting ->
            RecordingCard(trial, meeting, activity, onOpen, Modifier.padding(horizontal = MM.space.l, vertical = MM.space.xs))
        }
        item("plan") { PlanField(Modifier.padding(horizontal = MM.space.l, vertical = MM.space.xl)) }
        item("log") { ServiceLog(Modifier.padding(horizontal = MM.space.l)) }
    }
}

private val PLANTS = listOf(
    PlantLook(leaves = 2), PlantLook(leaves = 4, bloom = true), PlantLook(leaves = 3, bud = true, glowing = true), PlantLook(leaves = 1)
)

/** The Personal garden from the Android app, drawn by the same code, at the hour on the phone's clock. */
@Composable
private fun Garden(dark: Boolean, topInset: androidx.compose.ui.unit.Dp) {
    val phase = when (hourNow()) {
        in 5..7 -> GardenPhase.DAWN
        in 8..16 -> GardenPhase.DAY
        in 17..19 -> GardenPhase.DUSK
        else -> GardenPhase.NIGHT
    }
    val palette = GardenColors.palette(phase, dark)
    val life = GardenColors.life(phase, dark)
    val animate = rememberSystemAnimationScale() > 0f
    val time = rememberGardenTime(animate)
    Box(Modifier.fillMaxWidth().height(480.dp)) {
        GardenScene(palette, fireflies = 6, animate = animate, life = life, time = time, modifier = Modifier.fillMaxSize())
        Column(Modifier.padding(start = 20.dp, top = topInset + 12.dp, end = 20.dp)) {
            Text("MeetingMind", style = MM.type.display, color = palette.ink)
            Text("iPhone trial", style = MM.type.secondary, color = palette.inkSoft)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 26.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom
        ) {
            PLANTS.forEachIndexed { i, look ->
                Plant(
                    look, animate = animate, swayOffset = i, time = time, windX = 0.1f + 0.8f * i / (PLANTS.size - 1),
                    petals = life.petals, dew = life.dew,
                    modifier = Modifier.width(76.dp).height((76f * look.boardHeight / 96f).dp)
                )
            }
        }
    }
}

@Composable
private fun RecordCard(trial: Trial, activity: Activity, modifier: Modifier) {
    val recording = activity.recordingId != null
    var elapsed by remember { mutableLongStateOf(0L) }
    var level by remember { mutableFloatStateOf(0f) }
    var interrupted by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(activity.recordingId) {
        elapsed = 0; level = 0f; interrupted = false; failure = null
        while (recording) {
            elapsed = trial.recordedMs()
            level = trial.level()
            interrupted = trial.isInterrupted()
            failure = trial.recorderFailure()
            delay(100)
        }
    }
    MMCard(modifier.fillMaxWidth()) {
        if (!recording) {
            Text("Record", style = MM.type.heading, color = MM.colors.ink)
            Text(
                "It keeps going with the screen locked or in another app.",
                Modifier.padding(top = MM.space.xs, bottom = MM.space.l), style = MM.type.secondary, color = MM.colors.inkSecondary
            )
            PrimaryButton("Start recording", onClick = trial::startRecording, modifier = Modifier.fillMaxWidth())
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val size by animateFloatAsState(1f + level * 0.8f)
                Box(
                    Modifier.size(14.dp).graphicsLayer { scaleX = size; scaleY = size }.clip(CircleShape)
                        .background(if (interrupted || failure != null) MM.colors.warning else MM.colors.recording)
                )
                Spacer(Modifier.width(MM.space.m))
                Text(clock(elapsed), style = MM.type.display, color = MM.colors.ink)
            }
            Text(
                failure ?: if (interrupted) "Paused: a call or another app is using the microphone. It carries on by itself afterwards."
                else "Recording. You can lock the phone.",
                Modifier.padding(top = MM.space.xs, bottom = MM.space.l), style = MM.type.secondary, color = MM.colors.inkSecondary
            )
            SecondaryButton("Stop and save", onClick = trial::stopRecording, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RecordingCard(trial: Trial, meeting: MeetingEntity, activity: Activity, onOpen: (String) -> Unit, modifier: Modifier) {
    val ready = meeting.status == MeetingStatus.READY.name
    val busy = activity.transcribingId == meeting.id
    MMCard(modifier.fillMaxWidth(), onClick = if (ready) ({ onOpen(meeting.id) }) else null) {
        Text(meeting.title, style = MM.type.bodyStrong, color = MM.colors.ink)
        Text(
            when {
                meeting.id == activity.recordingId -> "Recording now"
                busy -> "${clock(meeting.durationMs)} · ${activity.progress} Keep the app open."
                ready -> "${clock(meeting.durationMs)} · Transcript ready"
                else -> "${clock(meeting.durationMs)} of audio saved"
            },
            Modifier.padding(top = MM.space.xs), style = MM.type.secondary, color = MM.colors.inkSecondary
        )
        if (meeting.id != activity.recordingId && !busy) Row {
            if (ready) TextAction("Read", onClick = { onOpen(meeting.id) })
            else TextAction("Transcribe", onClick = { trial.transcribe(meeting.id) }, enabled = activity.transcribingId == null)
            var sure by remember { mutableStateOf(false) }
            TextAction(if (sure) "Tap again to delete" else "Delete", onClick = { if (sure) trial.delete(meeting.id) else sure = true })
        }
    }
}

@Composable
private fun TranscriptScreen(trial: Trial, meeting: MeetingEntity, onBack: () -> Unit) {
    val segments by remember(meeting.id) { trial.transcript(meeting.id) }.collectAsState(emptyList())
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = MM.space.l, end = MM.space.l,
            top = insets.calculateTopPadding() + MM.space.s, bottom = insets.calculateBottomPadding() + MM.space.xl
        ),
        verticalArrangement = Arrangement.spacedBy(MM.space.l)
    ) {
        item("top") {
            Column {
                TextAction("Back", onClick = onBack)
                Text(meeting.title, style = MM.type.title, color = MM.colors.ink)
                Text(
                    "${clock(meeting.durationMs)} · ${meeting.participantCount} ${if (meeting.participantCount == 1) "speaker" else "speakers"}",
                    style = MM.type.secondary, color = MM.colors.inkSecondary
                )
            }
        }
        items(segments, key = { it.id }) { segment ->
            Column {
                Row {
                    Text(segment.speakerName ?: "Unknown speaker", style = MM.type.caption, color = MM.colors.accent)
                    Spacer(Modifier.width(MM.space.s))
                    Text(clock(segment.startMs), style = MM.type.caption, color = MM.colors.inkMuted)
                }
                Text(segment.text, Modifier.padding(top = MM.space.xs), style = MM.type.body, color = MM.colors.ink)
            }
        }
    }
}

/** Free installs get 30 minutes of internet AI a month, so an hour's test needs the person's own plan. */
@Composable
private fun PlanField(modifier: Modifier) {
    var id by remember { mutableStateOf(Settings.planId) }
    Column(modifier) {
        Text("Your plan", style = MM.type.heading, color = MM.colors.ink)
        Text(
            "Without a plan the service transcribes 30 minutes a month. To use your Pro allowance, paste your RevenueCat ID. " +
                "In the Android app: Plans, Redeem a code, Code not working?",
            Modifier.padding(vertical = MM.space.s), style = MM.type.secondary, color = MM.colors.inkSecondary
        )
        OutlinedTextField(
            id, onValueChange = { id = it.trim(); Settings.planId = id },
            Modifier.fillMaxWidth(), singleLine = true, label = { Text("RevenueCat ID") }
        )
    }
}

@Composable
private fun ServiceLog(modifier: Modifier) {
    val lines by GeminiLog.lines.collectAsState()
    if (lines.isEmpty()) return
    Column(modifier) {
        Text("What the service answered", style = MM.type.heading, color = MM.colors.ink)
        lines.takeLast(15).forEach { Text(it, Modifier.padding(top = MM.space.xs), style = MM.type.caption, color = MM.colors.inkSecondary, textAlign = TextAlign.Start) }
    }
}

/** 65000 → "1:05"; an hour or more → "1:00:05". */
internal fun clock(ms: Long): String {
    val seconds = ms / 1000
    val tail = "${(seconds / 60 % 60).toString().padStart(if (seconds >= 3600) 2 else 1, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
    return if (seconds >= 3600) "${seconds / 3600}:$tail" else tail
}
