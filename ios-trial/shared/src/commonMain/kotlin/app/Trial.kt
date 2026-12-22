package trial.app

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTranscriptParser
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTranscriptionEngine
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTransport
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.ai.routing.DefaultAiModelRouter
import com.craftflowtechnologies.meetingmind.ai.transcript.CANONICAL_PIPELINE_VERSION
import com.craftflowtechnologies.meetingmind.ai.transcript.CanonicalTranscriptAssembler
import com.craftflowtechnologies.meetingmind.ai.transcript.CanonicalWord
import com.craftflowtechnologies.meetingmind.ai.transcript.TranscriptMetadata
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.database.TranscriptSegmentEntity
import com.craftflowtechnologies.meetingmind.core.model.MeetingSource
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.TranscriptWord
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import trial.shim.System

/** What the trial is doing right now, on top of what the database holds. */
data class Activity(
    val recordingId: String? = null,
    val transcribingId: String? = null,
    val progress: String = "",
    /** The last thing that went wrong, in words the person can act on. */
    val problem: String? = null
)

/**
 * The trial app without its screens: record, keep, recover, transcribe. Recordings and transcripts
 * are saved in the same tables as on Android.
 */
class Trial(
    private val database: MeetMindDatabase,
    private val recorder: Recorder,
    transport: GeminiTransport,
    folder: String,
    private val scope: CoroutineScope,
    private val keepAwake: (Boolean) -> Unit = {}
) {
    private val audioFolder = File(File(folder), "recordings").apply { mkdirs() }
    private val engine = GeminiTranscriptionEngine(transport)
    private var starting = false

    val activity = MutableStateFlow(Activity())
    val meetings: Flow<List<MeetingEntity>> = database.meetingDao().getAllMeetings()

    fun transcript(meetingId: String): Flow<List<TranscriptSegmentEntity>> = database.transcriptDao().getSegmentsForMeeting(meetingId)

    fun recordedMs() = recorder.recordedMs()
    fun level() = recorder.level()
    fun isInterrupted() = recorder.isInterrupted()
    fun recorderFailure() = recorder.failure()

    /**
     * Picks up what a crash, a flat battery or a force-quit left behind. A recording still marked
     * RECORDING keeps everything up to its last whole audio frame; an unfinished transcript can be
     * asked for again.
     */
    suspend fun recover() {
        for (meeting in database.meetingDao().getMeetingsWithStatus(MeetingStatus.RECORDING.name)) {
            if (meeting.id != activity.value.recordingId) finish(meeting, recovered = true)
        }
        for (meeting in database.meetingDao().getMeetingsWithStatus(MeetingStatus.PROCESSING.name)) {
            if (meeting.id != activity.value.transcribingId) save(meeting.copy(status = MeetingStatus.SAVED.name))
        }
    }

    fun startRecording() {
        if (starting || activity.value.recordingId != null) return
        starting = true
        scope.launch {
            val id = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            // Saved before the first sound, so a crash can never leave audio the app doesn't know about.
            val meeting = MeetingEntity(
                id = id, title = "Recording, ${whenText(now)}", createdAt = now, durationMs = 0,
                source = MeetingSource.LOCAL_RECORDING.name, audioFilePath = "$id.aac",
                status = MeetingStatus.RECORDING.name, participantCount = 0, language = "en", summaryText = null
            )
            database.meetingDao().insertMeeting(meeting)
            activity.value = activity.value.copy(recordingId = id, problem = null)
            recorder.start(audio(meeting).path) { problem ->
                starting = false
                if (problem != null) scope.launch {
                    database.meetingDao().deleteMeetingById(id)
                    activity.value = activity.value.copy(recordingId = null, problem = problem)
                }
            }
        }
    }

    fun stopRecording() {
        val id = activity.value.recordingId ?: return
        if (starting) return
        val problem = recorder.failure()
        recorder.stop()
        scope.launch {
            database.meetingDao().getMeetingById(id)?.let { finish(it, recovered = false) }
            activity.value = activity.value.copy(recordingId = null, problem = problem)
        }
    }

    private suspend fun finish(meeting: MeetingEntity, recovered: Boolean) {
        val file = audio(meeting)
        val info = Adts.repair(file)
        if (info.frames == 0L) {
            database.meetingDao().deleteMeetingById(meeting.id)
            file.delete()
            return
        }
        val title = if (recovered) "${meeting.title} (recovered)" else meeting.title
        save(meeting.copy(title = title, status = MeetingStatus.SAVED.name, durationMs = info.durationMs))
    }

    fun transcribe(meetingId: String) {
        if (activity.value.transcribingId != null) return
        activity.value = activity.value.copy(transcribingId = meetingId, progress = "Getting ready…", problem = null)
        keepAwake(true)
        scope.launch {
            var problem: String? = null
            try {
                problem = transcribeNow(meetingId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = "Transcribing failed: ${e.message ?: e::class.simpleName}"
            } finally {
                keepAwake(false)
                activity.value = activity.value.copy(transcribingId = null, progress = "", problem = problem)
            }
            if (problem != null) database.meetingDao().getMeetingById(meetingId)?.let { save(it.copy(status = MeetingStatus.SAVED.name)) }
        }
    }

    /** Null when it worked, else what went wrong. */
    private suspend fun transcribeNow(meetingId: String): String? {
        val meeting = database.meetingDao().getMeetingById(meetingId) ?: return "This recording is gone."
        save(meeting.copy(status = MeetingStatus.PROCESSING.name))
        val started = System.currentTimeMillis()
        val result = engine.transcribe(
            audioFile = audio(meeting),
            totalDurationMs = meeting.durationMs,
            onProgress = { _, text -> activity.value = activity.value.copy(progress = text) }
        )
        if (result !is AiResult.Success) return result.describeFailure() ?: "Transcribing failed."
        saveTranscript(meeting, result.value.words, result.value.chunkCount)
        com.craftflowtechnologies.meetingmind.ai.cloud.GeminiLog.add(
            "Transcript saved: ${result.value.words.size} words in ${(System.currentTimeMillis() - started) / 1000}s"
        )
        return null
    }

    /** Turns timed words into paragraphs with the Android app's own rules, and saves them. */
    internal suspend fun saveTranscript(meeting: MeetingEntity, words: List<CanonicalWord>, chunkCount: Int) {
        val speakers = words.mapNotNull { it.speakerId }.distinct()
        val transcript = CanonicalTranscriptAssembler.assemble(
            meetingId = meeting.id,
            words = words,
            recordingType = RecordingType.GENERAL,
            singleSpeakerMode = speakers.size <= 1,
            metadata = TranscriptMetadata(
                meetingId = meeting.id, processingMode = "INTERNET",
                transcriptionEngine = DefaultAiModelRouter.GEMINI_TRANSCRIBE_MODEL,
                audioDurationMs = meeting.durationMs, chunkCount = chunkCount
            ),
            speakerNameFor = { "Speaker ${speakers.indexOf(it) + 1}" },
            structureEngine = CanonicalTranscriptAssembler.structureEngineFor(words)
        )
        val segments = CanonicalTranscriptAssembler.projectToSegments(transcript).mapIndexed { i, segment ->
            TranscriptSegmentEntity(
                id = "${meeting.id}_$i", meetingId = meeting.id,
                speakerId = segment.speakerId, speakerName = segment.speakerName,
                startMs = segment.startMs, endMs = segment.endMs, text = segment.text, confidence = segment.confidence,
                sourceSegmentIdsJson = JSONArray(segment.sourceSegmentIds).toString(),
                wordsJson = wordsJson(segment.words)
            )
        }
        database.transcriptDao().deleteSegmentsForMeeting(meeting.id)
        database.transcriptDao().insertSegments(segments)
        save(meeting.copy(
            status = MeetingStatus.READY.name, participantCount = speakers.size,
            transcriptionEngine = DefaultAiModelRouter.GEMINI_TRANSCRIBE_MODEL,
            transcriptionModelId = DefaultAiModelRouter.GEMINI_TRANSCRIBE_MODEL,
            processingVersion = CANONICAL_PIPELINE_VERSION
        ))
    }

    /** The same JSON the Android app stores for each word. */
    private fun wordsJson(words: List<TranscriptWord>): String = JSONArray().also { array ->
        for (word in words) array.put(JSONObject().apply {
            put("text", word.text)
            put("startMs", word.startMs)
            put("endMs", word.endMs)
            if (word.id.isNotEmpty()) put("id", word.id)
            word.speakerId?.let { put("speakerId", it) }
            word.attribution?.let { put("attribution", it) }
            word.confidence?.let { put("confidence", it.toDouble()) }
            word.source?.let { put("source", it) }
        })
    }.toString()

    fun delete(meetingId: String) {
        if (meetingId == activity.value.recordingId || meetingId == activity.value.transcribingId) return
        scope.launch {
            val meeting = database.meetingDao().getMeetingById(meetingId) ?: return@launch
            database.meetingDao().deleteMeetingById(meetingId)
            audio(meeting).delete()
        }
    }

    fun clearProblem() { activity.value = activity.value.copy(problem = null) }

    /** A finished transcript to look at without recording or sending anything. Used for automatic screenshots. */
    suspend fun addSample(): String {
        val answer = sampleAnswer()
        val words = checkNotNull(GeminiTranscriptParser.parseVerbatim(answer, chunkStartMs = 0))
        val meeting = MeetingEntity(
            id = "sample", title = "Sample: Monday catch-up", createdAt = System.currentTimeMillis(), durationMs = words.last().endMs,
            source = MeetingSource.LOCAL_RECORDING.name, audioFilePath = null, status = MeetingStatus.SAVED.name,
            participantCount = 0, language = "en", summaryText = null
        )
        database.meetingDao().insertMeeting(meeting)
        saveTranscript(meeting, words, chunkCount = 1)
        return meeting.id
    }

    // Only the file's name is stored: iPhone moves the app's folder each time the app is reinstalled.
    private fun audio(meeting: MeetingEntity) = File(audioFolder, meeting.audioFilePath ?: "${meeting.id}.aac")

    private suspend fun save(meeting: MeetingEntity) = database.meetingDao().updateMeeting(meeting.copy(updatedAt = System.currentTimeMillis()))
}

/** A made-up answer in the transcription service's own shape. */
internal fun sampleAnswer(): String {
    val lines = listOf(
        "spk_1" to "Good morning. Shall we start with the launch? I would like to agree the date today.",
        "spk_2" to "Yes. The screens are ready, but the recorder still needs a week of testing on real phones.",
        "spk_1" to "Then let us say the fifteenth, and look at it again on Friday.",
        "spk_2" to "That works. I will send the test list this afternoon."
    )
    var at = 0.4
    val turns = JSONArray()
    for ((speaker, line) in lines) {
        val words = JSONArray()
        for (word in line.split(' ')) {
            words.put(JSONObject().put("word", word).put("startOffset", "${at}s").put("endOffset", "${at + 0.3}s"))
            at += 0.35
        }
        turns.put(JSONObject().put("speakerLabel", speaker).put("words", words))
        at += 0.8
    }
    return JSONObject().put("turns", turns).toString()
}
