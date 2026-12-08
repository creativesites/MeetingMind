package com.craftflowtechnologies.meetingmind.feature.work.home

import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteAction
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteKind
import com.craftflowtechnologies.meetingmind.core.work.stats.DayPoint
import com.craftflowtechnologies.meetingmind.core.work.stats.Momentum
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealth
import com.craftflowtechnologies.meetingmind.core.work.stats.SkylineTower
import com.craftflowtechnologies.meetingmind.core.work.stats.Streak
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkByte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class WorkHomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.of("UTC")
    private val now = Instant.parse("2025-10-09T11:00:00Z").toEpochMilli()
    private val hour = 3_600_000L

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    /** A stand-in for the stats and the calendar. [failing] names the sections that throw. */
    private class FakeHomeData(
        var towers: List<SkylineTower> = emptyList(),
        var streak: Streak = Streak(0, null),
        var momentum: Momentum? = null,
        var bytes: List<WorkByte> = emptyList(),
        var events: List<CalendarEvent> = emptyList(),
        var granted: Boolean = true,
        val failing: MutableSet<String> = mutableSetOf()
    ) : WorkHomeData {
        var eventReads = 0

        private fun check(name: String) { if (name in failing) throw IllegalStateException("$name is down") }

        override suspend fun skyline(now: Long): List<SkylineTower> { check("skyline"); return towers }
        override suspend fun streak(now: Long): Streak { check("streak"); return streak }
        override suspend fun momentum(now: Long): Momentum { check("momentum"); return momentum ?: error("no momentum") }
        override suspend fun bytes(now: Long): List<WorkByte> { check("bytes"); return bytes }
        override suspend fun events(from: Long, to: Long): List<CalendarEvent> {
            check("events")
            eventReads++
            return events.filter { it.end > from && it.begin < to }
        }
        override fun canReadCalendar() = granted
    }

    private fun tower(id: String, name: String, cloud: Boolean = false) = SkylineTower(
        projectId = id, name = name, heightFraction = 0.8f, litFraction = 0.5f,
        health = if (cloud) ProjectHealth.DRIFTING else ProjectHealth.ON_TRACK, reason = "Fine", cloud = cloud
    )

    private fun byte(id: String) = WorkByte(
        id = id, kind = ByteKind.DECISION, projectId = "p1", kicker = "Atlas", label = "NEW DECISION", headline = "Decided",
        why = "Made today.", bars = emptyList(), sourceLabel = "Decision log", actionLabel = "See the decision",
        action = ByteAction.OPEN_DECISION, at = now
    )

    private fun meeting(id: Long, title: String, startHours: Long, days: Long = 0) = CalendarEvent(
        eventId = id, begin = now + startHours * hour + days * 24 * hour, end = now + (startHours + 1) * hour + days * 24 * hour,
        title = title, location = null, allDay = false, calendarName = "Work", color = null
    )

    private fun vm(data: WorkHomeData) = WorkHomeViewModel(data, zone) { now }

    @Test fun `loads every section and marks the state loaded`() = runTest(dispatcher) {
        val data = FakeHomeData(
            towers = listOf(tower("p1", "Atlas"), tower("p2", "Acme", cloud = true)),
            streak = Streak(12, LocalDate.of(2025, 10, 9)),
            momentum = Momentum(listOf(DayPoint(LocalDate.of(2025, 10, 9), 2, 1)), 3, 2, 50),
            bytes = listOf(byte("b1")),
            events = listOf(meeting(1, "Design review", 2))
        )
        val vm = vm(data)
        advanceUntilIdle()

        val s = vm.state.value
        assertTrue(s.loaded)
        assertEquals(listOf("Atlas", "Acme"), s.towers.map { it.name })
        assertEquals(12, s.streak.length)
        assertEquals(50, s.momentum?.changePercent)
        assertEquals(listOf("b1"), s.bytes.map { it.id })
        assertTrue(s.calendarGranted)
        assertEquals(listOf("Design review"), s.week.flatMap { it.events }.map { it.title })
    }

    @Test fun `the week holds only the next seven days, grouped by day`() = runTest(dispatcher) {
        val data = FakeHomeData(
            events = listOf(
                meeting(1, "Today", 2),
                meeting(2, "Tomorrow", 2, days = 1),
                meeting(3, "Eight days out", 2, days = 8)
            )
        )
        val vm = vm(data)
        advanceUntilIdle()

        val days = vm.state.value.week
        assertEquals(2, days.size)
        assertEquals(listOf("Today", "Tomorrow"), days.flatMap { d -> d.events.map { it.title } })
        assertEquals(LocalDate.of(2025, 10, 9), days[0].date)
    }

    @Test fun `a source that fails leaves the others on screen`() = runTest(dispatcher) {
        val data = FakeHomeData(
            towers = listOf(tower("p1", "Atlas")),
            streak = Streak(3, null),
            failing = mutableSetOf("bytes")
        )
        val vm = vm(data)
        advanceUntilIdle()

        val s = vm.state.value
        assertTrue(s.loaded)
        assertEquals(1, s.towers.size)
        assertEquals(3, s.streak.length)
        assertTrue(s.bytes.isEmpty())
    }

    @Test fun `a failed source keeps what it showed before on the next refresh`() = runTest(dispatcher) {
        val data = FakeHomeData(bytes = listOf(byte("b1")))
        val vm = vm(data)
        advanceUntilIdle()
        assertEquals(1, vm.state.value.bytes.size)

        data.failing += "bytes"
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf("b1"), vm.state.value.bytes.map { it.id })
    }

    @Test fun `refresh reads the new figures`() = runTest(dispatcher) {
        val data = FakeHomeData(towers = listOf(tower("p1", "Atlas")))
        val vm = vm(data)
        advanceUntilIdle()

        data.towers = listOf(tower("p1", "Atlas"), tower("p2", "Hiring"))
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf("Atlas", "Hiring"), vm.state.value.towers.map { it.name })
    }

    @Test fun `without calendar access the calendar is not read and the week is empty`() = runTest(dispatcher) {
        val data = FakeHomeData(granted = false, events = listOf(meeting(1, "Design review", 2)))
        val vm = vm(data)
        advanceUntilIdle()

        assertFalse(vm.state.value.calendarGranted)
        assertTrue(vm.state.value.week.isEmpty())
        assertEquals(0, data.eventReads)
    }
}
