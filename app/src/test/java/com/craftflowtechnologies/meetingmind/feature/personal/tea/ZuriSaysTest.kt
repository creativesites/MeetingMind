package com.craftflowtechnologies.meetingmind.feature.personal.tea

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZuriSaysTest {
    private val today = LocalDate.of(2026, 12, 24)

    @Test fun `it rains only after a recent heavy page`() {
        assertTrue(ZuriSays.heavyDay(DayPage(today, "heavy", "Long day."), today))
        assertTrue(ZuriSays.heavyDay(DayPage(today.minusDays(1), null, "I cried in the car."), today))
        assertFalse(ZuriSays.heavyDay(DayPage(today.minusDays(3), "heavy", "Long day."), today))
        assertFalse(ZuriSays.heavyDay(DayPage(today, "light", "Tomatoes came in."), today))
        assertFalse(ZuriSays.heavyDay(null, today))
    }

    @Test fun `a remark says nothing about a page Zuri may not read`() {
        val said = ZuriSays.remark("Sam rang about the rent.", null, mayRead = false, off = emptyList(), names = listOf("Sam"))
        assertFalse("Sam" in said.line)
        assertFalse("rent" in said.line)
    }

    @Test fun `a heavy page gets no joke, and an off limits name is not raised`() {
        assertEquals(TeaFeel.SOFT, ZuriSays.remark("Sam left.", "heavy", true, emptyList(), listOf("Sam")).feel)
        val said = ZuriSays.remark("Lunch with Sam. The radio still works.", null, true, listOf("Sam"), listOf("Sam"))
        assertFalse("Sam" in said.line)
        assertTrue("The radio still works" in said.line)
        assertTrue(ZuriSays.remark("Lunch with Sam.", null, true, emptyList(), listOf("Sam")).line.startsWith("Sam!"))
    }

    @Test fun `past the lock the pages' places stay quiet`() {
        assertNull(ZuriSays.badge(locked = true, heavy = true, reads = TeaReads.JOURNAL, fresh = "The neighbour", paperWaiting = true))
        val said = ZuriSays.arrival(Said(TeaFeel.GIGGLE, "12 pages in this tree."), heavy = false, locked = true, holdsPages = true)!!
        assertFalse("12" in said.line)
    }

    @Test fun `the button says what is waiting, softest first`() {
        assertEquals("Sit with me", ZuriSays.badge(false, true, TeaReads.JOURNAL, "x", true))
        assertEquals("The Tea is out", ZuriSays.badge(false, false, TeaReads.JOURNAL, "x", true))
        assertEquals("Tea: The neighbour", ZuriSays.badge(false, false, TeaReads.JOURNAL, "The neighbour", false))
        assertNull(ZuriSays.badge(false, false, TeaReads.SAID_ONLY, null, false))
    }
}
