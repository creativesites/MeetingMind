package com.craftflowtechnologies.meetingmind.feature.notes.ai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class NoteZuriSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `sheet shows the heading, the companion name and the ask field`() {
        val menu = NoteZuriMenus.forNote(RecordingType.CLIENT_CALL, NotebookSpace.WORK, hasRecording = true)
        compose.setContent {
            MeetMindTheme {
                NoteZuriSheet(
                    menu = menu,
                    companionName = "Zuri",
                    contextLine = "Client call · Tuesday",
                    onThisPhone = true,
                    busyAction = null,
                    onAsk = {},
                    onAction = {},
                    onDismiss = {}
                )
            }
        }
        compose.onNodeWithText("FOR THIS CLIENT CALL").assertIsDisplayed()
        compose.onNodeWithText("Zuri").assertIsDisplayed()
        compose.onNodeWithText("What did they ask for?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ask").assertIsDisplayed()
    }
}
