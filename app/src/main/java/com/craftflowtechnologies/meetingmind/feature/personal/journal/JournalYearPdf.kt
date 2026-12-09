package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.content.Context
import android.net.Uri
import com.craftflowtechnologies.meetingmind.core.export.ExportBlock
import com.craftflowtechnologies.meetingmind.core.export.ExportDocument
import com.craftflowtechnologies.meetingmind.core.export.ListKind
import com.craftflowtechnologies.meetingmind.core.export.PdfDocumentRenderer
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A volume of the journal printed as a PDF: a contents list, then each page on its own sheet with
 * its photos, doodles and tickets, the place and weather, and any pressed flower. Sealed pages
 * stay out until they open. Written on the phone with Android's own PDF writer; nothing leaves it
 * unless the person shares the file.
 */
object JournalYearPdf {

    private val Long: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)
    private val Short: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val Printed: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

    /** The pages that go in: readable today, with words or pictures, oldest first, as a book reads. */
    fun pages(entries: List<JournalEntry>, today: LocalDate): List<JournalEntry> =
        entries.filter { !it.isSealed(today) && !it.writing && (it.paragraphs.isNotEmpty() || it.pictures.isNotEmpty()) }
            .sortedWith(compareBy<JournalEntry> { it.date }.thenBy { it.createdAt })

    /** How many pages were left out because they are sealed. */
    fun sealedCount(entries: List<JournalEntry>, today: LocalDate): Int = entries.count { it.isSealed(today) }

    /** The printed title: "Journal 2026", "Running", "Your journal". */
    fun title(year: Int?, book: String?): String = book?.takeIf { it.isNotBlank() } ?: year?.let { "Journal $it" } ?: "Your journal"

    /** "Journal 2026.pdf": a name a file picker accepts. */
    fun fileName(title: String): String {
        val clean = title.replace(Regex("[\\\\/:*?\"<>|]"), " ").replace(Regex("\\s+"), " ").trim().take(60)
        return "${clean.ifBlank { "Journal" }}.pdf"
    }

    /** The volume as an export document. Pure, so it is tested on the JVM. */
    fun document(entries: List<JournalEntry>, title: String, owner: String, today: LocalDate): ExportDocument {
        val pages = pages(entries, today)
        val numbers = JournalEntries.pageNumbers(pages)
        val who = owner.trim().takeIf { it.isNotEmpty() }?.let { "$it’s journal" } ?: "Your journal"
        val span = if (pages.isEmpty()) null else {
            val first = pages.first().date; val last = pages.last().date
            if (first == last) first.format(Printed) else "${first.format(Short)} ${first.year} to ${last.format(Short)} ${last.year}"
        }
        val subtitle = listOfNotNull(who, "${pages.size} ${if (pages.size == 1) "page" else "pages"}", span).joinToString(" · ")

        val blocks = buildList {
            add(ExportBlock.Heading(2, RichText.plain("Contents")))
            if (pages.isEmpty()) add(ExportBlock.Paragraph(RichText.plain("No pages to print yet.")))
            pages.forEach { e ->
                add(ExportBlock.ListItem(ListKind.BULLET, RichText.plain("p. ${numbers[e.id]}  ·  ${e.date.format(Short)}  ·  ${pageTitle(e)}")))
            }
            pages.forEach { e -> addAll(page(e, numbers[e.id] ?: 0)) }
        }
        val closing = buildList {
            add("Printed from your journal on ${today.format(Printed)}.")
            val sealed = sealedCount(entries, today)
            if (sealed > 0) add("$sealed sealed ${if (sealed == 1) "page stays" else "pages stay"} out until ${if (sealed == 1) "it opens" else "they open"}.")
        }
        return ExportDocument(title = title, subtitle = subtitle, blocks = blocks, closingNotes = closing, serifBody = true)
    }

    private fun pageTitle(e: JournalEntry) = e.title.ifBlank { "A page" }

    /** One journal page: on a fresh sheet, its heading, the day's details, the words, the pictures. */
    internal fun page(e: JournalEntry, number: Int): List<ExportBlock> = buildList {
        add(ExportBlock.PageBreak)
        add(ExportBlock.Heading(1, RichText.plain(pageTitle(e))))
        val details = listOfNotNull(
            e.date.format(Long),
            "page $number",
            e.shownMood?.label,
            e.extras.place,
            e.extras.weather?.let { w -> listOfNotNull(w.label, e.extras.temperature).joinToString(" ") }
        )
        add(ExportBlock.Paragraph(RichText.plain(details.joinToString("  ·  "))))
        e.prompt?.takeIf { it.isNotBlank() }?.let { add(ExportBlock.Quote(RichText.plain(it))) }
        e.paragraphs.filter { it.isNotBlank() }.forEach { add(ExportBlock.Paragraph(RichText.plain(it))) }
        e.pictures.forEach { p ->
            val caption = p.caption ?: when (p.kind) { PageMediaKind.DOODLE -> "A doodle"; PageMediaKind.TICKET -> "A ticket"; else -> null }
            add(ExportBlock.Image(p.path, caption))
        }
        val voices = e.media.count { it.kind == PageMediaKind.VOICE }
        val videos = e.media.count { it.kind == PageMediaKind.VIDEO }
        val kept = listOfNotNull(
            e.bloom?.let { "Pressed flower: $it" },
            e.extras.song?.let { "Song: $it" },
            voices.takeIf { it > 0 }?.let { if (it == 1) "A voice note, kept in the app" else "$it voice notes, kept in the app" },
            videos.takeIf { it > 0 }?.let { if (it == 1) "A video, kept in the app" else "$it videos, kept in the app" }
        )
        if (kept.isNotEmpty()) add(ExportBlock.Excerpt(null, kept.joinToString("\n")))
    }

    /** Writes the PDF to [uri] (from the system's save dialog). Returns how many pages went in. */
    suspend fun write(context: Context, uri: Uri, entries: List<JournalEntry>, title: String, owner: String, today: LocalDate): Int =
        withContext(Dispatchers.IO) {
            val doc = document(entries, title, owner, today)
            context.contentResolver.openOutputStream(uri)?.use { PdfDocumentRenderer.render(doc, it) } ?: error("Couldn't write the file.")
            pages(entries, today).size
        }
}
