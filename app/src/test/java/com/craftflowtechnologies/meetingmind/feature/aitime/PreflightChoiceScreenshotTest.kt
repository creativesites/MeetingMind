package com.craftflowtechnologies.meetingmind.feature.aitime

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.craftflowtechnologies.meetingmind.core.usage.ProcessingChoice
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The pre-flight in both themes, with each option selected once (design/ai-meter/Preflight.dc.html). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h900dp-xxhdpi", sdk = [34])
class PreflightChoiceScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shoot(choice: ProcessingChoice, dark: Boolean) {
        compose.setContent {
            MeetMindTheme(darkTheme = dark) {
                PreflightChoiceContent(
                    durationMinutes = 48,
                    minutesLeft = 18,
                    selected = choice,
                    onSelect = {},
                    remember = false,
                    onRememberChange = {},
                    onPrimary = {},
                    onBack = {}
                )
            }
        }
        compose.onRoot().captureRoboImage(
            "build/outputs/roborazzi/preflight_${choice.name.lowercase()}_${if (dark) "dark" else "light"}.png"
        )
    }

    @Test fun `hybrid selected light`() = shoot(ProcessingChoice.HYBRID, dark = false)
    @Test fun `hybrid selected dark`() = shoot(ProcessingChoice.HYBRID, dark = true)
    @Test fun `phone selected light`() = shoot(ProcessingChoice.PHONE, dark = false)
    @Test fun `phone selected dark`() = shoot(ProcessingChoice.PHONE, dark = true)
    @Test fun `cloud selected while short shows see plans light`() = shoot(ProcessingChoice.CLOUD, dark = false)
    @Test fun `cloud selected while short shows see plans dark`() = shoot(ProcessingChoice.CLOUD, dark = true)

    @Test fun `hybrid selected primary action is make my notes`() {
        compose.setContent {
            MeetMindTheme(darkTheme = false) {
                PreflightChoiceContent(
                    durationMinutes = 48, minutesLeft = 18, selected = ProcessingChoice.HYBRID, onSelect = {},
                    remember = false, onRememberChange = {}, onPrimary = {}, onBack = {}
                )
            }
        }
        compose.onNodeWithText("Make my notes").assertIsDisplayed()
    }

    @Test fun `cloud selected while short primary action is see plans`() {
        compose.setContent {
            MeetMindTheme(darkTheme = false) {
                PreflightChoiceContent(
                    durationMinutes = 48, minutesLeft = 18, selected = ProcessingChoice.CLOUD, onSelect = {},
                    remember = false, onRememberChange = {}, onPrimary = {}, onBack = {}
                )
            }
        }
        compose.onNodeWithText("See plans").assertIsDisplayed()
    }
}
