package com.craftflowtechnologies.meetingmind.feature.youtube

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.youtube.VideoNoteStyle
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLine
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLive
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoment
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubePreview
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser
import com.craftflowtechnologies.meetingmind.ui.theme.LocalMMMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MMMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The video flow's screens: what they offer, what a tap does, and how they look. Sample content is test-only. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class YouTubeFlowUiTest {
    @get:Rule val compose = createComposeRule()

    private val link = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            MeetMindTheme(darkTheme = dark) {
                CompositionLocalProvider(
                    LocalMMMotion provides MMMotion(0f),
                    LocalCompanionReducedMotion provides true,
                    LocalCompanionForceCanvas provides true
                ) { content() }
            }
        }
        compose.waitForIdle()
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/youtube_$name.png")

    @Test fun `the link leads to the lens and watch it goes to the import`() {
        var went: String? = null
        show {
            YouTubeFlowContent(null, link, null, onDismiss = {}, onGo = { went = it }, preview = { YouTubePreview("dQw4w9WgXcQ", "How memory works", "Dr Ada") })
        }
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        shot("link")
        compose.onNodeWithTag("youtube_sheet_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("youtube_lens_pager").assertExists()
        compose.onNodeWithTag("youtube_kind_lecture").performClick()
        compose.waitForIdle()
        shot("lens")
        // The setup notice shows with no AI key, and the button then waits for it.
        compose.onNodeWithTag("youtube_sheet_setup").assertExists()
        assertEquals(null, went)
    }

    @Test fun `watching shows what has really arrived`() {
        val live = YouTubeLive(
            title = "How memory works", channel = "Dr Ada",
            lines = listOf(YouTubeLine(12_000, "Today we look at why sleep matters."), YouTubeLine(48_000, "Recall beats rereading every time.")),
            lineCount = 2, moments = listOf(YouTubeMoment("Recall beats rereading", "Test yourself.", 48_000)), toTry = emptyList()
        )
        var minimised = false
        show { YouTubeWatching(null, "Video", live, 45, "Watching the video…", { minimised = true }, {}) }
        compose.onNodeWithText("2").assertExists()
        compose.onNodeWithText("Recall beats rereading every time.").assertExists()
        shot("watching")
        compose.onNodeWithText("Stop").assertExists()
        assertEquals(false, minimised)
    }

    @Test fun `moments are kept or let go and the kept ones come out`() {
        val moments = listOf(
            YouTubeMoment("Recall beats rereading", "Close the book and say it back.", 48_000),
            YouTubeMoment("Sleep files it away", "Memory settles overnight.", 90_000)
        )
        var kept: List<YouTubeMoment>? = null
        show { YouTubeMomentsDeck("How memory works", moments, onPlay = {}, onDone = { kept = it }) }
        shot("moments")
        compose.onNodeWithTag("youtube_keep").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("youtube_let_go").performClick()
        compose.waitForIdle()
        shot("moments_done")
        compose.onNodeWithTag("youtube_open_note").performClick()
        assertEquals(listOf(moments[0]), kept)
    }

    @Test fun `a video that cannot be read says why`() {
        var kept = false
        show { YouTubeFailed(null, "A private talk", "Gemini could not read this YouTube video.", false, {}, {}, { kept = true }) }
        shot("failed")
        compose.onNodeWithTag("youtube_keep_later").performClick()
        assertEquals(true, kept)
    }

    private fun block(id: String, type: NoteBlockType, text: String, source: BlockSource = BlockSource.AI, at: Long? = null) =
        NoteBlock(id, "n", 0, type, RichText.plain(text), payload = at?.let { mapOf(NoteBlock.PAYLOAD_START_MS to "$it") }.orEmpty(), source = source)

    private val note = VideoNoteState(
        loading = false, title = "How memory works", channel = "Dr Ada", video = YouTubeUrlParser.parse(link),
        blocks = listOf(
            block("h", NoteBlockType.HEADING_2, "The big ideas"),
            block("a", NoteBlockType.BULLET, "Testing yourself beats rereading.", at = 48_000),
            block("mine", NoteBlockType.PARAGRAPH, "Try this before the biology test.", source = BlockSource.USER)
        ),
        moments = listOf(YouTubeMoment("recall", "Saying it back fixes it in memory.", 48_000)),
        toTry = listOf("Close the book and say it back")
    )

    @Test fun `the note marks your lines and offers times, seeds and a review`() {
        var played: Long? = null
        var planted: String? = null
        show { VideoNoteContent(note, {}, {}, { played = it }, {}, {}, { t, _ -> planted = t }, {}) }
        shot("note")
        compose.onNodeWithTag("video_your_line").assertExists()
        compose.onNodeWithTag("video_time").performClick()
        assertEquals(48_000L, played)
        compose.onNodeWithTag("video_note_body").performScrollToNodeCompat("video_plant")
        compose.onNodeWithTag("video_plant").performClick()
        assertEquals("Close the book and say it back", planted)
        compose.onNodeWithTag("video_note_body").performScrollToNodeCompat("video_review_card")
        compose.onNodeWithTag("video_review_card").performClick()
        compose.onNodeWithText("Saying it back fixes it in memory.").assertExists()
        shot("note_use")
    }

    @Test fun `the world opens a moment, hides it when testing, and walks on`() {
        val state = note.copy(
            moments = listOf(
                YouTubeMoment("Recall", "Say it back.", 48_000),
                YouTubeMoment("Sleep", "Memory settles overnight.", 90_000)
            ),
            spoken = listOf(48_000L to "Recall beats rereading every time.")
        )
        var live by androidx.compose.runtime.mutableStateOf(state)
        show { VideoWorldScreen(live, {}, {}, { live = live.copy(found = live.found + it) }, { _, _ -> }) }
        shot("world")
        compose.onNodeWithTag("world_station_1").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Say it back.").assertExists()
        compose.onNodeWithText("0:48  Recall beats rereading every time.").assertExists()
        compose.onNodeWithText("1 of 2 found").assertExists()
        shot("world_open")
        compose.onNodeWithTag("world_test_me").performClick()
        compose.onNodeWithTag("world_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Memory settles overnight.").assertDoesNotExist()
        compose.onNodeWithTag("world_show").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2 of 2 found").assertExists()
        shot("world_done")
    }

    @Test fun `a copied video stands on the home card`() {
        var opened = false
        show {
            com.craftflowtechnologies.meetingmind.core.ui.CopiedVideoCard(
                com.craftflowtechnologies.meetingmind.core.ui.CopiedVideo("dQw4w9WgXcQ", YouTubePreview("dQw4w9WgXcQ", "How memory works", "Dr Ada"), null, {}, {}),
                onClick = { opened = true }
            )
        }
        compose.onNodeWithText("How memory works").assertExists()
        shot("home_copied")
        compose.onNodeWithTag("youtube_copied_go").performClick()
        assertEquals(true, opened)
    }

    @Test fun `a shorter version keeps your lines word for word`() {
        val short = note.copy(style = VideoNoteStyle.SHORT, rewrites = mapOf(VideoNoteStyle.SHORT to "- Test yourself [0:48]"))
        show(dark = true) { VideoNoteContent(short, {}, {}, {}, {}, {}, { _, _ -> }, {}) }
        compose.onNodeWithText("Try this before the biology test.").assertExists()
        compose.onNodeWithText("•  Test yourself").assertExists()
        shot("note_short_dark")
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToNodeCompat(tag: String) {
        performScrollToNode(androidx.compose.ui.test.hasTestTag(tag))
        compose.waitForIdle()
    }
}
