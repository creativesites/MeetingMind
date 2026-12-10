package com.craftflowtechnologies.meetingmind.ai.work

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class DropAllowanceTest {
    private val zone = ZoneOffset.UTC
    private val dec = "2026-12"
    private val jan = "2027-01"

    @Test fun monthKeyFollowsTheZone() {
        // 2026-12-31T23:30 UTC is still December in UTC, and January in UTC+1.
        val lateDecember = java.time.Instant.parse("2026-12-31T23:30:00Z").toEpochMilli()
        assertEquals(dec, DropAllowance.monthOf(lateDecember, ZoneOffset.UTC))
        assertEquals(jan, DropAllowance.monthOf(lateDecember, ZoneOffset.ofHours(1)))
    }

    @Test fun freePlanGetsFiftyPastesAMonth() {
        var tally = DropTally(dec, 0)
        repeat(DropAllowance.FREE_PER_MONTH) {
            assertTrue(DropAllowance.mayUseCloud(unlimited = false, stored = tally, month = dec))
            tally = DropAllowance.spend(tally, dec, unlimited = false)
        }
        assertEquals(DropAllowance.FREE_PER_MONTH, tally.used)
        assertFalse(DropAllowance.mayUseCloud(unlimited = false, stored = tally, month = dec))
        assertEquals(0, DropAllowance.remaining(tally, dec))
    }

    @Test fun fiftyIsTheFreeLimit() {
        assertEquals(50, DropAllowance.FREE_PER_MONTH)
    }

    @Test fun theCounterResetsInANewMonth() {
        val used = DropTally(dec, DropAllowance.FREE_PER_MONTH)
        assertFalse(DropAllowance.mayUseCloud(false, used, dec))
        assertTrue(DropAllowance.mayUseCloud(false, used, jan))
        assertEquals(DropTally(jan, 0), DropAllowance.forMonth(used, jan))
        assertEquals(DropTally(jan, 1), DropAllowance.spend(used, jan, unlimited = false))
    }

    @Test fun unlimitedPlansAreNeverCountedOrStopped() {
        val used = DropTally(dec, DropAllowance.FREE_PER_MONTH)
        assertTrue(DropAllowance.mayUseCloud(unlimited = true, stored = used, month = dec))
        assertEquals(used, DropAllowance.spend(used, dec, unlimited = true))
    }

    @Test fun proOrClosedTestingIsUnlimited() {
        assertTrue(DropAllowance.unlimited(canDeepSynthesis = true, closedTesting = false))
        assertTrue(DropAllowance.unlimited(canDeepSynthesis = false, closedTesting = true))
        assertFalse(DropAllowance.unlimited(canDeepSynthesis = false, closedTesting = false))
    }

    @Test fun aSpendOnlyTouchesTheCurrentMonth() {
        // An old month's count is replaced, not carried into this one.
        assertEquals(DropTally(jan, 1), DropAllowance.spend(DropTally(dec, 2), jan, unlimited = false))
    }
}
