package com.craftflowtechnologies.meetingmind.core.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Removes the sound of old Work meetings, when the person asked for that. The transcript, notes and everything made
 * from them stay. Only a meeting that was read right through loses its sound: with no transcript it would be lost.
 */
class AudioKeep(private val database: MeetMindDatabase, private val home: List<File>, private val clock: () -> Long = System::currentTimeMillis) {

    suspend fun due(days: Int): List<MeetingEntity> = withContext(Dispatchers.IO) {
        if (days <= 0) return@withContext emptyList()
        database.meetingDao().withAudioBefore(clock() - days * 86_400_000L).filter { m ->
            m.status in setOf("READY", "COMPLETED") && runCatching { Workflows.space(RecordingType.valueOf(m.recordingType)) == NotebookSpace.WORK }.getOrDefault(false) &&
                database.meetingDao().segmentCount(m.id) > 0 && m.audioFilePath?.let(::ours) != null
        }
    }

    /** Returns how many recordings lost their sound. */
    suspend fun clean(days: Int): Int = withContext(Dispatchers.IO) {
        due(days).count { m ->
            val file = ours(m.audioFilePath!!) ?: return@count false
            if (file.exists() && !file.delete()) return@count false
            database.meetingDao().clearAudio(m.id)
            true
        }
    }

    /** A file inside the app's own storage. Nothing else on the phone is ever removed. */
    private fun ours(path: String): File? = runCatching { File(path).canonicalFile }.getOrNull()?.takeIf { f -> home.any { f.startsWith(it.canonicalFile) } }

    companion object {
        val CHOICES = listOf(0, 7, 30, 90)
        private const val WORK = "work_audio_keep"

        fun of(context: Context) = AudioKeep(MeetMindDatabase.getInstance(context), listOfNotNull(context.filesDir, context.getExternalFilesDir(null)))

        fun schedule(context: Context, days: Int) {
            val work = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
            if (days <= 0) work.cancelUniqueWork(WORK)
            else work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<AudioKeepWorker>(1, TimeUnit.DAYS).setInitialDelay(1, TimeUnit.HOURS).build())
        }
    }
}

class AudioKeepWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = runCatching {
        // Read again now: the person may have changed their mind since this was planned.
        AudioKeep.of(applicationContext).clean(UserPreferencesManager(applicationContext).workSettings.first().keepAudioDays)
        Result.success()
    }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it else Result.retry() }
}
