package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.personal.JournalMoodVibe
import com.craftflowtechnologies.meetingmind.core.personal.PersonalNoteMeta
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** The recording behind a spoken page, when there is one. */
data class JournalAudio(val meetingId: String, val path: String?, val durationMs: Long, val processing: Boolean)

/** One page of the journal, written or spoken, as every journal screen sees it. The whole page. */
data class JournalEntry(
    val id: String,
    val date: LocalDate,
    val createdAt: Long,
    val title: String,
    /** The whole page, paragraph by paragraph (the question it answers is left out). */
    val paragraphs: List<String>,
    val prompt: String? = null,
    /** The mood the person circled (or chose in the Living journal); never a guess. */
    val mood: JournalMood? = null,
    /** Zuri's suggestion for a spoken page, shown until the person circles their own. */
    val suggestedMood: JournalMood? = null,
    val fromVoice: Boolean = false,
    /** A spoken page still being transcribed and written. */
    val writing: Boolean = false,
    val byZuri: Boolean = false,
    val day: JournalDay? = null,
    val wonder: String? = null,
    /** The questions answered on this page, as they stand among its paragraphs. */
    val asked: List<String> = emptyList(),
    /** The one line the person chose to hold on to. */
    val keptLine: String? = null,
    /** The words the [wonder] question is about. */
    val wonderQuote: String? = null,
    val bloom: String? = null,
    val hand: Boolean = false,
    val audio: JournalAudio? = null,
    /** Photos, video, voice notes, doodles and tickets, oldest first. */
    val media: List<PageMedia> = emptyList(),
    val extras: PageExtras = PageExtras(),
    /** A sealed page can't be read before this day. */
    val sealedUntil: LocalDate? = null,
    val sealLine: String? = null,
    /** The book for one thing this page belongs to (null: only the main journal). */
    val book: String? = null,
    /** The person asked for this page never to come back as a memory. */
    val noResurface: Boolean = false
) {
    fun isSealed(today: LocalDate): Boolean = sealedUntil?.isAfter(today) == true
    val pictures: List<PageMedia> get() = media.filter { it.isPicture }

    val marginQuestion: String? get() = asked.firstOrNull()

    val text: String get() = paragraphs.joinToString("\n\n")
    val wordCount: Int get() = paragraphs.sumOf { p -> p.split(Regex("\\s+")).count { it.isNotBlank() } }
    /** The mood to show: the person's own, else Zuri's suggestion. */
    val shownMood: JournalMood? get() = mood ?: suggestedMood

    fun excerpt(max: Int = 220): String {
        val t = paragraphs.joinToString(" ").trim()
        if (t.length <= max) return t
        val cut = t.take(max); val space = cut.lastIndexOf(' ').takeIf { it > max / 2 } ?: cut.length
        return cut.take(space).trimEnd(',', ';', ':', ' ') + "…"
    }
}

/** Filters the book offers. */
enum class JournalFilter(val label: String) { ALL("All"), SPOKEN("Spoken"), WRITTEN("Written"), WITH_TODOS("With to-dos") }

/**
 * Builds and reads journal entries. Pure, so the calendar, "on this day", the year's mood ink and
 * search are tested on the JVM.
 */
object JournalEntries {
    /** The person's own mood: the journal's circle, else the Living journal's vibe. */
    fun moodOf(metadata: Map<String, String>): JournalMood? =
        JournalNote.mood(metadata) ?: JournalMoodVibe.fromNameOrNull(metadata[PersonalNoteMeta.MOOD_VIBE])?.let(::fromVibe)

    fun fromVibe(v: JournalMoodVibe): JournalMood = when (v) {
        JournalMoodVibe.REFLECTIVE -> JournalMood.OKAY
        JournalMoodVibe.PEACEFUL, JournalMoodVibe.GRATEFUL, JournalMoodVibe.JOYFUL, JournalMoodVibe.CELEBRATORY -> JournalMood.LIGHT
    }

    fun from(note: Note, audio: JournalAudio?, zone: ZoneId, media: List<PageMedia> = emptyList()): JournalEntry {
        val m = note.metadata
        val prompt = m[JournalKeys.PROMPT]?.trim()
        val title = note.title.trim()
        val paragraphs = note.plainText.split('\n').map { it.trim() }
            .filter { it.isNotEmpty() && it != title && it != prompt }
        val voice = m[SpokenKeys.VOICE] == "1" || audio != null
        val written = m[SpokenKeys.WRITTEN] == "1"
        return JournalEntry(
            id = note.id,
            date = Instant.ofEpochMilli(note.eventDate ?: note.createdAt).atZone(zone).toLocalDate(),
            createdAt = note.createdAt,
            title = title,
            paragraphs = paragraphs,
            prompt = prompt?.takeIf { it.isNotEmpty() },
            mood = moodOf(m),
            suggestedMood = m[SpokenKeys.MOOD_SUGGESTED]?.let { s -> JournalMood.entries.firstOrNull { it.name == s } },
            fromVoice = voice,
            // Only while the recording is still being processed: one that finished with no words (or whose page step
            // failed) is not "writing" for ever.
            writing = voice && !written && audio?.processing == true,
            byZuri = m[SpokenKeys.BY_ZURI] == "1",
            day = JournalDay.fromJson(m[SpokenKeys.DAY]),
            wonder = m[SpokenKeys.WONDER],
            asked = m[JournalKeys.MARGIN].orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() },
            keptLine = m[JournalKeys.LINE]?.trim()?.takeIf { it.isNotEmpty() },
            wonderQuote = m[SpokenKeys.WONDER_QUOTE]?.trim()?.takeIf { it.isNotEmpty() },
            bloom = m[JournalKeys.BLOOM]?.takeIf { it.isNotBlank() },
            hand = m[JournalKeys.HAND] == "1",
            audio = audio,
            media = media,
            extras = PageKeys.extras(m),
            sealedUntil = PageKeys.sealedUntil(m),
            sealLine = m[PageKeys.SEAL_LINE]?.trim()?.takeIf { it.isNotEmpty() },
            book = m[PageKeys.BOOK]?.takeIf { it.isNotEmpty() },
            noResurface = m[PageKeys.NO_RESURFACE] == "1"
        )
    }

    /** Pages newest first. */
    fun newestFirst(entries: List<JournalEntry>) = entries.sortedWith(compareByDescending<JournalEntry> { it.date }.thenByDescending { it.createdAt })

    /** Each day of [month] that has a page, with the mood ink of its latest page (null: no mood). */
    fun monthInk(entries: List<JournalEntry>, month: YearMonth): Map<Int, JournalMood?> =
        entries.filter { YearMonth.from(it.date) == month }
            .groupBy { it.date.dayOfMonth }
            .mapValues { (_, day) -> day.maxByOrNull { it.createdAt }?.shownMood }

    /** Pages from this day in earlier years, the latest year first. */
    fun onThisDay(entries: List<JournalEntry>, today: LocalDate): List<JournalEntry> =
        entries.filter { it.date.year < today.year && it.date.monthValue == today.monthValue && it.date.dayOfMonth == today.dayOfMonth }
            .sortedByDescending { it.date }

    /** "Pages on 5 of the last 7 days", or null with none. */
    fun weekLine(entries: List<JournalEntry>, today: LocalDate): String? {
        val days = entries.map { it.date }.filter { !it.isAfter(today) && it.isAfter(today.minusDays(7)) }.distinct().size
        return if (days == 0) null else "Pages on $days of the last 7 days"
    }

    /** For the year's mood ink: per month, how many pages had each mood (months with none are empty). */
    fun yearInk(entries: List<JournalEntry>, year: Int): List<Map<JournalMood, Int>> = (1..12).map { month ->
        entries.filter { it.date.year == year && it.date.monthValue == month }
            .mapNotNull { it.shownMood }.groupingBy { it }.eachCount()
    }

    /** Search and filter for the book. The query matches title, page, moments and the margin. */
    fun search(entries: List<JournalEntry>, query: String, filter: JournalFilter = JournalFilter.ALL, mood: JournalMood? = null): List<JournalEntry> {
        val q = query.trim().lowercase()
        return entries.filter { e ->
            val f = when (filter) {
                JournalFilter.ALL -> true
                JournalFilter.SPOKEN -> e.fromVoice
                JournalFilter.WRITTEN -> !e.fromVoice
                JournalFilter.WITH_TODOS -> e.day?.todos?.isNotEmpty() == true
            }
            val moodOk = mood == null || e.shownMood == mood
            val qOk = q.isEmpty() || listOfNotNull(e.title, e.text, e.prompt, e.wonder, e.day?.let { d -> (d.grateful + d.onMind + d.people + d.todos).joinToString(" ") })
                .any { it.lowercase().contains(q) }
            f && moodOk && qOk
        }
    }

    /** The pages of one book: a year volume ([year]), a book for one thing ([book]), or everything. */
    fun inBook(entries: List<JournalEntry>, year: Int? = null, book: String? = null): List<JournalEntry> =
        entries.filter { (year == null || it.date.year == year) && (book == null || it.book == book) }

    /** Page numbers in a book: the oldest page is 1. */
    fun pageNumbers(entries: List<JournalEntry>): Map<String, Int> =
        entries.sortedWith(compareBy<JournalEntry> { it.date }.thenBy { it.createdAt }).mapIndexed { i, e -> e.id to i + 1 }.toMap()

    /** Each day of [month] with a picture on it: the first picture's path. */
    fun monthPhotos(entries: List<JournalEntry>, month: YearMonth): Map<Int, String> =
        entries.filter { YearMonth.from(it.date) == month && it.pictures.isNotEmpty() }
            .groupBy { it.date.dayOfMonth }.mapValues { (_, d) -> d.first().pictures.first().path }

    /** The years that have pages, newest first, with how many pages each holds. */
    fun years(entries: List<JournalEntry>): List<Pair<Int, Int>> =
        entries.groupingBy { it.date.year }.eachCount().toList().sortedByDescending { it.first }

    /** The moods of a year, in order, for the spine's stripes (at most [max]). */
    fun spineInk(entries: List<JournalEntry>, max: Int = 6): List<JournalMood> {
        val moods = entries.sortedBy { it.date }.mapNotNull { it.shownMood }
        if (moods.size <= max) return moods
        return (0 until max).map { i -> moods[i * moods.size / max] }
    }
}

/** A practice that bloomed in the garden, and the day it bloomed: a flower that can be pressed into a page. */
data class JournalBloom(val title: String, val day: LocalDate?)

/** Pressed flowers. Pure, so it is tested on the JVM. */
object JournalBlooms {
    /** Bloomed practices, the most recent bloom first. [endedAt] is when each bloomed. */
    fun of(bloomed: List<Pair<String, Long?>>, zone: ZoneId): List<JournalBloom> =
        bloomed.sortedByDescending { it.second ?: 0L }
            .map { (title, at) -> JournalBloom(title, at?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }) }

    /**
     * The flower waiting to be pressed into [page]: one that bloomed on the page's day and isn't
     * pressed into any page of that day yet. Null when the page already holds a flower.
     */
    fun waiting(page: JournalEntry, blooms: List<JournalBloom>, entries: List<JournalEntry>): JournalBloom? {
        if (page.bloom != null) return null
        val pressed = entries.filter { it.date == page.date }.mapNotNull { it.bloom }.toSet()
        return blooms.firstOrNull { it.day == page.date && it.title !in pressed }
    }

    /** The flower a new page today would press first: today's bloom, else the most recent. */
    fun forNewPage(blooms: List<JournalBloom>, today: LocalDate): List<String> =
        (blooms.filter { it.day == today } + blooms.filterNot { it.day == today }).map { it.title }.distinct()
}
