package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.ui.mm.NoteTranscriptStatus
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCardShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveDot
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveKindPill
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveRise
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors

/*
 * AliveNotes: one note in the day list. An audio note carries its waveform, a play affordance that opens it, and a
 * shimmer while it is being written. A typed note has no waveform and reads as text. A failed note offers Try again.
 * Long-press selects; in selection mode a tap toggles.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AliveNotesNoteCard(
    item: WorkNoteItem,
    now: Long,
    project: String?,
    color: Color,
    index: Int,
    selecting: Boolean,
    isSelected: Boolean,
    actions: NotesActions,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val audio = item.hasRecording
    val processing = item.transcript == NoteTranscriptStatus.Processing
    val failed = item.transcript == NoteTranscriptStatus.Failed
    Column(
        modifier
            .fillMaxWidth()
            .aliveRise(index)
            .shadow(if (c.isDark) 0.dp else 10.dp, AliveCardShape, ambientColor = c.ink.copy(alpha = 0.06f), spotColor = c.ink.copy(alpha = 0.10f))
            .clip(AliveCardShape)
            .background(if (isSelected) c.accentWash else c.surfaceRaised)
            .border(1.dp, if (isSelected) c.accent else c.lineSoft, AliveCardShape)
            .semantics { selected = isSelected }
            .combinedClickable(
                role = Role.Button,
                onClick = { if (selecting) actions.onSelect(item) else actions.onOpen(item) },
                onLongClick = { actions.onSelect(item) }
            )
            .padding(16.dp)
    ) {
        val lengthLine = if (audio) noteLengthLine(item) else null
        if (audio) AliveNoteWaveform(item.id, color, keyMoments = if (lengthLine != null) item.keyMoments else emptyList())

        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AliveDot(color, size = 8.dp)
                    Text(
                        project ?: item.workflow.displayName, color = aliveInk(color), fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    item.displayTitle, color = c.ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)
                )
                if (item.preview.isNotBlank()) {
                    Text(
                        item.preview, color = c.inkSecondary, fontSize = 13.sp, lineHeight = 19.sp,
                        maxLines = if (audio) 2 else 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (lengthLine != null) {
                    Text(
                        lengthLine, color = c.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
            if (audio && !selecting) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(color).clickable(role = Role.Button) { actions.onOpen(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, "Open ${item.displayTitle} to play", tint = WorkAliveColors.OnScene, modifier = Modifier.size(20.dp))
                }
            }
        }

        if (processing) AliveNoteShimmer(color, Modifier.fillMaxWidth().padding(top = 12.dp))

        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (item.openTasks > 0) {
                AliveKindPill(if (item.openTasks == 1) "1 open task" else "${item.openTasks} open tasks", c.accent)
            }
            if (processing) AliveKindPill("Writing your notes", c.accent)
            if (failed) AliveKindPill("Didn't finish", c.danger)
            Spacer(Modifier.weight(1f))
            Text(noteTimeLabel(item.at, now), color = c.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (selecting) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    if (isSelected) Icon(Icons.Rounded.Check, "Selected", tint = c.accent)
                }
            } else {
                AliveNotesMenu(item, actions, tint = c.inkMuted)
            }
        }

        if (failed && !selecting) {
            AliveRowAction("Try again", { actions.onOpen(item) }, Modifier.padding(top = 6.dp), filled = true)
        }
    }
}
