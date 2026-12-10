package com.craftflowtechnologies.meetingmind.feature.paywall

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.billing.Entitlements
import com.craftflowtechnologies.meetingmind.core.billing.EntitlementState
import com.craftflowtechnologies.meetingmind.core.billing.FakeBillingGateway
import com.craftflowtechnologies.meetingmind.core.billing.OfferKind
import com.craftflowtechnologies.meetingmind.core.billing.Plan
import com.craftflowtechnologies.meetingmind.core.billing.PlanOffer
import com.craftflowtechnologies.meetingmind.core.billing.PaywallFeature
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.billing.PurchaseResult
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The paywall redesign (design/paywall) in the app's light and dark settings: the main page with and without a trial,
 * all plans, the trial path, the exit sheet, the feature moment and the Welcome page. The phone is a 360 dp wide,
 * 3-button-height screen, so the pinned button and its links show above the navigation bar. Images:
 * build/outputs/roborazzi/paywall_premium_<name>_<light|dark>.png. The counts are fixed here, so goldens don't move.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi", sdk = [34])
class PaywallPremiumScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    /** Six recordings and fourteen promises kept, with their lengths and the latest titles. */
    private val kept = ProofCounts(
        recordings = 6,
        promisesKept = 14,
        durationsMs = listOf(22, 41, 14, 58, 33, 47).map { it * 60_000L },
        recent = listOf(
            RecentRecording("Design review", createdAt = 3L, durationMs = 47 * 60_000L),
            RecentRecording("Launch sync", createdAt = 2L, durationMs = 33 * 60_000L),
            RecentRecording("1:1 with Lena", createdAt = 1L, durationMs = 22 * 60_000L)
        )
    )
    private val nothingKept = ProofCounts()

    private val yearlyWithTrial = PlanOffer("yearly", Plan.PRO, "\$99.99", OfferKind.YEARLY, trialDays = 14)
    private val monthly = PlanOffer("monthly", Plan.PRO, "\$12.99", OfferKind.MONTHLY)
    private val offersWithTrial = listOf(
        yearlyWithTrial,
        monthly,
        PlanOffer("byok_yearly", Plan.BYOK, "\$44.99", OfferKind.BYOK_YEARLY),
        PlanOffer("church_yearly", Plan.CHURCH, "\$499.99", OfferKind.CHURCH_YEARLY),
        PlanOffer("lifetime", Plan.PRO, "\$199.99", OfferKind.LIFETIME)
    )
    private val offersNoTrial = listOf(
        PlanOffer("yearly", Plan.PRO, "\$99.99", OfferKind.YEARLY),
        monthly,
        PlanOffer("lifetime", Plan.PRO, "\$199.99", OfferKind.LIFETIME)
    )

    private fun vmWith(offers: List<PlanOffer>, proof: ProofCounts = kept, gateway: FakeBillingGateway = FakeBillingGateway(offers)) =
        PaywallViewModel(app, gateway) { proof }

    /** The theme's dark setting, flipped by [capture] so every state is drawn in both settings. */
    private val dark = mutableStateOf(false)

    private fun ComposeContentTestRule.show(content: @Composable () -> Unit) {
        setContent {
            CompositionLocalProvider(LocalCompanionForceCanvas provides true, LocalCompanionReducedMotion provides true) {
                MeetMindTheme(darkTheme = dark.value) { content() }
            }
        }
        waitForIdle()
    }

    /** Captures the whole screen in light, then in dark: build/outputs/roborazzi/paywall_premium_<name>_<light|dark>.png. */
    private fun ComposeContentTestRule.capture(name: String) {
        for (d in listOf(false, true)) {
            dark.value = d
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/paywall_premium_${name}_${if (d) "dark" else "light"}.png")
        }
        dark.value = false
        waitForIdle()
    }

    private fun ComposeContentTestRule.awaitTag(tag: String) {
        waitUntil(10_000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    @Test fun mainWithTrial() {
        val vm = vmWith(offersWithTrial)
        compose.show { PaywallScreen(PaywallTrigger.FIRST_RESULT, onClose = {}, vm = vm) }
        compose.awaitTag("plan_yearly")
        // The one button and the way out stay on screen, pinned above the navigation bar.
        compose.onNodeWithTag("paywall_buy").assertIsDisplayed()
        compose.onNodeWithTag("paywall_continue_free").assertIsDisplayed()
        compose.capture("main_trial")
        compose.onNodeWithTag("paywall_trial_path").performScrollTo()
        compose.capture("main_trial_scrolled")
    }

    @Test fun mainNoTrial() {
        val vm = vmWith(offersNoTrial, proof = nothingKept)
        compose.show { PaywallScreen(PaywallTrigger.FIRST_RESULT, onClose = {}, vm = vm) }
        compose.awaitTag("plan_yearly")
        compose.onNodeWithTag("paywall_buy").assertIsDisplayed()
        compose.capture("main_no_trial")
    }

    @Test fun moreThePlans() {
        val vm = vmWith(offersWithTrial)
        compose.show { PaywallScreen(PaywallTrigger.SETTINGS, onClose = {}, vm = vm) }
        compose.awaitTag("plan_yearly")
        compose.onNodeWithTag("paywall_view_all").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("paywall_more_plans_sheet").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.capture("more_plans")
    }

    @Test fun exitSheet() {
        val vm = vmWith(offersWithTrial)
        compose.show { PaywallScreen(PaywallTrigger.SETTINGS, onClose = {}, vm = vm) }
        compose.awaitTag("plan_yearly")
        // Looking at a plan counts as engaging; leaving then offers the exit sheet, once.
        compose.onNodeWithTag("plan_yearly").performClick()
        compose.onNodeWithTag("paywall_close").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("paywall_exit").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.capture("exit")
    }

    @Test fun featurePreview() {
        val vm = vmWith(offersWithTrial)
        compose.show { PaywallScreen(PaywallTrigger.PREMIUM_ACTION, onClose = {}, feature = PaywallFeature.AUTOPILOT, vm = vm) }
        compose.awaitTag("paywall_feature_see_plans")
        compose.onNodeWithTag("paywall_feature_preview").assertIsDisplayed()
        compose.capture("feature")
    }

    @Test fun welcome() {
        // A yearly plan bought on the plans page: the store confirms it, and the Welcome page replaces the plans.
        val gateway = FakeBillingGateway(listOf(PlanOffer("yearly", Plan.PRO, "\$99.99", OfferKind.YEARLY), monthly)).apply {
            nextResult = PurchaseResult.Success(
                Entitlements(Plan.PRO, EntitlementState.ACTIVE, expiresAtMs = 1_800_000_000_000L, willRenew = true, verifiedAtMs = 1L)
            )
        }
        val vm = vmWith(emptyList(), gateway = gateway)
        compose.show { PaywallScreen(PaywallTrigger.ONBOARDING, onClose = {}, vm = vm) }
        compose.awaitTag("plan_yearly")
        compose.onNodeWithTag("paywall_buy").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("paywall_welcome").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onNodeWithTag("paywall_welcome_status").assertIsDisplayed()
        compose.capture("welcome")
    }

    @Test fun unavailable() {
        val vm = PaywallViewModel(app, FakeBillingGateway(configured = false)) { nothingKept }
        compose.show { PaywallScreen(PaywallTrigger.FIRST_RESULT, onClose = {}, vm = vm) }
        compose.awaitTag("paywall_unavailable")
        compose.capture("unavailable")
    }

    @Test fun upgradeDialog() {
        compose.show {
            Box(Modifier.fillMaxSize().background(MM.colors.background)) {
                UpgradeDialog(
                    title = "Autopilot drafts your follow-ups",
                    body = "It's part of a plan. Everything you have now stays free.",
                    onSeePlans = {}, onNotNow = {}
                )
            }
        }
        compose.awaitTag("upgrade_see_plans")
        compose.capture("upgrade_dialog")
    }

    /** The redeem sheet: a code box that fills in Google Play's page, and the support ID for when a code won't work. */
    @Test fun redeemSheet() {
        compose.show {
            Box(Modifier.fillMaxSize().background(MM.colors.background)) {
                RedeemCodeSheet(
                    owned = Entitlements(), canOpenStore = true, supportId = "\$RCAnonymousID:3f9a2c71d0e84b5f9c1a7e2b6d4f8a90",
                    onOpenPlay = {}, onAlreadyRedeemed = {}, onDismiss = {}
                )
            }
        }
        compose.onNodeWithTag("paywall_redeem_code_field").assertIsDisplayed()
        compose.onNodeWithTag("paywall_redeem_help").performScrollTo().assertIsDisplayed()
        compose.capture("redeem_sheet")
    }
}
