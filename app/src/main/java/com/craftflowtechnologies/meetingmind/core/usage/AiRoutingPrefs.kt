package com.craftflowtechnologies.meetingmind.core.usage

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState

/*
 * Where a meeting's processing runs, chosen per meeting in the pre-flight ("How should we make your notes?").
 *
 * - [CLOUD]: transcription and notes in the cloud (the default when managed cloud AI is available).
 * - [HYBRID]: "Phone listens, cloud writes". Transcription on this phone, notes in the cloud. Counts as AI
 *   actions only; listening minutes are untouched.
 * - [PHONE]: everything on this phone.
 *
 * The choice is applied through [route], which turns it into the two [ProcessingProfile]s the pipeline already
 * understands: one for transcription, one for writing. Cloud is only ever used when [cloudAllowed] is true, which
 * is the caller's answer after WorkPrivacy and the Internet-mode setting.
 */
enum class ProcessingChoice(val label: String) {
    CLOUD("All in the cloud"),
    HYBRID("Phone listens, cloud writes"),
    PHONE("All on this phone")
}

/** Which engine does each part of one meeting's processing. */
data class ProcessingRoute(val transcription: ProcessingProfile, val writing: ProcessingProfile) {
    /** True when anything in this run goes to the managed cloud. */
    val usesCloud: Boolean get() = transcription == ProcessingProfile.INTERNET || writing == ProcessingProfile.INTERNET
}

fun ProcessingChoice.route(cloudAllowed: Boolean): ProcessingRoute {
    val cloud = if (cloudAllowed) ProcessingProfile.INTERNET else ProcessingProfile.OFFLINE
    return when (this) {
        ProcessingChoice.CLOUD -> ProcessingRoute(transcription = cloud, writing = cloud)
        ProcessingChoice.HYBRID -> ProcessingRoute(transcription = ProcessingProfile.OFFLINE, writing = cloud)
        ProcessingChoice.PHONE -> ProcessingRoute(transcription = ProcessingProfile.OFFLINE, writing = ProcessingProfile.OFFLINE)
    }
}

/** Two small settings that decide when the pre-flight appears and what a recording gets without a choice. */
data class AiRoutingPrefs(
    /** Recordings under 5 minutes use [ProcessingChoice.PHONE] when the person is on Free. */
    val shortOnPhone: Boolean = true,
    /** Ask before a long (over 20 minute) cloud job. */
    val askBeforeLong: Boolean = true,
    /** Set by "Always choose this for long recordings": applied to long recordings instead of asking. */
    val longRecordingChoice: ProcessingChoice? = null
)

/** What the pre-flight rule needs to know, read from the meeting, the Glow meter and the plan. */
data class PreflightFacts(
    val durationMs: Long,
    /** Managed cloud AI would be used for this job (Internet mode, a key or managed route, not confidential). */
    val cloudWouldBeUsed: Boolean,
    val closedTesting: Boolean,
    /** Listening minutes left this period. Null when the service has not said (offline, first launch). */
    val minutesLeft: Long?,
    /** On Free: known, not paid, and not in closed testing. */
    val onFree: Boolean
) {
    val minutes: Long get() = PreflightRule.minutesOf(durationMs)
}

object PreflightRule {
    const val LONG_MINUTES = 20L
    const val SHORT_ON_PHONE_MINUTES = 5L

    /** Whole minutes, rounded up: a 48:10 recording needs 49 minutes. */
    fun minutesOf(durationMs: Long): Long = if (durationMs <= 0) 0 else (durationMs + 59_999L) / 60_000L

    fun isLong(durationMs: Long): Boolean = minutesOf(durationMs) > LONG_MINUTES

    /** Pre-flight facts from the live meters. Pure: pass the usage snapshot and the flags. */
    fun facts(usage: UsageState, closedTesting: Boolean, cloudWouldBeUsed: Boolean, durationMs: Long): PreflightFacts {
        val time = AiTime.from(usage, closedTesting, nowMs = 0L)
        return PreflightFacts(
            durationMs = durationMs,
            cloudWouldBeUsed = cloudWouldBeUsed,
            closedTesting = closedTesting,
            minutesLeft = if (usage.known) time.minutesLeft else null,
            onFree = usage.known && !time.isPaid && !closedTesting
        )
    }

    /**
     * True when the pre-flight should be shown: managed cloud AI would be used, the person is not in closed testing
     * all-access, asking before long jobs is on, nothing is remembered for long recordings, the job is over 20
     * minutes, and it needs more minutes than are left (or the person is on Free).
     */
    fun shouldAsk(facts: PreflightFacts, prefs: AiRoutingPrefs): Boolean {
        if (!facts.cloudWouldBeUsed || facts.closedTesting || !prefs.askBeforeLong) return false
        if (prefs.longRecordingChoice != null || !isLong(facts.durationMs)) return false
        val left = facts.minutesLeft ?: return false
        return facts.onFree || facts.minutes > left
    }

    /** The choice a recording gets when none was made: the remembered long-recording choice, the short-on-phone
     * rule for Free, else the cloud. Never cloud when cloud is not allowed. */
    fun defaultChoice(facts: PreflightFacts, prefs: AiRoutingPrefs): ProcessingChoice = when {
        !facts.cloudWouldBeUsed -> ProcessingChoice.PHONE
        isLong(facts.durationMs) && prefs.longRecordingChoice != null -> prefs.longRecordingChoice
        prefs.shortOnPhone && facts.onFree && facts.minutes < SHORT_ON_PHONE_MINUTES -> ProcessingChoice.PHONE
        // Nobody was asked (e.g. stopped from the notification) and the cloud can't listen to all of it: the phone
        // listens for free and the cloud only writes, instead of running out part way.
        !facts.closedTesting && facts.minutesLeft != null && facts.minutes > facts.minutesLeft -> ProcessingChoice.HYBRID
        else -> ProcessingChoice.CLOUD
    }

    /** Minutes of cloud listening this job would use beyond what is left; 0 when it fits or is unknown. */
    fun minutesShort(facts: PreflightFacts): Long = (facts.minutes - (facts.minutesLeft ?: Long.MAX_VALUE)).coerceAtLeast(0)
}

/** Per-meeting choice, kept beside the meeting in preferences (no Room column). */
object MeetingProcessingChoices {
    private const val FILE = "meeting_processing_choice"

    fun get(context: Context, meetingId: String): ProcessingChoice? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(meetingId, null)
            ?.let { runCatching { ProcessingChoice.valueOf(it) }.getOrNull() }

    fun set(context: Context, meetingId: String, choice: ProcessingChoice) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(meetingId, choice.name).apply()
    }
}

/** The app-wide routing settings. */
object AiRoutingPrefsStore {
    private const val FILE = "ai_routing_prefs"

    fun load(context: Context): AiRoutingPrefs {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        // The two switches live in "Your AI time" (Make it last): one source of truth, AiTimeStore.
        val sheet = AiTimeStore(context).prefs()
        return AiRoutingPrefs(
            shortOnPhone = sheet.shortRecordingsOnPhone,
            askBeforeLong = sheet.askBeforeLongCloudJobs,
            longRecordingChoice = p.getString("longRecordingChoice", null)?.let { runCatching { ProcessingChoice.valueOf(it) }.getOrNull() }
        )
    }

    fun save(context: Context, prefs: AiRoutingPrefs) {
        AiTimeStore(context).save(AiTimePrefs(shortRecordingsOnPhone = prefs.shortOnPhone, askBeforeLongCloudJobs = prefs.askBeforeLong))
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("longRecordingChoice", prefs.longRecordingChoice?.name)
            .apply()
    }
}
