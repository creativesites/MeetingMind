package com.craftflowtechnologies.meetingmind.core.usage

import org.junit.Assert.assertEquals
import org.junit.Test

/** "What's left gets you": pure arithmetic, never negative, and the short-meeting wording. */
class AiTimeEstimatesTest {

    @Test fun shortLeftoverSaysOneMeetingUpToThatLength() {
        val tiles = AiTimeEstimates.freeTiles(leftMinutes = 18, asksLeft = 20, averageMeeting = 45)

        assertEquals(BuyTile(1, "meeting up to 18 min"), tiles[0])
        assertEquals(BuyTile(3, "voice memos of 5 min"), tiles[1])
        assertEquals(BuyTile(20, "asks and summaries"), tiles[2])
    }

    @Test fun tooLittleForAMeetingSaysSo() {
        val tiles = AiTimeEstimates.freeTiles(leftMinutes = 9, asksLeft = 0, averageMeeting = 45)

        assertEquals(BuyTile(0, "meetings (too short)"), tiles[0])
        assertEquals(BuyTile(1, "voice memos of 5 min"), tiles[1])
    }

    @Test fun enoughForSeveralMeetingsCountsThemAtTheAverage() {
        val tiles = AiTimeEstimates.freeTiles(leftMinutes = 100, asksLeft = 4, averageMeeting = 40)

        assertEquals(BuyTile(2, "meetings of about 40 min"), tiles[0])
        assertEquals(BuyTile(20, "voice memos of 5 min"), tiles[1])
    }

    @Test fun negativeInputsNeverShowNegatives() {
        val free = AiTimeEstimates.freeTiles(leftMinutes = -40, asksLeft = -3, averageMeeting = 45)
        val pro = AiTimeEstimates.proTiles(leftMinutes = -40, asksLeft = -3, averageMeeting = 45)

        (free + pro).forEach { assertEquals(true, it.count >= 0) }
        assertEquals(0L, free[2].count)
    }

    @Test fun proCountsLecturesMeetingsAndAsks() {
        val tiles = AiTimeEstimates.proTiles(leftMinutes = 600, asksLeft = 150, averageMeeting = 45)

        assertEquals(BuyTile(12, "lectures of about 50 min"), tiles[0])
        assertEquals(BuyTile(13, "meetings of about 45 min"), tiles[1])
        assertEquals(BuyTile(150, "asks and summaries"), tiles[2])
    }

    @Test fun averageMeetingFollowsShortRecordingsInTheLedger() {
        val rows = listOf(LedgerEntry(1, AiUsageKind.LISTENING, "a", "A", seconds = 8 * 60))

        assertEquals(8, AiTimeEstimates.averageMeetingMinutes(rows))
    }

    @Test fun averageMeetingIsTakenFromTheLedgerAndDefaultsToFortyFive() {
        assertEquals(45, AiTimeEstimates.averageMeetingMinutes(emptyList()))

        val rows = listOf(
            LedgerEntry(1, AiUsageKind.LISTENING, "a", "A", seconds = 40 * 60),
            LedgerEntry(2, AiUsageKind.LISTENING, "a", "A", seconds = 0, actions = 2),
            LedgerEntry(3, AiUsageKind.LISTENING, "b", "B", seconds = 50 * 60),
            LedgerEntry(4, AiUsageKind.ON_PHONE, "c", "C", seconds = 900)
        )
        assertEquals(45, AiTimeEstimates.averageMeetingMinutes(rows))
    }
}
