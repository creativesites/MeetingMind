package com.craftflowtechnologies.meetingmind.ai.pipeline

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.asr.AsrCheckpointStore
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Transcribing a recording again: after a failure, or when the transcript came out poorly and the
 * person wants another go, on this phone or with internet AI.
 *
 * A redo starts from the audio, not from where a previous run stopped: resume checkpoints are
 * cleared first, then the normal processing queue runs it ([ProcessingScheduler.enqueue]). The
 * pipeline replaces the transcript, notes and action items; a title the person set is kept.
 * Confidential recordings never go to the internet (the worker checks [WorkPrivacy] again).
 */
object TranscriptRedo {

    enum class Engine { THIS_PHONE, INTERNET }

    /** Why a way of redoing is not offered right now. */
    enum class Blocked { NO_AUDIO, ALREADY_RUNNING, MUST_STAY_ON_DEVICE, INTERNET_UNAVAILABLE }

    data class Availability(val phone: Blocked?, val internet: Blocked?) {
        fun blockedFor(engine: Engine): Blocked? = if (engine == Engine.INTERNET) internet else phone
    }

    /** Pure, for tests. */
    fun availability(audioExists: Boolean, running: Boolean, mustStayOnDevice: Boolean, internetConfigured: Boolean): Availability {
        val common = when {
            !audioExists -> Blocked.NO_AUDIO
            running -> Blocked.ALREADY_RUNNING
            else -> null
        }
        val internet = common ?: when {
            mustStayOnDevice -> Blocked.MUST_STAY_ON_DEVICE
            !internetConfigured -> Blocked.INTERNET_UNAVAILABLE
            else -> null
        }
        return Availability(phone = common, internet = internet)
    }

    suspend fun availability(context: Context, meetingId: String): Availability = withContext(Dispatchers.IO) {
        val meeting = MeetMindDatabase.getInstance(context).meetingDao().getMeetingById(meetingId)
        val audioExists = meeting?.audioFilePath?.takeIf { it.isNotBlank() }?.let { File(it).isFile } == true
        availability(
            audioExists = audioExists,
            running = ProcessingScheduler.activeWork(context, meetingId) != null,
            mustStayOnDevice = WorkPrivacy.mustStayOnDevice(context, meetingId = meetingId),
            internetConfigured = runCatching { CloudAi.transport(context).refreshConfigured() }.getOrDefault(false)
        )
    }

    /** Queues the redo. Returns null when it was queued, otherwise why it could not be. */
    suspend fun start(context: Context, meetingId: String, engine: Engine): Blocked? {
        availability(context, meetingId).blockedFor(engine)?.let { return it }
        withContext(Dispatchers.IO) {
            // Start over from the audio rather than resuming a previous attempt's windows.
            runCatching { AsrCheckpointStore(asrCheckpointDir(context)).clear(meetingId) }
            runCatching { com.craftflowtechnologies.meetingmind.ai.transcription.TranscriptionCheckpoints(transcriptionRegionsDir(context)).clear(meetingId) }
        }
        // A run again: the note's return gets its "back again" nod, as a retry from the progress screen does.
        runCatching { com.craftflowtechnologies.meetingmind.feature.moments.RetriedNotes.mark(context, meetingId) }
        val profile = if (engine == Engine.INTERNET) ProcessingProfile.INTERNET else ProcessingProfile.OFFLINE
        return if (ProcessingScheduler.enqueue(context, meetingId, processingProfile = profile) != null) null else Blocked.NO_AUDIO
    }

    /** The line shown when a way of redoing is not available. */
    fun explain(blocked: Blocked): String = when (blocked) {
        Blocked.NO_AUDIO -> "The audio for this recording is no longer on this phone."
        Blocked.ALREADY_RUNNING -> "This recording is already being transcribed."
        Blocked.MUST_STAY_ON_DEVICE -> "This recording is confidential, so it stays on this phone."
        Blocked.INTERNET_UNAVAILABLE -> "Internet AI isn't available right now. Check your connection and try again."
    }
}
