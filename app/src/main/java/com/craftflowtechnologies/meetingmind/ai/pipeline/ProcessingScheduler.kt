package com.craftflowtechnologies.meetingmind.ai.pipeline

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.database.ProcessingJobEntity
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import com.craftflowtechnologies.meetingmind.core.model.ProcessingStage
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * The one place that starts, finds and resumes a recording's processing.
 *
 * Processing is WorkManager work, so it outlives the screen, the app being in the background and
 * the process being killed: WorkManager re-runs interrupted work by itself, and the recogniser's
 * checkpoints ([com.craftflowtechnologies.meetingmind.ai.asr.AsrCheckpointStore]) mean a re-run continues rather than
 * starting over.
 *
 * The recording's own status is the other half of the record. [enqueue] marks it PROCESSING, the
 * pipeline marks it READY, ERROR or MODEL_REQUIRED at the end. So "PROCESSING with no work
 * scheduled" can only mean the work was lost (a force-stop, an update installed mid-run), and
 * [resumeInterrupted] puts it back — nothing is ever started twice, and a finished recording is
 * never processed again because someone reopened a screen.
 */
object ProcessingScheduler {

    private const val TAG = "ProcessingScheduler"
    private const val MISSING_AUDIO_MESSAGE = "The audio for this recording is no longer on this phone, so it cannot be processed."

    private val ACTIVE_STATES = setOf(WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED, WorkInfo.State.RUNNING)

    suspend fun activeWork(context: Context, meetingId: String): WorkInfo? =
        WorkManager.getInstance(context)
            .getWorkInfosByTagFlow(MeetingProcessingWorker.meetingWorkTag(meetingId)).first()
            .firstOrNull { it.state in ACTIVE_STATES }

    /**
     * Queues processing for [meetingId] unless it is already queued or running, and returns the
     * work id either way. Settings (engines, models, Internet mode) are read now, at queue time.
     * [processingProfile] overrides the Internet-mode setting for this run only (a redo the person
     * asked to run on the phone or with internet AI); the worker still keeps confidential work local.
     */
    suspend fun enqueue(
        context: Context,
        meetingId: String,
        audioPath: String? = null,
        durationMs: Long? = null,
        expectedSpeakerCount: Int? = null,
        processingProfile: com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile? = null,
        resumed: Boolean = false
    ): UUID? {
        activeWork(context, meetingId)?.let { return it.id }
        // A person asking for processing (a new recording, Retry) starts with a clean count; only
        // the automatic resume on app start keeps counting towards giving up.
        if (!resumed) ProcessingAttempts.clear(context, meetingId)

        val database = MeetMindDatabase.getInstance(context)
        val meeting = database.meetingDao().getMeetingById(meetingId) ?: return null
        // A blank path is no path: an empty one from a route must not hide the path on record.
        val path = audioPath?.takeIf { it.isNotBlank() } ?: meeting.audioFilePath?.takeIf { it.isNotBlank() } ?: return null
        val duration = durationMs?.takeIf { it > 0 } ?: meeting.durationMs.takeIf { it > 0 } ?: probeDurationMs(path)
        val speakers = expectedSpeakerCount ?: meeting.speakerCountPreference
        val prefs = UserPreferencesManager(context).preferencesFlow.first()
        // The speech model actually installed for this language, not just the saved choice: a
        // person with Whisper or Omnilingual on the phone must never be told to download Parakeet.
        // When nothing installed can do it, the recommended model's id is passed on, so the run
        // ends as MODEL_REQUIRED naming the model worth getting.
        val asrRamMb = com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.ramMbOf(
            com.craftflowtechnologies.meetingmind.core.common.DeviceCapabilityDetector.detect(context).totalRamGb
        )
        val installedAsr = com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.installedIds(
            com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context)
        )
        val asrModelId = com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
            .resolve(installedAsr, prefs.selectedAsrModelId, meeting.language, asrRamMb)?.id
            ?: com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.recommended(asrRamMb, meeting.language).id
        // A saved choice whose model isn't on the phone follows what is, so the AI engine screen
        // and processing name the same model.
        com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
            .selectionToSave(installedAsr, prefs.selectedAsrModelId, meeting.language, asrRamMb)
            ?.let { runCatching { UserPreferencesManager(context).setSelectedAsrModel(it) } }

        val input = workDataOf(
            MeetingProcessingWorker.KEY_MEETING_ID to meetingId,
            MeetingProcessingWorker.KEY_AUDIO_PATH to path,
            MeetingProcessingWorker.KEY_DURATION_MS to duration,
            MeetingProcessingWorker.KEY_MODEL_ID to asrModelId,
            MeetingProcessingWorker.KEY_LANGUAGE to meeting.language,
            // Resolved (not raw) so a model the user selected and later deleted falls back to one
            // they still have, instead of failing with "no model installed".
            MeetingProcessingWorker.KEY_LLM_MODEL_ID to com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmModelResolver.resolve(
                selectedModelId = prefs.selectedLlmModelId,
                modelStorage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context)
            ),
            MeetingProcessingWorker.KEY_EXPECTED_SPEAKER_COUNT to (speakers ?: -1),
            MeetingProcessingWorker.KEY_RECORDING_TITLE to meeting.title,
            MeetingProcessingWorker.KEY_CLEANUP_MODE to prefs.transcriptCleanupMode.name,
            MeetingProcessingWorker.KEY_DIARIZATION_STRATEGY to prefs.diarizationStrategy.name,
            MeetingProcessingWorker.KEY_PROCESSING_PROFILE to (processingProfile ?: prefs.processingProfile).name
        )
        val request = OneTimeWorkRequestBuilder<MeetingProcessingWorker>()
            .setInputData(input)
            .addTag(MeetingProcessingWorker.meetingWorkTag(meetingId))
            .addTag(MeetingProcessingWorker.ALL_PROCESSING_TAG)
            // A transient failure (the model file briefly locked, memory pressure) is retried
            // with a growing delay rather than failing the recording outright.
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        database.meetingDao().updateMeeting(
            meeting.copy(status = MeetingStatus.PROCESSING.name, durationMs = maxOf(meeting.durationMs, duration), updatedAt = System.currentTimeMillis())
        )
        // One AI-heavy job at a time; later recordings queue behind the current one.
        WorkManager.getInstance(context).enqueueUniqueWork(
            MeetingProcessingWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
        return request.id
    }

    /**
     * Re-queues any recording left PROCESSING with no work behind it. Called when the app starts;
     * harmless to call repeatedly. Returns the recordings it resumed.
     */
    suspend fun resumeInterrupted(context: Context): List<String> {
        val database = MeetMindDatabase.getInstance(context)
        val stuck = database.meetingDao().getMeetingsWithStatus(MeetingStatus.PROCESSING.name)
        // This runs every time the app opens. One recording that cannot be resumed must neither stop
        // the others nor the app from opening, so each one is handled on its own.
        val resumed = stuck.mapNotNull { meeting ->
            try {
                resumeOne(context, database, meeting)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Could not resume ${meeting.id}: ${e.message}", e)
                null
            }
        }
        runCatching { failOrphanedJobs(context, database) }
            .onFailure { android.util.Log.w(TAG, "Could not fail orphaned jobs: ${it.message}") }
        return resumed
    }

    private suspend fun resumeOne(context: Context, database: MeetMindDatabase, meeting: MeetingEntity): String? {
        if (activeWork(context, meeting.id) != null) return null
        val path = meeting.audioFilePath
        if (com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser.isYouTubeUrl(path)) {
            return enqueue(context, meeting.id, path, meeting.durationMs, resumed = true)?.let { meeting.id }
        }
        val salvaged = com.craftflowtechnologies.meetingmind.core.audio.RecordingAudioSalvager
            .salvageForRecovery(context, meeting.id, path)
        if (salvaged == null) {
            // Nothing playable to process: say so on the recording, so the user is not shown a bare failure.
            database.meetingDao().updateMeeting(meeting.copy(status = MeetingStatus.ERROR.name))
            database.processingJobDao().insertOrUpdateJob(
                ProcessingJobEntity(
                    id = "job_${meeting.id}",
                    meetingId = meeting.id,
                    meetingTitle = meeting.title,
                    currentStep = "Processing stopped",
                    progressPercent = 0,
                    isCompleted = false,
                    isFailed = true,
                    errorMessage = MISSING_AUDIO_MESSAGE,
                    startedAt = System.currentTimeMillis(),
                    stage = ProcessingStage.FAILED.name
                )
            )
            return null
        }
        val repairedDuration = maxOf(meeting.durationMs, salvaged.durationMs)
        if (salvaged.file.absolutePath != path || repairedDuration > meeting.durationMs) {
            database.meetingDao().updateMeeting(
                meeting.copy(
                    audioFilePath = salvaged.file.absolutePath,
                    durationMs = repairedDuration,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return enqueue(context, meeting.id, salvaged.file.absolutePath, repairedDuration, resumed = true)?.let { meeting.id }
    }

    /**
     * After re-queueing, any job row still unfinished whose recording has no queued or running
     * work can never advance; fail it so the user sees "tap to retry" instead of a frozen bar.
     */
    private suspend fun failOrphanedJobs(context: Context, database: MeetMindDatabase) {
        val dao = database.processingJobDao()
        val unfinished = dao.getUnfinishedJobs()
        if (unfinished.isEmpty()) return
        val withWork = unfinished.map { it.meetingId }.distinct()
            .filter { activeWork(context, it) != null }
            .toSet()
        orphanedJobs(unfinished, withWork).forEach { dao.insertOrUpdateJob(it.asInterrupted()) }
    }

    fun cancel(context: Context, meetingId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(MeetingProcessingWorker.meetingWorkTag(meetingId))
    }

    private fun probeDurationMs(path: String): Long =
        com.craftflowtechnologies.meetingmind.core.audio.RecordingAudioSalvager.probeDurationMs(File(path))
            .takeIf { it > 0L }
            ?: runCatching {
                MediaMetadataRetriever().run {
                    setDataSource(path)
                    val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    release()
                    d
                }
            }.getOrDefault(0L)
}
