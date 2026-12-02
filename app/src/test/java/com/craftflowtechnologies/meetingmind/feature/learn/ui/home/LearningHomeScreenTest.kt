package com.craftflowtechnologies.meetingmind.feature.learn.ui.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionSettingsSource
import com.craftflowtechnologies.meetingmind.feature.learn.SkyState
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeUiState
import com.craftflowtechnologies.meetingmind.feature.settings.companion.FakeCompanionSettings
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2200dp-xxhdpi", sdk = [34])
class LearningHomeScreenTest {
    @get:Rule val compose = createComposeRule()

    /** Every callback appends its name, so a test can read what was tapped, in order. */
    private val log = mutableListOf<String>()

    private fun callbacks() = LearningHomeCallbacks(
        onSky = { log += "sky" },
        onAsk = { log += "ask" },
        onResume = { log += "resume:$it" },
        onListen = { log += "listen:$it" },
        onOpenCourse = { log += "course:$it" },
        onAddCourse = { log += "add course" },
        onNew = { log += "new" },
        onBringBack = { log += "bring back" },
        onPractise = { style, course -> log += "practise:${style.param}:${course.orEmpty()}" },
        onOpenLecture = { log += "lecture:${it.noteId}" },
        onChooseNotes = { log += "choose notes" },
        onRecord = { log += "record" },
        onVideo = { log += "video" },
        onImport = { log += "import" },
        onExamPlan = { log += "exam plan:$it" },
        onStartCourse = { log += "start:$it" },
        onReviewOthers = { log += "others" }
    )

    /** Asserts that no node shows [text]. */
    private fun absent(text: String) = compose.onAllNodesWithText(text).assertCountEquals(0)

    /** Companion forced still and on-canvas, so the composition can go idle (TESTING gotcha 2). */
    private fun show(state: LearningHomeUiState, dark: Boolean = false) {
        compose.setContent {
            MeetMindTheme(darkTheme = dark) {
                CompositionLocalProvider(
                    LocalCompanionReducedMotion provides true,
                    LocalCompanionForceCanvas provides true,
                    LocalCompanionSettingsSource provides FakeCompanionSettings()
                ) {
                    LearningHomeScreen(state = state, cb = callbacks())
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun `an everyday home shows the resume card, the shelf, the slipping ideas and the lectures`() {
        show(LearningHomeSamples.everyday)
        compose.onNodeWithText("Pick up where you stopped").assertIsDisplayed()
        compose.onNodeWithTag("learning_continue").assertIsDisplayed()
        compose.onNodeWithText("Section 2 · Competitive inhibition · 60% through").assertIsDisplayed()
        compose.onNodeWithText("Your shelf").assertIsDisplayed()
        compose.onNodeWithContentDescription("BIOC 201 Biochemistry, 60 percent solid").assertIsDisplayed()
        compose.onNodeWithContentDescription("STAT 110 Statistics, 40 percent solid, exam in 16 days").assertIsDisplayed()
        compose.onNodeWithText("7 ideas are slipping").assertIsDisplayed()
        compose.onNodeWithText("Competitive inhibition").assertIsDisplayed()
        compose.onAllNodesWithText("+4").assertCountEquals(1)
        compose.onNodeWithText("Practise the way exams ask").assertIsDisplayed()
        compose.onNodeWithText("Worked problems").assertIsDisplayed()
        compose.onNodeWithText("Quick recall").assertIsDisplayed()
        compose.onNodeWithText("Supply shocks").assertIsDisplayed()
    }

    @Test fun `the continue card's buttons open the lesson and its listen`() {
        show(LearningHomeSamples.everyday)
        compose.onNodeWithText("Resume lesson").performClick()
        compose.onNodeWithText("Listen").performClick()
        assertEquals(listOf("resume:note-bio201-l7", "listen:note-bio201-l7"), log)
    }

    @Test fun `a spine opens its course, Add a course opens the new-session sheet`() {
        show(LearningHomeSamples.everyday)
        compose.onNodeWithTag("learning_course_bio201").performClick()
        compose.onNodeWithContentDescription("Add a course").performClick()
        assertEquals(listOf("course:bio201", "add course"), log)
    }

    @Test fun `Bring them back, the sky, the ask field and New fire their callbacks`() {
        show(LearningHomeSamples.everyday)
        compose.onNodeWithText("Bring them back").performClick()
        compose.onNodeWithText("Your sky").performClick()
        compose.onNodeWithText("Ask or find anything you've studied").performClick()
        compose.onNodeWithTag("learning_new").performClick()
        assertEquals(listOf("bring back", "sky", "ask", "new"), log)
    }

    @Test fun `each practice tile opens practice in its own style`() {
        show(LearningHomeSamples.everyday)
        compose.onNodeWithText("Worked problems").performClick()
        compose.onNodeWithText("Explain why").performClick()
        compose.onNodeWithText("Past-paper style").performClick()
        compose.onNodeWithText("Quick recall").performClick()
        assertEquals(listOf("practise:worked:", "practise:explain:", "practise:past:", "practise:recall:"), log)
    }

    @Test fun `a lecture row opens it, and the filter chips narrow the list`() {
        show(LearningHomeSamples.everyday)
        compose.onNodeWithText("Supply shocks").performClick()
        compose.onNodeWithTag("learning_filter_videos").performClick()
        absent("Supply shocks")
        compose.onNodeWithText("Bayes' rule, visually").assertIsDisplayed()
        assertEquals(listOf("lecture:n-econ-supply"), log)
    }

    @Test fun `See all shows every lecture and Show fewer folds them back`() {
        show(LearningHomeSamples.everyday)
        absent("Memory models")
        compose.onNodeWithTag("learning_see_all").performClick()
        compose.onNodeWithText("Memory models").assertIsDisplayed()
        compose.onNodeWithText("Show fewer").performClick()
        absent("Memory models")
    }

    @Test fun `a note that is not a lesson opens as a note, and its pill says Make lesson`() {
        show(LearningHomeSamples.everyday)
        compose.onNodeWithTag("learning_see_all").performClick()
        compose.onAllNodesWithText("Make lesson").assertCountEquals(2)
        compose.onNodeWithText("Study note: cell signalling").performClick()
        assertEquals(listOf("lecture:n-bio-cell"), log)
    }

    @Test fun `the exam week shows the ring, the days and the plan, and its tiles fire`() {
        show(LearningHomeSamples.examWeek)
        compose.onNodeWithText("Exam week").assertIsDisplayed()
        compose.onNodeWithText("9 days").assertIsDisplayed()
        compose.onNodeWithContentDescription("62 percent ready").assertIsDisplayed()
        compose.onNodeWithText("Enzymes").assertIsDisplayed()
        compose.onNodeWithText("The 9 days").assertIsDisplayed()
        compose.onAllNodesWithText("Light").assertCountEquals(1)
        compose.onNodeWithText("Today · day 1").assertIsDisplayed()
        compose.onNodeWithText("Km and Vmax").assertIsDisplayed()
        compose.onNodeWithText("Your other courses can wait a little").assertIsDisplayed()

        compose.onNodeWithTag("learning_cram").performClick()
        compose.onNodeWithTag("learning_mock").performClick()
        compose.onNodeWithText("Start day 1").performClick()
        compose.onNodeWithText("Review").performClick()
        assertEquals(listOf("exam plan:bio201", "practise:past:bio201", "start:bio201", "others"), log)
    }

    @Test fun `the empty home offers the first course, the notes that look like lectures, and the three ways in`() {
        show(LearningHomeSamples.empty)
        compose.onNodeWithText("Your shelf is empty").assertIsDisplayed()
        compose.onNodeWithText("3 notes look like lectures").assertIsDisplayed()
        compose.onNodeWithText("Choose notes").performClick()
        compose.onNodeWithText("Add your first course").performClick()
        compose.onNodeWithTag("learning_tile_record").performClick()
        compose.onNodeWithTag("learning_tile_video").performClick()
        compose.onNodeWithTag("learning_tile_import").performClick()
        assertEquals(listOf("choose notes", "add course", "record", "video", "import"), log)
        absent("Your shelf")
    }

    @Test fun `the day line and the sky caption read plainly`() {
        assertEquals("Wednesday evening", dayLine("Wednesday", 19))
        assertEquals("Monday morning", dayLine("Monday", 7))
        assertEquals("Friday night", dayLine("Friday", 23))
        assertEquals("No ideas in the sky yet", skyCaption(SkyState.Empty))
    }

    @Test fun `everyday home in paper`() = shot("everyday_paper", LearningHomeSamples.everyday, dark = false)
    @Test fun `everyday home in midnight`() = shot("everyday_midnight", LearningHomeSamples.everyday, dark = true)
    @Test fun `exam week in paper`() = shot("exam_paper", LearningHomeSamples.examWeek, dark = false)
    @Test fun `exam week in midnight`() = shot("exam_midnight", LearningHomeSamples.examWeek, dark = true)
    @Test fun `empty home in paper`() = shot("empty_paper", LearningHomeSamples.empty, dark = false)
    @Test fun `empty home in midnight`() = shot("empty_midnight", LearningHomeSamples.empty, dark = true)

    private fun shot(name: String, state: LearningHomeUiState, dark: Boolean) {
        show(state, dark = dark)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/learning_home_$name.png")
    }
}
