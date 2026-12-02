package com.craftflowtechnologies.meetingmind.feature.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptText
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * "Pick up where you left off": the paused recording at the top of the library. Dark card; the body opens the note,
 * the round button resumes playback at [positionMs].
 */
@Composable
internal fun NotesContinueCard(
    title: String,
    typeLabel: String,
    positionMs: Long,
    durationMs: Long,
    onOpen: () -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val at = TranscriptText.formatTime(positionMs)
    val total = TranscriptText.formatTime(durationMs)
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = MM.space.xs)
            .background(c.ink, MM.radius.card)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = MM.space.m, vertical = MM.space.m)
    ) {
        Text(
            "PICK UP WHERE YOU LEFT OFF",
            style = MM.type.caption,
            color = c.onInk.copy(alpha = 0.7f)
        )
        Row(Modifier.padding(top = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MM.type.bodyStrong, color = c.onInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "$typeLabel · $at of $total",
                    style = MM.type.secondary,
                    color = c.onInk.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(MM.space.m))
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(c.accent, CircleShape)
                    .clickable(role = Role.Button, onClick = onResume)
                    .semantics { contentDescription = "Resume $title at $at" },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = c.onAccent)
            }
        }
        // Progress through the recording.
        Box(
            Modifier
                .padding(top = MM.space.s)
                .fillMaxWidth()
                .height(3.dp)
                .background(c.onInk.copy(alpha = 0.2f), CircleShape)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(3.dp)
                    .background(c.accent, CircleShape)
            )
        }
    }
}
