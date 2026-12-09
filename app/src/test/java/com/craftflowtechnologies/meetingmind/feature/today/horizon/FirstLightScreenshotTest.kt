package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionSettings
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.timeline.SkyPhase
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionSettingsSource
import com.craftflowtechnologies.meetingmind.feature.settings.companion.FakeCompanionSettings
import com.craftflowtechnologies.meetingmind.ui.theme.FirstLightColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The First Light home (design/home-first-light): the hero in every sky, for someone new and someone returning. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class FirstLightScreenshotTest {
    @get:Rule val compose = createComposeRule()

    // Test-only sample content: it never reaches the app.
    private fun returning(hour: Int, lead: String?, cta: String? = null, records: Boolean = false, onPrimary: () -> Unit = {}, onCompanion: () -> Unit = {}) = HorizonHeroModel(
        hour = hour, minute = 10, eyebrow = "Wed 9 Dec · %02d:10".format(hour),
        headline = HorizonText.headline(hour, "Thandi"), lead = lead, leadIsVoice = true,
        primaryLabel = cta ?: "Record", primaryRecords = cta == null || records, onPrimary = onPrimary,
        companionLabel = "Talk to Zuri", onCompanion = onCompanion,
        companionState = if (hour >= 22 || hour < 5) CompanionState.SLEEPY else CompanionState.IDLE
    )

    private fun first(hour: Int, companion: Boolean = true) = HorizonHeroModel(
        hour = hour, minute = 10, eyebrow = "Wed 9 Dec · %02d:10".format(hour),
        headline = HorizonText.FIRST_HEADLINE, lead = HorizonText.FIRST_LEAD, leadIsVoice = false,
        primaryLabel = "Record", primaryRecords = true, onPrimary = {},
        companionLabel = "Meet Zuri".takeIf { companion }, onCompanion = {}, companionState = CompanionState.CURIOUS
    )

    private val stops = listOf(
        HorizonStop("1", "09:00", "Stand-up", Color.Gray, past = true) {},
        HorizonStop("2", "11:30", "Budget review", Color.Gray, past = false) {},
        HorizonStop("3", "16:00", "Economics 101", Color.Gray, past = false) {}
    )
    private val spark = HorizonSpark(
        quote = "Nobody wants a third tier until the second one sells.",
        source = "Pricing review · Mon", onOpen = {},
        plays = listOf("Surprise me" to {}, "Quiz me" to {}, "Challenge me" to {})
    )

    @Composable
    private fun Page(dark: Boolean, model: HorizonHeroModel, companion: Boolean = true, fontScale: Float = 1f, below: @Composable () -> Unit = {}) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalCompanionForceCanvas provides true,
            LocalCompanionReducedMotion provides true,
            LocalCompanionSettingsSource provides FakeCompanionSettings(CompanionSettings(form = if (companion) CompanionSettings().form else null, sounds = false)),
            LocalDensity provides Density(density.density, fontScale)
        ) {
            MeetMindTheme(darkTheme = dark) {
                Column(Modifier.fillMaxSize().background(MM.colors.background).verticalScroll(rememberScrollState())) {
                    HorizonHero(
                        model = model, scrollOffset = { 0 }, onSearch = {},
                        menu = { Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Apps, contentDescription = "Menu", tint = MM.colors.ink) } }
                    )
                    below()
                }
            }
        }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/first_light_$name.png")

    @Test fun returningThroughTheDay_light() = hours(dark = false)
    @Test fun returningThroughTheDay_dark() = hours(dark = true)

    private fun hours(dark: Boolean) {
        val hour = androidx.compose.runtime.mutableIntStateOf(7)
        val leads = mapOf(
            3 to (HorizonText.keptLine(4) to "See the day"),
            6 to ("Your notes from “Sunday service” are ready." to "Read them"),
            7 to ("“Stand-up” starts in 12 minutes." to "Record"),
            13 to (HorizonText.QUIET_LINE to null),
            18 to ("Two tasks are due today." to "See tasks"),
            20 to ("Today's reading is “The patient farmer”." to "Read it"),
            23 to (HorizonText.keptLine(4) to "See the day")
        )
        compose.setContent {
            val (lead, cta) = leads.getValue(hour.intValue)
            Page(dark, returning(hour.intValue, lead, cta, records = cta == "Record")) {
                HorizonDayThread(stops, Modifier.padding(top = 20.dp))
                HorizonSparkSection(spark, Modifier.padding(top = 24.dp))
            }
        }
        for (h in listOf(6, 7, 13, 18, 20, 23, 3)) {
            hour.intValue = h
            compose.waitForIdle()
            compose.onNodeWithTag("horizon_hero_headline").assertIsDisplayed()
            compose.onNodeWithTag("horizon_hero_action").assertIsDisplayed().assertHasClickAction()
            shot("returning_${if (dark) "dark" else "light"}_%02d".format(h))
        }
    }

    @Test fun firstTime_light() = firstTime(dark = false, hour = 9)
    @Test fun firstTime_dark() = firstTime(dark = true, hour = 21)

    private fun firstTime(dark: Boolean, hour: Int) {
        compose.setContent {
            Page(dark, first(hour)) {
                HorizonFirstSteps(
                    HorizonText.reasons("Zuri"),
                    listOf(
                        HorizonStart("note", "Write a note", "Start with your own words.") {},
                        HorizonStart("import", "Bring in a recording", "Audio you already have, turned into notes.") {}
                    ),
                    Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
            }
        }
        compose.onNodeWithText("Meet Zuri").assertIsDisplayed()
        compose.onNodeWithTag("horizon_first_steps").assertExists()
        shot("first_${if (dark) "dark" else "light"}")
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi", sdk = [34])
    fun smallPhoneWithLargeText_keepsTheActionOnScreen() {
        compose.setContent { Page(dark = false, model = returning(7, "“Quarterly planning with the whole regional team” starts in 12 minutes.", "Record", records = true), fontScale = 1.3f) }
        compose.onNodeWithTag("horizon_hero_action").assertIsDisplayed()
        compose.onNodeWithTag("horizon_hero_lead").assertIsDisplayed()
        shot("small_large_text_light")
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi", sdk = [34])
    fun smallPhone_firstTime_dark() {
        compose.setContent { Page(dark = true, model = first(22)) }
        compose.onNodeWithTag("horizon_hero_action").assertIsDisplayed()
        shot("small_first_dark")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi", sdk = [34])
    fun tablet_light() {
        compose.setContent { Page(dark = false, model = returning(10, HorizonText.QUIET_LINE)) { HorizonSparkSection(spark, Modifier.padding(top = 24.dp)) } }
        compose.onNodeWithTag("horizon_hero_action").assertIsDisplayed()
        shot("tablet_light")
    }

    @Test
    fun withNoCompanion_theHeroStandsOnItsOwn() {
        compose.setContent { Page(dark = false, model = first(9, companion = false), companion = false) }
        compose.onNodeWithTag("horizon_hero_companion").assertDoesNotExist()
        compose.onNodeWithTag("horizon_hero_companion_link").assertDoesNotExist()
        compose.onNodeWithTag("horizon_hero_action").assertIsDisplayed()
        shot("no_companion_light")
    }

    @Test
    fun theActionAndTheCompanionDoWhatTheySay() {
        var primary = 0
        var stage = 0
        compose.setContent { Page(dark = false, model = returning(13, HorizonText.QUIET_LINE, onPrimary = { primary++ }, onCompanion = { stage++ })) }
        compose.onNodeWithTag("horizon_hero_action").performClick()
        compose.onNodeWithTag("horizon_hero_companion_link").performClick()
        compose.onNodeWithTag("horizon_hero_companion").performClick()
        assertEquals(1, primary)
        assertEquals(2, stage)
    }

    @Test
    fun lightIsItsOwnSkyNotDarkInverted() {
        for (phase in SkyPhase.entries) {
            val paper = FirstLightColors.sky(phase, dark = false)
            val deep = FirstLightColors.sky(phase, dark = true)
            assertNotEquals(paper, deep)
            // Paper skies are light at every hour, night included; deep skies are dark at every hour.
            assertTrue("$phase paper", paper.top.luminance() > 0.6f && paper.middle.luminance() > 0.6f)
            assertTrue("$phase deep", deep.top.luminance() < 0.25f)
        }
    }

    private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
}
