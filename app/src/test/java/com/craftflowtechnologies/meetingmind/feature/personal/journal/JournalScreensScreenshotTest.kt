package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.craftflowtechnologies.meetingmind.feature.personal.StillFrame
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
 * The journal's screens (home, speak, a page, the book, ask, helpers) in both themes, with the
 * taps that matter checked. Motion is off. Record with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class JournalScreensScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 6)
    private fun shot(name: String, dark: Boolean) =
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/journal_${name}_${if (dark) "dark" else "light"}.png")

    private val spoken = JournalEntry(
        id = "s1", date = today, createdAt = 3, title = "A walk that helped",
        paragraphs = listOf(
            "I took the long way home along the river. The light was low and gold, and I didn't look at my phone once.",
            "I'm still worried about the rent, but less than this morning. I want to call Ama tomorrow."
        ),
        prompt = "What made today feel like today?", suggestedMood = JournalMood.LIGHT, fromVoice = true, byZuri = true,
        day = JournalDay(grateful = listOf("the low gold light"), onMind = listOf("the rent"), people = listOf("Ama"), todos = listOf("Call Ama")),
        wonder = "What did the river give you that the day didn't?",
        audio = JournalAudio("m1", "/nowhere.m4a", 154_000, processing = false)
    )
    private val entries = listOf(
        spoken,
        JournalEntry("w1", today.minusDays(1), 2, "Quiet evening", listOf("Tea, a book, and an early night."), mood = JournalMood.OKAY),
        JournalEntry("w2", today.minusDays(3), 1, "Heavy Monday", listOf("Too many meetings. I felt behind all day."), mood = JournalMood.HEAVY),
        JournalEntry("w3", today.minusDays(9), 1, "Market morning", listOf("Bought mangoes and talked to Kofi for an hour."), mood = JournalMood.LIGHT,
            media = listOf(PageMedia("m_w3", PageMediaKind.PHOTO, "/nowhere.jpg"), PageMedia("v_w3", PageMediaKind.VIDEO, "/nowhere.mp4", durationMs = 12_000))),
        JournalEntry("y1", today.minusYears(1), 1, "A year ago", listOf("First snow on the hills."), mood = JournalMood.LIGHT)
    )

    private fun home(dark: Boolean, open: Boolean = false, tab: JournalTab = JournalTab.CONTENTS, day: LocalDate? = null, name: String = "home") {
        val taps = mutableListOf<String>()
        rule.setContent {
            StillFrame(dark) {
                JournalHomeScreen(
                    entries = entries, shelf = JournalShelf(owner = "Ama"), today = today, open = open, tab = tab, month = YearMonth.from(today),
                    selectedDay = day, askOn = true, dark = dark, animate = false,
                    onBack = {}, onOpenBook = { taps += "open:$it" }, onTab = { taps += "tab:${it.name}" },
                    onSpeak = { taps += "speak" }, onWrite = { taps += "write" }, onOpen = { taps += it },
                    onShelf = { taps += "shelf" }, onMemory = { taps += "memory" }, onAsk = { taps += "ask" }, onHelpers = {}, onMonth = {}, onSelectDay = {}
                )
            }
        }
        rule.onNodeWithTag("journal_speak").performClick()
        rule.onNodeWithTag("journal_write").performClick()
        assertEquals(listOf("speak", "write"), taps.take(2))
        if (!open) {
            rule.onNodeWithTag("journal_cover").performClick()
            assertEquals("open:true", taps.last())
        } else if (tab == JournalTab.CONTENTS) {
            rule.onNodeWithTag("journal_line_w1").performClick()
            assertEquals("w1", taps.last())
            rule.onNodeWithTag("journal_tab_ask").performClick()
            assertEquals("ask", taps.last())
            rule.onNodeWithTag("journal_tab_calendar").performClick()
            assertEquals("tab:CALENDAR", taps.last())
        }
        shot(name, dark)
    }

    @Test fun home_light() = home(false)
    @Test fun home_dark() = home(true)
    @Test fun home_contents_light() = home(false, open = true, name = "home_contents")
    @Test fun home_contents_dark() = home(true, open = true, name = "home_contents")
    @Test fun home_calendar_light() = home(false, open = true, tab = JournalTab.CALENDAR, day = today.minusDays(1), name = "home_calendar")
    @Test fun home_calendar_dark() = home(true, open = true, tab = JournalTab.CALENDAR, day = today.minusDays(1), name = "home_calendar")
    @Test fun home_photos_light() = home(false, open = true, tab = JournalTab.PHOTOS, name = "home_photos")

    private fun speak(stage: SpeakStage, name: String, dark: Boolean, entry: JournalEntry? = null, steps: Int = 0, failure: String? = null) {
        rule.setContent {
            StillFrame(dark) {
                JournalSpeakContent(
                    stage = stage, prompt = "What made today feel like today?", durationMs = 83_000, paused = false,
                    waves = List(40) { i -> ((i * 37) % 11) / 11f }, stepsDone = steps, entry = entry, phoneOnly = false,
                    failure = failure, animate = false, dark = dark,
                    onStart = {}, onPause = {}, onDone = {}, onClose = {}, onMood = {}, onEdit = {}, onKeep = {}, onOpenSetup = {}
                )
            }
        }
        rule.onNodeWithTag("journal_speak_${stage.name.lowercase()}").assertExists()
        shot("speak_$name", dark)
    }

    @Test fun speak_listening_light() = speak(SpeakStage.LISTENING, "listening", false)
    @Test fun speak_listening_dark() = speak(SpeakStage.LISTENING, "listening", true)
    @Test fun speak_writing_light() = speak(SpeakStage.WRITING, "writing", false, steps = 2)
    @Test fun speak_writing_dark() = speak(SpeakStage.WRITING, "writing", true, steps = 2)
    @Test fun speak_done_light() = speak(SpeakStage.DONE, "done", false, entry = spoken)
    @Test fun speak_done_dark() = speak(SpeakStage.DONE, "done", true, entry = spoken)

    private fun page(dark: Boolean) {
        val sent = mutableListOf<String>()
        rule.setContent {
            StillFrame(dark) {
                JournalPageScreen(
                    entry = spoken, transcript = listOf("um so I took the long way home", "along the river"),
                    audio = PageAudioUi(available = true, playing = false, positionMs = 0, durationMs = 154_000), sentTodos = emptyList(), dark = dark,
                    onBack = {}, onPlay = {}, onMood = {}, onSendTodo = { sent += it }, onAnswer = { _, _ -> }, onEditInNotes = {}
                )
            }
        }
        rule.onNodeWithTag("journal_page_title").assertIsDisplayed()
        shot("page", dark)
        rule.onNodeWithTag("journal_todo_send_0").performScrollTo().performClick()
        assertEquals(listOf("Call Ama"), sent)
        rule.onNodeWithTag("journal_tab_exact").performScrollTo().performClick()
        rule.onNodeWithText("um so I took the long way home", substring = true).assertExists()
    }

    @Test fun page_light() = page(false)
    @Test fun page_dark() = page(true)

    private fun book(dark: Boolean) {
        rule.setContent {
            StillFrame(dark) { JournalBookScreen(entries, today, dark, animate = false, onBack = {}, onOpen = {}, onWrite = {}) }
        }
        rule.onNodeWithTag("journal_year_ink").assertExists()
        shot("book", dark)
        rule.onNodeWithTag("journal_entry_w1").performScrollTo().performClick()
        rule.onNodeWithTag("journal_reader").assertExists()
        shot("book_reader", dark)
    }

    @Test fun book_light() = book(false)
    @Test fun book_dark() = book(true)

    private fun ask(dark: Boolean) {
        val asked = mutableListOf<String>()
        val state = JournalAskState(
            question = "What made me happiest this month?",
            answer = JournalAnswer("Your lightest days were the walk by the river (Sun 6 Dec) and the market with Kofi (Fri 27 Nov). Both were slow, outside, and with no phone.", listOf(spoken, entries[3])),
            letter = "This week you kept coming back to slowness: the river, the tea, the early night. Even on the heavy Monday you noticed what you needed."
        )
        rule.setContent {
            StillFrame(dark) { JournalAskScreen(state, letterOn = true, askOn = true, dark = dark, onBack = {}, onAsk = { asked += it }, onOpen = {}, onHelpers = {}) }
        }
        rule.onNodeWithTag("journal_letter").assertIsDisplayed()
        rule.onNodeWithTag("journal_answer_page_s1").performScrollTo().assertExists()
        shot("ask", dark)
        rule.onNodeWithTag("journal_ask_suggestion_1").performClick()
        assertEquals(listOf(JournalAsk.SUGGESTIONS[1]), asked)
    }

    @Test fun ask_light() = ask(false)
    @Test fun ask_dark() = ask(true)

    private fun helpers(dark: Boolean) {
        var h = JournalHelpers()
        rule.setContent { StillFrame(dark) { JournalHelpersScreen(h, dark, onBack = {}, onChange = { h = it }) } }
        shot("helpers", dark)
        rule.onNodeWithTag("journal_where_phone").performClick()
        assertEquals(true, h.phoneOnly)
        rule.onNodeWithTag("journal_helpers_all_off").performScrollTo().performClick()
        assertEquals(false, h.anyAi || h.letter || h.ask)
    }

    @Test fun helpers_light() = helpers(false)
    @Test fun helpers_dark() = helpers(true)
}
