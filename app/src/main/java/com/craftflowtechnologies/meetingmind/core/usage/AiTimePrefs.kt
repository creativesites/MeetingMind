package com.craftflowtechnologies.meetingmind.core.usage

import android.content.Context

/**
 * The person's "Make it last" choices. The processing pipeline reads these; nothing else changes them.
 * Booleans only: no note text, titles or ids.
 */
data class AiTimePrefs(
    /** Recordings under [SHORT_RECORDING_MINUTES] are processed on this phone and never touch AI time. */
    val shortRecordingsOnPhone: Boolean = true,
    /** Jobs over [LONG_JOB_MINUTES] ask whether to use the cloud or this phone first. */
    val askBeforeLongCloudJobs: Boolean = true
) {
    companion object {
        const val SHORT_RECORDING_MINUTES = 5
        const val LONG_JOB_MINUTES = 20
    }
}

/** Stores [AiTimePrefs] and the once-per-period "time ran out" note. Plain SharedPreferences, read synchronously. */
class AiTimeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun prefs(): AiTimePrefs = AiTimePrefs(
        shortRecordingsOnPhone = prefs.getBoolean(SHORT, true),
        askBeforeLongCloudJobs = prefs.getBoolean(LONG, true)
    )

    fun save(value: AiTimePrefs) {
        prefs.edit()
            .putBoolean(SHORT, value.shortRecordingsOnPhone)
            .putBoolean(LONG, value.askBeforeLongCloudJobs)
            .apply()
    }

    /** True when the out-of-time note was already shown automatically for the period that ends at [periodEndMs]. */
    fun outOfTimeShownFor(periodEndMs: Long): Boolean = prefs.getLong(OUT_OF_TIME, -1L) == periodEndMs

    fun markOutOfTimeShown(periodEndMs: Long) {
        prefs.edit().putLong(OUT_OF_TIME, periodEndMs).apply()
    }

    private companion object {
        const val FILE = "ai_time"
        const val SHORT = "shortRecordingsOnPhone"
        const val LONG = "askBeforeLongCloudJobs"
        const val OUT_OF_TIME = "outOfTimeShownFor"
    }
}
