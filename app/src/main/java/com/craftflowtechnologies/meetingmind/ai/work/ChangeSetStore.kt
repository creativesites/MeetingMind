package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetJson

/**
 * Proposed change sets waiting for the person: Keep it moving after a meeting, and the Friday sweep.
 * Stored as JSON in SharedPreferences, so no Room schema change. Storing a set never applies it;
 * whoever reads one must validate it again before showing it (see [ChangeReviewController]).
 */
class ChangeSetStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun put(key: String, set: ChangeSet) {
        prefs.edit().putString(key, ChangeSetJson.toJson(set)).apply()
    }

    /** The stored set, or null when there is none or it cannot be read. */
    fun get(key: String): ChangeSet? {
        val raw = prefs.getString(key, null) ?: return null
        return runCatching { ChangeSetJson.parse(raw, createdAt = 0L) }.getOrNull()
    }

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    private companion object {
        const val PREFS = "mm_change_sets"
    }
}
