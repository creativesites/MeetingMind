package com.craftflowtechnologies.meetingmind.core.work.picture

import org.json.JSONArray
import org.json.JSONObject

/*
 * What a long note says beyond its tasks, decisions, risks and questions (those are items, approved
 * by the person). The note itself is never changed or split: everything here keeps the words it came
 * from, and anything whose words are not in the note is dropped. All of it can be read again from
 * the note at any time (design/work-world-v2).
 */

/** A piece of a note's meaning with the passage it came from. */
data class Cited(val text: String, val quote: String)

/** [replaces] is true when the note itself says this is a new value: "moved to", "now", "instead of". */
data class Fact(val label: String, val value: String, val quote: String, val replaces: Boolean = false)

data class StepList(val title: String, val steps: List<String>, val quote: String)

/** A question this note answers. [question] is how the question was put, [answer] what the note says. */
data class Answer(val question: String, val answer: String, val quote: String)

data class NoteKnowledge(
    val summary: Cited? = null,
    val facts: List<Fact> = emptyList(),
    val steps: List<StepList> = emptyList(),
    val tools: List<Cited> = emptyList(),
    val ideas: List<Cited> = emptyList(),
    val answers: List<Answer> = emptyList()
) {
    val isEmpty: Boolean get() = summary == null && facts.isEmpty() && steps.isEmpty() && tools.isEmpty() && ideas.isEmpty() && answers.isEmpty()

    /** This reading followed by the reading of a later part of the same note. */
    operator fun plus(later: NoteKnowledge) = NoteKnowledge(
        summary = summary ?: later.summary,
        facts = (facts + later.facts).distinctBy { KnowledgeJson.norm(it.label) to KnowledgeJson.norm(it.value) },
        steps = (steps + later.steps).distinctBy { KnowledgeJson.norm(it.title) },
        tools = (tools + later.tools).distinctBy { KnowledgeJson.norm(it.text) },
        ideas = (ideas + later.ideas).distinctBy { KnowledgeJson.norm(it.text) },
        answers = (answers + later.answers).distinctBy { KnowledgeJson.norm(it.question) }
    )
}

object KnowledgeJson {
    const val MAX_EACH = 20
    const val MAX_TEXT = 400
    const val MAX_LABEL = 40

    /** A sentence that says a value took the place of an earlier one. */
    private val CHANGED = Regex("\\b(moved (to|from|back|up)|pushed (to|back)|postponed|brought forward|rescheduled|delayed|now \\S|no longer|instead of|changed (to|from)|went (up|down)|raised to|cut to|lowered to|increased to|new (date|price|budget|deadline|total|cost))\\b")

    /** Lower case, single spaces, and none of the marks Markdown or a model may add or lose. */
    fun norm(s: String): String = s.lowercase()
        .replace(Regex("[*_`#>]"), "")
        .replace('’', '\'').replace('‘', '\'').replace('“', '"').replace('”', '"')
        .replace(Regex("\\s+"), " ").trim()

    /**
     * Reads a model reply (or a stored row). With [noteText], an entry is kept only when its quote
     * appears in the note: a claim that cannot be shown is not shown.
     */
    fun parse(json: JSONObject, noteText: String? = null): NoteKnowledge {
        val hay = noteText?.let(::norm)
        fun quoted(q: String) = q.isNotBlank() && (hay == null || norm(q) in hay)
        fun <T> list(key: String, make: (JSONObject) -> T?): List<T> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(make) }.take(MAX_EACH)
        }
        fun JSONObject.str(key: String, max: Int = MAX_TEXT): String = optString(key).trim().takeIf { it != "null" }.orEmpty().take(max)
        fun cited(o: JSONObject): Cited? {
            val text = o.str("text")
            val quote = o.str("quote")
            return if (text.isNotBlank() && quoted(quote)) Cited(text, quote) else null
        }
        return NoteKnowledge(
            summary = json.optJSONObject("summary")?.let(::cited),
            facts = list("facts") { o ->
                val label = o.str("label", MAX_LABEL)
                val value = o.str("value", 120)
                val quote = o.str("quote")
                if (label.isNotBlank() && value.isNotBlank() && quoted(quote)) Fact(label, value, quote, o.optBoolean("replaces") || CHANGED.containsMatchIn(norm(quote))) else null
            },
            steps = list("steps") { o ->
                val arr = o.optJSONArray("steps") ?: return@list null
                val steps = (0 until arr.length()).map { arr.optString(it).trim().take(160) }.filter { it.isNotBlank() }.take(MAX_EACH)
                val quote = o.str("quote")
                if (steps.size > 1 && quoted(quote)) StepList(o.str("title", 80), steps, quote) else null
            },
            tools = list("tools", ::cited),
            ideas = list("ideas", ::cited),
            answers = list("answers") { o ->
                val q = o.str("question")
                val a = o.str("answer")
                val quote = o.str("quote")
                if (q.isNotBlank() && a.isNotBlank() && quoted(quote)) Answer(q, a, quote) else null
            }
        )
    }

    fun encode(k: NoteKnowledge): String {
        fun cited(c: Cited) = JSONObject().put("text", c.text).put("quote", c.quote)
        fun <T> arr(list: List<T>, make: (T) -> JSONObject) = JSONArray().also { a -> list.forEach { a.put(make(it)) } }
        return JSONObject().apply {
            k.summary?.let { put("summary", cited(it)) }
            put("facts", arr(k.facts) { JSONObject().put("label", it.label).put("value", it.value).put("quote", it.quote).put("replaces", it.replaces) })
            put("steps", arr(k.steps) { JSONObject().put("title", it.title).put("steps", JSONArray(it.steps)).put("quote", it.quote) })
            put("tools", arr(k.tools, ::cited))
            put("ideas", arr(k.ideas, ::cited))
            put("answers", arr(k.answers) { JSONObject().put("question", it.question).put("answer", it.answer).put("quote", it.quote) })
        }.toString()
    }

    fun decode(json: String): NoteKnowledge = runCatching { parse(JSONObject(json)) }.getOrDefault(NoteKnowledge())
}
