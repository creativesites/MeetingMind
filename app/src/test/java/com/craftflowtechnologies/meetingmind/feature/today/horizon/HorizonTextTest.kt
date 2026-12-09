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
    fun theLightCrossesLeftToRightAndStaysInTheSky() {
        // The sun or moon moves with its arc, and never leaves the part of the sky kept clear for it.
        assertTrue(lightX(0f) < lightX(0.5f) && lightX(0.5f) < lightX(1f))
        assertTrue(lightX(0f) >= 0.25f && lightX(1f) <= 0.8f)
        // Higher in the sky is a smaller y.
        assertTrue(lightY(1f) < lightY(0f))
    }

    @Test
    fun theHeadlineNeverSaysMorningAtNight() {
        assertEquals("Good morning, Thandi.", HorizonText.headline(8, "Thandi"))
        assertEquals("Good afternoon.", HorizonText.headline(13, null))
        assertEquals("Good evening, Thandi.", HorizonText.headline(19, " Thandi "))
        assertEquals("Still up, Thandi?", HorizonText.headline(23, "Thandi"))
        assertEquals("Still up?", HorizonText.headline(2, ""))
        assertEquals("Good morning.", HorizonText.headline(5, null))
    }

    @Test
    fun anEventAboutToStartIsSaidPlainly() {
        assertEquals("“Budget review” starts in 12 minutes.", HorizonText.soonLine("Budget review", 12))
        assertEquals("“Budget review” starts in a minute.", HorizonText.soonLine("Budget review", 1))
        assertEquals("“Budget review” has started.", HorizonText.soonLine("Budget review", 0))
        assertEquals("“Budget review” has started.", HorizonText.soonLine("Budget review", -7))
    }

    @Test
    fun whatWasKeptIsCountedInWords() {
        assertEquals("One thing kept today.", HorizonText.keptLine(1))
        assertEquals("Two things kept today.", HorizonText.keptLine(2))
        assertEquals("Ten things kept today.", HorizonText.keptLine(10))
        assertEquals("14 things kept today.", HorizonText.keptLine(14))
    }

    @Test
    fun theThirdReasonNamesTheCompanionOnlyWhenOneIsShown() {
        assertEquals(3, HorizonText.reasons("Zuri").size)
        assertTrue(HorizonText.reasons("Zuri")[2].title.startsWith("Zuri"))
        assertTrue(HorizonText.reasons(null).none { "Zuri" in it.title || "null" in it.title || "null" in it.line })
    }
}
