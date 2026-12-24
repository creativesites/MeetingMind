package com.craftflowtechnologies.meetingmind.feature.personal.tea

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.feature.personal.StillFrame
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h760dp-xxhdpi", sdk = [34])
class TeaPanelTest {
    @get:Rule val rule = createComposeRule()

    private val view = TeaView(
        lines = listOf(
            TeaLine("Okay, sit. The neighbour."),
            TeaLine("Oh, it’s a long one", mine = true),
            TeaLine("I have a full pot and nowhere to be. What did the neighbour do?")
        ),
        choices = listOf(TeaChoice.Live("Where to start"), TeaChoice.Live("Same as usual"), TeaChoice.More())
    )
    private val settings = TeaViewModel.Settings(TeaReads.JOURNAL, TeaVoice.BESTIE, listOf("Lee"), emptyList())
    private val actions = TeaActions({}, {}, {}, {}, {}, {}, {}, {})

    @Test fun `the talk, then what Zuri knows`() {
        rule.setContent { StillFrame(false) { TeaPanel(view, settings, locked = false, actions) } }
        rule.onNodeWithText("Tea with Zuri").assertIsDisplayed()
        rule.onNodeWithTag("tea_keep").assertIsDisplayed()
        rule.onRoot().captureRoboImage("src/test/screenshots/personal/tea_talk.png")
        rule.onNodeWithTag("tea_knows").performClick()
        rule.onNodeWithTag("tea_voice_bestie").assertIsDisplayed()
        rule.onRoot().captureRoboImage("src/test/screenshots/personal/tea_knows.png")
    }

    @Test fun `the remark about a page can be talked over or waved off`() {
        var talked = false
        rule.setContent { StillFrame(false) { PageRemarkCard(Said(TeaFeel.GASP, "Sam! I need more about Sam."), onTalk = { talked = true }, onDismiss = {}) } }
        rule.onRoot().captureRoboImage("src/test/screenshots/personal/zuri_remark.png")
        rule.onNodeWithTag("zuri_remark_talk").performClick()
        assertTrue(talked)
    }

    @Test fun `possible danger shows no chips`() {
        rule.setContent { StillFrame(false) { TeaPanel(view.copy(care = true), settings, locked = false, actions) } }
        rule.onNodeWithText("Same as usual").assertDoesNotExist()
    }
}
