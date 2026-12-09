package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.core.model.Attachment
import com.craftflowtechnologies.meetingmind.core.model.AttachmentKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** The rules behind the journal's second round: media, extras, the shelf, memories, seals and the book. */
class JournalRound2LogicTest {
    private val today = LocalDate.of(2026, 12, 8)
    private fun page(id: String, date: LocalDate, mood: JournalMood? = null, media: List<PageMedia> = emptyList(), text: String = "Words.", book: String? = null) =
        JournalEntry(id, date, date.toEpochDay(), "Page $id", listOf(text), mood = mood, media = media, book = book)

    private fun attachment(kind: AttachmentKind, caption: String? = null) =
        Attachment("a", "n", kind, "/x", "x/y", 1, caption = caption, durationMs = 9_000, createdAt = 1)

    @Test fun attachments_become_page_media_by_kind_and_caption() {
        assertEquals(PageMediaKind.PHOTO, PageMedia.from(attachment(AttachmentKind.IMAGE, "the gold bit"))?.kind)
        assertEquals("the gold bit", PageMedia.from(attachment(AttachmentKind.IMAGE, "the gold bit"))?.caption)
        assertEquals(PageMediaKind.DOODLE, PageMedia.from(attachment(AttachmentKind.IMAGE, PageMedia.DOODLE))?.kind)
        assertNull(PageMedia.from(attachment(AttachmentKind.IMAGE, PageMedia.DOODLE))?.caption)
        assertEquals(PageMediaKind.TICKET, PageMedia.from(attachment(AttachmentKind.IMAGE, PageMedia.TICKET))?.kind)
        assertEquals(PageMediaKind.VIDEO, PageMedia.from(attachment(AttachmentKind.VIDEO))?.kind)
        assertEquals(PageMediaKind.VOICE, PageMedia.from(attachment(AttachmentKind.AUDIO, PageMedia.VOICE))?.kind)
        assertNull(PageMedia.from(attachment(AttachmentKind.FILE)))
        assertTrue(PageMedia.from(attachment(AttachmentKind.IMAGE, PageMedia.TICKET))!!.isPicture)
        assertFalse(PageMedia.from(attachment(AttachmentKind.VIDEO))!!.isPicture)
    }

    @Test fun extras_read_from_metadata_and_ignore_junk() {
        val e = PageKeys.extras(mapOf(
            PageKeys.STICKERS to "SUN, NOPE,LEAF,HEART,RAIN,STAR,TEA,MOON",
            PageKeys.PLACE to "  River path ", PageKeys.WEATHER to "SUNNY", PageKeys.TEMPERATURE to "27°", PageKeys.SONG to ""
        ))
        assertEquals(PageKeys.MAX_STICKERS, e.stickers.size)
        assertEquals(JournalSticker.SUN, e.stickers.first())
        assertEquals("River path", e.place)
        assertEquals(JournalWeather.SUNNY, e.weather)
        assertNull(e.song)
        assertTrue(e.hasStamp)
        assertTrue(PageKeys.extras(emptyMap()).isEmpty)
        assertNull(PageKeys.sealedUntil(mapOf(PageKeys.SEALED_UNTIL to "someday")))
    }

    @Test fun the_shelf_round_trips_and_survives_bad_json() {
        val s = JournalShelf("Ama", BookCover.CLAY, BookPaper.KRAFT, listOf(TopicBook("b1", "Travel", BookCover.BLUE_LINEN, BookPaper.DOTTED, 5)), sundayMemories = true)
        assertEquals(s, JournalShelf.fromJson(s.toJson()))
        assertEquals(JournalShelf(), JournalShelf.fromJson("{broken"))
        assertEquals(JournalShelf(), JournalShelf.fromJson(null))
        assertEquals("Travel", s.book("b1")?.name)
        assertNull(s.book(null))
    }

    @Test fun sealed_pages_are_sealed_until_their_day() {
        val e = page("s", today).copy(sealedUntil = today.plusDays(1))
        assertTrue(e.isSealed(today))
        assertFalse(e.isSealed(today.plusDays(1)))
        assertFalse(page("p", today).isSealed(today))
    }

    @Test fun page_numbers_photos_years_and_spines() {
        val photo = PageMedia("m", PageMediaKind.PHOTO, "/a.jpg")
        val pages = listOf(page("c", today, JournalMood.LIGHT), page("a", today.minusYears(1), JournalMood.HEAVY), page("b", today.minusDays(3), media = listOf(photo)))
        assertEquals(mapOf("a" to 1, "b" to 2, "c" to 3), JournalEntries.pageNumbers(pages))
        assertEquals(mapOf(5 to "/a.jpg"), JournalEntries.monthPhotos(pages, YearMonth.of(2026, 12)))
        assertEquals(listOf(2026 to 2, 2025 to 1), JournalEntries.years(pages))
        assertEquals(listOf(JournalMood.HEAVY, JournalMood.LIGHT), JournalEntries.spineInk(pages))
        val many = (1..20).map { page("p$it", today.minusDays(it.toLong()), JournalMood.entries[it % 4]) }
        assertEquals(6, JournalEntries.spineInk(many).size)
        assertEquals(listOf("t"), JournalEntries.inBook(pages + page("t", today, book = "b1"), book = "b1").map { it.id })
    }

    @Test fun memories_skip_new_sealed_hidden_and_unwritten_pages() {
        val old = page("old", today.minusMonths(3), JournalMood.HEAVY)
        val pages = listOf(
            old,
            page("new", today.minusDays(2)),
            page("light", today.minusDays(20), JournalMood.LIGHT),
            page("hidden", today.minusMonths(2)).copy(noResurface = true),
            page("sealed", today.minusMonths(2)).copy(sealedUntil = today.plusDays(5)),
            page("empty", today.minusMonths(2), text = "").copy(paragraphs = emptyList()),
            page("photo", today.minusDays(9), media = listOf(PageMedia("m", PageMediaKind.PHOTO, "/a.jpg")))
        )
        assertEquals(setOf("old", "light", "photo"), JournalMemories.candidates(pages, MemoryFilter.ANY, today).map { it.id }.toSet())
        assertEquals(listOf("light"), JournalMemories.candidates(pages, MemoryFilter.LIGHT, today).map { it.id })
        assertEquals(listOf("photo"), JournalMemories.candidates(pages, MemoryFilter.PHOTOS, today).map { it.id })
        assertEquals(listOf("old"), JournalMemories.candidates(pages, MemoryFilter.GOT_THROUGH, today).map { it.id })
        // Another never shows the same page twice running when there is a choice.
        val pool = JournalMemories.candidates(pages, MemoryFilter.ANY, today)
        repeat(10) { seed -> assertTrue(JournalMemories.pick(pool, "old", seed)?.id != "old") }
        assertEquals("old", JournalMemories.pick(listOf(old), "old", 3)?.id)
        assertNull(JournalMemories.pick(emptyList(), null, 1))
    }

    @Test fun how_long_ago() {
        assertEquals("1 year, 8 months ago", JournalMemories.ago(LocalDate.of(2025, 3, 14), LocalDate.of(2026, 12, 6)))
        assertEquals("2 years ago", JournalMemories.ago(LocalDate.of(2024, 12, 8), today))
        assertEquals("3 months ago", JournalMemories.ago(LocalDate.of(2026, 9, 1), today))
        assertEquals("3 weeks ago", JournalMemories.ago(today.minusDays(21), today))
        assertEquals("Last week", JournalMemories.ago(today.minusDays(8), today))
    }

    @Test fun seal_dates_and_the_waiting_line() {
        assertEquals(today.plusMonths(1), sealDate(SealWhen.MONTH, today, null))
        assertEquals(today.plusMonths(6), sealDate(SealWhen.HALF, today, null))
        assertEquals(today.plusYears(1), sealDate(SealWhen.YEAR, today, null))
        assertNull(sealDate(SealWhen.PICK, today, null))
        assertNull(sealDate(SealWhen.PICK, today, today))
        assertEquals(LocalDate.of(2029, 2, 3), sealDate(SealWhen.PICK, today, LocalDate.of(2029, 2, 3)))
        assertEquals("opens in 24 days", opensLine(today.plusDays(24), today))
        assertEquals("opens tomorrow", opensLine(today.plusDays(1), today))
        assertEquals("opens 3 Feb 2029", opensLine(LocalDate.of(2029, 2, 3), today))
    }

    @Test fun sunday_memory_waits_for_the_next_sunday_at_nine() {
        // Tuesday 8 Dec 2026, noon -> Sunday 13 Dec, 9:00.
        assertEquals(Duration.ofDays(4).plusHours(21), JournalReminders.delayToNextSunday(LocalDateTime.of(2026, 12, 8, 12, 0)))
        // Sunday before nine -> later that morning; after nine -> next week.
        assertEquals(Duration.ofHours(1), JournalReminders.delayToNextSunday(LocalDateTime.of(2026, 12, 13, 8, 0)))
        assertEquals(Duration.ofDays(7).minusHours(1), JournalReminders.delayToNextSunday(LocalDateTime.of(2026, 12, 13, 10, 0)))
    }

    @Test fun the_hint_under_the_closed_book() {
        assertEquals("Tap the cover to open · your first page is waiting", bookHint(emptyList(), today))
        assertEquals("Tap the cover to open · 1 page · last written today", bookHint(listOf(page("a", today)), today))
        assertEquals("Tap the cover to open · 2 pages · last written Sunday", bookHint(listOf(page("a", today.minusDays(2)), page("b", today.minusDays(9))), today))
    }
}
