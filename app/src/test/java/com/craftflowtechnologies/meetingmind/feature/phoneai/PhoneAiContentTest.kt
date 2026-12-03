package com.craftflowtechnologies.meetingmind.feature.phoneai

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupPart
import com.craftflowtechnologies.meetingmind.core.setup.SetupState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class PhoneAiContentTest {
    @get:Rule val compose = createComposeRule()

    private val all = SetupPart.entries.flatMap { SetupGuide.modelsFor(it, 8f) }.map { it.id }.toSet()
    private val hearing = SetupGuide.modelsFor(SetupPart.HEAR, 8f).map { it.id }.toSet()

    private fun show(state: SetupState, installed: Set<String>) {
        compose.setContent {
            // The companion never goes idle, so it is drawn still (see agents/TESTING.md, gotcha 2).
            CompositionLocalProvider(LocalCompanionReducedMotion provides true, LocalCompanionForceCanvas provides true) {
                MeetMindTheme {
                    PhoneAiContent(
                        companionName = "Zuri",
                        state = state,
                        installedIds = installed,
                        downloadingIds = emptySet(),
                        downloadProgress = emptyMap(),
                        wifiOnly = false,
                        freeStorage = "12 GB",
                        ramMb = 8192,
                        deviceLines = listOf("Memory: 8.0 GB"),
                        initialJob = null,
                        onBack = {},
                        onOpenInternetMode = {},
                        onGetPart = {},
                        onGetMissing = {},
                        onWifiOnly = {},
                        onGetModel = {},
                        onPauseModel = {},
                        onCancelModel = {},
                        onUseModel = { _, _ -> },
                        onRemoveModel = {}
                    )
                }
            }
        }
    }

    @Test fun `hearing only shows one of three and offers Get for the other two jobs`() {
        val state = SetupGuide.compute(8f, { it in hearing })
        show(state, hearing)

        compose.onNodeWithText("1 of 3 ready").assertExists()
        compose.onNodeWithText("One of each is enough").assertExists()
        compose.onNodeWithContentDescription("Get Who spoke").assertExists()
        compose.onNodeWithContentDescription("Get Thinking").assertExists()
        compose.onNodeWithContentDescription("Get what's missing").assertExists()
    }

    @Test fun `a speech model for another language says so, and offers one that hears it`() {
        val parakeet = ModelCatalog.parakeetTdtV3Int8.id
        val installed = setOf(parakeet, ModelCatalog.sileroVad.id)
        val state = SetupGuide.compute(8f, { it in installed }, language = "sna")
        show(state, installed)

        compose.onNodeWithText("Parakeet can't hear Shona", substring = true).assertExists()
        compose.onNodeWithText("Keep it, and add one that hears Shona", substring = true).assertExists()
        compose.onNodeWithText("For Shona, any of these works:", substring = true).assertExists()
    }

    @Test fun `all three ready shows All set`() {
        val state = SetupGuide.compute(8f, { it in all })
        show(state, all)

        compose.onNodeWithText("3 of 3 ready").assertExists()
        compose.onNodeWithText("All set").assertExists()
        compose.onNodeWithText("Get what's missing", substring = true).assertDoesNotExist()
    }

    @Test fun `an empty phone gets the three-things line`() {
        val state = SetupGuide.compute(8f, { false })
        show(state, emptySet())

        compose.onNodeWithText("0 of 3 ready").assertExists()
        compose.onNodeWithText("To make notes with no internet, your phone needs three things.", substring = true).assertExists()
    }
}
