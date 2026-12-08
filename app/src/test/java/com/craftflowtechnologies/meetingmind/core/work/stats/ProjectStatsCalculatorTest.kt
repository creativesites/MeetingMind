package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectStatsCalculatorTest {
    private val names = mapOf("priya" to "Priya")
    private val p = project()

    private fun compute(tasks: List<StatTask>, items: List<StatItem> = emptyList()) =
        ProjectStatsCalculator.compute(NOW, UTC_ZONE, p, tasks, items, names)

    @Test
    fun scopeDoneAndPercentCountOnlyThisProject() {
        val tasks = listOf(
            task("t1", doneAt = ms(day(12, 7))),
            task("t2", doneAt = ms(day(12, 1))),
            task("t3", dueAt = ms(day(12, 5))),
            task("t4", ownerId = "priya", dueAt = ms(day(12, 10))),
            task("t5", ownerId = "priya"),
            task("other", projectId = "q")
        )
        val s = compute(tasks)
        assertEquals(5, s.scope)
        assertEquals(2, s.done)
        assertEquals(40, s.percent)
        assertEquals(3, s.openTasks)
        assertEquals(1, s.overdue)
    }

    @Test
    fun ownersAreSortedByOpenWithLateCounts() {
        val tasks = listOf(
            task("t3", dueAt = ms(day(12, 5))),
            task("t4", ownerId = "priya", dueAt = ms(day(12, 10))),
            task("t5", ownerId = "priya"),
            task("t6", ownerId = "gone")
        )
        val owners = compute(tasks).owners.associateBy { it.name }
        assertEquals(listOf("Priya", UNKNOWN_OWNER_LABEL, YOU_LABEL), compute(tasks).owners.map { it.name })
        assertEquals(2, owners.getValue("Priya").open)
        assertEquals(0, owners.getValue("Priya").late)
        assertEquals(1, owners.getValue(YOU_LABEL).open)
        assertEquals(1, owners.getValue(YOU_LABEL).late)
    }

    @Test
    fun nextDeadlineIsEarliestFutureDueDate() {
        val tasks = listOf(
            task("past", dueAt = ms(day(12, 1))),
            task("later", dueAt = ms(day(12, 20))),
            task("soon", dueAt = ms(day(12, 10)))
        )
        assertEquals("soon", compute(tasks).nextDeadline?.id)
    }

    @Test
    fun settledButOpenCountsCompletedCommitmentsWhoseTaskIsStillOpen() {
        val tasks = listOf(task("open"), task("closed", doneAt = ms(day(12, 1))))
        val items = listOf(
            item("a", ItemKind.COMMITMENT, ItemStatus.COMPLETED, taskId = "open"),
            item("b", ItemKind.COMMITMENT, ItemStatus.COMPLETED, taskId = "closed"),
            item("c", ItemKind.COMMITMENT, ItemStatus.OPEN, taskId = "open")
        )
        assertEquals(1, compute(tasks, items).settledButOpen)
    }

    @Test
    fun risksAlwaysListAllSeveritiesAndSkipClosedRisks() {
        val items = listOf(
            item("r1", ItemKind.RISK, severity = "HIGH"),
            item("r2", ItemKind.RISK, severity = null),
            item("r3", ItemKind.RISK, ItemStatus.CLOSED, severity = "HIGH"),
            item("r4", ItemKind.RISK, severity = "LOW")
        )
        val risks = compute(emptyList(), items).risksBySeverity
        assertEquals(mapOf("HIGH" to 1, "MEDIUM" to 1, "LOW" to 1), risks)
    }

    @Test
    fun openQuestionsAreOldestFirstWithAge() {
        val items = listOf(
            item("young", ItemKind.QUESTION, createdAt = ms(day(12, 4))),
            item("old", ItemKind.QUESTION, createdAt = ms(day(11, 20))),
            item("answered", ItemKind.QUESTION, ItemStatus.ANSWERED, createdAt = ms(day(11, 1)))
        )
        val qs = compute(emptyList(), items).openQuestions
        assertEquals(listOf("old", "young"), qs.map { it.itemId })
        assertEquals(18, qs[0].ageDays)
    }

    @Test
    fun decisionsThisWeekStartOnMonday() {
        val items = listOf(
            item("mon", ItemKind.DECISION, createdAt = ms(day(12, 7))),
            item("lastWeek", ItemKind.DECISION, createdAt = ms(day(11, 30)))
        )
        assertEquals(1, compute(emptyList(), items).decisionsThisWeek)
    }

    @Test
    fun weeklySeriesCountsDoneAndScopeAtWeekEnd() {
        val tasks = listOf(
            task("a", doneAt = ms(day(12, 7))),
            task("b", doneAt = ms(day(12, 1)))
        )
        val weekly = compute(tasks).weekly
        assertEquals(6, weekly.size)
        assertEquals(day(12, 7), weekly.last().weekStart)
        assertEquals(1, weekly.last().done)
        assertEquals(1, weekly[weekly.size - 2].done)
        assertEquals(2, weekly.last().scope)
    }

    @Test
    fun deadlineItemsCountTowardNextDeadline() {
        val items = listOf(item("d", ItemKind.DEADLINE, dueAt = ms(day(12, 9))))
        assertEquals("d", compute(listOf(task("t", dueAt = ms(day(12, 20)))), items).nextDeadline?.id)
    }

    @Test
    fun emptyProjectIsNotActiveAndEndedStatusIsNotActive() {
        val empty = compute(emptyList())
        assertEquals(0, empty.percent)
        assertFalse(empty.active)
        val ended = ProjectStatsCalculator.compute(NOW, UTC_ZONE, project(status = "Done"), listOf(task("t")), emptyList(), names)
        assertFalse(ended.active)
        assertTrue(compute(listOf(task("t"))).active)
    }

    @Test
    fun recentActivityCountsLast14Days() {
        val tasks = listOf(task("old", createdAt = ms(day(10, 1))), task("new", createdAt = ms(day(12, 2))))
        assertEquals(1, compute(tasks).recentActivity)
    }

    @Test
    fun noNextDeadlineWhenNothingDated() {
        assertNull(compute(listOf(task("t"))).nextDeadline)
    }
}
