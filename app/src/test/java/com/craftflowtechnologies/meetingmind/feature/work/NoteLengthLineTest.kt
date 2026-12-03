package com.craftflowtechnologies.meetingmind.feature.work

import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.Cursor
import com.craftflowtechnologies.meetingmind.core.ui.mm.NoteTranscriptStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteLengthLineTest {
    private val min = 60_000L

    private fun item(durationMs: Long?, decisions: Int = 0, promises: Int = 0) = WorkNoteItem(
        "n", "Title", "", null, RecordingType.MEETING, 0L, false, false, true, NoteTranscriptStatus.Ready, 0, Cursor(0L, "n"),
        durationMs = durationMs, decisions = decisions, promises = promises
    )

    @Test fun `length under a minute, minutes, and hours`() {
        assertEquals("<1 min", formatNoteLength(0L))
        assertEquals("<1 min", formatNoteLength(59_999L))
        assertEquals("1 min", formatNoteLength(60_000L))
        assertEquals("46 min", formatNoteLength(46 * min + 30_000L))
        assertEquals("59 min", formatNoteLength(59 * min + 59_999L))
        assertEquals("1 h", formatNoteLength(60 * min))
        assertEquals("1 h 12 min", formatNoteLength(72 * min))
        assertEquals("2 h 5 min", formatNoteLength(125 * min))
    }

    @Test fun `line shows the length, then counts only when above zero`() {
        assertEquals("46 min", noteLengthLine(item(46 * min)))
        assertEquals("46 min · 2 decisions · 4 promises", noteLengthLine(item(46 * min, decisions = 2, promises = 4)))
        assertEquals("46 min · 1 decision", noteLengthLine(item(46 * min, decisions = 1)))
        assertEquals("46 min · 1 promise", noteLengthLine(item(46 * min, promises = 1)))
        assertEquals("46 min · 3 promises", noteLengthLine(item(46 * min, decisions = 0, promises = 3)))
    }

    @Test fun `no recording length hides the whole line`() {
        assertNull(noteLengthLine(item(null, decisions = 2, promises = 4)))
        assertNull(noteLengthLine(item(0L, decisions = 2, promises = 4)))
    }
}
