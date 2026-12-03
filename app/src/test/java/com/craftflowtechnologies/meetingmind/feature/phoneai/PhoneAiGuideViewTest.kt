package com.craftflowtechnologies.meetingmind.feature.phoneai

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.setup.GuideLevel
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** The home guide's one view: each level says what it should, and its buttons reach the caller. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class PhoneAiGuideViewTest {
    @get:Rule val compose = createComposeRule()

    private fun settle() = repeat(8) {
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS)
        Thread.sleep(20); compose.waitForIdle()
    }

    /** Hearing still missing, Thinking done: one of three jobs ready. */
    private val thinkingOnly: SetupState = SetupGuide.compute(8f, { it == ModelCatalog.qwen25_1_5bInstruct.id })

    private fun show(
        level: GuideLevel,
        setup: SetupState = thinkingOnly,
        usage: UsageState = UsageState(),
        onLater: () -> Unit = {},
        onOpen: () -> Unit = {}
    ) {
        compose.setContent {
            MeetMindTheme {
                CompositionLocalProvider(LocalCompanionForceCanvas provides true, LocalCompanionReducedMotion provides true) {
                    PhoneAiGuideView(
                        level = level, setup = setup, usage = usage,
                        onOpen = onOpen, onGet = {}, onLater = onLater, onHideChip = {}, onOk = {}
                    )
                }
            }
        }
        settle()
    }

    @Test fun `the chip says how many of the three jobs are ready`() {
        show(GuideLevel.CHIP)
        compose.onNodeWithText("Offline backup 1/3").assertIsDisplayed()
        compose.onNodeWithTag("phone_ai_chip").assertIsDisplayed()
    }

    @Test fun `the card says what to get, and Later reports back`() {
        var later = 0
        show(GuideLevel.CARD, onLater = { later++ })
        compose.onNodeWithText(thinkingOnly.headline).assertIsDisplayed()
        compose.onNodeWithTag("phone_ai_later").performClick()
        settle()
        assertEquals(1, later)
    }

    @Test fun `the takeover card names the used-up allowance`() {
        val usage = UsageState(known = true, exhausted = true, periodEndMs = 1_800_000_000_000L)
        show(GuideLevel.TAKEOVER, usage = usage)
        compose.onNodeWithText("Your cloud allowance is used up", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Hearing · ", substring = true).assertIsDisplayed()
    }

    @Test fun `none draws nothing`() {
        show(GuideLevel.NONE)
        listOf("phone_ai_chip", "phone_ai_card", "phone_ai_takeover", "phone_ai_progress", "phone_ai_near_limit", "phone_ai_switched")
            .forEach { compose.onAllNodesWithTag(it).assertCountEquals(0) }
    }
}
