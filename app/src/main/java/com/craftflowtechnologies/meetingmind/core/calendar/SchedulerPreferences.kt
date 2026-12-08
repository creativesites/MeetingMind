package com.craftflowtechnologies.meetingmind.core.calendar

import android.content.Context

/**
 * The two Scheduler toggles that look ahead to a meeting. Stored on the phone only.
 *
 * TODO(S9): nothing reads these yet. The app has no meeting-start trigger (the existing alarms in
 * core/notify/DailyAlarms.kt are for the devotional and reminders), so "Record when it starts" and
 * "Brief me 10 minutes before" are saved and shown but not acted on. The brief-me toggle does set
 * the calendar's own 10-minute alert on the booked event, see [SchedulerViewModel].
 */
class SchedulerPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("scheduler", Context.MODE_PRIVATE)

    var recordWhenStarts: Boolean
        get() = prefs.getBoolean(KEY_RECORD, true)
        set(value) = prefs.edit().putBoolean(KEY_RECORD, value).apply()

    var briefBefore: Boolean
        get() = prefs.getBoolean(KEY_BRIEF, true)
        set(value) = prefs.edit().putBoolean(KEY_BRIEF, value).apply()

    /** How many minutes before the meeting the calendar alerts, for a booked meeting. */
    fun reminderMinutes(): Int = if (briefBefore) BRIEF_MINUTES else DEFAULT_REMINDER_MINUTES

    companion object {
        private const val KEY_RECORD = "record_when_starts"
        private const val KEY_BRIEF = "brief_before"
        const val BRIEF_MINUTES = 10
        const val DEFAULT_REMINDER_MINUTES = 15
    }
}
