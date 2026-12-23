package com.craftflowtechnologies.meetingmind.feature.world

import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalEntry
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalMood
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalShelf
import com.craftflowtechnologies.meetingmind.feature.personal.journal.BookCover
import com.craftflowtechnologies.meetingmind.feature.personal.journal.BookPaper
import com.craftflowtechnologies.meetingmind.feature.personal.journal.TopicBook
import com.craftflowtechnologies.meetingmind.feature.world.ui.keepsakesData
import com.craftflowtechnologies.meetingmind.feature.world.ui.pageItem
import com.craftflowtechnologies.meetingmind.feature.world.ui.pagesOf
import com.craftflowtechnologies.meetingmind.feature.world.ui.shelfBooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** What the world is told about the person's pages, and what it is never told. */
class WorldMappingTest {
    private val today = LocalDate.of(2026, 12, 23)

    private fun entry(id: String, date: LocalDate, sealedUntil: LocalDate? = null, book: String? = null) = JournalEntry(
        id = id, date = date, createdAt = 0, title = "A secret title", paragraphs = listOf("Secret words."),
        mood = JournalMood.LIGHT, sealedUntil = sealedUntil, book = book
    )

    @Test fun `a sealed page hands over no title, words, mood or pictures`() {
        val item = pageItem(entry("s", today.minusDays(3), sealedUntil = today.plusDays(30)), today)
        assertTrue(item.sealed)
        assertEquals("", item.title)
        assertEquals("", item.text)
        assertNull(item.mood)
        assertTrue(item.photos.isEmpty())
    }

    @Test fun `a page from another year says which year`() {
        assertEquals("Wed 23 Dec", pageItem(entry("a", today), today).dateLabel)
        assertEquals("23 Dec 2025", pageItem(entry("b", today.minusYears(1)), today).dateLabel)
    }

    @Test fun `a capsule before its day shows that it waits, never its name`() {
        val data = keepsakesData(listOf(Triple("w", "Letter to Mum", 2_000L), Triple("r", "Old me", 500L)), now = 1_000L)
        assertEquals(listOf("Sealed", "Old me"), data.capsules.map { it.label })
        assertEquals(listOf(false, true), data.capsules.map { it.ready })
    }

    @Test fun `the shelf holds a book for each year and each book for one thing`() {
        val entries = listOf(
            entry("a", today), entry("b", today.minusYears(1)), entry("c", today.minusDays(1), book = "trip")
        )
        val shelf = JournalShelf(cover = BookCover.CLAY, books = listOf(TopicBook("trip", "The trip", BookCover.KRAFT, BookPaper.PLAIN, 0)))
        val books = shelfBooks(entries, shelf, today)
        assertEquals(listOf("year:2025", "year:2026", "book:trip"), books.map { it.id })
        assertEquals(listOf(1, 1, 1), books.map { it.pages })
        assertEquals(BookCover.CLAY.ordinal, books[1].cover)
        assertEquals(listOf("a"), pagesOf(entries, "year:2026").map { it.id })
        assertEquals(listOf("c"), pagesOf(entries, "book:trip").map { it.id })
        assertEquals(listOf("a", "b"), pagesOf(entries, null).map { it.id })
    }

    @Test fun `a new journal still has this year's book`() {
        assertEquals(listOf("year:2026"), shelfBooks(emptyList(), JournalShelf(), today).map { it.id })
    }
}
