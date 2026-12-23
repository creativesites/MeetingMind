package com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.craftflowtechnologies.meetingmind.feature.learn.ExplainState
import com.craftflowtechnologies.meetingmind.feature.learn.TranscriptLine
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.LessonReading
import com.craftflowtechnologies.meetingmind.feature.learn.ui.LearnHarness
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h1500dp-xxhdpi", sdk = [34])
class LessonReaderTest {
    @get:Rule val compose = createComposeRule()

    private var reading by mutableStateOf(LessonReading())
    private var played = mutableListOf<Long>()
    private val sections = StudySamples.kit.sections

    private fun show(dark: Boolean = false, coveredUntilMs: Long? = null) {
        val state = StudySamples.lesson(kitOverride = StudySamples.kit.copy(coveredUntilMs = coveredUntilMs))
            .copy(transcript = listOf(TranscriptLine(1_000, "Today we cover enzymes."), TranscriptLine(62_000, "Vmax is the ceiling.")))
        compose.setContent {
            LearnHarness(dark = dark) {
                LessonScreen(
                    state = state, explain = ExplainState(), openConceptId = null,
                    onBack = {}, onPlayFrom = { played += it }, onTogglePlay = {}, onHearSummary = {}, onOpenConcept = {},
                    onCloseConcept = {}, onExplain = { _, _ -> }, onQuizConcept = {}, onReportConcept = {},
                    onListen = {}, onPractice = {}, onAsk = {}, onGenerate = {}, onFixAudio = {},
                    reading = reading, onReading = { reading = it }
                )
            }
        }
    }

    @Test
    fun `one chapter at a time, and finishing it moves on and is remembered`() {
        show()
        compose.onNodeWithText("Chapter 1 of ${sections.size}", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("lesson_chapter_done").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Chapter 2 of ${sections.size}", substring = true).performScrollTo().assertIsDisplayed()
        assertEquals(setOf(0), reading.read)
        assertEquals(1, reading.chapter)
    }

    @Test
    fun `a paragraph can be highlighted and shows under My notes`() {
        show()
        // The margin, not the middle: underlined terms in the text open the term instead.
        compose.onNodeWithTag("lesson_paragraph_0").performScrollTo().performTouchInput { click(centerLeft + Offset(4f, 0f)) }
        compose.onNodeWithText("Highlight").performScrollTo().performClick()
        assertTrue(LessonReading.key(0, paragraphs(sections[0].body)[0]) in reading.marks)
        compose.onNodeWithText("My notes").performScrollTo().performClick()
        compose.onNodeWithText("Chapter 1 · ${sections[0].title}").assertIsDisplayed()
    }

    @Test
    fun `the transcript can be searched and a line plays`() {
        show()
        compose.onNodeWithText("Transcript").performClick()
        compose.onNodeWithTag("lesson_transcript_search").performTextInput("vmax")
        compose.onNodeWithText("1 line found").assertIsDisplayed()
        compose.onNodeWithText("Vmax is the ceiling.").performClick()
        assertEquals(listOf(62_000L), played)
    }

    @Test
    fun `a part lesson says how far it got`() {
        show(coveredUntilMs = 40 * 60_000L)
        compose.onNodeWithText("This lesson covers the lecture up to 40:00", substring = true).assertIsDisplayed()
    }

    @Test
    fun `long paragraphs are split and short ones kept`() {
        val long = (1..12).joinToString(" ") { "Sentence number $it says something about the way an enzyme behaves in a cell." }
        assertEquals(4, paragraphs(long).size)
        assertEquals(listOf("One.", "Two."), paragraphs("One.\n\nTwo."))
    }

    @Test
    fun `reader, Paper`() {
        show()
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/study/reader_paper.png")
    }

    @Test
    fun `reader, dark`() {
        show(dark = true)
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/study/reader_dark.png")
    }
}
