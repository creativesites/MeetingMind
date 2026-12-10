package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.craftflowtechnologies.meetingmind.core.work.ZuriDial
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** What the dial sheet says about each choice. Pure, so it is checked without a screen. */
object ZuriDialCopy {
    const val TITLE = "How much Zuri does here"
    const val LOCKED_PROJECT = "You locked this project, so Zuri changes nothing here on its own."
    const val PAID = "Part of every paid plan"

    /** The small line under a choice, or null when the choice is simply available. */
    fun note(choice: ZuriDial, mayHandle: Boolean, locked: Boolean): String? = when {
        choice != ZuriDial.HANDLE -> null
        locked -> LOCKED_PROJECT
        !mayHandle -> PAID
        else -> null
    }
}

/**
 * The per-project dial. One tap sets it. "Handle safe things" opens the plans page for someone on
 * Free, and is not offered while the project is locked.
 */
@Composable
internal fun ZuriDialDialog(
    current: ZuriDial,
    mayHandle: Boolean,
    locked: Boolean,
    onDismiss: () -> Unit,
    onOpenPaywall: () -> Unit,
    onPick: (ZuriDial) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ZuriDialCopy.TITLE, style = MM.type.heading, color = MM.colors.ink) },
        text = {
            Column(Modifier.fillMaxWidth().testTag("zuri_dial")) {
                ZuriDial.entries.forEach { choice ->
                    val note = ZuriDialCopy.note(choice, mayHandle, locked)
                    val blocked = choice == ZuriDial.HANDLE && locked
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = !blocked) {
                                if (choice == ZuriDial.HANDLE && !mayHandle) onOpenPaywall() else onPick(choice)
                            }
                            .padding(vertical = MM.space.xs)
                            .testTag("zuri_dial_${choice.key}"),
                        verticalAlignment = Alignment.Top
                    ) {
                        RadioButton(selected = choice == current, onClick = null, enabled = !blocked, modifier = Modifier.padding(top = MM.space.xs, end = MM.space.s))
                        Column(Modifier.weight(1f)) {
                            Text(choice.label, style = MM.type.bodyStrong, color = if (blocked) MM.colors.inkMuted else MM.colors.ink)
                            Text(choice.line, style = MM.type.secondary, color = MM.colors.inkSecondary)
                            note?.let { Text(it, style = MM.type.caption, color = MM.colors.accent, modifier = Modifier.padding(top = MM.space.xs)) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/** Who may set "Handle safe things": every paid plan, closed testing, or when there is nothing to buy. */
object ZuriDialGate {
    fun mayHandle(context: android.content.Context): Boolean =
        com.craftflowtechnologies.meetingmind.ai.automation.AutopilotWorkspace.isUnlocked(context)
}
