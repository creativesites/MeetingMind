package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeekWrapBuilderTest {
    private val atlas = project(id = "p", name = "Atlas")
    private val billing = project(id = "q", name = "Billing")

    @Test
    fun doneCountsThisWeekAndLastWeek() {
        val tasks = listOf(
            task("a", projectId = "p", doneAt = ms(day(11, 20))),
            task("b", projectId = "p", doneAt = ms(day(11, 25))),
            task("c", projectId = "p", doneAt = ms(day(12, 7))),
            task("f", projectId = "p", doneAt = ms(day(12, 8))),
            task("e", projectId = "q", doneAt = ms(day(12, 1))),
            task("loose", projectId = null, doneAt = ms(day(12, 8)))
        )
        val wrap = WeekWrapBuilder.build(NOW, UTC_ZONE, listOf(atlas, billing), tasks, emptyList(), emptyList())
        assertEquals(day(12, 7), wrap.weekStart)
        assertEquals(2, wrap.done)
        assertEquals(1, wrap.doneLastWeek)
        assertEquals(1, wrap.doneDelta)
    }

    @Test
    fun meetingMinutesAndOtherFromTrackedTotal() {
        val meetings = listOf(
            StatMeeting("m1", ms(day(12, 7), 10), 60 * 60_000L),
            StatMeeting("m2", ms(day(11, 30), 10), 90 * 60_000L)
        )
        val wrap = WeekWrapBuilder.build(NOW, UTC_ZONE, listOf(atlas), emptyList(), emptyList(), meetings, trackedMinutes = 300)
        assertEquals(60, wrap.meetingMinutes)
        assertEquals(240, wrap.otherMinutes)
        assertNull(WeekWrapBuilder.build(NOW, UTC_ZONE, listOf(atlas), emptyList(), emptyList(), meetings).otherMinutes)
    }

    @Test
    fun projectProgressBeforeAndAfter() {
        val tasks = listOf(
            task("a", projectId = "p", doneAt = ms(day(11, 20))),
            task("b", projectId = "p", doneAt = ms(day(11, 25))),
            task("c", projectId = "p", doneAt = ms(day(12, 7))),
            task("d", projectId = "p"),
            task("f", projectId = "p", doneAt = ms(day(12, 8))),
            task("e", projectId = "q", doneAt = ms(day(12, 1)))
        )
        val progress = WeekWrapBuilder.build(NOW, UTC_ZONE, listOf(atlas, billing), tasks, emptyList(), emptyList()).projects
        assertEquals(listOf("Atlas", "Billing"), progress.map { it.name })
        assertEquals(40, progress[0].before)
        assertEquals(80, progress[0].after)
        assertEquals(40, progress[0].gain)
        assertEquals(0, progress[1].gain)
    }

    @Test
    fun overdueTrendMondayToFriday() {
        val tasks = listOf(
            task("stuck", projectId = "p", createdAt = ms(day(11, 1)), dueAt = ms(day(12, 3))),
            task("fixed", projectId = "p", createdAt = ms(day(11, 1)), dueAt = ms(day(12, 4)), doneAt = ms(day(12, 8))),
            task("notYet", projectId = "p", dueAt = ms(day(12, 9)))
        )
        val wrap = WeekWrapBuilder.build(NOW, UTC_ZONE, listOf(atlas), tasks, emptyList(), emptyList())
        // "notYet" (due Tue 9 Dec) is overdue from Thursday; "fixed" stops counting once done on Monday.
        assertEquals(listOf(2, 1, 1, 2, 2), wrap.overdueTrend)
    }

    @Test
    fun decisionsThisWeekWithWhatTheyReplaced() {
        val items = listOf(
            item("old", ItemKind.DECISION, text = "Keep 30 days", createdAt = ms(day(11, 2))),
            item("new", ItemKind.DECISION, text = "Keep 90 days", createdAt = ms(day(12, 7)), supersedesId = "old", projectId = "p"),
            item("lastWeek", ItemKind.DECISION, text = "Earlier", createdAt = ms(day(11, 30)))
        )
        val decisions = WeekWrapBuilder.build(NOW, UTC_ZONE, listOf(atlas), emptyList(), items, emptyList()).decisions
        assertEquals(1, decisions.size)
        assertEquals("Keep 90 days", decisions[0].text)
        assertEquals("Keep 30 days", decisions[0].replaces)
        assertEquals("p", decisions[0].projectId)
    }
}
