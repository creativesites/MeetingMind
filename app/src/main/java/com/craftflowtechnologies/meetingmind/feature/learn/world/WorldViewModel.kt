package com.craftflowtechnologies.meetingmind.feature.learn.world

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.learning.StudyServices
import com.craftflowtechnologies.meetingmind.core.model.LearningMasteryState
import com.craftflowtechnologies.meetingmind.core.model.MeetingSource
import com.craftflowtechnologies.meetingmind.core.repository.LearningRepository
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.LessonReadingStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** The person's choices about the island: time budget, last place visited, and whether they prefer the list. */
class WorldPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("learning_world", Context.MODE_PRIVATE)
    var budget: Int
        get() = prefs.getInt("budget", 25)
        set(v) { if (v in WorldModel.Budgets) prefs.edit().putInt("budget", v).apply() }
    var place: String
        get() = prefs.getString("place", "quad") ?: "quad"
        set(v) { prefs.edit().putString("place", v).apply() }
    var preferList: Boolean
        get() = prefs.getBoolean("list", false)
        set(v) { prefs.edit().putBoolean("list", v).apply() }
    var explainedAt: Long
        get() = prefs.getLong("explainedAt", 0L)
        set(v) { prefs.edit().putLong("explainedAt", v).apply() }
}

/** What the host needs to act on a tap in the world: which note or session an id belongs to. */
data class WorldIndex(
    val ideas: Map<String, WorldIdea> = emptyMap(),
    val noteBySession: Map<String, String> = emptyMap(),
    val lessons: Set<String> = emptySet(),
    val currentNoteId: String? = null
)

data class WorldState(val input: WorldInput? = null, val index: WorldIndex = WorldIndex())

/**
 * Reads the Learning tables, the stored kit of the lecture being read and the reader's place, and keeps
 * a [WorldInput]. Call [refresh] when the island comes back on screen.
 */
class WorldViewModel @JvmOverloads constructor(
    application: Application,
    private val services: StudyServices = StudyServices.forApp(application),
    private val repository: LearningRepository = LearningRepository(application),
    private val reading: LessonReadingStore = LessonReadingStore(application),
    val prefs: WorldPrefs = WorldPrefs(application)
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(WorldState())
    val state: StateFlow<WorldState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch { runCatching { _state.value = load() }.onFailure { android.util.Log.w("LearningWorld", "Could not read Learning", it) } }
    }

    fun setBudget(minutes: Int) {
        prefs.budget = minutes
        val s = _state.value
        _state.value = s.copy(input = s.input?.copy(budgetMinutes = prefs.budget))
    }

    internal suspend fun load(): WorldState = withContext(Dispatchers.IO) {
        val now = services.now()
        val zone = ZoneId.systemDefault()
        fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val today = day(now)

        val courses = repository.observeCourses().first().sortedWith(compareBy({ it.notebook.createdAt }, { it.notebook.id }))
        val lectures = repository.observeLectureNotes().first()
        val brief = repository.observeLiveDailyBrief().first()
        val sessions = services.snapshots.sessions()

        val courseBySession = courses.flatMap { c -> c.sessionIds.map { it to c.notebook.id } }.toMap()
        val exams = brief.upcomingExams.groupBy { it.goal.notebookId }.mapValues { (_, list) -> list.minOf { it.daysRemaining } }

        val lectureInputs = lectures.map { l ->
            val place = reading.load(l.noteId)
            WorldLectureInput(
                noteId = l.noteId,
                courseId = l.notebookId,
                sessionId = l.sessionId,
                title = l.title,
                durationSeconds = l.durationSeconds,
                source = sourceLabel(l.source),
                day = SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(l.updatedAt)),
                isLesson = l.sessionId != null,
                ready = l.conceptCount > 0 || l.activityCount > 0,
                chaptersRead = place.read.size,
                chapterCount = place.chapterCount,
                nextChapter = place.nextChapter,
                openedAt = place.openedAt,
                updatedAt = l.updatedAt
            )
        }.toMutableList()

        // The current lecture's chapters come from its stored lesson.
        var chapters = emptyList<WorldChapter>()
        WorldModel.currentLecture(lectureInputs)?.let { current ->
            val kit = current.sessionId?.let { services.kits.load(it) }
            chapters = kit?.sections.orEmpty().map { WorldChapter(it.title, readingMinutes(it.body)) }
            if (chapters.isNotEmpty()) {
                val i = lectureInputs.indexOfFirst { it.noteId == current.noteId }
                lectureInputs[i] = current.copy(chapterCount = chapters.size)
            }
        }

        val ideas = sessions.flatMap { snap ->
            snap.concepts.filter { !it.isDismissed }.map { c ->
                WorldIdea(
                    id = c.id,
                    name = c.name,
                    mastery = when (snap.masteryOf(c, now)) {
                        LearningMasteryState.STRONG -> WorldMastery.SOLID
                        LearningMasteryState.NEEDS_REVIEW -> WorldMastery.LOOK
                        LearningMasteryState.NEW -> WorldMastery.NEW
                        else -> WorldMastery.GETTING
                    },
                    sessionId = snap.session.id,
                    courseId = courseBySession[snap.session.id]
                )
            }
        }
        val input = WorldInput(
            courses = courses.map { WorldCourseInput(it.notebook.id, it.notebook.name, it.properties.courseCode, exams[it.notebook.id]) },
            lectures = lectureInputs,
            ideas = ideas,
            due = sessions.sumOf { it.dueCards(now).size },
            answeredToday = sessions.sumOf { s -> s.attempts.count { day(it.createdAt) == today } },
            currentChapters = chapters,
            readToday = lectureInputs.any { l -> reading.load(l.noteId).finishedAt.let { it > 0 && day(it) == today } },
            explainedToday = prefs.explainedAt.let { it > 0 && day(it) == today },
            budgetMinutes = prefs.budget
        )
        WorldState(
            input,
            WorldIndex(
                ideas = ideas.associateBy { it.id },
                noteBySession = sessions.associate { it.session.id to it.session.noteId },
                lessons = lectureInputs.filter { it.isLesson }.map { it.noteId }.toSet(),
                currentNoteId = WorldModel.currentLecture(lectureInputs)?.noteId
            )
        )
    }

    private fun sourceLabel(source: MeetingSource?): String = when (source) {
        MeetingSource.YOUTUBE_VIDEO -> "YouTube"
        MeetingSource.IMPORTED_VIDEO, MeetingSource.IMPORTED_AUDIO -> "Imported"
        MeetingSource.LOCAL_RECORDING, MeetingSource.REMOTE_BOT -> "Recorded"
        null -> "Notes"
    }
}

/** About how long a passage takes to read, at 200 words a minute. */
internal fun readingMinutes(text: String): Int =
    maxOf(1, (text.split(Regex("\\s+")).count { it.isNotBlank() } + 100) / 200)
