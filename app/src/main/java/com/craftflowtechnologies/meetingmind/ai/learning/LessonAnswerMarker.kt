package com.craftflowtechnologies.meetingmind.ai.learning

import com.craftflowtechnologies.meetingmind.feature.learn.AnswerMarker
import com.craftflowtechnologies.meetingmind.feature.learn.MarkResult
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.formatLectureTime
import kotlinx.coroutines.CancellationException

/**
 * Marks a written answer (EXPLAIN or ARGUE) against the check's rubric and the lecture text.
 *
 * [askJson] sends the marking prompt and returns the model's JSON reply, or null when no AI answered (offline, not set
 * up, allowance used up). [forEngine] wires it to [LearningAiEngine], the same route Teach-Back uses. When there is no
 * usable reply, the answer is checked on the phone by key words, and the headline says so.
 */
class LessonAnswerMarker(
    private val askJson: suspend (prompt: String) -> String?
) : AnswerMarker {

    override suspend fun mark(check: StudyCheck, answer: String, lectureText: String): Result<MarkResult> {
        val written = answer.trim()
        if (written.isEmpty()) return Result.failure(IllegalArgumentException("There is no answer to mark."))
        val reply = try {
            askJson(prompt(check, written, lectureText))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        val fromModel = reply?.let { parse(it, check) }
        return Result.success(fromModel ?: heuristic(check, written))
    }

    companion object {
        /** Lecture text sent with a marking prompt. Long lectures are cut, which the prompt says. */
        const val MAX_LECTURE_CHARS = 12_000

        /** Words of this length or more can carry a rubric point. Shorter ones ("the", "and") cannot. */
        private const val MIN_KEY_WORD = 4

        private val STOP_WORDS = setOf(
            "that", "this", "with", "from", "they", "them", "their", "were", "have", "which", "what", "when", "then",
            "than", "into", "about", "each", "only", "also", "because", "there", "these", "those", "does", "should",
            "would", "could", "being", "name", "names", "point", "points", "answer", "student", "using", "lecture",
            "lecturer", "says", "said", "give", "gives", "one", "two", "some", "more", "most", "very", "just"
        )

        fun forEngine(engine: LearningAiEngine): LessonAnswerMarker =
            LessonAnswerMarker(askJson = { prompt -> engine.generateStudyJson(prompt) })

        /** The most marks an answer can earn: the check's marks, or one per rubric point. At least 1. */
        fun outOf(check: StudyCheck): Int = (check.marks ?: check.rubric.size).coerceAtLeast(1)

        fun prompt(check: StudyCheck, answer: String, lectureText: String): String = buildString {
            val outOf = outOf(check)
            appendLine("Mark a student's written answer. Mark only against the rubric points below and the lecture text.")
            appendLine("Give a mark only for what the answer says and the lecture supports. Never give credit for facts the lecture does not contain.")
            appendLine("The lecture text may be cut short. Cite lecture times in mm:ss when you point to the lecture.")
            appendLine()
            appendLine("QUESTION: ${check.prompt}")
            appendLine("RUBRIC, out of $outOf marks in total:")
            check.rubric.forEach { appendLine("- $it") }
            appendLine("MODEL ANSWER: ${check.answer}")
            appendLine()
            appendLine("LECTURE:")
            appendLine(lectureText.take(MAX_LECTURE_CHARS))
            appendLine()
            appendLine("STUDENT'S ANSWER:")
            appendLine(answer)
            appendLine()
            appendLine(
                "Output one JSON object only: {\"score\": 0, \"outOf\": $outOf, \"headline\": \"4 of 6. A solid answer.\", " +
                    "\"met\": [\"rubric points the answer meets\"], \"toImprove\": [\"what would earn the missing marks, citing the lecture time\"]}"
            )
        }

        /** The model's marking, or null when the reply is not a usable marking (no score, no headline). */
        fun parse(raw: String, check: StudyCheck): MarkResult? {
            val json = StudyKitGenerator.extractJsonObject(raw) ?: return null
            val headline = json.optString("headline", "").trim().takeIf { it.isNotEmpty() } ?: return null
            if (!json.has("score") || json.isNull("score")) return null
            val outOf = outOf(check)
            val score = json.optInt("score", -1).takeIf { it >= 0 } ?: return null
            return MarkResult(
                score = score.coerceAtMost(outOf),
                outOf = outOf,
                headline = headline,
                met = strings(json.optJSONArray("met")),
                toImprove = strings(json.optJSONArray("toImprove"))
            )
        }

        /**
         * Checks the answer on the phone. A rubric point counts as met when at least half of its key words appear
         * in the answer (a word matches its own five-letter stem too). It is only a key-word check, and says so.
         */
        fun heuristic(check: StudyCheck, answer: String): MarkResult {
            val outOf = outOf(check)
            val rubric = check.rubric
            val answerWords = words(answer)
            val met = mutableListOf<String>()
            val missing = mutableListOf<String>()
            for (point in rubric) {
                val keys = words(point).filter { it.length >= MIN_KEY_WORD && it !in STOP_WORDS }
                val hits = keys.count { key -> answerWords.any { it == key || (key.length >= 5 && it.startsWith(key.take(5))) } }
                val isMet = keys.isNotEmpty() && hits * 2 >= keys.size
                if (isMet) met += point else missing += point
            }
            val score = if (rubric.isEmpty()) 0 else Math.round(met.size.toDouble() * outOf / rubric.size).toInt()
            val toImprove = missing.map { point ->
                val where = check.sourceMs?.let { " (lecture ${formatLectureTime(it)})" }.orEmpty()
                "Add: $point$where"
            }
            return MarkResult(
                score = score,
                outOf = outOf,
                headline = "$score of $outOf. Checked on your phone, by key words only, so read the lecture to confirm.",
                met = met,
                toImprove = toImprove
            )
        }

        private fun words(text: String): Set<String> =
            Regex("[\\p{L}\\p{N}]+").findAll(text.lowercase()).map { it.value }.toSet()

        private fun strings(arr: org.json.JSONArray?): List<String> {
            if (arr == null) return emptyList()
            return List(arr.length()) { i -> arr.optString(i).trim() }.filter { it.isNotEmpty() }
        }
    }
}
