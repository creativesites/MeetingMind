package com.craftflowtechnologies.meetingmind.feature.personal.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReadingDocsTest {
    private val today = LocalDate.of(2026, 12, 23)

    private fun entry(id: String, date: LocalDate, vararg paragraphs: String, sealed: Boolean = false, hidden: Boolean = false, kept: String? = null, asked: List<String> = emptyList()) =
        JournalEntry(
            id, date, date.toEpochDay(), "Page $id", paragraphs.toList(), asked = asked, keptLine = kept,
            sealedUntil = if (sealed) today.plusDays(30) else null, noResurface = hidden
        )

    private fun text(doc: ReadingDoc) = doc.blocks.joinToString(" ") { it.toString() }

    @Test fun `the board holds the whole page, its questions apart`() {
        val e = entry("a", today.minusDays(1), "First.", "What would you say?", "Nothing.", asked = listOf("What would you say?"), kept = "First.")
        val doc = ReadingDocs.page(e, today)
        assertEquals(
            listOf(ReadingBlock.Paragraph("First."), ReadingBlock.Question("What would you say?"), ReadingBlock.Paragraph("Nothing."), ReadingBlock.Kept("First.")),
            doc.blocks
        )
        assertEquals(1, doc.minutes)
    }

    @Test fun `a sealed page hands over no words`() {
        val doc = ReadingDocs.page(entry("s", today, "Secret.", sealed = true, kept = "Secret."), today)
        assertTrue(doc.sealed)
        assertTrue("Secret" !in text(doc) && "Page s" !in doc.title)
    }

    @Test fun `a thread is someone on two open pages or more, in your own sentences`() {
        val a = entry("a", today.minusDays(1), "I rang Mum after work. It was short.")
        val b = entry("b", today.minusDays(9), "Lunch with mum on the porch.")
        val hidden = entry("c", today.minusDays(3), "Mum and I argued.", hidden = true)
        val sealed = entry("d", today.minusDays(4), "Mum, one day you will read this.", sealed = true)
        val all = listOf(a, hidden, sealed, b)
        assertEquals("Mum", ReadingDocs.threadFor(a, all, today))
        val doc = ReadingDocs.thread("Mum", all, today)
        assertEquals("A thread · 2 pages", doc.kicker)
        assertTrue("argued" !in text(doc) && "one day" !in text(doc) && "short" !in text(doc))
        assertNull(ReadingDocs.threadFor(a, listOf(a, hidden, sealed), today))
        assertNull(ReadingDocs.threadFor(sealed, all, today))
    }

    @Test fun `kept lines come back on this day, never from sealed or hidden pages`() {
        val lastYear = LocalDate.of(2025, 12, 23)
        val open = entry("a", lastYear, "x", kept = "I can do hard things.")
        val hidden = entry("b", lastYear, "x", kept = "Hidden line.", hidden = true)
        val sealed = entry("c", lastYear, "x", kept = "Sealed line.", sealed = true)
        assertEquals("a", ReadingDocs.onThisDay(listOf(hidden, sealed, open), today)?.id)
        val doc = ReadingDocs.keptLines(listOf(hidden, sealed, open), today)
        assertNotNull(doc.blocks.firstOrNull { it == ReadingBlock.Kept("I can do hard things.") })
        assertTrue("Hidden line" !in text(doc) && "Sealed line" !in text(doc))
    }
}
