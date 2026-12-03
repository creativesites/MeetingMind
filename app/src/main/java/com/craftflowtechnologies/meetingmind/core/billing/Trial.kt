package com.craftflowtechnologies.meetingmind.core.billing

/**
 * The free trial (founder decision, 2026-12-03: a trial at launch, 14 days, on the yearly Pro plan). The store's
 * own offer decides what is actually charged; these numbers are what the app promises around it, and the
 * reminder it sends, because Google Play does not remind people before a trial charges.
 */
object TrialTerms {
    const val DAYS = 14
    /** The reminder goes out this many days before the trial ends. */
    const val REMIND_DAYS_BEFORE = 2
    const val DAY_MS = 24L * 60 * 60 * 1000
}

/** Where a running trial stands. [daysLeft] counts whole days, rounding up, so the last day reads as 1. */
data class TrialInfo(
    val endsAtMs: Long,
    val daysLeft: Int,
    val remindAtMs: Long,
    val plan: Plan
) {
    /** From the reminder time until the trial ends. */
    fun inReminderWindow(nowMs: Long): Boolean = nowMs in remindAtMs until endsAtMs
}

object TrialStatus {
    /** The running trial, or null when there is none (free, paid, lapsed, or no end date from the store). */
    fun of(entitlements: Entitlements, nowMs: Long): TrialInfo? {
        if (entitlements.state != EntitlementState.TRIAL) return null
        val end = entitlements.expiresAtMs ?: return null
        if (nowMs >= end) return null
        val left = ((end - nowMs + TrialTerms.DAY_MS - 1) / TrialTerms.DAY_MS).toInt()
        return TrialInfo(end, left, end - TrialTerms.REMIND_DAYS_BEFORE * TrialTerms.DAY_MS, entitlements.plan)
    }
}
