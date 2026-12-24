package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantingCeremony
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalKeptScreen
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalMood
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalOpeningScreen
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalPageDraft
import com.craftflowtechnologies.meetingmind.feature.personal.journal.WritingQuestion
import com.craftflowtechnologies.meetingmind.feature.personal.journal.WritingOutcome
import com.craftflowtechnologies.meetingmind.feature.personal.journal.WritingAsk
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalQa
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalPageUi
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalPagesScreen
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalWriteScreen
import com.craftflowtechnologies.meetingmind.feature.personal.lantern.LanternContent
import com.craftflowtechnologies.meetingmind.feature.personal.lantern.LanternPhase
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPhase
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Personal, alive: the garden's reaction to a tend, the planting, the lantern's keep and the
 * journal (opening, writing, kept, pages), in both themes. Motion is off, so each moment is shown
 * at its end. Record with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class PersonalAliveScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val day = LocalDate.of(2026, 12, 2)
    private fun shot(name: String, dark: Boolean) =
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/alive_${name}_${if (dark) "dark" else "light"}.png")

    private val plant = GardenPlantUi(
        id = "a", title = "Protect the first hour", look = PlantLook(leaves = 2), tendedToday = false, bloomed = false, resting = false,
        week = listOf(DayDotUi("M", DayState.KEPT), DayDotUi("T", DayState.KEPT), DayDotUi("W", DayState.TODAY)),
        rhythmLine = "2 days this week", rhythmLabel = "Weekdays", sourceLine = null, sourceNoteId = null, windowLine = "", checkInDue = false
    )
    private val bloom = plant.copy(id = "c", title = "Lunch walk", look = PlantLook(leaves = 2, bloom = true), bloomed = true, week = emptyList())

    private fun garden(phase: GardenPhase) = PersonalUiState(
        phase = phase, whenLine = "Wednesday morning", question = "What would make tomorrow lighter?", lights = 4,
        plants = listOf(plant, bloom), loaded = true
    )

    private fun tend(dark: Boolean) {
        val calls = mutableListOf<Pair<String, Boolean>>()
        rule.setContent {
            StillFrame(dark) {
                PersonalHomeScreen(garden(GardenPhase.DAY), animate = false, onAnswerAloud = {}, onWriteAnswer = {}, onOpenPlant = {}, onPlantNew = {}, onOpenSeedJar = {}, onCaptureIdea = {}, onTend = { id, d -> calls += id to d })
            }
        }
        rule.onNodeWithTag("personal_tend_toggle_a").performScrollTo().performClick()
        assertEquals(listOf("a" to true), calls)
        // Zuri celebrates with the week's count, never a streak.
        rule.onNodeWithTag("personal_garden_card").performScrollTo()
        rule.onNodeWithText("3 days this week. It's taking root.").assertIsDisplayed()
        shot("garden_tended", dark)
    }

    @Test fun garden_tended_light() = tend(false)
    @Test fun garden_tended_dark() = tend(true)

    @Test fun garden_dawn_dew_light() {
        rule.setContent { StillFrame(false) { PersonalHomeScreen(garden(GardenPhase.DAWN), animate = false, onAnswerAloud = {}, onWriteAnswer = {}, onOpenPlant = {}, onPlantNew = {}, onOpenSeedJar = {}, onCaptureIdea = {}) } }
        rule.onNodeWithTag("personal_zuri_bubble").assertIsDisplayed()
        shot("garden_dawn", false)
    }

    private fun planting(dark: Boolean) {
        var done = 0
        rule.setContent {
            StillFrame(dark) {
                PlantingCeremony("Protect the first hour", GardenColors.palette(GardenPhase.DAY, dark), GardenColors.life(GardenPhase.DAY, dark), animate = false, onDone = { done++ })
            }
        }
        shot("planting", dark)
        rule.onNodeWithTag("personal_planted_card").assertIsDisplayed()
        rule.onNodeWithTag("personal_planted_done").performClick()
        assertEquals(1, done)
    }

    @Test fun planting_light() = planting(false)
    @Test fun planting_dark() = planting(true)

    private fun lantern(name: String, dark: Boolean, kept: Boolean) {
        rule.setContent {
            StillFrame(dark) {
                LanternContent("What would make tomorrow lighter?", "Why?", LanternPhase.LISTENING, 20_000, 0.7f, animate = false, {}, {}, {}, {}, {}, {}, kept = kept)
            }
        }
        if (kept) rule.onNodeWithTag("lantern_kept").assertIsDisplayed() else rule.onNodeWithTag("lantern_voice").assertIsDisplayed()
        shot(name, dark)
    }

    @Test fun lantern_listening_light() = lantern("lantern_listening", false, false)
    @Test fun lantern_listening_dark() = lantern("lantern_listening", true, false)
    @Test fun lantern_kept_light() = lantern("lantern_kept", false, true)
    @Test fun lantern_kept_dark() = lantern("lantern_kept", true, true)

    private fun opening(dark: Boolean) {
        var begun = 0
        rule.setContent {
            StillFrame(dark) {
                JournalOpeningScreen(day, 15, animate = false, time = remember { mutableFloatStateOf(2f) }, onBegin = { begun++ }, onTalk = {}, onClose = {}, onPages = {})
            }
        }
        rule.onNodeWithText("Wednesday").assertIsDisplayed()
        shot("journal_opening", dark)
        rule.onNodeWithTag("journal_begin").performClick()
        assertEquals(1, begun)
    }

    @Test fun journal_opening_light() = opening(false)
    @Test fun journal_opening_dark() = opening(true)

    private val written = JournalPageDraft(
        text = "Back to back meetings again, and I said yes to two more things I didn't need to. The walk at lunch helped.",
        mood = JournalMood.TIRED, prompt = "What took more energy today than it should have?", bloom = "Lunch walk"
    )

    private val question = WritingQuestion("said yes to two more things", "What would saying no have cost you?")

    /** Zuri, standing in: it always has the one grounded question. */
    private val zuri: suspend (WritingAsk) -> WritingOutcome = { WritingOutcome.Asked(question) }

    private fun writing(dark: Boolean, hand: Boolean) {
        rule.setContent {
            StillFrame(dark) {
                var d by remember { mutableStateOf(written.copy(hand = hand)) }
                JournalWriteScreen(day, 15, d, { d = it }, listOf("Lunch walk"), animate = false, time = remember { mutableFloatStateOf(2f) }, onTalk = {}, onDone = {}, onClose = {}, onPages = {}, zuri = zuri)
            }
        }
        // Nothing is read until the person asks, or turns reading along on.
        rule.mainClock.advanceTimeBy(9_000)
        rule.onNodeWithTag("journal_margin_note").assertDoesNotExist()
        rule.onNodeWithTag("journal_zuri_ask").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("journal_margin_note").assertExists()
        rule.onNodeWithText(question.question).assertExists()
        shot(if (hand) "journal_write_hand" else "journal_write", dark)
    }

    @Test fun journal_write_light() = writing(false, false)
    @Test fun journal_write_dark() = writing(true, false)
    @Test fun journal_write_hand_light() = writing(false, true)

    @Test fun `answering Zuri's question adds it to the page, and Done hands the page back`() {
        var latest: JournalPageDraft? = null
        var done = 0
        rule.setContent {
            StillFrame(false) {
                var d by remember { mutableStateOf(written) }
                latest = d
                JournalWriteScreen(day, 15, d, { d = it }, emptyList(), animate = false, time = remember { mutableFloatStateOf(2f) }, onTalk = {}, onDone = { done++ }, onClose = {}, onPages = {}, zuri = zuri)
            }
        }
        rule.onNodeWithTag("journal_mood_LIGHT").performScrollTo().performClick()
        // Reading along: the question comes once the pen rests.
        rule.onNodeWithTag("journal_zuri_switch").performClick()
        rule.mainClock.advanceTimeBy(4_500)
        rule.onNodeWithTag("journal_margin_yes").performScrollTo().performClick()
        rule.onNodeWithTag("journal_margin_text").performScrollTo().performTextInput("The extra review.")
        rule.onNodeWithTag("journal_margin_save").performScrollTo().performClick()
        rule.onNodeWithTag("journal_done").performClick()
        val d = latest!!
        assertEquals(JournalMood.LIGHT, d.mood)
        assertEquals(listOf(JournalQa(question.question, "The extra review.")), d.exchanges)
        assertEquals(1, done)
        // No blooms in the garden: nothing to press.
        rule.onNodeWithTag("journal_tool_bloom").assertDoesNotExist()
    }

    private fun kept(dark: Boolean) {
        rule.setContent {
            StillFrame(dark) { JournalKeptScreen(day, 15, animate = false, time = remember { mutableFloatStateOf(2f) }, onGarden = {}, onRead = {}) }
        }
        rule.onNodeWithText("Kept. Page 15.").assertIsDisplayed()
        shot("journal_kept", dark)
    }

    @Test fun journal_kept_light() = kept(false)
    @Test fun journal_kept_dark() = kept(true)

    private val pages = listOf(
        JournalPageUi("p1", day, "Back to back meetings again, and I said yes to two more things. The walk at lunch helped.", JournalMood.TIRED, "Lunch walk", "And what would you say no to tomorrow?", false, null),
        JournalPageUi("p2", day.minusDays(40), "A quiet Sunday. Read on the balcony and called Mum.", JournalMood.LIGHT, null, null, false, null),
        JournalPageUi("p3", day.minusYears(1), "First page of this book.", null, null, null, false, null)
    )

    private fun browse(dark: Boolean) {
        var opened: String? = null
        rule.setContent {
            StillFrame(dark) { JournalPagesScreen(pages, day, animate = false, time = remember { mutableFloatStateOf(2f) }, onOpen = { opened = it }, onWrite = {}, onClose = {}) }
        }
        rule.onNodeWithTag("journal_page_p1").assertIsDisplayed()
        shot("journal_pages", dark)
        rule.onNodeWithTag("journal_page_p1").performClick()
        assertEquals("p1", opened)
    }

    @Test fun journal_pages_light() = browse(false)
    @Test fun journal_pages_dark() = browse(true)

    @Test fun `a page from a year ago today wears its ribbon`() {
        rule.setContent {
            StillFrame(false) { JournalPagesScreen(pages, day, animate = false, time = remember { mutableFloatStateOf(2f) }, onOpen = {}, onWrite = {}, onClose = {}) }
        }
        rule.onNodeWithTag("journal_older").performClick()
        rule.onNodeWithTag("journal_older").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("A YEAR AGO TODAY").assertExists()
        shot("journal_year_ago", false)
        assertTrue(true)
    }

    @Test fun `with no pages yet the journal invites today's`() {
        var write = 0
        rule.setContent {
            StillFrame(true) { JournalPagesScreen(emptyList(), day, animate = false, time = remember { mutableFloatStateOf(2f) }, onOpen = {}, onWrite = { write++ }, onClose = {}) }
        }
        rule.onNodeWithTag("journal_pages_write").performClick()
        assertEquals(1, write)
    }
}
