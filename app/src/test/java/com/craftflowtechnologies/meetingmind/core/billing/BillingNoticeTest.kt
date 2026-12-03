package com.craftflowtechnologies.meetingmind.core.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BillingNoticeTest {
    private val now = 1_000_000L

    @Test fun `a payment in grace period shows the payment problem notice`() {
        val notice = BillingNotice.of(Entitlements(Plan.PRO, EntitlementState.GRACE, now + 1000, true, now))
        assertEquals(BillingNotice.Kind.PAYMENT_PROBLEM, notice?.kind)
        assertEquals("There's a problem with your payment. Fix it in Google Play to keep Pro.", notice?.text)
    }

    @Test fun `every other state shows nothing`() {
        EntitlementState.entries.filter { it != EntitlementState.GRACE }.forEach { state ->
            assertNull(state.name, BillingNotice.of(Entitlements(Plan.PRO, state, now + 1000, true, now)))
        }
        assertNull(BillingNotice.of(Entitlements()))
    }
}
