package com.craftflowtechnologies.meetingmind.feature.work

import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.PulseEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Prepare's own agenda: where it is kept, and what "Grill me" and "Prepare me" send to Zuri. */
class PrepAskTest {
    @Test fun oneAgendaPerEventProjectOrPerson() {
        assertEquals("event:cal-7", PrepAsk.key(PrepTarget.Event(PulseEvent("cal-7", "Acme review", 0L, 1L))))
        assertEquals("project:p1", PrepAsk.key(PrepTarget.Entity(ContextType.PROJECT, "p1")))
        assertEquals("person:sam", PrepAsk.key(PrepTarget.Entity(ContextType.PERSON, "sam")))
    }

    @Test fun grillNamesTheMeetingAndCarriesTheAgendaAsWritten() {
        val ask = PrepAsk.grill("Acme design review", "  1. Pricing: annual only\n2. Who signs?  ")
        assertTrue(ask.startsWith("Grill me for Acme design review."))
        assertTrue(ask.contains("one hard question at a time"))
        assertTrue(ask.endsWith("My agenda and notes for it:\n1. Pricing: annual only\n2. Who signs?"))
    }

    @Test fun withNoAgendaTheAskStandsOnItsOwn() {
        val ask = PrepAsk.prepare("Acme design review", "   ")
        assertTrue(ask.startsWith("Prepare me for Acme design review."))
        assertFalse(ask.contains("My agenda"))
        assertTrue(PrepAsk.grill("", "").startsWith("Grill me for my next meeting."))
    }

    @Test fun aVeryLongAgendaIsCutNotRefused() {
        val ask = PrepAsk.prepare("Board", "x".repeat(PrepAsk.MAX_AGENDA + 500))
        assertEquals(PrepAsk.MAX_AGENDA, ask.substringAfter("My agenda and notes for it:\n").length)
    }
}
