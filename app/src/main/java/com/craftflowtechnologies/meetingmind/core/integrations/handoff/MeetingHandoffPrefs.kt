package com.craftflowtechnologies.meetingmind.core.integrations.handoff

import android.content.Context
import android.util.Log

/**
 * The person's choices for handing meetings to another app. Everything is off
 * until they pick an app. Automatic sending covers work conversations only:
 * journals, sermons, lectures and other personal recordings are never sent
 * automatically (they can still be sent by hand).
 */
class MeetingHandoffPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("meeting_handoff", Context.MODE_PRIVATE)

    var targetPackage: String?
        get() = prefs.getString(KEY_TARGET, null)
        set(v) = prefs.edit().putString(KEY_TARGET, v).apply()

    var autoSend: Boolean
        get() = prefs.getBoolean(KEY_AUTO, false)
        set(v) = prefs.edit().putBoolean(KEY_AUTO, v).apply()

    var includeTranscript: Boolean
        get() = prefs.getBoolean(KEY_TRANSCRIPT, false)
        set(v) = prefs.edit().putBoolean(KEY_TRANSCRIPT, v).apply()

    companion object {
        private const val KEY_TARGET = "target_package"
        private const val KEY_AUTO = "auto_send"
        private const val KEY_TRANSCRIPT = "include_transcript"
        private const val TAG = "MeetingHandoff"

        /** Recording types that may be sent without asking. */
        val AUTO_TYPES = setOf(
            "MEETING", "INTERVIEW", "CLIENT_CALL", "ONE_ON_ONE", "STANDUP", "CONSULTATION",
            "PROJECT_BRIEF", "DECISION_RECORD", "WEEKLY_REVIEW", "CONVERSATION", "GENERAL",
        )

        /** Called once a meeting finishes processing. Never throws. */
        suspend fun autoSendIfEnabled(context: Context, meetingId: String, recordingType: String) {
            runCatching {
                val p = MeetingHandoffPrefs(context)
                val target = p.targetPackage ?: return
                if (!p.autoSend || recordingType.uppercase() !in AUTO_TYPES) return
                if (MeetingHandoff.receivers(context).none { it.first == target }) return
                MeetingHandoff.sendAutomatically(context, meetingId, target, p.includeTranscript)
            }.onFailure { Log.w(TAG, "Auto-send skipped: ${it.message}") }
        }
    }
}
