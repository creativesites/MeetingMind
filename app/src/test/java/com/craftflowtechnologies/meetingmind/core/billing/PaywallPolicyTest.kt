package com.craftflowtechnologies.meetingmind.core.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaywallPolicyTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day
    private val on = FakeBillingGateway()
    private val free = Entitlements()
    private val paid = Entitlements(Plan.PRO, EntitlementState.ACTIVE, now + day, true, now)
    private val uninvited = listOf(
        PaywallTrigger.FIRST_RESULT, PaywallTrigger.ONBOARDING, PaywallTrigger.WEEKLY_REVIEW,
        PaywallTrigger.SECOND_LOOK, PaywallTrigger.USAGE_NEAR_LIMIT
    )
    private val invited = listOf(PaywallTrigger.PREMIUM_ACTION, PaywallTrigger.USAGE_EXHAUSTED, PaywallTrigger.CHURCH)

    /** A state where nothing has been shown and the app has been open for a long time. */
    private fun fresh(
        uninvitedShownAtMs: List<Long> = emptyList(),
        pausedUntilMs: Long = 0,
        sessionStartMs: Long = 0,
        shownThisSession: Boolean = false,
        shownOnce: Set<PaywallTrigger> = emptySet(),
        recordingCount: Int = 0,
        lastShownAtMs: Long = 0,
        firstResultOfferShown: Boolean = false
    ) = PaywallState(
        lastShownAtMs = lastShownAtMs,
        firstResultOfferShown = firstResultOfferShown,
        shownOnce = shownOnce,
        uninvitedShownAtMs = uninvitedShownAtMs,
        pausedUntilMs = pausedUntilMs,
        sessionStartMs = sessionStartMs,
        shownThisSession = shownThisSession,
        recordingCount = recordingCount
    )

    private fun show(t: PaywallTrigger, e: Entitlements = free, s: PaywallState = fresh(), g: BillingGateway = on) =
        PaywallPolicy.shouldShow(t, g, e, s, now)

    @Test fun `nothing is ever shown when the build has nothing to sell`() {
        PaywallTrigger.entries.forEach { assertFalse(it.name, show(it, g = DisabledBillingGateway)) }
    }

    @Test fun `opening plans from settings always works`() {
        assertTrue(show(PaywallTrigger.SETTINGS))
        assertTrue(show(PaywallTrigger.SETTINGS, e = paid))
        assertTrue(show(PaywallTrigger.SETTINGS, s = fresh(lastShownAtMs = now - 1000, uninvitedShownAtMs = listOf(now - 1000), shownThisSession = true, pausedUntilMs = now + day)))
    }

    @Test fun `paying people are not interrupted`() {
        (uninvited + invited).forEach {
            assertFalse(it.name, show(it, e = paid))
        }
    }

    @Test fun `the first-result offer shows once`() {
        assertTrue(show(PaywallTrigger.FIRST_RESULT))
        assertFalse(show(PaywallTrigger.FIRST_RESULT, s = fresh(firstResultOfferShown = true)))
        assertFalse(show(PaywallTrigger.FIRST_RESULT, s = fresh(shownOnce = setOf(PaywallTrigger.FIRST_RESULT))))
    }

    @Test fun `the onboarding offer shows once ever and is not held back by the first minute`() {
        assertTrue(show(PaywallTrigger.ONBOARDING, s = fresh(sessionStartMs = now - 1000)))
        assertFalse(show(PaywallTrigger.ONBOARDING, s = fresh(shownOnce = setOf(PaywallTrigger.ONBOARDING))))
    }

    @Test fun `the weekly review offer shows once ever`() {
        assertTrue(show(PaywallTrigger.WEEKLY_REVIEW))
        assertFalse(show(PaywallTrigger.WEEKLY_REVIEW, s = fresh(shownOnce = setOf(PaywallTrigger.WEEKLY_REVIEW))))
    }

    @Test fun `one uninvited offer a week`() {
        val recent = fresh(uninvitedShownAtMs = listOf(now - 2 * day), firstResultOfferShown = true)
        assertFalse(show(PaywallTrigger.WEEKLY_REVIEW, s = recent))
        assertFalse(show(PaywallTrigger.SECOND_LOOK, s = fresh(uninvitedShownAtMs = listOf(now - 2 * day), recordingCount = 5, lastShownAtMs = now - 20 * day)))
        val old = fresh(uninvitedShownAtMs = listOf(now - 8 * day), firstResultOfferShown = true)
        assertTrue(show(PaywallTrigger.SECOND_LOOK, s = fresh(uninvitedShownAtMs = listOf(now - 8 * day), recordingCount = 5, lastShownAtMs = now - 20 * day)))
        assertTrue(show(PaywallTrigger.WEEKLY_REVIEW, s = old))
    }

    @Test fun `invited offers are not limited by the weekly cap or the session`() {
        val busy = fresh(uninvitedShownAtMs = listOf(now - 1000), shownThisSession = true, sessionStartMs = now - 1000)
        invited.forEach { assertTrue(it.name, show(it, s = busy)) }
    }

    @Test fun `no more than three uninvited offers in the first thirty days after the first`() {
        // Three shown within 30 days of the first (29, 22 and 15 days ago): the window is still open.
        val three = fresh(uninvitedShownAtMs = listOf(now - 29 * day, now - 22 * day, now - 15 * day))
        assertFalse(show(PaywallTrigger.WEEKLY_REVIEW, s = three))
        // Two within the window is still allowed.
        val two = fresh(uninvitedShownAtMs = listOf(now - 20 * day, now - 10 * day))
        assertTrue(show(PaywallTrigger.WEEKLY_REVIEW, s = two))
    }

    @Test fun `the thirty-day cap ends thirty days after the first uninvited offer`() {
        // The first was 60 days ago, so the window closed 30 days ago; the last was 46 days ago.
        val later = fresh(uninvitedShownAtMs = listOf(now - 60 * day, now - 53 * day, now - 46 * day))
        assertTrue(show(PaywallTrigger.SECOND_LOOK, s = fresh(uninvitedShownAtMs = later.uninvitedShownAtMs, recordingCount = 3, lastShownAtMs = now - 46 * day)))
    }

    @Test fun `never twice in one app session`() {
        assertFalse(show(PaywallTrigger.WEEKLY_REVIEW, s = fresh(shownThisSession = true)))
        assertFalse(show(PaywallTrigger.ONBOARDING, s = fresh(shownThisSession = true)))
    }

    @Test fun `no uninvited offer in the first sixty seconds after the app opened, except onboarding`() {
        assertFalse(show(PaywallTrigger.FIRST_RESULT, s = fresh(sessionStartMs = now - 30_000)))
        assertFalse(show(PaywallTrigger.WEEKLY_REVIEW, s = fresh(sessionStartMs = now - 59_999)))
        assertTrue(show(PaywallTrigger.FIRST_RESULT, s = fresh(sessionStartMs = now - 60_000)))
        assertTrue(show(PaywallTrigger.ONBOARDING, s = fresh(sessionStartMs = now - 1000)))
    }

    @Test fun `three dismissals in a row pause uninvited offers, not invited ones`() {
        val paused = fresh(pausedUntilMs = now + 30 * day)
        (uninvited).forEach { assertFalse(it.name, show(it, s = paused)) }
        assertTrue(show(PaywallTrigger.PREMIUM_ACTION, s = paused))
        assertTrue(show(PaywallTrigger.SETTINGS, s = paused))
        assertTrue(show(PaywallTrigger.WEEKLY_REVIEW, s = fresh(pausedUntilMs = now - 1)))
    }

    @Test fun `the third dismissal starts a thirty-day pause and the count starts again`() {
        assertEquals(PaywallPolicy.Dismissal(1, null), PaywallPolicy.afterDismissal(0, now))
        assertEquals(PaywallPolicy.Dismissal(2, null), PaywallPolicy.afterDismissal(1, now))
        assertEquals(PaywallPolicy.Dismissal(0, now + 30 * day), PaywallPolicy.afterDismissal(2, now))
    }

    @Test fun `a heads-up about usage never pops up`() {
        assertFalse(show(PaywallTrigger.USAGE_NEAR_LIMIT))
        assertFalse(show(PaywallTrigger.USAGE_NEAR_LIMIT, s = fresh(firstResultOfferShown = true, sessionStartMs = now - 10 * day)))
    }

    @Test fun `second look needs three recordings, a quiet fortnight and no pause`() {
        val quietFortnight = now - 15 * day
        assertFalse(show(PaywallTrigger.SECOND_LOOK, s = fresh(recordingCount = 2, lastShownAtMs = quietFortnight)))
        assertFalse(show(PaywallTrigger.SECOND_LOOK, s = fresh(recordingCount = 3, lastShownAtMs = now - 10 * day)))
        assertFalse(show(PaywallTrigger.SECOND_LOOK, s = fresh(recordingCount = 3, lastShownAtMs = quietFortnight, pausedUntilMs = now + day)))
        assertTrue(show(PaywallTrigger.SECOND_LOOK, s = fresh(recordingCount = 3, lastShownAtMs = quietFortnight)))
        assertTrue(show(PaywallTrigger.SECOND_LOOK, s = fresh(recordingCount = 3, lastShownAtMs = 0)))
    }

    @Test fun `invited moments are always allowed for free users`() {
        assertTrue(show(PaywallTrigger.PREMIUM_ACTION, s = fresh(uninvitedShownAtMs = listOf(now - 1000), shownThisSession = true)))
        assertTrue(show(PaywallTrigger.USAGE_EXHAUSTED, s = fresh(pausedUntilMs = now + day)))
        assertTrue(show(PaywallTrigger.CHURCH))
    }

    @Test fun `an unknown trigger name opens plans as if from settings`() {
        assertTrue(PaywallTrigger.parse("nonsense") == PaywallTrigger.SETTINGS)
        assertTrue(PaywallTrigger.parse(null) == PaywallTrigger.SETTINGS)
    }

    @Test fun `exactly the five named triggers are uninvited`() {
        assertEquals(
            setOf(PaywallTrigger.FIRST_RESULT, PaywallTrigger.ONBOARDING, PaywallTrigger.WEEKLY_REVIEW, PaywallTrigger.SECOND_LOOK, PaywallTrigger.USAGE_NEAR_LIMIT),
            PaywallTrigger.entries.filter { it.uninvited }.toSet()
        )
    }

    @Test fun `production is the default and enforces the paywall`() {
        assertTrue(PaywallPolicy.shouldShow(PaywallTrigger.FIRST_RESULT, on, free, PaywallState(), now))
        assertFalse(PaywallPolicy.shouldShow(PaywallTrigger.FIRST_RESULT, on, free, PaywallState(), now, TieringMode.CLOSED_TESTING))
    }

    @Test fun `closed testing mode suppresses unasked paywalls but allows opening from settings`() {
        assertFalse(PaywallPolicy.shouldShow(PaywallTrigger.FIRST_RESULT, on, free, PaywallState(), now, TieringMode.CLOSED_TESTING))
        assertFalse(PaywallPolicy.shouldShow(PaywallTrigger.PREMIUM_ACTION, on, free, PaywallState(), now, TieringMode.CLOSED_TESTING))
        assertTrue(PaywallPolicy.shouldShow(PaywallTrigger.SETTINGS, on, free, PaywallState(), now, TieringMode.CLOSED_TESTING))
    }
}
