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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithText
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

/**
 * The journal's second round in both themes: a page with photos, video, a voice note, stickers, a
 * postmark and a song; the Add to page sheet. Record with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class JournalRound2ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 6)
    private fun shot(name: String, dark: Boolean) =
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/journal_${name}_${if (dark) "dark" else "light"}.png")

    private val page = JournalEntry(
        id = "p1", date = today, createdAt = 1, title = "A walk that helped",
        paragraphs = listOf(
            "I took the long way home along the river. The light was low and gold, and I didn't look at my phone once.",
            "I'm still worried about the rent, but less than this morning. I want to call Ama tomorrow."
        ),
        mood = JournalMood.LIGHT,
        media = listOf(
            PageMedia("ph1", PageMediaKind.PHOTO, "/nowhere.jpg", caption = "the gold bit"),
            PageMedia("vd1", PageMediaKind.VIDEO, "/nowhere.mp4", durationMs = 12_000, caption = "ducks"),
            PageMedia("vo1", PageMediaKind.VOICE, "/nowhere.m4a", durationMs = 154_000)
        ),
        extras = PageExtras(
            stickers = listOf(JournalSticker.SUN, JournalSticker.LEAF, JournalSticker.HEART),
            place = "River path", weather = JournalWeather.SUNNY, temperature = "27°", song = "Sunday Morning, with Ama"
        )
    )

    private fun pageWithMedia(dark: Boolean) {
        val opened = mutableListOf<String>()
        var added = 0
        rule.setContent {
            StillFrame(dark) {
                JournalPageScreen(
                    entry = page, transcript = emptyList(), audio = PageAudioUi(false, false, 0, 0), sentTodos = emptyList(), dark = dark,
                    onBack = {}, onPlay = {}, onMood = {}, onSendTodo = {}, onAnswer = { _, _ -> }, onEditInNotes = {},
                    voice = ClipState("vo1", 0.4f), onOpenMedia = { opened += it.id }, onAdd = { added++ }
                )
            }
        }
        rule.onNodeWithTag("journal_page_stamp").assertIsDisplayed()
        rule.onNodeWithTag("journal_media_ph1").performClick()
        assertEquals(listOf("ph1"), opened)
        shot("page_media", dark)
        rule.onNodeWithTag("journal_page_add").performScrollTo().performClick()
        assertEquals(1, added)
    }

    @Test fun page_media_light() = pageWithMedia(false)
    @Test fun page_media_dark() = pageWithMedia(true)

    private fun addSheet(dark: Boolean, panel: AddKind? = null, voice: VoiceRecUi = VoiceRecUi(), name: String) {
        val picks = mutableListOf<AddKind>()
        var stickers: List<JournalSticker>? = null
        rule.setContent {
            StillFrame(dark) {
                val c = JournalColors.ui(dark)
                Box(Modifier.fillMaxSize().background(c.paper)) {
                    JournalAddContent(
                        page, voice, c, onPick = { picks += it }, onStopVoice = {}, onStickers = { stickers = it },
                        onStamp = { _, _, _ -> }, onSong = {}, startPanel = panel
                    )
                }
            }
        }
        if (panel == null && !voice.recording) {
            rule.onNodeWithTag("journal_add_camera").performClick()
            assertEquals(listOf(AddKind.CAMERA), picks)
            rule.onNodeWithTag("journal_sticker_star").performClick()
            assertEquals(listOf(JournalSticker.SUN, JournalSticker.LEAF, JournalSticker.HEART, JournalSticker.STAR), stickers)
        }
        shot(name, dark)
    }

    @Test fun add_sheet_light() = addSheet(false, name = "add_sheet")
    @Test fun add_sheet_dark() = addSheet(true, name = "add_sheet")
    @Test fun add_stamp_light() = addSheet(false, AddKind.PLACE, name = "add_stamp")
    @Test fun add_voice_light() = addSheet(false, voice = VoiceRecUi(recording = true, elapsedMs = 42_000), name = "add_voice")

    private val older = listOf(
        JournalEntry("o1", LocalDate.of(2025, 3, 14), 1, "The day the job came through",
            listOf("I read the email three times before I believed it. Called Mum first. She cried, then I cried."), mood = JournalMood.LIGHT,
            media = listOf(PageMedia("o1p", PageMediaKind.PHOTO, "/nowhere.jpg", caption = "celebration jollof"))),
        JournalEntry("o2", LocalDate.of(2025, 8, 2), 1, "Heavy week", listOf("Too much at once."), mood = JournalMood.HEAVY),
        JournalEntry("o3", LocalDate.of(2024, 5, 9), 1, "Spring", listOf("Mangoes again."), mood = JournalMood.OKAY),
        JournalEntry("t1", LocalDate.of(2026, 7, 9), 1, "Lisbon, day one", listOf("Tiles everywhere."), mood = JournalMood.LIGHT, book = "book_travel"),
        JournalEntry("s1", LocalDate.of(2026, 11, 2), 1, "Moving day", listOf("Boxes everywhere."), sealedUntil = LocalDate.of(2027, 11, 2), sealLine = "for me, in a year")
    )
    private val shelf = JournalShelf(owner = "Ama", books = listOf(
        TopicBook("book_travel", "Travel", BookCover.BLUE_LINEN, BookPaper.DOTTED, 1),
        TopicBook("book_letters", "Letters to Zola", BookCover.CLAY, BookPaper.LINED, 2)
    ))

    private fun shelfShot(dark: Boolean) {
        val opened = mutableListOf<String>()
        var bound: String? = null
        rule.setContent {
            StillFrame(dark) {
                JournalShelfScreen(
                    entries = older + page, shelf = shelf, today = today, dark = dark, onBack = {},
                    onOpenYear = { opened += "year:$it" }, onOpenBook = { opened += "book:$it" }, onSearch = {}, onOpenSealed = { opened += it },
                    onCover = { _, _ -> }, onBind = { n, _, _ -> bound = n }
                )
            }
        }
        rule.onNodeWithTag("journal_spine_2025").performClick()
        rule.onNodeWithTag("journal_book_spine_book_travel").performClick()
        assertEquals(listOf("year:2025", "book:book_travel"), opened)
        shot("shelf", dark)
        rule.onNodeWithTag("journal_bind_name").performScrollTo().performTextInput("Dreams")
        rule.onNodeWithTag("journal_bind_save").performScrollTo().performClick()
        assertEquals("Dreams", bound)
    }

    @Test fun shelf_light() = shelfShot(false)
    @Test fun shelf_dark() = shelfShot(true)

    private fun memoryShot(dark: Boolean) {
        val turned = mutableListOf<String>()
        rule.setContent {
            StillFrame(dark) {
                JournalMemoryScreen(
                    memory = older.first(), pageNumber = 23, filter = MemoryFilter.ANY, sunday = true, today = today, dark = dark,
                    onBack = {}, onFilter = {}, onAnother = {}, onTurn = { turned += it }, onHide = {}, onSunday = {}
                )
            }
        }
        rule.onNodeWithText("1 year, 8 months ago").assertExists()
        rule.onNodeWithTag("journal_memory_turn").performClick()
        assertEquals(listOf("o1"), turned)
        shot("memory", dark)
    }

    @Test fun memory_light() = memoryShot(false)
    @Test fun memory_dark() = memoryShot(true)

    private fun sealShot(dark: Boolean) {
        var sealed: LocalDate? = null
        rule.setContent {
            StillFrame(dark) {
                JournalSealScreen(
                    entry = page, waiting = older.filter { it.isSealed(today) }, today = today, dark = dark, animate = false,
                    onBack = {}, onSeal = { d, _ -> sealed = d }, onOpenSealed = {}
                )
            }
        }
        rule.onNodeWithTag("journal_seal_line").performTextInput("for me, in a year")
        shot("seal", dark)
        rule.onNodeWithTag("journal_seal_press").performClick()
        assertEquals(LocalDate.of(2027, 12, 6), sealed)
    }

    @Test fun seal_light() = sealShot(false)
    @Test fun seal_dark() = sealShot(true)

    @Test fun sealed_page_light() {
        rule.setContent { StillFrame(false) { JournalSealedPage(older.last(), today, false, {}) } }
        rule.onNodeWithTag("journal_envelope_line").assertExists()
        shot("sealed_page", false)
    }
}
