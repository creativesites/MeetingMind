package com.craftflowtechnologies.meetingmind.ai.pipeline

import android.content.Context

/**
 * Counts how many times a recording's processing has started without finishing, so a run that
 * keeps getting killed (the system out of memory while on-device models load) stops instead of
 * restarting on every app open forever.
 *
 * A start is counted before any work begins and committed to disk at once, because a killed
 * process never reaches its own clean-up. A run that ends (ready, failed or cancelled by the
 * person) clears the count; only a kill or a system stop leaves it. A person tapping Retry
 * clears it too, through [ProcessingScheduler.enqueue].
 */
object ProcessingAttempts {
    /** Starts allowed before giving up: the first run plus three interrupted re-runs. */
    const val MAX_STARTS = 4

    const val GAVE_UP_MESSAGE =
        "Processing kept stopping before it could finish, so it has been paused. Your recording is safe. Tap Retry to try again."

    private const val PREFS = "processing_attempts"

    /** True when this start, counted as [starts], is one too many. */
    fun exhausted(starts: Int): Boolean = starts > MAX_STARTS

    /** Counts a start for [meetingId] and returns the new count. */
    fun begin(context: Context, meetingId: String): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val starts = prefs.getInt(meetingId, 0) + 1
        prefs.edit().putInt(meetingId, starts).commit()
        return starts
    }

    fun clear(context: Context, meetingId: String) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(meetingId).apply()
    }
}
