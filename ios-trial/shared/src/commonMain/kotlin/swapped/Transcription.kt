package com.craftflowtechnologies.meetingmind.ai.transcription

import com.craftflowtechnologies.meetingmind.ai.transcript.CanonicalWord

// From TranscriptionCheckpoints.kt, whose saved checkpoints the trial doesn't use. The trial never
// restores a half-finished transcript, so nothing is ever already done.
enum class TranscriptionRoute { GEMINI, LOCAL }

data class DoneRegion(val startMs: Long, val endMs: Long, val route: TranscriptionRoute, val words: List<CanonicalWord>)

object Coverage {
    fun gaps(totalMs: Long, done: List<DoneRegion>): List<LongRange> {
        check(done.isEmpty()) { "The trial doesn't resume transcripts" }
        return if (totalMs > 0) listOf(0L until totalMs) else emptyList()
    }
}
