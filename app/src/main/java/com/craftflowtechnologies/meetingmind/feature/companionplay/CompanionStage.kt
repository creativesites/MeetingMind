package com.craftflowtechnologies.meetingmind.feature.companionplay

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.ai.live.LiveSessionState
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayKind
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayMood
import com.craftflowtechnologies.meetingmind.core.companion.play.PlaySource
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayWhen
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.Companion
import com.craftflowtechnologies.meetingmind.feature.today.horizon.rememberHorizonLoop
import com.craftflowtechnologies.meetingmind.feature.today.horizon.rememberHorizonReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.FirstLightColors
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM

// ---------------------------------------------------------------------------------------------
// The companion's stage (design/home-first-light): a room of its own, one tap from Home, where the
// person can play for as long as they like and leave whenever they want.
//
// The companion stands in its light at the top. Under it the conversation reads like a script: what
// the person said in small type, what the companion said in the serif, with the notes each line came
// from. At the bottom are the plays and "Say anything", with the microphone for talking aloud.
// ---------------------------------------------------------------------------------------------

/** What the spoken conversation is doing, for the dock. */
data class StageLive(
    val state: LiveSessionState = LiveSessionState.DISCONNECTED,
    val muted: Boolean = false,
    val heard: String = "",
    val error: String? = null
) {
    val active: Boolean get() = state != LiveSessionState.DISCONNECTED && state != LiveSessionState.ERROR
}

class StageActions(
    val onClose: () -> Unit,
    val onPlay: (PlayKind) -> Unit,
    val onAsk: (String) -> Unit,
    val onQuizAnswer: (turnId: Int, index: Int) -> Unit,
    val onVoice: (Boolean) -> Unit,
    val onOpenSource: (PlaySource) -> Unit,
    val onMic: () -> Unit,
    val onMute: () -> Unit,
    val onEndLive: () -> Unit,
    /** Offered when the companion has nothing to read yet. */
    val onRecord: () -> Unit
)

/** The stage over Home. Closing it keeps the conversation for next time. */
@Composable
fun CompanionStage(
    form: CompanionForm,
    companionName: String,
    userName: String?,
    startWith: PlayKind?,
    onOpenNote: (String) -> Unit,
    onRecord: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: CompanionPlayViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val speakingTurn by viewModel.speakingTurn.collectAsState()
    val spoken by viewModel.voice.spokenChars.collectAsState()
    val liveState by viewModel.live.liveState.collectAsState()
    val liveMuted by viewModel.live.liveMuted.collectAsState()
    val liveLevel by viewModel.live.liveAudioLevel.collectAsState()
    val heard by viewModel.live.liveInputTranscript.collectAsState()
    val liveError by viewModel.live.liveError.collectAsState()
    val context = LocalContext.current
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startLive()
        // Refused (or "don't ask again"): say why nothing happened, in the voice panel the person can dismiss.
        else viewModel.live.voiceUnavailable("Microphone access is off for MeetingMind. Turn it on in the phone's Settings → Apps → MeetingMind → Permissions, or type instead.")
    }

    LaunchedEffect(Unit) { viewModel.open(form, companionName, userName, startWith) }
    DisposableEffect(Unit) { onDispose { viewModel.close() } }

    val live = StageLive(liveState, liveMuted, heard, liveError)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CompanionStageContent(
            state = state, form = form, companionName = companionName, live = live,
            speakingTurn = speakingTurn, spokenChars = spoken,
            level = { if (live.active) liveLevel else viewModel.voice.level() },
            actions = StageActions(
                onClose = onDismiss,
                onPlay = viewModel::play,
                onAsk = viewModel::ask,
                onQuizAnswer = viewModel::answerQuiz,
                onVoice = viewModel::setVoice,
                onOpenSource = { onDismiss(); onOpenNote(it.noteId) },
                onMic = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) viewModel.startLive()
                    else mic.launch(Manifest.permission.RECORD_AUDIO)
                },
                onMute = { viewModel.live.toggleVoiceMute() },
                onEndLive = { viewModel.live.stopVoice() },
                onRecord = { onDismiss(); onRecord() }
            )
        )
    }
}

/** The stage itself, stateless, so it can be drawn in tests and previews. */
@Composable
fun CompanionStageContent(
    state: StageState,
    form: CompanionForm,
    companionName: String,
    live: StageLive,
    speakingTurn: Int?,
    spokenChars: Int,
    level: () -> Float,
    actions: StageActions,
    modifier: Modifier = Modifier
) {
    val colors = MM.colors
    val reduced = rememberHorizonReducedMotion()
    val top = if (colors.isDark) FirstLightColors.StageDeepTop else FirstLightColors.StagePaperTop
    val bottom = if (colors.isDark) FirstLightColors.StageDeepBottom else FirstLightColors.StagePaperBottom
    val halo = if (colors.isDark) FirstLightColors.StageHaloDeep else FirstLightColors.StageHaloPaper
    val breath = rememberHorizonLoop(!reduced, 0f, 1f, 6_000, RepeatMode.Reverse, FastOutSlowInEasing, rest = 0.5f)

    val companionState = when {
        live.state == LiveSessionState.LISTENING -> CompanionState.LISTENING
        live.state == LiveSessionState.MODEL_SPEAKING -> CompanionState.READING
        live.active -> CompanionState.THINKING
        state.busy != null -> CompanionState.THINKING
        state.cheering -> CompanionState.CELEBRATING
        speakingTurn != null -> CompanionState.READING
        state.mood == PlayMood.PROUD -> CompanionState.PROUD
        state.mood == PlayMood.CURIOUS -> CompanionState.CURIOUS
        else -> CompanionState.IDLE
    }

    val list = rememberLazyListState()
    LaunchedEffect(state.turns.size, state.busy) {
        val last = state.turns.size + (if (state.busy != null) 1 else 0) - 1
        if (last >= 0) list.animateScrollToItem(last)
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to top, 0.55f to bottom, 1f to bottom))
            .testTag("companion_stage")
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            // Leave, and the voice switch.
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions.onClose, modifier = Modifier.size(48.dp).testTag("stage_close")) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.ink)
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(role = Role.Switch) { actions.onVoice(!state.voiceOn) }
                        .semantics { contentDescription = "$companionName's voice"; stateDescription = if (state.voiceOn) "On" else "Off" }
                        .padding(horizontal = 14.dp)
                        .testTag("stage_voice"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (state.voiceOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                        contentDescription = null, tint = colors.ink, modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.voiceOn) "Voice on" else "Voice off", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = colors.ink)
                }
            }

            // The companion in its light.
            Box(Modifier.fillMaxWidth().height(156.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = 150.dp.toPx() * (1f + 0.08f * breath.value + 0.10f * level())
                    drawCircle(Brush.radialGradient(listOf(halo, Color.Transparent), center = c, radius = r), radius = r, center = c)
                }
                Companion(form = form, state = companionState, size = 124.dp, level = level)
            }
            Text(
                companionName.uppercase(), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp,
                color = colors.ink.copy(alpha = 0.62f), modifier = Modifier.fillMaxWidth().padding(top = 2.dp), textAlign = TextAlign.Center
            )

            // The conversation, as a script.
            LazyColumn(
                state = list,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("stage_script")
                    // Earlier lines fade out under the name rather than stop on a hard edge.
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val fade = 28.dp.toPx()
                        drawRect(
                            Brush.verticalGradient(0f to Color.Transparent, fade / size.height.coerceAtLeast(fade) to Color.Black),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
                        )
                    },
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 12.dp)
            ) {
                val lastCompanion = state.turns.lastOrNull { !it.fromUser }?.id
                items(state.turns, key = { it.id }) { turn ->
                    if (turn.fromUser) UserLine(turn.text)
                    else CompanionLine(
                        turn = turn, latest = turn.id == lastCompanion,
                        speaking = turn.id == speakingTurn, spokenChars = spokenChars, reduced = reduced,
                        onOpenSource = actions.onOpenSource, onQuizAnswer = { actions.onQuizAnswer(turn.id, it) }
                    )
                }
                if (state.busy != null) item(key = "thinking") { Thinking(reduced) }
            }

            if (live.active || live.error != null) LiveDock(live, companionName, level, actions)
            else PlayDock(state, companionName, actions)
        }
    }
}

@Composable
private fun UserLine(text: String) {
    Text(
        text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = MM.colors.inkMuted,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp)
    )
}

/** One thing the companion said: large and present if it is the latest, quieter once the talk has moved on. */
@Composable
private fun CompanionLine(
    turn: StageTurn, latest: Boolean, speaking: Boolean, spokenChars: Int, reduced: Boolean,
    onOpenSource: (PlaySource) -> Unit, onQuizAnswer: (Int) -> Unit
) {
    val colors = MM.colors
    val ink = if (latest) colors.ink else colors.inkSecondary

    // The words arrive as they are spoken; with voice off they write themselves in. Either way the whole
    // line is laid out from the start (the unsaid part is transparent), so nothing jumps.
    val typed = remember(turn.id) { Animatable(if (reduced || !latest) 1f else 0f) }
    LaunchedEffect(turn.id, speaking) {
        if (!speaking && typed.value < 1f) typed.animateTo(1f, tween((turn.text.length * 16).coerceIn(300, 2_400), easing = LinearEasing))
    }
    val shown = when {
        speaking -> wordEnd(turn.text, spokenChars)
        else -> wordEnd(turn.text, (turn.text.length * typed.value).toInt())
    }
    LaunchedEffect(speaking) { if (speaking) typed.snapTo(1f) }

    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(
            text = buildAnnotatedString {
                append(turn.text.substring(0, shown))
                withStyle(SpanStyle(color = Color.Transparent)) { append(turn.text.substring(shown)) }
            },
            fontFamily = FrauncesFamily, fontSize = if (latest) 23.sp else 17.sp, lineHeight = if (latest) 31.sp else 24.sp, color = ink,
            modifier = Modifier.semantics { contentDescription = turn.text; if (latest) liveRegion = LiveRegionMode.Polite }
        )

        turn.reply?.quiz?.let { quiz ->
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quiz.options.forEachIndexed { i, option ->
                    val picked = turn.picked
                    val right = picked != null && i == quiz.answer
                    val wrong = picked == i && i != quiz.answer
                    val edge = when { right -> colors.success; wrong -> colors.danger; else -> colors.line }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(if (right || wrong) 1.5.dp else 1.dp, edge, RoundedCornerShape(16.dp))
                            .clickable(enabled = picked == null, role = Role.RadioButton) { onQuizAnswer(i) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .semantics { if (right) stateDescription = "Correct" else if (wrong) stateDescription = "Not this one" }
                            .testTag("stage_quiz_$i"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${'A' + i}", fontFamily = FrauncesFamily, fontSize = 17.sp, color = if (right) colors.success else if (wrong) colors.danger else colors.inkMuted, modifier = Modifier.width(26.dp))
                        Text(option, fontSize = 15.sp, lineHeight = 21.sp, color = colors.ink, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        val reply = turn.reply
        if (reply != null && (reply.sources.isNotEmpty() || latest)) {
            // A quiz keeps its source back until it is answered: the title would give the answer away.
            val sources = if (reply.quiz != null && turn.picked == null) emptyList() else reply.sources.take(3)
            val now = remember(turn.id) { System.currentTimeMillis() }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                sources.forEach { source ->
                    Row(
                        Modifier
                            .padding(end = 8.dp)
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.accentWash)
                            .clickable(role = Role.Button, onClickLabel = "Open note") { onOpenSource(source) }
                            .padding(horizontal = 12.dp)
                            .testTag("stage_source"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            short(source.title, 28) + " · " + PlayWhen.chip(source.at, now),
                            fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1
                        )
                    }
                }
                if (latest) Text(reply.origin.label, fontSize = 11.5.sp, color = colors.inkMuted, maxLines = 1, modifier = Modifier.testTag("stage_origin"))
            }
        }
    }
}

@Composable
private fun Thinking(reduced: Boolean) {
    val pulse = rememberHorizonLoop(!reduced, 0f, 1f, 1_400, RepeatMode.Restart, LinearEasing, rest = 0.5f)
    val ink = MM.colors.inkMuted
    Canvas(Modifier.padding(top = 10.dp).size(width = 44.dp, height = 18.dp).semantics { contentDescription = "Thinking" }) {
        repeat(3) { i ->
            val t = ((pulse.value + 1f - i * 0.18f) % 1f)
            val lift = kotlin.math.sin(t * Math.PI).toFloat()
            drawCircle(ink.copy(alpha = 0.35f + 0.5f * lift), radius = 3.dp.toPx(), center = Offset(6.dp.toPx() + i * 14.dp.toPx(), size.height / 2f - lift * 4.dp.toPx()))
        }
    }
}

/** The plays, and "Say anything". */
@Composable
private fun PlayDock(state: StageState, companionName: String, actions: StageActions) {
    val colors = MM.colors
    var input by rememberSaveable { mutableStateOf("") }
    val busy = state.busy != null
    fun send() { val text = input.trim(); if (text.isNotEmpty() && !busy) { input = ""; actions.onAsk(text) } }

    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        if (state.noteCount == 0) {
            // Nothing to play with yet: one honest way forward instead of a row of chips that can't deliver.
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                StageChip("Record something for $companionName to read", filled = true, enabled = true, tag = "stage_record", onClick = actions.onRecord)
            }
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("stage_rail")) {
                items(PlayKind.Rail, key = { it.name }) { kind ->
                    StageChip(kind.label, filled = kind == PlayKind.SURPRISE, enabled = !busy, tag = "stage_play_${kind.name}") { actions.onPlay(kind) }
                }
            }
        }
        Row(
            Modifier
                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface.copy(alpha = if (colors.isDark) 0.55f else 0.8f))
                .border(1.dp, colors.line, RoundedCornerShape(26.dp))
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
                if (input.isEmpty()) Text("Say anything…", fontSize = 15.sp, color = colors.inkMuted)
                BasicTextField(
                    value = input, onValueChange = { input = it.take(400) },
                    textStyle = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = colors.ink),
                    cursorBrush = SolidColor(colors.accent), maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    modifier = Modifier.fillMaxWidth().testTag("stage_input")
                )
            }
            if (input.isBlank()) {
                IconButton(onClick = actions.onMic, modifier = Modifier.size(44.dp).testTag("stage_mic")) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(colors.accent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Mic, contentDescription = "Talk with $companionName aloud", tint = colors.onAccent, modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                IconButton(onClick = { send() }, enabled = !busy, modifier = Modifier.size(44.dp).testTag("stage_send")) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(if (busy) colors.track else colors.ink), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.ArrowUpward, contentDescription = "Send", tint = colors.background, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

/** The spoken conversation: what it is doing, what it heard, mute and end. */
@Composable
private fun LiveDock(live: StageLive, companionName: String, level: () -> Float, actions: StageActions) {
    val colors = MM.colors
    val status = when {
        live.error != null || live.state == LiveSessionState.ERROR -> live.error ?: "The voice connection dropped."
        live.muted -> "Muted"
        live.state == LiveSessionState.CONNECTING -> "Connecting…"
        live.state == LiveSessionState.LISTENING -> "Listening…"
        live.state == LiveSessionState.MODEL_SPEAKING -> "$companionName is speaking…"
        live.state == LiveSessionState.CONNECTED -> "Go ahead, I'm listening."
        else -> "Thinking…"
    }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        if (live.heard.isNotBlank()) Text(
            live.heard, fontSize = 14.sp, lineHeight = 20.sp, color = colors.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(colors.surface.copy(alpha = if (colors.isDark) 0.55f else 0.8f))
                .border(1.dp, colors.line, RoundedCornerShape(30.dp))
                .padding(start = 18.dp, end = 8.dp)
                .testTag("stage_live"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(Modifier.size(width = 28.dp, height = 24.dp)) {
                val l = if (live.active) level().coerceIn(0f, 1f) else 0f
                repeat(4) { i ->
                    val h = (5f + (19f * l * (0.5f + 0.5f * kotlin.math.sin(i * 1.7f + l * 9f)))).dp.toPx()
                    drawRoundRect(
                        colors.accent, topLeft = Offset(i * 7.dp.toPx(), (size.height - h) / 2f),
                        size = androidx.compose.ui.geometry.Size(3.5.dp.toPx(), h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                    )
                }
            }
            Text(
                status, fontSize = 14.5.sp, lineHeight = 20.sp, color = if (live.error != null) colors.danger else colors.ink,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }
            )
            if (live.active) IconButton(onClick = actions.onMute, modifier = Modifier.size(48.dp).testTag("stage_mute")) {
                Icon(if (live.muted) Icons.Outlined.MicOff else Icons.Outlined.Mic, contentDescription = if (live.muted) "Unmute" else "Mute", tint = colors.ink)
            }
            Box(
                Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.ink)
                    .clickable(role = Role.Button, onClick = actions.onEndLive)
                    .padding(horizontal = 18.dp)
                    .testTag("stage_end_live"),
                contentAlignment = Alignment.Center
            ) { Text(if (live.active) "End" else "OK", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.background) }
        }
    }
}

@Composable
private fun StageChip(label: String, filled: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val colors = MM.colors
    Box(
        Modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .then(if (filled) Modifier.background(colors.accent) else Modifier.border(1.dp, colors.line, RoundedCornerShape(22.dp)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            color = (if (filled) colors.onAccent else colors.ink).copy(alpha = if (enabled) 1f else 0.5f)
        )
    }
}

/** [index] moved back to the end of the last whole word, so words appear whole. */
private fun wordEnd(text: String, index: Int): Int {
    val i = index.coerceIn(0, text.length)
    if (i == text.length || i == 0) return i
    if (text[i].isWhitespace()) return i
    val space = text.lastIndexOf(' ', i)
    return if (space < 0) 0 else space
}

private fun short(text: String, max: Int): String = text.trim().let { if (it.length <= max) it else it.take(max - 1).trimEnd() + "…" }
