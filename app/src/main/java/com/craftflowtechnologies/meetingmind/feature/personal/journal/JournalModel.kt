package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** How the day felt, picked with a pencil circle. Optional. */
enum class JournalMood(val label: String) { HEAVY("Heavy"), TIRED("Tired"), OKAY("Okay"), LIGHT("Light") }

/** A question answered while writing: it joins the page with its answer. */
data class JournalQa(val question: String, val answer: String)

/** One page being written. Pure data, so the page can be previewed and tested on its own. */
data class JournalPageDraft(
    val text: String = "",
    val mood: JournalMood? = null,
    /** Written in the handwriting face ("Aa"). */
    val hand: Boolean = false,
    /** The question pencilled at the top, when the page answers one. */
    val prompt: String? = null,
    /** A bloomed practice pressed into the page. */
    val bloom: String? = null,
    /** Zuri's question being answered now, and the answer so far. */
    val marginQuestion: String? = null,
    val marginAnswer: String = "",
    /** Questions already answered and added to the page. */
    val answered: List<JournalQa> = emptyList()
) {
    val isEmpty: Boolean get() = text.isBlank() && marginAnswer.isBlank() && answered.isEmpty()

    /** Every exchange that belongs on the kept page, the one still open included. */
    val exchanges: List<JournalQa>
        get() = answered + listOfNotNull(marginQuestion?.takeIf { marginAnswer.isNotBlank() }?.let { JournalQa(it, marginAnswer.trim()) })
}

/** A kept page, as the pages browser shows it. */
data class JournalPageUi(
    val noteId: String,
    val date: LocalDate,
    val excerpt: String,
    val mood: JournalMood?,
    val bloom: String?,
    val marginQuestion: String?,
    val fromVoice: Boolean,
    /** "0:48", for a spoken page. */
    val voiceLength: String?
)

/** Where a kept page's extras live in the note's metadata. */
object JournalKeys {
    const val MOOD = "journal_mood"
    const val PROMPT = "journal_prompt"
    const val BLOOM = "journal_bloom"
    const val HAND = "journal_hand"
    /** The questions answered on the page, one a line. */
    const val MARGIN = "journal_margin_q"
    /** The one line the person chose to hold on to. */
    const val LINE = "journal_line"
    const val PAGE = "journal_page"
}

/** The page's date lines: "Wednesday", then "2 DECEMBER 2026 · PAGE 15". */
object JournalDates {
    fun weekday(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)

    fun line(date: LocalDate, page: Int, locale: Locale = Locale.getDefault()): String =
        "${date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale)).uppercase(locale)} · PAGE $page"

    /** The note's title: "Wednesday, 2 December". */
    fun title(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        "${weekday(date, locale)}, ${date.format(DateTimeFormatter.ofPattern("d MMMM", locale))}"

    /** True when [date] is this day a year (or more whole years) before [today]. */
    fun yearAgo(date: LocalDate, today: LocalDate): Boolean =
        date.year < today.year && date.monthValue == today.monthValue && date.dayOfMonth == today.dayOfMonth
}

/** Turns a written page into a note's blocks and metadata. */
object JournalNote {
    fun blocks(draft: JournalPageDraft): List<NoteBlock> {
        val out = mutableListOf<NoteBlock>()
        fun add(type: NoteBlockType, text: String) {
            out += NoteBlock(id = "block_journal_${out.size}_${System.nanoTime()}", noteId = "", position = out.size, type = type, content = RichText.plain(text))
        }
        draft.prompt?.takeIf { it.isNotBlank() }?.let { add(NoteBlockType.QUOTE, it) }
        draft.text.trim().split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(NoteBlockType.PARAGRAPH, it) }
        draft.exchanges.forEach {
            add(NoteBlockType.QUOTE, it.question)
            add(NoteBlockType.PARAGRAPH, it.answer)
        }
        if (out.isEmpty()) add(NoteBlockType.PARAGRAPH, "")
        return out
    }

    fun metadata(draft: JournalPageDraft, page: Int): Map<String, String> = buildMap {
        draft.mood?.let { put(JournalKeys.MOOD, it.name) }
        draft.prompt?.let { put(JournalKeys.PROMPT, it) }
        draft.bloom?.let { put(JournalKeys.BLOOM, it) }
        if (draft.hand) put(JournalKeys.HAND, "1")
        draft.exchanges.takeIf { it.isNotEmpty() }?.let { all -> put(JournalKeys.MARGIN, all.joinToString("\n") { it.question }) }
        put(JournalKeys.PAGE, page.toString())
    }

    fun mood(metadata: Map<String, String>): JournalMood? = metadata[JournalKeys.MOOD]?.let { m -> JournalMood.entries.firstOrNull { it.name == m } }
}
