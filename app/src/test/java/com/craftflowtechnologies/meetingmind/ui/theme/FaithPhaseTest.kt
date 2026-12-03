package com.craftflowtechnologies.meetingmind.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaithPhaseTest {
    @Test fun `the hour picks the sky`() {
        assertEquals(FaithPhase.NIGHT, FaithPhase.of(4))
        assertEquals(FaithPhase.DAWN, FaithPhase.of(5))
        assertEquals(FaithPhase.DAWN, FaithPhase.of(8))
        assertEquals(FaithPhase.DAY, FaithPhase.of(9))
        assertEquals(FaithPhase.DAY, FaithPhase.of(16))
        assertEquals(FaithPhase.DUSK, FaithPhase.of(17))
        assertEquals(FaithPhase.DUSK, FaithPhase.of(19))
        assertEquals(FaithPhase.NIGHT, FaithPhase.of(20))
        assertEquals(FaithPhase.NIGHT, FaithPhase.of(0))
    }

    @Test fun `the light theme never paints a dark night sky`() {
        val night = FaithColors.sky(FaithPhase.NIGHT, dark = false)
        assertTrue("light night keeps a pastel sky", night.top.luminance() > 0.6f)
        assertFalse(night.sun)
        assertTrue(night.stars)
    }

    private fun androidx.compose.ui.graphics.Color.luminance() = 0.2126f * red + 0.7152f * green + 0.0722f * blue
}
