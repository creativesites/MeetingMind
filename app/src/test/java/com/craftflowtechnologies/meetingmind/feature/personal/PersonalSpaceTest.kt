package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPhase
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Personal's bar and its New sheet, and the whole garden page in both themes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class PersonalSpaceTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `the bar leaves with Home, moves between places, and opens New`() {
        val places = mutableListOf<PersonalPlace>()
        var home = 0; var new = 0
        rule.setContent { MMPreviewFrame(false) { PersonalBar(PersonalPlace.GARDEN, onHome = { home++ }, onPlace = { places += it }, onNew = { new++ }) } }
        rule.onNodeWithTag("vbar_garden").assertIsSelected()
        rule.onNodeWithTag("vbar_garden").performClick() // already here: nothing happens
        rule.onNodeWithTag("vbar_sky").performClick()
        rule.onNodeWithTag("vbar_seeds").performClick()
        rule.onNodeWithTag("vbar_practices").performClick()
        rule.onNodeWithTag("vbar_home").performClick()
        rule.onNodeWithTag("vbar_action").performClick()
        assertEquals(listOf(PersonalPlace.SKY, PersonalPlace.SEEDS, PersonalPlace.PRACTICES), places)
        assertEquals(1, home)
        assertEquals(1, new)
    }

    @Test fun `the New sheet offers every way in`() {
        val chosen = mutableListOf<PersonalNewChoice>()
        rule.setContent { MMPreviewFrame(false) { PersonalNewChoices("What would make tomorrow lighter?") { chosen += it } } }
        listOf("answer", "plant", "idea", "journal", "talk").forEach { rule.onNodeWithTag("personal_new_$it").performClick() }
        assertEquals(listOf(PersonalNewChoice.ANSWER, PersonalNewChoice.PLANT, PersonalNewChoice.IDEA, PersonalNewChoice.JOURNAL, PersonalNewChoice.TALK), chosen)
    }

    private fun bar(dark: Boolean) {
        rule.setContent {
            MMPreviewFrame(dark) {
                Box(Modifier.fillMaxWidth().height(120.dp)) {
                    PersonalBar(PersonalPlace.GARDEN, {}, {}, {}, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        rule.onNodeWithTag("space_bar_personal").assertIsDisplayed()
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/bar_${if (dark) "dark" else "light"}.png")
    }

    @Test fun bar_light() = bar(false)
    @Test fun bar_dark() = bar(true)

    private fun newSheet(dark: Boolean) {
        rule.setContent { MMPreviewFrame(dark) { PersonalNewChoices("What would make tomorrow lighter?") {} } }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/new_sheet_${if (dark) "dark" else "light"}.png")
    }

    @Test fun new_sheet_light() = newSheet(false)
    @Test fun new_sheet_dark() = newSheet(true)
}

/** The full garden page, tall enough to see every section in one image. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2300dp-xxhdpi", sdk = [34])
class PersonalPageScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun week(vararg states: DayState) = listOf("M", "T", "W", "T", "F", "S", "S").mapIndexed { i, l -> DayDotUi(l, states.getOrElse(i) { DayState.OFF }) }

    private val state = PersonalUiState(
        phase = GardenPhase.DAY, whenLine = "Wednesday morning", question = "What would make today feel well spent?", lights = 3, ideas = 4, loaded = true,
        plants = listOf(
            GardenPlantUi("a", "Protect the first hour", PlantLook(leaves = 3), false, false, false,
                week(DayState.KEPT, DayState.KEPT, DayState.TODAY, DayState.UPCOMING, DayState.UPCOMING), "2 days this week", "Weekdays", null, null, "", false),
            GardenPlantUi("b", "Ten minutes of reading", PlantLook(leaves = 4, bud = true), true, false, false,
                week(DayState.KEPT, DayState.OFF, DayState.KEPT), "3 days this week", "3 times a week", null, null, "", false)
        ),
        recent = listOf(
            RecentUi("j1", "What took more energy than it should have", "Journal", "Today 07:40", RecentKind.JOURNAL),
            RecentUi("i1", "A reading corner by the window", "Idea", "Yesterday", RecentKind.IDEA),
            RecentUi("t1", "Atomic habits, chapter 3", "Talk notes", "Monday", RecentKind.TALK)
        ),
        packets = listOf(SeedPacketUi("t1", "Atomic habits, chapter 3", "Book", listOf(SeedUi("Put the book on your pillow", false), SeedUi("Two-minute version first", false))))
    )

    private fun page(dark: Boolean) {
        rule.setContent {
            MMPreviewFrame(dark) {
                PersonalHomeScreen(state, animate = false, onAnswerAloud = {}, onWriteAnswer = {}, onOpenPlant = {}, onPlantNew = {}, onOpenSeedJar = {}, onCaptureIdea = {})
            }
        }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/page_${if (dark) "dark" else "light"}.png")
    }

    @Test fun page_light() = page(false)
    @Test fun page_dark() = page(true)
}
