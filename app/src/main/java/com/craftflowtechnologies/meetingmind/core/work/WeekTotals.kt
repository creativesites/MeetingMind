package com.craftflowtechnologies.meetingmind.core.work

import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * The person's work week that contains [startMs]..[endMs]: the first work day's midnight up to the midnight after the
 * last one. [days] are the work days in it, Monday first (the days of [WorkSettings.workDays]). With no work days the
 * week is empty and [days] is empty.
 */
data class WeekBounds(val startMs: Long, val endMs: Long, val days: List<LocalDate>, val zone: ZoneId) {
    /** The midnight that starts [day], in this week's zone. */
    fun dayStartMs(day: LocalDate): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Index of the work day that [ms] falls on, or null when it is outside the week or on a day off. */
    fun dayIndexOf(ms: Long): Int? {
        if (ms < startMs || ms >= endMs) return null
        val date = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val i = days.indexOf(date)
        return i.takeIf { it >= 0 }
    }

    /** True when [ms] is inside the week's span [startMs], [endMs). */
    operator fun contains(ms: Long): Boolean = ms in startMs until endMs
}

/**
 * Week boundaries for the Work section (pure, so it is unit-tested on the JVM). The week runs Monday to Sunday in the
 * zone; [WeekBounds.days] keeps only the days in [workDays], which uses the Calendar numbering of [WorkSettings.workDays]
 * (Sunday 1 … Saturday 7).
 */
object WorkWeeks {
    fun of(now: Long, workDays: Set<Int>, zone: ZoneId = ZoneId.systemDefault()): WeekBounds {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val days = (0L..6L).map { monday.plusDays(it) }.filter { WorkWindow.calendarDay(it.dayOfWeek) in workDays }
        val first = days.firstOrNull() ?: monday
        val afterLast = (days.lastOrNull() ?: monday.plusDays(6)).plusDays(1)
        return WeekBounds(
            startMs = first.atStartOfDay(zone).toInstant().toEpochMilli(),
            endMs = afterLast.atStartOfDay(zone).toInstant().toEpochMilli(),
            days = days,
            zone = zone
        )
    }
}

/**
 * The week in figures, from the record: meetings recorded per work day, promises kept (commitments completed), and
 * decisions made (DECISION items created in the week and not since superseded or reversed). Nothing is estimated.
 */
data class WeekTotals(
    /** Start-of-day ms for each work day of the week, Monday first. */
    val dayStarts: List<Long>,
    /** Recordings per work day, aligned with [dayStarts]. */
    val meetingsPerDay: List<Int>,
    val meetings: Int,
    val promisesKept: Int,
    val decisions: Int,
    val startMs: Long,
    val endMs: Long
) {
    companion object {
        /**
         * The totals for [bounds]. [meetings] are the recordings in the week (the caller reads them by time, then this
         * counts the ones [countsAsMeeting] accepts); [items] are the reviewed items.
         */
        fun of(
            bounds: WeekBounds,
            meetings: List<MeetingEntity>,
            items: List<ItemEntity>,
            countsAsMeeting: (MeetingEntity) -> Boolean = { true }
        ): WeekTotals {
            val perDay = MutableList(bounds.days.size) { 0 }
            meetings.asSequence().filter(countsAsMeeting).forEach { m ->
                bounds.dayIndexOf(m.createdAt)?.let { perDay[it]++ }
            }
            return WeekTotals(
                dayStarts = bounds.days.map { bounds.dayStartMs(it) },
                meetingsPerDay = perDay,
                meetings = perDay.sum(),
                promisesKept = promisesKeptIn(bounds, items).size,
                decisions = decisionsMadeIn(bounds, items).size,
                startMs = bounds.startMs,
                endMs = bounds.endMs
            )
        }

        /** Commitments completed in [bounds], by the time they were closed (or last changed when no close time was kept). */
        fun promisesKeptIn(bounds: WeekBounds, items: List<ItemEntity>): List<ItemEntity> =
            items.filter { live(it) && it.kind == ItemKind.COMMITMENT.name && it.status == ItemStatus.COMPLETED.name && (it.closedAt ?: it.updatedAt) in bounds }
                .sortedByDescending { it.closedAt ?: it.updatedAt }

        /** Decisions created in [bounds] that have not since been superseded or reversed. */
        fun decisionsMadeIn(bounds: WeekBounds, items: List<ItemEntity>): List<ItemEntity> =
            items.filter {
                live(it) && it.kind == ItemKind.DECISION.name && it.createdAt in bounds &&
                    it.status != ItemStatus.SUPERSEDED.name && it.status != ItemStatus.REVERSED.name
            }.sortedByDescending { it.createdAt }

        /** Only reviewed, undeleted items count: what is on the board. */
        private fun live(it: ItemEntity) = it.deletedAt == null && it.reviewed
    }
}
