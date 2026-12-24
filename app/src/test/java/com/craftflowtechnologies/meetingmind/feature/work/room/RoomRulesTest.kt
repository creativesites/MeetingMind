package com.craftflowtechnologies.meetingmind.feature.work.room

import com.craftflowtechnologies.meetingmind.core.tasks.TaskKind
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** What the Work home says is waiting, and in what words. */
class RoomRulesTest {
    private fun at(day: Int, hour: Int = 12) = LocalDateTime.of(2026, 10, day, hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val now = at(14)

    private fun task(id: String, due: Long?, done: Long? = null, theirs: Boolean = false) =
        WorkTask(id, "Task $id", due, done, theirs, if (theirs) "Ann" else null, null, null, null, null, TaskKind.entries.first())

    @Test fun whatNeedsYouComesInTheOrderToHandleIt() {
        val projects = listOf(
            RoomProject("p", "Atlas") to listOf("Launch date: 14 or 21 October"),
            RoomProject("s", "Secret", locked = true) to listOf("Budget: 1 or 2")
        )
        val needs = RoomRules.needs(projects, listOf(task("mine", at(12)), task("today", at(14, 9))), listOf(task("theirs", at(10), theirs = true)), listOf(RoomWrapUp("m", "Kickoff", at(13))), now)
        assertEquals(listOf(Need.Kind.CLASH, Need.Kind.LATE_MINE, Need.Kind.TODAY, Need.Kind.WRAP_UP, Need.Kind.LATE_THEIRS), needs.map { it.kind })
        // A locked project says nothing about what is inside it.
        assertTrue(needs.none { "Secret" in it.title || "Budget" in it.sub })
    }

    @Test fun dueIsSaidInPlainWords() {
        assertEquals("no date", RoomRules.dueWords(null, now))
        assertEquals("due today", RoomRules.dueWords(at(14, 1), now))
        assertEquals("due tomorrow", RoomRules.dueWords(at(15), now))
        assertEquals("1 day late", RoomRules.dueWords(at(13), now))
        assertEquals("3 days late", RoomRules.dueWords(at(11), now))
    }

    @Test fun promisesAreGroupedByWhenTheyAreDue() {
        val groups = RoomRules.promiseGroups(listOf(task("late", at(1)), task("week", at(16)), task("later", at(30)), task("none", null), task("done", at(1), done = at(13))), now)
        assertEquals(listOf("Late", "This week", "Later", "No date", "Done"), groups.map { it.first })
        assertTrue(groups.all { it.second.size == 1 })
    }

    @Test fun aLockedProjectIsOnlyItsName() {
        val p = RoomProject("s", "Secret", locked = true)
        assertEquals("Locked", RoomRules.projectSub(p))
        assertEquals("Locked", RoomRules.statusWord(p)?.first)
    }

    @Test fun daysInARowCountBackFromTodayOrYesterday() {
        val today = LocalDate.of(2026, 10, 14)
        assertEquals(2, RoomRules.streak(setOf(today.minusDays(1), today.minusDays(2), today.minusDays(4)), today))
        assertEquals(0, RoomRules.streak(emptySet(), today))
        assertEquals("What moved, what carries", RoomRules.weekLine(0, 0))
        assertEquals("3 finished · 2 days in a row", RoomRules.weekLine(3, 2))
    }

    @Test fun theBoardIsToDoDoingAndDone() {
        val started = task("started", at(20)).copy(startedAt = at(13))
        val board = boardColumns(listOf(task("later", at(30)), task("late", at(1)), started, task("done", at(1), done = at(13)).copy(startedAt = at(12))), now)
        assertEquals(listOf("To do", "Doing", "Done"), board.map { it.first })
        assertEquals(listOf(listOf("late", "later"), listOf("started"), listOf("done")), board.map { c -> c.second.map { it.id } })
    }
}
