package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.craftflowtechnologies.meetingmind.feature.tasks.TaskScope
import com.craftflowtechnologies.meetingmind.feature.tasks.TasksPane

/**
 * Work › Tasks is the app-wide task manager, scoped to Work, shown as a two-sided ledger: a balance of
 * what the person owes and what is owed to them, an Everything, You owe, Owed to you switch, and date chips.
 * The rows and grouping come from feature/tasks/TasksPane.kt; this file names the scope and the ledger header.
 */
@Composable
internal fun WorkTasksPane(
    onOpenTask: (String) -> Unit,
    onOpenList: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var side by rememberSaveable { mutableStateOf(LedgerSide.EVERYTHING) }
    var chip by rememberSaveable { mutableStateOf(LedgerChip.ALL) }
    TasksPane(
        scope = TaskScope.WORK,
        onOpenTask = onOpenTask,
        onOpenList = onOpenList,
        modifier = modifier,
        ledger = LedgerFilter(side, chip),
        onLedger = { side = it.side; chip = it.chip },
        ledgerTop = { counts, filter, change -> AliveTasksLedgerHeader(counts, filter, change) }
    )
}
