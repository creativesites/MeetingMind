package com.craftflowtechnologies.meetingmind.feature.notes

import androidx.compose.ui.Modifier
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

/** The "pick up where you left off" card at the top of the library. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class NotesContinueCardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the card shows the caption, the title and the time, and resume calls back`() {
        var resumed = 0
        var opened = 0
        compose.setContent {
            MeetMindTheme {
                NotesContinueCard(
                    title = "Filtering channels", typeLabel = "Lecture",
                    positionMs = 83_000L, durationMs = 3_600_000L,
                    onOpen = { opened++ }, onResume = { resumed++ },
                    modifier = Modifier
                )
            }
        }
        compose.onNodeWithText("PICK UP WHERE YOU LEFT OFF").assertIsDisplayed()
        compose.onNodeWithText("Filtering channels").assertIsDisplayed()
        compose.onNodeWithText("Lecture · 01:23 of 1:00:00").assertIsDisplayed()
        compose.onNodeWithContentDescription("Resume Filtering channels at 01:23").performClick()
        assertEquals(1, resumed)
        assertEquals(0, opened)
        compose.onNodeWithText("Filtering channels").performClick()
        assertEquals(1, opened)
    }
}
