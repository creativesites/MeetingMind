package com.craftflowtechnologies.meetingmind.feature.personal.garden

import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenAliveRulesTest {
    private val lines = GardenZuriMood.Lines(
        morning = "morning", day = "day", empty = "empty", tendedAll = "all", evening = "evening", night = "night",
        bloomed = { "bloomed $it" }, noticing = { "five minutes for $it?" }
    )
    private fun plant(title: String, bloomed: Boolean = false, resting: Boolean = false, tended: Boolean = false) =
        GardenZuriMood.PlantFacts(title, bloomed, resting, tended)

    @Test fun `late at night Zuri sleeps, whatever the garden`() {
        val m = GardenZuriMood.moment(GardenPhase.NIGHT, 23, listOf(plant("Walk", resting = true)), lines)
        assertEquals(CompanionState.SLEEPY, m.state)
        assertEquals("night", m.line)
        assertEquals(CompanionState.SLEEPY, GardenZuriMood.moment(GardenPhase.DAWN, 4, emptyList(), lines).state)
    }

    @Test fun `in the evening the question is waiting`() {
        assertEquals("evening", GardenZuriMood.moment(GardenPhase.DUSK, 19, listOf(plant("Walk")), lines).line)
    }

    @Test fun `a resting plant gets an invitation, never a count of missed days`() {
        val m = GardenZuriMood.moment(GardenPhase.DAY, 11, listOf(plant("Walk"), plant("First hour", resting = true)), lines)
        assertEquals(CompanionState.CURIOUS, m.state)
        assertEquals("five minutes for First hour?", m.line)
    }

    @Test fun `by day Zuri notices blooms, a tended garden, or an empty one`() {
        assertEquals("empty", GardenZuriMood.moment(GardenPhase.DAY, 11, emptyList(), lines).line)
        assertEquals("bloomed Lunch walk", GardenZuriMood.moment(GardenPhase.DAY, 11, listOf(plant("Lunch walk", bloomed = true), plant("A")), lines).line)
        assertEquals("all", GardenZuriMood.moment(GardenPhase.DAY, 11, listOf(plant("A", tended = true)), lines).line)
        assertEquals("day", GardenZuriMood.moment(GardenPhase.DAY, 11, listOf(plant("A")), lines).line)
        assertEquals("morning", GardenZuriMood.moment(GardenPhase.DAWN, 7, listOf(plant("A")), lines).line)
    }

    @Test fun `the gust travels left to right and never leaves its range`() {
        var peakLeft = 0f; var peakRight = 0f; var tLeft = 0f; var tRight = 0f
        var t = 0f
        while (t < Wind.Period) {
            val l = Wind.gust(t, 0f); val r = Wind.gust(t, 1f)
            assertTrue(l in 0f..1f && r in 0f..1f)
            if (l > peakLeft) { peakLeft = l; tLeft = t }
            if (r > peakRight) { peakRight = r; tRight = t }
            t += 0.05f
        }
        assertTrue(tRight > tLeft)
        assertTrue(peakLeft > 0.95f)
        assertTrue(Wind.swing(1.3f, 4f, -3f, 3f) in -3f..3f)
    }
}
