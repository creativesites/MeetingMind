package com.craftflowtechnologies.meetingmind.feature.work

import com.craftflowtechnologies.meetingmind.core.work.stats.Momentum
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectProgress
import com.craftflowtechnologies.meetingmind.core.work.stats.Streak
import com.craftflowtechnologies.meetingmind.core.work.stats.WeekWrap
import com.craftflowtechnologies.meetingmind.core.work.stats.WrapDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FridayWrapStateTest {
    private val wrap = WeekWrap(
        weekStart = LocalDate.of(2026, 12, 7),
        done = 47,
        doneLastWeek = 35,
        meetingMinutes = 840,
        otherMinutes = null,
        projects = listOf(
            ProjectProgress("billing", "Billing v2", confidential = false, before = 27, after = 55),
            ProjectProgress("acme", "Acme", confidential = false, before = 30, after = 4)
        ),
        overdueTrend = listOf(11, 9, 7, 5, 4),
        decisions = listOf(
            WrapDecision("i1", "v1 endpoints stay 90 days", "billing", null, 1L),
            WrapDecision("i2", "Ship on paper", null, null, 2L)
        )
    )
    private val momentum = Momentum(days = emptyList(), thisWeek = 47, lastWeek = 35, changePercent = 34)
    private val streak = Streak(length = 3, lastActiveDay = null)
    private val projects = listOf("billing" to "Billing v2", "acme" to "Acme", "hiring" to "Hiring")

    private fun build(
        locked: Boolean = false,
        sweepOn: Set<String> = emptySet(),
        pending: Map<String, Int> = emptyMap()
    ) = FridayWrapStateBuilder.build(wrap, momentum, streak, locked, projects, sweepOn, pending)

    @Test fun `the hero reads the week's count against last week`() {
        val s = build()
        assertEquals(47, s.done)
        assertEquals("12 more than last week", s.doneCopy)
        assertEquals("Up 34% on last week", s.momentumCopy)
        assertEquals("7 Dec – 11 Dec", s.weekStartLabel)
        assertEquals(3, s.streak)
    }

    @Test fun `done copy covers fewer and level weeks`() {
        assertEquals("3 fewer than last week", FridayWrapStateBuilder.doneCopy(-3))
        assertEquals("Level with last week", FridayWrapStateBuilder.doneCopy(0))
        assertNull(FridayWrapStateBuilder.momentumCopy(null))
        assertEquals("Down 5% on last week", FridayWrapStateBuilder.momentumCopy(-5))
    }

    @Test fun `time copy shows hours, hours and minutes, or minutes`() {
        assertEquals("14 h", FridayWrapStateBuilder.hoursCopy(840))
        assertEquals("1 h 30 min", FridayWrapStateBuilder.hoursCopy(90))
        assertEquals("45 min", FridayWrapStateBuilder.hoursCopy(45))
    }

    @Test fun `the overdue trend keeps Monday's and Friday's values, and time is unknown when not tracked`() {
        val s = build()
        assertEquals(11, s.overdueStart)
        assertEquals(4, s.overdueEnd)
        assertEquals(listOf(11, 9, 7, 5, 4), s.overdueTrend)
        assertNull(s.otherMinutes)
    }

    @Test fun `decisions name their project when they have one`() {
        assertEquals(listOf("Billing v2 · v1 endpoints stay 90 days", "Ship on paper"), build().decisions)
    }

    @Test fun `projects keep the stats' order and the sweep rows follow the project list`() {
        val s = build(sweepOn = setOf("acme", "gone"), pending = mapOf("acme" to 2))
        assertEquals(listOf("billing", "acme"), s.projects.map { it.projectId })
        assertEquals(listOf("billing", "acme", "hiring"), s.sweeps.map { it.projectId })
        assertEquals(listOf(false, true, false), s.sweeps.map { it.enabled })
        assertEquals(listOf(0, 2, 0), s.sweeps.map { it.pending })
    }

    @Test fun `locked means the sweep switches are shown as locked, and the wrap itself is still there`() {
        val locked = build(locked = true)
        assertTrue(locked.locked)
        assertEquals(47, locked.done)
        assertEquals(3, locked.sweeps.size)
        assertTrue(!build(locked = false).locked)
    }
}
