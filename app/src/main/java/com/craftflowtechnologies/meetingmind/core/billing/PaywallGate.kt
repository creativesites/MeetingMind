package com.craftflowtechnologies.meetingmind.core.billing

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.datastore.AppPreferencesState
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import kotlinx.coroutines.flow.first

/**
 * The one place a moment asks "may an offer appear now?" and records that it did. Every uninvited moment
 * (first result, onboarding, weekly review, second look) goes through here, so the caps in [PaywallPolicy]
 * hold however many moments compete. Invited moments (a Pro feature, Settings, the allowance running out)
 * also come here, and are always allowed for free users.
 *
 * Call order for an uninvited moment: [mayShow], then show it, then [markShown]. The paywall screen records
 * only invited triggers itself, so an uninvited offer is counted exactly once.
 */
object PaywallGate {
    /**
     * True when [trigger] may show now. Reads the saved paywall history and the recording count (unless
     * [recordings] is given); never throws, and answers false when anything cannot be read.
     */
    suspend fun mayShow(
        context: Context,
        trigger: PaywallTrigger,
        nowMs: Long = System.currentTimeMillis(),
        recordings: Int? = null
    ): Boolean = runCatching {
        val prefs = UserPreferencesManager(context).preferencesFlow.first()
        val count = recordings ?: recordingCount(context)
        val mode = TieringModeStore.current(context)
        PaywallPolicy.shouldShow(
            trigger, Billing.gateway, Billing.gateway.entitlements.value.effective(nowMs),
            stateOf(prefs, count), nowMs, mode
        )
    }.getOrDefault(false)

    /**
     * Records that an offer for [trigger] was put in front of the person. Uninvited triggers also count against
     * the weekly and 30-day caps and the in-session rule. Settings is never recorded.
     */
    suspend fun markShown(context: Context, trigger: PaywallTrigger, nowMs: Long = System.currentTimeMillis()) {
        if (trigger == PaywallTrigger.SETTINGS) return
        if (trigger.uninvited) PaywallSession.markUninvitedShown()
        runCatching { UserPreferencesManager(context).markPaywallShown(nowMs, trigger) }
    }

    /** Records that the person closed an offer without buying. Three in a row pause uninvited offers for 30 days. */
    suspend fun markDismissed(context: Context, nowMs: Long = System.currentTimeMillis()) {
        runCatching { UserPreferencesManager(context).recordPaywallDismissed(nowMs) }
    }

    /** The person opened an offer and tapped buy, or bought: clears the dismissals and any pause. */
    suspend fun markEngaged(context: Context) {
        runCatching { UserPreferencesManager(context).markPaywallEngaged() }
    }

    /**
     * Called whenever the store's entitlements change (see [com.craftflowtechnologies.meetingmind.MeetingMindApp]).
     * A paid person clears the dismissal history, so a later lapse starts clean.
     */
    suspend fun onEntitlementsChanged(context: Context, entitlements: Entitlements) {
        if (entitlements.isPaid) markEngaged(context)
    }

    /** The saved history as the policy reads it. Pure, so the mapping is one place. */
    fun stateOf(prefs: AppPreferencesState, recordings: Int): PaywallState = PaywallState(
        lastShownAtMs = prefs.paywallLastShownAt,
        dismissals = prefs.paywallDismissals,
        firstResultOfferShown = prefs.firstResultOfferShown,
        shownOnce = prefs.paywallOnceShown.mapNotNull { name -> PaywallTrigger.entries.firstOrNull { it.name == name } }.toSet(),
        uninvitedShownAtMs = prefs.paywallUninvitedShownAt,
        pausedUntilMs = prefs.paywallPausedUntil,
        sessionStartMs = PaywallSession.startedAtMs,
        shownThisSession = PaywallSession.shownUninvited,
        recordingCount = recordings
    )

    private suspend fun recordingCount(context: Context): Int =
        runCatching { MeetMindDatabase.getInstance(context.applicationContext).meetingDao().getMeetingCountFlow().first() }.getOrDefault(0)
}
