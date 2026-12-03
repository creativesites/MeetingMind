package com.craftflowtechnologies.meetingmind.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMChip
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.OnboardingColors
import com.craftflowtechnologies.meetingmind.ui.theme.SpaceArtPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

/**
 * The example recording (launch redesign, 2026-12-03). It plays by itself, and the person can drag along its sound
 * wave: the transcript arrives line by line as it goes. At the end it becomes a note, stamped Kept, with a summary,
 * action items to tick off and one question to ask. All of it is bundled and worked out in advance, so it runs
 * offline and sends nothing anywhere. It is labelled as an example throughout, and AI-made parts are marked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SampleStep(
    kind: SampleKind,
    onKind: (SampleKind) -> Unit,
    onViewed: () -> Unit,
    onRecordInstead: () -> Unit,
    form: CompanionForm? = CompanionForm.ZURI
) {
    val c = MM.colors
    val sample = remember(kind) { SampleContent.of(kind) }
    var t by remember(kind) { mutableFloatStateOf(0f) }
    var playing by remember(kind) { mutableStateOf(true) }
    var asked by remember(kind) { mutableStateOf(false) }
    var transcriptOpen by remember(kind) { mutableStateOf(false) }
    val ticked = remember(kind) { mutableStateListOf<Int>() }
    val n = sample.lines.size
    val done = t >= 1f
    val shown = if (done) n else (t * (n + 0.6f)).toInt().coerceAtMost(n)
    val totalSeconds = (sample.length.takeWhile { it.isDigit() }.toIntOrNull() ?: 4) * 60
    fun clock(f: Float): String { val s = (f * totalSeconds).toInt(); return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

    // The example plays itself: about ten seconds from the first line to the notes.
    LaunchedEffect(kind, playing) {
        if (!playing) return@LaunchedEffect
        if (t <= 0f) delay(600)
        while (t < 1f) { delay(90); t = (t + 0.0085f).coerceAtMost(1f) }
        playing = false
    }
    LaunchedEffect(kind, done) { if (done) onViewed() }

    StepTitle("See it work", "An example recording becomes notes. Nothing here is recorded or sent anywhere.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s), modifier = Modifier.padding(bottom = MM.space.m)) {
        SampleKind.entries.forEach { k ->
            MMChip(k.label, selected = k == kind, onClick = { onKind(k) }, modifier = Modifier.testTag("sample_kind_${k.name}"))
        }
    }

    // The recording: who's listening, the title, then play and the wave.
    Column(
        Modifier.fillMaxWidth().clip(OnboardingCard).background(c.surface)
            .border(MMSize.hairline, c.line, OnboardingCard)
            .padding(horizontal = MM.space.l, vertical = MM.space.m).testTag("sample_recording")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (playing) ListeningRings(Modifier.size(40.dp))
                CompanionMark(form, 36.dp, if (playing) CompanionState.LISTENING else if (done) CompanionState.CELEBRATING else CompanionState.IDLE)
            }
            Column(Modifier.weight(1f).padding(horizontal = MM.space.m)) {
                Text(sample.title, style = MM.type.heading, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${sample.length} · not your recording", style = MM.type.caption, color = c.inkMuted)
            }
            Text(
                "EXAMPLE", style = MM.type.overline, color = c.accent,
                modifier = Modifier.clip(MM.radius.pill).background(c.accentWash).padding(horizontal = MM.space.s, vertical = MM.space.xs)
            )
        }
        Row(Modifier.padding(top = MM.space.m), verticalAlignment = Alignment.CenterVertically) {
            val label = when { playing -> "Pause the example"; done -> "Play the example again"; else -> "Play the example" }
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(c.accent)
                    .clickable(role = Role.Button, onClickLabel = label) {
                        when {
                            playing -> playing = false
                            done -> { t = 0f; asked = false; transcriptOpen = false; ticked.clear(); playing = true }
                            else -> playing = true
                        }
                    }
                    .semantics { contentDescription = label }
                    .testTag("sample_play_pause"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when { playing -> Icons.Filled.Pause; done -> Icons.Filled.Replay; else -> Icons.Filled.PlayArrow },
                    contentDescription = null, tint = c.onAccent, modifier = Modifier.size(MMSize.icon)
                )
            }
            Spacer(Modifier.width(MM.space.m))
            Waveform(
                progress = t,
                description = "Example recording, ${clock(t)} of ${sample.length}. Drag to move through it.",
                onScrub = { v -> playing = false; t = v },
                modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = MM.space.xs).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    done -> "Kept. This is what every recording becomes."
                    playing -> "Listening · ${clock(t)}"
                    t > 0f -> "Paused at ${clock(t)} · drag to move"
                    else -> "Press play, or drag along the wave"
                },
                style = MM.type.caption, color = c.inkMuted, modifier = Modifier.weight(1f)
            )
            if (!done) SampleAction("Skip to notes", "sample_skip_to_notes") { playing = false; t = 1f }
        }
    }

    // The transcript, line by line as the example plays. Folded away once the notes are made.
    if (!done || transcriptOpen) {
        Column(Modifier.fillMaxWidth().padding(top = MM.space.s, start = MM.space.xs, end = MM.space.xs).testTag("sample_transcript")) {
            val speakers = remember(kind) { sample.lines.map { it.speaker }.distinct() }
            sample.lines.forEachIndexed { i, line ->
                AnimatedVisibility(visible = i < shown, enter = fadeIn() + slideInVertically { it / 3 }) {
                    Column(Modifier.padding(vertical = MM.space.xs + 1.dp)) {
                        val who = when (speakers.indexOf(line.speaker) % 3) { 0 -> c.accent; 1 -> OnboardingColors.SpeakerTwo; else -> OnboardingColors.SpeakerThree }
                        Text("${line.speaker} · ${line.time}", style = MM.type.caption, color = who)
                        Text(line.text, style = MM.type.body, color = c.ink)
                    }
                }
            }
        }
    }

    AnimatedVisibility(visible = done, enter = fadeIn() + slideInVertically { it / 6 }) {
        Column(Modifier.padding(top = MM.space.l)) {
            Box {
                Column(
                    Modifier.fillMaxWidth().clip(OnboardingCard).background(c.surface)
                        .border(MMSize.hairline, c.line, OnboardingCard)
                        .padding(horizontal = MM.space.l, vertical = MM.space.l).testTag("sample_note")
                ) {
                    Row(
                        Modifier.heightIn(min = MMSize.minTouch).clip(MM.radius.small)
                            .clickable(role = Role.Button) { transcriptOpen = !transcriptOpen }
                            .testTag("sample_transcript_toggle"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null, tint = c.accent, modifier = Modifier.size(MMSize.iconSmall))
                        Spacer(Modifier.width(MM.space.s))
                        Text(if (transcriptOpen) "Hide the transcript" else "Transcript · $n lines", style = MM.type.bodyStrong, color = c.accent)
                    }
                    NoteSection("Summary", "Made by AI from the transcript", "sample_summary") {
                        Text(sample.summary, style = MM.type.body, color = c.ink)
                    }
                    NoteSection("Action items", "Found by AI · tap one to tick it off", "sample_actions") {
                        sample.actions.forEachIndexed { i, a ->
                            val on = i in ticked
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch)
                                    .toggleable(value = on, role = Role.Checkbox) { if (on) ticked.remove(i) else ticked.add(i) }
                                    .padding(vertical = MM.space.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(22.dp).clip(CircleShape).background(if (on) c.accent else c.surface)
                                        .border(if (on) 0.dp else 1.8.dp, if (on) c.accent else c.inkMuted, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (on) Icon(Icons.Filled.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(14.dp))
                                }
                                Spacer(Modifier.width(MM.space.m))
                                Text(
                                    a, style = MM.type.body, color = if (on) c.inkMuted else c.ink,
                                    textDecoration = if (on) TextDecoration.LineThrough else null
                                )
                            }
                        }
                    }
                    NoteSection("Ask about this recording", "Answers come from the transcript", "sample_ask") {
                        MMChip(sample.question, selected = asked, onClick = { asked = true }, modifier = Modifier.testTag("sample_question"))
                        AnimatedVisibility(visible = asked, enter = fadeIn() + slideInVertically { it / 4 }) {
                            Row(Modifier.padding(top = MM.space.m), verticalAlignment = Alignment.Top) {
                                CompanionMark(form, 30.dp, CompanionState.CELEBRATING)
                                Spacer(Modifier.width(MM.space.s))
                                Text(
                                    sample.answer, style = MM.type.body, color = c.ink,
                                    modifier = Modifier.clip(MM.radius.card).background(c.accentWash)
                                        .padding(horizontal = MM.space.m, vertical = MM.space.s)
                                        .semantics { liveRegion = LiveRegionMode.Polite }
                                        .testTag("sample_answer")
                                )
                            }
                        }
                    }
                }
                KeptStamp(Modifier.align(Alignment.TopEnd).padding(end = MM.space.l).graphicsLayer { translationY = -12.dp.toPx() })
            }
            com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction(
                "Rather record your own? Start now",
                onClick = onRecordInstead,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = MM.space.s, bottom = MM.space.m).testTag("sample_record_instead")
            )
        }
    }
}

/** The example's sound wave: played bars in the accent. Tap or drag to move through it; TalkBack can set it too. */
@Composable
private fun Waveform(progress: Float, description: String, onScrub: (Float) -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    val scrub by rememberUpdatedState(onScrub)
    val bars = remember { List(40) { i -> 8f + 34f * abs(0.55f * sin(i * 1.71f) + 0.45f * sin(i * 0.47f + 1f)) } }
    Canvas(
        modifier.height(52.dp)
            .pointerInput(Unit) { detectTapGestures { scrub((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> scrub((change.position.x / size.width).coerceIn(0f, 1f)) } }
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                setProgress { v -> scrub(v.coerceIn(0f, 1f)); true }
            }
            .testTag("sample_wave")
    ) {
        val bw = 3.dp.toPx()
        val gap = (size.width - bars.size * bw) / (bars.size - 1)
        bars.forEachIndexed { i, h ->
            val hp = h.dp.toPx().coerceAtMost(size.height)
            val played = i / bars.size.toFloat() < progress
            drawRoundRect(
                if (played) c.accent else c.inkFaint,
                topLeft = Offset(i * (bw + gap), (size.height - hp) / 2f), size = Size(bw, hp), cornerRadius = CornerRadius(bw / 2f)
            )
        }
    }
}

/** "Kept": the example's stamp, landing a beat after the notes appear. Already in place when animations are off. */
@Composable
private fun KeptStamp(modifier: Modifier = Modifier) {
    val c = MM.colors
    val animate = onboardingAnimates()
    val p = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { if (animate) { delay(700); p.animateTo(1f, tween(460)) } }
    Text(
        "Kept", style = MM.type.bodyStrong, color = c.onAccent,
        modifier = modifier.graphicsLayer {
            val v = p.value
            alpha = v.coerceIn(0f, 1f)
            val s = 1.6f - 0.6f * v
            scaleX = s; scaleY = s
            rotationZ = -5f
        }.clip(MM.radius.pill).background(c.accent).padding(horizontal = MM.space.m, vertical = MM.space.xs).testTag("sample_kept")
    )
}

/** One part of the example's note. AI-made parts say so under their title. */
@Composable
private fun NoteSection(title: String, tagLine: String, tag: String, content: @Composable () -> Unit) {
    val c = MM.colors
    Column(Modifier.fillMaxWidth().padding(top = MM.space.m).testTag(tag)) {
        Text(title, style = MM.type.heading, color = c.ink)
        Row(Modifier.padding(top = 2.dp, bottom = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(com.craftflowtechnologies.meetingmind.ui.icons.AiMark, contentDescription = null, tint = c.accent, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(MM.space.xs))
            Text(tagLine, style = MM.type.caption, color = c.inkMuted)
        }
        content()
    }
}

/** A text action under the example: the accent, with a full touch target. */
@Composable
private fun SampleAction(label: String, tag: String, onClick: () -> Unit) {
    com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction(label, onClick = onClick, modifier = Modifier.testTag(tag))
}

/**
 * The four spaces, all on by default (founder decision, 2026-11-17), as four small pictures. Turning one off greys
 * its picture; turning off the last one is refused with a shake. Below, the companion says what the Home will hold
 * and the spaces it will have appear as pills, as the person taps. Everything can be changed later in Settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpacesStep(
    spaces: Set<NotebookSpace>,
    onToggle: (NotebookSpace) -> Unit,
    form: CompanionForm? = null,
    userName: String = ""
) {
    val c = MM.colors
    var refused by remember { mutableStateOf<NotebookSpace?>(null) }
    var refusals by remember { mutableIntStateOf(0) }
    StepTitle(stringResource(R.string.onboarding_spaces_title), stringResource(R.string.onboarding_spaces_line))
    Column(verticalArrangement = Arrangement.spacedBy(MM.space.m)) {
        OnboardingSpaces.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
                row.forEach { space ->
                    SpaceTile(
                        space = space, on = space in spaces,
                        shake = if (refused == space) refusals else 0,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        if (space in spaces && spaces.size <= 1) { refused = space; refusals++ }
                        else { refused = null; onToggle(space) }
                    }
                }
            }
        }
    }
    // The Home these choices build.
    val name = userName.trim()
    val line = when {
        refused != null -> stringResource(R.string.onboarding_spaces_footnote)
        spaces.size == OnboardingSpaces.size && name.isNotEmpty() -> stringResource(R.string.onboarding_spaces_preview_all_named, name)
        spaces.size == OnboardingSpaces.size -> stringResource(R.string.onboarding_spaces_preview_all)
        else -> pluralStringResource(R.plurals.onboarding_spaces_preview_some, spaces.size, spaces.size)
    }
    Column(
        Modifier.fillMaxWidth().padding(top = MM.space.l, bottom = MM.space.l).clip(OnboardingCard).background(c.surface)
            .border(MMSize.hairline, c.line, OnboardingCard).padding(MM.space.m).testTag("spaces_preview")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CompanionMark(form, 34.dp)
            Spacer(Modifier.width(MM.space.m))
            Text(line, style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        FlowRow(
            Modifier.padding(top = MM.space.m),
            horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            OnboardingSpaces.filter { it in spaces }.forEach { SpacePill(it) }
        }
    }
}

/** One space on the Home: its colour's dot on its wash. */
@Composable
internal fun SpacePill(space: NotebookSpace, modifier: Modifier = Modifier) {
    val c = MM.colors
    val art = spaceArt(space)
    Row(
        modifier.clip(MM.radius.pill).background(art.wash).padding(horizontal = MM.space.m, vertical = MM.space.xs + 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(art.ink))
        Spacer(Modifier.width(MM.space.s))
        Text(stringResource(spaceTitle(space)), style = MM.type.bodyStrong, color = c.ink)
    }
}

@Composable
private fun SpaceTile(space: NotebookSpace, on: Boolean, shake: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = MM.colors
    val art = spaceArt(space)
    val dx = remember { Animatable(0f) }
    val animate = onboardingAnimates()
    LaunchedEffect(shake) {
        if (shake == 0 || !animate) return@LaunchedEffect
        listOf(-6f, 6f, -4f, 3f, 0f).forEach { dx.animateTo(it, tween(70)) }
    }
    Column(
        modifier.graphicsLayer { translationX = dx.value * density }
            .clip(OnboardingCard).background(c.surface)
            .border(if (on) 2.dp else MMSize.hairline, if (on) art.ink else c.line, OnboardingCard)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onClick() })
            .testTag("space_${space.name}")
    ) {
        Box(Modifier.fillMaxWidth().height(84.dp).background(if (on) art.wash else c.surfaceSunk)) {
            SpaceArt(space, on, Modifier.align(Alignment.Center).size(96.dp, 64.dp))
            Box(
                Modifier.align(Alignment.TopEnd).padding(MM.space.s).size(24.dp).clip(CircleShape)
                    .background(if (on) art.ink else c.surface)
                    .border(if (on) 0.dp else 1.5.dp, if (on) art.ink else c.inkMuted, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (on) Icon(Icons.Filled.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(15.dp))
            }
        }
        Column(Modifier.padding(start = MM.space.m, end = MM.space.m, top = MM.space.s, bottom = MM.space.m)) {
            Text(stringResource(spaceTitle(space)), style = MM.type.heading, color = c.ink)
            Text(stringResource(spaceLine(space)), style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private fun spaceArt(space: NotebookSpace): SpaceArtPalette = when (space) {
    NotebookSpace.WORK -> OnboardingColors.Work
    NotebookSpace.LEARNING -> OnboardingColors.Learning
    NotebookSpace.FAITH -> OnboardingColors.Faith
    NotebookSpace.PERSONAL -> OnboardingColors.Personal
}

internal fun spaceTitle(space: NotebookSpace): Int = when (space) {
    NotebookSpace.WORK -> R.string.onboarding_space_work
    NotebookSpace.LEARNING -> R.string.onboarding_space_learning
    NotebookSpace.FAITH -> R.string.onboarding_space_faith
    NotebookSpace.PERSONAL -> R.string.onboarding_space_personal
}

private fun spaceLine(space: NotebookSpace): Int = when (space) {
    NotebookSpace.WORK -> R.string.onboarding_space_work_line
    NotebookSpace.LEARNING -> R.string.onboarding_space_learning_line
    NotebookSpace.FAITH -> R.string.onboarding_space_faith_line
    NotebookSpace.PERSONAL -> R.string.onboarding_space_personal_line
}

/**
 * A space's small picture, drawn on a 96 x 64 grid: Work's calendar card, Learning's open notebook, Faith's sun over
 * hills, Personal's sprout. Off, its colours lose their hue.
 */
@Composable
private fun SpaceArt(space: NotebookSpace, on: Boolean, modifier: Modifier) {
    val art = spaceArt(space)
    Canvas(modifier) {
        val k = size.width / 96f
        fun col(color: Color) = if (on) color else OnboardingColors.muted(color)
        fun o(x: Float, y: Float) = Offset(x * k, y * k)
        fun s(w: Float, h: Float) = Size(w * k, h * k)
        when (space) {
            NotebookSpace.WORK -> {
                drawRoundRect(col(art.paper), o(14f, 8f), s(68f, 50f), CornerRadius(8 * k))
                drawRoundRect(col(art.ink), o(14f, 8f), s(68f, 13f), CornerRadius(6 * k))
                drawRect(col(art.ink), o(14f, 15f), s(68f, 6f))
                listOf(33f, 46f).forEachIndexed { i, y ->
                    drawCircle(col(art.ink), 4.5f * k, o(27f, y), style = Stroke(2 * k))
                    drawLine(col(art.ink), o(25f, y), o(26.6f, y + 1.6f), 1.8f * k, StrokeCap.Round)
                    drawLine(col(art.ink), o(26.6f, y + 1.6f), o(29.6f, y - 1.4f), 1.8f * k, StrokeCap.Round)
                    drawRoundRect(col(art.soft), o(36f, y - 2f), s(if (i == 0) 34f else 26f, 4f), CornerRadius(2 * k))
                }
            }
            NotebookSpace.LEARNING -> {
                val left = Path().apply { moveTo(48 * k, 14 * k); cubicTo(39 * k, 8 * k, 26 * k, 8 * k, 16 * k, 12 * k); lineTo(16 * k, 56 * k); cubicTo(26 * k, 52 * k, 39 * k, 52 * k, 48 * k, 58 * k); close() }
                val right = Path().apply { moveTo(48 * k, 14 * k); cubicTo(57 * k, 8 * k, 70 * k, 8 * k, 80 * k, 12 * k); lineTo(80 * k, 56 * k); cubicTo(70 * k, 52 * k, 57 * k, 52 * k, 48 * k, 58 * k); close() }
                drawPath(left, col(art.paper)); drawPath(right, col(art.accent))
                drawLine(col(art.ink), o(48f, 14f), o(48f, 58f), 1.5f * k)
                listOf(24f to 18f, 32f to 14f, 40f to 16f).forEach { (y, w) -> drawRoundRect(col(art.soft), o(22f, y), s(w, 3f), CornerRadius(1.5f * k)) }
                drawLine(col(art.soft), o(56f, 48f), o(74f, 48f), 1.5f * k)
                drawLine(col(art.soft), o(56f, 48f), o(56f, 24f), 1.5f * k)
                val curve = Path().apply { moveTo(56 * k, 46 * k); cubicTo(62 * k, 44 * k, 64 * k, 26 * k, 74 * k, 24 * k) }
                drawPath(curve, col(art.ink), style = Stroke(2 * k, cap = StrokeCap.Round))
            }
            NotebookSpace.FAITH -> {
                drawCircle(col(art.paper), 11 * k, o(54f, 34f))
                listOf(o(54f, 14f) to o(54f, 9f), o(38f, 20f) to o(35f, 17f), o(70f, 20f) to o(73f, 17f), o(32f, 34f) to o(27f, 34f), o(76f, 34f) to o(81f, 34f))
                    .forEach { (a, b) -> drawLine(col(art.paper), a, b, 2 * k, StrokeCap.Round) }
                val far = Path().apply { moveTo(0f, 50 * k); cubicTo(18 * k, 38 * k, 34 * k, 38 * k, 50 * k, 48 * k); cubicTo(66 * k, 58 * k, 80 * k, 56 * k, 96 * k, 46 * k); lineTo(96 * k, 64 * k); lineTo(0f, 64 * k); close() }
                val near = Path().apply { moveTo(0f, 58 * k); cubicTo(22 * k, 50 * k, 42 * k, 50 * k, 62 * k, 56 * k); cubicTo(76 * k, 60 * k, 86 * k, 58 * k, 96 * k, 54 * k); lineTo(96 * k, 64 * k); lineTo(0f, 64 * k); close() }
                drawPath(far, col(art.soft)); drawPath(near, col(art.deep))
            }
            NotebookSpace.PERSONAL -> {
                drawLine(col(art.ink), o(48f, 50f), o(48f, 26f), 3 * k, StrokeCap.Round)
                val leafL = Path().apply { moveTo(48 * k, 34 * k); cubicTo(36 * k, 34 * k, 30 * k, 26 * k, 30 * k, 18 * k); cubicTo(40 * k, 18 * k, 48 * k, 24 * k, 48 * k, 34 * k); close() }
                val leafR = Path().apply { moveTo(48 * k, 28 * k); cubicTo(58 * k, 28 * k, 64 * k, 21 * k, 64 * k, 14 * k); cubicTo(55 * k, 14 * k, 48 * k, 19 * k, 48 * k, 28 * k); close() }
                drawPath(leafL, col(art.soft)); drawPath(leafR, col(art.deep))
                val pot = Path().apply { moveTo(34 * k, 50 * k); lineTo(62 * k, 50 * k); lineTo(58 * k, 62 * k); lineTo(38 * k, 62 * k); close() }
                drawPath(pot, col(art.paper))
                drawCircle(col(art.accent), 2 * k, o(74f, 16f)); drawCircle(col(art.accent), 1.6f * k, o(22f, 24f))
            }
        }
    }
}

/** "What should Zuri call you?", optional, under the companion pick. Stays on the phone. */
@Composable
internal fun CompanionNameField(
    companion: com.craftflowtechnologies.meetingmind.core.companion.CompanionForm?,
    name: String,
    onName: (String) -> Unit
) {
    val c = MM.colors
    val title = companion?.let {
        stringResource(R.string.companion_onboarding_step3_title, stringResource(com.craftflowtechnologies.meetingmind.core.companion.CompanionRoster.displayName(it)))
    } ?: stringResource(R.string.onboarding_name_title_plain)
    Text(
        stringResource(R.string.onboarding_name_optional, title), style = MM.type.heading, color = c.ink,
        modifier = Modifier.padding(top = MM.space.xl, bottom = MM.space.m)
    )
    OutlinedTextField(
        value = name, onValueChange = onName, singleLine = true,
        placeholder = { Text(stringResource(R.string.onboarding_name_placeholder), style = MM.type.heading, color = c.inkMuted) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.line, cursorColor = c.accent,
            focusedTextColor = c.ink, unfocusedTextColor = c.ink,
            focusedContainerColor = c.surface, unfocusedContainerColor = c.surface
        ),
        shape = MM.radius.card, textStyle = MM.type.heading,
        modifier = Modifier.fillMaxWidth().testTag("onboarding_name_field")
    )
    Text(
        stringResource(R.string.onboarding_name_privacy), style = MM.type.caption, color = c.inkMuted,
        modifier = Modifier.padding(top = MM.space.s, bottom = MM.space.l)
    )
}

