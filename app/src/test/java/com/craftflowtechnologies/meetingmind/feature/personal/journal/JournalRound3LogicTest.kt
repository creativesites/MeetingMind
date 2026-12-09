package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.graphics.Bitmap
import android.graphics.Canvas
import com.craftflowtechnologies.meetingmind.core.export.ExportBlock
import com.craftflowtechnologies.meetingmind.core.export.PdfDocumentRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

/** Turning pages one at a time, pressed flowers, and a year printed as a PDF. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalRound3LogicTest {
    private val today = LocalDate.of(2026, 12, 9)
    private fun page(id: String, date: LocalDate, text: List<String> = listOf("Words."), bloom: String? = null, media: List<PageMedia> = emptyList(), createdAt: Long = 1) =
        JournalEntry(id, date, createdAt, "Page $id", text, bloom = bloom, media = media)

    @Test fun a_swipe_carries_over_past_a_third_or_with_a_flick() {
        assertEquals(1, PageTurn.settle(0, 5, 0.5f, 0f))
        assertEquals(0, PageTurn.settle(0, 5, 0.2f, 0f))
        assertEquals(1, PageTurn.settle(0, 5, 0.1f, -2000f))
        // A flick the other way doesn't carry a forward turn.
        assertEquals(0, PageTurn.settle(0, 5, 0.1f, 2000f))
        assertEquals(2, PageTurn.settle(3, 5, -0.6f, 0f))
        assertEquals(2, PageTurn.settle(3, 5, -0.05f, 1500f))
        assertEquals(3, PageTurn.settle(3, 5, 0f, -3000f))
    }

    @Test fun pages_hold_at_the_first_and_last_leaf() {
        assertEquals(4, PageTurn.settle(4, 5, 0.9f, 0f))
        assertEquals(0, PageTurn.settle(0, 5, -0.9f, 0f))
        assertEquals(0f, PageTurn.drag(0f, 100f, 1000f, 0, 5), 0f)
        assertEquals(0.1f, PageTurn.drag(0f, -100f, 1000f, 0, 5), 0.0001f)
        assertEquals(0f, PageTurn.drag(0f, -100f, 1000f, 4, 5), 0f)
        assertEquals(-0.1f, PageTurn.drag(0f, 100f, 1000f, 4, 5), 0.0001f)
        assertEquals(1f, PageTurn.drag(0.95f, -500f, 1000f, 1, 5), 0f)
        assertEquals(0, PageTurn.settle(0, 1, 0.9f, 0f))
    }

    @Test fun blooms_come_newest_first_with_their_day() {
        val at = { d: LocalDate -> d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 3_600_000 }
        val blooms = JournalBlooms.of(listOf("Walk" to at(today.minusDays(10)), "Read" to at(today), "Old" to null), ZoneOffset.UTC)
        assertEquals(listOf("Read", "Walk", "Old"), blooms.map { it.title })
        assertEquals(today, blooms.first().day)
        assertNull(blooms.last().day)
        assertEquals(listOf("Read", "Walk", "Old"), JournalBlooms.forNewPage(blooms, today))
        assertEquals(listOf("Walk", "Read", "Old"), JournalBlooms.forNewPage(blooms, today.minusDays(10)))
    }

    @Test fun a_flower_waits_on_the_day_it_bloomed_until_it_is_pressed() {
        val blooms = listOf(JournalBloom("Read", today), JournalBloom("Walk", today.minusDays(3)))
        val a = page("a", today); val b = page("b", today)
        assertEquals("Read", JournalBlooms.waiting(a, blooms, listOf(a, b))?.title)
        // Pressed into another page that day: no longer waiting.
        val pressed = b.copy(bloom = "Read")
        assertNull(JournalBlooms.waiting(a, blooms, listOf(a, pressed)))
        assertNull(JournalBlooms.waiting(pressed, blooms, listOf(a, pressed)))
        assertNull(JournalBlooms.waiting(page("c", today.minusDays(1)), blooms, emptyList()))
        assertEquals("Walk", JournalBlooms.waiting(page("d", today.minusDays(3)), blooms, emptyList())?.title)
    }

    private val year = listOf(
        page("late", LocalDate.of(2026, 11, 2), listOf("Leaves.", "Rain."), bloom = "Walk",
            media = listOf(PageMedia("p", PageMediaKind.PHOTO, "/x.jpg", caption = "gold"), PageMedia("v", PageMediaKind.VOICE, "/x.m4a", durationMs = 9_000))),
        page("early", LocalDate.of(2026, 1, 4)),
        page("sealed", LocalDate.of(2026, 6, 1)).copy(sealedUntil = LocalDate.of(2027, 6, 1)),
        page("writing", LocalDate.of(2026, 6, 2), emptyList()).copy(writing = true),
        page("blank", LocalDate.of(2026, 6, 3), emptyList())
    )

    @Test fun the_pdf_takes_readable_pages_oldest_first() {
        assertEquals(listOf("early", "late"), JournalYearPdf.pages(year, today).map { it.id })
        assertEquals(1, JournalYearPdf.sealedCount(year, today))
        assertEquals("Journal 2026", JournalYearPdf.title(2026, null))
        assertEquals("Travel", JournalYearPdf.title(2026, "Travel"))
        assertEquals("Your journal", JournalYearPdf.title(null, " "))
        assertEquals("Trips Lisbon.pdf", JournalYearPdf.fileName("Trips/ Lisbon"))
        assertEquals("Journal.pdf", JournalYearPdf.fileName("???"))
    }

    @Test fun the_pdf_has_contents_then_a_sheet_for_each_page() {
        val doc = JournalYearPdf.document(year, "Journal 2026", "Ama", today)
        assertEquals("Journal 2026", doc.title)
        assertTrue(doc.subtitle!!.startsWith("Ama’s journal · 2 pages"))
        assertEquals(2, doc.blocks.count { it is ExportBlock.ListItem })
        assertEquals(2, doc.blocks.count { it == ExportBlock.PageBreak })
        assertEquals(listOf("/x.jpg"), doc.blocks.filterIsInstance<ExportBlock.Image>().map { it.path })
        val kept = doc.blocks.filterIsInstance<ExportBlock.Excerpt>().single().text
        assertTrue(kept.contains("Pressed flower: Walk"))
        assertTrue(kept.contains("A voice note"))
        assertTrue(doc.closingNotes.any { it.contains("1 sealed page stays out") })
        assertTrue(doc.serifBody)
    }

    @Test fun the_pdf_lays_out_a_cover_page_and_one_sheet_per_page() {
        // Without photos: a missing file decodes as a stand-in bitmap under Robolectric and takes room.
        val doc = JournalYearPdf.document(year.map { it.copy(media = emptyList()) }, "Journal 2026", "", today)
        var begun = 0
        val pages = PdfDocumentRenderer.layOut(doc, object : PdfDocumentRenderer.PageSink {
            override fun begin(pageNumber: Int, width: Int, height: Int): Canvas { begun++; return Canvas(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)) }
            override fun end() {}
        })
        assertEquals(3, pages)
        assertEquals(3, begun)
        assertTrue(JournalYearPdf.document(emptyList(), "Journal 2026", "", today).blocks.any { it is ExportBlock.Paragraph })
    }
}
