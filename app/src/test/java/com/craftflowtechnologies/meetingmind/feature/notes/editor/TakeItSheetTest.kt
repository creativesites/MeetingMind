package com.craftflowtechnologies.meetingmind.feature.notes.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class TakeItSheetTest {
    @get:Rule val compose = createComposeRule()

    private fun render(hasRecording: Boolean) {
        compose.setContent {
            MeetMindTheme {
                TakeItSheet(
                    title = "Standup notes",
                    hasRecording = hasRecording,
                    hasAudioFile = false,
                    isPrivate = false,
                    busy = false,
                    onCopy = {},
                    onSave = { _, _ -> },
                    onShare = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
    }

    @Test fun `shows the title and the transcript chip when there is a recording`() {
        render(hasRecording = true)
        compose.onNodeWithText("Take it with you").assertIsDisplayed()
        compose.onNodeWithText("Just the transcript").assertIsDisplayed()
    }

    @Test fun `hides the transcript chip when there is no recording`() {
        render(hasRecording = false)
        compose.onNodeWithText("Take it with you").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("Just the transcript").fetchSemanticsNodes().isEmpty())
    }
}
