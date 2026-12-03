package com.craftflowtechnologies.meetingmind.core.billing

/** Why an offer might be shown. */
enum class PaywallTrigger {
    /** The first useful result from a real recording. */
    FIRST_RESULT,
    /** The person picked something that needs a plan. */
    PREMIUM_ACTION,
    /** Shown as a quiet line on the usage meter, never as a pop-up. */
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

    /**
     * Uninvited: the app starts the offer itself, so it is capped. Invited moments (the person reached for a
     * Pro feature, opened Settings, used up the allowance) are not.
     */
    val uninvited: Boolean
        get() = this == FIRST_RESULT || this == ONBOARDING || this == WEEKLY_REVIEW || this == SECOND_LOOK || this == USAGE_NEAR_LIMIT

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

/**
 * Everything the policy needs to know about the person's paywall history. Pure data: [PaywallGate] fills it
 * from preferences and the in-memory [PaywallSession]. Defaults mean "nothing seen yet".
 */
data class PaywallState(
    /** When any offer was last put in front of the person (epoch ms), invited or not. Zero means never. */
    val lastShownAtMs: Long = 0,
    /** Consecutive offers closed without buying. Reset on purchase or when the person taps buy. */
    val dismissals: Int = 0,
    val firstResultOfferShown: Boolean = false,
    /** Triggers that may be shown only once ever (see [PaywallPolicy]). FIRST_RESULT is also covered by [firstResultOfferShown]. */
    val shownOnce: Set<PaywallTrigger> = emptySet(),
    /** When each uninvited offer was shown (epoch ms). Feeds the weekly limit and the 30-day cap. */
    val uninvitedShownAtMs: List<Long> = emptyList(),
    /** Uninvited offers are paused until this time (epoch ms), after three dismissals in a row. Zero means not paused. */
    val pausedUntilMs: Long = 0,
    /** When this app process was opened (epoch ms), from [PaywallSession]. Zero means unknown. */
    val sessionStartMs: Long = 0,
    /** An uninvited offer was already shown in this app session. */
    val shownThisSession: Boolean = false,
    /** How many recordings the person has. SECOND_LOOK needs at least [PaywallPolicy.SECOND_LOOK_MIN_RECORDINGS]. */
    val recordingCount: Int = 0
)

/**
 * Decides whether an offer may appear. Invited moments are always allowed for free users. Uninvited
 * moments follow the caps below. Nothing here blocks the free path: a "no" only means "don't interrupt now",
 * and opening Plans from Settings always works.
 *
 * Uninvited caps (design/paywall/Timing.dc.html, "Rules that stop it nagging"):
 * - one uninvited offer a week ([COOLDOWN_MS]);
 * - at most [MAX_UNINVITED_IN_WINDOW] in the first [WINDOW_MS] after the first one;
 * - never twice in one app session, and not in the first [SESSION_QUIET_MS] after the app opened (except onboarding);
 * - three dismissals in a row pause uninvited offers for [PAUSE_MS];
 * - paying people see no uninvited offer; a closed-testing build shows only Settings.
 */
object PaywallPolicy {
    const val COOLDOWN_MS = 7L * 24 * 60 * 60 * 1000
    const val WINDOW_MS = 30L * 24 * 60 * 60 * 1000
    const val MAX_UNINVITED_IN_WINDOW = 3
    const val SESSION_QUIET_MS = 60_000L
    const val PAUSE_MS = 30L * 24 * 60 * 60 * 1000
    const val DISMISSALS_TO_PAUSE = 3
    const val SECOND_LOOK_QUIET_MS = 14L * 24 * 60 * 60 * 1000
    const val SECOND_LOOK_MIN_RECORDINGS = 3

    /** Triggers that may be shown once ever. FIRST_RESULT's flag is [PaywallState.firstResultOfferShown]. */
    val ONCE_EVER = setOf(PaywallTrigger.FIRST_RESULT, PaywallTrigger.ONBOARDING, PaywallTrigger.WEEKLY_REVIEW)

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
        if (!trigger.uninvited) return true
        return uninvitedAllowed(trigger, state, nowMs)
    }

    /** What one more dismissal does: the new count in a row, and the pause it starts, if any. */
    data class Dismissal(val consecutive: Int, val pausedUntilMs: Long?)

    /** Counts a dismissal. The third in a row pauses uninvited offers for [PAUSE_MS] and starts the count again. */
    fun afterDismissal(consecutive: Int, nowMs: Long): Dismissal {
        val count = consecutive + 1
        return if (count >= DISMISSALS_TO_PAUSE) Dismissal(0, nowMs + PAUSE_MS) else Dismissal(count, null)
    }

    /** The caps for an uninvited offer. Pure, so every rule is tested on the JVM. */
    fun uninvitedAllowed(trigger: PaywallTrigger, state: PaywallState, nowMs: Long): Boolean {
        if (!trigger.uninvited) return true
        // A pop-up for the allowance is retired: the meter line on Today and Settings does that job now.
        if (trigger == PaywallTrigger.USAGE_NEAR_LIMIT) return false
        if (nowMs < state.pausedUntilMs) return false
        if (trigger in ONCE_EVER && (trigger in state.shownOnce || (trigger == PaywallTrigger.FIRST_RESULT && state.firstResultOfferShown))) return false
        if (state.shownThisSession) return false
        // Onboarding is the end of onboarding, so it is not held back by the first minute.
        if (trigger != PaywallTrigger.ONBOARDING && state.sessionStartMs != 0L && nowMs - state.sessionStartMs < SESSION_QUIET_MS) return false

        val last = state.uninvitedShownAtMs.maxOrNull()
        if (last != null && nowMs - last < COOLDOWN_MS) return false

        val first = state.uninvitedShownAtMs.minOrNull()
        if (first != null) {
            val windowEnd = first + WINDOW_MS
            if (nowMs < windowEnd && state.uninvitedShownAtMs.count { it < windowEnd } >= MAX_UNINVITED_IN_WINDOW) return false
        }

        if (trigger == PaywallTrigger.SECOND_LOOK) {
            if (state.recordingCount < SECOND_LOOK_MIN_RECORDINGS) return false
            if (state.lastShownAtMs != 0L && nowMs - state.lastShownAtMs < SECOND_LOOK_QUIET_MS) return false
        }
        return true
    }
}
