package com.craftflowtechnologies.meetingmind.core.work.stats

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Calendar helpers. Weeks start on Monday, as the rest of Work does. All day boundaries use [ZoneId]. */
internal object StatsTime {
    fun date(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun start(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

    fun monday(day: LocalDate): LocalDate = day.minusDays((day.dayOfWeek.value - 1).toLong())

    fun daysBetween(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()

    /** Whole days from [from] to [now], by calendar day. Never negative. */
    fun ageDays(from: Long, now: Long, zone: ZoneId): Int = daysBetween(date(from, zone), date(now, zone)).coerceAtLeast(0)

    fun isWeekend(day: LocalDate): Boolean = day.dayOfWeek.value >= 6
}

internal fun plural(count: Int, word: String, pluralWord: String = "${word}s"): String =
    if (count == 1) "$count $word" else "$count $pluralWord"
