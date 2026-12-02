package com.craftflowtechnologies.meetingmind.feature.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** The round play (or pause, while this recording plays) button that leads a row with a recording. */
@Composable
internal fun NoteRecordingPlayButton(title: String, playing: Boolean, onClick: () -> Unit) {
    val c = MM.colors
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(c.accentWash, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (playing) "Pause $title" else "Play $title" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = c.accent
        )
    }
}

/**
 * The "more" button at the end of a row with a recording. Opens a menu of what to do with the recording.
 * Each item calls one callback; the menu closes itself.
 */
@Composable
internal fun NoteRecordingMenu(
    title: String,
    onPlay: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenTranscript: () -> Unit,
    onOpenRecording: () -> Unit,
    onCopyTranscript: () -> Unit
) {
    val c = MM.colors
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Rounded.MoreVert, "Recording options for $title", tint = c.inkSecondary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.surfaceRaised, shape = MM.radius.card) {
            @Composable fun item(label: String, action: () -> Unit) = DropdownMenuItem(
                text = { Text(label, style = MM.type.body, color = c.ink) },
                onClick = { open = false; action() }
            )
            item("Play", onPlay)
            item("Open notes", onOpenNotes)
            item("Open transcript", onOpenTranscript)
            item("Open the recording page", onOpenRecording)
            item("Copy transcript", onCopyTranscript)
        }
    }
}
