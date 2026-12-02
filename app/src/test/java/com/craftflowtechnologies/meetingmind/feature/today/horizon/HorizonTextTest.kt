package com.craftflowtechnologies.meetingmind.feature.today.horizon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HorizonTextTest {

    @Test
    fun countdownReadsNowMinutesHoursAndDays() {
        assertEquals("Now" to "", HorizonText.countdown(0))
        assertEquals("Now" to "", HorizonText.countdown(-5))
        assertEquals("42" to "min", HorizonText.countdown(42))
        assertEquals("3h" to "6 min", HorizonText.countdown(186))
        assertEquals("2h" to "", HorizonText.countdown(120))
        assertEquals("1d" to "", HorizonText.countdown(24 * 60 + 30))
    }

    @Test
    fun ringFillsOverTheLastThreeHours() {
        assertEquals(1f, HorizonText.ringProgress(0), 0.001f)
        assertEquals(0.5f, HorizonText.ringProgress(90), 0.001f)
        assertEquals(0.04f, HorizonText.ringProgress(600), 0.001f)
    }

    @Test
    fun minutesAndShortText() {
        assertEquals("42 min", HorizonText.minutes(42))
        assertEquals("2 h", HorizonText.minutes(120))
        assertEquals("1 h 5 m", HorizonText.minutes(65))
        assertEquals("abc", HorizonText.short("  abc ", 10))
        assertEquals("abcd…", HorizonText.short("abcdefgh", 5))
    }

    @Test
    fun lanternsWalkLeftToRightAndStayOnTheHill() {
        val morning = lanternPoint(8f)
        val noon = lanternPoint(13f)
        val night = lanternPoint(23f)
        assertTrue(morning.first < noon.first && noon.first < night.first)
        // The path arcs upward in the middle of the day (smaller y is higher).
        assertTrue(noon.second < morning.second && noon.second < night.second)
        // Before 6:00 and after midnight are clamped to the edges, not drawn off-screen.
        assertEquals(lanternPoint(2f), lanternPoint(5f))
        assertTrue(lanternPoint(30f).first <= 412f)
    }
}
