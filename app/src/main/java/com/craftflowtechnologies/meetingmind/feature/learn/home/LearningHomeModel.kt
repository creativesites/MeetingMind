package com.craftflowtechnologies.meetingmind.feature.learn.home

import com.craftflowtechnologies.meetingmind.core.learning.SkyLayout
import com.craftflowtechnologies.meetingmind.core.learning.StudyFormat
import com.craftflowtechnologies.meetingmind.core.model.LearningConcept
import com.craftflowtechnologies.meetingmind.core.model.LearningSession
import com.craftflowtechnologies.meetingmind.core.model.MeetingSource
import com.craftflowtechnologies.meetingmind.core.repository.LearningRepository
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StudyHomeState
import com.craftflowtechnologies.meetingmind.feature.learn.exam.ExamPlan
import com.craftflowtechnologies.meetingmind.feature.learn.exam.ExamPlanner
import com.craftflowtechnologies.meetingmind.feature.learn.exam.PlanIdea
import com.craftflowtechnologies.meetingmind.feature.learning.space.buildTodayPlan
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The Learning home and course page, as plain data. The screens draw these states; the
 * view models build them with [LearningHomeBuilder] and [CourseBuilder], which are pure so tests
 * can run them on fakes.
 */

/** The raw Learning data the home and the course page read. Built from [LearningHomeSource]. */
data class LearningInputs(
    val courses: List<LearningRepository.LearningCourse>,
    val lectures: List<LearningRepository.LectureNoteSummary>,
    val sessions: List<LearningSession>,
    val concepts: List<LearningConcept>,
    val brief: LearningRepository.DailyCompanionBrief?
)

/** Clock-dependent wording, injected so tests can pin the time and locale. */
data class LearningFormat(
    /** A clock time, e.g. "9:20 PM". */
    val time: (Long) -> String,
    /** A short day, e.g. "Tue 12 Nov". */
    val day: (Long) -> String,
    /** A short weekday, e.g. "Tue". */
    val weekday: (Long) -> String = { ms -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ms)) },
    /** The day of the month, e.g. "12". */
    val dayNumber: (Long) -> String = { ms -> SimpleDateFormat("d", Locale.getDefault()).format(Date(ms)) },
    /** A day and clock time, e.g. "Thursday 11 Dec, 09:00". */
    val dateTime: (Long) -> String = { ms -> SimpleDateFormat("EEEE d MMM, HH:mm", Locale.getDefault()).format(Date(ms)) }
) {
    companion object {
        fun system(): LearningFormat = LearningFormat(
            time = { ms -> DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms)) },
            day = { ms -> SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(ms)) }
        )
    }
}

/**
 * The lecture to carry on with: its note (for the lesson route), the course it belongs to (for its
 * spine colour), and where the learner stopped.
 */
data class HomeLesson(
    val noteId: String,
    val title: String,
    val courseName: String?,
    /** e.g. "2 · Inhibition"; null when not started. */
    val stoppedAt: String?,
    /** 0..1 */
    val progress: Float,
    /** The course's shelf colour index (see [LearningShelfColors]). */
    val colorIndex: Int = 0
)

/**
 * A course on the shelf. [solid] of [total] ideas are solid, for the spine's gold ribbon and TalkBack.
 * [colorIndex] is the course's place on the shelf, which picks its spine colour and never changes with
 * how much is due.
 */
data class HomeCourse(
    val id: String,
    val code: String?,
    val name: String,
    val solid: Int,
    val total: Int,
    val dueCount: Int,
    val examInDays: Int?,
    /** False for a course with no lecture yet: the status says so instead of "All caught up". */
    val hasLectures: Boolean = true,
    val colorIndex: Int = 0
) {
    val progress: Float get() = if (total == 0) 0f else solid.toFloat() / total
    /** The share of ideas that are solid, 0..100. */
    val percentSolid: Int get() = if (total == 0) 0 else solid * 100 / total
    val status: String get() = courseStatus(hasLectures, dueCount, examInDays)
    val needsAttention: Boolean get() = dueCount > 0 || examInDays != null

    /** "BIO 201 Biochemistry, 62 percent solid, exam in 9 days". Read by TalkBack. */
    val spokenLabel: String get() = buildString {
        code?.let { append(it).append(' ') }
        append(name).append(", ").append(percentSolid).append(" percent solid")
        examInDays?.let { append(", ").append(examPhrase(it)) }
    }
}

/** Which kind of lecture a row is: a recording (a microphone or an imported audio), a video, or a document or note. */
enum class LectureKind { RECORDING, VIDEO, SLIDES }

/** The filter chips over Lectures. [ALL] keeps everything. */
enum class LectureFilter(val label: String) {
    ALL("All"), RECORDINGS("Recordings"), VIDEOS("Videos"), SLIDES("Slides");

    fun accepts(kind: LectureKind): Boolean = when (this) {
        ALL -> true
        RECORDINGS -> kind == LectureKind.RECORDING
        VIDEOS -> kind == LectureKind.VIDEO
        SLIDES -> kind == LectureKind.SLIDES
    }
}

/** The kind of a lecture from where its recording came from. No recording (a note or a document) is slides. */
internal fun lectureKindOf(source: MeetingSource?): LectureKind = when (source) {
    MeetingSource.YOUTUBE_VIDEO, MeetingSource.IMPORTED_VIDEO -> LectureKind.VIDEO
    MeetingSource.LOCAL_RECORDING, MeetingSource.IMPORTED_AUDIO, MeetingSource.REMOTE_BOT -> LectureKind.RECORDING
    null -> LectureKind.SLIDES
}

/** One line in Lectures. [isLesson] is false for a plain note, which opens in the note editor. */
data class HomeLecture(
    val noteId: String,
    val title: String,
    val meta: String,
    val isLesson: Boolean,
    val ready: Boolean,
    val kind: LectureKind = LectureKind.RECORDING
) {
    val statusLabel: String get() = if (ready) "Lesson ready" else "Making lesson…"

    /** The status pill's words: "Lesson", "Making lesson…", or "Make lesson" for a note that has no lesson yet. */
    val pillLabel: String get() = when {
        !isLesson -> "Make lesson"
        ready -> "Lesson"
        else -> "Making lesson…"
    }
}

/** The ideas the learner is about to lose: due for review, or dimming. [names] are the first few, for chips. */
data class SlippingIdeas(
    val count: Int,
    val names: List<String>,
    /** The time the round takes, for "4 min". Null when there is no round. */
    val minutes: Int?
) {
    /** How many ideas the chips do not show. */
    val more: Int get() = count - names.size
}

/** A topic bar on the exam week hero: a lecture's solid share. */
data class TopicBar(val name: String, val percent: Int)

/** One day on the exam days strip. [rest] days are dashed; [light] is the day before the exam; [today] is day one. */
data class PlanDayUi(
    val weekday: String,
    val number: String,
    val rest: Boolean,
    val light: Boolean,
    val today: Boolean
)

/** One row of "Today · day n": an idea to review again, or to learn for the first time. */
data class PlanItemUi(val name: String, val review: Boolean)

/**
 * The exam week, for the course whose exam is soonest within [EXAM_WEEK_DAYS]. [percent] is the course's
 * solid share (the ring). [todayMinutes] and [todayItems] are the plan's first day.
 */
data class ExamWeek(
    val courseId: String,
    val code: String?,
    val courseName: String,
    val title: String,
    val daysLeft: Int,
    val examDateLabel: String,
    val percent: Int,
    val topics: List<TopicBar>,
    val days: List<PlanDayUi>,
    val todayMinutes: Int,
    val todayItems: List<PlanItemUi>,
    /** Other courses on the shelf, and the ideas due across them, for the "can wait a little" row. */
    val otherCourses: Int,
    val otherDue: Int
)

/** The window in which a course exam makes the home an exam week. */
const val EXAM_WEEK_DAYS = 14

/** How many lectures the list shows before "See all". */
const val LECTURE_ROWS = 5

data class LearningHomeUiState(
    val study: StudyHomeState = StudyHomeState(loading = true),
    val continueLesson: HomeLesson? = null,
    /** The shelf: every course, in shelf order (see [LearningShelfOrder]). */
    val courses: List<HomeCourse> = emptyList(),
    /** The lectures, newest first, for the filter chips. [recent] is the first few of them. */
    val lectures: List<HomeLecture> = emptyList(),
    val recent: List<HomeLecture> = emptyList(),
    /** Notes in lecture or research workflows that have no lesson yet. The empty state offers them. */
    val notesLikeLectures: Int = 0,
    val slipping: SlippingIdeas? = null,
    /** Non-null when a course exam is within [EXAM_WEEK_DAYS]: the home shows the exam week. */
    val examWeek: ExamWeek? = null,
    /** "9:20 PM" when the plan is non-empty and there is a round; the time the plan ends if started now. */
    val doneBy: String? = null,
    val planMinutes: Int = 0
) {
    val loading: Boolean get() = study.loading
    val hasAnyLesson: Boolean get() = study.hasAnyLesson

    /** No course and no lesson yet: the shelf is empty and the home offers the first course. */
    val shelfEmpty: Boolean get() = courses.isEmpty() && !hasAnyLesson
}

/** The one-line status under a course. Plain words, no codes. */
internal fun courseStatus(hasLectures: Boolean, dueCount: Int, examInDays: Int?): String {
    val exam = examInDays?.let { examPhrase(it) }
    return when {
        !hasLectures -> "No lectures yet"
        dueCount > 0 && exam != null -> "$dueCount due · $exam"
        dueCount > 0 -> "$dueCount due"
        exam != null -> exam.replaceFirstChar { it.uppercase() }
        else -> "All caught up"
    }
}

/** "exam today", "exam in 1 day", "exam in 12 days". */
internal fun examPhrase(days: Int): String = when {
    days <= 0 -> "exam today"
    days == 1 -> "exam in 1 day"
    else -> "exam in $days days"
}

/**
 * The shelf's order: by when the course was made, then by id. A course keeps its place (and its spine
 * colour) as others are added or change.
 */
internal object LearningShelfOrder {
    fun <T> sorted(items: List<T>, createdAt: (T) -> Long, id: (T) -> String): List<T> =
        items.sortedWith(compareBy<T>({ createdAt(it) }, { id(it) }))
}

/** Builds the Learning home from Study's state and Learning's data. Pure. */
object LearningHomeBuilder {

    fun build(study: StudyHomeState, inputs: LearningInputs, now: Long, format: LearningFormat): LearningHomeUiState {
        val sessionsById = inputs.sessions.associateBy { it.id }
        val shelfOrder = LearningShelfOrder.sorted(inputs.courses, { it.notebook.createdAt }, { it.notebook.id })
        val colorIndexByCourse = shelfOrder.withIndex().associate { (i, c) -> c.notebook.id to i }
        val courseNameById = inputs.courses.associate { it.notebook.id to it.notebook.name }
        val lectureByNote = inputs.lectures.associateBy { it.noteId }

        val continueLesson = study.continueLesson?.let { cl ->
            sessionsById[cl.sessionId]?.let { s ->
                val lecture = lectureByNote[s.noteId]
                HomeLesson(
                    noteId = s.noteId,
                    title = cl.title,
                    courseName = cl.courseName,
                    stoppedAt = cl.stoppedAt,
                    progress = cl.progress,
                    colorIndex = lecture?.notebookId?.let { colorIndexByCourse[it] } ?: 0
                )
            }
        }
        val conceptsBySession = inputs.concepts.filter { !it.isDismissed }.groupBy { it.sessionId }
        val courses = shelfOrder.map { c -> homeCourse(c, conceptsBySession, inputs.brief, colorIndexByCourse.getValue(c.notebook.id)) }
        val lectures = inputs.lectures
            .sortedByDescending { it.updatedAt }
            .map { l ->
                HomeLecture(
                    noteId = l.noteId,
                    title = l.title,
                    meta = listOfNotNull(
                        l.courseName?.takeIf { it.isNotBlank() },
                        format.day(l.updatedAt),
                        if (l.hasRecording && l.durationSeconds > 0) StudyFormat.durationLabel(l.durationSeconds * 1000) else null
                    ).joinToString(" · "),
                    isLesson = l.sessionId != null,
                    ready = l.conceptCount > 0 || l.activityCount > 0,
                    kind = lectureKindOf(l.source)
                )
            }
        val plan = buildTodayPlan(inputs.brief, inputs.sessions, inputs.lectures)
        val hasRound = study.round != null
        return LearningHomeUiState(
            study = study,
            continueLesson = continueLesson,
            courses = courses,
            lectures = lectures,
            recent = lectures.take(LECTURE_ROWS),
            notesLikeLectures = inputs.lectures.count { it.sessionId == null && it.workflow in NOTE_LECTURE_WORKFLOWS },
            slipping = slippingIdeas(inputs.brief, study.round?.minutes),
            examWeek = examWeekFor(inputs, shelfOrder, courses, now, format),
            doneBy = if (hasRound && plan.minutes > 0) format.time(now + plan.minutes * 60_000L) else null,
            planMinutes = plan.minutes
        )
    }

    private fun homeCourse(
        c: LearningRepository.LearningCourse,
        conceptsBySession: Map<String, List<LearningConcept>>,
        brief: LearningRepository.DailyCompanionBrief?,
        colorIndex: Int
    ): HomeCourse {
        val concepts = c.sessionIds.flatMap { conceptsBySession[it].orEmpty() }
        val solid = concepts.count { SkyLayout.starStateFor(it.state) == StarState.SHINING }
        val exam = brief?.upcomingExams.orEmpty()
            .filter { it.goal.notebookId == c.notebook.id }
            .minOfOrNull { it.daysRemaining }
        return HomeCourse(
            id = c.notebook.id,
            code = c.properties.courseCode.takeIf { it.isNotBlank() } ?: StudyFormat.courseCode(c.notebook.name),
            name = c.notebook.name,
            solid = solid,
            total = concepts.size,
            dueCount = c.dueReviewCount,
            examInDays = exam,
            hasLectures = c.sessionIds.isNotEmpty(),
            colorIndex = colorIndex
        )
    }

    /**
     * The ideas slipping: the ones due for review, and the high-yield ones that are dimming. Each idea is
     * counted once. Null when none are.
     */
    internal fun slippingIdeas(brief: LearningRepository.DailyCompanionBrief?, roundMinutes: Int?): SlippingIdeas? {
        val ideas = (brief?.dueReviews.orEmpty().mapNotNull { it.concept } + brief?.weakHighYieldConcepts.orEmpty())
            .filter { !it.isDismissed }
            .distinctBy { it.id }
        if (ideas.isEmpty()) return null
        return SlippingIdeas(
            count = ideas.size,
            names = ideas.map { it.name }.distinct().take(SLIPPING_CHIPS),
            minutes = roundMinutes
        )
    }

    /**
     * The exam week: the course whose exam is soonest, if it is within [EXAM_WEEK_DAYS]. Its plan comes from
     * [ExamPlanner] (the same plan the exam page shows), built from the course's ideas.
     */
    private fun examWeekFor(
        inputs: LearningInputs,
        shelfOrder: List<LearningRepository.LearningCourse>,
        courses: List<HomeCourse>,
        now: Long,
        format: LearningFormat
    ): ExamWeek? {
        val countdown = inputs.brief?.upcomingExams.orEmpty()
            .filter { it.daysRemaining in 0..EXAM_WEEK_DAYS }
            .minByOrNull { it.daysRemaining } ?: return null
        val course = shelfOrder.firstOrNull { it.notebook.id == countdown.goal.notebookId } ?: return null
        val focus = courses.first { it.id == course.notebook.id }
        val conceptsBySession = inputs.concepts.filter { !it.isDismissed }.groupBy { it.sessionId }
        val courseConcepts = course.sessionIds.flatMap { conceptsBySession[it].orEmpty() }
        val plan: ExamPlan = ExamPlanner.build(
            nowMs = now,
            examDateMs = countdown.goal.examDateMs,
            dailyMinutes = countdown.goal.dailyMinutesTarget,
            ideas = courseConcepts.map { PlanIdea(it.name, it.state) }
        )
        val lastIndex = plan.days.lastIndex
        val days = plan.days.mapIndexed { i, day ->
            PlanDayUi(
                weekday = format.weekday(day.dateMs),
                number = format.dayNumber(day.dateMs),
                rest = day.isEmpty,
                light = i == lastIndex && lastIndex > 0,
                today = i == 0
            )
        }
        val today = plan.days.firstOrNull()
        val todayItems = today?.let { d ->
            d.reviewNames.map { PlanItemUi(it, review = true) } + d.newNames.map { PlanItemUi(it, review = false) }
        }.orEmpty().take(TODAY_ROWS)
        val lectures = inputs.lectures
            .filter { it.sessionId != null && it.sessionId in course.sessionIds.toSet() }
            .sortedBy { it.updatedAt }
        val topics = lectures.mapNotNull { lecture ->
            val concepts = conceptsBySession[lecture.sessionId].orEmpty()
            if (concepts.isEmpty()) null
            else TopicBar(
                name = lecture.title,
                percent = concepts.count { SkyLayout.starStateFor(it.state) == StarState.SHINING } * 100 / concepts.size
            )
        }.take(TOPIC_BARS)
        val others = courses.filter { it.id != course.notebook.id }
        return ExamWeek(
            courseId = course.notebook.id,
            code = focus.code,
            courseName = course.notebook.name,
            title = countdown.goal.title.ifBlank { course.notebook.name },
            daysLeft = countdown.daysRemaining,
            examDateLabel = format.dateTime(countdown.goal.examDateMs),
            percent = focus.percentSolid,
            topics = topics,
            days = days,
            todayMinutes = today?.minutes ?: 0,
            todayItems = todayItems,
            otherCourses = others.size,
            otherDue = others.sumOf { it.dueCount }
        )
    }

    private const val SLIPPING_CHIPS = 3
    private const val TODAY_ROWS = 4
    private const val TOPIC_BARS = 4
    private val NOTE_LECTURE_WORKFLOWS = setOf("LECTURE", "RESEARCH")
}

/** One lecture on the course page. [number] is its place in the course, oldest first. */
data class CourseLecture(
    val noteId: String,
    val isLesson: Boolean,
    val number: Int,
    val title: String,
    val dateLabel: String,
    val ideaCount: Int,
    /** "Solid", "Getting there", "New", "2 worth a look": a word, never a colour alone. */
    val stateWord: String
)

/** Everything the course page shows. [found] is false when the course no longer exists. */
data class CourseUiState(
    val loaded: Boolean = false,
    val found: Boolean = false,
    val id: String = "",
    val code: String? = null,
    val name: String = "",
    val lectureCount: Int = 0,
    val ideaCount: Int = 0,
    val solid: Int = 0,
    val growing: Int = 0,
    val new: Int = 0,
    val worth: Int = 0,
    val examInDays: Int? = null,
    val dueCount: Int = 0,
    val lectures: List<CourseLecture> = emptyList()
)

/** Builds one course for the course page. Pure. */
object CourseBuilder {

    fun build(courseId: String, inputs: LearningInputs, now: Long, format: LearningFormat): CourseUiState {
        val course = inputs.courses.firstOrNull { it.notebook.id == courseId }
            ?: return CourseUiState(loaded = true, found = false, id = courseId)
        val sessionIds = course.sessionIds.toSet()
        val lectures = inputs.lectures
            .filter { it.notebookId == courseId || (it.sessionId != null && it.sessionId in sessionIds) }
            .sortedBy { it.updatedAt }
        val conceptsBySession = inputs.concepts.filter { !it.isDismissed }.groupBy { it.sessionId }
        val allStars = sessionIds.flatMap { conceptsBySession[it].orEmpty() }.map { SkyLayout.starStateFor(it.state) }
        val exam = inputs.brief?.upcomingExams.orEmpty()
            .filter { it.goal.notebookId == courseId }
            .minOfOrNull { it.daysRemaining }
        return CourseUiState(
            loaded = true,
            found = true,
            id = courseId,
            code = course.properties.courseCode.takeIf { it.isNotBlank() } ?: StudyFormat.courseCode(course.notebook.name),
            name = course.notebook.name,
            lectureCount = lectures.size,
            ideaCount = allStars.size,
            solid = allStars.count { it == StarState.SHINING },
            growing = allStars.count { it == StarState.GROWING },
            new = allStars.count { it == StarState.NEW },
            worth = allStars.count { it == StarState.WORTH_A_LOOK },
            examInDays = exam,
            dueCount = course.dueReviewCount,
            lectures = lectures.mapIndexed { i, l ->
                val stars = conceptsBySession[l.sessionId].orEmpty().map { SkyLayout.starStateFor(it.state) }
                CourseLecture(
                    noteId = l.noteId,
                    isLesson = l.sessionId != null,
                    number = i + 1,
                    title = l.title,
                    dateLabel = format.day(l.updatedAt),
                    ideaCount = stars.size,
                    stateWord = lectureStateWord(stars)
                )
            }.asReversed()
        )
    }

    /** The lecture's state in one word: the worst thing first, so a "worth a look" never hides. */
    internal fun lectureStateWord(stars: List<StarState>): String {
        val worth = stars.count { it == StarState.WORTH_A_LOOK }
        return when {
            worth > 0 -> "$worth worth a look"
            stars.isEmpty() -> StarState.NEW.label
            stars.all { it == StarState.SHINING } -> StarState.SHINING.label
            stars.any { it == StarState.GROWING || it == StarState.SHINING } -> StarState.GROWING.label
            else -> StarState.NEW.label
        }
    }
}
