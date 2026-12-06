package com.craftflowtechnologies.meetingmind.core.work

import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** The work week's boundaries and its figures, as plain functions over rows. Thursday 3 Dec 2026 is "now". */
class WeekTotalsTest {
    private val zone: ZoneId = ZoneId.of("UTC")
    private val workDays = setOf(2, 3, 4, 5, 6) // Mon..Fri, Calendar numbering

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0, s: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min, s).atZone(zone).toInstant().toEpochMilli()

    private fun meeting(id: String, createdAt: Long, type: String = "GENERAL") = MeetingEntity(
        id = id, title = id, createdAt = createdAt, durationMs = 60_000, source = "LOCAL_RECORDING", audioFilePath = null,
        status = "READY", participantCount = 2, language = "en", summaryText = null, recordingType = type
    )

    private fun item(
        id: String, kind: String, status: String, createdAt: Long, closedAt: Long? = null,
        updatedAt: Long = createdAt, reviewed: Boolean = true, deletedAt: Long? = null
    ) = ItemEntity(
        id = id, kind = kind, status = status, text = id, createdAt = createdAt, updatedAt = updatedAt,
        closedAt = closedAt, reviewed = reviewed, deletedAt = deletedAt
    )

    @Test fun thursday_week_runs_monday_to_saturday_for_work_days() {
        val b = WorkWeeks.of(at(2026, 12, 3, 10), workDays, zone)
        assertEquals(at(2026, 11, 30), b.startMs)
        assertEquals(at(2026, 12, 5), b.endMs)
        assertEquals(
            listOf(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 4)),
            b.days
        )
    }

    @Test fun sunday_belongs_to_the_week_that_started_the_monday_before() {
        val b = WorkWeeks.of(at(2026, 12, 6, 20), workDays, zone)
        assertEquals(at(2026, 11, 30), b.startMs)
        assertEquals(at(2026, 12, 5), b.endMs)
    }

    @Test fun monday_midnight_starts_a_new_week_and_the_old_one_ends_there() {
        assertEquals(at(2026, 12, 7), WorkWeeks.of(at(2026, 12, 7, 0), workDays, zone).startMs)
        assertEquals(at(2026, 12, 5), WorkWeeks.of(at(2026, 12, 4, 23, 59, 59), workDays, zone).endMs)
    }

    @Test fun a_saturday_work_day_extends_the_week_and_a_day_off_is_left_out() {
        val withSaturday = WorkWeeks.of(at(2026, 12, 3), setOf(2, 3, 4, 5, 6, 7), zone)
        assertEquals(at(2026, 12, 6), withSaturday.endMs)
        assertEquals(6, withSaturday.days.size)
        // Thursday is a day off: the week's last work day is Friday, so it ends on Saturday's midnight.
        val thursdayOff = WorkWeeks.of(at(2026, 12, 3), setOf(2, 3, 4, 6), zone)
        assertEquals(LocalDate.of(2026, 12, 4), thursdayOff.days.last())
        assertEquals(at(2026, 12, 5), thursdayOff.endMs)
    }

    @Test fun no_work_days_gives_an_empty_week() {
        val b = WorkWeeks.of(at(2026, 12, 3), emptySet(), zone)
        assertEquals(emptyList<LocalDate>(), b.days)
        assertEquals(at(2026, 11, 30), b.startMs)
        assertEquals(at(2026, 12, 7), b.endMs)
        assertEquals(0, WeekTotals.of(b, listOf(meeting("m", at(2026, 12, 1, 10))), emptyList()).meetings)
    }

    @Test fun day_index_is_null_outside_the_week_and_on_days_off() {
        val b = WorkWeeks.of(at(2026, 12, 3), workDays, zone)
        assertEquals(0, b.dayIndexOf(at(2026, 11, 30, 0)))
        assertEquals(0, b.dayIndexOf(at(2026, 11, 30, 23, 59)))
        assertEquals(4, b.dayIndexOf(at(2026, 12, 4, 12)))
        assertNull(b.dayIndexOf(at(2026, 12, 5, 9))) // Saturday, a day off
        assertNull(b.dayIndexOf(at(2026, 11, 29, 23, 59))) // the Sunday before
    }

    @Test fun meetings_are_counted_per_work_day_and_only_inside_the_week() {
        val b = WorkWeeks.of(at(2026, 12, 3), workDays, zone)
        val meetings = listOf(
            meeting("mon-start", at(2026, 11, 30, 0)),
            meeting("mon-late", at(2026, 11, 30, 23, 59, 59)),
            meeting("wed", at(2026, 12, 2, 14)),
            meeting("sermon", at(2026, 12, 2, 9), type = "SERMON"),
            meeting("saturday", at(2026, 12, 5, 10)),
            meeting("last-friday", at(2026, 11, 27, 10)),
            meeting("next-monday", at(2026, 12, 7, 9))
        )
        val totals = WeekTotals.of(b, meetings, emptyList()) { it.recordingType != "SERMON" }
        assertEquals(listOf(2, 0, 1, 0, 0), totals.meetingsPerDay)
        assertEquals(3, totals.meetings)
        assertEquals(b.days.map { b.dayStartMs(it) }, totals.dayStarts)
        assertEquals(b.startMs, totals.startMs)
        assertEquals(b.endMs, totals.endMs)
    }

    @Test fun promises_kept_are_completed_commitments_closed_this_week() {
        val b = WorkWeeks.of(at(2026, 12, 3), workDays, zone)
        val items = listOf(
            // Counts: closed on Tuesday.
            item("closed-tue", "COMMITMENT", "COMPLETED", at(2026, 11, 20), closedAt = at(2026, 12, 1, 15)),
            // Counts: no close time kept, so the last change (Wednesday) decides.
            item("no-close-wed", "COMMITMENT", "COMPLETED", at(2026, 11, 20), closedAt = null, updatedAt = at(2026, 12, 2, 9)),
            // Not this week: closed last week.
            item("closed-last-week", "COMMITMENT", "COMPLETED", at(2026, 11, 20), closedAt = at(2026, 11, 26)),
            // Not reviewed yet, so not on the board.
            item("unreviewed", "COMMITMENT", "COMPLETED", at(2026, 11, 20), closedAt = at(2026, 12, 1), reviewed = false),
            // Still open.
            item("open", "COMMITMENT", "OPEN", at(2026, 11, 20)),
            // Deleted.
            item("deleted", "COMMITMENT", "COMPLETED", at(2026, 11, 20), closedAt = at(2026, 12, 1), deletedAt = at(2026, 12, 1)),
            // A decision is not a promise.
            item("decision", "DECISION", "ACTIVE", at(2026, 12, 1))
        )
        val totals = WeekTotals.of(b, emptyList(), items)
        assertEquals(2, totals.promisesKept)
        assertEquals(2, WeekTotals.promisesKeptIn(b, items).size)
    }

    @Test fun decisions_are_decisions_made_this_week_not_superseded_or_reversed() {
        val b = WorkWeeks.of(at(2026, 12, 3), workDays, zone)
        val items = listOf(
            item("active-mon", "DECISION", "ACTIVE", at(2026, 11, 30, 10)),
            item("proposed-tue", "DECISION", "PROPOSED", at(2026, 12, 1, 10)),
            item("superseded", "DECISION", "SUPERSEDED", at(2026, 12, 1, 11)),
            item("reversed", "DECISION", "REVERSED", at(2026, 12, 1, 12)),
            item("last-week", "DECISION", "ACTIVE", at(2026, 11, 26, 10)),
            item("a-risk", "RISK", "OPEN", at(2026, 12, 1, 10)),
            item("unreviewed", "DECISION", "ACTIVE", at(2026, 12, 1, 10), reviewed = false)
        )
        val totals = WeekTotals.of(b, emptyList(), items)
        assertEquals(2, totals.decisions)
    }

    @Test fun a_quiet_week_is_all_zeros_not_missing() {
        val b = WorkWeeks.of(at(2026, 12, 3), workDays, zone)
        val totals = WeekTotals.of(b, emptyList(), emptyList())
        assertEquals(listOf(0, 0, 0, 0, 0), totals.meetingsPerDay)
        assertEquals(0, totals.meetings)
        assertEquals(0, totals.promisesKept)
        assertEquals(0, totals.decisions)
    }
}
