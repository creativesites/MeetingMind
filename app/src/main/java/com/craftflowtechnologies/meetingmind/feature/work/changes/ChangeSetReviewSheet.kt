package com.craftflowtechnologies.meetingmind.feature.work.changes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * The review sheet for a stored change set: one checkbox per change, each with its label and where it
 * came from. Nothing is written until "Apply"; after that, "Undo all" puts everything back. Used by the
 * wrap-up ("Zuri suggests N updates") and the Friday sweep.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeSetReviewSheet(
    title: String,
    set: ChangeSet,
    appliedCount: Int?,
    onApply: (Set<String>) -> Unit,
    onUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember(set.id) { mutableStateOf(set.changes.map { it.id }.toSet()) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MM.colors.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(bottom = MM.space.l)) {
            Text(title, style = MM.type.title, color = MM.colors.ink)
            Text(
                if (appliedCount == null) "Nothing changes until you tap Apply. Untick anything you don't want."
                else "Applied $appliedCount. Undo puts everything back.",
                style = MM.type.secondary, color = MM.colors.inkSecondary,
                modifier = Modifier.padding(top = MM.space.xs, bottom = MM.space.s)
            )
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(set.changes, key = { it.id }) { change ->
                    ChangeRow(
                        change = change,
                        checked = change.id in selected,
                        enabled = appliedCount == null,
                        onToggle = { on -> selected = if (on) selected + change.id else selected - change.id }
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = MM.space.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                if (appliedCount == null) {
                    TextButton(onClick = onDismiss) { Text("Not now", color = MM.colors.inkSecondary) }
                    Button(onClick = { onApply(selected) }, enabled = selected.isNotEmpty()) {
                        Text("Apply ${selected.size}")
                    }
                } else {
                    TextButton(onClick = onUndo) { Text("Undo all", color = MM.colors.accent) }
                    TextButton(onClick = onDismiss) { Text("Done", color = MM.colors.ink) }
                }
            }
        }
    }
}

@Composable
private fun ChangeRow(change: Change, checked: Boolean, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = MM.space.xs), verticalAlignment = Alignment.Top) {
        Checkbox(checked = checked, onCheckedChange = onToggle, enabled = enabled)
        Column(Modifier.padding(start = MM.space.xs).padding(top = MM.space.s)) {
            Text(change.label, style = MM.type.body, color = MM.colors.ink)
            Text(change.source.label, style = MM.type.caption, color = MM.colors.inkMuted)
        }
    }
}
