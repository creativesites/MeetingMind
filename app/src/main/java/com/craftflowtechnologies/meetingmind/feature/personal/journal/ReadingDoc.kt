package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.feature.personal.sky.ReflectionEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * What the reading board in the world can hold: a page, a thread across pages, a seed's story, a
 * letter to oneself, a constellation, the lines kept. Pure, so it is tested on the JVM. Only the
 * person's own words go on the board, and a sealed page hands over none.
 */

sealed interface ReadingBlock {
    data class Paragraph(val text: String) : ReadingBlock
    /** A question the words answer, or one to leave with. */
    data class Question(val text: String) : ReadingBlock
    data class Label(val text: String) : ReadingBlock
    data class Photo(val path: String, val caption: String?) : ReadingBlock
    data class Kept(val line: String) : ReadingBlock
    data class Chips(val label: String, val items: List<String>) : ReadingBlock
}

data class ReadingDoc(
    /** The same key is the same reading: it keeps its place. */
    val key: String,
    val kicker: String,
    val title: String,
    val blocks: List<ReadingBlock>,
    /** A constellation is read at night, whatever its words. */
    val night: Boolean = false,
    val sealed: Boolean = false
) {
    /** The words in the order they stand, one entry per block that can be read out. */
    val spoken: List<Pair<Int, String>>
        get() = blocks.mapIndexedNotNull { i, b ->
            when (b) {
                is ReadingBlock.Paragraph -> i to b.text
                is ReadingBlock.Question -> i to b.text
                is ReadingBlock.Kept -> i to b.line
                else -> null
            }
        }

    val words: Int get() = spoken.sumOf { (_, t) -> t.split(Regex("\\s+")).count { it.isNotBlank() } }
    val minutes: Int get() = maxOf(1, (words + 90) / 180)
}

object ReadingDocs {
    private val SENTENCE = Regex("[^.!?\\n]+[.!?]*")
    private val LONG = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
    private val SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val FULL = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

    fun page(entry: JournalEntry, today: LocalDate): ReadingDoc {
        if (entry.isSealed(today)) return ReadingDoc(
            key = "page-" + entry.id, kicker = "Sealed", title = "A sealed page", sealed = true,
            blocks = listOf(ReadingBlock.Paragraph("It opens on ${entry.sealedUntil?.format(FULL)}."))
        )
        val words = buildList {
            entry.prompt?.let { add(ReadingBlock.Question(it)) }
            entry.paragraphs.forEach { add(if (it in entry.asked) ReadingBlock.Question(it) else ReadingBlock.Paragraph(it)) }
        }.toMutableList<ReadingBlock>()
        // Pictures are taped in between the paragraphs, as they would be in a paper journal.
        entry.pictures.forEachIndexed { i, m -> words.add(minOf(words.size, i * 3 + 2), ReadingBlock.Photo(m.path, m.caption)) }
        entry.keptLine?.let { words += ReadingBlock.Kept(it) }
        val day = entry.day?.let { (it.grateful + it.onMind + it.people).distinct().take(7) }.orEmpty()
        if (day.isNotEmpty()) words += ReadingBlock.Chips("In this page", day)
        return ReadingDoc(
            key = "page-" + entry.id,
            kicker = entry.date.format(LONG),
            title = entry.title.ifBlank { entry.date.format(LONG) },
            blocks = words
        )
    }

    // ------------------------------------------------------------ threads

    private val FAMILY = listOf(
        "Mum", "Mom", "Mama", "Dad", "Papa", "Gran", "Grandma", "Grandpa", "Nana", "Auntie", "Uncle",
        "my sister", "my brother", "my daughter", "my son", "my wife", "my husband", "my partner", "my boss"
    )
    /** A capital in the middle of a sentence: usually a name. */
    private val MID_SENTENCE_NAME = Regex("(?<=[\\p{Ll},;] )\\p{Lu}\\p{Ll}{2,}")
    private val NOT_NAMES = (
        java.time.DayOfWeek.entries.map { it.name } + java.time.Month.entries.map { it.name } +
            listOf("GOD", "LORD", "JESUS", "CHRIST", "CHRISTMAS", "EASTER", "ENGLISH")
        ).toSet()

    /** Who or what a page names: family words, people already noticed on any page, capitals mid-sentence. */
    fun namesIn(text: String, entries: List<JournalEntry>): List<String> =
        (FAMILY + entries.flatMap { it.day?.people.orEmpty() } + MID_SENTENCE_NAME.findAll(text).map { it.value }.filter { it.uppercase() !in NOT_NAMES })
            .distinctBy { it.lowercase() }.filter { matcher(it).containsMatchIn(text) }

    private fun matcher(name: String) = Regex("(?<![\\p{L}])" + Regex.escape(name) + "(?![\\p{L}])", RegexOption.IGNORE_CASE)

    /** The person's own sentences about [name] across their open pages, oldest page first. */
    private fun sentences(name: String, open: List<JournalEntry>): List<Pair<JournalEntry, List<String>>> {
        val re = matcher(name)
        return open.asReversed().mapNotNull { e ->
            val lines = e.paragraphs.filterNot { it in e.asked }.flatMap { p -> SENTENCE.findAll(p).map { it.value.trim() }.filter { re.containsMatchIn(it) }.toList() }
            if (lines.isEmpty()) null else e to lines
        }
    }

    /**
     * Someone or something this page mentions that runs through other pages too: the one on the most
     * pages. Null when there is none.
     */
    fun threadFor(entry: JournalEntry, entries: List<JournalEntry>, today: LocalDate): String? {
        if (entry.isSealed(today) || entry.noResurface) return null
        val open = JournalQuestions.open(entries, today)
        val here = entry.paragraphs.filterNot { it in entry.asked }.joinToString("\n")
        val candidates = (FAMILY + open.flatMap { it.day?.people.orEmpty() } + MID_SENTENCE_NAME.findAll(here).map { it.value }.filter { it.uppercase() !in NOT_NAMES })
            .distinctBy { it.lowercase() }
        return candidates.filter { matcher(it).containsMatchIn(here) }
            .map { it to sentences(it, open).size }
            .filter { it.second >= 2 }
            .maxByOrNull { it.second }?.first
    }

    fun thread(name: String, entries: List<JournalEntry>, today: LocalDate): ReadingDoc {
        val list = sentences(name, JournalQuestions.open(entries, today))
        return ReadingDoc(
            key = "thread-" + name.lowercase(),
            kicker = "A thread · ${list.size} ${if (list.size == 1) "page" else "pages"}",
            title = name.replaceFirstChar(Char::uppercase),
            blocks = list.flatMap { (e, lines) -> listOf(ReadingBlock.Label(e.date.format(SHORT)), ReadingBlock.Paragraph(lines.joinToString(" "))) }
        )
    }

    // ------------------------------------------------------------ seeds, letters, stars, kept lines

    private fun paragraphs(title: String, text: String) = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() && it != title.trim() }

    fun seed(id: String, title: String, text: String, planted: LocalDate, waters: Int): ReadingDoc = ReadingDoc(
        key = "seed-$id",
        kicker = "Planted " + planted.format(FULL),
        title = title,
        blocks = paragraphs(title, text).map(ReadingBlock::Paragraph) +
            ReadingBlock.Question(if (waters == 0) "Planted. Add a thought and it sprouts." else "Add a thought and it grows a leaf.")
    )

    fun letter(id: String, title: String, text: String, written: LocalDate): ReadingDoc = ReadingDoc(
        key = "letter-$id",
        kicker = "You wrote this on " + written.format(FULL),
        title = title.ifBlank { "A letter to you" },
        blocks = paragraphs(title, text).map(ReadingBlock::Paragraph) + ReadingBlock.Question("What would you say back?")
    )

    /** The latest reflections behind a constellation, oldest first. */
    fun stars(theme: String, reflections: List<ReflectionEntry>, zone: ZoneId): ReadingDoc {
        val latest = reflections.sortedBy { it.createdAt }.takeLast(8)
        return ReadingDoc(
            key = "sky-$theme",
            kicker = "Your sky · ${reflections.size} ${if (reflections.size == 1) "star" else "stars"}",
            title = theme.replaceFirstChar(Char::uppercase),
            night = true,
            blocks = latest.flatMap { r ->
                listOf(ReadingBlock.Label(Instant.ofEpochMilli(r.createdAt).atZone(zone).toLocalDate().format(SHORT)), ReadingBlock.Paragraph(r.text.trim()))
            }
        )
    }

    /** Pages whose kept line can come back: never sealed or hidden ones. */
    fun keptPages(entries: List<JournalEntry>, today: LocalDate): List<JournalEntry> =
        JournalQuestions.open(entries, today).filter { it.keptLine != null }

    /** A line kept on this day in an earlier year. */
    fun onThisDay(entries: List<JournalEntry>, today: LocalDate): JournalEntry? =
        keptPages(entries, today).firstOrNull { it.date.year < today.year && it.date.monthValue == today.monthValue && it.date.dayOfMonth == today.dayOfMonth }

    fun keptLines(entries: List<JournalEntry>, today: LocalDate): ReadingDoc = ReadingDoc(
        key = "kept-lines",
        kicker = "Keepsakes",
        title = "Lines you kept",
        blocks = keptPages(entries, today).flatMap { e -> listOf(ReadingBlock.Label(e.date.format(FULL)), ReadingBlock.Kept(e.keptLine.orEmpty())) }
    )
}
