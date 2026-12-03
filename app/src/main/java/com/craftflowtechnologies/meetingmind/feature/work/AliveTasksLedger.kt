package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.tasks.Task
import com.craftflowtechnologies.meetingmind.feature.tasks.TaskViews
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSegmented
import com.craftflowtechnologies.meetingmind.feature.work.alive.BalanceBeam
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.time.LocalDate
import java.time.ZoneId

/** Whose promises the Work ledger shows: all, the ones the person owes, or the ones owed to them. */
enum class LedgerSide(val label: String) { EVERYTHING("Everything"), YOU_OWE("You owe"), OWED_TO_YOU("Owed to you") }

/** The date chip on the Work ledger. ALL is no date filter. */
enum class LedgerChip(val label: String) { ALL("All"), LATE("Late"), DUE_TODAY("Due today"), THIS_WEEK("This week") }

/** The ledger's selection. Null in TasksPane means no ledger: the pane looks and behaves as before. */
data class LedgerFilter(val side: LedgerSide = LedgerSide.EVERYTHING, val chip: LedgerChip = LedgerChip.ALL)

/** The two sides of the balance, counted from open tasks and Waiting-on commitments. */
data class LedgerCounts(val youOwe: Int, val owedToYou: Int)

/**
 * The ledger's rules, all reusing [TaskViews]. "You owe" is an open task the person owes (not waiting on
 * someone). "Owed to you" is a task waiting on someone, plus the commitments other people owe the person.
 */
object LedgerRules {

    fun counts(rows: List<Task>, theirs: List<ItemEntity>): LedgerCounts = LedgerCounts(
        youOwe = TaskViews.open(rows).count { !it.waitingOn },
        owedToYou = TaskViews.waiting(rows).size + theirs.size
    )

    /** The task rows for [filter]: the side first, then the date chip. */
    fun apply(rows: List<Task>, filter: LedgerFilter, today: LocalDate, zone: ZoneId): List<Task> {
        val bySide = when (filter.side) {
            LedgerSide.EVERYTHING -> rows
            LedgerSide.YOU_OWE -> rows.filter { !it.waitingOn }
            LedgerSide.OWED_TO_YOU -> rows.filter { it.waitingOn }
        }
        return when (filter.chip) {
            LedgerChip.ALL -> bySide
            LedgerChip.LATE -> TaskViews.pastDue(bySide, today, zone)
            LedgerChip.DUE_TODAY -> TaskViews.dueToday(bySide, today, zone)
            LedgerChip.THIS_WEEK -> {
                val days = TaskViews.week(today).toSet()
                TaskViews.open(bySide).filter { TaskViews.dayOf(it, zone) in days }
            }
        }
    }

    /** Commitments other people owe the person. They have no date chip, so they show only with All. */
    fun theirsFor(theirs: List<ItemEntity>, filter: LedgerFilter): List<ItemEntity> =
        if (filter.side == LedgerSide.YOU_OWE || filter.chip != LedgerChip.ALL) emptyList() else theirs
}

/**
 * The ledger header above the Work tasks: a balance beam with the two counts, the Everything / You owe /
 * Owed to you switch, and the date chips. Taps report a new [LedgerFilter] through [onFilter].
 */
@Composable
fun AliveTasksLedgerHeader(
    counts: LedgerCounts,
    filter: LedgerFilter,
    onFilter: (LedgerFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    Column(modifier.fillMaxWidth().padding(horizontal = MM.space.l)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(counts.youOwe.toString(), style = MM.type.title, color = c.accent)
                Text("You owe", style = MM.type.secondary, color = c.inkSecondary)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(counts.owedToYou.toString(), style = MM.type.title, color = c.warning)
                Text("Owed to you", style = MM.type.secondary, color = c.inkSecondary)
            }
        }
        BalanceBeam(
            left = counts.youOwe,
            right = counts.owedToYou,
            leftColor = c.accent,
            rightColor = c.warning
        )
        Spacer(Modifier.height(MM.space.s))
        AliveSegmented(
            labels = LedgerSide.entries.map { it.label },
            selected = filter.side.ordinal,
            onSelect = { onFilter(filter.copy(side = LedgerSide.entries[it])) }
        )
        Spacer(Modifier.height(MM.space.s))
        AliveChipRow(sidePadding = 0.dp) {
            LedgerChip.entries.forEach { option ->
                AliveChip(
                    label = option.label,
                    onClick = { onFilter(filter.copy(chip = option)) },
                    tone = if (filter.chip == option) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL
                )
            }
        }
    }
}
