package com.craftflowtechnologies.meetingmind.core.work

import android.content.Context
import android.content.SharedPreferences

/**
 * The Prepare reminder for one event, decided from the person's choice for that event and the global
 * setting. Pure functions, so the rules are unit-tested on the JVM.
 */
object PrepReminders {
    /** Records older than this are pruned: an event that began a day ago needs no reminder. */
    const val KEEP_MS = 24 * 3_600_000L

    /**
     * Whether a Prep reminder may be sent for an event. [override] is the person's switch for this event
     * (null when they have not touched it). On always fires, even for an event with nobody known; off never
     * fires; null follows the global setting and needs people MeetingMind already knows.
     */
    fun shouldPrep(override: Boolean?, globalOn: Boolean, hasKnownPeople: Boolean): Boolean = when (override) {
        true -> true
        false -> false
        null -> globalOn && hasKnownPeople
    }

    /** The wall-clock moment the reminder is due: the event's begin less the lead time. */
    fun remindAt(beginMs: Long, leadMinutes: Int): Long = beginMs - leadMinutes * 60_000L

    /** One stored record: "1:<begin>" for on, "0:<begin>" for off. The begin time lets old records be pruned. */
    fun encode(on: Boolean, beginMs: Long): String = (if (on) "1" else "0") + ":" + beginMs

    fun decode(raw: String?): Boolean? = when (raw?.substringBefore(':')) {
        "1" -> true
        "0" -> false
        else -> null
    }

    fun beginOf(raw: String?): Long? = raw?.substringAfter(':', "")?.toLongOrNull()

    /** Whether a record is old enough to drop. A record that cannot be read is dropped too. */
    fun isStale(raw: String?, nowMs: Long): Boolean {
        val begin = beginOf(raw) ?: return true
        return begin < nowMs - KEEP_MS
    }
}

/**
 * The person's per-event Prepare switches, keyed by the calendar event's key. Stored on the phone in
 * SharedPreferences; a record is pruned once its event is more than a day in the past.
 */
class PrepReminderStore(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE))

    /** The person's choice for [key], or null when they have not set one. */
    fun get(key: String): Boolean? = PrepReminders.decode(prefs.getString(key, null))

    /** Records the choice for [key] and prunes old records. */
    fun set(key: String, on: Boolean, beginMs: Long, nowMs: Long) {
        prune(nowMs)
        prefs.edit().putString(key, PrepReminders.encode(on, beginMs)).apply()
    }

    /** Drops every record whose event ended more than a day before [nowMs]. */
    fun prune(nowMs: Long) {
        val stale = prefs.all.filter { (_, v) -> PrepReminders.isStale(v as? String, nowMs) }.keys
        if (stale.isEmpty()) return
        prefs.edit().apply { stale.forEach { remove(it) } }.apply()
    }

    fun hasAny(): Boolean = prefs.all.isNotEmpty()

    companion object {
        const val NAME = "work_prep_reminders"
    }
}
