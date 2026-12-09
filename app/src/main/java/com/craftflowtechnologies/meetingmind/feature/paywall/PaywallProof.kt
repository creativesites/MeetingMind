package com.craftflowtechnologies.meetingmind.feature.paywall

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus

/** A finished recording, as the paywall needs it: its title for the feature preview, its length for a tower. */
data class RecentRecording(val title: String, val createdAt: Long, val durationMs: Long)

/**
 * The person's own numbers, read from their database: finished recordings (one tower each) and promises kept (commitments
 * marked complete). Nothing here is estimated. A count the person doesn't have is zero, and the copy then leaves it out.
 */
data class ProofCounts(
    val recordings: Int = 0,
    val promisesKept: Int = 0,
    /** Every finished recording's length, oldest first. */
    val durationsMs: List<Long> = emptyList(),
    /** The latest few recordings, newest first. */
    val recent: List<RecentRecording> = emptyList()
)

object PaywallProof {
    /** The skyline shows at most this many towers; the proof line still states the real count. */
    const val MAX_TOWERS = 14

    /** Reads the counts from the notes database. Finished recordings and completed commitments only. */
    suspend fun load(database: MeetMindDatabase): ProofCounts {
        val meetings = database.meetingDao().getMeetingsWithStatus("READY").sortedBy { it.createdAt }
        val promises = database.itemDao().allLive().count {
            it.reviewed && it.kind == ItemKind.COMMITMENT.name && it.status == ItemStatus.COMPLETED.name
        }
        return ProofCounts(
            recordings = meetings.size,
            promisesKept = promises,
            durationsMs = meetings.map { it.durationMs },
            // Only titles are hidden: a journal recording still counts, but its title stays in the locked journal.
            recent = meetings.filterNot { com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hides(it.recordingType) }
                .takeLast(3).reversed().map { RecentRecording(it.title, it.createdAt, it.durationMs) }
        )
    }

    /**
     * One height per tower, in dp, for the latest [MAX_TOWERS] recordings. A tower grows with the recording's length
     * (48 dp for none, 112 dp for an hour or more), so a longer meeting stands taller.
     */
    fun towerHeightsDp(durationsMs: List<Long>): List<Int> =
        durationsMs.takeLast(MAX_TOWERS).map { ms ->
            val minutes = (ms / 60_000L).coerceIn(0L, 60L)
            48 + (minutes * 64 / 60).toInt()
        }

    /**
     * The proof line from real counts. With no recordings it names none: "Your first recording starts your skyline."
     * Promises are said only for work (or for a mix of spaces, which includes work), and only when there are some.
     */
    fun proofLine(spaces: Set<NotebookSpace>, proof: ProofCounts): String {
        if (proof.recordings <= 0) return "Your first recording starts your skyline. Pro keeps all of it working."
        val n = proof.recordings
        val space = spaces.singleOrNull()
        val noun = when (space) {
            NotebookSpace.WORK -> if (n == 1) "meeting" else "meetings"
            NotebookSpace.LEARNING -> if (n == 1) "lecture" else "lectures"
            NotebookSpace.PERSONAL -> if (n == 1) "voice note" else "voice notes"
            else -> if (n == 1) "recording" else "recordings"
        }
        val m = proof.promisesKept
        val promisesShown = m > 0 && (space == null || space == NotebookSpace.WORK)
        val kept = if (promisesShown) {
            "You've kept $n $noun and $m ${if (m == 1) "promise" else "promises"} so far."
        } else {
            "You've kept $n $noun so far."
        }
        return "$kept Pro keeps all of it working."
    }
}
