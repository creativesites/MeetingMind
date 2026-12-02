package com.craftflowtechnologies.meetingmind.feature.notes.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subject
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackPhase
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackState
import com.craftflowtechnologies.meetingmind.core.common.Formatters
import com.craftflowtechnologies.meetingmind.core.model.Speaker
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptBlocks
import com.craftflowtechnologies.meetingmind.core.notes.NoteOpenView
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptCopyOptions
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptText
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.AccentWash
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkFaint
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.LineSoft
import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.Speaker2
import com.craftflowtechnologies.meetingmind.ui.theme.Speaker3
import com.craftflowtechnologies.meetingmind.ui.theme.Speaker4
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceRaised
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceSunk

/*
 * A note opens with its recording in reach (Notes redesign, "A note, three ways in"): the dock
 * under the title, the Notes · Transcript · Ask switch, the transcript as said with one-tap copy,
 * Ask, and a small player that stays at the bottom while the recording plays.
 */

/** Whether [card]'s recording is the one the player has loaded. */
internal fun PlaybackState.isFor(card: RecordingCard): Boolean = recordingId == card.meetingId

/** The player is showing [card]: loading, playing or paused part-way. */
internal fun PlaybackState.isActiveFor(card: RecordingCard): Boolean =
    isFor(card) && phase in setOf(PlaybackPhase.LOADING, PlaybackPhase.PLAYING, PlaybackPhase.PAUSED)

/** The recording dock: play, where you are, and the three ways to the words. */
@Composable
internal fun NoteRecordingDock(
    card: RecordingCard,
    playback: PlaybackState,
    copied: Boolean,
    onPlayPause: () -> Unit,
    onOpenRecording: () -> Unit,
    onTranscript: () -> Unit,
    onCopyTranscript: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mine = playback.isFor(card)
    val playing = mine && playback.phase == PlaybackPhase.PLAYING
    val duration = (if (mine && playback.durationMs > 0) playback.durationMs else card.durationMs).coerceAtLeast(0L)
    val position = if (mine) playback.positionMs.coerceIn(0L, duration.coerceAtLeast(0L)) else 0L
    val progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val video = card.youtube
    val playable = video != null || card.audioPath != null
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceRaised,
        border = BorderStroke(1.dp, Line),
        modifier = modifier.fillMaxWidth().testTag("note_recording_dock")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onPlayPause,
                    enabled = playable,
                    shape = CircleShape,
                    color = if (playable) Accent else SurfaceSunk,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = when {
                                video != null -> "Play on YouTube"
                                playing -> "Pause recording"
                                else -> "Play recording"
                            },
                            tint = if (playable) OnInk else InkMuted,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    // A thin track: how far into the recording you are.
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(LineSoft)) {
                        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Accent))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (mine && position > 0) "${TranscriptText.formatTime(position)} / ${TranscriptText.formatTime(duration)}"
                            else Formatters.formatDurationHms(duration),
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink
                        )
                        Text(
                            if (video != null) "  ·  YouTube" else "  ·  Recording",
                            fontSize = 13.sp, color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DockButton("Recording", Icons.Filled.GraphicEq, Modifier.weight(1f), onClick = onOpenRecording)
                DockButton("Transcript", Icons.Filled.Subject, Modifier.weight(1f), onClick = onTranscript)
                DockButton(
                    if (copied) "Copied" else "Copy", Icons.Filled.ContentCopy, Modifier.weight(1f),
                    accent = true, description = "Copy transcript", onClick = onCopyTranscript
                )
            }
        }
    }
}

@Composable
private fun DockButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    accent: Boolean = false,
    description: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (accent) AccentWash else SurfaceSunk,
        modifier = modifier.heightIn(min = 48.dp).then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (accent) Accent else Ink, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (accent) Accent else Ink, maxLines = 1)
        }
    }
}

/** Notes · Transcript · Ask. */
@Composable
internal fun NoteViewTabs(selected: NoteOpenView, onSelect: (NoteOpenView) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(SurfaceSunk).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        NoteOpenView.entries.forEach { view ->
            val on = view == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (on) SurfaceRaised else Color.Transparent)
                    .clickable { onSelect(view) }
                    .semantics { role = Role.Tab; this.selected = on }
                    .testTag("note_view_${view.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(view.label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Ink else InkSecondary)
            }
        }
    }
}

internal val NoteOpenView.label: String
    get() = when (this) {
        NoteOpenView.NOTES -> "Notes"
        NoteOpenView.TRANSCRIPT -> "Transcript"
        NoteOpenView.ASK -> "Ask"
    }

/** What the transcript view needs; the editor owns it so it survives switching views. */
internal class TranscriptViewState {
    var query by mutableStateOf("")
    var options by mutableStateOf(TranscriptCopyOptions())
}

/**
 * The transcript, as said, inside the note: find, copy all (plain, with times, with speakers,
 * tidied) and tap a line to hear it. [segments] null while loading.
 */
internal fun LazyListScope.noteTranscriptItems(
    segments: List<TranscriptSegment>?,
    speakers: List<Speaker>,
    state: TranscriptViewState,
    currentSegmentId: String?,
    copied: Boolean,
    onCopyAll: () -> Unit,
    onPlayAt: (Long) -> Unit
) {
    item(key = "transcript_tools") {
        Column(Modifier.padding(start = 8.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(SurfaceRaised)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = InkMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (state.query.isEmpty()) Text("Find in transcript", fontSize = 14.sp, color = InkMuted)
                        BasicTextField(
                            value = state.query,
                            onValueChange = { state.query = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, color = Ink),
                            cursorBrush = SolidColor(Accent),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Find in transcript" }
                        )
                    }
                    if (state.query.isNotEmpty()) {
                        Icon(
                            Icons.Filled.Close, contentDescription = "Clear search", tint = InkMuted,
                            modifier = Modifier.size(32.dp).clip(CircleShape).clickable { state.query = "" }.padding(6.dp)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onCopyAll,
                    enabled = !segments.isNullOrEmpty(),
                    shape = RoundedCornerShape(24.dp),
                    color = Accent,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("transcript_copy_all")
                ) {
                    Text(
                        if (copied) "Copied" else "Copy all",
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnInk,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val o = state.options
                CopyChip("Speakers", o.speakers) { state.options = o.copy(speakers = !o.speakers) }
                CopyChip("Times", o.times) { state.options = o.copy(times = !o.times) }
                CopyChip("Tidy", o.tidy) { state.options = o.copy(tidy = !o.tidy) }
            }
            Text(
                if (state.options.tidy) "Tidy drops ums and repeated words. The recording's words are never changed."
                else "Copies exactly what was said. Your notes stay as they are.",
                fontSize = 12.sp, color = InkMuted
            )
        }
    }
    when {
        segments == null -> item(key = "transcript_loading") {
            Text("Loading the transcript…", fontSize = 14.sp, color = InkMuted, modifier = Modifier.padding(start = 8.dp, top = 16.dp))
        }
        segments.isEmpty() -> item(key = "transcript_empty") {
            Text("There's no transcript for this recording yet.", fontSize = 14.sp, color = InkMuted, modifier = Modifier.padding(start = 8.dp, top = 16.dp))
        }
        else -> {
            val q = state.query.trim().lowercase()
            val order = segments.mapNotNull { it.speakerId ?: it.speakerName }.distinct()
            val shown = if (q.isEmpty()) segments else segments.filter { seg ->
                displayText(seg, state.options.tidy).lowercase().contains(q) ||
                    nameOf(seg, speakers)?.lowercase()?.contains(q) == true
            }
            if (shown.isEmpty()) item(key = "transcript_nomatch") {
                Text("Nothing said matches “${state.query.trim()}”.", fontSize = 14.sp, color = InkMuted, modifier = Modifier.padding(start = 8.dp, top = 16.dp))
            }
            items(shown, key = { "seg_" + it.id }) { seg ->
                TranscriptLine(
                    seg = seg,
                    name = nameOf(seg, speakers),
                    colourIndex = order.indexOf(seg.speakerId ?: seg.speakerName).coerceAtLeast(0),
                    tidy = state.options.tidy,
                    current = seg.id == currentSegmentId,
                    onPlay = { onPlayAt(seg.startMs) }
                )
            }
        }
    }
}

private fun nameOf(seg: TranscriptSegment, speakers: List<Speaker>): String? = TranscriptBlocks.speakerLabel(seg, speakers)

private fun displayText(seg: TranscriptSegment, tidy: Boolean): String =
    if (tidy) TranscriptText.tidy((seg.cleanedText?.takeIf { it.isNotBlank() && !seg.isUserEdited } ?: seg.text))
    else seg.text

@Composable
private fun CopyChip(label: String, on: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (on) AccentWash else SurfaceRaised,
        border = BorderStroke(1.dp, if (on) Accent.copy(alpha = 0.3f) else Line),
        modifier = Modifier.heightIn(min = 40.dp).semantics { selected = on }
    ) {
        Text(
            (if (on) "✓ " else "+ ") + label,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Accent else Ink,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun TranscriptLine(seg: TranscriptSegment, name: String?, colourIndex: Int, tidy: Boolean, current: Boolean, onPlay: () -> Unit) {
    val colour = when (colourIndex % 4) { 0 -> Accent; 1 -> Speaker2; 2 -> Speaker3; else -> Speaker4 }
    val text = displayText(seg, tidy)
    if (text.isBlank()) return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (current) AccentWash else Color.Transparent)
            .clickable(onClickLabel = "Play from here") { onPlay() }
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(colour), contentAlignment = Alignment.Center) {
            Text((name?.firstOrNull { it.isLetterOrDigit() } ?: '·').uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnInk)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (name != null) {
                    Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text("  ·  ", fontSize = 12.sp, color = InkFaint)
                }
                Text(TranscriptText.formatTime(seg.startMs), fontSize = 12.sp, color = Accent, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(2.dp))
            Text(text, fontSize = 15.sp, lineHeight = 23.sp, color = Ink)
        }
    }
}

/** Ask, answered only from this note and its recording. */
internal fun LazyListScope.noteAskItems(
    companionName: String,
    hint: String,
    suggestions: List<String>,
    onAsk: (String) -> Unit
) {
    item(key = "ask_panel") {
        var question by remember { mutableStateOf("") }
        val send = { question.trim().takeIf { it.isNotEmpty() }?.let { onAsk(it); question = "" } }
        Column(Modifier.padding(start = 8.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "$companionName answers only from this note and its recording, with the moment each answer came from.",
                fontSize = 13.sp, color = InkSecondary
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(SurfaceRaised)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (question.isEmpty()) Text(hint, fontSize = 15.sp, color = InkMuted)
                    BasicTextField(
                        value = question,
                        onValueChange = { question = it },
                        textStyle = TextStyle(fontSize = 15.sp, color = Ink),
                        cursorBrush = SolidColor(Accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Ask about this note" }.testTag("note_ask_field")
                    )
                }
                Surface(onClick = { send() }, shape = CircleShape, color = Accent, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Ask", tint = OnInk, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { s ->
                    Surface(
                        onClick = { onAsk(s) },
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceRaised,
                        border = BorderStroke(1.dp, Line),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(s, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp))
                    }
                }
            }
        }
    }
}

/** Questions worth asking first, by the note's space. */
internal fun askSuggestions(space: com.craftflowtechnologies.meetingmind.core.model.NotebookSpace): List<String> = when (space) {
    com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK -> listOf("What did I promise?", "What's still undecided?", "Who owns what?")
    com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH -> listOf("Which passages were read?", "What was the main point?", "What were we asked to do?")
    com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.LEARNING -> listOf("Explain the hardest part simply", "What will be on the exam?", "Give me a worked example")
    com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL -> listOf("What did I keep coming back to?", "What did I say I'd do?", "Sum this up in a line")
}

/** The small player that stays at the bottom while this note's recording is loaded. */
@Composable
internal fun NoteMiniPlayer(
    playback: PlaybackState,
    speakerLine: String?,
    askLabel: String,
    onToggle: () -> Unit,
    onAsk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playing = playback.phase == PlaybackPhase.PLAYING
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Ink,
        shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp).testTag("note_mini_player")
    ) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onToggle, shape = CircleShape, color = OnInk, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playing) "Pause recording" else "Play recording",
                        tint = Ink, modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${TranscriptText.formatTime(playback.positionMs)} / ${TranscriptText.formatTime(playback.durationMs)}",
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnInk
                )
                if (speakerLine != null) Text(speakerLine, fontSize = 12.sp, color = OnInk.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(onClick = onAsk, shape = RoundedCornerShape(22.dp), color = OnInk.copy(alpha = 0.14f), modifier = Modifier.heightIn(min = 44.dp)) {
                Text(askLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnInk, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp))
            }
        }
    }
}

/** "You usually go to the transcript for voice memos. Open them there from now on?" */
@Composable
internal fun OpenViewSuggestion(
    typeLabel: String,
    view: NoteOpenView,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(shape = RoundedCornerShape(20.dp), color = AccentWash, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "You usually go to the ${view.label.lowercase()} for ${typeLabel.lowercase()} notes. Open them there from now on?",
                fontSize = 15.sp, lineHeight = 22.sp, color = Ink
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(onClick = onAccept, shape = RoundedCornerShape(22.dp), color = Accent, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text("${view.label} first", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnInk) }
                }
                Surface(onClick = onDecline, shape = RoundedCornerShape(22.dp), color = SurfaceRaised, border = BorderStroke(1.dp, Line), modifier = Modifier.weight(1f).heightIn(min = 44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text("Keep notes first", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink) }
                }
            }
        }
    }
}
