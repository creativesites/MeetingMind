package com.craftflowtechnologies.meetingmind.ai.transcript

import com.craftflowtechnologies.meetingmind.ai.pipeline.TranscriptStructureEngine
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import java.util.UUID

/**
 * Paragraph shape for one kind of recording. Character targets, not pause thresholds, are the
 * primary control: a person reading a transcript expects paragraphs of a similar size, broken where
 * the speaker shifts, not wherever they took a breath.
 */
data class ReadableParagraphPolicy(
    /** Below this a paragraph is never closed by a pause alone (only by a speaker change or a long silence). */
    val minChars: Int,
    /** Around this size a paragraph closes at the next natural pause. */
    val targetChars: Int,
    /** Hard ceiling: the paragraph closes at the next sentence end, pause or not. */
    val maxChars: Int,
    /** A silence this long is a real boundary whatever the size (a topic change, a reading, a prayer). */
    val topicGapMs: Long,
    /** Hard ceiling on time, so a fast talker still gets breaks. */
    val maxDurationMs: Long
) {
    companion object {
        fun forType(type: RecordingType): ReadableParagraphPolicy = when (type) {
            RecordingType.LECTURE, RecordingType.SERMON, RecordingType.MOTIVATION, RecordingType.LIFE_SKILLS,
            RecordingType.RESEARCH, RecordingType.DEVOTIONAL, RecordingType.TESTIMONY ->
                ReadableParagraphPolicy(minChars = 260, targetChars = 650, maxChars = 1_300, topicGapMs = 6_000, maxDurationMs = 150_000)
            RecordingType.IDEA, RecordingType.VOICE_MEMO, RecordingType.JOURNAL, RecordingType.DICTATION,
            RecordingType.PRAYER, RecordingType.PRAYER_REQUEST, RecordingType.GRATITUDE, RecordingType.REFLECTION,
            RecordingType.PROJECT_BRIEF, RecordingType.DECISION_RECORD, RecordingType.WEEKLY_REVIEW ->
                ReadableParagraphPolicy(minChars = 200, targetChars = 520, maxChars = 1_100, topicGapMs = 5_000, maxDurationMs = 120_000)
            else ->
                ReadableParagraphPolicy(minChars = 160, targetChars = 420, maxChars = 900, topicGapMs = 4_500, maxDurationMs = 90_000)
        }
    }
}

/**
 * The paragraph layer for **cloud** transcripts.
 *
 * [com.craftflowtechnologies.meetingmind.ai.pipeline.DeterministicTranscriptStructureEngine] was
 * built to re-glue VAD fragments from the on-device recogniser, so it decides with fixed pause
 * thresholds (1.5 s for a meeting or a "General" recording) and short paragraph caps. Fed the
 * cloud's punctuated, word-timed sentences, those rules start a new paragraph at nearly every
 * breath between sentences: a one-person lecture came back as dozens of two-line blocks. That is
 * the offline pipeline's constraint leaking into a pipeline that never had the problem it solved.
 *
 * This engine takes the cloud's sentences ([Utterance]s) and decides like an editor:
 * - a speaker change always starts a new paragraph, so "Yes." from someone else is never absorbed;
 * - a sentence that isn't finished (no terminal punctuation, or a trailing "and"/"because") is
 *   never cut off from what follows, unless the silence is very long;
 * - a paragraph closes at a pause that is long **for this speaker** (judged against their own
 *   pauses between sentences), once it has reached a readable size;
 * - a long silence closes it whatever its size; character and time ceilings close it at the next
 *   sentence end.
 *
 * It never adds, removes or reorders a word: a paragraph's text is its sentences joined with a
 * space, and its words are their words.
 */
class ReadableParagraphEngine(
    private val policyFor: (RecordingType) -> ReadableParagraphPolicy = ReadableParagraphPolicy::forType
) : TranscriptStructureEngine {

    override fun structure(
        segments: List<TranscriptSegment>,
        recordingType: RecordingType,
        singleSpeakerMode: Boolean
    ): List<TranscriptSegment> {
        if (segments.isEmpty()) return segments
        val sorted = segments.sortedBy { it.startMs }
        val policy = policyFor(recordingType)
        val notablePause = notablePauseBySpeaker(sorted, singleSpeakerMode)

        val out = mutableListOf<TranscriptSegment>()
        var group = mutableListOf(sorted.first())
        for (next in sorted.drop(1)) {
            if (continues(group, next, policy, singleSpeakerMode, notablePause)) group += next
            else { out += merge(group); group = mutableListOf(next) }
        }
        out += merge(group)
        return out
    }

    private fun continues(
        group: List<TranscriptSegment>,
        next: TranscriptSegment,
        policy: ReadableParagraphPolicy,
        singleSpeakerMode: Boolean,
        notablePause: Map<String?, Long>
    ): Boolean {
        val last = group.last()
        if (last.isUserEdited || next.isUserEdited) return false
        if (!singleSpeakerMode && last.speakerId != next.speakerId) return false

        val gap = (next.startMs - last.endMs).coerceAtLeast(0)
        val chars = group.sumOf { it.text.length + 1 }
        val duration = last.endMs - group.first().startMs
        val open = !UtteranceBuilder.endsSentence(last.text) || UtteranceBuilder.endsWithContinuationCue(last.text)

        // An unfinished sentence stays with its continuation, unless the silence is very long.
        if (open) return gap < policy.topicGapMs * 2 && chars + next.text.length <= policy.maxChars * 2
        if (gap >= policy.topicGapMs) return false
        if (chars + next.text.length > policy.maxChars) return false
        if (duration >= policy.maxDurationMs) return false
        if (chars < policy.minChars) return true

        val pauseKey = if (singleSpeakerMode) null else last.speakerId
        val notable = notablePause[pauseKey] ?: DEFAULT_NOTABLE_PAUSE_MS
        val longPause = gap >= notable
        // Past the target, the next pause of ordinary length is a good place to break; before it, only a notable one.
        return if (chars >= policy.targetChars) gap < (notable / 2).coerceAtLeast(MIN_BREAK_PAUSE_MS) else !longPause
    }

    /**
     * What counts as a notable pause for each speaker: well above their own typical pause between
     * sentences. A slow, deliberate preacher pauses longer everywhere, so a fixed threshold would
     * break their every sentence; a fast talker's real shift can be a short pause.
     */
    internal fun notablePauseBySpeaker(sorted: List<TranscriptSegment>, singleSpeakerMode: Boolean): Map<String?, Long> {
        val gaps = mutableMapOf<String?, MutableList<Long>>()
        for (i in 1 until sorted.size) {
            val a = sorted[i - 1]; val b = sorted[i]
            if (!singleSpeakerMode && a.speakerId != b.speakerId) continue
            if (!UtteranceBuilder.endsSentence(a.text)) continue
            val key = if (singleSpeakerMode) null else a.speakerId
            gaps.getOrPut(key) { mutableListOf() } += (b.startMs - a.endMs).coerceAtLeast(0)
        }
        return gaps.mapValues { (_, g) ->
            if (g.size < MIN_GAPS_FOR_RHYTHM) DEFAULT_NOTABLE_PAUSE_MS
            else {
                val sortedGaps = g.sorted()
                val median = sortedGaps[sortedGaps.size / 2]
                val p75 = sortedGaps[(sortedGaps.size * 3) / 4]
                maxOf(MIN_NOTABLE_PAUSE_MS, (median * 2.2).toLong(), p75 + 250).coerceAtMost(MAX_NOTABLE_PAUSE_MS)
            }
        }
    }

    private fun merge(group: List<TranscriptSegment>): TranscriptSegment {
        val first = group.first()
        val ids = group.flatMap { it.sourceSegmentIds.ifEmpty { listOf(it.id) } }
        if (group.size == 1) return if (first.sourceSegmentIds.isNotEmpty()) first else first.copy(sourceSegmentIds = ids)
        return first.copy(
            id = UUID.randomUUID().toString(),
            endMs = group.last().endMs,
            text = group.joinToString(" ") { it.text.trim() }.trim(),
            confidence = group.map { it.confidence }.takeIf { c -> c.all { it != null } }?.let { c -> c.filterNotNull().average().toFloat() },
            isUserEdited = false,
            cleanedText = null,
            sourceSegmentIds = ids,
            words = group.flatMap { it.words }
        )
    }

    private companion object {
        const val DEFAULT_NOTABLE_PAUSE_MS = 1_800L
        const val MIN_NOTABLE_PAUSE_MS = 1_100L
        const val MAX_NOTABLE_PAUSE_MS = 4_000L
        const val MIN_BREAK_PAUSE_MS = 500L
        const val MIN_GAPS_FOR_RHYTHM = 4
    }
}
