package com.craftflowtechnologies.meetingmind.core.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookingRequestTest {

    @Test
    fun `reads the duration and drops the timing words from the title`() {
        val p = BookingRequest.parse("Design sync with Thandi this week, 30 minutes")

        assertEquals("Design sync with Thandi", p.title)
        assertEquals(30, p.durationMin)
        assertEquals(TimePreference.ANY, p.preference)
    }

    @Test
    fun `an hour is sixty minutes and an afternoon preference is read`() {
        val p = BookingRequest.parse("Coffee with Sam, 1 hour, afternoon")

        assertEquals("Coffee with Sam", p.title)
        assertEquals(60, p.durationMin)
        assertEquals(TimePreference.AFTERNOON, p.preference)
    }

    @Test
    fun `morning in the sentence is a morning preference and is taken out of the title`() {
        val p = BookingRequest.parse("Standup in the morning 15 min")

        assertEquals("Standup", p.title)
        assertEquals(15, p.durationMin)
        assertEquals(TimePreference.MORNING, p.preference)
    }

    @Test
    fun `an empty request has no duration and a plain title`() {
        val p = BookingRequest.parse("   ")

        assertEquals("Meeting", p.title)
        assertNull(p.durationMin)
    }

    @Test
    fun `an implausible duration is ignored`() {
        assertNull(BookingRequest.parse("Quick chat, 1 min").durationMin)
    }
}
