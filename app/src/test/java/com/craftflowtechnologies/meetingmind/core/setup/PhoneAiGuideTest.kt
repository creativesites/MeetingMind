package com.craftflowtechnologies.meetingmind.core.setup

import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PhoneAiGuideTest {
    private val now = 1_000_000_000_000L
    private val everything = SetupPart.entries.flatMap { SetupGuide.modelsFor(it, 8f) }.map { it.id }.toSet()
    private val hearingOnly = SetupGuide.modelsFor(SetupPart.HEAR, 8f).map { it.id }.toSet()

    private fun setup(have: Set<String>, internet: Boolean = false) = SetupGuide.compute(
        8f, { it in have },
        profile = if (internet) ProcessingProfile.INTERNET else ProcessingProfile.OFFLINE,
        hasGeminiKey = internet
    )

    private val fine = UsageState(known = true, audioUsedSeconds = 10 * 60, audioLimitSeconds = 100 * 60, periodEndMs = now + 5 * PhoneAiGuide.DAY_MS)
    private val near = fine.copy(audioUsedSeconds = 85 * 60)
    private val out = fine.copy(audioUsedSeconds = 100 * 60, exhausted = true)

    private fun level(s: SetupState, u: UsageState = UsageState(), m: GuideMemory = GuideMemory()) = PhoneAiGuide.level(s, u, m, now)

    @Test fun `ready on this phone shows nothing`() {
        assertEquals(GuideLevel.NONE, level(setup(everything)))
        assertEquals(GuideLevel.NONE, level(setup(everything, internet = true), fine))
    }

    @Test fun `one speech model alone still gets the card`() {
        assertEquals(GuideLevel.CARD, level(setup(hearingOnly)))
    }

    @Test fun `later hides the card, for a day when Hearing is missing and three days otherwise`() {
        val none = setup(emptySet())
        val until = PhoneAiGuide.snoozeUntil(none, now)
        assertEquals(now + PhoneAiGuide.DAY_MS, until)
        assertEquals(GuideLevel.NONE, level(none, m = GuideMemory(snoozedUntilMs = until)))
        assertEquals(now + 3 * PhoneAiGuide.DAY_MS, PhoneAiGuide.snoozeUntil(setup(hearingOnly), now))
    }

    @Test fun `internet mode is a tiny chip that can be hidden`() {
        val s = setup(emptySet(), internet = true)
        assertEquals(GuideLevel.CHIP, level(s, fine))
        assertEquals(GuideLevel.NONE, level(s, fine, GuideMemory(chipHidden = true)))
        assertEquals("Offline backup 0/3", PhoneAiGuide.chipText(s))
    }

    @Test fun `near the limit the chip becomes a card, once a period, even when hidden`() {
        val s = setup(emptySet(), internet = true)
        assertEquals(GuideLevel.NEAR_LIMIT, level(s, near, GuideMemory(chipHidden = true)))
        assertEquals(GuideLevel.CHIP, level(s, near, GuideMemory(nearLimitSeenTag = PhoneAiGuide.periodTag(near))))
        assertEquals("85 of 100 cloud minutes used", PhoneAiGuide.nearLimitTitle(near))
    }

    @Test fun `used up and not ready takes over, even over a hidden chip and while downloading`() {
        val s = setup(hearingOnly, internet = true)
        assertEquals(GuideLevel.TAKEOVER, level(s, out, GuideMemory(chipHidden = true, snoozedUntilMs = now + PhoneAiGuide.DAY_MS)))
        assertEquals(GuideLevel.CHIP, level(s, out, GuideMemory(takeoverShrunkUntilMs = PhoneAiGuide.shrinkUntil(now))))
        assertTrue(PhoneAiGuide.takeoverBody(s).contains("It already hears; it needs Who spoke and Thinking"))
    }

    @Test fun `used up and ready says so once`() {
        val s = setup(everything, internet = true)
        assertEquals(GuideLevel.SWITCHED, level(s, out))
        assertEquals(GuideLevel.NONE, level(s, out, GuideMemory(switchedSeenTag = PhoneAiGuide.periodTag(out))))
    }

    @Test fun `in offline mode the allowance doesn't matter`() {
        assertEquals(GuideLevel.CARD, level(setup(hearingOnly), out))
    }

    @Test fun `downloading is one quiet line`() {
        val parakeet = ModelCatalog.parakeetTdtV3Int8
        val s = SetupGuide.compute(8f, { it == ModelCatalog.sileroVad.id }, mapOf(parakeet.id to DownloadProgress(1, parakeet.sizeBytes, running = true)))
        assertEquals(GuideLevel.PROGRESS, level(s))
    }

    @Test fun `the reset date reads like a person says it`() {
        val u = UsageState(known = true, periodEndMs = 1_767_225_600_000L) // 1 Jan 2026, 00:00 UTC
        val d = PhoneAiGuide.resetDate(u, Locale.UK)
        assertTrue(d, d == "1 Jan" || d == "31 Dec")
        assertEquals("", PhoneAiGuide.resetDate(UsageState(), Locale.UK))
    }
}
