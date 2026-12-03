package com.craftflowtechnologies.meetingmind.feature.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.tasks.Task
import com.craftflowtechnologies.meetingmind.core.tasks.TaskList
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.ui.mm.ListRow
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMChip
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.work.ProgressRing
import com.craftflowtechnologies.meetingmind.feature.work.LedgerCounts
import com.craftflowtechnologies.meetingmind.feature.work.LedgerFilter
import com.craftflowtechnologies.meetingmind.feature.work.LedgerRules
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/** Which tasks a surface shows: every task (the Tasks app) or only the Work space's (Work's Tasks). */
enum class TaskScope { ALL, WORK }

internal enum class PaneView(val label: String) { BOARD("Board"), LIST("List") }

internal enum class PaneChip(val label: String) {
    TODAY("Today"),
    NO_DATE("No date"),
    UPCOMING("Upcoming"),
    WAITING("Waiting on"),
    PROJECTS("By project")
}

/**
 * The Tasks view for Work: a summary, then a board (No date, Today, Upcoming, Waiting on, Done) or a
 * list (Today, No date, Upcoming, Waiting on, By project), scoped by [scope]. New tasks added here are
 * filed in Work, so they show here. Tapping a task calls [onOpenTask]; tapping a project calls
 * [onOpenList]. Uses the same [TasksViewModel] as the Tasks app, so both show the same data.
 */
@Composable
fun TasksPane(
    scope: TaskScope,
    onOpenTask: (String) -> Unit,
    onOpenList: (String) -> Unit,
    modifier: Modifier = Modifier,
    ledger: LedgerFilter? = null,
    onLedger: (LedgerFilter) -> Unit = {},
    ledgerTop: (@Composable (LedgerCounts, LedgerFilter, (LedgerFilter) -> Unit) -> Unit)? = null
) {
    val vm: TasksViewModel = viewModel()
    val ctx = rememberTaskCtx(vm)
    val coroutines = rememberCoroutineScope()
    var view by rememberSaveable { mutableStateOf(PaneView.BOARD) }
    var chip by rememberSaveable { mutableStateOf(PaneChip.TODAY) }
    var sheet by remember { mutableStateOf<TaskSheet?>(null) }
    val theirs by vm.commitmentsTheirs.collectAsState()
    LaunchedEffect(Unit) { vm.refreshCalendar() }

    val space = if (scope == TaskScope.WORK) "WORK" else null
    val rows = TaskViews.scoped(ctx.all, scope, ctx.lists)
    val lists = if (scope == TaskScope.WORK) ctx.lists.filter { it.space == "WORK" } else ctx.lists
    // Without a ledger (every scope but Work) the rows and commitments pass through unchanged.
    val shownRows = if (ledger == null) rows else LedgerRules.apply(rows, ledger, ctx.today, ctx.zone)
    val shownTheirs = if (ledger == null) theirs else LedgerRules.theirsFor(theirs, ledger)
    val topSlot: (@Composable () -> Unit)? = if (ledger != null && ledgerTop != null) {
        { ledgerTop(LedgerRules.counts(rows, theirs), ledger, onLedger) }
    } else null

    TasksPaneContent(
        rows = shownRows,
        ctx = ctx,
        lists = lists,
        theirs = shownTheirs,
        ledgerTop = topSlot,
        nowMs = vm.now(),
        view = view,
        onView = { view = it },
        chip = chip,
        onChip = { chip = it },
        onOpenTask = { onOpenTask(it.id) },
        onOpenList = onOpenList,
        onNew = { sheet = TaskSheet.QuickAdd(space = space) },
        onComplete = { task -> coroutines.launch { vm.toggleDone(task) } },
        onSchedule = { task -> sheet = TaskSheet.Date(listOf(task.id)) },
        onMove = { task, column ->
            if (column == BoardColumn.WAITING) {
                coroutines.launch { if (task.done) vm.toggleDone(task) }
                sheet = TaskSheet.Assign(listOf(task.id))
            } else {
                coroutines.launch { vm.moveToColumn(task, column) }
            }
        },
        onAdd = { column ->
            sheet = TaskSheet.QuickAdd(
                space = space,
                defaultDay = when (column) {
                    BoardColumn.TODAY -> ctx.today
                    BoardColumn.UPCOMING -> ctx.today.plusDays(1)
                    else -> null
                }
            )
        },
        modifier = modifier
    )

    TaskSheetHost(
        vm = vm,
        ctx = ctx,
        sheet = sheet,
        onDismiss = { sheet = null },
        onCreatedList = onOpenList
    )
}

/**
 * The stateless body of the Tasks view: the summary, the Board/List switch, and the chosen view. Everything it
 * shows comes from its parameters, so a test can render it with fixtures and no ViewModel.
 */
@Composable
internal fun TasksPaneContent(
    rows: List<Task>,
    ctx: TaskCtx,
    lists: List<TaskList>,
    theirs: List<ItemEntity>,
    nowMs: Long,
    view: PaneView,
    onView: (PaneView) -> Unit,
    chip: PaneChip,
    onChip: (PaneChip) -> Unit,
    onOpenTask: (Task) -> Unit,
    onOpenList: (String) -> Unit,
    onNew: () -> Unit,
    onComplete: (Task) -> Unit,
    onSchedule: (Task) -> Unit,
    onMove: (Task, BoardColumn) -> Unit,
    onAdd: (BoardColumn) -> Unit,
    modifier: Modifier = Modifier,
    ledgerTop: (@Composable () -> Unit)? = null
) {
    val colors = MM.colors
    val today = ctx.today
    val zone = ctx.zone
    val nothingSelected = emptySet<String>()
    val open = TaskViews.open(rows)
    val dueNow = TaskViews.dueToday(rows, today, zone)
    val overdue = TaskViews.pastDue(rows, today, zone).size
    val (doneToday, totalToday) = TaskViews.dayProgress(rows, today, zone)

    Column(modifier.fillMaxSize()) {
        ledgerTop?.invoke()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = MM.space.l),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MM.space.m)
        ) {
            ProgressRing(done = doneToday, total = totalToday, size = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(TaskViews.count(open.size, "open task"), style = MM.type.heading, color = colors.ink)
                Text(
                    listOfNotNull(
                        if (dueNow.isEmpty()) "Nothing due today" else "${dueNow.size} due today",
                        if (overdue > 0) "$overdue overdue" else null
                    ).joinToString(" · "),
                    style = MM.type.secondary,
                    color = if (overdue > 0) colors.warning else colors.inkSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            PrimaryButton(text = "New", onClick = onNew, leadingIcon = Icons.Rounded.Add)
        }
        Spacer(Modifier.height(MM.space.s))
        // The view switch is text, not a pill bar: the Work tabs at the bottom are the primary navigation.
        QuietSwitch(
            options = PaneView.entries.map { it.label },
            selectedIndex = view.ordinal,
            onSelect = { onView(PaneView.entries[it]) },
            modifier = Modifier.padding(horizontal = MM.space.l)
        )
        HorizontalDivider(color = colors.lineSoft, thickness = MMSize.hairline)

        if (view == PaneView.BOARD) {
            TaskBoardView(
                columns = TaskBoard.columns(rows, today, zone, nowMs),
                ctx = ctx,
                onOpen = onOpenTask,
                onComplete = onComplete,
                onMove = onMove,
                onAdd = onAdd,
                modifier = Modifier.weight(1f).padding(top = MM.space.s)
            )
        } else Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = MM.space.l)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = MM.space.m).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MM.space.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaneChip.entries.forEach { option ->
                    MMChip(option.label, selected = chip == option, onClick = { onChip(option) })
                }
            }
            Spacer(Modifier.height(MM.space.s))

            when (chip) {
                PaneChip.TODAY -> {
                    if (dueNow.isEmpty()) {
                        EmptyLine("Nothing dated today.")
                    } else {
                        TaskRows(
                            tasks = dueNow,
                            ctx = ctx,
                            selection = nothingSelected,
                            onOpen = onOpenTask,
                            onComplete = onComplete,
                            onSchedule = onSchedule,
                            onToggleSelect = { }
                        )
                    }
                }
                PaneChip.NO_DATE -> {
                    val undated = open.filter { TaskViews.dayOf(it, zone) == null && !it.waitingOn }
                    if (undated.isEmpty()) EmptyLine("Every open task has a date.")
                    TaskRows(
                        tasks = undated,
                        ctx = ctx,
                        selection = nothingSelected,
                        onOpen = onOpenTask,
                        onComplete = onComplete,
                        onSchedule = onSchedule,
                        onToggleSelect = { }
                    )
                }
                PaneChip.UPCOMING -> {
                    val groups = TaskViews.groupUpcoming(rows, today, zone)
                    if (groups.isEmpty()) EmptyLine("Nothing dated after today.")
                    groups.forEach { (day, items) ->
                        GroupLabel(title = if (day == null) "Later" else TaskViews.dayLabel(day, today), count = items.size)
                        TaskRows(
                            tasks = items,
                            ctx = ctx,
                            selection = nothingSelected,
                            onOpen = onOpenTask,
                            onComplete = onComplete,
                            onSchedule = onSchedule,
                            onToggleSelect = { }
                        )
                    }
                }
                PaneChip.WAITING -> {
                    val waiting = TaskViews.waiting(rows)
                    if (waiting.isEmpty() && theirs.isEmpty()) EmptyLine("Nothing is waiting on someone else.")
                    TaskRows(
                        tasks = waiting,
                        ctx = ctx,
                        selection = nothingSelected,
                        onOpen = onOpenTask,
                        onComplete = onComplete,
                        onSchedule = onSchedule,
                        onToggleSelect = { }
                    )
                    if (theirs.isNotEmpty()) {
                        GroupLabel(title = "Owed to you", count = theirs.size)
                        theirs.forEach { item -> CommitmentRow(item, ctx) }
                    }
                }
                PaneChip.PROJECTS -> {
                    if (lists.isEmpty()) EmptyLine("No lists yet.")
                    lists.forEach { list ->
                        val inList = rows.filter { it.listId == list.id && it.parentId == null }
                        ListRow(
                            title = list.name,
                            meta = "${inList.count { !it.done }} open",
                            leading = {
                                Box(Modifier.size(10.dp).background(projectColor(list.id), MM.radius.small))
                            },
                            onClick = { onOpenList(list.id) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(MM.space.xl))
        }
    }
}

/** A quiet, text-only switch: two labels with an underline under the chosen one. Targets are 48 dp tall. */
@Composable
private fun QuietSwitch(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MM.colors
    Row(modifier.fillMaxWidth().heightIn(min = MMSize.minTouch), horizontalArrangement = Arrangement.spacedBy(MM.space.l)) {
        options.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            Column(
                Modifier
                    .heightIn(min = MMSize.minTouch)
                    .clickable(role = Role.Tab, onClick = { onSelect(i) })
                    .semantics { this.selected = selected }
                    .padding(horizontal = MM.space.xs),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    label,
                    style = if (selected) MM.type.bodyStrong else MM.type.secondary,
                    color = if (selected) colors.ink else colors.inkMuted
                )
                Box(Modifier.padding(top = MM.space.xs).height(2.dp).width(if (selected) 24.dp else 0.dp).background(if (selected) colors.accent else Color.Transparent, MM.radius.pill))
            }
        }
    }
}

/** One quiet line where a list is empty. */
@Composable
private fun EmptyLine(text: String) {
    Text(text, style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.padding(vertical = MM.space.s))
}
