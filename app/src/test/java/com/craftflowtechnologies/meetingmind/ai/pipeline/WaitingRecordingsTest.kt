package com.craftflowtechnologies.meetingmind.ai.pipeline

import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaitingRecordingsTest {

    private fun meeting(id: String, status: String, audio: String? = "/a/$id.wav", language: String = "en") =
        MeetingEntity(id, "Sunday", 0L, 60_000L, "LOCAL_RECORDING", audio, status, 1, language, null)

    @Test fun `only waiting recordings with audio on the phone are queued again`() {
        val meetings = listOf(
            meeting("waiting", MeetingStatus.MODEL_REQUIRED.name),
            meeting("no-audio", MeetingStatus.MODEL_REQUIRED.name, audio = null),
            meeting("blank-audio", MeetingStatus.MODEL_REQUIRED.name, audio = " "),
            meeting("ready", MeetingStatus.READY.name),
            meeting("failed", MeetingStatus.ERROR.name)
        )
        assertEquals(listOf("waiting"), WaitingRecordings.toRetry(meetings).map { it.id })
    }

    @Test fun `a recording whose language still cannot be heard stays waiting`() {
        val meetings = listOf(meeting("en", MeetingStatus.MODEL_REQUIRED.name, language = "en"), meeting("sna", MeetingStatus.MODEL_REQUIRED.name, language = "sna"))
        assertEquals(listOf("en"), WaitingRecordings.toRetry(meetings) { it == "en" }.map { it.id })
    }

    @Test fun `no waiting recordings gives an empty list`() {
        assertTrue(WaitingRecordings.toRetry(emptyList()).isEmpty())
    }

    @Test fun `the voice helper and speech models unblock waiting recordings, other models do not`() {
        assertTrue(WaitingRecordings.unblockedBy(ModelCatalog.sileroVad.id))
        assertTrue(ModelCatalog.entries.filter { com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.isSpeechModel(it.id) }.all { WaitingRecordings.unblockedBy(it.id) })
        assertFalse(WaitingRecordings.unblockedBy(ModelCatalog.speakerDiarization.id))
    }
}
