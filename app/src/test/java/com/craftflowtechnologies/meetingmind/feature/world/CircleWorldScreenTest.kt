package com.craftflowtechnologies.meetingmind.feature.world

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.core.circles2.testCircle
import com.craftflowtechnologies.meetingmind.feature.circles2.ChatActions
import com.craftflowtechnologies.meetingmind.feature.circles2.ChatUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleHomeContent
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleHomeUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleTab
import com.craftflowtechnologies.meetingmind.feature.circles2.FeedActions
import com.craftflowtechnologies.meetingmind.feature.circles2.MemberActions
import com.craftflowtechnologies.meetingmind.feature.personal.StillFrame
import com.craftflowtechnologies.meetingmind.feature.world.ui.LocalWorldEnabled
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A circle over its island: the same pages, and the classic view one tap away. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class CircleWorldScreenTest {
    @get:Rule val rule = createComposeRule()

    private var tab by mutableStateOf(CircleTab.Home)

    private fun show(world: Boolean = true) = rule.setContent {
        StillFrame(false) {
            CompositionLocalProvider(LocalWorldEnabled provides world) {
                CircleHomeContent(
                    state = CircleHomeUiState(loading = false, circle = testCircle()), chat = ChatUiState(loading = false), draft = "",
                    tab = tab, onTab = { tab = it }, now = 1_700_000_000_000L, feed = FeedActions.None, chatActions = ChatActions.None,
                    members = MemberActions.None, snackbar = SnackbarHostState(), onBack = {}, onSettings = {}, onInvite = {}
                )
            }
        }
    }

    private fun handle(word: String) = rule.onNodeWithTag("world_sheet_handle")
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, word))

    @Test fun `the page sits over the island and the handle moves it`() {
        show()
        rule.onNodeWithTag("world_circle").assertIsDisplayed()
        rule.onNodeWithText("This is Tuesday Night's living room.", substring = true).assertExists()
        handle("Half and half").performClick()
        handle("Mostly the page").performClick()
        handle("Mostly the island").performClick()
        handle("Half and half")
    }

    @Test fun `every place keeps the island behind it`() {
        show()
        for (place in CircleTab.entries) {
            tab = place
            rule.waitForIdle()
            rule.onNodeWithTag("world_circle").assertIsDisplayed()
        }
    }

    @Test fun `classic view is in the menu, and leads back`() {
        show()
        rule.onNodeWithContentDescription("More for this", substring = true).performClick()
        rule.onNodeWithText("Classic view").performClick()
        rule.onNodeWithTag("world_circle").assertDoesNotExist()
        rule.onNodeWithContentDescription("More for this", substring = true).performClick()
        rule.onNodeWithText("World view").performClick()
        rule.onNodeWithTag("world_circle").assertIsDisplayed()
    }

    @Test fun `without the world the circle is as before`() {
        show(world = false)
        rule.onNodeWithTag("world_circle").assertDoesNotExist()
        rule.onNodeWithContentDescription("More for this", substring = true).performClick()
        rule.onNodeWithText("Settings").assertExists()
        rule.onNodeWithText("Classic view").assertDoesNotExist()
    }
}
