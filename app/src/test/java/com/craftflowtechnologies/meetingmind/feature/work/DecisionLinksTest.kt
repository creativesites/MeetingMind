package com.craftflowtechnologies.meetingmind.feature.work

import com.craftflowtechnologies.meetingmind.core.database.FindingRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The replaced-by links on Work > Decisions: which older decision a new one replaced, and the reverse. */
class DecisionLinksTest {
    private fun row(id: String, detail: String, text: String = id, supersedesId: String? = null) = FindingRow(
        id = id, meetingId = "m", text = text, detail = detail, answer = null, resolved = false, sourceSegmentIdsJson = "[]",
        meetingTitle = "Meeting", createdAt = 1_000L, noteId = null, recordingType = "WORK", supersedesId = supersedesId
    )

    private val oldDecision = row("old", "SUPERSEDED", "Launch on Oct 14")
    private val newDecision = row("new", "ACTIVE", "Launch on Oct 21", supersedesId = "old")

    @Test fun activeDecisionFindsTheSupersededRowItReplaced() {
        assertEquals(oldDecision, replacedDecisionOf(newDecision, listOf(oldDecision, newDecision)))
    }

    @Test fun supersededRowFindsItsReplacement() {
        assertEquals(newDecision, replacingDecisionOf(oldDecision, listOf(oldDecision, newDecision)))
    }

    @Test fun missingOldRowHidesTheLine() {
        assertNull(replacedDecisionOf(newDecision, listOf(newDecision)))
    }

    @Test fun oldRowThatIsNotSupersededDoesNotCount() {
        val notSuperseded = oldDecision.copy(detail = "ACTIVE")
        assertNull(replacedDecisionOf(newDecision, listOf(notSuperseded, newDecision)))
    }

    @Test fun decisionWithoutLinkHasNoReplacedLine() {
        assertNull(replacedDecisionOf(oldDecision, listOf(oldDecision, newDecision)))
    }

    @Test fun supersededRowWithoutReplacementInLogHasNoLine() {
        assertNull(replacingDecisionOf(oldDecision, listOf(oldDecision)))
    }

    @Test fun activeRowIsNeverTheReplacedSideOfALink() {
        assertNull(replacingDecisionOf(newDecision, listOf(oldDecision, newDecision)))
    }
}
