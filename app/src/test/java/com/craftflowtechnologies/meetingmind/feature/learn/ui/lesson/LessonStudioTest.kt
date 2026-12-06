package com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.craftflowtechnologies.meetingmind.feature.learn.ExplainState
import com.craftflowtechnologies.meetingmind.feature.learn.LessonState
import com.craftflowtechnologies.meetingmind.feature.learn.MarkResult
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.CheckMarkState
import com.craftflowtechnologies.meetingmind.feature.learn.ui.LearnHarness
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The study studio on the approved mockups' two lectures (StudioKits): screenshots in light and dark, an answered
 * worked check and a marked argue check. Record with -Proborazzi.test.record=true, then look at every PNG.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h2000dp-xxhdpi", sdk = [34])
class LessonStudioTest {
    @get:Rule val compose = createComposeRule()

    private class Calls {
        var noteOpened = 0
        var practised = 0
        val marked = mutableListOf<Pair<String, String>>()
    }

    private val calls = Calls()

    private fun studio(
        state: LessonState,
        dark: Boolean = false,
        checkMarks: Map<String, CheckMarkState> = emptyMap()
    ) {
        compose.setContent {
            LearnHarness(dark = dark) {
                LessonScreen(
                    state = state,
                    explain = ExplainState(),
                    openConceptId = null,
                    onBack = {}, onPlayFrom = {}, onTogglePlay = {}, onHearSummary = {}, onOpenConcept = {},
                    onCloseConcept = {}, onExplain = { _, _ -> }, onQuizConcept = {}, onReportConcept = {},
                    onListen = {}, onPractice = { calls.practised++ }, onAsk = {}, onGenerate = {}, onFixAudio = {},
                    onOpenNote = { calls.noteOpened++ },
                    checkMarks = checkMarks,
                    onMarkAnswer = { check: StudyCheck, answer: String -> calls.marked += check.id to answer }
                )
            }
        }
    }

    @Test
    fun `biochem studio, Paper`() {
        studio(StudioKits.biochem)
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/study/studio_biochem_paper.png")
    }

    @Test
    fun `biochem studio, dark`() {
        studio(StudioKits.biochem, dark = true)
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/study/studio_biochem_dark.png")
    }

    @Test
    fun `history studio, Paper`() {
        studio(StudioKits.history)
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/study/studio_history_paper.png")
    }

    @Test
    fun `history studio, dark`() {
        studio(StudioKits.history, dark = true)
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/study/studio_history_dark.png")
    }

    @Test
    fun `an answered worked check, Paper`() {
        studio(StudioKits.biochem)
        compose.onNode(hasSetTextAction()).performTextInput("75")
        compose.onNodeWithText("Check").performScrollTo().performClick()

        compose.onNodeWithText("Right: 75 µmol/min").assertIsDisplayed()
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/study/studio_biochem_worked_answered_paper.png")
    }

    @Test
    fun `a marked argue check, Paper`() {
        val marked = CheckMarkState(
            result = MarkResult(
                score = 4,
                outOf = 6,
                headline = "4 of 6. A solid answer.",
                met = listOf(
                    "A point for, with evidence: the blank cheque, 5 July.",
                    "A point against: Russia's early mobilisation."
                ),
                toImprove = listOf("For full marks, name a historian. Fischer or Clark, from 38:45.")
            )
        )
        studio(StudioKits.history, checkMarks = mapOf("argue" to marked))
        compose.onNodeWithText("Mark my answer").performScrollTo()
        compose.onNodeWithText("4 of 6. A solid answer.").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/study/studio_history_argue_marked_paper.png")
    }

    @Test
    fun `the part map marks where the learner stopped`() {
        studio(StudioKits.biochem)

        compose.onNodeWithContentDescription("Part 2, Inhibition, You're here").assertIsDisplayed()
        compose.onNodeWithContentDescription("Part 1, Michaelis–Menten, Shaky").assertIsDisplayed()
    }

    @Test
    fun `the tabs open the note and the practice round`() {
        studio(StudioKits.biochem)

        compose.onNodeWithText("Notes").performClick()
        compose.onNodeWithText("Practice · 8").performClick()

        assertEquals(1, calls.noteOpened)
        assertEquals(1, calls.practised)
    }

    @Test
    fun `a written answer goes to the marker with its check id`() {
        studio(StudioKits.history)
        compose.onNode(hasSetTextAction()).performTextInput("For: the blank cheque.")
        // Below the fold the bottom dock sits over the button, so invoke its click action directly.
        compose.onNodeWithText("Mark my answer").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("argue" to "For: the blank cheque."), calls.marked)
    }
}
