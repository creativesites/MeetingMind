package com.craftflowtechnologies.meetingmind.feature.personal.sky

import java.time.Instant
import java.time.ZoneId

/** A sentence from one reflection that names the theme, in the person's own words. */
data class SkyQuote(val entryId: String, val text: String, val createdAt: Long)

/**
 * What the sky can say about one theme beyond "how often": how it moved since last month, the moods
 * circled on those pages, what it tends to come up with, and the person's own sentences about it.
 *
 * Worked out on the phone from the reflections alone; nothing is generated and nothing is sent.
 * The lines describe and never judge. Each one is left out when there is too little to say it
 * honestly (one mood is not a pattern). English only, like the rest of the sky's lines. Pure, so it
 * is tested on the JVM.
 */
object SkyInsights {
    const val MAX_QUOTES = 3
    const val QUOTE_CHARS = 160
    private const val MIN_MOODS = 2
    private const val MIN_TOGETHER = 2

    private val WORD = Regex("\\p{L}+")
    private val SENTENCE_BREAK = Regex("(?<=[.!?])\\s+|\\n+")

    /** The key a theme is matched on: lower case, single spaces, simple plurals merged. */
    fun keyOf(name: String): String {
        val clean = name.trim().replace(Regex("\\s+"), " ").lowercase()
        return if (' ' in clean) clean else ReflectionThemes.singular(clean)
    }

    /** Whether [entry] carries the theme [name], in its words or its tags. */
    fun mentions(entry: ReflectionEntry, name: String): Boolean {
        val key = keyOf(name)
        if (entry.tags.any { keyOf(it) == key }) return true
        return mentionsIn(entry.text, key)
    }

    private fun mentionsIn(text: String, key: String): Boolean {
        val lower = text.lowercase()
        return if (' ' in key) key in lower.replace(Regex("\\s+"), " ")
        else WORD.findAll(lower).any { ReflectionThemes.singular(it.value) == key }
    }

    /**
     * "New this month." / "Up from 2 in October." / "Down from 6 in October." / "About as often as in
     * October." Null when the previous month has no reflections at all, so there is nothing to compare.
     */
    fun trend(name: String, count: Int, previous: List<ReflectionEntry>, previousName: String): String? {
        if (previous.isEmpty()) return null
        val before = previous.count { mentions(it, name) }
        return when {
            before == 0 -> "New this month: it didn't come up in $previousName."
            count > before -> "Up from $before in $previousName."
            count < before -> "Down from $before in $previousName."
            else -> "About as often as in $previousName."
        }
    }

    /**
     * "On those pages you circled Heavy 3 times and Light once." Only from moods the person chose
     * themselves; null with fewer than two.
     */
    fun moods(entries: List<ReflectionEntry>): String? {
        val moods = entries.mapNotNull { it.mood?.takeIf(String::isNotBlank) }
        if (moods.size < MIN_MOODS) return null
        val counted = moods.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { (mood, n) -> "$mood ${times(n)}" }
        return "On those pages you circled ${joinAnd(counted)}."
    }

    /**
     * "Often alongside sleep, in 3 of the same reflections." The other theme of the month that shares
     * the most reflections with [selected], when it shares at least two.
     */
    fun alongside(selected: Constellation, constellations: List<Constellation>): String? {
        val mine = selected.entryIds.toSet()
        val best = constellations
            .filter { it.name != selected.name }
            .map { it to it.entryIds.count { id -> id in mine } }
            .filter { it.second >= MIN_TOGETHER }
            // The first of the strongest wins a tie: the month's themes come ranked.
            .maxByOrNull { it.second }
            ?: return null
        return "Often alongside ${best.first.name.lowercase()}, in ${best.second} of the same reflections."
    }

    /**
     * Up to [MAX_QUOTES] sentences that name the theme, newest first, one per reflection, each cut to
     * [QUOTE_CHARS] at a word.
     */
    fun quotes(name: String, entries: List<ReflectionEntry>): List<SkyQuote> {
        val key = keyOf(name)
        return entries.sortedByDescending { it.createdAt }.mapNotNull { entry ->
            sentenceAbout(entry.text, key)?.let { SkyQuote(entry.id, it, entry.createdAt) }
        }.take(MAX_QUOTES)
    }

    /** The first sentence of [text] that names [key], trimmed; null if none does. */
    fun sentenceAbout(text: String, key: String): String? {
        val sentence = text.split(SENTENCE_BREAK)
            .map { it.trim().trimStart('-', '*', '•', ' ') }
            .firstOrNull { it.isNotEmpty() && mentionsIn(it, key) } ?: return null
        return clip(sentence)
    }

    /**
     * The month at a glance: "9 reflections on 7 days. Mostly Okay." The mood part only when three or
     * more pages carry a mood and one of them is at least half.
     */
    fun month(entries: List<ReflectionEntry>, zone: ZoneId): String? {
        if (entries.isEmpty()) return null
        val days = entries.map { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }.distinct().size
        val head = "${plural(entries.size, "reflection")} on ${plural(days, "day")}."
        val moods = entries.mapNotNull { it.mood?.takeIf(String::isNotBlank) }
        val top = moods.groupingBy { it }.eachCount().maxByOrNull { it.value }
        val tail = if (moods.size >= 3 && top != null && top.value * 2 >= moods.size) " Mostly ${top.key}." else ""
        return head + tail
    }

    private fun clip(s: String): String {
        if (s.length <= QUOTE_CHARS) return s
        val cut = s.take(QUOTE_CHARS)
        val space = cut.lastIndexOf(' ').takeIf { it > QUOTE_CHARS / 2 } ?: cut.length
        return cut.take(space).trimEnd(',', ';', ':', ' ') + "…"
    }

    private fun times(n: Int) = when (n) { 1 -> "once"; 2 -> "twice"; else -> "$n times" }

    private fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"

    private fun joinAnd(parts: List<String>): String = when (parts.size) {
        0 -> ""
        1 -> parts[0]
        else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    }
}
