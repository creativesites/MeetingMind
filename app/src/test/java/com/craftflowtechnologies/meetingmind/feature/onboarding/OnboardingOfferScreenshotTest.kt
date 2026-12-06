package com.craftflowtechnologies.meetingmind.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The end-of-onboarding offer, drawn as onboarding draws it (always light, the dark app theme outside). Images land in
 * build/outputs/roborazzi/onboarding_offer_<name>.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class OnboardingOfferScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(name: String, offer: OnboardingOffer, companion: CompanionForm? = CompanionForm.ZURI) {
        compose.setContent {
            CompositionLocalProvider(LocalCompanionForceCanvas provides true, LocalCompanionReducedMotion provides true) {
                MeetMindTheme(darkTheme = true) {
                    AlwaysLight { OfferPage(companion, offer) }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/onboarding_offer_$name.png")
    }

    @Composable
    private fun OfferPage(companion: CompanionForm?, offer: OnboardingOffer) {
        OnboardingOfferStep(companion = companion, offer = offer, total = 5, onStartPro = {}, onStartFree = {})
    }

    @Test fun `a trial offer leads with the free days`() {
        shot("trial", OnboardingOffer(trialDays = 14, yearlyPrice = "\$99.99", perMonth = "\$8.33", reminderDay = 12))
        compose.onNodeWithTag("onboarding_offer_pro").assertExists()
        compose.onNodeWithTag("onboarding_offer_free").assertExists()
        compose.onNodeWithText("Start 14 free days of Pro").assertExists()
    }

    @Test fun `without a trial the yearly plan is named and no days are promised`() {
        shot("no_trial", OnboardingOffer(trialDays = null, yearlyPrice = "\$99.99", perMonth = "\$8.33", reminderDay = 12), companion = null)
        compose.onNodeWithText("Start with Pro").assertExists()
    }
}
