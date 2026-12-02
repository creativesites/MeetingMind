package com.craftflowtechnologies.meetingmind.ui

import com.craftflowtechnologies.meetingmind.ui.theme.AccentChoice
import com.craftflowtechnologies.meetingmind.ui.theme.Appearance
import com.craftflowtechnologies.meetingmind.ui.theme.GraphiteColors
import com.craftflowtechnologies.meetingmind.ui.theme.HomeSection
import com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle
import com.craftflowtechnologies.meetingmind.ui.theme.PaperColors
import com.craftflowtechnologies.meetingmind.ui.theme.TextSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test fun roundTripsEveryChoice() {
        val a = Appearance(AccentChoice.ROSE, TextSize.LARGE, HomeStyle.CALM, setOf(HomeSection.STORIES, HomeSection.FOR_YOU))
        assertEquals(a, Appearance.decode(a.encode()))
        assertEquals(Appearance(), Appearance.decode(Appearance().encode()))
    }

    @Test fun unreadableValuesFallBackFieldByField() {
        assertEquals(Appearance(), Appearance.decode(null))
        assertEquals(Appearance(), Appearance.decode("garbage"))
        val partial = Appearance.decode("TEAL|HUGE|CALM|STORIES,NOPE")
        assertEquals(AccentChoice.TEAL, partial.accent)
        assertEquals(TextSize.DEFAULT, partial.textSize)
        assertEquals(HomeStyle.CALM, partial.homeStyle)
        assertEquals(setOf(HomeSection.STORIES), partial.hidden)
    }

    @Test fun newAndExistingInstallsBothOpenHorizon() {
        assertEquals(HomeStyle.HORIZON, Appearance.decode(null, existingInstall = true).homeStyle)
        assertEquals(HomeStyle.HORIZON, Appearance.decode("TEAL|DEFAULT||", existingInstall = true).homeStyle)
        assertEquals(HomeStyle.HORIZON, Appearance.decode(null, existingInstall = false).homeStyle)
        assertEquals(HomeStyle.HORIZON, Appearance.decode(null).homeStyle)
    }

    @Test fun aStoredChoiceOfASelectableHomeWins() {
        val stored = Appearance(homeStyle = HomeStyle.CALM).encode()
        assertEquals(HomeStyle.CALM, Appearance.decode(stored, existingInstall = true).homeStyle)
        assertEquals(HomeStyle.CALM, Appearance.decode(stored, existingInstall = false).homeStyle)
        assertEquals(HomeStyle.TODAY, Appearance.decode(Appearance(homeStyle = HomeStyle.TODAY).encode()).homeStyle)
        // A stored "TODAY" is kept as Today, not moved to Horizon.
        assertEquals(HomeStyle.TODAY, Appearance.decode("INDIGO|DEFAULT|TODAY|", existingInstall = true).homeStyle)
        assertEquals(HomeStyle.TODAY, Appearance.decode("INDIGO|DEFAULT|TODAY|", existingInstall = false).homeStyle)
        assertEquals(HomeStyle.HORIZON, Appearance.decode(Appearance(homeStyle = HomeStyle.HORIZON).encode()).homeStyle)
        val learning = Appearance(homeStyle = HomeStyle.LEARNING).encode()
        assertEquals(HomeStyle.LEARNING, Appearance.decode(learning, existingInstall = true).homeStyle)
        assertEquals(HomeStyle.LEARNING, Appearance.decode(learning, existingInstall = false).homeStyle)
    }

    @Test fun retiredHomesOpenHorizon() {
        // Everyday and Focus are no longer offered: a saved choice of either opens Horizon.
        assertEquals(HomeStyle.HORIZON, Appearance.decode(Appearance(homeStyle = HomeStyle.FOCUS).encode()).homeStyle)
        assertEquals(HomeStyle.HORIZON, Appearance.decode(Appearance(homeStyle = HomeStyle.EVERYDAY).encode()).homeStyle)
    }

    @Test fun onlyTheVisibleHomesAreSelectable() {
        assertEquals(listOf(HomeStyle.HORIZON, HomeStyle.TODAY, HomeStyle.PERSONAL, HomeStyle.PROFESSIONAL, HomeStyle.LEARNING, HomeStyle.CALM), HomeStyle.SELECTABLE)
    }

    @Test fun accentRecolorsBothPalettesAndKeepsTheRest() {
        AccentChoice.entries.forEach { c ->
            val dark = c.on(GraphiteColors)
            val light = c.on(PaperColors)
            assertEquals(c.dark, dark.accent)
            assertEquals(c.light, light.accent)
            assertEquals(GraphiteColors.ink, dark.ink)
            assertEquals(PaperColors.background, light.background)
        }
        assertNotEquals(AccentChoice.ROSE.on(GraphiteColors).accent, AccentChoice.INDIGO.on(GraphiteColors).accent)
    }

    @Test fun defaultIsHorizonWithEverythingShown() {
        val a = Appearance()
        assertEquals(HomeStyle.HORIZON, a.homeStyle)
        assertTrue(HomeSection.entries.all { a.shows(it) })
        assertFalse(a.copy(hidden = setOf(HomeSection.TIMELINE)).shows(HomeSection.TIMELINE))
    }
}

/** The accent is a token: every choice must read on both themes (docs/PLAN_PROFESSIONAL.md §8.7). */
class AccentTokenTest {
    private fun lum(c: androidx.compose.ui.graphics.Color): Double {
        fun ch(v: Float) = v.toDouble().let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }
    private fun contrast(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double =
        (maxOf(lum(a), lum(b)) + 0.05) / (minOf(lum(a), lum(b)) + 0.05)

    @org.junit.Test fun theProfessionalChoicesAreOffered() {
        val names = com.craftflowtechnologies.meetingmind.ui.theme.AccentChoice.entries.map { it.name }
        listOf("INDIGO", "TEAL", "SLATE", "EMERALD", "CRIMSON").forEach { org.junit.Assert.assertTrue("$it missing", it in names) }
    }

    @org.junit.Test fun everyAccentReadsOnBothThemes() {
        com.craftflowtechnologies.meetingmind.ui.theme.AccentChoice.entries.forEach { a ->
            val dark = a.on(com.craftflowtechnologies.meetingmind.ui.theme.GraphiteColors)
            val light = a.on(com.craftflowtechnologies.meetingmind.ui.theme.PaperColors)
            org.junit.Assert.assertTrue("${a.name} on Graphite", contrast(dark.accent, dark.background) >= 3.0)
            org.junit.Assert.assertTrue("${a.name} on Paper", contrast(light.accent, light.background) >= 3.0)
            org.junit.Assert.assertNotEquals(dark.accent, light.accent)
        }
    }

    @org.junit.Test fun aSavedChoiceSurvivesItsEncoding() {
        val a = com.craftflowtechnologies.meetingmind.ui.theme.Appearance(accent = com.craftflowtechnologies.meetingmind.ui.theme.AccentChoice.CRIMSON)
        org.junit.Assert.assertEquals(a, com.craftflowtechnologies.meetingmind.ui.theme.Appearance.decode(a.encode()))
    }
}
