package com.craftflowtechnologies.meetingmind.feature.paywall

import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MomentChipsTest {

    @Test fun `chips show only real, non-zero counts in a fixed order`() {
        val chips = noteCountChips(NoteCounts(decisions = 3, tasks = 5, promises = 1))
        assertEquals(
            listOf(NoteCountChip(NoteCountKind.DECISIONS, 3), NoteCountChip(NoteCountKind.TASKS, 5), NoteCountChip(NoteCountKind.PROMISES, 1)),
            chips
        )
    }

    @Test fun `zero and unknown counts are hidden, never shown as zero`() {
        assertEquals(
            listOf(NoteCountChip(NoteCountKind.TASKS, 2)),
            noteCountChips(NoteCounts(decisions = 0, tasks = 2, promises = null))
        )
        assertTrue(noteCountChips(NoteCounts(decisions = 0, tasks = 0, promises = 0)).isEmpty())
        assertTrue(noteCountChips(NoteCounts(decisions = null, tasks = null, promises = null)).isEmpty())
        assertTrue(noteCountChips(null).isEmpty())
    }

    @Test fun `a note with only promises shows only the promise chip`() {
        assertEquals(
            listOf(NoteCountChip(NoteCountKind.PROMISES, 1)),
            noteCountChips(NoteCounts(decisions = 0, tasks = null, promises = 1))
        )
    }

    @Test fun `allowance choices - get pro needs plans, phone needs a path, waiting is always there`() {
        assertEquals(
            listOf(AllowanceChoice.GET_PRO, AllowanceChoice.NOTES_ON_PHONE, AllowanceChoice.WAIT),
            allowanceChoices(plansAvailable = true, phoneAvailable = true)
        )
        assertEquals(listOf(AllowanceChoice.WAIT), allowanceChoices(plansAvailable = false, phoneAvailable = false))
        assertEquals(
            listOf(AllowanceChoice.NOTES_ON_PHONE, AllowanceChoice.WAIT),
            allowanceChoices(plansAvailable = false, phoneAvailable = true)
        )
        assertEquals(
            listOf(AllowanceChoice.GET_PRO, AllowanceChoice.WAIT),
            allowanceChoices(plansAvailable = true, phoneAvailable = false)
        )
    }

    @Test fun `only get pro opens a paywall moment`() {
        assertEquals(PaywallTrigger.USAGE_EXHAUSTED, allowanceChoicePaywall(AllowanceChoice.GET_PRO))
        assertNull(allowanceChoicePaywall(AllowanceChoice.NOTES_ON_PHONE))
        assertNull(allowanceChoicePaywall(AllowanceChoice.WAIT))
    }

    @Test fun `the weekly line is only for a week with meetings`() {
        assertTrue(weeklyProLineWanted(1))
        assertTrue(!weeklyProLineWanted(0))
    }

    @Test fun `the reset date reads as day and month, and is absent when unknown`() {
        assertNull(resetDateLabel(0L, Locale.UK))
        // 1 January 2027, 12:00 UTC: the day is the same in every zone a phone can be in.
        assertEquals("1 January", resetDateLabel(1_798_804_800_000L, Locale.UK))
    }
}
