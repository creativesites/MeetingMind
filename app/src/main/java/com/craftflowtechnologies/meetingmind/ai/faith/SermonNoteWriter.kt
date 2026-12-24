package com.craftflowtechnologies.meetingmind.ai.faith

import com.craftflowtechnologies.meetingmind.ai.notes.NotePolishEngine
import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.MeetingSummary
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.ScriptureOrigin
import com.craftflowtechnologies.meetingmind.core.model.ScriptureRef
import com.craftflowtechnologies.meetingmind.core.model.Speaker
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptBlocks
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.scripture.DetectedScripture
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureDetector
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference

/** The generated part of a sermon note: its blocks, and the scripture references they show. */
data class GeneratedSections(
    val blocks: List<NoteBlock>,
    val refs: List<ScriptureRef>,
    val keys: Set<String>,
    /** Sections that go at the very end of the note instead of straight after the recording. */
    val endKeys: Set<String> = emptySet()
)

/**
 * Turns a sermon's extraction and the scripture heard in it into note sections (docs/PLAN_V1.md §5).
 *
 * Pure: it builds blocks and references and writes nothing, so the whole layout is unit-tested.
 * Every generated block carries the transcript segments it came from, and every scripture block a
 * moment in the audio, so the note is evidence you can tap, not a summary you have to trust.
 */
object SermonNoteBuilder {

    const val KEY_ALL_SCRIPTURE = "scripture_refs"

    /** The section that says why the sermon notes are missing. Replaced on every run, so a retry clears it. */
    const val KEY_STATUS = "sermon_status"

    /** The transcript at the end of the note: heading and paragraphs, replaced on every run. */
    const val KEY_TRANSCRIPT = "sermon_transcript"

    /** AI-polished Markdown blocks when [com.craftflowtechnologies.meetingmind.core.model.NotePolishMode.DEEP] is active. */
    const val KEY_POLISHED = NotePolishEngine.KEY_POLISHED

    /**
     * The one plain line shown at the top of a sermon note whose AI notes could not be written.
     * [reason] is a short, user-facing cause, e.g. "no AI model is available on this phone".
     */
    fun unavailableMessage(reason: String): String =
        "Sermon notes couldn't be generated ($reason). The transcript and scripture are below. " +
            "Use Retry sermon notes in the recording menu to try again."

    fun build(
        noteId: String,
        meetingId: String,
        segments: List<TranscriptSegment>,
        extraction: SermonExtraction?,
        detections: List<DetectedScripture>,
        now: Long = System.currentTimeMillis(),
        /** Why there is no extraction, when the sermon notes could not be written. Null when they were. */
        unavailableReason: String? = null,
        /** What was spoken (worship already left out), for the transcript section; empty writes none. */
        spoken: List<TranscriptSegment> = emptyList(),
        speakers: List<Speaker> = emptyList(),
        /** Fallback intelligence summary when [extraction] is unavailable or empty. */
        summary: MeetingSummary? = null,
        /** Optional AI-polished Markdown blocks (from [NotePolishEngine] in DEEP mode). */
        polishedBlocks: List<NoteBlock> = emptyList()
    ): GeneratedSections {
        val bySegment = segments.associateBy { it.id }
        val blocks = mutableListOf<NoteBlock>()
        val refs = mutableListOf<ScriptureRef>()
        val titles = Workflows.template(com.craftflowtechnologies.meetingmind.core.model.RecordingType.SERMON).sections.associate { it.key to it.title }

        val hasExtraction = extraction != null && !extraction.isEmpty
        // Not AI output, so no AI attribution: the line is about the recording, not written by a model.
        // Suppressed when a deep AI polish pass succeeded so the user isn't shown a failure banner on a polished note.
        if (polishedBlocks.isEmpty()) {
            unavailableReason?.let { reason ->
                blocks += NoteBlock(NoteRepository.newId("block"), noteId, 0, NoteBlockType.PARAGRAPH, RichText.plain(unavailableMessage(reason)),
                    source = BlockSource.TRANSCRIPT, sectionKey = KEY_STATUS)
            }
        }

        fun heading(key: String, title: String = titles[key] ?: key) {
            blocks += NoteBlock(NoteRepository.newId("block"), noteId, 0, NoteBlockType.HEADING_2, RichText.plain(title), source = BlockSource.AI, sectionKey = key)
        }

        fun text(key: String, type: NoteBlockType, item: CitedText, extraPayload: Map<String, String> = emptyMap()) {
            val payload = buildMap {
                putAll(extraPayload)
                startOf(item.segmentIds, bySegment)?.let {
                    put(NoteBlock.PAYLOAD_MEETING_ID, meetingId)
                    put(NoteBlock.PAYLOAD_START_MS, it.toString())
                }
            }
            blocks += NoteBlock(
                NoteRepository.newId("block"), noteId, 0, type, RichText.plain(item.text),
                payload = payload,
                source = BlockSource.AI, sourceSegmentIds = item.segmentIds, sectionKey = key
            )
        }

        fun scripture(key: String, ref: ScriptureReference, origin: ScriptureOrigin, segmentId: String?, startMs: Long?, source: BlockSource) {
            val blockId = NoteRepository.newId("block")
            val refId = NoteRepository.newId("scripture")
            blocks += NoteBlock(
                blockId, noteId, 0, NoteBlockType.SCRIPTURE, RichText.plain(ref.display()),
                payload = buildMap {
                    put(NoteBlock.PAYLOAD_SCRIPTURE_REF_ID, refId)
                    put("reference", ref.display())
                    put(NoteBlock.PAYLOAD_MEETING_ID, meetingId)
                    startMs?.let { put(NoteBlock.PAYLOAD_START_MS, it.toString()) }
                },
                source = source, sourceSegmentIds = listOfNotNull(segmentId), sectionKey = key
            )
            refs += ScriptureRef(refId, noteId, blockId, ref.usfm, ref.chapter, ref.verseStart, ref.verseEnd, null, origin, meetingId, segmentId, startMs, now)
        }

        val mentions = ScriptureDetector.mentions(detections)

        // Scripture the sermon was built on: the model's picks (re-checked by the parser), or — with
        // no model — the passages mentioned most, which is what a listener would call the text.
        val main = extraction?.mainScripture.orEmpty()
        if (main.isNotEmpty()) {
            heading("main_scripture")
            main.forEach { c ->
                val heard = mentions.firstOrNull { it.reference == c.reference }?.first
                scripture("main_scripture", c.reference, ScriptureOrigin.AI, heard?.segmentId ?: c.segmentIds.firstOrNull(),
                    heard?.startMs ?: startOf(c.segmentIds, bySegment), BlockSource.AI)
            }
        } else if (mentions.isNotEmpty()) {
            heading("main_scripture")
            mentions.sortedByDescending { it.occurrences.size }.take(3).sortedBy { it.first.startMs }.forEach { m ->
                scripture("main_scripture", m.reference, ScriptureOrigin.DETECTED, m.first.segmentId, m.first.startMs, BlockSource.SCRIPTURE)
            }
        }

        if (polishedBlocks.isEmpty()) {
            extraction?.keyMessage?.let {
                heading("key_message")
                text(
                    "key_message", NoteBlockType.CALLOUT, it,
                    mapOf(NoteBlock.PAYLOAD_CALLOUT_KIND to "KEY_TAKEAWAY", NoteBlock.PAYLOAD_CALLOUT_TITLE to "Main message")
                )
            }
            extraction?.keyPoints?.takeIf { it.isNotEmpty() }?.let { points ->
                heading("key_points", extraction.shape.pointsHeading)
                points.forEach { p -> text("key_points", NoteBlockType.NUMBERED, p.label?.let { p.copy(text = "$it: ${p.text}") } ?: p) }
            }
        }
        extraction?.quotes?.takeIf { it.isNotEmpty() }?.let { quotes ->
            heading("quotes")
            quotes.forEach { q ->
                val seg = q.segmentIds.firstOrNull()?.let { bySegment[it] }
                blocks += NoteBlock(
                    NoteRepository.newId("block"), noteId, 0, NoteBlockType.TRANSCRIPT_EXCERPT, RichText.plain(q.text),
                    payload = buildMap {
                        put(NoteBlock.PAYLOAD_MEETING_ID, meetingId)
                        seg?.let { put(NoteBlock.PAYLOAD_START_MS, it.startMs.toString()) }
                        seg?.speakerName?.let { put(NoteBlock.PAYLOAD_SPEAKER, it) }
                    },
                    source = BlockSource.TRANSCRIPT, sourceSegmentIds = q.segmentIds, sectionKey = "quotes"
                )
                // The quote stays as spoken; its English sits under it, marked as the app's translation.
                q.english?.let { english ->
                    blocks += NoteBlock(NoteRepository.newId("block"), noteId, 0, NoteBlockType.PARAGRAPH, RichText.plain("In English: $english"),
                        source = BlockSource.AI, sourceSegmentIds = q.segmentIds, sectionKey = "quotes")
                }
            }
        }
        if (polishedBlocks.isEmpty()) {
            extraction?.application?.let {
                heading("application")
                text(
                    "application", NoteBlockType.CALLOUT, it,
                    mapOf(NoteBlock.PAYLOAD_CALLOUT_KIND to "APPLICATION", NoteBlock.PAYLOAD_CALLOUT_TITLE to "Application")
                )
            }
        }
        extraction?.prayerPoints?.takeIf { it.isNotEmpty() }?.let { list ->
            heading("prayer_points"); list.forEach { text("prayer_points", NoteBlockType.BULLET, it) }
        }
        extraction?.reflectionQuestions?.takeIf { it.isNotEmpty() }?.let { list ->
            heading("reflection_questions"); list.forEach { text("reflection_questions", NoteBlockType.BULLET, it) }
        }

        // If SermonExtraction wasn't available, fall back to summary or polished blocks so the
        // user still opens a structured, useful sermon note instead of an empty shell.
        if (!hasExtraction) {
            if (polishedBlocks.isNotEmpty()) {
                blocks += polishedBlocks.map { it.copy(noteId = noteId, sectionKey = KEY_POLISHED) }
            } else if (summary != null) {
                if (summary.summary.isNotBlank()) {
                    heading("key_message")
                    blocks += NoteBlock(
                        NoteRepository.newId("block"), noteId, 0, NoteBlockType.CALLOUT,
                        RichText.plain(summary.summary.trim()),
                        payload = mapOf(
                            NoteBlock.PAYLOAD_MEETING_ID to meetingId,
                            NoteBlock.PAYLOAD_CALLOUT_KIND to "KEY_TAKEAWAY",
                            NoteBlock.PAYLOAD_CALLOUT_TITLE to "Main message"
                        ),
                        source = BlockSource.AI, sectionKey = "key_message"
                    )
                }
                if (summary.topics.isNotEmpty()) {
                    heading("key_points")
                    summary.topics.filter { it.isNotBlank() }.forEach { topic ->
                        blocks += NoteBlock(
                            NoteRepository.newId("block"), noteId, 0, NoteBlockType.NUMBERED,
                            RichText.plain(topic.trim()),
                            payload = mapOf(NoteBlock.PAYLOAD_MEETING_ID to meetingId),
                            source = BlockSource.AI, sectionKey = "key_points"
                        )
                    }
                }
                if (summary.questions.isNotEmpty()) {
                    heading("reflection_questions")
                    summary.questions.filter { it.text.isNotBlank() }.forEach { q ->
                        blocks += NoteBlock(
                            NoteRepository.newId("block"), noteId, 0, NoteBlockType.BULLET,
                            RichText.plain(q.text.trim()),
                            payload = mapOf(NoteBlock.PAYLOAD_MEETING_ID to meetingId),
                            source = BlockSource.AI, sectionKey = "reflection_questions"
                        )
                    }
                }
            }
        } else if (polishedBlocks.isNotEmpty()) {
            // In DEEP polish mode, polishedBlocks replaces the redundant key_message/key_points/application
            // blocks with a richer formatted outline while preserving grounded scripture, quotes, and prayers.
            blocks += polishedBlocks.map { it.copy(noteId = noteId, sectionKey = KEY_POLISHED) }
        }

        // Every passage mentioned, in the order it came up — the sermon's reading list.
        if (mentions.isNotEmpty()) {
            heading(KEY_ALL_SCRIPTURE, "Scripture references")
            mentions.forEach { m ->
                scripture(KEY_ALL_SCRIPTURE, m.reference, ScriptureOrigin.DETECTED, m.first.segmentId, m.first.startMs, BlockSource.SCRIPTURE)
            }
        }

        // The whole sermon, as readable paragraphs by speaker, at the end of the note. Always written when
        // there is speech, so a note without AI notes still has its transcript.
        val transcript = TranscriptBlocks.build(noteId, meetingId, spoken, speakers, sectionKey = KEY_TRANSCRIPT)
        if (transcript.isNotEmpty()) {
            blocks += NoteBlock(NoteRepository.newId("block"), noteId, 0, NoteBlockType.DIVIDER, source = BlockSource.TRANSCRIPT, sectionKey = KEY_TRANSCRIPT)
            heading(KEY_TRANSCRIPT, "Transcript")
            blocks += transcript
        }

        val keys = Workflows.template(com.craftflowtechnologies.meetingmind.core.model.RecordingType.SERMON).sections
            .filter { it.source == com.craftflowtechnologies.meetingmind.core.model.SectionSource.AI }.map { it.key }.toSet() + KEY_ALL_SCRIPTURE + KEY_STATUS + KEY_TRANSCRIPT + KEY_POLISHED
        return GeneratedSections(blocks, refs, keys, endKeys = setOf(KEY_TRANSCRIPT))
    }

    private fun startOf(ids: List<String>, bySegment: Map<String, TranscriptSegment>): Long? =
        ids.mapNotNull { bySegment[it]?.startMs }.minOrNull()
}
