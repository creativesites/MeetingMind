package com.craftflowtechnologies.meetingmind.feature.work.alive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkylineMathTest {

    @Test
    fun theDaySpansSevenToSevenInsideTheInset() {
        assertEquals(24f, SkylineMath.x(7 * 60, 412f), 0.01f)
        assertEquals(388f, SkylineMath.x(19 * 60, 412f), 0.01f)
        assertEquals(206f, SkylineMath.x(13 * 60, 412f), 0.01f)
    }

    @Test
    fun timesOutsideTheDayStayOnTheEdges() {
        assertEquals(24f, SkylineMath.x(5 * 60, 412f), 0.01f)
        assertEquals(388f, SkylineMath.x(23 * 60, 412f), 0.01f)
    }

    @Test
    fun longerMeetingsStandTallerWithinBounds() {
        assertTrue(SkylineMath.towerHeight(60) > SkylineMath.towerHeight(15))
        assertEquals(0.38f, SkylineMath.towerHeight(0), 0.001f)
        assertEquals(0.92f, SkylineMath.towerHeight(240), 0.001f)
    }

    @Test
    fun theBeamTipsTowardWhoeverOwesMoreAndCaps() {
        assertEquals(0f, SkylineMath.beamTilt(2, 2), 0.001f)
        assertEquals(4f, SkylineMath.beamTilt(2, 3), 0.001f)
        assertEquals(-8f, SkylineMath.beamTilt(3, 1), 0.001f)
        assertEquals(12f, SkylineMath.beamTilt(0, 9), 0.001f)
        assertEquals(-12f, SkylineMath.beamTilt(9, 0), 0.001f)
    }

    @Test
    fun sceneryNoiseIsRepeatableAndInRange() {
        repeat(50) { i ->
            val v = SkylineMath.noise(i, 3)
            assertTrue(v in 0f..1f)
            assertEquals(v, SkylineMath.noise(i, 3), 0f)
        }
    }

    @Test
    fun initialsComeFromFirstAndLastNames() {
        assertEquals("TM", aliveInitials("Thandi Mokoena"))
        assertEquals("JA", aliveInitials("  joel  van adeyemi "))
        assertEquals("PR", aliveInitials("Priya"))
        assertEquals("?", aliveInitials("   "))
    }
}
