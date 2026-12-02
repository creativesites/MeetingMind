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

/** One page being written. Pure data, so the page can be previewed and tested on its own. */
data class JournalPageDraft(
    val text: String = "",
    val mood: JournalMood? = null,
    /** Written in the handwriting face ("Aa"). */
    val hand: Boolean = false,
    /** The day's question, pencilled at the top, when the page answers it. */
    val prompt: String? = null,
    /** A bloomed practice pressed into the page. */
    val bloom: String? = null,
    /** Zuri's margin question, once it has asked, and the person's answer. */
    val marginQuestion: String? = null,
    val marginAnswer: String = ""
) {
    val isEmpty: Boolean get() = text.isBlank() && marginAnswer.isBlank()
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
    const val MARGIN = "journal_margin_q"
    const val PAGE = "journal_page"
}

/**
 * Zuri's margin note: one gentle follow-up question, chosen on the phone from what was written. It
 * is never sent anywhere and never generated; the same words always get the same question.
 */
object JournalMargin {
    /** How much has to be written before Zuri leans in. */
    const val MIN_CHARS = 60
    /** How long the pen has to rest first, milliseconds. */
    const val PAUSE_MS = 4000L

    private val byTheme: List<Pair<List<String>, String>> = listOf(
        listOf("tired", "exhausted", "drained", "sleep", "worn") to "What would rest look like tomorrow, even a small one?",
        listOf("busy", "meeting", "deadline", "too much", "overwhelm", "yes to") to "And what would you say no to tomorrow?",
        listOf("worried", "anxious", "afraid", "scared", "nervous") to "What's the smallest part of it you could do something about?",
        listOf("grateful", "thankful", "glad", "lucky") to "Who could you tell?",
        listOf("angry", "annoyed", "frustrated", "unfair") to "What did that feeling want you to protect?",
        listOf("sad", "miss", "lonely", "alone") to "Who would you like to hear from this week?",
        listOf("proud", "finished", "did it", "managed") to "What helped you get there?",
        listOf("learn", "realised", "realized", "noticed") to "How would you say it to a friend?"
    )
    private const val GENERIC = "What do you want to remember about today?"

    fun question(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        return byTheme.firstOrNull { (words, _) -> words.any { it in lower } }?.second ?: GENERIC
    }

    fun ready(text: String, idleMs: Long): Boolean = text.trim().length >= MIN_CHARS && idleMs >= PAUSE_MS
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
        val q = draft.marginQuestion
        if (q != null && draft.marginAnswer.isNotBlank()) {
            add(NoteBlockType.QUOTE, q)
            add(NoteBlockType.PARAGRAPH, draft.marginAnswer.trim())
        }
        if (out.isEmpty()) add(NoteBlockType.PARAGRAPH, "")
        return out
    }

    fun metadata(draft: JournalPageDraft, page: Int): Map<String, String> = buildMap {
        draft.mood?.let { put(JournalKeys.MOOD, it.name) }
        draft.prompt?.let { put(JournalKeys.PROMPT, it) }
        draft.bloom?.let { put(JournalKeys.BLOOM, it) }
        if (draft.hand) put(JournalKeys.HAND, "1")
        draft.marginQuestion?.takeIf { draft.marginAnswer.isNotBlank() }?.let { put(JournalKeys.MARGIN, it) }
        put(JournalKeys.PAGE, page.toString())
    }

    fun mood(metadata: Map<String, String>): JournalMood? = metadata[JournalKeys.MOOD]?.let { m -> JournalMood.entries.firstOrNull { it.name == m } }
}
