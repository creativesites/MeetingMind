package com.craftflowtechnologies.meetingmind.feature.work

import com.craftflowtechnologies.meetingmind.core.agent.ZuriDeed
import com.craftflowtechnologies.meetingmind.core.work.ZuriDial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "What Zuri did" block and the dial sheet, checked without a screen. */
class ZuriDidRowsTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    private fun deed(id: String, at: Long, undone: Boolean = false, source: String? = "Pasted text") =
        ZuriDeed(id, at, "Added the task \"$id\"", source, "TASK", id, "p1", "chg_$id", undone)

    @Test fun firstVisitHasNoSinceLine() {
        assertNull(ZuriDidRows.headline(listOf(deed("a", now - hour)), lastSeen = 0L))
    }

    @Test fun headlineCountsOnlyWhatIsNewAndStillStands() {
        val deeds = listOf(deed("a", now - hour), deed("b", now - 2 * hour, undone = true), deed("c", now - 30 * hour))
        assertEquals("Zuri did 1 thing since you were last here", ZuriDidRows.headline(deeds, lastSeen = now - 5 * hour))
        assertEquals("Zuri did 2 things since you were last here", ZuriDidRows.headline(deeds, lastSeen = now - 40 * hour))
        assertNull(ZuriDidRows.headline(deeds, lastSeen = now))
    }

    @Test fun showsThreeNewestThenOffersTheRest() {
        val deeds = (1..5).map { deed("d$it", now - it * hour) }.shuffled()
        assertEquals(listOf("d1", "d2", "d3"), ZuriDidRows.shown(deeds, all = false).map { it.id })
        assertEquals(5, ZuriDidRows.shown(deeds, all = true).size)
        assertEquals("Show 2 more", ZuriDidRows.moreLabel(deeds))
        assertNull(ZuriDidRows.moreLabel(deeds.take(3)))
    }

    @Test fun metaSaysWhereItCameFromAndWhenItWasPutBack() {
        val line = ZuriDidRows.meta(deed("a", now - 10_000L, undone = true), now)
        assertTrue(line.startsWith("Pasted text · Just now"))
        assertTrue(line.endsWith("Put back"))
        assertEquals("Just now", ZuriDidRows.meta(deed("b", now - 10_000L, source = null), now))
    }

    @Test fun theWindowIsTwoWeeks() {
        assertEquals(now - 14 * 24 * hour, ZuriDidRows.windowStart(now))
    }

    @Test fun onlyHandleCarriesANoteOnTheDialSheet() {
        assertNull(ZuriDialCopy.note(ZuriDial.WATCH, mayHandle = false, locked = true))
        assertNull(ZuriDialCopy.note(ZuriDial.PROPOSE, mayHandle = false, locked = false))
        assertNull(ZuriDialCopy.note(ZuriDial.HANDLE, mayHandle = true, locked = false))
        assertEquals(ZuriDialCopy.PAID, ZuriDialCopy.note(ZuriDial.HANDLE, mayHandle = false, locked = false))
        assertEquals(ZuriDialCopy.LOCKED_PROJECT, ZuriDialCopy.note(ZuriDial.HANDLE, mayHandle = true, locked = true))
    }
}
