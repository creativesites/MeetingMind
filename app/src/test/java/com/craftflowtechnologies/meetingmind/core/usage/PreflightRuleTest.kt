package com.craftflowtechnologies.meetingmind.core.usage

import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreflightRuleTest {
    private val min = 60_000L

    private fun facts(
        minutes: Long,
        cloud: Boolean = true,
        closed: Boolean = false,
        left: Long? = 200L,
        onFree: Boolean = false
    ) = PreflightFacts(durationMs = minutes * min, cloudWouldBeUsed = cloud, closedTesting = closed, minutesLeft = left, onFree = onFree)

    private val defaults = AiRoutingPrefs()

    // --- when the pre-flight is shown ---

    @Test fun `shown for a long job that needs more than is left`() {
        assertTrue(PreflightRule.shouldAsk(facts(48, left = 18), defaults))
    }

    @Test fun `shown for a long job on Free even when the minutes would fit`() {
        assertTrue(PreflightRule.shouldAsk(facts(30, left = 200, onFree = true), defaults))
    }

    @Test fun `not shown for a long job that fits on a paid plan`() {
        assertFalse(PreflightRule.shouldAsk(facts(30, left = 200, onFree = false), defaults))
    }

    @Test fun `not shown at exactly 20 minutes, only over 20`() {
        assertFalse(PreflightRule.shouldAsk(facts(20, left = 1, onFree = true), defaults))
        assertTrue(PreflightRule.shouldAsk(facts(21, left = 1, onFree = true), defaults))
    }

    @Test fun `not shown when managed cloud AI would not be used`() {
        assertFalse(PreflightRule.shouldAsk(facts(48, cloud = false, left = 1), defaults))
    }

    @Test fun `not shown in closed testing all-access`() {
        assertFalse(PreflightRule.shouldAsk(facts(48, closed = true, left = 1, onFree = true), defaults))
    }

    @Test fun `not shown when asking before long jobs is off`() {
        assertFalse(PreflightRule.shouldAsk(facts(48, left = 1), defaults.copy(askBeforeLong = false)))
    }

    @Test fun `not shown when a long-recording choice is remembered`() {
        assertFalse(PreflightRule.shouldAsk(facts(48, left = 1), defaults.copy(longRecordingChoice = ProcessingChoice.HYBRID)))
    }

    @Test fun `not shown when the meter has not said how much is left`() {
        assertFalse(PreflightRule.shouldAsk(facts(48, left = null, onFree = true), defaults))
    }

    // --- what each choice routes to ---

    @Test fun `cloud routes both transcription and writing to the cloud when allowed`() {
        assertEquals(ProcessingRoute(ProcessingProfile.INTERNET, ProcessingProfile.INTERNET), ProcessingChoice.CLOUD.route(true))
    }

    @Test fun `hybrid transcribes on the phone and writes in the cloud`() {
        assertEquals(ProcessingRoute(ProcessingProfile.OFFLINE, ProcessingProfile.INTERNET), ProcessingChoice.HYBRID.route(true))
        assertTrue(ProcessingChoice.HYBRID.route(true).usesCloud)
    }

    @Test fun `phone never reaches the cloud`() {
        val r = ProcessingChoice.PHONE.route(true)
        assertEquals(ProcessingRoute(ProcessingProfile.OFFLINE, ProcessingProfile.OFFLINE), r)
        assertFalse(r.usesCloud)
    }

    @Test fun `no choice can use the cloud when cloud is not allowed`() {
        ProcessingChoice.values().forEach { assertFalse(it.route(false).usesCloud) }
    }

    // --- the default with no choice made ---

    @Test fun `a short recording on Free goes to the phone`() {
        val f = facts(4, left = 18, onFree = true)
        assertEquals(ProcessingChoice.PHONE, PreflightRule.defaultChoice(f, defaults))
    }

    @Test fun `the short-on-phone rule can be turned off`() {
        val f = facts(4, left = 18, onFree = true)
        assertEquals(ProcessingChoice.CLOUD, PreflightRule.defaultChoice(f, defaults.copy(shortOnPhone = false)))
    }

    @Test fun `a short recording on a paid plan stays in the cloud`() {
        assertEquals(ProcessingChoice.CLOUD, PreflightRule.defaultChoice(facts(4, onFree = false), defaults))
    }

    @Test fun `exactly 5 minutes on Free is not short`() {
        assertEquals(ProcessingChoice.CLOUD, PreflightRule.defaultChoice(facts(5, onFree = true), defaults))
    }

    @Test fun `a long recording takes the remembered choice`() {
        val prefs = defaults.copy(longRecordingChoice = ProcessingChoice.PHONE)
        assertEquals(ProcessingChoice.PHONE, PreflightRule.defaultChoice(facts(48, left = 1), prefs))
    }

    @Test fun `without cloud allowed the default is the phone`() {
        assertEquals(ProcessingChoice.PHONE, PreflightRule.defaultChoice(facts(48, cloud = false), defaults))
    }

    // --- facts from the live meter ---

    @Test fun `facts read minutes left and Free from the usage snapshot`() {
        val usage = UsageState(known = true, plan = "free", audioUsedSeconds = 12 * 60, audioLimitSeconds = 30 * 60)
        val f = PreflightRule.facts(usage, closedTesting = false, cloudWouldBeUsed = true, durationMs = 48 * min)
        assertEquals(18L, f.minutesLeft)
        assertTrue(f.onFree)
        assertEquals(48L, f.minutes)
    }

    @Test fun `closed testing is never on Free and never asks`() {
        val usage = UsageState(known = true, plan = "free", audioUsedSeconds = 0, audioLimitSeconds = 30 * 60)
        val f = PreflightRule.facts(usage, closedTesting = true, cloudWouldBeUsed = true, durationMs = 48 * min)
        assertFalse(f.onFree)
        assertFalse(PreflightRule.shouldAsk(f, defaults))
    }

    @Test fun `an unknown meter gives no minutes left, so no pre-flight`() {
        val f = PreflightRule.facts(UsageState(), closedTesting = false, cloudWouldBeUsed = true, durationMs = 48 * min)
        assertEquals(null, f.minutesLeft)
        assertFalse(f.onFree)
        assertFalse(PreflightRule.shouldAsk(f, defaults))
    }

    @Test fun `minutes round up`() {
        assertEquals(49L, PreflightRule.minutesOf(48 * min + 10_000))
        assertEquals(0L, PreflightRule.minutesOf(0))
    }

    @Test fun `a long recording nobody was asked about, with too few minutes, has the phone listen and the cloud write`() {
        assertEquals(ProcessingChoice.HYBRID, PreflightRule.defaultChoice(facts(48, left = 18, onFree = true), defaults))
    }

    @Test fun `a recording that fits stays in the cloud by default`() {
        assertEquals(ProcessingChoice.CLOUD, PreflightRule.defaultChoice(facts(30, left = 200), defaults))
    }

    @Test fun `closed testing never falls back to hybrid`() {
        assertEquals(ProcessingChoice.CLOUD, PreflightRule.defaultChoice(facts(48, closed = true, left = 1), defaults))
    }
}
