package com.craftflowtechnologies.meetingmind.feature.world

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.feature.personal.StillFrame
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalEntry
import com.craftflowtechnologies.meetingmind.feature.personal.journal.ReadingDocs
import com.craftflowtechnologies.meetingmind.feature.world.ui.ReadingBoard
import com.craftflowtechnologies.meetingmind.feature.world.ui.ReadingTool
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The reading board over the world. The world itself needs a GPU and is drawn by tools/worldpreview. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class ReadingBoardScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)
    private val entry = JournalEntry(
        "a", today.minusDays(1), 1, "Rain on the walk home",
        listOf(
            "It rained all the way home and I did not mind it. I kept thinking about what Mum said on the phone.",
            "What would you say back?",
            "That I miss her. I never say it first.",
            "Made tea, read by the window while the dog slept. Tomorrow I will walk by the river."
        ),
        asked = listOf("What would you say back?"), keptLine = "I never say it first."
    )

    @Test fun `the whole page is on the board, with its controls`() {
        var opened = 0
        var closed = 0
        var older = 0
        rule.setContent {
            StillFrame(false) {
                ReadingBoard(
                    ReadingDocs.page(entry, today), onClose = { closed++ }, place = "page 2 of 4", onOlder = { older++ },
                    tools = listOf(ReadingTool("Open full page", "reading_open", primary = true) { opened++ })
                )
            }
        }
        rule.onNodeWithText(entry.paragraphs[0]).assertIsDisplayed()
        rule.onNodeWithTag("reading_play").assertIsDisplayed()
        rule.onNodeWithTag("reading_listen").assertIsDisplayed()
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/world_reading_board.png")
        rule.onNodeWithTag("reading_older").performClick()
        rule.onNodeWithTag("reading_open").performClick()
        rule.onNodeWithTag("reading_close").performClick()
        assertEquals(listOf(1, 1, 1), listOf(older, opened, closed))
    }

    @Test fun `a sealed page has nothing to play`() {
        rule.setContent {
            StillFrame(false) { ReadingBoard(ReadingDocs.page(entry.copy(sealedUntil = today.plusDays(9)), today), onClose = {}) }
        }
        rule.onNodeWithText("· sealed ·").assertExists()
        rule.onNodeWithTag("reading_play").assertDoesNotExist()
        rule.onNodeWithText(entry.paragraphs[0]).assertDoesNotExist()
    }
}
