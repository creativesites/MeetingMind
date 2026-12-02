package com.craftflowtechnologies.meetingmind.feature.notes.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackPhase
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackState
import com.craftflowtechnologies.meetingmind.core.model.Speaker
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import com.craftflowtechnologies.meetingmind.core.notes.NoteOpenView
import com.craftflowtechnologies.meetingmind.ui.theme.LocalMMColors
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The recording stays in reach from a note: the dock, the three views, the transcript and the mini player. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class NoteRecordingDockTest {
    @get:Rule val compose = createComposeRule()

    private val card = RecordingCard(
        meetingId = "m1", title = "Filtering channels", durationMs = 59 * 60_000L + 41_000L,
        status = "READY", summary = null, audioPath = "/tmp/a.m4a"
    )

    private fun seg(id: String, speaker: String, start: Long, text: String) = TranscriptSegment(
        id = id, meetingId = "m1", speakerId = speaker, speakerName = null, startMs = start, endMs = start + 4_000,
        text = text, confidence = 1f, isUserEdited = false, cleanedText = null
    )

    private val speakers = listOf(
        Speaker("s1", "m1", 0, "Speaker 1", "Amara", "#000000"),
        Speaker("s2", "m1", 1, "Speaker 2", "", "#000000")
    )

    @Test
    fun `the dock offers the recording, the transcript and one-tap copy`() {
        var copied = 0
        var transcript = 0
        var opened = 0
        compose.setContent {
            MeetMindTheme {
                Column(Modifier.background(LocalMMColors.current.background).padding(16.dp)) {
                    NoteRecordingDock(
                        card = card, playback = PlaybackState(), copied = false,
                        onPlayPause = {}, onOpenRecording = { opened++ },
                        onTranscript = { transcript++ }, onCopyTranscript = { copied++ }
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/note_recording_dock.png")
        compose.onNodeWithText("59:41", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Recording").performClick()
        compose.onNodeWithText("Transcript").performClick()
        compose.onNodeWithContentDescription("Copy transcript").performClick()
        assertEquals(1, opened)
        assertEquals(1, transcript)
        assertEquals(1, copied)
    }

    @Test
    fun `the views switch between notes, transcript and ask`() {
        compose.setContent {
            MeetMindTheme {
                var view by remember { mutableStateOf(NoteOpenView.NOTES) }
                NoteViewTabs(view, { view = it })
            }
        }
        compose.onNodeWithTag("note_view_notes").assertIsSelected()
        compose.onNodeWithTag("note_view_transcript").performClick()
        compose.onNodeWithTag("note_view_transcript").assertIsSelected()
        compose.onNodeWithTag("note_view_ask").performClick()
        compose.onNodeWithTag("note_view_ask").assertIsSelected()
    }

    @Test
    fun `the transcript shows who said what, finds words and plays from a line`() {
        val played = mutableListOf<Long>()
        var copies = 0
        val state = TranscriptViewState()
        compose.setContent {
            MeetMindTheme {
                LazyColumn(Modifier.fillMaxSize().background(LocalMMColors.current.background)) {
                    noteTranscriptItems(
                        segments = listOf(
                            seg("a", "s1", 0, "Channels follow the format."),
                            seg("b", "s2", 95_000, "Then campaigns group the pieces.")
                        ),
                        speakers = speakers, state = state, currentSegmentId = "b", copied = false,
                        onCopyAll = { copies++ }, onPlayAt = { played += it }
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/note_transcript_view.png")
        compose.onNodeWithText("Amara").assertIsDisplayed()
        compose.onNodeWithText("Speaker 2").assertIsDisplayed()
        compose.onNodeWithText("Copies exactly what was said", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Then campaigns group the pieces.").performClick()
        assertEquals(listOf(95_000L), played)
        compose.onNodeWithTag("transcript_copy_all").performClick()
        assertEquals(1, copies)

        state.query = "campaigns"
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithTextCount("Channels follow the format.") == 0)
    }

    @Test
    fun `the mini player shows where you are and who is speaking`() {
        var toggles = 0
        compose.setContent {
            MeetMindTheme {
                NoteMiniPlayer(
                    playback = PlaybackState(phase = PlaybackPhase.PLAYING, recordingId = "m1", durationMs = 600_000, positionMs = 65_000),
                    speakerLine = "Amara", askLabel = "Ask",
                    onToggle = { toggles++ }, onAsk = {}
                )
            }
        }
        compose.onNodeWithText("01:05 / 10:00").assertIsDisplayed()
        compose.onNodeWithText("Amara").assertIsDisplayed()
        compose.onNodeWithContentDescription("Pause recording").performClick()
        assertEquals(1, toggles)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size
}
