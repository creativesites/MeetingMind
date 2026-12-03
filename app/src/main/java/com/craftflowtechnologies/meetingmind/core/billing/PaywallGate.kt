package com.craftflowtechnologies.meetingmind.core.billing

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import kotlinx.coroutines.flow.first

/**
 * The one place a moment asks "may an offer appear now?" and records that it did. Every uninvited moment
 * (first result, onboarding, weekly review, second look) goes through here, so the caps in [PaywallPolicy]
 * hold however many moments compete. Invited moments (a Pro feature, Settings, the allowance running out)
 * also come here, and are always allowed for free users.
 */
object PaywallGate {
    /** True when [trigger] may show now. Reads the saved paywall history; never throws. */
    suspend fun mayShow(context: Context, trigger: PaywallTrigger, nowMs: Long = System.currentTimeMillis()): Boolean = runCatching {
        val prefs = UserPreferencesManager(context).preferencesFlow.first()
        val mode = TieringModeStore.current(context)
        val state = PaywallState(prefs.paywallLastShownAt, prefs.paywallDismissals, prefs.firstResultOfferShown)
        PaywallPolicy.shouldShow(trigger, Billing.gateway, Billing.gateway.entitlements.value.effective(nowMs), state, nowMs, mode)
    }.getOrDefault(false)

    /** Records that an offer for [trigger] was put in front of the person. */
    suspend fun markShown(context: Context, trigger: PaywallTrigger, nowMs: Long = System.currentTimeMillis()) {
        if (trigger == PaywallTrigger.SETTINGS) return
        runCatching { UserPreferencesManager(context).markPaywallShown(nowMs, trigger == PaywallTrigger.FIRST_RESULT) }
    }

    /** Records that the person closed an offer without buying. */
    suspend fun markDismissed(context: Context) {
        runCatching { UserPreferencesManager(context).recordPaywallDismissed() }
    }
}
