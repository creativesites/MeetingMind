package com.craftflowtechnologies.meetingmind.ai.cloud

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.ai.routing.AiModelRouter
import com.craftflowtechnologies.meetingmind.ai.routing.AiRoute
import com.craftflowtechnologies.meetingmind.ai.routing.DefaultAiModelRouter
import com.craftflowtechnologies.meetingmind.ai.transcript.AttributionConfidence
import com.craftflowtechnologies.meetingmind.ai.transcript.CanonicalWord
import com.craftflowtechnologies.meetingmind.ai.transcript.TranscriptSource
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.youtube.ParsedYouTubeUrl
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLine
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLive
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLiveFeed
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoment
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeSlices
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeStreamParser
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser
import org.json.JSONObject

/**
 * Structured output returned from Gemini when processing a YouTube URL via `gemini-3.8-flash`.
 */
data class YouTubeExtractionResult(
    val parsedUrl: ParsedYouTubeUrl,
    val videoTitle: String,
    val channelOrSpeaker: String?,
    val detectedRecordingType: RecordingType,
    val summary: String,
    /** Bite-sized, high-retention takeaways with timestamps for fast reading and memory retention. */
    val retentionBytes: List<YouTubeRetentionByte>,
    val words: List<CanonicalWord>,
    val estimatedDurationMs: Long,
    val modelId: String,
    /** What the speaker suggested the listener try. */
    val thingsToTry: List<String> = emptyList(),
    /** True when the video was longer than what could be read (a later part failed). */
    val partial: Boolean = false
)

data class YouTubeRetentionByte(
    val title: String,
    val detail: String,
    val startMs: Long = 0L
)

/**
 * Ingests a public YouTube URL directly through the Gemini API (`gemini-3.8-flash`) using
 * `file_data` (`file_uri` = canonical YouTube URL, `mime_type` = `"video/mp4"`).
 *
 * Extracts:
 * 1. The video's title and primary speaker/channel
 * 2. The best-fit [RecordingType] (`SERMON`, `LECTURE`, `MOTIVATION`, `LIFE_SKILLS`, `BIBLE_STUDY`, `INTERVIEW`, `MEETING`, `RESEARCH`)
 * 3. High-retention "Key Bytes" for fast reading & memory retention
 * 4. A chronological, timestamped transcript converted into [CanonicalWord]s so the entire
 *    MeetingMind pipeline (Sermon notes, Lecture concepts & flashcards, Motivation/Life Skills playbooks,
 *    Ask AI with `[mm:ss]` citations, Read-to-Me with `gemini-3.8-flash-tts`, and Zuri Moments)
 *    works seamlessly.
 */
class GeminiYouTubeEngine(
    private val transport: GeminiTransport,
    private val router: AiModelRouter = DefaultAiModelRouter
) {

    suspend fun extractVideo(
        rawUrlOrPath: String,
        requestedType: RecordingType = RecordingType.GENERAL,
        customContext: String? = null,
        onLive: (YouTubeLive) -> Unit = {}
    ): AiResult<YouTubeExtractionResult> {
        val parsed = YouTubeUrlParser.parse(rawUrlOrPath)
            ?: return AiResult.Failed("Please enter a valid YouTube video link (e.g. youtube.com/watch?v=... or youtu.be/...).")

        if (!transport.refreshConfigured()) {
            val fallbackModel = router.route(AiRoute.GEMINI_INTELLIGENCE).modelId ?: DefaultAiModelRouter.GEMINI_INTELLIGENCE_MODEL
            return AiResult.ModelUnavailable(
                modelId = fallbackModel,
                message = "YouTube video transcription requires Internet mode with Google's AI enabled in Settings."
            )
        }

        val modelId = router.route(AiRoute.GEMINI_INTELLIGENCE).modelId
            ?: DefaultAiModelRouter.GEMINI_INTELLIGENCE_MODEL

        val read = Reading(parsed, requestedType, onLive)
        var slice = YouTubeSlices.Slice(0)
        var partial = false
        while (true) {
            read.part(slice)
            val request = request(parsed, requestedType, customContext, modelId, slice)
            var outcome = read.slice(request, slice, transport)
            // One more try for a dropped connection, only when nothing of this slice arrived.
            if (outcome.failure?.cause is java.io.IOException && outcome.segments == 0) outcome = read.slice(request, slice, transport)
            // Should the service refuse the clip itself, read the video whole, as far as one reply goes.
            if (slice.index == 0 && outcome.segments == 0 && outcome.failure?.message?.contains(REFUSED) == true) {
                outcome = read.slice(request.copy(externalMediaStartSeconds = null, externalMediaEndSeconds = null), slice, transport)
                    .copy(reachedEnd = true)
            }
            if (outcome.segments == 0 && slice.index == 0) {
                return AiResult.Failed(
                    outcome.failure?.message
                        ?: "Gemini could not read this YouTube video. Make sure the video is public and try again."
                )
            }
            if (outcome.failure != null) {
                // A later slice that starts past the end of the video is refused: that is the end, not a loss.
                partial = !outcome.failure.message.contains(REFUSED)
                break
            }
            if (!YouTubeSlices.hasMore(slice, outcome.segments, outcome.reachedEnd, outcome.lastEndSeconds)) break
            slice = YouTubeSlices.Slice(slice.index + 1)
        }
        return read.result(modelId, partial)
            ?: AiResult.Failed("Gemini returned an unreadable response for this YouTube video. Please try again.")
    }

    private fun request(
        parsed: ParsedYouTubeUrl,
        requestedType: RecordingType,
        customContext: String?,
        modelId: String,
        slice: YouTubeSlices.Slice
    ) = GeminiRequest(
        modelId = modelId,
        systemInstruction = SYSTEM_INSTRUCTION,
        prompt = buildPrompt(parsed, requestedType, customContext, slice),
        externalMediaUri = parsed.canonicalWatchUrl,
        externalMediaMimeType = "video/mp4",
        externalMediaStartSeconds = slice.startSeconds,
        externalMediaEndSeconds = slice.endSeconds,
        responseSchema = YOUTUBE_EXTRACTION_SCHEMA,
        thinkingLevel = ThinkingLevel.LOW,
        maxOutputTokens = 32_768,
        timeoutMs = 8 * 60_000L
    )

    private data class SliceOutcome(
        val segments: Int,
        val reachedEnd: Boolean?,
        val lastEndSeconds: Long,
        val failure: AiResult.Failed?
    )

    /** What has been read so far, across slices. */
    private class Reading(
        val parsed: ParsedYouTubeUrl,
        val requestedType: RecordingType,
        val onLive: (YouTubeLive) -> Unit
    ) {
        private var live = YouTubeLive()
        private var title: String? = null
        private var channel: String? = null
        private var category: String? = null
        private val summaries = mutableListOf<String>()
        private val moments = mutableListOf<YouTubeRetentionByte>()
        private val toTry = LinkedHashSet<String>()
        private val words = mutableListOf<CanonicalWord>()
        private val speakerIds = LinkedHashMap<String, String>()
        private var maxEndMs = 0L
        private val heard = HashSet<String>()

        fun part(slice: YouTubeSlices.Slice) = publish(live.copy(part = slice.index + 1))

        private fun publish(next: YouTubeLive) {
            live = next
            onLive(next)
        }

        suspend fun slice(
            request: GeminiRequest,
            slice: YouTubeSlices.Slice,
            transport: GeminiTransport
        ): SliceOutcome {
            val parser = YouTubeStreamParser(setOf("segments", "retentionBytes"))
            var segments = 0
            var lastEnd = 0L
            var clipRelative: Boolean? = null
            var failure: AiResult.Failed? = null

            fun take(delta: String) {
                parser.feed(delta).forEach { (array, item) ->
                    if (clipRelative == null) {
                        clipRelative = YouTubeSlices.isClipRelative(slice, item.optLong("startSeconds", slice.startSeconds))
                    }
                    if (array == "segments") {
                        val end = segment(item, slice, clipRelative == true)
                        if (end != null) { segments++; lastEnd = maxOf(lastEnd, end) }
                    } else moment(item, slice, clipRelative == true)
                }
                if (title == null) parser.string("videoTitle")?.let { title = it; publish(live.copy(title = it)) }
                if (channel == null) parser.string("channelOrSpeaker")?.let { channel = it; publish(live.copy(channel = it)) }
            }

            var seen = 0
            transport.stream(request).collect { event ->
                when (event) {
                    is AiStreamEvent.TextDelta -> { seen += event.text.length; take(event.text) }
                    is AiStreamEvent.Completed -> if (event.text.length > seen) take(event.text.substring(seen))
                    is AiStreamEvent.Failed -> failure = event.error as? AiResult.Failed
                        ?: AiResult.Failed(event.error.describeFailure() ?: "Gemini could not read this video.")
                    else -> Unit
                }
            }
            if (category == null) category = parser.string("detectedCategory")
            parser.string("summary")?.let { if (segments > 0) summaries += it }
            toTry += parser.strings("thingsToTry")
            publish(live.copy(toTry = toTry.toList()))
            return SliceOutcome(segments, parser.boolean("reachedEndOfVideo"), lastEnd, failure)
        }

        private fun moment(item: JSONObject, slice: YouTubeSlices.Slice, clipRelative: Boolean) {
            val t = item.optString("title").trim()
            val d = item.optString("detail").trim()
            if (t.isEmpty() || d.isEmpty()) return
            val startMs = YouTubeSlices.absolute(item.optLong("startSeconds", slice.startSeconds), slice, clipRelative) * 1000L
            if (moments.any { it.title.equals(t, ignoreCase = true) }) return
            moments += YouTubeRetentionByte(t, d, startMs)
            publish(live.copy(moments = moments.map { YouTubeMoment(it.title, it.detail, it.startMs) }))
        }

        /** Adds one spoken segment; returns where it ends in seconds, or null when it was not used. */
        private fun segment(seg: JSONObject, slice: YouTubeSlices.Slice, clipRelative: Boolean): Long? {
            val text = seg.optString("text").trim()
            if (text.isEmpty()) return null
            // A part that hands back an earlier part's sentences (the clip was not honoured) adds nothing.
            if (text.length > 40 && !heard.add(text.lowercase()) && slice.index > 0) return null
            val given = seg.optLong("startSeconds", slice.startSeconds)
            val startSec = YouTubeSlices.absolute(given, slice, clipRelative)
            // Words the earlier slice already heard are not repeated.
            if (slice.index > 0 && startSec < slice.startSeconds - 5L) return null
            val rawEndSec = YouTubeSlices.absolute(seg.optLong("endSeconds", given + 12L), slice, clipRelative)
            val startMs = maxOf(startSec * 1000L, maxEndMs)
            val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return null
            val spanMs = maxOf(rawEndSec * 1000L - startMs, tokens.size * 320L, 1_500L)
            val endMs = startMs + spanMs
            maxEndMs = maxOf(maxEndMs, endMs)
            val label = seg.optString("speaker").trim().ifBlank { channel ?: "Speaker 1" }
            val speakerId = speakerIds.getOrPut(label.lowercase()) { "speaker_${speakerIds.size}" }
            val stepMs = (spanMs / tokens.size).coerceAtLeast(80L)
            tokens.forEachIndexed { idx, token ->
                val wStart = startMs + idx * stepMs
                val wEnd = if (idx == tokens.lastIndex) endMs else (wStart + stepMs).coerceAtMost(endMs)
                words += CanonicalWord(
                    id = "yt_${words.size}",
                    text = token,
                    startMs = wStart,
                    endMs = maxOf(wEnd, wStart),
                    speakerId = speakerId,
                    attribution = AttributionConfidence.HIGH,
                    source = TranscriptSource.GEMINI_VERBATIM
                )
            }
            publish(
                live.copy(
                    lines = (live.lines + YouTubeLine(startMs, text)).takeLast(YouTubeLiveFeed.KEPT_LINES),
                    lineCount = live.lineCount + 1,
                    heardMs = maxEndMs
                )
            )
            return rawEndSec
        }

        fun result(modelId: String, partial: Boolean): AiResult.Success<YouTubeExtractionResult>? {
            if (words.isEmpty()) return null
            val name = title ?: "YouTube Video (${parsed.videoId})"
            val summary = summaries.joinToString("\n\n")
            val type = if (requestedType != RecordingType.GENERAL) requestedType
            else mapDetectedCategory(category.orEmpty().uppercase(), name, summary)
            return AiResult.Success(
                YouTubeExtractionResult(
                    parsedUrl = parsed,
                    videoTitle = name,
                    channelOrSpeaker = channel,
                    detectedRecordingType = type,
                    summary = summary,
                    retentionBytes = moments.toList(),
                    words = words.toList(),
                    estimatedDurationMs = maxEndMs.coerceAtLeast(1_000L),
                    modelId = modelId,
                    thingsToTry = toTry.toList(),
                    partial = partial
                )
            )
        }
    }

    internal fun buildPrompt(
        parsed: ParsedYouTubeUrl,
        requestedType: RecordingType,
        customContext: String?,
        slice: YouTubeSlices.Slice = YouTubeSlices.Slice(0)
    ): String = buildString {
        appendLine("Analyze this YouTube video (${parsed.canonicalWatchUrl}) and return its complete structured transcript, category classification, and high-retention takeaway bytes.")
        if (requestedType != RecordingType.GENERAL) {
            appendLine("User-selected category: ${requestedType.name} (${requestedType.displayName} — ${requestedType.shortDescription}).")
        } else {
            appendLine("Category detection: Automatically classify this video into the most accurate category among SERMON, LECTURE, MOTIVATION, LIFE_SKILLS, BIBLE_STUDY, INTERVIEW, RESEARCH, or MEETING.")
        }
        if (!customContext.isNullOrBlank()) {
            appendLine("User focus instructions: ${customContext.trim()}")
        }
        appendLine("You are reading one part of the video: from second ${slice.startSeconds} to second ${slice.endSeconds}. Give every time in seconds from the START OF THE WHOLE VIDEO.")
        appendLine("Requirements:")
        appendLine("1. Provide a faithful, detailed chronological transcript of this part divided into natural timestamped segments ('startSeconds', 'endSeconds', 'speaker', 'text').")
        appendLine("2. Extract up to 5 high-retention 'retentionBytes' from this part — punchy, memorable bite-sized takeaways that help the reader quickly absorb and remember the core lessons.")
        appendLine("3. 'thingsToTry': up to 3 things the speaker asked or suggested the listener do, each a short line starting with a verb. Empty when they suggested none.")
        appendLine("4. 'reachedEndOfVideo': true when the video ends inside this part, false when it carries on after second ${slice.endSeconds}.")
        appendLine("5. Ground every segment, quote, scripture reference, concept, or step strictly in what is actually spoken or shown in the video.")
    }

    companion object {
        /** How the transport words a request Google would not take (HTTP 400). */
        private const val REFUSED = "rejected the request"

        const val SYSTEM_INSTRUCTION =
            "You are MeetingMind's YouTube video transcription and knowledge-retention engine. " +
                "Given a YouTube video, extract a faithful chronological transcript with accurate " +
                "timestamps in seconds and speaker names, classify the video's domain (SERMON, LECTURE, " +
                "MOTIVATION, LIFE_SKILLS, BIBLE_STUDY, INTERVIEW, RESEARCH, MEETING), and distill " +
                "high-retention bite-sized takeaways ('retentionBytes') so the person can read faster " +
                "and retain the information long-term. Never invent facts, scriptures, or quotes not " +
                "present in the video."

        const val YOUTUBE_EXTRACTION_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "videoTitle": { "type": "string" },
            "channelOrSpeaker": { "type": "string" },
            "detectedCategory": {
              "type": "string",
              "enum": ["SERMON", "LECTURE", "MOTIVATION", "LIFE_SKILLS", "BIBLE_STUDY", "INTERVIEW", "RESEARCH", "MEETING", "GENERAL"]
            },
            "summary": { "type": "string" },
            "thingsToTry": { "type": "array", "items": { "type": "string" } },
            "reachedEndOfVideo": { "type": "boolean" },
            "retentionBytes": {
              "type": "array",
              "items": {
                "type": "object",
                "properties": {
                  "title": { "type": "string" },
                  "detail": { "type": "string" },
                  "startSeconds": { "type": "integer" }
                },
                "required": ["title", "detail"]
              }
            },
            "segments": {
              "type": "array",
              "items": {
                "type": "object",
                "properties": {
                  "startSeconds": { "type": "integer" },
                  "endSeconds": { "type": "integer" },
                  "speaker": { "type": "string" },
                  "text": { "type": "string" }
                },
                "required": ["startSeconds", "endSeconds", "text"]
              }
            }
          },
          "propertyOrdering": ["videoTitle", "channelOrSpeaker", "detectedCategory", "segments", "retentionBytes", "thingsToTry", "summary", "reachedEndOfVideo"],
          "required": ["videoTitle", "detectedCategory", "summary", "retentionBytes", "segments", "reachedEndOfVideo"]
        }
        """

        internal fun mapDetectedCategory(rawCategory: String, title: String, summary: String): RecordingType {
            val direct = RecordingType.entries.firstOrNull { it.name == rawCategory && it != RecordingType.GENERAL }
            if (direct != null) return direct
            val combined = "$title $summary".lowercase()
            return when {
                listOf("sermon", "pastor", "preach", "church", "scripture", "gospel", "homily", "ministry").any { it in combined } -> RecordingType.SERMON
                listOf("bible study", "exegesis", "verse by verse").any { it in combined } -> RecordingType.BIBLE_STUDY
                listOf("lecture", "course", "calculus", "algorithm", "chemistry", "physics", "biology", "professor", "exam", "university").any { it in combined } -> RecordingType.LECTURE
                listOf("motivation", "mindset", "discipline", "habit", "inspiration", "keynote", "self-improvement", "purpose").any { it in combined } -> RecordingType.MOTIVATION
                listOf("how to", "life skill", "tutorial", "step by step", "guide", "communication", "negotiation", "cooking", "personal finance", "productivity").any { it in combined } -> RecordingType.LIFE_SKILLS
                listOf("interview", "podcast", "q&a", "conversation with").any { it in combined } -> RecordingType.INTERVIEW
                else -> RecordingType.LECTURE
            }
        }
    }
}
