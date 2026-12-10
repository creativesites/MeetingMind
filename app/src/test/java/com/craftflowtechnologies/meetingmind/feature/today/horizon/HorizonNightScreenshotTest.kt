package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.craftflowtechnologies.meetingmind.core.companion.CompanionSettings
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionSettingsSource
import com.craftflowtechnologies.meetingmind.core.ui.mm.glow.GlowChip
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood
import com.craftflowtechnologies.meetingmind.feature.settings.companion.FakeCompanionSettings
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home after dark on real phone widths: the top row with the Pro chip, and the close-the-day card's buttons. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi", sdk = [34])
class HorizonNightScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val pro = AiTime(
        mood = GlowMood.PRO, fractionLeft = 0.8f, listeningUsedSeconds = 3_600, listeningLimitSeconds = 30 * 3_600,
        thinkingUsed = 10, thinkingLimit = 1_000, planLabel = "Pro", isPaid = true, refillsAtMs = 0, founderUntilMs = null, known = true
    )

    private val night = HorizonHeroModel(
        hour = 21, minute = 40, eyebrow = "Thu 10 Dec · 21:40",
        headline = HorizonText.headline(21, "Thandi"), lead = "Three things kept today. Rest well.", leadIsVoice = true,
        primaryLabel = "Record", primaryRecords = true, onPrimary = {},
        companionLabel = "Talk to Zuri", onCompanion = {}, companionState = CompanionState.IDLE
    )

    private val closeDay = HorizonCloseDay(
        eyebrow = "Today, in a few lines",
        title = "Three lights today",
        lines = listOf(
            HorizonDayLine("Work", "Budget review: the second tier waits for March numbers.", Color(0xFF7FB3FF)),
            HorizonDayLine("Faith", "Psalm 23, read slowly before lunch.", Color(0xFFFFC56B)),
            HorizonDayLine("Personal", "A long walk with Mum.", Color(0xFFB9A3FF))
        ),
        primaryLabel = "Plan tomorrow", onPrimary = {},
        secondaryLabel = "See the day", onSecondary = {}
    )

    @Composable
    private fun Page(fontScale: Float = 1f) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalCompanionForceCanvas provides true,
            LocalCompanionReducedMotion provides true,
            LocalCompanionSettingsSource provides FakeCompanionSettings(CompanionSettings(sounds = false)),
            LocalDensity provides Density(density.density, fontScale)
        ) {
            MeetMindTheme(darkTheme = true) {
                Column(Modifier.fillMaxSize().background(MM.colors.background).verticalScroll(rememberScrollState())) {
                    HorizonHero(
                        model = night, scrollOffset = { 0 }, onSearch = {},
                        menu = { Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Apps, contentDescription = "Menu", tint = MM.colors.ink) } },
                        glow = { GlowChip(time = pro, working = false, onClick = {}) }
                    )
                    HorizonCloseDayCard(closeDay, Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }

    private fun assertWhole(tag: String) {
        // A pill's label is cut when the pill is narrower than its words need; stacked, each pill spans the card.
        val pill = compose.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo().getBoundsInRoot()
        assertTrue("$tag is ${pill.width} wide", pill.width >= 200.dp)
    }

    @Test fun phone_night() {
        compose.setContent { Page() }
        compose.onNodeWithText("Plan tomorrow").assertIsDisplayed()
        assertWhole("horizon_closeday_primary")
        assertWhole("horizon_closeday_secondary")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/horizon_night_phone.png")
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", sdk = [34])
    fun smallPhone_largeText_night() {
        compose.setContent { Page(fontScale = 1.3f) }
        assertWhole("horizon_closeday_primary")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/horizon_night_small_large_text.png")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi", sdk = [34])
    fun tablet_buttonsSideBySide() {
        compose.setContent { Page() }
        val primary = compose.onNodeWithTag("horizon_closeday_primary", useUnmergedTree = true).getBoundsInRoot()
        val secondary = compose.onNodeWithTag("horizon_closeday_secondary", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("side by side on a tablet", primary.top == secondary.top)
    }
}
