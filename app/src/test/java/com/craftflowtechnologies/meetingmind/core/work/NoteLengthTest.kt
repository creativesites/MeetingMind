package com.craftflowtechnologies.meetingmind.core.work

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteLengthTest {
    private val min = 60_000L

    @Test fun `total is the sum of the parts, and null when no part has a length`() {
        assertEquals(46 * min, NoteLengths.totalDurationMs(listOf(NoteRecordingPart(46 * min, emptyList()))))
        assertEquals(30 * min, NoteLengths.totalDurationMs(listOf(NoteRecordingPart(10 * min, emptyList()), NoteRecordingPart(20 * min, emptyList()))))
        assertNull(NoteLengths.totalDurationMs(emptyList()))
        assertNull(NoteLengths.totalDurationMs(listOf(NoteRecordingPart(0L, listOf(0L)))))
    }

    @Test fun `marks become fractions of the length`() {
        val parts = listOf(NoteRecordingPart(100_000L, listOf(0L, 25_000L, 50_000L, 100_000L)))
        assertEquals(listOf(0f, 0.25f, 0.5f, 1f), NoteLengths.keyMomentFractions(parts))
    }

    @Test fun `a second recording's marks come after the first recording's length`() {
        val parts = listOf(
            NoteRecordingPart(60_000L, listOf(30_000L)),
            NoteRecordingPart(40_000L, listOf(10_000L))
        )
        // 30 s into a 100 s note, and 60 s + 10 s = 70 s.
        assertEquals(listOf(0.3f, 0.7f), NoteLengths.keyMomentFractions(parts))
    }

    @Test fun `marks outside their recording or with no length are dropped`() {
        val parts = listOf(
            NoteRecordingPart(10_000L, listOf(-1L, 5_000L, 10_001L)),
            NoteRecordingPart(0L, listOf(0L))
        )
        assertEquals(listOf(0.5f), NoteLengths.keyMomentFractions(parts))
        assertEquals(emptyList<Float>(), NoteLengths.keyMomentFractions(listOf(NoteRecordingPart(0L, listOf(0L)))))
    }

    @Test fun `duplicate marks show once`() {
        val parts = listOf(NoteRecordingPart(10_000L, listOf(5_000L, 5_000L)))
        assertEquals(listOf(0.5f), NoteLengths.keyMomentFractions(parts))
    }

    @Test fun `more than the maximum is spread evenly and stays sorted`() {
        val marks = (0 until 30).map { it * 1_000L }
        val out = NoteLengths.keyMomentFractions(listOf(NoteRecordingPart(30_000L, marks.shuffled(java.util.Random(7)))), max = 8)
        assertEquals(8, out.size)
        assertEquals(0f, out.first(), 0f)
        assertEquals(29f / 30f, out.last(), 1e-6f)
        assertEquals(out.sorted(), out)
        assertEquals(out.size, out.distinct().size)
    }

    @Test fun `the default maximum is eight`() {
        val marks = (0 until 20).map { it * 1_000L }
        assertEquals(NoteLengths.MAX_KEY_MOMENTS, NoteLengths.keyMomentFractions(listOf(NoteRecordingPart(20_000L, marks))).size)
    }
}
