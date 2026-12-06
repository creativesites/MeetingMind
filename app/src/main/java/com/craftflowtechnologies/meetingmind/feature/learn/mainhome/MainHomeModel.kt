package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.learning.RoundComposer
import com.craftflowtechnologies.meetingmind.core.learning.SkyLayout
import com.craftflowtechnologies.meetingmind.core.learning.StudyFormat
import com.craftflowtechnologies.meetingmind.core.model.LearningActivity
import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType
import com.craftflowtechnologies.meetingmind.core.model.LearningConcept
import com.craftflowtechnologies.meetingmind.core.model.LearningMasteryState
import com.craftflowtechnologies.meetingmind.core.repository.LearningRepository
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StudyHomeState
import com.craftflowtechnologies.meetingmind.feature.learn.home.HomeCourse
import com.craftflowtechnologies.meetingmind.feature.learn.home.HomeLesson
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFormat
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeBuilder
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeUiState
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningInputs
import com.craftflowtechnologies.meetingmind.feature.learn.SkyState
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The Learn home style (design/learning-homes/): what the home shows, as plain data.
 * [MainHomeBuilder] makes it from the Learning data, the timetable and the calendar, with the clock
 * passed in, so every mode and rule is tested on a pinned time.
 */
enum class MainHomeMode {
    /** 05:00 to 15:59: the classes ahead, the warm-up, the ideas to bring back. */
    MORNING,
    /** 16:00 to 04:59: the study night, tonight's path, the sky. */
    EVENING,
    /** No courses and no lectures yet: the welcome and the three set-up steps. */
    FIRST_DAY
}

/** "1 idea", "3 ideas": the count with the right noun. */
internal fun countWord(n: Int, one: String, many: String): String = "$n ${if (n == 1) one else many}"

/** The mode for a local [hour] (0..23). A learner with nothing set up sees [MainHomeMode.FIRST_DAY] at any hour. */
fun modeFor(hour: Int, hasCourses: Boolean, hasLectures: Boolean): MainHomeMode = when {
    !hasCourses && !hasLectures -> MainHomeMode.FIRST_DAY
    hour in MORNING_FROM_HOUR..MORNING_TO_HOUR -> MainHomeMode.MORNING
    else -> MainHomeMode.EVENING
}

private const val MORNING_FROM_HOUR = 5
private const val MORNING_TO_HOUR = 15

/** What the builder reads. Everything is already loaded; nothing here touches the database or the calendar. */
data class MainHomeInput(
    val now: Long,
    val zone: ZoneId,
    val study: StudyHomeState,
    val home: LearningHomeUiState,
    val inputs: LearningInputs,
    val timetable: ClassTimetable,
    /** Events from the calendar for today, already empty when the permission is not granted. */
    val calendarEvents: List<CalendarEvent>,
    val calendarGranted: Boolean,
    /** Course id to its latest lecture's activities. A course with no lecture has no entry. */
    val warmUpActivities: Map<String, List<LearningActivity>>,
    val format: LearningFormat
)

/** One warm-up question. [options] is empty when the question is open; otherwise the learner answers by choice. */
data class WarmUpQuestion(
    val activityId: String,
    val prompt: String,
    val options: List<String>,
    val expected: String
)

data class WarmUp(
    val courseId: String,
    val courseLabel: String,
    val questions: List<WarmUpQuestion>,
    val minutes: Int
)

/** The "ideas to bring back" tile: the cards due now, and how long they take. */
data class BringBack(val count: Int, val minutes: Int)

/** An exam from the learner's goals, with how ready the course is (0..1). */
data class ExamTile(val courseId: String?, val title: String, val daysLeft: Int, val readiness: Float)

/** Ideas that became solid in the last day. */
data class LastNight(val count: Int, val names: List<String>)

data class MorningContent(
    val classes: List<ClassSession>,
    val next: ClassSession?,
    /** Minutes until [next] starts; null when it has started or there is no next class. */
    val startsInMinutes: Int?,
    val nextInProgress: Boolean,
    val warmUp: WarmUp?,
    val bringBack: BringBack,
    val exam: ExamTile?,
    val lastNight: LastNight?
)

enum class PathKind { BRING_BACK, FINISH_LESSON, EXPLAIN_ALOUD }

/** One step of tonight's path. [noteId] opens the lesson for FINISH_LESSON and EXPLAIN_ALOUD. */
data class PathStep(
    val kind: PathKind,
    val title: String,
    val detail: String,
    val minutes: Int,
    val noteId: String?
)

data class TonightPath(
    val steps: List<PathStep>,
    val minutes: Int,
    /** "9:40 PM" when the path has steps: the time it ends if started now. */
    val doneBy: String?
)

/** A lecture from today, with the moments the lecturer stressed. */
data class ClassLecture(
    val noteId: String,
    val isLesson: Boolean,
    val courseCode: String?,
    val title: String,
    val timeLabel: String,
    val durationLabel: String?,
    val ideaCount: Int,
    val stressedCount: Int,
    val ready: Boolean
)

/** An exam within 14 days, drawn as a labelled comet on the sky. */
data class ExamComet(val label: String)

data class EveningContent(
    val shining: Int,
    val dimming: Int,
    val sky: SkyState,
    val comet: ExamComet?,
    val path: TonightPath,
    val lectures: List<ClassLecture>,
    val upcoming: List<ExamTile>
)

data class FirstDayContent(
    val calendarOn: Boolean,
    val timetableCourses: Int
)

data class MainHomeState(
    val mode: MainHomeMode,
    val greeting: String,
    val dayLine: String,
    val companionLine: String,
    val studiedDays: List<Boolean>,
    val todayIndex: Int,
    val morning: MorningContent?,
    val evening: EveningContent?,
    val firstDay: FirstDayContent?
)

/** Builds the Learn home from the loaded inputs. Pure: same input, same output. */
object MainHomeBuilder {

    private const val TONIGHT_STEPS = 3
    private const val EXAM_COMET_DAYS = 14
    private const val UPCOMING_EXAMS = 2
    private const val LAST_NIGHT_WINDOW_MS = 36 * 3_600_000L
    private const val LAST_NIGHT_NAMES = 4
    private const val CLASS_LECTURES = 3
    private const val NEARLY_SOLID_MINUTES = 3
    private const val MIN_LESSON_MINUTES = 5
    private const val FULL_LESSON_MINUTES = 30f

    fun build(input: MainHomeInput): MainHomeState {
        val local = Instant.ofEpochMilli(input.now).atZone(input.zone)
        val hasCourses = input.inputs.courses.isNotEmpty()
        val hasLectures = input.inputs.lectures.isNotEmpty()
        val mode = modeFor(local.hour, hasCourses, hasLectures)
        val weekday = local.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        val courseRefs = input.home.courses.map { CourseRef(it.id, it.code, it.name) }
        val classes = ClassDay.today(input.now, input.zone, courseRefs, input.timetable, input.calendarEvents)

        val base = Base(input, local.dayOfWeek, courseRefs)
        return when (mode) {
            MainHomeMode.MORNING -> {
                val morning = morning(input, classes, courseRefs)
                MainHomeState(
                    mode = mode,
                    greeting = "Good morning",
                    dayLine = if (classes.isEmpty()) "$weekday · no classes today" else "$weekday · ${classes.size} ${if (classes.size == 1) "class" else "classes"}",
                    companionLine = input.study.companionLine,
                    studiedDays = input.study.studiedDays,
                    todayIndex = input.study.todayIndex,
                    morning = morning,
                    evening = null,
                    firstDay = null
                )
            }
            MainHomeMode.EVENING -> MainHomeState(
                mode = mode,
                greeting = "Good evening",
                dayLine = "$weekday · study night",
                companionLine = input.study.companionLine,
                studiedDays = input.study.studiedDays,
                todayIndex = input.study.todayIndex,
                morning = null,
                evening = evening(input, base),
                firstDay = null
            )
            MainHomeMode.FIRST_DAY -> MainHomeState(
                mode = mode,
                greeting = "Welcome",
                dayLine = "Your first day",
                companionLine = "Three steps and your home fills in by itself.",
                studiedDays = input.study.studiedDays,
                todayIndex = input.study.todayIndex,
                morning = null,
                evening = null,
                firstDay = FirstDayContent(
                    calendarOn = input.calendarGranted,
                    timetableCourses = input.timetable.count { (id, slots) -> slots.isNotEmpty() && courseRefs.any { it.id == id } }
                )
            )
        }
    }

    /** Values every mode uses. */
    private class Base(val input: MainHomeInput, val weekday: DayOfWeek, val courses: List<CourseRef>)

    private fun morning(input: MainHomeInput, classes: List<ClassSession>, courses: List<CourseRef>): MorningContent {
        val next = classes.firstOrNull { it.endMs > input.now }
        val inProgress = next != null && next.startMs <= input.now
        val startsIn = next?.takeIf { !inProgress }?.let { ceil((it.startMs - input.now) / 60_000.0).toInt() }
        val due = input.study.round
        return MorningContent(
            classes = classes,
            next = next,
            startsInMinutes = startsIn,
            nextInProgress = inProgress,
            warmUp = warmUp(input, next?.courseId, courses),
            bringBack = BringBack(count = due?.dueCount ?: 0, minutes = due?.minutes ?: 0),
            exam = exams(input).firstOrNull(),
            lastNight = lastNight(input)
        )
    }

    private fun warmUp(input: MainHomeInput, nextCourseId: String?, courses: List<CourseRef>): WarmUp? {
        // The next class's course first, then the other courses in their home order.
        val order = listOfNotNull(nextCourseId) + courses.map { it.id }
        val courseId = order.firstOrNull { !input.warmUpActivities[it].isNullOrEmpty() } ?: return null
        val questions = pickWarmUpQuestions(input.warmUpActivities[courseId].orEmpty())
        if (questions.isEmpty()) return null
        val course = courses.firstOrNull { it.id == courseId }
        return WarmUp(
            courseId = courseId,
            courseLabel = course?.code?.takeIf { it.isNotBlank() } ?: course?.name.orEmpty(),
            questions = questions,
            minutes = RoundComposer.estimateMinutes(questions.size)
        )
    }

    /** Up to three questions from one lecture: worked problems and applications first, then the rest. */
    internal fun pickWarmUpQuestions(activities: List<LearningActivity>): List<WarmUpQuestion> {
        val usable = activities.filter { !it.isDismissed && !it.isDiagnostic && it.prompt.isNotBlank() && it.expectedAnswer.isNotBlank() }
        return usable
            .sortedBy { if (it.type == LearningActivityType.WORKED_PROBLEM || it.type == LearningActivityType.APPLICATION) 0 else 1 }
            .take(WARM_UP_QUESTIONS)
            .map { a ->
                WarmUpQuestion(
                    activityId = a.id,
                    prompt = a.prompt,
                    options = a.options.filter { it.isNotBlank() }.takeIf { it.size >= 2 }.orEmpty(),
                    expected = a.expectedAnswer
                )
            }
    }

    private const val WARM_UP_QUESTIONS = 3

    private fun lastNight(input: MainHomeInput): LastNight? {
        val since = input.now - LAST_NIGHT_WINDOW_MS
        val solid = input.inputs.concepts
            .filter { !it.isDismissed && it.state == LearningMasteryState.STRONG && it.updatedAt >= since }
            .sortedByDescending { it.updatedAt }
        if (solid.isEmpty()) return null
        return LastNight(count = solid.size, names = solid.take(LAST_NIGHT_NAMES).map { it.name })
    }

    /** Exams from the goals, soonest first, with each course's readiness from the home's course rows. */
    private fun exams(input: MainHomeInput): List<ExamTile> {
        val courses: Map<String, HomeCourse> = input.home.courses.associateBy { it.id }
        return input.inputs.brief?.upcomingExams.orEmpty()
            .sortedBy { it.daysRemaining }
            .map { e ->
                val course = e.goal.notebookId?.let { courses[it] }
                ExamTile(
                    courseId = e.goal.notebookId,
                    title = course?.name ?: e.goal.title,
                    daysLeft = e.daysRemaining,
                    readiness = course?.progress ?: 0f
                )
            }
    }

    private fun evening(input: MainHomeInput, base: Base): EveningContent {
        val sky = input.study.sky
        val shining = sky.count(StarState.SHINING)
        val dimming = sky.count(StarState.WORTH_A_LOOK)
        val exams = exams(input)
        val comet = exams.firstOrNull { it.daysLeft in 0..EXAM_COMET_DAYS }?.let { ExamComet("${it.title} exam · ${daysPhrase(it.daysLeft)}") }
        return EveningContent(
            shining = shining,
            dimming = dimming,
            sky = sky,
            comet = comet,
            path = tonightPath(input, dimming),
            lectures = lecturesToday(input, base.courses),
            upcoming = exams.take(UPCOMING_EXAMS)
        )
    }

    /** The evening's path: bring back the dimming ideas, finish the lesson in progress, explain one nearly-solid idea. */
    internal fun tonightPath(input: MainHomeInput, dimming: Int): TonightPath {
        val steps = mutableListOf<PathStep>()
        if (dimming > 0) {
            val minutes = RoundComposer.estimateMinutes(dimming.coerceAtMost(RoundComposer.MAX_ITEMS))
            steps += PathStep(
                kind = PathKind.BRING_BACK,
                title = "Bring back $dimming dimming ${if (dimming == 1) "idea" else "ideas"}",
                detail = "${mixNote(input.inputs.brief?.dueReviews.orEmpty().take(dimming))} · $minutes min",
                minutes = minutes,
                noteId = null
            )
        }
        input.home.continueLesson?.let { lesson ->
            val minutes = remainingMinutes(lesson)
            steps += PathStep(
                kind = PathKind.FINISH_LESSON,
                title = "Finish ${lesson.title}",
                detail = "${lesson.stoppedAt ?: "Pick up where you stopped"} · $minutes min",
                minutes = minutes,
                noteId = lesson.noteId
            )
        }
        nearlySolid(input)?.let { (concept, noteId) ->
            steps += PathStep(
                kind = PathKind.EXPLAIN_ALOUD,
                title = "Explain ${concept.name} aloud",
                detail = "The idea you nearly have · $NEARLY_SOLID_MINUTES min",
                minutes = NEARLY_SOLID_MINUTES,
                noteId = noteId
            )
        }
        val chosen = steps.take(TONIGHT_STEPS)
        val total = chosen.sumOf { it.minutes }
        return TonightPath(
            steps = chosen,
            minutes = total,
            doneBy = if (chosen.isEmpty()) null else input.format.time(input.now + total * 60_000L)
        )
    }

    private fun remainingMinutes(lesson: HomeLesson): Int {
        val left = (1f - lesson.progress.coerceIn(0f, 1f)) * FULL_LESSON_MINUTES
        return left.roundToInt().coerceAtLeast(MIN_LESSON_MINUTES)
    }

    /** "Mixed: 3 worked problems, 2 explain-why, 2 recall", from the due reviews' activity types. */
    internal fun mixNote(reviews: List<LearningRepository.DueReviewItem>): String {
        val worked = reviews.count { it.activity.type in WORKED_TYPES }
        val explain = reviews.count { it.activity.type in EXPLAIN_TYPES }
        val recall = reviews.size - worked - explain
        val parts = buildList {
            if (worked > 0) add("$worked worked ${if (worked == 1) "problem" else "problems"}")
            if (explain > 0) add("$explain explain-why")
            if (recall > 0) add("$recall recall")
        }
        return if (parts.isEmpty()) "Mixed practice" else "Mixed: " + parts.joinToString(", ")
    }

    private val WORKED_TYPES = setOf(LearningActivityType.WORKED_PROBLEM, LearningActivityType.APPLICATION, LearningActivityType.CODE_TRACE, LearningActivityType.JOURNAL_ENTRY)
    private val EXPLAIN_TYPES = setOf(LearningActivityType.EXPLAIN_WHY, LearningActivityType.TEACH_BACK, LearningActivityType.ARGUE)

    /** An idea the learner is getting there with, and the lesson it came from. Newest first. */
    private fun nearlySolid(input: MainHomeInput): Pair<LearningConcept, String>? {
        val sessions = input.inputs.sessions.associateBy { it.id }
        return input.inputs.concepts
            .asSequence()
            .filter { !it.isDismissed && SkyLayout.starStateFor(it.state) == StarState.GROWING }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { c -> sessions[c.sessionId]?.let { c to it.noteId } }
            .firstOrNull()
    }

    private fun lecturesToday(input: MainHomeInput, courses: List<CourseRef>): List<ClassLecture> {
        val today = Instant.ofEpochMilli(input.now).atZone(input.zone).toLocalDate()
        val concepts = input.inputs.concepts.filter { !it.isDismissed }.groupBy { it.sessionId }
        return input.inputs.lectures
            .filter { Instant.ofEpochMilli(it.updatedAt).atZone(input.zone).toLocalDate() == today }
            .sortedByDescending { it.updatedAt }
            .take(CLASS_LECTURES)
            .map { l ->
                val ideas = l.sessionId?.let { concepts[it] }.orEmpty()
                ClassLecture(
                    noteId = l.noteId,
                    isLesson = l.sessionId != null,
                    courseCode = l.notebookId?.let { id -> courses.firstOrNull { it.id == id }?.code },
                    title = l.title,
                    timeLabel = input.format.time(l.updatedAt),
                    durationLabel = if (l.hasRecording && l.durationSeconds > 0) StudyFormat.durationLabel(l.durationSeconds * 1000) else null,
                    ideaCount = ideas.size,
                    stressedCount = ideas.count { !it.emphasis.isNullOrBlank() },
                    ready = l.conceptCount > 0 || l.activityCount > 0
                )
            }
    }

    internal fun daysPhrase(days: Int): String = when {
        days <= 0 -> "today"
        days == 1 -> "1 day"
        else -> "$days days"
    }
}
