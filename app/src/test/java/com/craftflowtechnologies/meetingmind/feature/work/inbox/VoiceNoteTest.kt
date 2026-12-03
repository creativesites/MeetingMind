package com.craftflowtechnologies.meetingmind.feature.work.inbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceNoteTest {

    @Test
    fun timerShowsWholeSecondsUnderAMinute() {
        assertEquals("0:00", VoiceNoteRules.formatTimer(0L))
        assertEquals("0:00", VoiceNoteRules.formatTimer(999L))
        assertEquals("0:04", VoiceNoteRules.formatTimer(4_999L))
        assertEquals("0:59", VoiceNoteRules.formatTimer(59_999L))
    }

    @Test
    fun timerShowsMinutesAfterAMinuteAndCapsAtTen() {
        assertEquals("1:00", VoiceNoteRules.formatTimer(60_000L))
        assertEquals("1:42", VoiceNoteRules.formatTimer(102_500L))
        assertEquals("9:59", VoiceNoteRules.formatTimer(599_999L))
        assertEquals("10:00", VoiceNoteRules.formatTimer(VoiceNoteRules.MAX_MS))
    }

    @Test
    fun negativeTimeReadsAsZero() {
        assertEquals("0:00", VoiceNoteRules.formatTimer(-1_000L))
    }

    @Test
    fun limitIsTenMinutes() {
        assertFalse(VoiceNoteRules.isAtLimit(VoiceNoteRules.MAX_MS - 1))
        assertTrue(VoiceNoteRules.isAtLimit(VoiceNoteRules.MAX_MS))
    }

    @Test
    fun idleStartsRecordingFromZero() {
        assertEquals(VoiceNoteState.Recording(0L), VoiceNoteMachine.start(VoiceNoteState.Idle))
    }

    @Test
    fun startingWhileRecordingKeepsTheTimer() {
        val recording = VoiceNoteState.Recording(5_000L)
        assertEquals(recording, VoiceNoteMachine.start(recording))
    }

    @Test
    fun tickMovesTimerOnAndStopsAtLimit() {
        val r = VoiceNoteMachine.start(VoiceNoteState.Idle)
        assertEquals(VoiceNoteState.Recording(3_000L), VoiceNoteMachine.tick(r, 3_000L))
        assertEquals(VoiceNoteState.Recording(VoiceNoteRules.MAX_MS), VoiceNoteMachine.tick(r, VoiceNoteRules.MAX_MS + 5_000L))
    }

    @Test
    fun tickDoesNothingOutsideRecording() {
        assertEquals(VoiceNoteState.Idle, VoiceNoteMachine.tick(VoiceNoteState.Idle, 1_000L))
    }

    @Test
    fun stopWithClipSaves() {
        val r = VoiceNoteState.Recording(42_000L)
        assertEquals(VoiceNoteState.Saved("/data/inbox/a.m4a", 42_000L), VoiceNoteMachine.stop(r, "/data/inbox/a.m4a", 42_000L))
    }

    @Test
    fun stopWithoutClipCancels() {
        assertEquals(VoiceNoteState.Cancelled, VoiceNoteMachine.stop(VoiceNoteState.Recording(400L), null, 0L))
    }

    @Test
    fun cancelDiscardsARecording() {
        assertEquals(VoiceNoteState.Cancelled, VoiceNoteMachine.cancel(VoiceNoteState.Recording(9_000L)))
    }

    @Test
    fun stopAndCancelDoNothingWhenIdle() {
        assertEquals(VoiceNoteState.Idle, VoiceNoteMachine.stop(VoiceNoteState.Idle, "/x.m4a", 1L))
        assertEquals(VoiceNoteState.Idle, VoiceNoteMachine.cancel(VoiceNoteState.Idle))
    }

    @Test
    fun resetReturnsSavedAndCancelledToIdleOnly() {
        assertEquals(VoiceNoteState.Idle, VoiceNoteMachine.reset(VoiceNoteState.Saved("/x.m4a", 1L)))
        assertEquals(VoiceNoteState.Idle, VoiceNoteMachine.reset(VoiceNoteState.Cancelled))
        val recording = VoiceNoteState.Recording(1L)
        assertEquals(recording, VoiceNoteMachine.reset(recording))
    }

    @Test
    fun fullCycleIdleToRecordingToSavedToIdle() {
        var s: VoiceNoteState = VoiceNoteState.Idle
        s = VoiceNoteMachine.start(s)
        s = VoiceNoteMachine.tick(s, 12_000L)
        s = VoiceNoteMachine.stop(s, "/inbox/n.m4a", 12_000L)
        assertEquals(VoiceNoteState.Saved("/inbox/n.m4a", 12_000L), s)
        s = VoiceNoteMachine.reset(s)
        assertEquals(VoiceNoteState.Idle, s)
    }

    @Test
    fun cancelledCycleStartsAgainCleanly() {
        var s: VoiceNoteState = VoiceNoteMachine.start(VoiceNoteState.Idle)
        s = VoiceNoteMachine.reset(VoiceNoteMachine.cancel(s))
        assertEquals(VoiceNoteState.Recording(0L), VoiceNoteMachine.start(s))
    }
}
