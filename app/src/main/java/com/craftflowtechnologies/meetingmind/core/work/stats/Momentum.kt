package com.craftflowtechnologies.meetingmind.core.work.stats

import java.time.LocalDate
import java.time.ZoneId

/** One day of momentum: tasks done and decisions made that day. */
data class DayPoint(val day: LocalDate, val tasksDone: Int, val decisions: Int) {
    val total: Int get() = tasksDone + decisions
}

/**
 * [days] is the last 7 days, oldest first, ending today. [changePercent] compares them with the 7 days
 * before (null when that week had nothing, so there is no base to compare with).
 */
data class Momentum(val days: List<DayPoint>, val thisWeek: Int, val lastWeek: Int, val changePercent: Int?)

object MomentumCalculator {
    const val WINDOW_DAYS = 7

    fun compute(today: LocalDate, zone: ZoneId, doneAt: List<Long>, decidedAt: List<Long>): Momentum {
        val doneByDay = doneAt.groupingBy { StatsTime.date(it, zone) }.eachCount()
        val decidedByDay = decidedAt.groupingBy { StatsTime.date(it, zone) }.eachCount()
        val days = (WINDOW_DAYS - 1 downTo 0).map { back ->
            val day = today.minusDays(back.toLong())
            DayPoint(day, doneByDay[day] ?: 0, decidedByDay[day] ?: 0)
        }
        val thisWeek = days.sumOf { it.total }
        val lastWeek = (2 * WINDOW_DAYS - 1 downTo WINDOW_DAYS).sumOf { back ->
            val day = today.minusDays(back.toLong())
            (doneByDay[day] ?: 0) + (decidedByDay[day] ?: 0)
        }
        val change = if (lastWeek == 0) null else Math.round((thisWeek - lastWeek) * 100.0 / lastWeek).toInt()
        return Momentum(days, thisWeek, lastWeek, change)
    }
}

/**
 * [length] is the number of qualifying days in a row. [lastActiveDay] is the most recent one.
 *
 * Weekends never break a streak: a Saturday or Sunday with nothing done is skipped, and it does not
 * count. Today does not break it either while it is still in progress, so a streak runs through
 * yesterday until today has its first done task or decision.
 */
data class Streak(val length: Int, val lastActiveDay: LocalDate?)

object StreakCalculator {
    private const val MAX_LOOKBACK_DAYS = 3650

    fun compute(today: LocalDate, activeDays: Set<LocalDate>): Streak {
        var day = if (today in activeDays) today else today.minusDays(1)
        var length = 0
        var last: LocalDate? = null
        repeat(MAX_LOOKBACK_DAYS) {
            when {
                day in activeDays -> {
                    length++
                    if (last == null) last = day
                }
                StatsTime.isWeekend(day) -> Unit
                else -> return Streak(length, last)
            }
            day = day.minusDays(1)
        }
        return Streak(length, last)
    }
}
