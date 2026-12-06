package com.craftflowtechnologies.meetingmind.core.learning

import com.craftflowtechnologies.meetingmind.core.model.ActivityExtras
import com.craftflowtechnologies.meetingmind.core.model.LearningActivity
import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType
import com.craftflowtechnologies.meetingmind.feature.learn.SubjectStyle
import kotlin.math.abs

/*
 * Exam-style questions from a lecture, as plain data (pure Kotlin, unit-tested in LectureQuestionsTest).
 *
 * Every question an AI or the offline generator writes passes [LectureQuestions.validate] before it is saved:
 * a question with no evidence in the lecture is dropped, boilerplate is dropped, and definition-style cards
 * are capped. Nothing here invents content; a set with nothing grounded is empty, which is acceptable.
 */

/** A question before it is stored. Only the fields its [type] uses are filled. */
data class DraftQuestion(
    val type: LearningActivityType,
    val prompt: String,
    val answer: String = "",
    /** MULTIPLE_CHOICE: all options, [answer] among them. ORDER: the items in the right order. */
    val options: List<String> = emptyList(),
    /** Where the lecture answers it, in milliseconds from the start of the recording. */
    val sourceMs: Long? = null,
    /** The lecturer's own words that the question rests on. Checked against the transcript. */
    val quote: String = "",
    val numericAnswer: Double? = null,
    val unit: String? = null,
    val tolerance: Double? = null,
    val steps: List<String> = emptyList(),
    val marks: Int? = null,
    val rubricPoints: List<String> = emptyList(),
    val conceptName: String? = null,
    /** The CheckKind name, e.g. "ARGUE", when the generator set one. */
    val kind: String? = null
)

/** The question mix for a subject, written into the AI prompt. */
fun questionMixFor(style: SubjectStyle): String = when (style) {
    SubjectStyle.QUANTITATIVE ->
        "Mostly WORKED_PROBLEM: a calculation the lecture teaches, with numericAnswer, unit, and steps. " +
            "Add some APPLICATION (use the formula on new numbers) and some questions that ask the learner to read a result from a graph or table. " +
            "Use RECALL only for a term the lecturer stressed."
    SubjectStyle.SCIENCE ->
        "Mostly EXPLAIN_WHY and APPLICATION: a cause and effect the lecture gives (\"why does X happen when Y\"). " +
            "Some WORKED_PROBLEM with numericAnswer where the lecture calculates something. Use RECALL only for a term the lecturer stressed."
    SubjectStyle.HUMANITIES ->
        "Mostly ARGUE: \"To what extent...\" or \"Assess...\" questions with marks and rubricPoints (2 to 5 points the lecture supports). " +
            "Some ORDER (events the lecture dates or sequences, in the right order in items) and EXPLAIN_WHY. Include a compare question when the lecture contrasts two views."
    SubjectStyle.CODE ->
        "CODE_TRACE: predict the output or the bug of code the lecture shows, with the answer. Some EXPLAIN_WHY about a complexity or design choice."
    SubjectStyle.GENERAL ->
        "Mostly EXPLAIN_WHY and APPLICATION. Some MULTIPLE_CHOICE with three plausible options taken from the lecture. " +
            "Use RECALL only for a term the lecturer stressed."
}

object LectureQuestions {
    /** A set holds at most this share of definition-style questions. */
    const val MaxDefinitionShare = 0.2

    /** [LearningActivity.extras] kind of a question made from general knowledge (a topic, not a lecture). */
    const val GeneralKnowledgeKind = "GENERAL"

    /** Shown once at the top of practice made from general knowledge. */
    const val GeneralKnowledgeLabel = "From general knowledge, not one of your lectures"

    /** Shown for a topic typed with no lecture and no AI: what to do next, never an empty screen. */
    fun noAiTopicMessage(topic: String): String =
        "There is nothing to practise yet on \"$topic\". Record or import a lecture on it, or turn on online AI " +
            "to make questions from general knowledge."

    private val boilerplate = listOf(
        "explain the significance", "in this context", "key concept introduced", "unrelated constant",
        "inverse boundary condition", "secondary side-effect", "invariant regardless", "regarding ",
        "fundamental principles and definitions"
    )

    private val definitionPrompt = Regex("""^\s*(define|what is|what are|what does|give the definition|state the definition)\b""", RegexOption.IGNORE_CASE)

    /** A definition-style question: a recall card, or "Define X" / "What is X". */
    fun isDefinitionStyle(d: DraftQuestion): Boolean =
        d.type == LearningActivityType.RECALL || definitionPrompt.containsMatchIn(d.prompt.replace("*", ""))

    /** Lower case, punctuation and extra spaces removed: the form used to compare quotes and prompts. */
    fun normalized(s: String): String =
        s.lowercase().replace(Regex("""[^\p{L}\p{N}.\s]"""), " ").replace(Regex("""\s+"""), " ").trim()

    /**
     * Keeps only the questions the lecture supports, in order. [lectureText] is the transcript's words
     * (no timestamps); [lectureEndMs] bounds the times a question may point to.
     */
    fun validate(
        drafts: List<DraftQuestion>,
        lectureText: String,
        style: SubjectStyle,
        lectureEndMs: Long = Long.MAX_VALUE,
        /** A topic with no lecture: questions come from general knowledge, so no evidence is required. */
        generalKnowledge: Boolean = false
    ): List<DraftQuestion> {
        val lecture = normalized(lectureText)
        val kept = mutableListOf<DraftQuestion>()
        for (raw in drafts) {
            val d = repaired(raw, lecture, lectureEndMs, generalKnowledge) ?: continue
            if (kept.any { similar(it.prompt, d.prompt) }) continue
            kept += d
        }
        // Definition-style cards: at most a fifth of the set. Keep the earliest, which the generator orders first.
        val defs = kept.count { isDefinitionStyle(it) }
        val others = kept.size - defs
        val allowedDefs = (others * MaxDefinitionShare / (1 - MaxDefinitionShare)).toInt()
        var defsKept = 0
        return kept.filter { d ->
            if (!isDefinitionStyle(d)) true else (defsKept < allowedDefs).also { if (it) defsKept++ }
        }
    }

    /** One question checked and repaired, or null when it must be dropped. */
    private fun repaired(d: DraftQuestion, lecture: String, lectureEndMs: Long, generalKnowledge: Boolean): DraftQuestion? {
        val prompt = d.prompt.trim()
        if (prompt.length < 12) return null
        if (boilerplate.any { prompt.lowercase().contains(it) }) return null
        if (!generalKnowledge && !grounded(d, lecture, lectureEndMs)) return null

        return when (d.type) {
            LearningActivityType.WORKED_PROBLEM -> when {
                d.numericAnswer != null -> if (d.numericAnswer.isFinite()) d.copy(prompt = prompt) else null
                d.steps.count { it.isNotBlank() } >= 1 -> d.copy(prompt = prompt)
                // No number and no steps: the learner explains instead of computing.
                else -> d.copy(type = LearningActivityType.EXPLAIN_WHY, prompt = prompt, numericAnswer = null, steps = emptyList())
            }
            LearningActivityType.MULTIPLE_CHOICE -> {
                val options = d.options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                val answer = d.answer.trim()
                val correct = options.firstOrNull { it.equals(answer, ignoreCase = true) } ?: return null
                if (options.size < 3) return null
                // Plausible: the wrong options are the lecture's own words, not made-up foils.
                val distractors = options.filter { it != correct }
                if (!generalKnowledge && distractors.count { normalized(it).length >= 3 && lecture.contains(normalized(it)) } < 2) return null
                if (distractors.any { o -> boilerplate.any { o.lowercase().contains(it) } }) return null
                d.copy(prompt = prompt, options = options, answer = correct)
            }
            LearningActivityType.ORDER -> {
                val items = d.options.map { it.trim() }.filter { it.isNotEmpty() }
                if (items.size !in 3..6) return null
                d.copy(prompt = prompt, options = items, answer = items.joinToString("\n"))
            }
            LearningActivityType.ARGUE -> {
                val points = d.rubricPoints.map { it.trim() }.filter { it.isNotEmpty() }
                if (points.size < 2 || d.answer.isBlank()) return null
                d.copy(prompt = prompt, rubricPoints = points, marks = d.marks ?: points.size)
            }
            else -> {
                if (d.answer.isBlank() && d.numericAnswer == null) return null
                d.copy(prompt = prompt)
            }
        }
    }

    /** Evidence: a time inside the recording, or a quote the transcript really contains. */
    private fun grounded(d: DraftQuestion, lecture: String, lectureEndMs: Long): Boolean {
        val time = d.sourceMs
        if (time != null) return time in 0..lectureEndMs
        val quote = normalized(d.quote)
        return quote.length >= 8 && lecture.contains(quote)
    }

    private fun similar(a: String, b: String): Boolean {
        val x = normalized(a).split(' ').filter { it.length > 2 }.toSet()
        val y = normalized(b).split(' ').filter { it.length > 2 }.toSet()
        if (x.isEmpty() || y.isEmpty()) return false
        return x.intersect(y).size.toDouble() / x.union(y).size >= 0.8
    }

    /** The stored form of a validated question. [conceptId] links it to a concept when one is known. */
    fun toActivity(
        d: DraftQuestion,
        id: String,
        sessionId: String,
        conceptId: String?,
        difficulty: String,
        isDiagnostic: Boolean,
        now: Long
    ): LearningActivity {
        val numeric = d.numericAnswer
        val expected = when {
            d.type == LearningActivityType.ORDER -> d.steps.ifEmpty { d.options }.joinToString("\n")
            d.answer.isNotBlank() -> d.answer
            numeric != null -> numeric.toString() + (d.unit?.let { " $it" } ?: "")
            else -> ""
        }
        return LearningActivity(
            id = id,
            sessionId = sessionId,
            conceptId = conceptId,
            type = d.type,
            prompt = d.prompt,
            expectedAnswer = expected,
            options = if (d.type == LearningActivityType.ORDER) d.options else if (d.type == LearningActivityType.MULTIPLE_CHOICE) d.options else emptyList(),
            difficulty = difficulty,
            isDiagnostic = isDiagnostic,
            createdAt = now,
            updatedAt = now,
            extras = ActivityExtras(
                numericAnswer = numeric,
                unit = d.unit,
                tolerance = d.tolerance,
                steps = d.steps,
                marks = d.marks,
                rubricPoints = d.rubricPoints,
                sourceMs = d.sourceMs,
                kind = d.kind
            )
        )
    }
}

/**
 * Offline questions, written only from the lecture's own words (no template). Returns fewer, grounded items,
 * or none. [segments] are (startMs, text) pairs in lecture order.
 */
object LectureQuestionGenerator {
    private val year = Regex("""\b(1[0-9]{3}|20[0-9]{2})\b""")
    private val exampleWord = Regex("""\b(example|worked|for instance)\b""", RegexOption.IGNORE_CASE)
    private val equation = Regex("""^(.*\d.*?)=\s*(-?\d+(?:\.\d+)?)\s*([A-Za-z/%°²³]+)?\b.*$""")

    fun fromSegments(segments: List<Pair<Long?, String>>): List<DraftQuestion> {
        val sentences = segments.flatMap { (ms, text) -> splitSentences(text).map { ms to it } }
        return orderFromDates(sentences) + workedFromExamples(sentences)
    }

    /** Dated events in lecture order (one per year): an ORDER question to put them in date order. */
    internal fun orderFromDates(sentences: List<Pair<Long?, String>>): List<DraftQuestion> {
        val events = mutableListOf<Triple<Long?, Int, String>>()
        val years = mutableSetOf<Int>()
        for ((ms, s) in sentences) {
            val y = year.find(s)?.value?.toInt() ?: continue
            if (!years.add(y)) continue
            events += Triple(ms, y, s.trim().trimEnd('.', ';'))
            if (events.size == 5) break
        }
        if (events.size < 3) return emptyList()
        val chronological = events.sortedBy { it.second }.map { it.third }
        return listOf(
            DraftQuestion(
                type = LearningActivityType.ORDER,
                prompt = "Put these events from the lecture in the order they happened.",
                options = chronological,
                answer = chronological.joinToString("\n"),
                sourceMs = events.first().first,
                quote = events.first().third,
                kind = "ORDER"
            )
        )
    }

    /**
     * A worked example the lecturer wrote out: "... = 12 m/s" after an example cue. The question is the
     * calculation with the result hidden; the answer is the lecturer's number.
     */
    internal fun workedFromExamples(sentences: List<Pair<Long?, String>>): List<DraftQuestion> {
        val out = mutableListOf<DraftQuestion>()
        sentences.forEachIndexed { i, (ms, s) ->
            val cued = exampleWord.containsMatchIn(s) || (i > 0 && exampleWord.containsMatchIn(sentences[i - 1].second))
            if (!cued) return@forEachIndexed
            val m = equation.find(s.trim()) ?: return@forEachIndexed
            val left = m.groupValues[1].trim().trimEnd(':', ',')
            if (left.length < 3 || left.count { it.isDigit() } < 1) return@forEachIndexed
            val value = m.groupValues[2].toDoubleOrNull() ?: return@forEachIndexed
            val unit = m.groupValues[3].takeIf { it.isNotBlank() }
            out += DraftQuestion(
                type = LearningActivityType.WORKED_PROBLEM,
                prompt = "Work it out: $left = ?",
                answer = s.trim(),
                sourceMs = ms,
                quote = s.trim(),
                numericAnswer = value,
                unit = unit,
                tolerance = maxOf(abs(value) * 0.01, 0.01),
                kind = "WORKED"
            )
        }
        return out
    }

    private fun splitSentences(text: String): List<String> =
        text.split(Regex("""(?<=[.!?])\s+|\n+""")).map { it.trim() }.filter { it.length in 12..240 }
}

/** Number entry: a typed answer is right when it is within the tolerance of the stored number. */
object NumberCheck {
    /** Reads a typed number. Accepts a decimal comma and spaces; null when there is no number. */
    fun parse(raw: String): Double? {
        val cleaned = raw.trim().replace(" ", "").replace(',', '.')
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == ".") return null
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /** True when [given] is within [tolerance] of [expected]. Without a tolerance: 1 per cent of the answer. */
    fun isWithin(given: Double, expected: Double, tolerance: Double?): Boolean {
        val allowed = tolerance ?: (abs(expected) * 0.01)
        return abs(given - expected) <= allowed + 1e-9
    }
}
