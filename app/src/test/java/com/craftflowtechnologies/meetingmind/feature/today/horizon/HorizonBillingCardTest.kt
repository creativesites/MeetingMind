package com.craftflowtechnologies.meetingmind.feature.today.horizon

import com.craftflowtechnologies.meetingmind.core.billing.EntitlementState
import com.craftflowtechnologies.meetingmind.core.billing.Entitlements
import com.craftflowtechnologies.meetingmind.core.billing.Plan
import com.craftflowtechnologies.meetingmind.core.billing.TrialTerms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HorizonBillingCardTest {
    private val day = TrialTerms.DAY_MS
    private val end = 1_000_000_000_000L
    private val hour = 60L * 60 * 1000

    private fun trial(endMs: Long = end, now: Long) =
        Entitlements(plan = Plan.PRO, state = EntitlementState.TRIAL, expiresAtMs = endMs, verifiedAtMs = now)

    @Test fun `no card before the reminder window opens`() {
        // Day 11 of 14: three days left, the reminder is not due yet.
        assertNull(BillingCardRules.of(trial(now = end - 3 * day), end - 3 * day, null))
    }

    @Test fun `the card opens two days before the trial ends, on day 12`() {
        val now = end - 2 * day
        val card = BillingCardRules.of(trial(now = now), now, null) as BillingCard.Trial
        assertEquals(2, card.daysLeft)
        assertEquals(12, card.filledSegments)
        assertEquals(TrialTerms.DAYS, card.segments)
        assertEquals(end, card.endsAtMs)
    }

    @Test fun `the last day reads as one day left and one more segment is filled`() {
        val now = end - hour
        val card = BillingCardRules.of(trial(now = now), now, null) as BillingCard.Trial
        assertEquals(1, card.daysLeft)
        assertEquals(13, card.filledSegments)
    }

    @Test fun `no card once the trial has ended`() {
        assertNull(BillingCardRules.of(trial(now = end), end, null))
    }

    @Test fun `keep Pro hides the card for that trial only`() {
        val now = end - day
        assertNull(BillingCardRules.of(trial(now = now), now, dismissedTrialEndsAtMs = end))
        // A later trial (another end date) gets its own card.
        assertTrue(BillingCardRules.of(trial(now = now), now, dismissedTrialEndsAtMs = end - 100 * day) is BillingCard.Trial)
    }

    @Test fun `a trial without an end date from the store has no card`() {
        assertNull(BillingCardRules.of(Entitlements(plan = Plan.PRO, state = EntitlementState.TRIAL, expiresAtMs = null, verifiedAtMs = end), end - day, null))
    }

    @Test fun `a paid year shows no trial card`() {
        val active = Entitlements(plan = Plan.PRO, state = EntitlementState.ACTIVE, expiresAtMs = end, verifiedAtMs = end - day)
        assertNull(BillingCardRules.of(active, end - day, null))
    }

    @Test fun `a payment problem shows the banner, and keep Pro does not hide it`() {
        val grace = Entitlements(plan = Plan.PRO, state = EntitlementState.GRACE, expiresAtMs = end, verifiedAtMs = end)
        assertEquals(BillingCard.PaymentProblem, BillingCardRules.of(grace, end, null))
        assertEquals(BillingCard.PaymentProblem, BillingCardRules.of(grace, end, dismissedTrialEndsAtMs = end))
    }

    @Test fun `segments fill up to the elapsed days and stay within the row`() {
        assertEquals(0, BillingCardRules.segmentsFilled(daysLeft = TrialTerms.DAYS))
        assertEquals(12, BillingCardRules.segmentsFilled(daysLeft = 2))
        assertEquals(TrialTerms.DAYS, BillingCardRules.segmentsFilled(daysLeft = 0))
        assertEquals(0, BillingCardRules.segmentsFilled(daysLeft = 40))
    }
}
