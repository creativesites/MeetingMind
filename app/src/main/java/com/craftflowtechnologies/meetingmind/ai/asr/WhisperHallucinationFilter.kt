package com.craftflowtechnologies.meetingmind.ai.asr

import com.craftflowtechnologies.meetingmind.ai.transcript.CanonicalWord

/**
 * Removes output Whisper invents when a window holds silence, music or noise.
 *
 * Only three things are ever removed: a window whose whole text is a known silence phrase, bracketed
 * or symbol-only annotations such as "[Music]" or "♪", and the extra copies of a phrase Whisper
 * repeats three or more times in a row (those collapse to one). Anything else is kept as it is.
 */
internal object WhisperHallucinationFilter {

    /** Phrases Whisper produces for silence. Compared with [key], so punctuation does not matter. */
    private val SILENCE_PHRASES: Set<String> = setOf(
        "thank you",
        "thanks for watching",
        "thank you for watching",
        "thank you so much for watching",
        "please subscribe",
        "subtitles by the amara.org community",
        "you",
        "bye",
        "music"
    ).map { key(it) }.toSet()

    /** A single word that is only a bracketed annotation or music symbols, e.g. "[Music]", "(applause)", "♪". */
    private val ANNOTATION = Regex("""^[\[(].*[\])][.,!?]*$|^[♪♫♬♩\s]+$""")

    private const val MAX_NGRAM = 4
    private const val MIN_REPEATS = 3

    /** Returns [words] with hallucinated content removed. The input is not modified. */
    fun clean(words: List<CanonicalWord>): List<CanonicalWord> {
        if (words.isEmpty()) return words
        val withoutAnnotations = words.filterNot { ANNOTATION.matches(it.text.trim()) }
        val collapsed = collapseRepeats(withoutAnnotations)
        if (collapsed.isEmpty()) return emptyList()
        val wholeText = key(collapsed.joinToString(" ") { it.text })
        return if (wholeText in SILENCE_PHRASES) emptyList() else collapsed
    }

    /**
     * Collapses a run of the same 1–4 word phrase repeated 3+ times to one occurrence, keeping the
     * first occurrence's word and timing. The shortest repeating phrase wins at each position.
     */
    private fun collapseRepeats(words: List<CanonicalWord>): List<CanonicalWord> {
        val keys = words.map { key(it.text) }
        val out = mutableListOf<CanonicalWord>()
        var i = 0
        while (i < words.size) {
            var collapsedAt = 0
            for (n in 1..MAX_NGRAM) {
                if (i + n > words.size) break
                var repeats = 1
                while (i + (repeats + 1) * n <= words.size && sameBlock(keys, i, i + repeats * n, n)) repeats++
                if (repeats >= MIN_REPEATS) {
                    out.addAll(words.subList(i, i + n))
                    collapsedAt = repeats * n
                    break
                }
            }
            if (collapsedAt > 0) {
                i += collapsedAt
            } else {
                out.add(words[i])
                i++
            }
        }
        return out
    }

    private fun sameBlock(keys: List<String>, a: Int, b: Int, n: Int): Boolean {
        for (k in 0 until n) if (keys[a + k] != keys[b + k]) return false
        return true
    }

    /** Lowercase, punctuation removed, single spaces: "Thank you." and "thank you" compare equal. */
    private fun key(text: String): String =
        text.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), "")
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ")
}
