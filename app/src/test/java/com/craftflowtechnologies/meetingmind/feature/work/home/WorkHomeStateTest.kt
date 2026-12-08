package com.craftflowtechnologies.meetingmind.feature.work.home

import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteAction
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteKind
import com.craftflowtechnologies.meetingmind.core.work.stats.Momentum
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealth
import com.craftflowtechnologies.meetingmind.core.work.stats.SkylineTower
import com.craftflowtechnologies.meetingmind.core.work.stats.Streak
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkByte
import com.craftflowtechnologies.meetingmind.feature.work.WorkSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class WorkHomeStateTest {
    private val zone = ZoneId.of("UTC")
    private val day = LocalDate.of(2025, 10, 9)
    private fun at(date: LocalDate, hour: Int): Long = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun byte(action: ByteAction, projectId: String? = "p1") = WorkByte(
        id = "b", kind = ByteKind.DRIFTING, projectId = projectId, kicker = "Acme", label = "DRIFTING", headline = "h",
        why = "w", bars = emptyList(), sourceLabel = "s", actionLabel = "a", action = action, at = 0L
    )

    private fun event(title: String, begin: Long, allDay: Boolean = false) = CalendarEvent(
        eventId = begin, begin = begin, end = begin + 3_600_000L, title = title, location = null, allDay = allDay,
        calendarName = null, color = null
    )

    // ---------------------------------------------------------------- Bytes route to a screen

    @Test fun `each Byte action leads to the screen it names`() {
        assertEquals(ByteTarget.Waiting, WorkHomeState.targetOf(byte(ByteAction.DRAFT_MESSAGE)))
        assertEquals(ByteTarget.Pane(WorkSegment.TASKS), WorkHomeState.targetOf(byte(ByteAction.MAKE_TASK)))
        assertEquals(ByteTarget.Pane(WorkSegment.TASKS), WorkHomeState.targetOf(byte(ByteAction.OPEN_TASK)))
        assertEquals(ByteTarget.Pane(WorkSegment.DECISIONS), WorkHomeState.targetOf(byte(ByteAction.OPEN_DECISION)))
        assertEquals(ByteTarget.Scheduler, WorkHomeState.targetOf(byte(ByteAction.FIND_FOCUS)))
    }

    @Test fun `a project Byte opens its project, and one with no project falls back to the Projects pane`() {
        assertEquals(ByteTarget.Project("p1"), WorkHomeState.targetOf(byte(ByteAction.OPEN_PROJECT)))
        assertEquals(ByteTarget.Project("p1"), WorkHomeState.targetOf(byte(ByteAction.TIDY_PROJECT)))
        assertEquals(ByteTarget.Pane(WorkSegment.PROJECTS), WorkHomeState.targetOf(byte(ByteAction.OPEN_PROJECT, projectId = null)))
    }

    // ---------------------------------------------------------------- meeting to project

    @Test fun `a meeting is matched to the project whose name is in its title, ignoring case`() {
        val projects = listOf("p1" to "Atlas", "p2" to "Billing v2")
        assertEquals("p1" to "Atlas", WorkHomeState.projectFor("ATLAS design review", projects))
        assertNull(WorkHomeState.projectFor("Standup", projects))
    }

    @Test fun `the longest matching project name wins`() {
        val projects = listOf("p1" to "Acme", "p2" to "Acme Billing")
        assertEquals("p2" to "Acme Billing", WorkHomeState.projectFor("Acme Billing kickoff", projects))
    }

    @Test fun `a very short project name does not claim every meeting that contains its letters`() {
        assertNull(WorkHomeState.projectFor("Weekly sync with Ai team", listOf("p1" to "AI")))
    }

    // ---------------------------------------------------------------- the week

    @Test fun `the agenda groups by day, sorts each day, and drops days outside the window`() {
        val events = listOf(
            event("Late", at(day, 15)),
            event("Early", at(day, 9)),
            event("Tomorrow", at(day.plusDays(1), 10)),
            event("Yesterday", at(day.minusDays(1), 10)),
            event("Far", at(day.plusDays(7), 10)),
            event("Last day", at(day.plusDays(6), 10))
        )
        val agenda = WorkHomeState.agenda(events, zone, day)

        assertEquals(listOf(day, day.plusDays(1), day.plusDays(6)), agenda.map { it.date })
        assertEquals(listOf("Early", "Late"), agenda[0].events.map { it.title })
        assertEquals(listOf("Tomorrow"), agenda[1].events.map { it.title })
    }

    @Test fun `an all-day event stays on its day in the agenda`() {
        val agenda = WorkHomeState.agenda(listOf(event("Offsite", at(day, 0), allDay = true)), zone, day)
        assertEquals(listOf("Offsite"), agenda.single().events.map { it.title })
        assertTrue(agenda.single().events.single().allDay)
    }

    // ---------------------------------------------------------------- stat words

    @Test fun `the streak chip counts days in words the phone can say`() {
        assertEquals("Start a streak today", WorkStatLabels.streak(Streak(0, null)))
        assertEquals("1-day streak", WorkStatLabels.streak(Streak(1, day)))
        assertEquals("12-day streak", WorkStatLabels.streak(Streak(12, day)))
    }

    @Test fun `the momentum chip says how this week compares with the last`() {
        val up = Momentum(emptyList(), thisWeek = 14, lastWeek = 10, changePercent = 40)
        val down = Momentum(emptyList(), thisWeek = 6, lastWeek = 10, changePercent = -40)
        val level = Momentum(emptyList(), thisWeek = 10, lastWeek = 10, changePercent = 0)
        val none = Momentum(emptyList(), thisWeek = 4, lastWeek = 0, changePercent = null)
        val empty = Momentum(emptyList(), thisWeek = 0, lastWeek = 0, changePercent = null)

        assertEquals("14 this week · +40% on last week", WorkStatLabels.momentum(up))
        assertEquals("6 this week · -40% on last week", WorkStatLabels.momentum(down))
        assertEquals("10 this week · level with last week", WorkStatLabels.momentum(level))
        assertEquals("4 this week", WorkStatLabels.momentum(none))
        assertEquals("Nothing done this week yet", WorkStatLabels.momentum(empty))
    }

    // ---------------------------------------------------------------- skyline geometry

    private fun tower(id: String, height: Float, lit: Float = 0.5f, cloud: Boolean = false) = SkylineTower(
        projectId = id, name = "Project $id", heightFraction = height, litFraction = lit,
        health = if (cloud) ProjectHealth.AT_RISK else ProjectHealth.ON_TRACK, reason = "", cloud = cloud
    )

    @Test fun `no active projects means no towers`() {
        assertTrue(SkylineLayout.place(emptyList()).isEmpty())
    }

    @Test fun `at most six towers are drawn, in the order the stats ranked them`() {
        val placed = SkylineLayout.place((1..9).map { tower("p$it", 1f) })
        assertEquals((1..6).map { "p$it" }, placed.map { it.projectId })
    }

    @Test fun `towers stand left to right inside the skyline, and their height follows the scope`() {
        val placed = SkylineLayout.place(listOf(tower("a", 1f), tower("b", 0.5f), tower("c", 0.8f)))

        assertEquals(placed.sortedBy { it.left }, placed)
        placed.forEach { p ->
            assertTrue(p.left >= 0f && p.left + p.width <= SkylineLayout.WIDTH)
        }
        assertEquals(SkylineLayout.MAX_TOWER, placed[0].height, 0.01f)
        assertEquals(SkylineLayout.MAX_TOWER * 0.5f, placed[1].height, 0.01f)
    }

    @Test fun `a tiny project still stands at the minimum height, and lit work never exceeds the tower`() {
        val placed = SkylineLayout.place(listOf(tower("tiny", 0f, lit = 2f)))
        val p = placed.single()
        assertEquals(SkylineLayout.MAX_TOWER * SkylineLayout.MIN_FRACTION, p.height, 0.01f)
        assertEquals(p.height, p.lit, 0.01f)
    }

    @Test fun `a drifting or at-risk project carries a cloud`() {
        val placed = SkylineLayout.place(listOf(tower("ok", 1f), tower("stuck", 1f, cloud = true)))
        assertFalse(placed[0].cloud)
        assertTrue(placed[1].cloud)
    }

    @Test fun `a tap on a tower finds it, and a tap on the sky finds nothing`() {
        val placed = SkylineLayout.place(listOf(tower("a", 1f), tower("b", 1f)))
        val a = placed[0]
        val onA = SkylineLayout.hit(placed, a.left + a.width / 2, SkylineLayout.GROUND_Y - a.height / 2)
        assertEquals("a", onA?.projectId)
        assertNull(SkylineLayout.hit(placed, 2f, 2f))
    }

    @Test fun `initials come from the first two words, and an empty name gets a question mark`() {
        assertEquals("BV", byteInitials("Billing v2"))
        assertEquals("A", byteInitials("Atlas"))
        assertEquals("?", byteInitials("   "))
    }
}
