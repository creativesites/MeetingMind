package com.craftflowtechnologies.meetingmind.feature.youtube

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiLanguageModel
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.practice.PracticeRepository
import com.craftflowtechnologies.meetingmind.core.practice.Rhythm
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.tasks.Task
import com.craftflowtechnologies.meetingmind.core.tasks.TaskReminders
import com.craftflowtechnologies.meetingmind.core.tasks.TaskRepository
import com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy
import com.craftflowtechnologies.meetingmind.core.youtube.ParsedYouTubeUrl
import com.craftflowtechnologies.meetingmind.core.youtube.VideoNoteStyle
import com.craftflowtechnologies.meetingmind.core.youtube.VideoStudy
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoment
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoments
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeSource
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VideoAnswer(val question: String, val answer: String?, val failed: Boolean = false)

data class VideoNoteState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val title: String = "",
    val channel: String? = null,
    val video: ParsedYouTubeUrl? = null,
    val blocks: List<NoteBlock> = emptyList(),
    val spoken: List<Pair<Long, String>> = emptyList(),
    val moments: List<YouTubeMoment> = emptyList(),
    val toTry: List<String> = emptyList(),
    val partial: Boolean = false,
    val style: VideoNoteStyle = VideoNoteStyle.FULL,
    /** Rewrites already made, by style. */
    val rewrites: Map<VideoNoteStyle, String> = emptyMap(),
    val working: Boolean = false,
    val problem: String? = null,
    val answers: List<VideoAnswer> = emptyList(),
    val planted: Set<String> = emptySet(),
    val reviewSet: Boolean = false,
    /** The moments opened in the video's world, by their time. */
    val found: Set<Long> = emptySet()
)

private const val META_VIEW = "youtubeView_"
private const val META_PLANTED = "youtubePlanted"
private const val META_REVIEW = "youtubeReview"
private const val META_FOUND = "youtubeFound"
private const val REVIEW_AFTER_MS = 2 * 24 * 60 * 60 * 1000L

/**
 * One video note: read in different ways, asked about, and put to use. Rewrites are kept beside
 * the note, never over it, so the person's own words stay exactly as they are.
 */
class VideoNoteViewModel(
    app: Application,
    private val db: MeetMindDatabase,
    private val model: suspend () -> LanguageModel?,
    private val clock: () -> Long = System::currentTimeMillis
) : AndroidViewModel(app) {

    constructor(app: Application) : this(app, MeetMindDatabase.getInstance(app), {
        val transport = CloudAi.transport(app)
        if (transport.refreshConfigured()) GeminiLanguageModel(transport) else null
    })

    private val notes = NoteRepository(app, db)
    private val _state = MutableStateFlow(VideoNoteState())
    val state: StateFlow<VideoNoteState> = _state.asStateFlow()
    private var noteId = ""

    fun load(id: String) {
        noteId = id
        viewModelScope.launch {
            val doc = notes.getDocument(id)
            if (doc == null) { _state.update { it.copy(loading = false, missing = true) }; return@launch }
            val meta = doc.note.metadata
            val meetingId = doc.blocks.firstNotNullOfOrNull { it.payload[NoteBlock.PAYLOAD_MEETING_ID] }
            val spoken = meetingId?.let { m -> db.transcriptDao().getSegmentsForMeetingDirect(m).map { it.startMs to it.text } }.orEmpty()
            _state.update {
                it.copy(
                    loading = false,
                    title = meta[YouTubeSource.META_TITLE] ?: doc.note.title,
                    channel = meta[YouTubeSource.META_CHANNEL],
                    video = YouTubeUrlParser.parse(meta[YouTubeSource.META_URL]),
                    blocks = doc.blocks,
                    spoken = spoken,
                    moments = YouTubeMoments.decode(meta[YouTubeSource.META_MOMENTS]),
                    toTry = YouTubeMoments.decodeLines(meta[YouTubeSource.META_TRY]),
                    partial = meta[YouTubeSource.META_PARTIAL] == "true",
                    rewrites = VideoNoteStyle.entries.mapNotNull { s -> meta[META_VIEW + s.name]?.let { v -> s to v } }.toMap(),
                    planted = YouTubeMoments.decodeLines(meta[META_PLANTED]).toSet(),
                    reviewSet = meta[META_REVIEW] != null,
                    found = YouTubeMoments.decodeLines(meta[META_FOUND]).mapNotNull { it.toLongOrNull() }.toSet()
                )
            }
        }
    }

    fun choose(style: VideoNoteStyle) {
        _state.update { it.copy(style = style, problem = null) }
        val s = _state.value
        if (style.brief == null || style in s.rewrites || s.working) return
        viewModelScope.launch {
            _state.update { it.copy(working = true) }
            val result = generate(VideoStudy.stylePrompt(style, s.title, VideoStudy.source(s.spoken)), 8_192)
            when (result) {
                is AiResult.Success -> {
                    notes.setMetadata(noteId, META_VIEW + style.name, result.value)
                    _state.update { it.copy(working = false, rewrites = it.rewrites + (style to result.value)) }
                }
                else -> _state.update { it.copy(working = false, problem = result.describeFailure() ?: "That didn't work. Try again.") }
            }
        }
    }

    fun ask(question: String) {
        val q = question.trim()
        val s = _state.value
        if (q.isEmpty() || s.answers.lastOrNull()?.let { it.answer == null && !it.failed } == true) return
        _state.update { it.copy(answers = it.answers + VideoAnswer(q, null)) }
        viewModelScope.launch {
            val result = generate(VideoStudy.askPrompt(q, s.title, VideoStudy.source(s.spoken)), 1_024)
            val answer = when (result) {
                is AiResult.Success -> VideoAnswer(q, result.value.trim())
                else -> VideoAnswer(q, result.describeFailure() ?: "I couldn't answer just now.", failed = true)
            }
            _state.update { it.copy(answers = it.answers.dropLast(1) + answer) }
        }
    }

    private suspend fun generate(prompt: String, maxTokens: Int): AiResult<String> {
        if (_state.value.spoken.isEmpty()) return AiResult.Failed("This note has no transcript to work from.")
        // A note marked to stay on the phone is never sent out, whatever it came from.
        if (WorkPrivacy.mustStayOnDevice(getApplication(), noteId = noteId)) {
            return AiResult.Failed("This note is set to stay on your phone, so it isn't sent to the cloud.")
        }
        val llm = model() ?: return AiResult.Failed("Turn on Google's AI in Settings to use this.")
        return llm.generate(prompt, maxTokens)
    }

    fun plant(title: String, rhythm: Rhythm) {
        if (title in _state.value.planted) return
        _state.update { it.copy(planted = it.planted + title) }
        viewModelScope.launch {
            PracticeRepository(db, onRemindersChanged = { TaskReminders.sync(getApplication()) })
                .plant(title, rhythm, remindMinutes = null, checkInWeeks = 2, sourceNoteId = noteId, sourceTitle = _state.value.title)
            notes.setMetadata(noteId, META_PLANTED, YouTubeMoments.encodeLines(_state.value.planted.toList()))
        }
    }

    /** A moment opened in the world stays open. */
    fun find(atMs: Long) {
        if (atMs in _state.value.found) return
        _state.update { it.copy(found = it.found + atMs) }
        viewModelScope.launch {
            notes.setMetadata(noteId, META_FOUND, YouTubeMoments.encodeLines(_state.value.found.map { it.toString() }))
        }
    }

    /** A nudge in two days to look back at this note. */
    fun remindToReview() {
        if (_state.value.reviewSet) return
        _state.update { it.copy(reviewSet = true) }
        viewModelScope.launch {
            val at = clock() + REVIEW_AFTER_MS
            TaskRepository(db.taskDao(), db.peopleDao(), onRemindersChanged = { TaskReminders.sync(getApplication()) })
                .save(Task(id = "", title = "Look back at: ${_state.value.title}", dueAt = at, remindAt = at, noteId = noteId))
            notes.setMetadata(noteId, META_REVIEW, at.toString())
        }
    }
}
