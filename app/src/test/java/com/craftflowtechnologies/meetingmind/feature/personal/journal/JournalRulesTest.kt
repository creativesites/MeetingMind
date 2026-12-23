package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class JournalRulesTest {
    @Test fun `a page becomes the question, its paragraphs and the margin exchange`() {
        val draft = JournalPageDraft(
            text = "First thought.\n\nSecond thought.", mood = JournalMood.LIGHT, hand = true, prompt = "What mattered?",
            bloom = "Lunch walk", marginQuestion = "Who could you tell?", marginAnswer = "My sister."
        )
        val blocks = JournalNote.blocks(draft)
        assertEquals(listOf(NoteBlockType.QUOTE, NoteBlockType.PARAGRAPH, NoteBlockType.PARAGRAPH, NoteBlockType.QUOTE, NoteBlockType.PARAGRAPH), blocks.map { it.type })
        assertEquals(listOf("What mattered?", "First thought.", "Second thought.", "Who could you tell?", "My sister."), blocks.map { it.content.text })
        val meta = JournalNote.metadata(draft, 15)
        assertEquals("LIGHT", meta[JournalKeys.MOOD])
        assertEquals("Lunch walk", meta[JournalKeys.BLOOM])
        assertEquals("1", meta[JournalKeys.HAND])
        assertEquals("Who could you tell?", meta[JournalKeys.MARGIN])
        assertEquals("15", meta[JournalKeys.PAGE])
        assertEquals(JournalMood.LIGHT, JournalNote.mood(meta))
    }

    @Test fun `an unanswered margin question is not kept, and an empty page is empty`() {
        val draft = JournalPageDraft(text = "Words", marginQuestion = "Who could you tell?")
        assertNull(JournalNote.metadata(draft, 1)[JournalKeys.MARGIN])
        assertEquals(1, JournalNote.blocks(draft).size)
        assertTrue(JournalPageDraft(text = "  ", prompt = "Q").isEmpty)
        assertFalse(JournalPageDraft(marginAnswer = "yes").isEmpty)
    }

    @Test fun `every answered question joins the page, the open one too`() {
        val draft = JournalPageDraft(
            text = "Words.", answered = listOf(JournalQa("First?", "Yes.")), marginQuestion = "Second?", marginAnswer = "No. "
        )
        assertEquals(listOf("Words.", "First?", "Yes.", "Second?", "No."), JournalNote.blocks(draft).map { it.content.text })
        assertEquals("First?\nSecond?", JournalNote.metadata(draft, 1)[JournalKeys.MARGIN])
        assertFalse(JournalPageDraft(answered = listOf(JournalQa("Q?", "A"))).isEmpty)
    }

    @Test fun `the page is dated in words and numbered`() {
        val d = LocalDate.of(2026, 12, 2)
        assertEquals("Wednesday", JournalDates.weekday(d, Locale.UK))
        assertEquals("2 DECEMBER 2026 · PAGE 15", JournalDates.line(d, 15, Locale.UK))
        assertEquals("Wednesday, 2 December", JournalDates.title(d, Locale.UK))
        assertTrue(JournalDates.yearAgo(LocalDate.of(2025, 12, 2), d))
        assertFalse(JournalDates.yearAgo(LocalDate.of(2026, 12, 2), d))
        assertFalse(JournalDates.yearAgo(LocalDate.of(2025, 12, 3), d))
    }
}
