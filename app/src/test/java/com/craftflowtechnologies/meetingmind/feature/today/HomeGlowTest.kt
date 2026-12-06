package com.craftflowtechnologies.meetingmind.feature.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.identity.AppIdentity
import com.craftflowtechnologies.meetingmind.core.identity.AppLook
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppLook
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers

/** The Glow button, its peek card, and the avatar's long-press that switches the home. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class HomeGlowTest {
    @get:Rule val compose = createComposeRule()

    private val time = AiTime(
        mood = GlowMood.PLENTY, fractionLeft = 0.6f, listeningUsedSeconds = 720, listeningLimitSeconds = 1800,
        thinkingUsed = 0, thinkingLimit = 30, planLabel = "Free", isPaid = false, refillsAtMs = 0L,
        founderUntilMs = null, known = true
    )

    private fun header(onSwitch: () -> Unit = {}, onOpenAiTime: () -> Unit = {}) {
        val identity = AppIdentity(spaces = setOf(NotebookSpace.FAITH), displayName = "Ana")
        compose.setContent {
            MMPreviewFrame(dark = false) {
                CompositionLocalProvider(
                    LocalAppLook provides AppLook.of(identity.look),
                    LocalCompanionForceCanvas provides true,
                    LocalCompanionReducedMotion provides true
                ) {
                    Column {
                        HomeHeroHeader(
                            identity = identity, greeting = "Good afternoon", contextLine = null,
                            streakLabel = "", weekLabel = "", inboxCount = 0, showSwitch = true, switchLabel = "Faith",
                            tile = HeroTile("Up next", "Design review", "", HeroTiles.eventIcon(), Color.Gray) {},
                            listState = rememberLazyListState(), onAvatar = {}, onSearch = {}, onInbox = {}, onSwitch = onSwitch,
                            aiTime = time, onOpenAiTime = onOpenAiTime
                        )
                    }
                }
            }
        }
    }

    /** The avatar only opened the menu; the header keeps the menu button instead (founder, 2026-12-03). */
    @Test fun `the header has the menu button and no avatar`() {
        header()
        compose.onNodeWithTag("home_menu_button").assertExists()
        compose.onNodeWithTag("home_avatar").assertDoesNotExist()
    }

    @Test fun `the Glow button is a 48 dp target that says the time left`() {
        header()
        compose.onNodeWithTag("home_glow_button").assertWidthIsAtLeast(48.dp)
        compose.onNodeWithTag("home_glow_button").assert(hasContentDescription("18 minutes of AI time left. Open details"))
    }

    @Test fun `tapping Glow opens the peek card, and See where it went opens AI time`() {
        var opened = false
        header(onOpenAiTime = { opened = true })
        compose.onNodeWithTag("home_glow_button").performClick()
        compose.onNodeWithTag("glow_peek").assertIsDisplayed()
        compose.onNodeWithText("See where it went").performClick()
        compose.waitForIdle()
        assertTrue(opened)
    }
}
