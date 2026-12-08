package com.craftflowtechnologies.meetingmind.core.work.pages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The page gate: one page per project free, more needs Pro; confidential pages never share. */
class PageGateTest {
    @Test
    fun oneFreePagePerProjectThenProOnly() {
        assertTrue(PageGate.mayCreate(existingPages = 0, unlimited = false))
        assertFalse(PageGate.mayCreate(existingPages = 1, unlimited = false))
        assertFalse(PageGate.mayCreate(existingPages = 4, unlimited = false))
        assertTrue(PageGate.mayCreate(existingPages = 4, unlimited = true))
    }

    @Test
    fun theFreePageIsComposedByZuriAndMorePagesNeedPro() {
        assertTrue(PageGate.mayComposeWithAi(existingPages = 0, unlimited = false))
        assertFalse(PageGate.mayComposeWithAi(existingPages = 1, unlimited = false))
        assertTrue(PageGate.mayComposeWithAi(existingPages = 5, unlimited = true))
    }

    @Test
    fun refreshingWordsIsProOnly() {
        assertFalse(PageGate.mayRefreshWords(unlimited = false))
        assertTrue(PageGate.mayRefreshWords(unlimited = true))
    }

    @Test
    fun confidentialProjectsCannotShare() {
        assertFalse(PageGate.mayShare(confidential = true))
        assertTrue(PageGate.mayShare(confidential = false))
    }

    @Test
    fun freePageLimitIsOne() {
        assertEquals(1, PageGate.FREE_PAGES_PER_PROJECT)
    }
}
