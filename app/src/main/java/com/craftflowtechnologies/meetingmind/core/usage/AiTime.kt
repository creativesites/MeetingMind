package com.craftflowtechnologies.meetingmind.core.usage

import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/*
 * Glow, the AI time meter (founder approval 2026-12-02; design: design/ai-meter/, canvas "MeetingMind: AI meter").
 *
 * One glass orb of liquid light in the home header, where the home switcher was. Its level is the AI time left,
 * its colour says how comfortable that is ([GlowMood]), and it moves only while cloud AI is working ([AiActivity]).
 * Tapping it opens "Your AI time". Everything here is plain data; the orb and sheets draw it.
 *
 * Two meters come from the managed service (ai/cloud/UsageMeter, X-Usage-* headers): Listening (cloud
 * transcription seconds) and Thinking (AI actions: asks, summaries, lessons, follow-ups). Free is 30 min and
 * 30 actions a calendar month; Pro 30 h and 400 (server/gemini-proxy/logic.js), times 1.5 during a founder boost.
 * On-phone AI never counts.
 */

/** How comfortable the time left is. Picks the orb's colour and motion. */
enum class GlowMood {
    /** More than half left (teal, still). */
    PLENTY,
    /** 20–50 % left (amber). */
    LOW,
    /** Under 20 % (coral, a soft pulse). */
    NEARLY_OUT,
    /** Nothing left this period (empty glass, dashed). */
    RESTING,
    /** A paid plan: hours, indigo. */
    PRO,
    /** Closed testing: everything unlocked, nothing drains (gold). */
    TESTING,
    /** The service hasn't told us yet (first launch, offline, or no managed route). Quiet outline. */
    UNKNOWN
}

/** Everything Glow shows, for one moment. */
data class AiTime(
    val mood: GlowMood,
    /** 0..1: the fuller-used of the two meters, so the orb never looks fuller than the tightest allowance. */
    val fractionLeft: Float,
    val listeningUsedSeconds: Long,
    val listeningLimitSeconds: Long,
    val thinkingUsed: Long,
    val thinkingLimit: Long,
    /** "Free", "Pro", "Church"… */
    val planLabel: String,
    val isPaid: Boolean,
    /** When the allowance refills (start of next UTC month); 0 when unknown. */
    val refillsAtMs: Long,
    val founderUntilMs: Long?,
    val known: Boolean
) {
    val listeningLeftSeconds: Long get() = (listeningLimitSeconds - listeningUsedSeconds).coerceAtLeast(0)
    val thinkingLeft: Long get() = (thinkingLimit - thinkingUsed).coerceAtLeast(0)
    val minutesLeft: Long get() = listeningLeftSeconds / 60

    /** The orb's short label: minutes on Free ("18"), hours on paid plans ("24h"), "" when unknown or testing. */
    val orbLabel: String
        get() = when (mood) {
            GlowMood.UNKNOWN -> "AI"
            GlowMood.TESTING -> ""
            GlowMood.PRO -> "${listeningLeftSeconds / 3600}h"
            else -> minutesLeft.toString()
        }

    /** What TalkBack reads for the header orb. */
    val spoken: String
        get() = when (mood) {
            GlowMood.UNKNOWN -> "AI time. Open details"
            GlowMood.TESTING -> "AI time: no limit while testing. Open details"
            GlowMood.RESTING -> "AI time used up until it refills. Open details"
            GlowMood.PRO -> "${listeningLeftSeconds / 3600} hours of AI time left. Open details"
            else -> "$minutesLeft ${if (minutesLeft == 1L) "minute" else "minutes"} of AI time left. Open details"
        }

    companion object {
        const val LOW_BELOW = 0.5f
        const val NEARLY_OUT_BELOW = 0.2f

        /** Builds Glow's state. Pure: pass the clock and the closed-testing flag. */
        fun from(usage: UsageState, closedTesting: Boolean, nowMs: Long): AiTime {
            val paid = usage.plan.lowercase() !in setOf("", "free")
            val fraction = (1.0 - usage.fraction).coerceIn(0.0, 1.0).toFloat()
            val mood = when {
                closedTesting -> GlowMood.TESTING
                !usage.known && !usage.exhausted -> GlowMood.UNKNOWN
                usage.atLimit -> GlowMood.RESTING
                paid -> GlowMood.PRO
                fraction < NEARLY_OUT_BELOW -> GlowMood.NEARLY_OUT
                fraction < LOW_BELOW -> GlowMood.LOW
                else -> GlowMood.PLENTY
            }
            return AiTime(
                mood = mood,
                fractionLeft = when (mood) {
                    GlowMood.TESTING -> 1f
                    GlowMood.RESTING -> 0f
                    GlowMood.UNKNOWN -> 0f
                    else -> fraction
                },
                listeningUsedSeconds = usage.audioUsedSeconds,
                listeningLimitSeconds = usage.audioLimitSeconds,
                thinkingUsed = usage.actionsUsed,
                thinkingLimit = usage.actionsLimit,
                planLabel = planLabel(usage.plan),
                isPaid = paid,
                refillsAtMs = usage.periodEndMs,
                founderUntilMs = usage.founderUntilMs?.takeIf { it > nowMs },
                known = usage.known
            )
        }

        fun planLabel(plan: String): String = when (plan.lowercase()) {
            "", "free" -> "Free"
            "byok" -> "Your key"
            "pro" -> "Pro"
            "pro_plus" -> "Pro+"
            "church" -> "Church"
            else -> plan.replaceFirstChar { it.uppercase() }
        }
    }
}

/** A cloud job that is running now, so Glow can ripple and the home can say what it's doing. */
data class ActiveAiJob(
    /** "Writing notes for Acme kickoff". */
    val title: String,
    /** Rough minutes it will use, when known ("Using about 4 min of AI time"). */
    val estimatedMinutes: Int? = null,
    val noteId: String? = null
)

/** What cloud AI is doing right now. The processing pipeline and other cloud callers set and clear it. */
object AiActivity {
    private val _job = MutableStateFlow<ActiveAiJob?>(null)
    val job: StateFlow<ActiveAiJob?> = _job.asStateFlow()

    fun start(job: ActiveAiJob) { _job.value = job }
    fun finish() { _job.value = null }
}
