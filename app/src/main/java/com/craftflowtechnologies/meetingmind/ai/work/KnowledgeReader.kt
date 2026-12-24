package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.notes.MarkdownChunks
import com.craftflowtechnologies.meetingmind.core.work.picture.KnowledgeJson
import com.craftflowtechnologies.meetingmind.core.work.picture.NoteKnowledge

/** Cuts a long text into parts the model can read whole, at paragraph and section edges. */
object LongText {
    fun parts(text: String, max: Int): List<String> {
        val clean = text.trim()
        if (clean.length <= max) return listOf(clean)
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        fun flush() {
            if (cur.isNotBlank()) out += cur.toString().trim()
            cur.clear()
        }
        for (chunk in MarkdownChunks.split(clean)) {
            // A single block longer than the limit is cut at line ends, then by size.
            val pieces = if (chunk.length <= max) listOf(chunk) else chunk.lines().flatMap { it.chunked(max) }
            for (piece in pieces) {
                if (cur.length + piece.length + 2 > max) flush()
                cur.append(piece).append("\n\n")
            }
        }
        flush()
        return out
    }
}

/** Reads one note into [NoteKnowledge] with the cloud model. The note is sent, never changed. */
object KnowledgeReader {
    const val PART_CHARS = 24_000
    const val MAX_PARTS = 40
    const val MAX_OUTPUT_TOKENS = 4096

    /** [complete] is false when a part could not be read or the note is longer than can be read at once. */
    data class Reading(val knowledge: NoteKnowledge, val complete: Boolean)

    /** Null when nothing at all could be read: the caller keeps what it had. */
    suspend fun read(title: String, text: String, model: LanguageModel, known: List<String> = emptyList()): Reading? {
        val parts = LongText.parts(text, PART_CHARS)
        var knowledge = NoteKnowledge()
        var read = 0
        for ((i, part) in parts.take(MAX_PARTS).withIndex()) {
            val raw = (model.generate(prompt(title, part, i, parts.size, known), MAX_OUTPUT_TOKENS) as? AiResult.Success)?.value ?: continue
            val json = PageComposer.jsonObjectIn(raw) ?: continue
            knowledge += KnowledgeJson.parse(json, part)
            read++
        }
        if (read == 0) return null
        return Reading(knowledge, complete = read == parts.size)
    }

    fun prompt(title: String, part: String, index: Int, count: Int, known: List<String> = emptyList()): String = """
        You read one note from a person's work project so the app can show what it says on the project's page.
        The note may be a pasted AI chat, an email thread, a transcript or the person's own writing.
        Note title: $title${if (count > 1) "\n        This is part ${index + 1} of $count of the note." else ""}

        Reply with one JSON object and nothing else:
        {"summary":{"text":"","quote":""},
         "facts":[{"label":"","value":"","replaces":false,"quote":""}],
         "steps":[{"title":"","steps":[""],"quote":""}],
         "tools":[{"text":"","quote":""}],
         "ideas":[{"text":"","quote":""}],
         "answers":[{"question":"","answer":"","quote":""}]}

        Rules:
        - "quote" is copied exactly from the note, one line or sentence that shows the entry. Never paraphrase a quote.
        - "summary": two or three sentences on where the project stands now, only if the note says so. Otherwise omit it.
        - "facts": values someone would look up again: dates, prices, counts, names of who is responsible. Short labels such as "Launch date".${if (known.isEmpty()) "" else "\n          The project already uses these labels; use the same one when it is the same thing: " + known.joinToString("; ") + "."}
        - "replaces": true only when the note says the value took over from an earlier one ("moved to", "now", "instead of").
        - "steps": a process or journey the note lays out in order. Not a to-do list.
        - "tools": technologies, systems or equipment the project uses, one each.
        - "ideas": suggestions and possibilities that nobody has agreed to.
        - "answers": open questions this note settles.
        - Do not list tasks, decisions, risks or open questions; the app reads those separately.
        - An AI's suggestion is an idea, not a fact. Use empty lists when the note has nothing. Invent nothing.

        NOTE:
    """.trimIndent() + "\n" + part
}
