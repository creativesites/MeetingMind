package com.craftflowtechnologies.meetingmind.ai.pipeline

import com.craftflowtechnologies.meetingmind.core.usage.ActiveAiJob
import com.craftflowtechnologies.meetingmind.core.usage.AiActivity
import com.craftflowtechnologies.meetingmind.core.usage.AiRoutingPrefsStore
import com.craftflowtechnologies.meetingmind.core.usage.MeetingProcessingChoices
import com.craftflowtechnologies.meetingmind.core.usage.PreflightRule
import com.craftflowtechnologies.meetingmind.core.usage.route

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.work.CoroutineWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import com.craftflowtechnologies.meetingmind.core.notify.AppNotifications
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.ProcessingJobEntity
import com.craftflowtechnologies.meetingmind.core.model.ProcessingStage
import java.io.File
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Runs [MeetingProcessingPipeline] as background work that survives the app being minimized,
 * backgrounded, or the screen locking — a real requirement once local VAD/ASR/diarization/LLM
 * inference can take minutes, not something a `viewModelScope` coroutine (tied to a Compose
 * screen's lifecycle) can honor. Reports real stage-based progress via [setForeground] and
 * [setProgress] — never an invented percentage.
 */
class MeetingProcessingWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val meetingId = inputData.getString(KEY_MEETING_ID) ?: return Result.failure(
            workDataOf(KEY_ERROR to "Missing meetingId")
        )
        val audioPath = inputData.getString(KEY_AUDIO_PATH) ?: return Result.failure(
            workDataOf(KEY_ERROR to "Missing audioPath")
        )
        val durationMs = inputData.getLong(KEY_DURATION_MS, 0L)
        val language = inputData.getString(KEY_LANGUAGE)
        // Work queued without a model (an older app version) uses what is installed for the
        // language, never a fixed model the phone may not have.
        val modelId = inputData.getString(KEY_MODEL_ID)
            ?: AsrModelResolver.resolve(LocalModelStorage(applicationContext), null, language)?.id
            ?: AsrModelResolver.recommended(null, language).id
        val llmModelId = inputData.getString(KEY_LLM_MODEL_ID)
        val expectedSpeakerCount = inputData.getInt(KEY_EXPECTED_SPEAKER_COUNT, -1).takeIf { it > 0 }
        // Notifications stay on the lock screen: with the journal lock on, a journal recording is "A journal page" there.
        val recordingTitle = com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.titleOutside(applicationContext, inputData.getString(KEY_RECORDING_TITLE) ?: "recording") {
            com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase.getInstance(applicationContext).meetingDao().getMeetingById(meetingId)?.recordingType
        }
        val cleanupMode = inputData.getString(KEY_CLEANUP_MODE)?.let {
            runCatching { com.craftflowtechnologies.meetingmind.core.model.TranscriptCleanupMode.valueOf(it) }.getOrNull()
        } ?: com.craftflowtechnologies.meetingmind.core.model.TranscriptCleanupMode.CONSERVATIVE
        val diarizationStrategy = inputData.getString(KEY_DIARIZATION_STRATEGY)?.let {
            runCatching { com.craftflowtechnologies.meetingmind.core.model.DiarizationStrategy.valueOf(it) }.getOrNull()
        } ?: com.craftflowtechnologies.meetingmind.core.model.DiarizationStrategy.AUTO
        // Defaults to the private profile: a missing or unreadable value must never result in a
        // recording being uploaded. See ProcessingProfile.fromNameOrDefault.
        // Confidential work never leaves the phone, whatever Internet mode says (PLAN_PROFESSIONAL.md §6.4).
        val processingProfile = com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy.forMeeting(
            applicationContext, meetingId,
            com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.fromNameOrDefault(inputData.getString(KEY_PROCESSING_PROFILE))
        )

        // Where this recording is processed: the person's pre-flight choice, or the default for it. Cloud is only
        // used when managed AI is configured (a key or the managed route), so the activity below says the truth.
        val cloudConfigured = processingProfile == com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.INTERNET &&
            com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(applicationContext).refreshConfigured()
        val processingChoice = MeetingProcessingChoices.get(applicationContext, meetingId) ?: run {
            val facts = PreflightRule.facts(
                usage = com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter.state.value,
                closedTesting = com.craftflowtechnologies.meetingmind.core.billing.ClosedTesting.allAccess,
                cloudWouldBeUsed = cloudConfigured,
                durationMs = durationMs
            )
            PreflightRule.defaultChoice(facts, AiRoutingPrefsStore.load(applicationContext))
        }
        val route = processingChoice.route(cloudAllowed = processingProfile == com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.INTERNET)

        val database = MeetMindDatabase.getInstance(applicationContext)

        // A run that keeps being killed before it finishes (out of memory while on-device models
        // load) must not restart forever on every app open: after a few starts, stop and offer Retry.
        if (ProcessingAttempts.exhausted(ProcessingAttempts.begin(applicationContext, meetingId))) {
            ProcessingAttempts.clear(applicationContext, meetingId)
            markFailed(database, meetingId, ProcessingAttempts.GAVE_UP_MESSAGE)
            AppNotifications.processingFinished(applicationContext, meetingId, recordingTitle, AppNotifications.Outcome.FAILED, ProcessingAttempts.GAVE_UP_MESSAGE)
            // Success, like any other recorded outcome: a failed item would cancel the recordings queued behind it.
            return Result.success(workDataOf(KEY_RESULT_MEETING_ID to meetingId, KEY_RESULT_STATUS to MeetingStatus.ERROR.name))
        }
        // Set when Android stopped the run and will start it again: that start keeps its count.
        var stoppedBySystem = false
        var lastForegroundUpdate = 0L
        var wakeLock: PowerManager.WakeLock? = null

        // Everything from here on is inside the try: a failure before the pipeline's own handler
        // exists (a refused foreground promotion, a wake lock, the pipeline's setup) must still end
        // the job row and the recording's status, never leave them "processing" with nothing behind.
        return try {
            AppNotifications.ensureChannels(applicationContext)
            this.meetingId = meetingId
            this.title = recordingTitle
            promoteToForeground("Preparing audio…", 0)

            // A foreground service keeps the process alive, but with the screen off the CPU still
            // sleeps. Offline transcription is minutes of pure CPU work, so it holds a partial wake
            // lock for as long as it runs — capped, so a hung run can never drain the battery.
            wakeLock = (applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MeetingMind:processing")
                .apply { setReferenceCounted(false); acquire(WAKE_LOCK_TIMEOUT_MS) }

            val pipeline = MeetingProcessingPipeline(applicationContext, database)
            // Shown by Glow ("Writing notes for …") while cloud AI works on this recording; cleared however it ends.
            val cloudJob = route.usesCloud && cloudConfigured
            if (cloudJob) {
                AiActivity.start(
                    ActiveAiJob(
                        title = "Writing notes for $recordingTitle",
                        estimatedMinutes = if (route.transcription == com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.INTERNET)
                            PreflightRule.minutesOf(durationMs).toInt() else null,
                        noteId = database.meetingDao().getMeetingById(meetingId)?.noteId
                    )
                )
            }
            val resultMeeting = try { pipeline.processMeeting(
                meetingId = meetingId,
                audioFile = File(audioPath),
                totalDurationMs = durationMs,
                modelId = modelId,
                language = language,
                expectedSpeakerCount = expectedSpeakerCount,
                llmModelId = llmModelId,
                cleanupMode = cleanupMode,
                diarizationStrategy = diarizationStrategy,
                processingProfile = processingProfile,
                processingChoice = processingChoice,
                onProgress = { step, percent, stage ->
                    // onProgress is a plain (non-suspend) callback invoked from the pipeline's
                    // coroutine; runBlocking is safe here because doWork is already off the main
                    // thread and each call is a short progress/notification update.
                    kotlinx.coroutines.runBlocking {
                        setProgress(
                            workDataOf(
                                KEY_PROGRESS_STEP to step,
                                KEY_PROGRESS_PERCENT to percent,
                                KEY_PROGRESS_STAGE to stage.name,
                                KEY_MEETING_ID to meetingId,
                                KEY_RECORDING_TITLE to recordingTitle
                            )
                        )
                        // The notification is refreshed at most once a second; Android drops
                        // faster updates anyway and they cost battery.
                        val now = System.currentTimeMillis()
                        if (now - lastForegroundUpdate > 1_000) {
                            lastForegroundUpdate = now
                            promoteToForeground(step, percent)
                        }
                    }
                }
            ) } finally { if (cloudJob) AiActivity.finish() }
            val outcome = when (resultMeeting.status) {
                // Ready without a summary and with no language model on the phone: the transcript is
                // complete, so say that and point at the model download instead of a plain "ready".
                MeetingStatus.READY.name ->
                    if (resultMeeting.summaryText.isNullOrBlank() && !languageModelInstalled(applicationContext)) {
                        AppNotifications.Outcome.NEEDS_LANGUAGE_MODEL
                    } else {
                        AppNotifications.Outcome.READY
                    }
                MeetingStatus.MODEL_REQUIRED.name -> AppNotifications.Outcome.NEEDS_MODEL
                else -> AppNotifications.Outcome.FAILED
            }
            // Signature moments: a ready note gets its ticket and the companion's NoteReady (Z-16/Z-33).
            // The note-ready notification (Z-34) replaces the old "Transcript ready" one; it falls back to
            // the plain status if the facts can't be read.
            val readyFacts = if (outcome == AppNotifications.Outcome.READY) {
                runCatching { com.craftflowtechnologies.meetingmind.feature.moments.onNoteProcessed(applicationContext, meetingId) }.getOrNull()
            } else null
            if (readyFacts != null) {
                runCatching { com.craftflowtechnologies.meetingmind.feature.moments.postNoteReadyNotification(applicationContext, readyFacts) }
                    .onFailure { AppNotifications.processingFinished(applicationContext, meetingId, recordingTitle, outcome) }
            } else {
                AppNotifications.processingFinished(applicationContext, meetingId, recordingTitle, outcome)
            }
            // Success even when the recording ended ERROR or MODEL_REQUIRED: the pipeline already
            // recorded the outcome, and a failed work item would cancel the recordings queued
            // behind it in the unique chain. Readers check KEY_RESULT_STATUS, not the work state.
            Result.success(
                workDataOf(
                    KEY_RESULT_MEETING_ID to resultMeeting.id,
                    KEY_RESULT_STATUS to resultMeeting.status
                )
            )
        } catch (e: java.util.concurrent.CancellationException) {
            // Stopped on purpose (or by the system): the pipeline has already cleaned up.
            if (isStopped && stopReasonIsSystem()) {
                // Never leave a frozen percentage: say it was interrupted. WorkManager re-runs the
                // job (resuming from the ASR checkpoint), and the re-run overwrites this row.
                markJobInterrupted(database, meetingId, overrideFailed = true)
                stoppedBySystem = true
                throw e
            }
            Result.failure(workDataOf(KEY_ERROR to "Cancelled"))
        } catch (t: Throwable) {
            // Includes OutOfMemoryError and other Errors the pipeline's own handler may not have seen,
            // and anything that failed before the pipeline could record its own failure.
            val reason = t.message?.takeIf { it.isNotBlank() } ?: "Processing stopped unexpectedly."
            markFailed(database, meetingId, reason)
            AppNotifications.processingFinished(applicationContext, meetingId, recordingTitle, AppNotifications.Outcome.FAILED, reason)
            Result.failure(workDataOf(KEY_ERROR to reason))
        } finally {
            runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
            if (!stoppedBySystem) runCatching { ProcessingAttempts.clear(applicationContext, meetingId) }
        }
    }

    /**
     * Asks WorkManager to show this work as a foreground notification. Android refuses that when
     * the work was started from the background, or when the notification permission was revoked;
     * the refusal must never fail the recording, which can run perfectly well without it.
     */
    private suspend fun promoteToForeground(step: String, percent: Int) {
        try {
            setForeground(createForegroundInfo(step, percent))
        } catch (e: java.util.concurrent.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w(TAG, "Processing continues without its progress notification: ${e.message}")
        }
    }

    /**
     * A run that ended with an error the pipeline did not record itself. The job must reach a
     * terminal FAILED row with the reason, and a recording still marked PROCESSING must become
     * ERROR, otherwise it shows progress forever. A recording that no longer exists gets no row at
     * all: a job row for a deleted note would be a stale "processing" entry with nothing to open.
     */
    private suspend fun markFailed(database: MeetMindDatabase, meetingId: String, reason: String) {
        withContext(NonCancellable) {
            runCatching {
                val meetingDao = database.meetingDao()
                val meeting = meetingDao.getMeetingById(meetingId) ?: return@withContext
                val dao = database.processingJobDao()
                val job = dao.getJobForMeeting(meetingId).first()
                if (job == null) {
                    dao.insertOrUpdateJob(
                        ProcessingJobEntity(
                            id = "job_$meetingId",
                            meetingId = meetingId,
                            meetingTitle = meeting.title,
                            currentStep = "Processing stopped",
                            progressPercent = 0,
                            isCompleted = false,
                            isFailed = true,
                            errorMessage = reason,
                            startedAt = System.currentTimeMillis(),
                            stage = ProcessingStage.FAILED.name
                        )
                    )
                } else if (!job.isCompleted && !job.isFailed) {
                    dao.insertOrUpdateJob(job.asInterrupted(reason))
                }
                if (meeting.status == MeetingStatus.PROCESSING.name) {
                    meetingDao.updateMeeting(meeting.copy(status = MeetingStatus.ERROR.name, updatedAt = System.currentTimeMillis()))
                }
            }.onFailure { android.util.Log.w(TAG, "Could not record the failure for $meetingId: ${it.message}") }
        }
    }

    /** Fails this recording's job row (if it is still unfinished) so the UI stops showing progress. */
    private suspend fun markJobInterrupted(database: MeetMindDatabase, meetingId: String, overrideFailed: Boolean = false) {
        withContext(NonCancellable) {
            runCatching {
                val dao = database.processingJobDao()
                val job = dao.getJobForMeeting(meetingId).first()
                // A real failure the pipeline already recorded keeps its own message; only the
                // system-stop path replaces the pipeline's generic "cancelled" row.
                if (job != null && !job.isCompleted && (overrideFailed || !job.isFailed)) {
                    dao.insertOrUpdateJob(job.asInterrupted())
                }
            }
        }
    }

    private var meetingId: String = ""
    private var title: String = "recording"

    /** True when Android, not the user, stopped the work — WorkManager will run it again. */
    private fun stopReasonIsSystem(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && stopReason != android.app.job.JobParameters.STOP_REASON_CANCELLED_BY_APP &&
            stopReason != android.app.job.JobParameters.STOP_REASON_USER

    override suspend fun getForegroundInfo(): ForegroundInfo {
        this.title = inputData.getString(KEY_RECORDING_TITLE) ?: "recording"
        this.meetingId = inputData.getString(KEY_MEETING_ID).orEmpty()
        return createForegroundInfo("Preparing audio…", 0)
    }

    private suspend fun createForegroundInfo(step: String, percent: Int): ForegroundInfo {
        AppNotifications.ensureChannels(applicationContext)
        val waiting = runCatching {
            WorkManager.getInstance(applicationContext).getWorkInfosForUniqueWorkFlow(UNIQUE_WORK_NAME).first()
                .count { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }
        }.getOrDefault(0)
        val notification = AppNotifications.processingProgress(
            context = applicationContext,
            meetingId = meetingId,
            title = title,
            step = step,
            percent = percent,
            queuedBehind = waiting,
            cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "MeetingProcessingWorker"
        const val NOTIFICATION_ID = AppNotifications.ID_PROCESSING
        /** Six hours: far longer than any real run, short enough that a hang can't drain the battery. */
        private const val WAKE_LOCK_TIMEOUT_MS = 6 * 60 * 60 * 1000L
        /** On every processing request, so "is anything processing?" is one query. */
        const val ALL_PROCESSING_TAG = "meetmind_processing"

        /** Only one AI-heavy job runs at a time — WorkManager queues subsequent requests under this name. */
        const val UNIQUE_WORK_NAME = "meetmind_ai_processing_queue"

        /** Every enqueued request for [meetingId] carries this as a WorkManager tag, so a screen
         * that only knows the meetingId (e.g. re-entered after the app was backgrounded/killed
         * and recreated) can ask "is there already a real job running for THIS recording?" via
         * [androidx.work.WorkManager.getWorkInfosByTagFlow] instead of blindly enqueuing another
         * one onto the shared [UNIQUE_WORK_NAME] chain. */
        fun meetingWorkTag(meetingId: String): String = "meetmind_processing_$meetingId"

        const val KEY_PROCESSING_PROFILE = "processingProfile"
        const val KEY_MEETING_ID = "meetingId"
        const val KEY_AUDIO_PATH = "audioPath"
        const val KEY_DURATION_MS = "durationMs"
        const val KEY_MODEL_ID = "modelId"
        const val KEY_LLM_MODEL_ID = "llmModelId"
        const val KEY_EXPECTED_SPEAKER_COUNT = "expectedSpeakerCount"
        const val KEY_RECORDING_TITLE = "recordingTitle"
        const val KEY_CLEANUP_MODE = "cleanupMode"
        const val KEY_DIARIZATION_STRATEGY = "diarizationStrategy"
        const val KEY_LANGUAGE = "language"

        const val KEY_PROGRESS_STEP = "step"
        const val KEY_PROGRESS_PERCENT = "percent"
        const val KEY_PROGRESS_STAGE = "stage"

        const val KEY_RESULT_MEETING_ID = "resultMeetingId"
        const val KEY_RESULT_STATUS = "resultStatus"
        const val KEY_ERROR = "error"
    }
}

/** True when at least one local model can write summaries. Summaries are optional: without one the transcript still stands. */
private fun languageModelInstalled(context: android.content.Context): Boolean =
    com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmModelResolver.resolveSmallestInstalled(
        com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context),
        com.craftflowtechnologies.meetingmind.core.model.ModelCapability.SUMMARIZATION
    ) != null
