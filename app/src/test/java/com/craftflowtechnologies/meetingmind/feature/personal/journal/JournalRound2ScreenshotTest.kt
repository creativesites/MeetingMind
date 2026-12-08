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
}
