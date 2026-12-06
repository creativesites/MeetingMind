package com.craftflowtechnologies.meetingmind.ai.llm

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.core.common.FillerWordCleaner
import com.craftflowtechnologies.meetingmind.core.model.ChatMessage
import com.craftflowtechnologies.meetingmind.core.model.IntelligenceProfile
import com.craftflowtechnologies.meetingmind.core.model.MeetingSummary
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Transcript
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import com.craftflowtechnologies.meetingmind.core.work.SignalPrompts
import com.craftflowtechnologies.meetingmind.core.work.signalKinds
import java.util.UUID

/**
 * Real structured Meeting Intelligence, built on top of a [LanguageModel] — never a generic
 * chatbot. Every extraction call instructs the model to only report what the transcript excerpt
 * it was shown actually supports, to classify decisions vs. suggestions vs. discussion vs.
 * possibility rather than collapsing that distinction, and to return empty arrays rather than pad
 * with invented content. See docs/AI_ARCHITECTURE.md "No-Hallucination Requirement" for the exact
 * failure modes this is designed to avoid.
 *
 * Long transcripts are split by [TranscriptChunker] into pieces sized to the real installed
 * model's context length (never an arbitrary constant), extracted independently per chunk, then
 * combined with one final synthesis call for the title/summary/key points.
 */
class RealMeetingIntelligenceEngine(
    private val languageModel: LanguageModel,
    private val contextLengthTokens: Int
) : MeetingIntelligenceEngine {

    override suspend fun processMeeting(
        transcript: Transcript,
        meetingTitle: String,
        recordingType: RecordingType,
        customContext: String?
    ): AiResult<MeetingSummary> {
        if (transcript.segments.isEmpty()) {
            return AiResult.Failed("No transcript is available to analyze.")
        }
        val chunks = TranscriptChunker.chunk(transcript.segments, contextLengthTokens)
        val speakerNameToId = transcript.segments
            .mapNotNull { seg -> seg.speakerName?.let { it.lowercase() to (seg.speakerId ?: return@mapNotNull null) } }
            .toMap()

        // The user's own focus guidance for CUSTOM always takes precedence over the generic
        // per-type guidance when both could apply; the grounding rules in buildExtractionPrompt
        // are never affected by either.
        val focusGuidance = if (recordingType == RecordingType.CUSTOM && !customContext.isNullOrBlank()) {
            "The user described what to focus on: \"${customContext.trim()}\". Use this to decide what matters most, but it never overrides the grounding rule above — still only extract what the transcript actually supports."
        } else {
            recordingType.focusGuidance()
        }

        // What kind of output actually makes sense for this recording — MeetingMind is not a
        // meeting-only tool, so a Lecture or Idea is never asked for decisions/action items in
        // the first place, rather than asked and told (unreliably, via prose alone) to leave
        // them empty. See IntelligenceProfile's doc for why this exists.
        val profile = recordingType.intelligenceProfile()

        val decisions = mutableListOf<com.craftflowtechnologies.meetingmind.core.model.Decision>()
        val actionItems = mutableListOf<com.craftflowtechnologies.meetingmind.core.model.ActionItem>()
        val questions = mutableListOf<com.craftflowtechnologies.meetingmind.core.model.Question>()
        val followUps = mutableListOf<com.craftflowtechnologies.meetingmind.core.model.FollowUp>()
        val signals = mutableListOf<com.craftflowtechnologies.meetingmind.core.model.Signal>()
        val signalKinds = recordingType.signalKinds().map { it.name }.toSet()
        val chunkSummaries = mutableListOf<String>()
        var anyChunkSucceeded = false

        // A chunk too long for the model's real tokenizer (the chunker can only estimate) is split
        // in half and tried again once, so one oversized section no longer drops out of the notes.
        suspend fun extract(segments: List<TranscriptSegment>, depth: Int) {
            // Short line labels instead of segment ids: they cost a few tokens, and a small model
            // copies "L12" back reliably where it garbles a long id.
            val labelToId = segments.mapIndexed { i, seg -> "L${i + 1}" to seg.id }.toMap()
            val validSegmentIds = labelToId.keys + segments.map { it.id }
            val prompt = buildExtractionPrompt(segments, focusGuidance, profile, recordingType, transcript.language)
            val result = languageModel.generate(prompt, maxOutputTokens = EXTRACTION_OUTPUT_TOKENS)
            val rawText = (result as? AiResult.Success)?.value
            if (rawText == null) {
                val tooLong = (result as? AiResult.Failed)?.cause is PromptTooLongException
                if (tooLong && depth < MAX_SPLIT_DEPTH && segments.size >= 2) {
                    extract(segments.subList(0, segments.size / 2), depth + 1)
                    extract(segments.subList(segments.size / 2, segments.size), depth + 1)
                }
                return
            }
            anyChunkSucceeded = true
            val rawExtraction = MeetingIntelligenceJsonParser
                .parseExtraction(rawText, transcript.meetingId, validSegmentIds, speakerNameToId)
                .withSegmentIds(labelToId)
            // Defense in depth: the prompt above never asks for a disabled category, but a model
            // that ignores instructions must never be trusted to have actually left it out —
            // dropped here rather than assumed, the same discipline already applied to
            // hallucinated source-segment-id citations.
            val extraction = rawExtraction.copy(
                decisions = if (profile.extractDecisions) rawExtraction.decisions else emptyList(),
                actionItems = if (profile.extractActionItems) rawExtraction.actionItems else emptyList(),
                questions = if (profile.extractQuestions) rawExtraction.questions else emptyList(),
                followUps = if (profile.extractFollowUps) rawExtraction.followUps else emptyList()
            )
            decisions += extraction.decisions
            actionItems += extraction.actionItems
            questions += extraction.questions
            followUps += extraction.followUps
            // Only the kinds this recording type looks for; a model that offers others is not trusted with them.
            signals += extraction.signals.filter { it.kind in signalKinds }
            if (extraction.briefSummary.isNotBlank()) {
                chunkSummaries += extraction.briefSummary
            } else {
                // The model answered but its JSON didn't parse (a very common failure mode for
                // small on-device models faced with a nested schema). Its prose is still real,
                // transcript-grounded output — salvaging it as this chunk's summary is strictly
                // better than discarding a real answer and reporting nothing.
                MeetingIntelligenceJsonParser.salvagePlainSummary(rawText)
                    ?.let { chunkSummaries += it }
            }
        }

        for (chunk in chunks) extract(chunk.segments, depth = 0)

        if (!anyChunkSucceeded) {
            return AiResult.Failed("Local meeting intelligence could not analyze this transcript (the local language model produced no usable output).")
        }

        // Synthesis is shown the REAL transcript, not just the extracted items. Deriving the
        // summary purely from extraction output was the single biggest quality bug in this
        // engine: a short or casual recording legitimately contains no decisions and no action
        // items, so the evidence block came back empty and the model — having never been shown
        // what was actually said — could only produce "nothing specific was discussed" about a
        // recording with perfectly good content in it.
        val synthesisPrompt = buildSynthesisPrompt(transcript.segments, chunkSummaries, decisions, actionItems, focusGuidance, profile, transcript.language)
        val synthesis = when (val result = languageModel.generate(synthesisPrompt, maxOutputTokens = SYNTHESIS_OUTPUT_TOKENS)) {
            is AiResult.Success -> MeetingIntelligenceJsonParser.parseSynthesis(result.value, meetingTitle)
            else -> SynthesisResult(meetingTitle, "", emptyList())
        }

        // If synthesis itself failed or returned an empty summary, the per-chunk summaries are
        // still real model output grounded in the transcript — use them rather than showing the
        // user an empty summary for a recording that was analyzed successfully.
        val summaryText = synthesis.summary.ifBlank { chunkSummaries.joinToString(" ").trim() }

        return AiResult.Success(
            MeetingSummary(
                title = synthesis.title,
                summary = summaryText,
                topics = synthesis.keyPoints,
                decisions = decisions,
                actionItems = actionItems,
                questions = questions,
                followUps = followUps,
                signals = signals
            )
        )
    }

    /**
     * One short title-only pass, not a second synthesis. A first answer that does not survive
     * [RecordingTitles.parseTitleCandidate] gets exactly one stricter retry; after that the caller
     * falls back to content (see [RecordingTitles]) rather than asking the model again.
     */
    override suspend fun suggestTitle(
        transcript: Transcript,
        recordingType: RecordingType
    ): AiResult<String> {
        if (transcript.segments.isEmpty()) return AiResult.Failed("No transcript is available to title.")
        val first = languageModel.generate(
            RecordingTitles.titlePrompt(transcript, recordingType),
            maxOutputTokens = TITLE_OUTPUT_TOKENS
        )
        val firstTitle = (first as? AiResult.Success)?.value?.let(RecordingTitles::parseTitleCandidate)
        if (firstTitle != null) return AiResult.Success(firstTitle)

        val retry = languageModel.generate(
            RecordingTitles.titlePrompt(transcript, recordingType, strict = true),
            maxOutputTokens = TITLE_OUTPUT_TOKENS
        )
        val retryTitle = (retry as? AiResult.Success)?.value?.let(RecordingTitles::parseTitleCandidate)
        if (retryTitle != null) return AiResult.Success(retryTitle)
        return AiResult.Failed(
            retry.describeFailure() ?: first.describeFailure() ?: "The model did not return a usable title."
        )
    }

    override suspend fun askMeeting(
        question: String,
        transcript: Transcript,
        relevantSegments: List<TranscriptSegment>,
        personalization: com.craftflowtechnologies.meetingmind.core.model.AskPersonalizationContext
    ): AiResult<ChatMessage> {
        val candidateSegments = relevantSegments.ifEmpty { transcript.segments }
        if (candidateSegments.isEmpty()) {
            return AiResult.Failed("No transcript is available to answer from.")
        }
        // Ask Meeting is grounded only in whatever fits one chunk of the real model's context
        // budget. For a long meeting with no pre-filtered relevantSegments this can miss content
        // outside that first chunk — see docs/AI_ARCHITECTURE.md "Known Limitations".
        val chunk = TranscriptChunker.chunk(candidateSegments, contextLengthTokens).firstOrNull()
            ?: return AiResult.Failed("Transcript is too short to analyze.")
        val prompt = buildAskPrompt(question, chunk.segments, personalization)
        return when (val result = languageModel.generate(prompt, maxOutputTokens = ASK_OUTPUT_TOKENS)) {
            is AiResult.Success -> {
                val answer = result.value.trim()
                // Real citations only — a [MM:SS] marker in the raw answer that doesn't match any
                // segment actually offered to the model (a hallucinated timestamp, or one copied
                // wrong) is dropped rather than shown as if it resolved (§3.5 item 29). This is
                // also the honest count behind the "read N of M segments" footprint line: N is how
                // many of *this chunk's* segments were actually cited, not the whole chunk size.
                val cited = parseCitedTimestamps(answer, chunk.segments)
                AiResult.Success(
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        meetingId = transcript.meetingId,
                        isUser = false,
                        content = answer,
                        sourceTimestamps = cited.map { it.startMs },
                        sourceQuotes = cited.map { it.text }.take(MAX_SOURCE_QUOTES),
                        readSegmentCount = chunk.segments.size
                    )
                )
            }
            else -> AiResult.Failed(result.describeFailure() ?: "Ask Meeting is unavailable.")
        }
    }

    /**
     * The extraction schema is built to match [profile] — a Lecture or Idea is never asked for
     * "decisions"/"actionItems" in the first place, rather than asked for them and relied on to
     * leave the arrays empty via prose instruction alone (a small model following a schema it was
     * actually given is far more reliable than one asked to selectively ignore part of it). See
     * [MeetingIntelligenceGroundingTest] for the parsing side of this contract.
     */
    private fun buildExtractionPrompt(
        segments: List<TranscriptSegment>,
        focusGuidance: String,
        profile: IntelligenceProfile,
        recordingType: RecordingType = RecordingType.GENERAL,
        language: String = "en"
    ): String {
        val transcriptText = renderSegments(segments, includeIds = true)
        val focusLine = if (focusGuidance.isNotBlank()) "\n            $focusGuidance\n" else ""
        val codeSwitchingGuidance = if (com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.isAfricanLanguage(language)) {
            "\n            Language & code-switching note: Conversational speech in Zambia, Zimbabwe, and the region routinely code-switches with English loanwords for technical, business, and modern terms. Preserve English loanwords cleanly as spoken (e.g. 'meeting', 'budget', 'deadline', 'system') rather than forcing archaic translations.\n"
        } else ""

        val schemaFields = mutableListOf("\"briefSummary\":string")
        if (profile.extractDecisions) schemaFields += "\"decisions\":[{\"text\":string,\"type\":\"DECISION\"|\"SUGGESTION\"|\"DISCUSSION\"|\"POSSIBILITY\",\"sourceSegmentIds\":[string]}]"
        if (profile.extractActionItems) schemaFields += "\"actionItems\":[{\"task\":string,\"assigneeName\":string|null,\"deadline\":string|null,\"sourceSegmentIds\":[string]}]"
        if (profile.extractQuestions) schemaFields += "\"questions\":[{\"question\":string,\"askedBy\":string|null,\"sourceSegmentIds\":[string]}]"
        if (profile.extractFollowUps) schemaFields += "\"followUps\":[{\"description\":string,\"owner\":string|null,\"deadline\":string|null,\"sourceSegmentIds\":[string]}]"
        val signalGuidance = SignalPrompts.section(recordingType)
        if (signalGuidance.isNotEmpty()) schemaFields += SignalPrompts.FIELD
        val schema = "{${schemaFields.joinToString(",")}}"

        val listCategories = listOfNotNull(
            "decisions".takeIf { profile.extractDecisions },
            "action items".takeIf { profile.extractActionItems },
            "questions".takeIf { profile.extractQuestions },
            "follow-ups".takeIf { profile.extractFollowUps }
        )
        val listsGuidance = if (listCategories.isNotEmpty()) {
            "\n            The ${listCategories.joinToString(", ")} list(s) above may legitimately be empty — many recordings have none, and an empty array is the correct, honest answer there. Never invent an item to fill a list.\n"
        } else ""

        val decisionGuidance = if (profile.extractDecisions) {
            """

            Classify every candidate decision carefully:
            - DECISION: the group explicitly agreed on or finalized something.
            - SUGGESTION: something proposed but not confirmed as final.
            - DISCUSSION: a topic discussed without resolution.
            - POSSIBILITY: a tentative idea, guess, or "maybe"/"probably" statement.
            A statement like "I think we should launch around the 15th" is a POSSIBILITY, never a DECISION.
            """.trimIndent()
        } else ""

        val sourceIdGuidance = if (schemaFields.size > 1) {
            "\n            For every item, list the transcript line ids it came from in \"sourceSegmentIds\", copied exactly from the [L…] line markers below (for example \"L3\") — never invent one.\n"
        } else ""

        return """
            You are analyzing a real transcript excerpt. Extract ONLY information explicitly supported by the transcript below. Never invent names, dates, deadlines, decisions, or commitments that are not actually stated.
            $focusLine$codeSwitchingGuidance
            "briefSummary" is REQUIRED and must always be filled in: 2-3 plain sentences saying what this excerpt is actually about, in the speaker's own subject matter. Write it even when nothing was decided and nothing was assigned — a personal note, a passing idea, or a casual chat still has real content to describe. Never write that nothing was discussed.
            $listsGuidance$decisionGuidance$sourceIdGuidance$signalGuidance
            Respond with ONLY a single JSON object, no markdown, no commentary, matching exactly this shape:
            $schema

            Transcript excerpt:
            $transcriptText
        """.trimIndent()
    }

    /**
     * Renders transcript segments into prompt text. Prefers each segment's own
     * [TranscriptSegment.cleanedText] — the cached, already-validated output of
     * [com.craftflowtechnologies.meetingmind.ai.pipeline.TranscriptCleanupEngine] — over recomputing a live filler-word pass
     * here; falling back to a live [FillerWordCleaner.clean] pass only for a segment that has no
     * cached cleanup yet (older data processed before this stage existed, or a candidate
     * [com.craftflowtechnologies.meetingmind.ai.pipeline.TranscriptQualityValidator] rejected). Either way, hesitation noise
     * is always stripped before it reaches the prompt regardless of the user's display preference:
     * it costs prompt tokens a small context window cannot spare and measurably degrades a small
     * model's ability to follow the surrounding instructions. This never touches stored text.
     */
    private fun renderSegments(segments: List<TranscriptSegment>, includeIds: Boolean): String =
        segments.withIndex().joinToString("\n") { (i, seg) ->
            val speaker = seg.speakerName ?: "Unknown speaker"
            val text = seg.cleanedText ?: FillerWordCleaner.clean(seg.text)
            if (includeIds) "[L${i + 1}] $speaker: $text" else "$speaker: $text"
        }

    private fun buildSynthesisPrompt(
        allSegments: List<TranscriptSegment>,
        chunkSummaries: List<String>,
        decisions: List<com.craftflowtechnologies.meetingmind.core.model.Decision>,
        actionItems: List<com.craftflowtechnologies.meetingmind.core.model.ActionItem>,
        focusGuidance: String,
        profile: IntelligenceProfile,
        language: String = "en"
    ): String {
        val evidence = buildString {
            if (chunkSummaries.isNotEmpty()) {
                appendLine("Section summaries:")
                chunkSummaries.forEachIndexed { i, s -> appendLine("${i + 1}. $s") }
            }
            if (decisions.isNotEmpty()) {
                appendLine("Decisions/suggestions found:")
                decisions.forEach { appendLine("- [${it.type}] ${it.text}") }
            }
            if (actionItems.isNotEmpty()) {
                appendLine("Action items found:")
                actionItems.forEach { item -> appendLine("- ${item.task}" + (item.assigneeName?.let { " (assignee: $it)" } ?: "")) }
            }
            if (isEmpty()) appendLine("(Summarize from the transcript below.)")
        }
        val transcriptExcerpt = renderTranscriptWithinBudget(allSegments, evidence.length)
        val focusLine = if (focusGuidance.isNotBlank()) "\n            $focusGuidance\n" else ""
        val loanwordGuidance = if (com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.isAfricanLanguage(language)) {
            "\n            Preserve English loanwords cleanly where appropriate for conversational Southern African speech.\n"
        } else ""
        return """
            Write a concise, specific title and summary of the recording below. Use ONLY what the transcript and evidence actually contain — never your own general knowledge, and never invented facts.
            $focusLine$loanwordGuidance
            The summary must describe what was actually said, in its real subject matter. A recording with no decisions and no assigned tasks is still summarizable — a quick note, an idea, or a casual conversation all have real content. Never respond that nothing specific was discussed, and never pad with filler like "the meeting was productive". If the recording is short, a single accurate sentence is the right answer.

            The title must be under 10 words, describe what this recording was actually about, and contain no surrounding quotes. Do not use a generic title like "Team Meeting" or "Meeting Summary" unless nothing more specific is supported — a caller-provided fallback title is used automatically when this isn't possible, so an unhelpful generic title here is worse than a short, honest one.

            "keyPoints" should be the few real ${profile.topicsLabel.lowercase()} actually raised, or an empty array if the recording is too short to have distinct points.

            Respond with ONLY a JSON object, no markdown: {"title":string,"summary":string,"keyPoints":[string]}

            Evidence:
            $evidence
            Transcript:
            $transcriptExcerpt
        """.trimIndent()
    }

    /**
     * Renders as much of the real transcript into the synthesis prompt as the model's actual
     * context window allows, after accounting for the instruction text, the evidence block, and
     * the model's own generated output. Short recordings — by far the most common case, and the
     * ones the old evidence-only prompt failed hardest on — fit whole.
     *
     * When a long transcript doesn't fit, the beginning and end are kept and the middle is
     * elided with an explicit marker, so the model is never misled into thinking it has been
     * shown the complete recording.
     */
    private fun renderTranscriptWithinBudget(segments: List<TranscriptSegment>, evidenceChars: Int): String {
        val availableChars = ((contextLengthTokens - SYNTHESIS_OUTPUT_TOKENS - SYNTHESIS_PROMPT_OVERHEAD_TOKENS)
            .coerceAtLeast(0) * APPROX_CHARS_PER_TOKEN).toInt() - evidenceChars
        if (availableChars < MIN_TRANSCRIPT_EXCERPT_CHARS) return ""

        val full = renderSegments(segments, includeIds = false)
        if (full.length <= availableChars) return full

        val half = (availableChars - ELISION_MARKER.length) / 2
        if (half <= 0) return full.take(availableChars)
        return full.take(half) + ELISION_MARKER + full.takeLast(half)
    }

    private fun buildAskPrompt(question: String, segments: List<TranscriptSegment>, personalization: com.craftflowtechnologies.meetingmind.core.model.AskPersonalizationContext): String {
        val excerpt = renderSegmentsWithTimestamps(segments)
        // Both lines are conditional — an empty personalization context adds nothing to the
        // prompt at all. The vocabulary line lists only what's already judged relevant to this
        // question (see AskPersonalizationContext's own doc), never the whole learned table.
        // Faith recordings stay generic: the name is only added for meetings and other non-faith recordings.
        val nameLine = personalization.userName?.takeIf { it.isNotBlank() && !com.craftflowtechnologies.meetingmind.ai.faith.AskSermon.isFaith(personalization.recordingType) }?.let {
            "\nYou are answering for $it. Address them by name only if it reads naturally — never force it into every sentence.\n"
        } ?: ""
        val vocabularyLine = personalization.relevantVocabulary.takeIf { it.isNotEmpty() }?.let { entries ->
            "\nKnown terminology for this recording (use the corrected form when relevant): " +
                entries.joinToString("; ") { "\"${it.surfaceForm}\" means \"${it.canonicalForm}\"" } + "\n"
        } ?: ""
        return """
            Answer the question below using ONLY the real meeting transcript excerpt provided. If the transcript does not contain the answer, say so plainly instead of guessing.
            $nameLine$vocabularyLine
            Each line below starts with that line's exact timestamp in brackets, like [12:02]. When your answer states something a specific line supports, cite it by writing that exact bracketed timestamp immediately after the claim — copy it exactly as shown, never invent one. Not every sentence needs a citation; only cite where you are drawing on a specific line.

            Transcript excerpt:
            $excerpt

            Question: $question
        """.trimIndent()
    }

    /** Same shape as [renderSegments] but with each line's real [seg.startMs] as a `[MM:SS]`
     * marker the model is instructed to copy back inline — see [buildAskPrompt] and
     * [parseCitedTimestamps]. */
    private fun renderSegmentsWithTimestamps(segments: List<TranscriptSegment>): String =
        segments.joinToString("\n") { seg ->
            val speaker = seg.speakerName ?: "Unknown speaker"
            val text = seg.cleanedText ?: FillerWordCleaner.clean(seg.text)
            "[${com.craftflowtechnologies.meetingmind.core.common.Formatters.formatDurationHms(seg.startMs)}] $speaker: $text"
        }

    /** Parses `[MM:SS]` (or `[H:MM:SS]`) markers out of the model's raw answer and resolves each
     * one to a real segment in [segments] by exact timestamp-string match — per
     * docs/recording-page-implementation.md §3.5 item 29, "Drop any citation that does not resolve
     * to a real segment" rather than trust the model's copy. Returns matches in the order they
     * first appear in the text, deduplicated. */
    private fun parseCitedTimestamps(answer: String, segments: List<TranscriptSegment>): List<TranscriptSegment> {
        val byLabel = segments.associateBy { com.craftflowtechnologies.meetingmind.core.common.Formatters.formatDurationHms(it.startMs) }
        val seen = LinkedHashSet<String>()
        CITATION_REGEX.findAll(answer).forEach { seen.add(it.groupValues[1]) }
        return seen.mapNotNull { byLabel[it] }
    }

    private companion object {
        const val EXTRACTION_OUTPUT_TOKENS = 700
        /** An over-long chunk is halved at most twice (quarters), never smaller. */
        const val MAX_SPLIT_DEPTH = 2
        const val SYNTHESIS_OUTPUT_TOKENS = 500
        /** A title is 3–8 words; this is generous slack, not room for an essay. */
        const val TITLE_OUTPUT_TOKENS = 40
        const val ASK_OUTPUT_TOKENS = 300
        const val MAX_SOURCE_QUOTES = 3
        /** Rough token cost of the synthesis prompt's fixed instruction text. */
        const val SYNTHESIS_PROMPT_OVERHEAD_TOKENS = 400
        /** Same conservative estimate [TranscriptChunker] uses — no tokenizer is reachable
         * outside a loaded engine instance, so both places approximate the same way. */
        const val APPROX_CHARS_PER_TOKEN = 3.5
        /** Below this there isn't enough room for a transcript excerpt to be worth including at
         * all; the evidence block alone is used instead of a misleading few words. */
        const val MIN_TRANSCRIPT_EXCERPT_CHARS = 200
        const val ELISION_MARKER = "\n[...transcript continues...]\n"
        /** Matches `[MM:SS]` or `[H:MM:SS]` — the exact shape [Formatters.formatDurationHms]
         * produces, which is what the ask prompt shows the model and asks it to copy back. */
        val CITATION_REGEX = Regex("\\[(\\d{1,2}:\\d{2}(?::\\d{2})?)\\]")
    }
}

/** Turns the short line labels a model cited back into real segment ids; real ids pass through. */
internal fun ChunkExtraction.withSegmentIds(labelToId: Map<String, String>): ChunkExtraction {
    fun List<String>.real() = map { labelToId[it] ?: it }.distinct()
    return copy(
        decisions = decisions.map { it.copy(sourceSegmentIds = it.sourceSegmentIds.real()) },
        actionItems = actionItems.map { it.copy(sourceSegmentIds = it.sourceSegmentIds.real()) },
        questions = questions.map { it.copy(sourceSegmentIds = it.sourceSegmentIds.real()) },
        followUps = followUps.map { it.copy(sourceSegmentIds = it.sourceSegmentIds.real()) },
        signals = signals.map { it.copy(sourceSegmentIds = it.sourceSegmentIds.real()) }
    )
}
