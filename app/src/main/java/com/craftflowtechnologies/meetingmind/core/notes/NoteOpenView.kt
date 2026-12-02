package com.craftflowtechnologies.meetingmind.core.notes

import android.content.Context
import android.content.SharedPreferences
import com.craftflowtechnologies.meetingmind.core.model.RecordingType

/** The view a note opens on. */
enum class NoteOpenView { NOTES, TRANSCRIPT, ASK }

object NoteOpenViews {
    /** The built-in choice for a recording type. [NoteOpenView.ASK] is never a default. */
    fun defaultFor(type: RecordingType): NoteOpenView = when (type) {
        RecordingType.DICTATION, RecordingType.JOURNAL -> NoteOpenView.TRANSCRIPT
        else -> NoteOpenView.NOTES
    }
}

/**
 * Remembers which view a note opens on, per recording type, and suggests a new default when the
 * person keeps switching to the same other view. Stored in SharedPreferences.
 */
class NoteOpenViewStore(private val prefs: SharedPreferences) {

    companion object {
        const val PREFS_NAME = "note_open_view"
        /** Opens in a row that go straight to the same non-default view before we suggest it. */
        const val SUGGESTION_STREAK = 3

        fun from(context: Context): NoteOpenViewStore =
            NoteOpenViewStore(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }

    /** The saved choice for [type], or [NoteOpenViews.defaultFor] when none is saved. */
    fun preferred(type: RecordingType): NoteOpenView =
        prefs.getString(prefKey(type), null)?.let { parse(it) } ?: NoteOpenViews.defaultFor(type)

    /** Saves [view] as the default for [type] and clears the streak. */
    fun setPreferred(type: RecordingType, view: NoteOpenView) {
        prefs.edit()
            .putString(prefKey(type), view.name)
            .remove(streakCountKey(type))
            .remove(streakViewKey(type))
            .apply()
    }

    /**
     * Called when the person switches to [view] within a few seconds of opening a note of [type].
     * Switching to the preferred view ends any streak. Switching to another view extends the streak
     * if it is the same view as before, else starts a new one at 1.
     */
    fun recordSwitch(type: RecordingType, view: NoteOpenView) {
        if (view == preferred(type)) {
            recordStayed(type)
            return
        }
        val sameAsBefore = streakView(type) == view
        val count = if (sameAsBefore) streakCount(type) + 1 else 1
        prefs.edit()
            .putInt(streakCountKey(type), count)
            .putString(streakViewKey(type), view.name)
            .apply()
    }

    /**
     * The view to suggest as the new default for [type]: the same non-default view after
     * [SUGGESTION_STREAK] opens in a row. Null when there is no such streak, or the person declined
     * a suggestion for this type.
     */
    fun suggestion(type: RecordingType): NoteOpenView? {
        if (prefs.getBoolean(declinedKey(type), false)) return null
        val view = streakView(type) ?: return null
        if (streakCount(type) < SUGGESTION_STREAK || view == preferred(type)) return null
        return view
    }

    /** Never suggest a new default for [type] again. */
    fun decline(type: RecordingType) {
        prefs.edit()
            .putBoolean(declinedKey(type), true)
            .remove(streakCountKey(type))
            .remove(streakViewKey(type))
            .apply()
    }

    /** The person opened a note of [type] and stayed on the preferred view. Resets the streak. */
    fun recordStayed(type: RecordingType) {
        prefs.edit()
            .remove(streakCountKey(type))
            .remove(streakViewKey(type))
            .apply()
    }

    private fun streakCount(type: RecordingType): Int = prefs.getInt(streakCountKey(type), 0)

    private fun streakView(type: RecordingType): NoteOpenView? =
        prefs.getString(streakViewKey(type), null)?.let { parse(it) }

    private fun parse(raw: String): NoteOpenView? = NoteOpenView.entries.firstOrNull { it.name == raw }

    private fun prefKey(type: RecordingType) = "preferred.${type.name}"
    private fun streakCountKey(type: RecordingType) = "streak_count.${type.name}"
    private fun streakViewKey(type: RecordingType) = "streak_view.${type.name}"
    private fun declinedKey(type: RecordingType) = "declined.${type.name}"
}
