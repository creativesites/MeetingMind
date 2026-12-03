package com.craftflowtechnologies.meetingmind.core.billing

/** Why an offer might be shown. */
enum class PaywallTrigger {
    /** The first useful result from a real recording. */
    FIRST_RESULT,
    /** The person picked something that needs a plan. */
    PREMIUM_ACTION,
    USAGE_NEAR_LIMIT,
    USAGE_EXHAUSTED,
    /** Church or group use came up. */
    CHURCH,
    /** The person opened Plans themselves. */
    SETTINGS,
    /** The last onboarding step: Free and Pro side by side, after the sample notes. */
    ONBOARDING,
    /** A single line under the first weekly review. Uninvited, so it counts against the caps. */
    WEEKLY_REVIEW,
    /** A later uninvited look, only after real use and a long quiet spell. */
    SECOND_LOOK;

    companion object {
        fun parse(name: String?): PaywallTrigger = entries.firstOrNull { it.name == name } ?: SETTINGS
    }
}

/**
 * The Pro feature the person reached for, when the paywall opens from one. The paywall then leads with a
 * preview of that feature (design/paywall, board "Tapping a Pro feature") before the plans.
 */
enum class PaywallFeature {
    DEEP_SYNTHESIS,
    AUTOPILOT,
    INTEGRATIONS,
    EXAM_PLAN,
    CRAM_SHEET,
    STUDY_PACK,
    PERSONAL_AUTOPILOT,
    CIRCLES_SHARING,
    CHURCH;

    companion object {
        fun parse(name: String?): PaywallFeature? = entries.firstOrNull { it.name == name }
    }
}

data class PaywallState(
    val lastShownAtMs: Long = 0,
    val dismissals: Int = 0,
    val firstResultOfferShown: Boolean = false
)

/**
 * Decides whether an offer may appear without being asked for. Nothing here blocks the free path: a
 * "no" only means "don't interrupt now", and opening Plans from Settings always works.
 */
object PaywallPolicy {
    const val COOLDOWN_MS = 7L * 24 * 60 * 60 * 1000

    fun shouldShow(
        trigger: PaywallTrigger,
        billing: BillingGateway,
        entitlements: Entitlements,
        state: PaywallState,
        nowMs: Long,
        tieringMode: TieringMode = TieringMode.PRODUCTION
    ): Boolean {
        if (!billing.configured) return false
        if (tieringMode == TieringMode.CLOSED_TESTING) return trigger == PaywallTrigger.SETTINGS
        if (trigger == PaywallTrigger.SETTINGS) return true
        if (entitlements.isPaid) return false
        // One uninvited full offer a week, however many triggers fire.
        if (state.lastShownAtMs != 0L && nowMs - state.lastShownAtMs < COOLDOWN_MS) return false
        return when (trigger) {
            PaywallTrigger.FIRST_RESULT -> !state.firstResultOfferShown
            // The person asked for, or ran into, something specific: explaining it is not an interruption.
            PaywallTrigger.PREMIUM_ACTION, PaywallTrigger.USAGE_EXHAUSTED, PaywallTrigger.CHURCH -> true
            // A gentle heads-up, and only once the person has seen the first-result offer.
            PaywallTrigger.USAGE_NEAR_LIMIT -> state.firstResultOfferShown
            PaywallTrigger.SETTINGS -> true
            PaywallTrigger.ONBOARDING, PaywallTrigger.WEEKLY_REVIEW, PaywallTrigger.SECOND_LOOK -> false
        }
    }
}
