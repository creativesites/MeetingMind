package com.craftflowtechnologies.meetingmind.feature.meetingdetail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ai.pipeline.TranscriptRedo
import kotlinx.coroutines.launch

/**
 * Asks how to transcribe a recording again: on this phone, or with internet AI. A way that isn't
 * available (no audio, confidential, no connection) is shown with the reason instead of hidden, so
 * the person knows why. [onStarted] runs once the redo is queued; the caller opens the progress
 * screen.
 */
@Composable
fun RedoTranscriptDialog(
    meetingId: String,
    onDismiss: () -> Unit,
    onStarted: (TranscriptRedo.Engine) -> Unit,
    preferred: TranscriptRedo.Engine? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var availability by remember(meetingId) { mutableStateOf<TranscriptRedo.Availability?>(null) }
    var choice by remember(meetingId) { mutableStateOf<TranscriptRedo.Engine?>(null) }
    var starting by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(meetingId) {
        val a = TranscriptRedo.availability(context, meetingId)
        availability = a
        choice = listOfNotNull(preferred, TranscriptRedo.Engine.INTERNET, TranscriptRedo.Engine.THIS_PHONE)
            .firstOrNull { a.blockedFor(it) == null }
    }

    AlertDialog(
        onDismissRequest = { if (!starting) onDismiss() },
        modifier = Modifier.testTag("redo_transcript_dialog"),
        title = { Text("Redo the transcript?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Transcribes the recording again and rewrites its notes. Changes you made to the transcript, " +
                        "notes and action items are replaced. A title you gave it is kept.",
                    style = MaterialTheme.typography.bodyMedium
                )
                val a = availability
                if (a == null) {
                    CircularProgressIndicator(Modifier.padding(8.dp))
                } else {
                    EngineOption(
                        title = "With internet AI",
                        detail = "Usually the most accurate, especially with several speakers, accents or a noisy room. The audio is sent to Google's AI.",
                        blocked = a.internet,
                        selected = choice == TranscriptRedo.Engine.INTERNET,
                        tag = "redo_internet",
                        onSelect = { choice = TranscriptRedo.Engine.INTERNET }
                    )
                    EngineOption(
                        title = "On this phone",
                        detail = "Private: the audio never leaves your phone. Uses your offline speech model.",
                        blocked = a.phone,
                        selected = choice == TranscriptRedo.Engine.THIS_PHONE,
                        tag = "redo_phone",
                        onSelect = { choice = TranscriptRedo.Engine.THIS_PHONE }
                    )
                }
                failure?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            val engine = choice
            TextButton(
                enabled = engine != null && !starting,
                modifier = Modifier.testTag("redo_confirm"),
                onClick = {
                    if (engine == null) return@TextButton
                    starting = true
                    scope.launch {
                        val blocked = TranscriptRedo.start(context, meetingId, engine)
                        starting = false
                        if (blocked == null) onStarted(engine) else failure = TranscriptRedo.explain(blocked)
                    }
                }
            ) { Text(if (starting) "Starting…" else "Redo transcript") }
        },
        dismissButton = { TextButton(enabled = !starting, onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EngineOption(
    title: String,
    detail: String,
    blocked: TranscriptRedo.Blocked?,
    selected: Boolean,
    tag: String,
    onSelect: () -> Unit
) {
    val enabled = blocked == null
    val scheme = MaterialTheme.colorScheme
    OutlinedCard(
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) scheme.onSurface else scheme.onSurface.copy(alpha = 0.38f)
            )
            Text(
                if (blocked == null) detail else TranscriptRedo.explain(blocked),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
