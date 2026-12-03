package com.craftflowtechnologies.meetingmind.feature.paywall

import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaywallProofTest {
    private val minute = 60_000L

    @Test fun `the proof line uses the real counts for work`() {
        val line = PaywallProof.proofLine(setOf(NotebookSpace.WORK), ProofCounts(recordings = 6, promisesKept = 14))
        assertEquals("You've kept 6 meetings and 14 promises so far. Pro keeps all of it working.", line)
    }

    @Test fun `singular counts read as singular`() {
        assertEquals(
            "You've kept 1 meeting and 1 promise so far. Pro keeps all of it working.",
            PaywallProof.proofLine(setOf(NotebookSpace.WORK), ProofCounts(recordings = 1, promisesKept = 1))
        )
        assertEquals(
            "You've kept 1 lecture so far. Pro keeps all of it working.",
            PaywallProof.proofLine(setOf(NotebookSpace.LEARNING), ProofCounts(recordings = 1))
        )
    }

    @Test fun `promises are said for work only, and only when there are some`() {
        assertEquals(
            "You've kept 4 lectures so far. Pro keeps all of it working.",
            PaywallProof.proofLine(setOf(NotebookSpace.LEARNING), ProofCounts(recordings = 4, promisesKept = 9))
        )
        assertEquals(
            "You've kept 3 meetings so far. Pro keeps all of it working.",
            PaywallProof.proofLine(setOf(NotebookSpace.WORK), ProofCounts(recordings = 3, promisesKept = 0))
        )
    }

    @Test fun `a mix of spaces keeps the general noun`() {
        assertEquals(
            "You've kept 2 recordings so far. Pro keeps all of it working.",
            PaywallProof.proofLine(setOf(NotebookSpace.FAITH, NotebookSpace.PERSONAL), ProofCounts(recordings = 2))
        )
    }

    @Test fun `with no recordings the line names no number`() {
        val line = PaywallProof.proofLine(setOf(NotebookSpace.WORK), ProofCounts(recordings = 0, promisesKept = 5))
        assertFalse(line, line.any { it.isDigit() })
        assertEquals("Your first recording starts your skyline. Pro keeps all of it working.", line)
    }

    @Test fun `one tower per recording, the latest twelve to fourteen at most`() {
        assertTrue(PaywallProof.towerHeightsDp(emptyList()).isEmpty())
        assertEquals(3, PaywallProof.towerHeightsDp(listOf(minute, minute, minute)).size)
        assertEquals(PaywallProof.MAX_TOWERS, PaywallProof.towerHeightsDp(List(30) { minute }).size)
    }

    @Test fun `a tower grows with the length of its recording, within the design's range`() {
        assertEquals(listOf(48), PaywallProof.towerHeightsDp(listOf(0L)))
        assertEquals(listOf(80), PaywallProof.towerHeightsDp(listOf(30 * minute)))
        assertEquals(listOf(112), PaywallProof.towerHeightsDp(listOf(60 * minute)))
        assertEquals("an hour or more stops at the top", listOf(112), PaywallProof.towerHeightsDp(listOf(180 * minute)))
    }
}
