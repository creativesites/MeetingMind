package com.craftflowtechnologies.meetingmind.core.usage

import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Glow's state, built from the service's usage. Pure: the clock and the closed-testing flag are passed in. */
class AiTimeTest {
    private val now = 1_765_000_000_000L
    private val refill = 1_767_225_600_000L

    /** A Free plan: 30 minutes of cloud time a month, 30 AI actions. */
    private fun free(usedMinutes: Long, actionsUsed: Long = 0) = UsageState(
        known = true, plan = "free",
        audioUsedSeconds = usedMinutes * 60, audioLimitSeconds = 30 * 60,
        actionsUsed = actionsUsed, actionsLimit = 30, periodEndMs = refill
    )

    private fun from(usage: UsageState, testing: Boolean = false) = AiTime.from(usage, testing, now)

    @Test fun `plenty left is teal, a fraction of what is left, and the minutes`() {
        val t = from(free(12))
        assertEquals(GlowMood.PLENTY, t.mood)
        assertEquals(0.6f, t.fractionLeft, 0.001f)
        assertEquals("18", t.orbLabel)
        assertEquals("18 minutes of AI time left. Open details", t.spoken)
        assertEquals("Free", t.planLabel)
        assertEquals(refill, t.refillsAtMs)
    }

    @Test fun `exactly half left still counts as plenty`() {
        assertEquals(GlowMood.PLENTY, from(free(15)).mood)
    }

    @Test fun `under half left is low, amber`() {
        val t = from(free(18))
        assertEquals(GlowMood.LOW, t.mood)
        assertEquals(0.4f, t.fractionLeft, 0.001f)
        assertEquals("12", t.orbLabel)
    }

    @Test fun `exactly a fifth left is still low, under a fifth is nearly out`() {
        assertEquals(GlowMood.LOW, from(free(24)).mood)
        val nearly = from(free(27))
        assertEquals(GlowMood.NEARLY_OUT, nearly.mood)
        assertEquals("3", nearly.orbLabel)
    }

    @Test fun `the fuller of the two meters decides, so thinking can drain the orb`() {
        val t = from(free(0, actionsUsed = 27))
        assertEquals(GlowMood.NEARLY_OUT, t.mood)
        assertEquals(3L, t.thinkingLeft)
        assertEquals(30L, t.minutesLeft)
    }

    @Test fun `no minutes left is resting, empty, until the refill`() {
        val t = from(free(30))
        assertEquals(GlowMood.RESTING, t.mood)
        assertEquals(0f, t.fractionLeft, 0f)
        assertEquals("0", t.orbLabel)
        assertEquals("AI time used up until it refills. Open details", t.spoken)
    }

    @Test fun `the service refusing a request is resting even when the meter says otherwise`() {
        val t = from(UsageState(known = false, exhausted = true))
        assertEquals(GlowMood.RESTING, t.mood)
    }

    /** Before the service answers, the orb is a calm full orb labelled "AI" (never a blank disc; founder, 2026-12-03). */
    @Test fun `before the service answers the orb is unknown, quiet and labelled AI`() {
        val t = from(UsageState())
        assertEquals(GlowMood.UNKNOWN, t.mood)
        assertEquals(0f, t.fractionLeft, 0f)
        assertEquals("AI", t.orbLabel)
        assertEquals("AI time. Open details", t.spoken)
        assertTrue(!t.known)
    }

    @Test fun `a paid plan shows hours, indigo`() {
        val t = from(UsageState(known = true, plan = "pro", audioUsedSeconds = 36_000, audioLimitSeconds = 108_000, actionsLimit = 400))
        assertEquals(GlowMood.PRO, t.mood)
        assertEquals(2f / 3f, t.fractionLeft, 0.001f)
        assertEquals("20h", t.orbLabel)
        assertEquals("20 hours of AI time left. Open details", t.spoken)
        assertEquals("Pro", t.planLabel)
        assertTrue(t.isPaid)
    }

    @Test fun `a paid plan with its hours used up is resting`() {
        val t = from(UsageState(known = true, plan = "pro", audioUsedSeconds = 108_000, audioLimitSeconds = 108_000))
        assertEquals(GlowMood.RESTING, t.mood)
    }

    @Test fun `closed testing is gold and full, whatever the usage says`() {
        val t = AiTime.from(free(30), closedTesting = true, nowMs = now)
        assertEquals(GlowMood.TESTING, t.mood)
        assertEquals(1f, t.fractionLeft, 0f)
        assertEquals("", t.orbLabel)
        assertEquals("AI time: no limit while testing. Open details", t.spoken)
        assertEquals(GlowMood.TESTING, AiTime.from(UsageState(), closedTesting = true, nowMs = now).mood)
    }

    @Test fun `one minute left is singular`() {
        assertEquals("1 minute of AI time left. Open details", from(free(29)).spoken)
    }

    @Test fun `plan labels read as people name them`() {
        assertEquals("Free", AiTime.planLabel(""))
        assertEquals("Free", AiTime.planLabel("free"))
        assertEquals("Your key", AiTime.planLabel("byok"))
        assertEquals("Pro+", AiTime.planLabel("pro_plus"))
        assertEquals("Church", AiTime.planLabel("church"))
        assertEquals("Team", AiTime.planLabel("team"))
    }

    @Test fun `a founder boost is kept only while it runs`() {
        val running = AiTime.from(UsageState(known = true, founderUntilMs = now + 1_000), false, now)
        assertEquals(now + 1_000, running.founderUntilMs)
        val over = AiTime.from(UsageState(known = true, founderUntilMs = now - 1), false, now)
        assertNull(over.founderUntilMs)
    }
}
