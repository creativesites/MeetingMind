package com.craftflowtechnologies.meetingmind.core.notes

import com.craftflowtechnologies.meetingmind.core.model.Speaker
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment

/** What to include when copying a transcript. All false means plain prose. */
data class TranscriptCopyOptions(
    /** Prefix each paragraph with its start time, `[mm:ss]` (or `[h:mm:ss]` past an hour). */
    val times: Boolean = false,
    /** Prefix each paragraph with the speaker's name, and merge a speaker's consecutive segments. */
    val speakers: Boolean = false,
    /**
     * Remove filler words and repeated words, using [TranscriptText.tidy]. Reads `cleanedText` when
     * present and the segment is not user-edited.
     */
    val tidy: Boolean = false
)

/**
 * Turns transcript segments into plain text for copying out of a recording: "as said" by default,
 * tidied only when asked. Pure, no Android types.
 */
object TranscriptText {

    /** Plain copies start a new paragraph after a pause longer than this. */
    private const val PARAGRAPH_GAP_MS = 4_000L

    private val FILLER = Regex("""(?i)\b(?:umm|um|uhh|uh|erm|er|hmm|mm)\b,?[ \t]*""")
    private val REPEATED_WORD = Regex("""(?i)\b([\p{L}']+)\s+\1\b""")
    private val SPACE_RUN = Regex("""[ \t]{2,}""")
    private val SPACE_BEFORE_COMMA = Regex("""[ \t]+,""")
    private val WHITESPACE = Regex("""\s+""")

    /**
     * The transcript as text. Segments are ordered by start time; blank ones are skipped. Each
     * paragraph is one or more segments joined by a space, paragraphs separated by a blank line.
     *
     * - Consecutive segments by the same speaker merge when [TranscriptCopyOptions.speakers] is on,
     *   or when times are off (plain copy). With times on and speakers off, every segment is its own
     *   paragraph.
     * - Plain copies also start a new paragraph when the speaker changes or after a pause over 4 s.
     * - Speaker names come from [speakers] (see [TranscriptBlocks.speakerLabel]); with no speaker
     *   information, the text is printed without a name.
     */
    fun format(
        segments: List<TranscriptSegment>,
        speakers: List<Speaker> = emptyList(),
        options: TranscriptCopyOptions = TranscriptCopyOptions()
    ): String {
        val pieces = segments.sortedBy { it.startMs }.mapNotNull { seg ->
            // A person's own correction always wins; cleanup of an edited segment is stale, so never used.
            val raw = if (options.tidy && !seg.isUserEdited) seg.cleanedText?.takeIf { it.isNotBlank() } ?: seg.text else seg.text
            val text = if (options.tidy) tidy(raw) else raw.trim()
            if (text.isBlank()) null else Piece(seg, TranscriptBlocks.speakerLabel(seg, speakers), text)
        }
        if (pieces.isEmpty()) return ""

        val merge = options.speakers || !options.times
        val paragraphs = mutableListOf<MutableList<Piece>>()
        var prev: Piece? = null
        for (p in pieces) {
            val last = prev
            val startNew = last == null || !merge || p.label != last.label ||
                (!options.speakers && p.seg.startMs - last.seg.endMs > PARAGRAPH_GAP_MS)
            if (startNew) paragraphs.add(mutableListOf())
            paragraphs.last().add(p)
            prev = p
        }

        return paragraphs.joinToString("\n\n") { para ->
            val first = para.first()
            val prefix = buildString {
                if (options.times) append('[').append(formatTime(first.seg.startMs)).append("] ")
                if (options.speakers) first.label?.let { append(it).append(": ") }
            }
            prefix + para.joinToString(" ") { it.text }
        }
    }

    /** Number of words in [text], split on whitespace. Zero for blank text. */
    fun wordCount(text: String): Int =
        text.trim().split(WHITESPACE).count { it.isNotEmpty() }

    /** `06:10` under an hour, `1:02:05` from an hour up. Negative values are shown as zero. */
    fun formatTime(ms: Long): String {
        val totalSeconds = maxOf(0L, ms) / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    /**
     * Removes filler words (um, uh, er, erm, hmm, mm and their longer forms) and immediately
     * repeated words, case-insensitively and as whole words. Other words are never removed. If a
     * removed filler began a sentence, the word after it is capitalised.
     */
    fun tidy(text: String): String {
        val out = StringBuilder()
        val capitalise = mutableListOf<Int>()
        var pos = 0
        for (m in FILLER.findAll(text)) {
            out.append(text, pos, m.range.first)
            pos = m.range.last + 1
            // The regex already consumed a trailing comma and spaces. Before closing punctuation,
            // drop what is left of the separator so "we think um." becomes "we think."
            if (pos < text.length && text[pos] in ".!?;:") {
                while (out.isNotEmpty() && (out.last() == ' ' || out.last() == '\t' || out.last() == ',')) {
                    out.setLength(out.length - 1)
                }
            }
            if (out.isBlank() || out.trimEnd().last() in ".!?") capitalise += out.length
        }
        out.append(text, pos, text.length)

        capitalise.forEach { i ->
            if (i < out.length && out[i].isLetter()) out.setCharAt(i, out[i].uppercaseChar())
        }

        var s = out.toString()
        while (REPEATED_WORD.containsMatchIn(s)) s = REPEATED_WORD.replace(s, "$1")
        s = SPACE_RUN.replace(s, " ")
        s = SPACE_BEFORE_COMMA.replace(s, ",")
        return s.trim()
    }

    private class Piece(val seg: TranscriptSegment, val label: String?, val text: String)
}
