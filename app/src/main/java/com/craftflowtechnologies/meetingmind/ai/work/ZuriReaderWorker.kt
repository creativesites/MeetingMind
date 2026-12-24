package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.tasks.TaskReminders
import com.craftflowtechnologies.meetingmind.core.work.DeviceWorkModels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Reads project notes a little after the person leaves them, with the app open or closed. */
class ZuriReaderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = runCatching {
        val left = ZuriReading.reader(applicationContext).readWaiting()
        // Something was still being written, or the cloud was not there: try again after a pause.
        if (left > 0) Result.retry() else Result.success()
    }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it else Result.retry() }
}

/** The app's [ZuriReader], and what starts it. */
object ZuriReading {
    const val UNIQUE_WORK = "zuri_reader"
    private const val DELAY_S = 75L

    private fun models(app: Context): DeviceWorkModels {
        val prefs = UserPreferencesManager(app)
        return DeviceWorkModels(app, LocalModelStorage(app), CloudAi.transport(app)) { prefs.preferencesFlow.first().processingProfile }
    }

    /** The cloud model, or null when it can't be used now. */
    suspend fun cloudModel(context: Context) = models(context.applicationContext).route(sensitive = false).takeIf { it.cloud }?.model

    fun reader(context: Context): ZuriReader {
        val app = context.applicationContext
        val database = MeetMindDatabase.getInstance(app)
        return ZuriReader(
            database, NoteRepository(app, database), models(app),
            onApplied = { TaskReminders.sync(app) }
        )
    }

    /** Asks for a reading whenever a project note changes. Kept for the life of the main process. */
    fun watch(context: Context, scope: CoroutineScope) {
        val app = context.applicationContext
        scope.launch {
            runCatching {
                MeetMindDatabase.getInstance(app).zuriDao().observeUnread().distinctUntilChanged().collectLatest { if (!it.startsWith("0:")) soon(app) }
            }
        }
    }

    fun soon(context: Context) {
        val request = OneTimeWorkRequestBuilder<ZuriReaderWorker>()
            .setInitialDelay(DELAY_S, TimeUnit.SECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, DELAY_S, TimeUnit.SECONDS)
            .build()
        // KEEP: one that is waiting will see this note too.
        runCatching { WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.KEEP, request) }
    }
}
