package com.craftflowtechnologies.meetingmind.core.calendar

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/** A stretch of time in epoch milliseconds, end exclusive. */
data class TimeRange(val startMs: Long, val endMs: Long) {
    fun overlaps(other: TimeRange): Boolean = startMs < other.endMs && other.startMs < endMs
}

/** The hours a person books in. Default 9 to 17, Monday to Friday, in the phone's zone. */
data class WorkingHours(val startHour: Int = 9, val endHour: Int = 17, val weekdaysOnly: Boolean = true)

/** Whether the person would like the meeting in the morning or the afternoon. */
enum class TimePreference { ANY, MORNING, AFTERNOON }

/** A free time the Scheduler can offer, with the one-line reason it's offered. */
data class Slot(val startMs: Long, val endMs: Long, val reason: String)

/**
 * Finds free slots from the person's own busy time. Pure: no provider, no clock, no zone of its own.
 *
 * Attendee free/busy is not available on the phone, so the reasons never claim that someone else is
 * free unless the caller says [attendeesKnown] is true.
 */
object SlotFinder {

    /** Slots start on quarter hours. */
    const val STEP_MS = 15 * 60_000L
    const val COUNT = 3

    /**
     * The best [COUNT] slots of [durationMin] minutes between [from] and [until].
     *
     * [busy] is every event that blocks the person's time. [focus] are the
     * protected focus blocks: they block time too, and a slot that starts right after one gets the
     * reason saying so. Slots prefer [preference] when it can be met, one per day first.
     */
    fun find(
        from: Long,
        until: Long,
        durationMin: Int,
        busy: List<TimeRange>,
        focus: List<TimeRange> = emptyList(),
        hours: WorkingHours = WorkingHours(),
        zone: ZoneId = ZoneId.systemDefault(),
        preference: TimePreference = TimePreference.ANY,
        attendeesKnown: Boolean = false,
    ): List<Slot> {
        if (durationMin <= 0 || until <= from || hours.endHour <= hours.startHour) return emptyList()
        val durationMs = durationMin * 60_000L
        val blocked = (busy + focus).sortedBy { it.startMs }
        val focusEnds = focus.map { it.endMs }.toSet()
        val candidates = mutableListOf<Candidate>()

        var day = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
        val lastDay = Instant.ofEpochMilli(until).atZone(zone).toLocalDate()
        while (!day.isAfter(lastDay)) {
            val isWeekend = day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY
            if (!(hours.weekdaysOnly && isWeekend)) {
                val winStart = day.atTime(hours.startHour, 0).atZone(zone).toInstant().toEpochMilli()
                val winEnd = day.atTime(hours.endHour, 0).atZone(zone).toInstant().toEpochMilli()
                val lo = maxOf(winStart, roundUp(from))
                val hi = minOf(winEnd, until)
                if (lo < hi) {
                    var cursor = lo
                    for (b in blocked) {
                        if (b.endMs <= cursor || b.startMs >= hi) continue
                        addGap(cursor, minOf(b.startMs, hi), durationMs, focusEnds, candidates)
                        cursor = maxOf(cursor, b.endMs)
                        if (cursor >= hi) break
                    }
                    if (cursor < hi) addGap(cursor, hi, durationMs, focusEnds, candidates)
                }
            }
            day = day.plusDays(1)
        }

        fun matches(c: Candidate): Boolean {
            val hour = Instant.ofEpochMilli(c.startMs).atZone(zone).hour
            return when (preference) {
                TimePreference.ANY -> true
                TimePreference.MORNING -> hour < 12
                TimePreference.AFTERNOON -> hour >= 12
            }
        }

        val ordered = candidates.sortedWith(compareBy<Candidate>({ !matches(it) }, { it.startMs }))
        val picked = mutableListOf<Candidate>()
        val days = mutableSetOf<java.time.LocalDate>()
        // One slot per day first, so the three offers are not all on the same afternoon.
        for (c in ordered) {
            if (picked.size == COUNT) break
            val d = Instant.ofEpochMilli(c.startMs).atZone(zone).toLocalDate()
            if (days.add(d)) picked += c
        }
        for (c in ordered) {
            if (picked.size == COUNT) break
            if (c !in picked) picked += c
        }
        return picked.sortedBy { it.startMs }.map { c ->
            Slot(c.startMs, c.startMs + durationMs, reasonFor(c, preference, zone, attendeesKnown, matches(c)))
        }
    }

    private data class Candidate(val startMs: Long, val afterFocus: Boolean)

    private fun addGap(
        gapStart: Long,
        gapEnd: Long,
        durationMs: Long,
        focusEnds: Set<Long>,
        out: MutableList<Candidate>,
    ) {
        val start = roundUp(gapStart)
        if (start + durationMs > gapEnd) return
        out += Candidate(start, afterFocus = focusEnds.any { it in gapStart..start })
    }

    private fun reasonFor(c: Candidate, preference: TimePreference, zone: ZoneId, attendeesKnown: Boolean, matched: Boolean): String = when {
        c.afterFocus -> "Right after your focus block"
        preference != TimePreference.ANY && matched ->
            if (preference == TimePreference.MORNING) "A morning slot, as you asked" else "An afternoon slot, as you asked"
        attendeesKnown -> "You're both free"
        else -> "You're free"
    }

    private fun roundUp(ms: Long): Long = ((ms + STEP_MS - 1) / STEP_MS) * STEP_MS
}
