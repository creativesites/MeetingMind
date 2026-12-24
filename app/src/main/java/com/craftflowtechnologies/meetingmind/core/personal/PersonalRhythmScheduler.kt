package com.craftflowtechnologies.meetingmind.core.personal

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.notify.AppNotifications
import com.craftflowtechnologies.meetingmind.core.notify.DeepLink
import kotlinx.coroutines.flow.first

/** Personal's one scheduled notice: a sealed time capsule reaching its day. */
object PersonalRhythmScheduler {
    /** The key prefix of the daily alarms older builds set for routines, which no longer exist. */
    const val RETIRED_ROUTINE_PREFIX = "personal-routine-"

    /**
     * Schedules a gentle local notification when a sealed Time Capsule reaches its unlock date.
     */
    fun scheduleTimeCapsuleUnlock(context: Context, noteId: String, title: String, unlockAtMs: Long) {
        val delayMs = (unlockAtMs - System.currentTimeMillis()).coerceAtLeast(60_000L)
        val request = OneTimeWorkRequestBuilder<TimeCapsuleUnlockWorker>()
            .setInitialDelay(delayMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    TimeCapsuleUnlockWorker.KEY_NOTE_ID to noteId,
                    TimeCapsuleUnlockWorker.KEY_TITLE to title
                )
            )
            .build()
        runCatching {
            WorkManager.getInstance(context)
                .enqueueUniqueWork("personal-capsule-$noteId", ExistingWorkPolicy.REPLACE, request)
        }
    }
}

class TimeCapsuleUnlockWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext
        val prefs = UserPreferencesManager(app)
        val spaces = prefs.preferencesFlow.first().identity.spaces
        if (NotebookSpace.PERSONAL !in spaces) return Result.success()

        val noteId = inputData.getString(KEY_NOTE_ID) ?: return Result.success()
        val title = inputData.getString(KEY_TITLE).orEmpty().ifBlank { "Your time capsule" }
        AppNotifications.personalReminder(
            app,
            800 + (noteId.hashCode() and 0xFF),
            "Time capsule ready to unseal",
            "\"$title\" is waiting in your Memory Vault.",
            DeepLink.PersonalSpace
        )
        return Result.success()
    }

    companion object {
        const val KEY_NOTE_ID = "note_id"
        const val KEY_TITLE = "title"
    }
}
