package com.craftflowtechnologies.meetingmind.ai.pipeline

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.common.DeviceCapabilityDetector
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus

/**
 * Recordings waiting for Hearing (MODEL_REQUIRED) finish on their own once a speech model, or the
 * voice helper it needs, has been downloaded. Nobody has to tap "Try again" for them.
 */
object WaitingRecordings {

    /**
     * Pure: the recordings to queue again. Only those still waiting for a model, with audio on the
     * phone, and whose language [canHear] says is now heard.
     */
    fun toRetry(meetings: List<MeetingEntity>, canHear: (String) -> Boolean = { true }): List<MeetingEntity> =
        meetings.filter { m ->
            m.status == MeetingStatus.MODEL_REQUIRED.name &&
                !m.audioFilePath.isNullOrBlank() &&
                canHear(m.language)
        }

    /** A finished download that the waiting recordings need: a speech model, or the voice helper. */
    fun unblockedBy(modelId: String): Boolean = modelId == ModelCatalog.sileroVad.id || AsrModelResolver.isSpeechModel(modelId)

    /** Called when [modelId] has just finished downloading. Queues every recording now able to finish. */
    suspend fun requeueAfter(context: Context, modelId: String) {
        if (!unblockedBy(modelId)) return
        val app = context.applicationContext
        val database = MeetMindDatabase.getInstance(app)
        val waiting = database.meetingDao().getMeetingsWithStatus(MeetingStatus.MODEL_REQUIRED.name)
        if (waiting.isEmpty()) return
        val storage = LocalModelStorage(app)
        // Hearing needs both pieces: retrying with one of them still missing would only fail again.
        if (!storage.isInstalled(ModelCatalog.sileroVad.id)) return
        val installed = AsrModelResolver.installedIds(storage)
        val ramMb = AsrModelResolver.ramMbOf(DeviceCapabilityDetector.detect(app).totalRamGb)
        toRetry(waiting) { language -> AsrModelResolver.resolve(installed, null, language, ramMb) != null }.forEach { meeting ->
            ProcessingScheduler.enqueue(app, meeting.id, meeting.audioFilePath, meeting.durationMs.takeIf { it > 0 })
        }
    }
}
