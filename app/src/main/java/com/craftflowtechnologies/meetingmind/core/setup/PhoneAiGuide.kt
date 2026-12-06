package com.craftflowtechnologies.meetingmind.core.setup

import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the home guide shows. One composable places it on every home style. */
enum class GuideLevel {
    /** Nothing: everything is ready, or the person asked it to step aside. */
    NONE,
    /** One quiet progress line while models download. */
    PROGRESS,
    /** Internet mode with allowance left: a tiny "Offline backup 1/3" chip. */
    CHIP,
    /** Something is missing for this phone to work on its own: a slim card. */
    CARD,
    /** Internet mode, most of the allowance used: get the backup on Wi-Fi before it runs out. */
    NEAR_LIMIT,
    /** The allowance is used up and the phone can't take over yet. Stays at the top until it can. */
    TAKEOVER,
    /** The allowance is used up and the phone has taken over: said once a period. */
    SWITCHED
}

/** What the person told the guide, kept in preferences. Tags are per allowance period. */
data class GuideMemory(
    /** The Internet-mode chip was closed for good (until the allowance gets near its limit). */
    val chipHidden: Boolean = false,
    /** Later on the card: hidden until this time. */
    val snoozedUntilMs: Long = 0L,
    /** Later on the near-limit card, for this period. */
    val nearLimitSeenTag: String? = null,
    /** OK on the switched notice, for this period. */
    val switchedSeenTag: String? = null,
    /** Later on the takeover: it shrinks to the chip until this time, then comes back. */
    val takeoverShrunkUntilMs: Long = 0L
)

/**
 * The home guide's brain. Pure, so every home and Settings agree, and tests can pin every state.
 * Founder brief (2026-12-03): Internet mode stays quiet (a tiny chip, or nothing); it speaks up at
 * 80% of the allowance; when the allowance runs out it takes over until the phone can do the work.
 */
object PhoneAiGuide {
    const val DAY_MS = 24L * 60 * 60 * 1000
    const val SHRINK_MS = 6L * 60 * 60 * 1000

    fun level(setup: SetupState, usage: UsageState, memory: GuideMemory, nowMs: Long): GuideLevel {
        val tag = periodTag(usage)
        if (setup.profile.requiresNetwork && usage.atLimit) {
            return when {
                setup.offlineReady -> if (memory.switchedSeenTag == tag) GuideLevel.NONE else GuideLevel.SWITCHED
                nowMs < memory.takeoverShrunkUntilMs -> GuideLevel.CHIP
                else -> GuideLevel.TAKEOVER
            }
        }
        if (setup.offlineReady) return GuideLevel.NONE
        if (setup.downloading) return GuideLevel.PROGRESS
        if (setup.internetReady) {
            return when {
                usage.nearLimit && memory.nearLimitSeenTag != tag -> GuideLevel.NEAR_LIMIT
                memory.chipHidden -> GuideLevel.NONE
                else -> GuideLevel.CHIP
            }
        }
        return if (nowMs < memory.snoozedUntilMs) GuideLevel.NONE else GuideLevel.CARD
    }

    /** Later on the card: three days, or one when Hearing itself is missing (nothing becomes a note without it). */
    fun snoozeUntil(setup: SetupState, nowMs: Long): Long =
        nowMs + if (setup.part(SetupPart.HEAR).installed) 3 * DAY_MS else DAY_MS

    fun shrinkUntil(nowMs: Long): Long = nowMs + SHRINK_MS

    fun periodTag(usage: UsageState): String = usage.periodEndMs.toString()

    /** "1 Jan", or empty when the service hasn't said. */
    fun resetDate(usage: UsageState, locale: Locale = Locale.getDefault()): String =
        if (usage.periodEndMs <= 0L) "" else SimpleDateFormat("d MMM", locale).format(Date(usage.periodEndMs))

    private fun until(usage: UsageState, locale: Locale) = resetDate(usage, locale).let { if (it.isBlank()) "" else " until $it" }

    fun chipText(setup: SetupState): String = "Offline backup ${setup.doneCount}/${setup.parts.size}"

    fun nearLimitTitle(usage: UsageState): String =
        if (usage.audioLimitSeconds > 0) "${usage.audioUsedSeconds / 60} of ${usage.audioLimitSeconds / 60} cloud minutes used"
        else "Most of this month's cloud allowance is used"

    fun nearLimitBody(): String = "Get the offline backup on Wi-Fi now, so nothing stops when it runs out."

    fun takeoverTitle(usage: UsageState, locale: Locale = Locale.getDefault()): String =
        "Your cloud allowance is used up${until(usage, locale)}"

    fun takeoverBody(setup: SetupState): String = if (setup.part(SetupPart.HEAR).installed) {
        "Your phone can keep going, privately and for free. It already hears; it needs ${setup.missingTitles} to write your notes."
    } else {
        "Your phone can keep going, privately and for free. It needs ${setup.missingTitles}."
    }

    fun switchedText(usage: UsageState, locale: Locale = Locale.getDefault()): String =
        "Cloud allowance used up${until(usage, locale)}. Recordings now finish on this phone."

    /** The subtitle of "Your phone's AI" in Settings. */
    fun settingsSubtitle(setup: SetupState?): String = when {
        setup == null -> "Checking what is on this phone"
        setup.offlineReady -> "All set on this phone"
        setup.downloading -> "Getting ready… ${(setup.progress * 100).toInt()}%"
        else -> "${setup.doneCount} of ${setup.parts.size} ready · ${setup.missing.first().part.title} needed"
    }

    /** The one button: "Get the rest · 1.6 GB", "Set up my phone · 2.3 GB". */
    fun actionLabel(level: GuideLevel, setup: SetupState): String {
        val size = SetupGuide.formatBytes(setup.remainingBytes)
        return when (level) {
            GuideLevel.TAKEOVER -> "Set up my phone · $size"
            GuideLevel.NEAR_LIMIT -> "Get it on Wi-Fi · $size"
            else -> if (setup.doneCount == 0) "Get all three · $size" else "Get the rest · $size"
        }
    }
}
