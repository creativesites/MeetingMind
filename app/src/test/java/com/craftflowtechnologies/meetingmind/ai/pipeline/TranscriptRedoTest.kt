package com.craftflowtechnologies.meetingmind.ai.pipeline

import com.craftflowtechnologies.meetingmind.ai.pipeline.TranscriptRedo.Blocked
import com.craftflowtechnologies.meetingmind.ai.pipeline.TranscriptRedo.Engine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranscriptRedoTest {

    @Test
    fun `both ways are offered for an ordinary recording`() {
        val a = TranscriptRedo.availability(audioExists = true, running = false, mustStayOnDevice = false, internetConfigured = true)
        assertNull(a.blockedFor(Engine.THIS_PHONE))
        assertNull(a.blockedFor(Engine.INTERNET))
    }

    @Test
    fun `a confidential recording can only be redone on the phone`() {
        val a = TranscriptRedo.availability(audioExists = true, running = false, mustStayOnDevice = true, internetConfigured = true)
        assertNull(a.phone)
        assertEquals(Blocked.MUST_STAY_ON_DEVICE, a.internet)
    }

    @Test
    fun `without internet AI the phone is still offered`() {
        val a = TranscriptRedo.availability(audioExists = true, running = false, mustStayOnDevice = false, internetConfigured = false)
        assertNull(a.phone)
        assertEquals(Blocked.INTERNET_UNAVAILABLE, a.internet)
    }

    @Test
    fun `nothing is offered without the audio or while a run is going`() {
        val noAudio = TranscriptRedo.availability(audioExists = false, running = false, mustStayOnDevice = false, internetConfigured = true)
        assertEquals(Blocked.NO_AUDIO, noAudio.phone)
        assertEquals(Blocked.NO_AUDIO, noAudio.internet)
        val running = TranscriptRedo.availability(audioExists = true, running = true, mustStayOnDevice = false, internetConfigured = true)
        assertEquals(Blocked.ALREADY_RUNNING, running.phone)
        assertEquals(Blocked.ALREADY_RUNNING, running.internet)
    }
}
