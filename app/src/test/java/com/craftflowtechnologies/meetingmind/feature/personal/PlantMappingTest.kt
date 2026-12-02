package com.craftflowtechnologies.meetingmind.feature.personal

import com.craftflowtechnologies.meetingmind.core.practice.Practice
import com.craftflowtechnologies.meetingmind.core.practice.PracticeState
import com.craftflowtechnologies.meetingmind.core.practice.Rhythm
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** The line under a plant in its sheet: planted today, waiting for its first day, then days kept. */
class PlantMappingTest {
    private val zone = ZoneOffset.UTC
    private val saturday = LocalDate.of(2026, 11, 7)

    private fun practice(startedOn: LocalDate, days: Set<LocalDate> = emptySet()) = Practice(
        id = "p", title = "Protect the first hour", sourceNoteId = null, sourceTitle = null, taskId = null,
        rhythm = Rhythm.WEEKDAYS, remindMinutes = null, checkInWeeks = 2,
        startedAt = startedOn.atStartOfDay(zone).toInstant().toEpochMilli(), checkInAt = null,
        state = PracticeState.GROWING, endedAt = null, createdAt = 0, updatedAt = 0, days = days
    )

    @Test fun `planted today says so, only on that day`() {
        assertEquals("Planted today", PlantMapping.toUi(practice(saturday), saturday, zone).windowLine)
        // Planted on a Saturday for weekdays: on Sunday nothing was due yet.
        assertEquals("Its first day is coming up", PlantMapping.toUi(practice(saturday), saturday.plusDays(1), zone).windowLine)
        assertEquals("0 of 1 day kept since you planted it", PlantMapping.toUi(practice(saturday), saturday.plusDays(2), zone).windowLine)
    }
}
