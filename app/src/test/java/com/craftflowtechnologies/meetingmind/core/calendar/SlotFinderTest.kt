package com.craftflowtechnologies.meetingmind.core.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class SlotFinderTest {

    private val zone: ZoneId = ZoneOffset.UTC
    private val monday = LocalDate.of(2026, 12, 7)
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)

    private fun at(day: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(day, LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    private fun range(day: LocalDate, fromHour: Int, toHour: Int, fromMin: Int = 0, toMin: Int = 0) =
        TimeRange(at(day, fromHour, fromMin), at(day, toHour, toMin))

    private fun hourOf(ms: Long): Pair<LocalDate, Int> =
        java.time.Instant.ofEpochMilli(ms).atZone(zone).let { it.toLocalDate() to it.hour }

    @Test
    fun `the calendar fixture really starts on a Monday`() {
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
    }

    @Test
    fun `takes the first gap that fits and skips busy time`() {
        val busy = listOf(range(monday, 9, 10), TimeRange(at(monday, 10, 30), at(monday, 12)))
        val slots = SlotFinder.find(at(monday, 9), at(monday, 17), 30, busy, zone = zone)

        assertEquals(listOf(at(monday, 10), at(monday, 12)), slots.map { it.startMs })
        assertTrue(slots.all { it.reason == "You're free" })
    }

    @Test
    fun `a gap that is too short for the meeting is not offered`() {
        val busy = listOf(range(monday, 9, 10), TimeRange(at(monday, 10, 30), at(monday, 17)))
        // 10:00 to 10:30 is only 30 minutes, so a 45 minute meeting cannot start there.
        val slots = SlotFinder.find(at(monday, 9), at(monday, 17), 45, busy, zone = zone)
        assertTrue(slots.isEmpty())
    }

    @Test
    fun `working hours are nine to five, so nothing starts before nine or ends after five`() {
        val slots = SlotFinder.find(at(monday, 6), at(wednesday, 23), 60, emptyList(), zone = zone)

        assertEquals(3, slots.size)
        assertEquals(listOf(monday, tuesday, wednesday), slots.map { hourOf(it.startMs).first })
        assertTrue(slots.all { hourOf(it.startMs).second == 9 })
        assertTrue(slots.all { slot -> slot.endMs <= at(hourOf(slot.startMs).first, 17) })
    }

    @Test
    fun `weekends are never offered`() {
        val saturday = monday.plusDays(5)
        val sunday = monday.plusDays(6)
        assertTrue(SlotFinder.find(at(saturday, 0), at(sunday, 23, 59), 30, emptyList(), zone = zone).isEmpty())
    }

    @Test
    fun `a Friday afternoon is followed by Monday morning when the weekend is skipped`() {
        val friday = monday.plusDays(4)
        val slots = SlotFinder.find(at(friday, 16), at(monday.plusDays(7), 12), 30, emptyList(), zone = zone)

        assertEquals(listOf(at(friday, 16), at(monday.plusDays(7), 9)), slots.map { it.startMs })
    }

    @Test
    fun `protected focus block is never overlapped, and the slot after it says so`() {
        val focus = listOf(TimeRange(at(monday, 10), at(monday, 12)))
        val slots = SlotFinder.find(at(monday, 9), at(monday, 17), 60, emptyList(), focus = focus, zone = zone)

        assertEquals(listOf(at(monday, 9), at(monday, 12)), slots.map { it.startMs })
        assertEquals("Right after your focus block", slots[1].reason)
        assertTrue(slots.none { it.startMs < at(monday, 12) && it.endMs > at(monday, 10) })
    }

    @Test
    fun `a busy event that ends during working hours starts the next gap there`() {
        val busy = listOf(TimeRange(at(monday, 8), at(monday, 9, 30)))
        val slots = SlotFinder.find(at(monday, 8), at(monday, 10), 30, busy, zone = zone)

        assertEquals(listOf(at(monday, 9, 30)), slots.map { it.startMs })
    }

    @Test
    fun `slots start on quarter hours`() {
        val busy = listOf(range(monday, 9, 9, toMin = 10))
        val slots = SlotFinder.find(at(monday, 9), at(monday, 10), 30, busy, zone = zone)

        assertEquals(listOf(at(monday, 9, 15)), slots.map { it.startMs })
    }

    @Test
    fun `an afternoon preference is offered first when a slot matches it`() {
        val busy = listOf(range(monday, 9, 13))
        val slots = SlotFinder.find(
            at(monday, 8), at(tuesday, 23), 60, busy,
            zone = zone, preference = TimePreference.AFTERNOON,
        )

        assertEquals(listOf(at(monday, 13), at(tuesday, 9)), slots.map { it.startMs })
        assertEquals("An afternoon slot, as you asked", slots[0].reason)
        assertEquals("You're free", slots[1].reason)
    }

    @Test
    fun `one slot per day comes first so the offers are spread out`() {
        val busy = listOf(range(monday, 9, 10), range(monday, 11, 12))
        val slots = SlotFinder.find(at(monday, 9), at(wednesday, 17), 30, busy, zone = zone)

        assertEquals(listOf(at(monday, 10), at(tuesday, 9), at(wednesday, 9)), slots.map { it.startMs })
    }

    @Test
    fun `no slots when the whole range is busy`() {
        val busy = listOf(range(monday, 9, 17))
        assertTrue(SlotFinder.find(at(monday, 9), at(monday, 17), 30, busy, zone = zone).isEmpty())
    }

    @Test
    fun `never claims the other people are free unless their availability is known`() {
        val slots = SlotFinder.find(at(monday, 9), at(monday, 17), 30, emptyList(), zone = zone)
        assertFalse(slots.any { it.reason.contains("both") })

        val known = SlotFinder.find(at(monday, 9), at(monday, 17), 30, emptyList(), zone = zone, attendeesKnown = true)
        assertEquals("You're both free", known[0].reason)
    }
}
