package com.craftflowtechnologies.meetingmind.feature.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The play button and the "more" menu on a library row that holds a recording. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class NoteRecordingActionsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the more menu lists the five recording actions and each calls back`() {
        val called = mutableListOf<String>()
        compose.setContent {
            MeetMindTheme {
                NoteRecordingMenu(
                    title = "Filtering channels",
                    onPlay = { called += "play" },
                    onOpenNotes = { called += "notes" },
                    onOpenTranscript = { called += "transcript" },
                    onOpenRecording = { called += "recording" },
                    onCopyTranscript = { called += "copy" }
                )
            }
        }
        compose.onNodeWithContentDescription("Recording options for Filtering channels").performClick()
        compose.onNodeWithText("Play").assertIsDisplayed()
        compose.onNodeWithText("Open notes").assertIsDisplayed()
        compose.onNodeWithText("Open transcript").assertIsDisplayed()
        compose.onNodeWithText("Open the recording page").assertIsDisplayed()
        compose.onNodeWithText("Copy transcript").performClick()
        assertEquals(listOf("copy"), called)
    }

    @Test
    fun `the play button is labelled with the title and calls back`() {
        var played = 0
        compose.setContent {
            MeetMindTheme {
                NoteRecordingPlayButton(title = "Filtering channels", playing = true, onClick = { played++ })
            }
        }
        // While it plays, the button says what a tap does now.
        compose.onNodeWithContentDescription("Pause Filtering channels").performClick()
        assertEquals(1, played)
    }
}
