package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.feature.world.ui.LocalWorldEnabled
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Faith work was out of sight on a phone: the tab opened the flat page. It opens in the world. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FaithTabTest {
    @get:Rule val compose = createComposeRule()

    private fun show(enabled: Boolean) = compose.setContent {
        CompositionLocalProvider(LocalWorldEnabled provides enabled) {
            FaithTab(
                world = { showPage -> Text("the valley", Modifier.clickable(onClick = showPage)) },
                page = { showWorld -> Text("the page", Modifier.clickable(onClick = showWorld)) }
            )
        }
    }

    @Test fun opensInTheWorldAndGoesToThePageAndBack() {
        show(enabled = true)
        compose.onNodeWithText("the valley").assertIsDisplayed().performClick()
        compose.onNodeWithText("the page").assertIsDisplayed().performClick()
        compose.onNodeWithText("the valley").assertIsDisplayed()
    }

    @Test fun aPhoneThatCannotDrawItGetsThePage() {
        show(enabled = false)
        compose.onNodeWithText("the page").assertIsDisplayed()
    }
}
