package com.craftflowtechnologies.meetingmind.feature.circles2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.Circles2
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesListState
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesResult
import com.craftflowtechnologies.meetingmind.core.circles2.MeetingParts
import com.craftflowtechnologies.meetingmind.core.circles2.SermonParts
import com.craftflowtechnologies.meetingmind.core.circles2.ShareBridge
import com.craftflowtechnologies.meetingmind.core.circles2.ShareKind
import com.craftflowtechnologies.meetingmind.core.circles2.SharePayload
import com.craftflowtechnologies.meetingmind.core.circles2.ShareTarget
import com.craftflowtechnologies.meetingmind.core.circles2.SharedThing
import com.craftflowtechnologies.meetingmind.core.circles2.share
import com.craftflowtechnologies.meetingmind.core.circles2.shareKindOf
import com.craftflowtechnologies.meetingmind.core.circles2.takes
import com.craftflowtechnologies.meetingmind.core.devotional.DailyDevotional
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.ui.mm.EmptyState
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMChip
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/** What is being shared into circles. */
sealed interface ShareSource {
    data class Devotional(val daily: DailyDevotional) : ShareSource
    data class FromNote(val note: Note) : ShareSource
}

/**
 * Shares a devotional or a note with one or more circles (the approved "Share a devotional" sheet). The whole
 * thing goes as words others can keep: a devotional as a devotional, a meeting with its summary, actions and,
 * if chosen, transcript (the recording itself never leaves the phone), a note as a note. Only circles that take
 * this kind are offered. Journal pages are never shared.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareToCirclesSheet(
    source: ShareSource,
    onDismiss: () -> Unit,
    onNavigateCreateCircle: () -> Unit,
    onShared: (where: String) -> Unit,
    preselectCircleId: String? = null
) {
    val c = MM.colors
    val context = LocalContext.current
    val repo = remember { Circles2.repository(context) }
    val bridge = remember { ShareBridge(context) }
    val circlesState by repo.circles().collectAsState(CirclesListState.Loading)
    val scope = rememberCoroutineScope()

    // A daily devotional picked from the notes list is shared as a devotional, with a devotional's choices.
    if (source is ShareSource.FromNote && shareKindOf(source.note) == ShareKind.Devotional) {
        var daily by remember(source.note.id) { mutableStateOf<DailyDevotional?>(null) }
        LaunchedEffect(source.note.id) {
            daily = com.craftflowtechnologies.meetingmind.core.devotional.DevotionalRepository(context).byId(source.note.id)
        }
        daily?.let { ShareToCirclesSheet(ShareSource.Devotional(it), onDismiss, onNavigateCreateCircle, onShared, preselectCircleId) }
        return
    }

    val kind: ShareKind? = when (source) {
        is ShareSource.Devotional -> ShareKind.Devotional
        is ShareSource.FromNote -> shareKindOf(source.note)
    }
    val title = when (source) {
        is ShareSource.Devotional -> source.daily.devotional.title
        is ShareSource.FromNote -> source.note.title.ifBlank { source.note.workflow.displayName }
    }

    var selected by remember { mutableStateOf(setOfNotNull(preselectCircleId)) }
    var whole by remember { mutableStateOf(true) }
    var withRecording by remember { mutableStateOf(false) }
    var withVoice by remember { mutableStateOf(true) }
    var parts by remember { mutableStateOf(MeetingParts()) }
    var sermonParts by remember { mutableStateOf(SermonParts()) }
    var target by remember { mutableStateOf(ShareTarget.Updates) }
    var note by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var hasRecording by remember { mutableStateOf(false) }
    LaunchedEffect(source) { if (source is ShareSource.Devotional) hasRecording = bridge.hasRecording(source.daily) }

    CircleSheet(onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                Text(
                    when (kind) { ShareKind.Devotional -> "Share a devotional"; ShareKind.Meeting -> "Share a meeting"; ShareKind.Sermon -> "Share a sermon"; null -> "Can't share this"; else -> "Share with circles" },
                    style = MM.type.title.copy(fontWeight = FontWeight.Bold), color = c.ink
                )
                Text(title, style = MM.type.secondary, color = c.inkSecondary, maxLines = 1)
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = c.inkSecondary) }
        }
        if (kind == null) {
            Text("Journal pages stay yours. They can't be shared to a circle.", style = MM.type.body, color = c.inkSecondary)
            return@CircleSheet
        }
        when (val state = circlesState) {
            CirclesListState.Loading -> StatusLine(StatusKind.Info, "Loading your circles…")
            CirclesListState.NotConnected -> EmptyState(
                title = "Circles isn't connected yet",
                body = "Sharing will work once Circles is set up on this phone.",
                illustration = { Icon(Icons.Rounded.Groups, null, tint = c.inkMuted) }
            )
            is CirclesListState.Ready -> {
                val eligible = state.circles.filter { it.takes(kind) }
                if (eligible.isEmpty()) {
                    NoCirclesForShare(kind) { onDismiss(); onNavigateCreateCircle() }
                    return@CircleSheet
                }
                // The chosen circles, never empty: this circle (or the first) until the person picks.
                val picked = selected.filter { id -> eligible.any { it.id == id } }.toSet().ifEmpty { setOf(eligible.first().id) }
                Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    SectionHeader("Circles")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                        eligible.forEach { circle ->
                            MMChip(circle.name, circle.id in picked, {
                                selected = if (circle.id in picked) (picked - circle.id).ifEmpty { picked } else picked + circle.id
                            })
                        }
                    }
                    val skipped = state.circles.size - eligible.size
                    if (skipped > 0) Text(
                        "$skipped of your circles don't take ${kind.label.lowercase()}s, so they aren't listed.",
                        style = MM.type.caption, color = c.inkMuted
                    )

                    SectionHeader("What goes")
                    when (kind) {
                        ShareKind.Devotional -> {
                            SwitchRow("The whole devotional", if (whole) "Passage, reflection, prayer and the rest" else "The passage and the reflection only", whole) { whole = it }
                            SwitchRow(
                                "My recording",
                                when { !hasRecording -> "Record it first on the devotional page"; target == ShareTarget.Chat -> "Only in Updates"; else -> "They hear it in your phone's recording" },
                                withRecording && hasRecording && target == ShareTarget.Updates, enabled = hasRecording && target == ShareTarget.Updates
                            ) { withRecording = it }
                            SwitchRow("My voice settings", "Their phone reads it in the voice you chose", withVoice) { withVoice = it }
                        }
                        ShareKind.Sermon -> {
                            Text("The passage, the main message, key points, quotes, application, prayer points and questions.", style = MM.type.secondary, color = c.inkSecondary)
                            SwitchRow("My own notes", "What you wrote under it", sermonParts.myNotes) { sermonParts = sermonParts.copy(myNotes = it) }
                            SwitchRow("Transcript", "Every word that was preached", sermonParts.transcript) { sermonParts = sermonParts.copy(transcript = it) }
                            Text("Your response and your prayer are never shared, and the recording stays on your phone.", style = MM.type.caption, color = c.inkMuted)
                        }
                        ShareKind.Meeting -> {
                            SwitchRow("Summary", null, parts.summary) { parts = parts.copy(summary = it) }
                            SwitchRow("Actions", null, parts.actions) { parts = parts.copy(actions = it) }
                            SwitchRow("Transcript", "Every word, with who said it", parts.transcript) { parts = parts.copy(transcript = it) }
                            Text("The recording stays on your phone. Only the words are shared.", style = MM.type.caption, color = c.inkMuted)
                            if ((source as? ShareSource.FromNote)?.note?.workflow == RecordingType.CONSULTATION) {
                                StatusLine(StatusKind.Warning, "This is a consultation. Share it only with people allowed to see it.")
                            }
                        }
                        else -> Text("The words of the note. Photos and recordings stay on your phone.", style = MM.type.secondary, color = c.inkSecondary)
                    }
                    if ((source as? ShareSource.FromNote)?.note?.isPrivate == true) {
                        StatusLine(StatusKind.Warning, "This note is marked private. Share it only if you mean to.")
                    }

                    SectionHeader("Where")
                    Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                        MMChip("Updates", target == ShareTarget.Updates, { target = ShareTarget.Updates })
                        MMChip("Chat", target == ShareTarget.Chat, { target = ShareTarget.Chat })
                    }
                    CircleField(note, { note = it.take(2000) }, "Add a note (optional)", minLines = 2)
                }
                errors.forEach { StatusLine(StatusKind.Error, it) }
                val chosen: List<Circle> = eligible.filter { it.id in picked }
                val label = if (chosen.size == 1) chosen.first().name else "${chosen.size} circles"
                PrimaryButton(
                    if (sending) "Sharing…" else "Share with $label",
                    onClick = {
                        sending = true; errors = emptyList()
                        scope.launch {
                            val thing: SharedThing? = when (source) {
                                is ShareSource.Devotional -> bridge.fromDevotional(source.daily, whole, withVoice)
                                is ShareSource.FromNote -> bridge.fromNote(source.note.id, parts, sermonParts)
                            }
                            if (thing == null) { errors = listOf("Couldn't read it to share. Please try again."); sending = false; return@launch }
                            if (thing is SharedThing.Sermon && thing.isEmpty) {
                                errors = listOf("This sermon has no notes to share yet."); sending = false; return@launch
                            }
                            if (thing is SharedThing.Meeting && thing.summary.isEmpty() && thing.actions.isEmpty() && thing.transcript == null) {
                                errors = listOf("Choose at least one part to share."); sending = false; return@launch
                            }
                            val recording = if (source is ShareSource.Devotional && withRecording && hasRecording && target == ShareTarget.Updates) bridge.recordingOf(source.daily) else null
                            val outcomes = repo.share(chosen, thing, note, recording, target)
                            sending = false
                            val failed = outcomes.filter { it.result is CirclesResult.Err }
                            val okNames = outcomes.filter { it.result is CirclesResult.Ok }.mapNotNull { o -> chosen.firstOrNull { it.id == o.circleId }?.name }
                            if (failed.isEmpty()) {
                                onShared(if (okNames.size == 1) okNames.first() else "${okNames.size} circles")
                                onDismiss()
                            } else {
                                // Keep the sheet open on the ones that failed, so a retry doesn't post twice to the others.
                                selected = failed.map { it.circleId }.toSet()
                                errors = failed.map { o ->
                                    val name = chosen.firstOrNull { it.id == o.circleId }?.name ?: "A circle"
                                    "$name: ${(o.result as CirclesResult.Err).failure.message}"
                                } + listOfNotNull(okNames.takeIf { it.isNotEmpty() }?.let { "Shared with ${it.joinToString()}." })
                            }
                        }
                    },
                    enabled = !sending && chosen.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Up to ${SharePayload.MAX_BYTES / 1_000_000} MB of words. Members can keep their own copy.", style = MM.type.caption, color = c.inkMuted)
            }
        }
    }
}
