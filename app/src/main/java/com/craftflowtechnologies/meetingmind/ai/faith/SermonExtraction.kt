package com.craftflowtechnologies.meetingmind.ai.faith

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.tools.TranscriptToolPrompts
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser
import org.json.JSONArray
import org.json.JSONObject

/** Words from the recording, and the transcript paragraphs they came from. */
data class CitedText(
    val text: String,
    val segmentIds: List<String>,
    /** The English of [text], when [text] is in another language. */
    val english: String? = null,
    /** What this line is in its sermon's shape: "Verses 1-3", "The turn", the question answered. */
    val label: String? = null
)

/** How a sermon was preached, which decides how its notes are laid out. */
enum class SermonShape(val key: String, val title: String, val pointsHeading: String, val instruction: String) {
    POINTS("points", "Point by point", "Key points",
        "\"key_points\" are the preacher's points in order. Leave \"label\" null."),
    PASSAGE("passage", "Through a passage", "Through the passage",
        "The preacher went through a passage. \"key_points\" follow it in order, and each \"label\" is the verses it covers, such as \"Verses 1-3\", only when the preacher made that clear."),
    STORY("story", "A story", "The story",
        "The preacher told it as a story. \"key_points\" are the scenes in order; give the scene where everything changes the \"label\" \"The turn\"."),
    DISCUSSION("discussion", "A discussion", "What was discussed",
        "This was a discussion. \"key_points\" are what people said, and each \"label\" is the question they were answering, as it was asked."),
    CALL("call", "Call and response", "Call and response",
        "The preacher had people answer back. \"key_points\" are the calls in order, and each \"label\" is the response people gave.");

    companion object {
        fun parse(s: String?): SermonShape? = entries.firstOrNull { it.key.equals(s?.trim(), ignoreCase = true) }
    }
}

/** A moment the listener marked while recording. */
data class SermonMark(val kind: String, val atMs: Long, val note: String? = null)

/** What the app already knows that helps read a sermon. Hints only: the recording wins. */
data class SermonHints(
    val marks: List<SermonMark> = emptyList(),
    /** Set when the person has said how this church preaches. */
    val shape: SermonShape? = null,
    /** "Church: Living Waters", "Names to spell: …" */
    val lines: List<String> = emptyList()
)

/** A passage the sermon was built on, with where it was cited. */
data class CitedScripture(val reference: ScriptureReference, val segmentIds: List<String>)

/** What a sermon's notes are made of. Every entry points back at the transcript. */
data class SermonExtraction(
    val title: String?,
    val mainScripture: List<CitedScripture>,
    val keyMessage: CitedText?,
    val keyPoints: List<CitedText>,
    val quotes: List<CitedText>,
    val application: CitedText?,
    val prayerPoints: List<CitedText>,
    val reflectionQuestions: List<CitedText>,
    val shape: SermonShape = SermonShape.POINTS
) {
    val isEmpty: Boolean
        get() = mainScripture.isEmpty() && keyMessage == null && keyPoints.isEmpty() && quotes.isEmpty() &&
            application == null && prayerPoints.isEmpty() && reflectionQuestions.isEmpty()
}

/**
 * The prompts for Faith workflows (docs/PLAN_V1.md §8, the AI boundary).
 *
 * Every Faith prompt carries [FAITH_CONTRACT] verbatim on top of the transcript fidelity contract;
 * a test fails if one doesn't. MeetingMind reports what a preacher said about a passage. It never
 * interprets scripture in its own voice or speaks as a spiritual authority.
 */
object FaithPrompts {

    const val FAITH_CONTRACT = """
This is a recording of someone speaking about their faith.

You MUST NOT:
- interpret, explain or apply scripture in your own voice
- add theology, doctrine or spiritual advice that the speaker did not give
- speak as a spiritual authority, or tell the listener what God wants
- quote a Bible verse that the speaker did not read or refer to

You MUST:
- report the speaker's own explanation as theirs
- write reflection questions only from something the speaker said, and cite where they said it
"""

    val SERMON_SCHEMA = """
{
  "shape": "points | passage | story | discussion | call",
  "title": "a short title for the sermon, from its main message",
  "main_scripture": [{"reference": "Book chapter:verse as the preacher gave it", "segment_ids": ["..."]}],
  "key_message": {"text": "the preacher's main message in one or two sentences", "segment_ids": ["..."]},
  "key_points": [{"text": "one point, in the order the preacher made them", "label": null, "segment_ids": ["..."]}],
  "quotes": [{"text": "a sentence the preacher said, copied word for word in the language it was said", "english": "its English, or null if it was said in English", "segment_ids": ["..."]}],
  "application": {"text": "what the preacher asked people to do", "segment_ids": ["..."]},
  "prayer_points": [{"text": "something the preacher prayed for or asked prayer for", "segment_ids": ["..."]}],
  "reflection_questions": [{"text": "a question drawn from something the preacher said", "segment_ids": ["..."]}]
}
""".trimIndent()

    private const val LANGUAGES = "The sermon may be in any language, or switch between languages mid-sentence, " +
        "and an interpreter may repeat the preacher in a second language (report each point once). " +
        "Write the title, message, points, application, prayer points and questions in English. " +
        "Copy quotes exactly as spoken and give their English separately."

    private const val SHAPES = "Decide how it was preached and put it in \"shape\": points, passage (working through a passage), " +
        "story, discussion, or call (people answer back). If unsure, use points."

    fun sermonPrompt(segments: List<TranscriptSegment>, part: Int = 1, parts: Int = 1, hints: SermonHints = SermonHints()): String = buildString {
        appendLine(TranscriptToolPrompts.FIDELITY_CONTRACT.trim())
        appendLine()
        appendLine(FAITH_CONTRACT.trim())
        appendLine()
        append("Task: Write notes on this sermon for someone who heard it. ")
        if (parts > 1) append("This is part $part of $parts of the sermon; only report what is in this part. ")
        appendLine(
            "Keep the preacher's order and wording. Quotes must be copied exactly from the transcript. " +
                "Leave any field empty or null when the sermon doesn't contain it."
        )
        appendLine(LANGUAGES)
        appendLine(hints.shape?.let { "It was preached as \"${it.key}\". ${it.instruction}" } ?: (SHAPES + " " + SermonShape.entries.joinToString(" ") { "For ${it.key}: ${it.instruction}" }))
        if (hints.lines.isNotEmpty()) {
            appendLine()
            appendLine("What is usually true at this church. Use it only to read the transcript; never report anything that is not in the transcript:")
            hints.lines.forEach { appendLine("- $it") }
        }
        val marks = hints.marks.filter { m -> segments.any { m.atMs in it.startMs - MARK_REACH_MS..it.endMs + MARK_REACH_MS } }
        if (marks.isNotEmpty()) {
            appendLine()
            appendLine("The listener marked these moments as they heard them. Make sure what was said there is considered; do not invent anything for a mark:")
            marks.take(30).forEach { m -> appendLine("- ${m.kind} at ${m.atMs / 1000}s" + (m.note?.let { ": $it" } ?: "")) }
        }
        appendLine()
        appendLine("Answer with JSON matching this schema, and nothing else:")
        appendLine(SERMON_SCHEMA)
        appendLine()
        appendLine("Transcript:")
        append(TranscriptToolPrompts.renderTranscript(segments))
    }

    private const val MARK_REACH_MS = 60_000L

    /** Reads the notes of every part together, so a long sermon isn't titled from its opening minutes. */
    fun outlinePrompt(parts: List<SermonExtraction>): String = buildString {
        appendLine(FAITH_CONTRACT.trim())
        appendLine()
        appendLine("Task: These are notes on consecutive parts of one sermon. Give the title and main message of the whole sermon, and how it was preached. " +
            "Use only what the notes say, and cite segment ids that appear in them. " + SHAPES)
        appendLine("""Answer with JSON and nothing else: {"shape":"…","title":"…","key_message":{"text":"…","segment_ids":["…"]}}""")
        appendLine()
        parts.forEachIndexed { i, p ->
            appendLine("Part ${i + 1}:")
            p.title?.let { appendLine("Title: $it") }
            p.keyMessage?.let { appendLine("Message: ${it.text} ${it.segmentIds}") }
            p.keyPoints.forEach { appendLine("Point: ${it.text} ${it.segmentIds.take(2)}") }
        }
    }
}

/** Turns the model's answer into a [SermonExtraction], dropping anything it can't stand behind. */
object SermonExtractionParser {

    private const val MAX_POINTS = 8
    /** A long sermon read in parts keeps more. */
    private const val MAX_MERGED_POINTS = 16
    private const val MAX_QUOTES = 5
    private const val MAX_LIST = 6

    fun parse(raw: String, segments: List<TranscriptSegment>): SermonExtraction? {
        val json = extractJson(raw) ?: return null
        val byId = segments.associateBy { it.id }

        fun ids(obj: JSONObject?): List<String> {
            val arr = obj?.optJSONArray("segment_ids") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { id -> id in byId } }.distinct()
        }

        fun cited(obj: JSONObject?): CitedText? {
            val text = obj?.optString("text")?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
            val segs = ids(obj)
            // Nothing is kept that doesn't point at the recording.
            fun extra(key: String, max: Int) = obj.optString(key).trim().takeIf { it.isNotEmpty() && it != "null" && it.length <= max }
            return if (segs.isEmpty()) null else CitedText(text, segs, english = extra("english", 600), label = extra("label", 120))
        }

        fun list(key: String, max: Int): List<CitedText> =
            json.optJSONArray(key).objects().mapNotNull(::cited).distinctBy { normalise(it.text) }.take(max)

        val quotes = json.optJSONArray("quotes").objects().mapNotNull { q ->
            val c = cited(q) ?: return@mapNotNull null
            verbatim(c, segments, byId)
        }.distinctBy { normalise(it.text) }.take(MAX_QUOTES)

        val scripture = json.optJSONArray("main_scripture").objects().mapNotNull { s ->
            val ref = ScriptureReferenceParser.parse(s.optString("reference")) ?: return@mapNotNull null
            val segs = ids(s)
            if (segs.isEmpty()) null else CitedScripture(ref, segs)
        }.distinctBy { it.reference }

        return SermonExtraction(
            title = json.optString("title").trim().takeIf { it.isNotEmpty() && it != "null" && it.length <= 120 },
            mainScripture = scripture,
            keyMessage = cited(json.optJSONObject("key_message")),
            keyPoints = list("key_points", MAX_POINTS),
            quotes = quotes,
            application = cited(json.optJSONObject("application")),
            prayerPoints = list("prayer_points", MAX_LIST),
            reflectionQuestions = list("reflection_questions", MAX_LIST),
            shape = SermonShape.parse(json.optString("shape")) ?: SermonShape.POINTS
        )
    }

    /** Applies the whole-sermon pass over a merged extraction; anything it can't cite is ignored. */
    fun outline(raw: String, merged: SermonExtraction, segments: List<TranscriptSegment>): SermonExtraction {
        val json = extractJson(raw) ?: return merged
        val known = segments.mapTo(HashSet()) { it.id }
        val message = json.optJSONObject("key_message")?.let { m ->
            val text = m.optString("text").trim().takeIf { it.isNotEmpty() && it != "null" }
            val ids = m.optJSONArray("segment_ids")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it in known }.distinct() }.orEmpty()
            if (text == null || ids.isEmpty()) null else CitedText(text, ids)
        }
        return merged.copy(
            title = json.optString("title").trim().takeIf { it.isNotEmpty() && it != "null" && it.length <= 120 } ?: merged.title,
            keyMessage = message ?: merged.keyMessage,
            shape = SermonShape.parse(json.optString("shape")) ?: merged.shape
        )
    }

    /**
     * A quote is kept only if it really was said: its words must appear, in order, in a cited
     * paragraph (ignoring case and punctuation) — and if the model cited the wrong paragraph but
     * the words are elsewhere in the transcript, the citation is corrected rather than trusted.
     */
    internal fun verbatim(quote: CitedText, segments: List<TranscriptSegment>, byId: Map<String, TranscriptSegment>): CitedText? {
        val needle = normalise(quote.text)
        if (needle.split(' ').size < 3) return null
        val cited = quote.segmentIds.mapNotNull { byId[it] }
        if (normalise(cited.joinToString(" ") { it.cleanedText ?: it.text }).contains(needle)) return quote
        val found = segments.firstOrNull { normalise(it.cleanedText ?: it.text).contains(needle) } ?: return null
        return quote.copy(segmentIds = listOf(found.id))
    }

    /** Merges the notes from consecutive parts of a long sermon. */
    fun merge(parts: List<SermonExtraction>): SermonExtraction = SermonExtraction(
        title = parts.firstNotNullOfOrNull { it.title },
        mainScripture = parts.flatMap { it.mainScripture }.distinctBy { it.reference },
        keyMessage = parts.firstNotNullOfOrNull { it.keyMessage },
        keyPoints = parts.flatMap { it.keyPoints }.distinctBy { normalise(it.text) }.take(MAX_MERGED_POINTS),
        quotes = parts.flatMap { it.quotes }.distinctBy { normalise(it.text) }.take(MAX_QUOTES),
        application = parts.lastOrNull { it.application != null }?.application,
        prayerPoints = parts.flatMap { it.prayerPoints }.distinctBy { normalise(it.text) }.take(MAX_LIST),
        reflectionQuestions = parts.flatMap { it.reflectionQuestions }.distinctBy { normalise(it.text) }.take(MAX_LIST),
        shape = parts.groupingBy { it.shape }.eachCount().maxByOrNull { it.value }?.key ?: SermonShape.POINTS
    )

    internal fun normalise(text: String): String =
        text.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun extractJson(raw: String): JSONObject? {
        val cleaned = raw.replace("```json", "", ignoreCase = true).replace("```", "").trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONObject(cleaned.substring(start, end + 1)) }.getOrNull()
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
}

/**
 * Writes a sermon's notes with whatever model [LanguageModel] resolves to — Gemini in Internet mode,
 * the on-device model otherwise. A sermon too long for the model's context is read in parts and
 * the parts' notes merged, so a small on-device model can still do it, just more slowly.
 */
class SermonExtractionEngine(
    private val languageModel: LanguageModel,
    private val contextTokens: Int
) {
    suspend fun extract(
        segments: List<TranscriptSegment>,
        hints: SermonHints = SermonHints(),
        onPart: (Int, Int) -> Unit = { _, _ -> }
    ): AiResult<SermonExtraction> {
        if (segments.isEmpty()) return AiResult.Failed("There is no transcript to write notes from.")
        val parts = chunk(segments)
        val results = mutableListOf<SermonExtraction>()
        var lastFailure: AiResult<*>? = null
        parts.forEachIndexed { i, part ->
            onPart(i + 1, parts.size)
            when (val out = languageModel.generate(FaithPrompts.sermonPrompt(part, i + 1, parts.size, hints), maxOutputTokens = OUTPUT_TOKENS)) {
                is AiResult.Success -> SermonExtractionParser.parse(out.value, segments)?.let { results += it }
                else -> lastFailure = out
            }
        }
        if (results.isEmpty()) {
            @Suppress("UNCHECKED_CAST")
            return (lastFailure as? AiResult<SermonExtraction>) ?: AiResult.Failed("The model's answer couldn't be used.")
        }
        var whole = results.singleOrNull() ?: SermonExtractionParser.merge(results).let { merged ->
            val out = languageModel.generate(FaithPrompts.outlinePrompt(results), maxOutputTokens = OUTLINE_TOKENS)
            if (out is AiResult.Success) SermonExtractionParser.outline(out.value, merged, segments) else merged
        }
        hints.shape?.let { whole = whole.copy(shape = it) }
        return AiResult.Success(whole)
    }

    /** Splits the transcript so each part plus the prompt fits the model's context. */
    internal fun chunk(segments: List<TranscriptSegment>): List<List<TranscriptSegment>> {
        val budgetChars = ((contextTokens - OUTPUT_TOKENS - PROMPT_OVERHEAD_TOKENS).coerceAtLeast(600)) * CHARS_PER_TOKEN
        val parts = mutableListOf<List<TranscriptSegment>>()
        var current = mutableListOf<TranscriptSegment>()
        var size = 0
        for (s in segments) {
            val len = (s.cleanedText ?: s.text).length + s.id.length + 24
            if (current.isNotEmpty() && size + len > budgetChars) {
                parts += current; current = mutableListOf(); size = 0
            }
            current += s; size += len
        }
        if (current.isNotEmpty()) parts += current
        return parts
    }

    companion object {
        const val OUTPUT_TOKENS = 2_200
        private const val OUTLINE_TOKENS = 400
        private const val PROMPT_OVERHEAD_TOKENS = 1_500
        private const val CHARS_PER_TOKEN = 4
    }
}
