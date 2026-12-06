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
    val marginQuestion: String? = null,
    val bloom: String? = null,
    val hand: Boolean = false,
    val audio: JournalAudio? = null
) {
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

    fun from(note: Note, audio: JournalAudio?, zone: ZoneId): JournalEntry {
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
            marginQuestion = m[JournalKeys.MARGIN],
            bloom = m[JournalKeys.BLOOM],
            hand = m[JournalKeys.HAND] == "1",
            audio = audio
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
}
