package com.craftflowtechnologies.meetingmind.core.work.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MomentumTest {
    @Test
    fun sevenDaysOldestFirstAndPercentAgainstPreviousWeek() {
        // This window (Dec 2 to Dec 8): 3 done, 2 decisions. Previous window (Nov 25 to Dec 1): 1 done.
        val done = listOf(ms(TODAY), ms(TODAY, 13), ms(day(12, 7)), ms(day(12, 1)))
        val decided = listOf(ms(day(12, 2)), ms(TODAY))
        val m = MomentumCalculator.compute(TODAY, UTC_ZONE, done, decided)
        assertEquals(7, m.days.size)
        assertEquals(TODAY, m.days.last().day)
        assertEquals(day(12, 2), m.days.first().day)
        assertEquals(0, m.days.first().tasksDone)
        assertEquals(1, m.days.first().decisions)
        assertEquals(2, m.days.last().tasksDone)
        assertEquals(1, m.days.last().decisions)
        assertEquals(5, m.thisWeek)
        assertEquals(1, m.lastWeek)
        assertEquals(400, m.changePercent)
    }

    @Test
    fun noPreviousWeekMeansNoPercent() {
        val m = MomentumCalculator.compute(TODAY, UTC_ZONE, listOf(ms(TODAY)), emptyList())
        assertEquals(1, m.thisWeek)
        assertNull(m.changePercent)
    }

    @Test
    fun streakSkipsWeekendsAndTodayInProgress() {
        val active = setOf(day(12, 8), day(12, 7), day(12, 4))
        val s = StreakCalculator.compute(TODAY, active)
        assertEquals(3, s.length)
        assertEquals(day(12, 8), s.lastActiveDay)
    }

    @Test
    fun streakStartsFromYesterdayWhenTodayIsEmpty() {
        val s = StreakCalculator.compute(TODAY, setOf(day(12, 7), day(12, 4), day(12, 3)))
        assertEquals(3, s.length)
        assertEquals(day(12, 7), s.lastActiveDay)
    }

    @Test
    fun weekdayGapEndsStreak() {
        // Tuesday active, Monday active, Friday active, Thursday empty: breaks.
        val s = StreakCalculator.compute(TODAY, setOf(day(12, 8), day(12, 7), day(12, 4), day(12, 2)))
        assertEquals(3, s.length)
    }

    @Test
    fun emptyHistoryIsZero() {
        val s = StreakCalculator.compute(TODAY, emptySet())
        assertEquals(0, s.length)
        assertNull(s.lastActiveDay)
    }
}
