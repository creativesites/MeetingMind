package com.craftflowtechnologies.meetingmind.core.billing

/**
 * A banner the app shows about the person's plan. Pure: [of] decides which one applies, and the screen shows it.
 * [text] is the English wording; the banner uses it as the single source for this notice.
 */
data class BillingNotice(val kind: Kind, val text: String) {
    enum class Kind {
        /** A payment failed and the store is still retrying; access continues until it gives up. */
        PAYMENT_PROBLEM
    }

    companion object {
        const val PAYMENT_PROBLEM_TEXT = "There's a problem with your payment. Fix it in Google Play to keep Pro."

        /** The notice for [entitlements], or null when there is nothing to say. */
        fun of(entitlements: Entitlements): BillingNotice? = when (entitlements.state) {
            EntitlementState.GRACE -> BillingNotice(Kind.PAYMENT_PROBLEM, PAYMENT_PROBLEM_TEXT)
            else -> null
        }
    }
}
