package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.craftflowtechnologies.meetingmind.feature.personal.StillFrame
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/**
 * The open book turned to a page, a pressed flower on a page and waiting to be pressed, the
 * flower panel, and Save as a PDF. Motion is off. Record with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class JournalRound3ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 9)
    private fun shot(name: String, dark: Boolean) =
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/journal_${name}_${if (dark) "dark" else "light"}.png")

    private val walk = JournalEntry(
        id = "p1", date = today, createdAt = 3, title = "A walk that helped",
        paragraphs = listOf(
            "I took the long way home along the river. The light was low and gold, and I didn't look at my phone once.",
            "I'm still worried about the rent, but less than this morning. I want to call Ama tomorrow."
        ),
        prompt = "What made today feel like today?", mood = JournalMood.LIGHT, bloom = "Morning walk",
        media = listOf(PageMedia("ph1", PageMediaKind.PHOTO, "/nowhere.jpg", caption = "the gold bit"))
    )
    private val entries = listOf(
        walk,
        JournalEntry("w1", today.minusDays(1), 2, "Quiet evening", listOf("Tea, a book, and an early night."), mood = JournalMood.OKAY),
        JournalEntry("w2", today.minusDays(3), 1, "Heavy Monday", listOf("Too many meetings. I felt behind all day."), mood = JournalMood.HEAVY)
    )

    private fun leaf(dark: Boolean) {
        val taps = mutableListOf<String>()
        var leaf = 1
        rule.setContent {
            StillFrame(dark) {
                JournalHomeScreen(
                    entries = entries, shelf = JournalShelf(owner = "Ama"), today = today, open = true, tab = JournalTab.CONTENTS, month = YearMonth.from(today),
                    selectedDay = null, askOn = true, dark = dark, animate = false,
                    onBack = {}, onOpenBook = {}, onTab = {}, onSpeak = {}, onWrite = {}, onOpen = { taps += it },
                    onShelf = {}, onMemory = {}, onAsk = {}, onHelpers = {}, onMonth = {}, onSelectDay = {},
                    leaf = 1, onLeaf = { leaf = it }
                )
            }
        }
        rule.onNodeWithTag("journal_leaf_p1").assertIsDisplayed()
        rule.onNodeWithTag("journal_bloom").assertIsDisplayed()
        shot("home_leaf", dark)
        rule.onNodeWithTag("journal_turn_next").performClick()
        rule.waitForIdle()
        assertEquals(2, leaf)
        rule.onNodeWithTag("journal_turn_back").performClick()
        rule.waitForIdle()
        assertEquals(0, leaf)
        rule.onNodeWithTag("journal_turning_pages").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(2, leaf)
        rule.onNodeWithTag("journal_leaf_open").performScrollTo().performClick()
        assertEquals(listOf("p1"), taps)
    }

    @Test fun home_leaf_light() = leaf(false)
    @Test fun home_leaf_dark() = leaf(true)

    private fun flowerPage(dark: Boolean) {
        val pressed = mutableListOf<String>()
        val page = walk.copy(id = "p2", bloom = null, media = emptyList())
        rule.setContent {
            StillFrame(dark) {
                JournalPageScreen(
                    entry = page, transcript = emptyList(), audio = PageAudioUi(false, false, 0, 0), sentTodos = emptyList(), dark = dark,
                    onBack = {}, onPlay = {}, onMood = {}, onSendTodo = {}, onAnswer = { _, _ -> }, onEditInNotes = {},
                    onAdd = {}, waitingBloom = JournalBloom("Morning walk", today), onPressBloom = { pressed += it }
                )
            }
        }
        shot("page_flower_waiting", dark)
        rule.onNodeWithTag("journal_press_waiting").performScrollTo().performClick()
        assertEquals(listOf("Morning walk"), pressed)
    }

    @Test fun page_flower_waiting_light() = flowerPage(false)
    @Test fun page_flower_waiting_dark() = flowerPage(true)

    @Test fun page_with_a_pressed_flower_light() {
        rule.setContent {
            StillFrame(false) {
                JournalPageScreen(
                    entry = walk.copy(media = emptyList()), transcript = emptyList(), audio = PageAudioUi(false, false, 0, 0), sentTodos = emptyList(), dark = false,
                    onBack = {}, onPlay = {}, onMood = {}, onSendTodo = {}, onAnswer = { _, _ -> }, onEditInNotes = {}, onAdd = {}
                )
            }
        }
        rule.onNodeWithTag("journal_bloom").assertIsDisplayed()
        shot("page_flower", false)
    }

    private fun flowerPanel(dark: Boolean) {
        var chosen: String? = "unset"
        rule.setContent {
            StillFrame(dark) {
                val c = JournalColors.ui(dark)
                Box(Modifier.fillMaxSize().background(c.paper)) {
                    JournalAddContent(
                        walk.copy(bloom = null), VoiceRecUi(), c, onPick = {}, onStopVoice = {}, onStickers = {}, onStamp = { _, _, _ -> }, onSong = {},
                        startPanel = AddKind.FLOWER,
                        blooms = listOf(JournalBloom("Read before bed", today.minusDays(20)), JournalBloom("Morning walk", today), JournalBloom("Drink water", null)),
                        onBloom = { chosen = it }
                    )
                }
            }
        }
        shot("add_flower", dark)
        // The flower from this page's day comes first.
        rule.onNodeWithTag("journal_flower_0").performClick()
        assertEquals("Morning walk", chosen)
    }

    @Test fun add_flower_light() = flowerPanel(false)
    @Test fun add_flower_dark() = flowerPanel(true)

    @Test fun the_add_sheet_offers_a_flower_only_when_one_has_bloomed() {
        rule.setContent {
            StillFrame(false) {
                val c = JournalColors.ui(false)
                JournalAddContent(walk, VoiceRecUi(), c, onPick = {}, onStopVoice = {}, onStickers = {}, onStamp = { _, _, _ -> }, onSong = {},
                    blooms = listOf(JournalBloom("Morning walk", today)))
            }
        }
        rule.onNodeWithTag("journal_add_flower").performClick()
        rule.onNodeWithTag("journal_flower_panel").assertIsDisplayed()
    }

    @Test fun a_volume_can_be_saved_as_a_pdf() {
        var printed = 0
        rule.setContent {
            StillFrame(false) {
                JournalBookScreen(entries = entries, today = today, dark = false, animate = false, onBack = {}, onOpen = {}, onWrite = {},
                    title = "2026", onPrint = { printed++ })
            }
        }
        rule.onNodeWithTag("journal_volume_pdf").performClick()
        assertEquals(1, printed)
    }
}
