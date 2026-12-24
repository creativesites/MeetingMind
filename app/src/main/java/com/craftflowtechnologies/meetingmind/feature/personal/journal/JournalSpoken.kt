package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * The journal's helpers, each one the person's to turn off. With every helper off the journal is
 * still a journal: a spoken page is kept as the words that were said, tidied only by simple rules.
 */
data class JournalHelpers(
    /** Where Zuri thinks: like the person's notes (their processing choice), or on this phone only. */
    val phoneOnly: Boolean = false,
    val tidy: Boolean = true,
    val title: Boolean = true,
    val mood: Boolean = true,
    val day: Boolean = true,
    val margin: Boolean = true,
    val letter: Boolean = true,
    val ask: Boolean = true,
    /** Keep the recording after the page is written; off deletes the audio once the page exists. */
    val keepAudio: Boolean = true,
    val lock: Boolean = false,
    val remind: Boolean = false
) {
    /** True when any helper would send the words to a model. */
    val anyAi: Boolean get() = tidy || title || mood || day || margin
}

/** The helpers, kept in shared preferences so the processing worker can read them too. */
object JournalHelpersStore {
    private const val FILE = "journal_helpers"
    private val cache = MutableStateFlow<JournalHelpers?>(null)

    fun read(context: Context): JournalHelpers {
        cache.value?.let { return it }
        val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val d = JournalHelpers()
        return JournalHelpers(
            phoneOnly = p.getBoolean("phoneOnly", d.phoneOnly), tidy = p.getBoolean("tidy", d.tidy),
            title = p.getBoolean("title", d.title), mood = p.getBoolean("mood", d.mood), day = p.getBoolean("day", d.day),
            margin = p.getBoolean("margin", d.margin), letter = p.getBoolean("letter", d.letter), ask = p.getBoolean("ask", d.ask),
            keepAudio = p.getBoolean("keepAudio", d.keepAudio), lock = p.getBoolean("lock", d.lock), remind = p.getBoolean("remind", d.remind)
        ).also { cache.value = it }
    }

    fun observe(context: Context): StateFlow<JournalHelpers?> { read(context); return cache.asStateFlow() }

    fun write(context: Context, h: JournalHelpers) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean("phoneOnly", h.phoneOnly).putBoolean("tidy", h.tidy).putBoolean("title", h.title)
            .putBoolean("mood", h.mood).putBoolean("day", h.day).putBoolean("margin", h.margin)
            .putBoolean("letter", h.letter).putBoolean("ask", h.ask).putBoolean("keepAudio", h.keepAudio)
            .putBoolean("lock", h.lock).putBoolean("remind", h.remind).apply()
        cache.value = h
    }
}

/** "The day, drawn out": what a page holds, in the person's own words. Any list may be empty. */
data class JournalDay(
    val grateful: List<String> = emptyList(),
    val onMind: List<String> = emptyList(),
    val people: List<String> = emptyList(),
    val todos: List<String> = emptyList()
) {
    val isEmpty: Boolean get() = grateful.isEmpty() && onMind.isEmpty() && people.isEmpty() && todos.isEmpty()

    fun toJson(): String = JSONObject()
        .put("grateful", JSONArray(grateful)).put("on_mind", JSONArray(onMind))
        .put("people", JSONArray(people)).put("todos", JSONArray(todos)).toString()

    companion object {
        fun fromJson(json: String?): JournalDay? = json?.let { runCatching { from(JSONObject(it)) }.getOrNull() }

        internal fun from(o: JSONObject) = JournalDay(
            grateful = o.strings("grateful"), onMind = o.strings("on_mind"),
            people = o.strings("people"), todos = o.strings("todos")
        )
    }
}

private fun JSONObject.strings(key: String, max: Int = 6): List<String> {
    val a = optJSONArray(key) ?: return emptyList()
    return (0 until a.length()).mapNotNull { a.optString(it).trim().takeIf(String::isNotEmpty) }.distinct().take(max)
}

/** What Zuri made of a spoken page. Only what the helpers allowed is filled in. */
data class WrittenPage(
    val title: String?,
    /** The page, paragraphs separated by a blank line. */
    val page: String,
    val mood: JournalMood?,
    val day: JournalDay?,
    val wonder: String?,
    /** True when a model wrote it; false for the simple tidy. */
    val byZuri: Boolean,
    /** The words [wonder] is about. */
    val wonderQuote: String? = null
)

/**
 * The simple tidy, with no model: drops the "um"s and "uh"s, a word said twice in a row, and runs
 * of spaces; capitalises each sentence; and makes a paragraph every few sentences or at a long
 * pause. It never changes or reorders the words otherwise. Pure, tested on the JVM.
 */
object JournalTidy {
    private val FILLERS = Regex("(?i)(?<![\\p{L}'])(?:um+|uh+|erm+|er|hmm+|uh-huh)(?![\\p{L}'])[,.]?\\s*")
    private val REPEAT = Regex("(?i)\\b(\\p{L}+)(?:[,]?\\s+\\1\\b)+")
    private const val SENTENCES_PER_PARAGRAPH = 4

    /** [parts] are the transcript's segments in order; [gapsMs] the pause before each one (0 for the first). */
    fun tidy(parts: List<String>, gapsMs: List<Long> = emptyList()): String {
        val paragraphs = mutableListOf<MutableList<String>>(mutableListOf())
        parts.forEachIndexed { i, raw ->
            val clean = clean(raw)
            if (clean.isEmpty()) return@forEachIndexed
            val longPause = (gapsMs.getOrNull(i) ?: 0L) >= 2_500L
            val current = paragraphs.last()
            if (current.isNotEmpty() && (longPause || current.sumOf { sentences(it) } >= SENTENCES_PER_PARAGRAPH)) {
                paragraphs += mutableListOf(clean)
            } else current += clean
        }
        return paragraphs.filter { it.isNotEmpty() }.joinToString("\n\n") { it.joinToString(" ") }
    }

    fun clean(text: String): String {
        var t = text.replace(FILLERS, "").replace(REPEAT, "$1").replace(Regex("\\s+"), " ").trim()
        t = t.replace(Regex("\\s+([,.!?;:])"), "$1").trim(',', ' ')
        if (t.isEmpty()) return t
        t = t.replace(Regex("(^|[.!?]\\s+)(\\p{Ll})")) { m -> m.groupValues[1] + m.groupValues[2].uppercase() }
        if (t.last() !in ".!?\"'…") t += "."
        return t
    }

    private fun sentences(s: String) = Regex("[.!?]+(\\s|$)").findAll(s).count().coerceAtLeast(1)
}

/** The prompt that turns a spoken journal entry into a page, and the reading of the reply. */
object JournalWriterPrompt {
    fun prompt(transcript: String, h: JournalHelpers, pageOnly: Boolean = false): String = buildString {
        append("You are Zuri, helping a person keep a private journal. Below is what they said out loud, transcribed. ")
        append("Write in the same language they spoke, in the first person, as their own journal page. ")
        append("Never add events, feelings or details they did not say. Never give advice or judgement.\n\n")
        append("Reply with one JSON object and nothing else, with these keys:\n")
        if (!pageOnly) {
            append(if (h.tidy) "\"page\": their words made readable: remove filler words, false starts and repeats, fix grammar, split into short paragraphs separated by a blank line. Keep their meaning, order and voice. Do not summarise or shorten beyond that.\n"
                   else "\"page\": an empty string.\n")
        }
        if (h.title) append("\"title\": a short title of 2 to 6 words, taken from their own words.\n")
        if (h.mood) append("\"mood\": one of HEAVY, TIRED, OKAY, LIGHT, the one that best fits how they sound.\n")
        if (h.day) {
            append("\"grateful\": things they said they were glad or thankful for (short phrases, may be empty).\n")
            append("\"on_mind\": worries or things weighing on them (short phrases, may be empty).\n")
            append("\"people\": first names of people they mentioned (may be empty).\n")
            append("\"todos\": things they said they need or want to do, as short tasks (may be empty).\n")
        }
        if (h.margin) {
            append("\"wonder_quote\": 2 to 12 words copied exactly from what they said, where something is left unfinished (a feeling named but not looked at, a choice they are circling, someone passed over). An empty string when nothing is.\n")
            append("\"wonder\": one plain question about exactly those words, at most 16 words, no therapy phrases, no advice, no yes-or-no. An empty string when wonder_quote is empty; saying nothing is often right.\n")
        }
        append("\nWhat they said:\n").append(transcript.trim())
    }

    /**
     * Reads the model's reply; null when it is not the JSON asked for. [said] is the transcript: a
     * question whose words are not in it is dropped.
     */
    fun parse(reply: String, h: JournalHelpers, pageOnly: Boolean = false, said: String = ""): WrittenPage? {
        val start = reply.indexOf('{'); val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val o = runCatching { JSONObject(reply.substring(start, end + 1)) }.getOrNull() ?: return null
        val page = if (pageOnly || !h.tidy) "" else o.optString("page").trim()
        val day = if (h.day) JournalDay.from(o).takeUnless { it.isEmpty } else null
        val wonder = if (h.margin) JournalQuestions.grounded(o.optString("wonder_quote"), o.optString("wonder"), said, emptyList()) else null
        return WrittenPage(
            title = o.optString("title").trim().trim('"').takeIf { h.title && it.isNotEmpty() && it.length <= 80 },
            page = page,
            mood = if (h.mood) JournalMood.entries.firstOrNull { it.name.equals(o.optString("mood").trim(), ignoreCase = true) } else null,
            day = day,
            wonder = wonder?.question,
            byZuri = true,
            wonderQuote = wonder?.quote
        )
    }
}

/** Where a spoken page's extras live in the note's metadata (written pages use [JournalKeys]). */
object SpokenKeys {
    /** "1" on a page that was spoken. */
    const val VOICE = "journal_voice"
    /** "1" once the page has been written from the recording; the Speak screen waits for it. */
    const val WRITTEN = "journal_written"
    /** "1" when Zuri (a model) wrote the page, not the simple tidy. */
    const val BY_ZURI = "journal_by_zuri"
    /** The mood Zuri suggested; the person's own circle is [JournalKeys.MOOD]. */
    const val MOOD_SUGGESTED = "journal_mood_suggested"
    const val DAY = "journal_day"
    const val WONDER = "journal_wonder"
    const val WONDER_QUOTE = "journal_wonder_quote"
    const val DURATION_MS = "journal_duration_ms"
    /** "1" once the person pressed Keep on the finished page. */
    const val KEPT = "journal_kept"
}

/** Turns a written page into the note's blocks: one paragraph block per paragraph. */
object SpokenNote {
    fun blocks(page: String): List<NoteBlock> {
        val paras = page.trim().split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("") }
        val stamp = System.nanoTime()
        return paras.mapIndexed { i, p ->
            NoteBlock(id = "block_spoken_${i}_$stamp", noteId = "", position = i, type = NoteBlockType.PARAGRAPH, content = RichText.plain(p))
        }
    }

    fun metadata(written: WrittenPage, durationMs: Long): Map<String, String> = buildMap {
        put(SpokenKeys.VOICE, "1")
        put(SpokenKeys.WRITTEN, "1")
        if (written.byZuri) put(SpokenKeys.BY_ZURI, "1")
        written.mood?.let { put(SpokenKeys.MOOD_SUGGESTED, it.name) }
        written.day?.let { put(SpokenKeys.DAY, it.toJson()) }
        written.wonder?.let { put(SpokenKeys.WONDER, it) }
        written.wonderQuote?.let { put(SpokenKeys.WONDER_QUOTE, it) }
        if (durationMs > 0) put(SpokenKeys.DURATION_MS, durationMs.toString())
    }
}
