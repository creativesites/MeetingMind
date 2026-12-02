package com.craftflowtechnologies.meetingmind.core.usage

/** One "What's left gets you" tile: a count and what it counts. */
data class BuyTile(val count: Long, val what: String)

/**
 * Pure estimates for "What's left gets you". They never go negative, and say "1 meeting up to 18 min"
 * when what is left is shorter than an average meeting.
 */
object AiTimeEstimates {
    const val DEFAULT_MEETING_MINUTES = 45
    const val LECTURE_MINUTES = 50
    const val VOICE_MEMO_MINUTES = 5
    /** Below this many minutes a meeting is not worth offering. */
    const val MIN_USEFUL_MINUTES = 15

    /**
     * The average length of a meeting the person has recorded this month and last, from the ledger:
     * the mean of each note's cloud listening time. [DEFAULT_MEETING_MINUTES] until there is one.
     */
    fun averageMeetingMinutes(entries: List<LedgerEntry>): Int {
        val perNote = entries
            .filter { it.kind == AiUsageKind.LISTENING && it.noteId != null && it.seconds > 0 }
            .groupBy { it.noteId!! }
            .mapValues { (_, rows) -> rows.sumOf { it.seconds } }
        if (perNote.isEmpty()) return DEFAULT_MEETING_MINUTES
        val minutes = perNote.values.map { it / 60.0 }.average()
        return minutes.toInt().coerceAtLeast(1)
    }

    /** Free: meetings, five-minute voice memos, asks. */
    fun freeTiles(leftMinutes: Long, asksLeft: Long, averageMeeting: Int): List<BuyTile> {
        val left = leftMinutes.coerceAtLeast(0)
        return listOf(
            meetingTile(left, averageMeeting),
            BuyTile(left / VOICE_MEMO_MINUTES, "voice memos of 5 min"),
            BuyTile(asksLeft.coerceAtLeast(0), "asks and summaries")
        )
    }

    /** Pro: lectures, meetings, asks. */
    fun proTiles(leftMinutes: Long, asksLeft: Long, averageMeeting: Int): List<BuyTile> {
        val left = leftMinutes.coerceAtLeast(0)
        return listOf(
            BuyTile(left / LECTURE_MINUTES, "lectures of about $LECTURE_MINUTES min"),
            BuyTile(left / averageMeeting.coerceAtLeast(1), "meetings of about $averageMeeting min"),
            BuyTile(asksLeft.coerceAtLeast(0), "asks and summaries")
        )
    }

    private fun meetingTile(left: Long, averageMeeting: Int): BuyTile = when {
        left >= averageMeeting -> BuyTile(left / averageMeeting, "meetings of about $averageMeeting min")
        left >= MIN_USEFUL_MINUTES -> BuyTile(1, "meeting up to $left min")
        else -> BuyTile(0, "meetings (too short)")
    }
}
