package com.craftflowtechnologies.meetingmind.feature.onboarding

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.billing.Billing
import com.craftflowtechnologies.meetingmind.core.billing.OfferKind
import com.craftflowtechnologies.meetingmind.core.billing.PaywallGate
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.billing.Plan
import com.craftflowtechnologies.meetingmind.core.billing.PlanOffer
import com.craftflowtechnologies.meetingmind.core.billing.TrialTerms
import com.craftflowtechnologies.meetingmind.feature.paywall.PaywallCopy

/**
 * What the end-of-onboarding offer says about Pro, all from the store's yearly offer. Nothing is guessed: a price
 * that can't be read is shown as the store wrote it, and the trial length is the store's.
 */
data class OnboardingOffer(
    /** Free days the store gives before the year begins, or null when there is no trial. */
    val trialDays: Int?,
    /** The store's yearly price, e.g. "$99.99". */
    val yearlyPrice: String,
    /** The yearly price spread over twelve months, written as the store wrote it; null when it can't be read. */
    val perMonth: String?,
    /** The day of the trial the reminder goes out on (two days before it ends). */
    val reminderDay: Int
) {
    companion object {
        /** Null when there is no yearly Pro offer to describe. */
        fun from(yearly: PlanOffer?): OnboardingOffer? {
            if (yearly == null) return null
            val days = yearly.trialDays?.takeIf { it > 0 }
            return OnboardingOffer(
                trialDays = days,
                yearlyPrice = yearly.priceText,
                perMonth = PaywallCopy.perMonth(yearly.priceText),
                reminderDay = (days ?: TrialTerms.DAYS) - TrialTerms.REMIND_DAYS_BEFORE
            )
        }
    }
}

/** The yearly Pro offer, the one the end-of-onboarding screen talks about. */
fun yearlyProOffer(offers: List<PlanOffer>): PlanOffer? =
    offers.firstOrNull { it.plan == Plan.PRO && it.kind == OfferKind.YEARLY }

/**
 * The offer for the finish of onboarding, or null when the paywall gate says no (a trigger that is never uninvited,
 * a recent offer, a paid plan), billing is off, the store has no yearly Pro offer, or the store's offers can't be read.
 * In every null case the screen is skipped and onboarding finishes as it always did.
 */
suspend fun loadOnboardingOffer(context: Context): OnboardingOffer? {
    if (!PaywallGate.mayShow(context, PaywallTrigger.ONBOARDING)) return null
    val gateway = Billing.gateway
    if (!gateway.configured) return null
    val offers = runCatching { gateway.offers() }.getOrNull() ?: return null
    return OnboardingOffer.from(yearlyProOffer(offers))
}
