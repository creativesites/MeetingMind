package com.craftflowtechnologies.meetingmind.feature.learn.ui.practice

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.craftflowtechnologies.meetingmind.feature.learn.AnswerFeedback
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeState
import com.craftflowtechnologies.meetingmind.feature.learn.ui.LearnHarness
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Records the number-entry and argue formats in light and dark, for checking by eye.
 * Run with -Proborazzi.test.record=true, then look at build/outputs/roborazzi/formats_*.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi", sdk = [34])
class PracticeNumberScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(name: String, dark: Boolean, state: PracticeState) {
        compose.setContent {
            LearnHarness(dark = dark) {
                PracticeScreen(
                    state = state,
                    onAnswerChoice = {},
                    onNotSure = {},
                    onReveal = {},
                    onRate = {},
                    onContinue = {},
                    onClose = {},
                    onPlaySource = {},
                    onDone = {},
                    onOpenNextStep = {},
                    onMakeCard = {},
                    onAnswer = {}
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/formats_${name}.png")
    }

    @Test fun `number entry, before the answer, light`() =
        shot("number_light", false, FormatSamples.state(FormatSamples.number()))

    @Test fun `number entry, answered wrong with steps, dark`() = shot(
        "number_wrong_dark", true,
        FormatSamples.state(
            FormatSamples.number(),
            AnswerFeedback(chosenIndex = null, correct = false, why = "The answer is 40 km/h.", nextLine = "This one comes back in 3 questions")
        )
    )

    @Test fun `written answer, before marking, light`() =
        shot("written_light", false, FormatSamples.state(FormatSamples.written(), index = 0, notice = "From general knowledge, not one of your lectures"))

    @Test fun `written answer, marked, dark`() = shot(
        "written_marked_dark", true,
        FormatSamples.state(
            FormatSamples.written(),
            AnswerFeedback(
                chosenIndex = null, correct = false, nextLine = "This one comes back in 3 questions",
                why = "2 of 4. A solid start.\nMet:\n- names who gained the vote\nTo earn more:\n- Add: names who stayed excluded (lecture 12:40)"
            )
        )
    )

    @Test fun `argue a point, before the answer, light`() =
        shot("argue_light", false, FormatSamples.state(FormatSamples.argue()))

    @Test fun `argue a point, before the answer, dark`() =
        shot("argue_dark", true, FormatSamples.state(FormatSamples.argue()))
}
