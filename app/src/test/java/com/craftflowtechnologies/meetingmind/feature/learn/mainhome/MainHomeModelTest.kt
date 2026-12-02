package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.model.LearningActivity
import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType
import com.craftflowtechnologies.meetingmind.core.model.LearningConcept
import com.craftflowtechnologies.meetingmind.core.model.LearningMasteryState
import com.craftflowtechnologies.meetingmind.core.model.ReviewSchedule
import com.craftflowtechnologies.meetingmind.core.repository.LearningRepository
import com.craftflowtechnologies.meetingmind.feature.learn.ContinueLesson
import com.craftflowtechnologies.meetingmind.feature.learn.RoundSummary
import com.craftflowtechnologies.meetingmind.feature.learn.SkyState
import com.craftflowtechnologies.meetingmind.feature.learn.SkyStar
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StudyHomeState
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeBuilder
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningInputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The Learn home's builder, on a pinned clock: modes, the morning, tonight's path, the evening and set-up. */
class MainHomeModelTest {

    private val zone = ZoneId.of("UTC")
    private val wednesday = LocalDate.of(2026, 12, 2)
    private val iso = wednesday.dayOfWeek.value
    private fun at(hour: Int, minute: Int = 0): Long = wednesday.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    private val format = LearningFakes.format
    private val minute = 60_000L
    private val day = 86_400_000L

    private val bioc = LearningFakes.course(id = "c-bioc", name = "Biochemistry", code = "BIOC 201", sessionIds = listOf("s1"))
    private val stat = LearningFakes.course(id = "c-stat", name = "Statistics", code = "STAT 110")

    private fun star(id: String, state: StarState) = SkyStar(conceptId = id, label = id, star = state, x = 0.5f, y = 0.5f)

    private fun sky(shining: Int = 0, dimming: Int = 0): SkyState {
        val stars = List(shining) { star("sh$it", StarState.SHINING) } + List(dimming) { star("dim$it", StarState.WORTH_A_LOOK) }
        return SkyState(stars, emptyList(), stars.size)
    }

    private fun study(
        sky: SkyState = SkyState.Empty,
        round: RoundSummary? = null,
        continueLesson: ContinueLesson? = null
    ) = StudyHomeState(
        loading = false,
        round = round,
        sky = sky,
        continueLesson = continueLesson,
        studiedDays = listOf(true, true, false, false, false, false, false),
        todayIndex = 2,
        companionLine = "Test line",
        hasAnyLesson = true
    )

    private fun inputs(
        courses: List<LearningRepository.LearningCourse> = listOf(bioc, stat),
        lectures: List<LearningRepository.LectureNoteSummary> = emptyList(),
        concepts: List<LearningConcept> = emptyList(),
        exams: List<Pair<com.craftflowtechnologies.meetingmind.core.model.LearningGoal, Int>> = emptyList(),
        dueReviews: List<LearningRepository.DueReviewItem> = emptyList()
    ): LearningInputs {
        val brief = LearningFakes.brief(*exams.toTypedArray()).copy(dueReviews = dueReviews)
        return LearningInputs(
            courses = courses,
            lectures = lectures,
            sessions = listOf(LearningFakes.session("s1", "n1", "Metabolism I", "Biochemistry")),
            concepts = concepts,
            brief = if (exams.isEmpty() && dueReviews.isEmpty()) null else brief
        )
    }

    private fun build(
        now: Long,
        study: StudyHomeState = study(),
        inputs: LearningInputs = inputs(),
        timetable: ClassTimetable = emptyMap(),
        events: List<CalendarEvent> = emptyList(),
        calendarGranted: Boolean = events.isNotEmpty(),
        warmUps: Map<String, List<LearningActivity>> = emptyMap()
    ): MainHomeState {
        val home = LearningHomeBuilder.build(study, inputs, now, format)
        return MainHomeBuilder.build(
            MainHomeInput(
                now = now, zone = zone, study = study, home = home, inputs = inputs,
                timetable = timetable, calendarEvents = events, calendarGranted = calendarGranted,
                warmUpActivities = warmUps, format = format
            )
        )
    }

    private fun activity(id: String, type: LearningActivityType, prompt: String, expected: String, options: List<String> = emptyList()) =
        LearningActivity(
            id = id, sessionId = "s1", type = type, prompt = prompt, expectedAnswer = expected,
            options = options, createdAt = 1L, updatedAt = 1L
        )

    private fun concept(id: String, state: LearningMasteryState, updatedAt: Long, name: String = id) =
        LearningFakes.concept(id, "s1", state).copy(name = name, updatedAt = updatedAt)

    private fun dueItem(type: LearningActivityType): LearningRepository.DueReviewItem {
        val a = activity("a-$type", type, "p", "e")
        return LearningRepository.DueReviewItem(
            schedule = ReviewSchedule(id = "r-$type", activityId = a.id, sessionId = "s1", dueAt = 1L, createdAt = 1L, updatedAt = 1L),
            activity = a,
            concept = null,
            session = LearningFakes.session("s1", "n1", "Metabolism I")
        )
    }

    // ── modes ───────────────────────────────────────────────────────────────────────

    @Test fun mode_follows_the_clock() {
        assertEquals(MainHomeMode.EVENING, modeFor(4, hasCourses = true, hasLectures = true))
        assertEquals(MainHomeMode.MORNING, modeFor(5, hasCourses = true, hasLectures = true))
        assertEquals(MainHomeMode.MORNING, modeFor(15, hasCourses = true, hasLectures = true))
        assertEquals(MainHomeMode.EVENING, modeFor(16, hasCourses = true, hasLectures = true))
        assertEquals(MainHomeMode.EVENING, modeFor(0, hasCourses = true, hasLectures = true))
    }

    @Test fun first_day_is_no_courses_and_no_lectures_at_any_hour() {
        assertEquals(MainHomeMode.FIRST_DAY, modeFor(9, hasCourses = false, hasLectures = false))
        assertEquals(MainHomeMode.FIRST_DAY, modeFor(21, hasCourses = false, hasLectures = false))
        assertEquals(MainHomeMode.MORNING, modeFor(9, hasCourses = true, hasLectures = false))
        val state = build(at(9), inputs = inputs(courses = emptyList()))
        assertEquals(MainHomeMode.FIRST_DAY, state.mode)
        assertNotNull(state.firstDay)
        assertNull(state.morning)
        assertNull(state.evening)
    }

    @Test fun first_day_reports_calendar_and_course_times_set() {
        val state = build(
            at(9),
            inputs = inputs(courses = emptyList()),
            timetable = mapOf("c-bioc" to listOf(WeeklySlot(iso, 540, 600))),
            calendarGranted = true
        )
        assertTrue(state.firstDay!!.calendarOn)
        // Times for a course the learner has not created are not counted.
        assertEquals(0, state.firstDay!!.timetableCourses)
    }

    @Test fun day_line_counts_today_s_classes_in_the_morning() {
        val timetable = mapOf("c-bioc" to listOf(WeeklySlot(iso, 540, 600, "Hall B")))
        val state = build(at(8, 35), timetable = timetable)
        assertEquals(MainHomeMode.MORNING, state.mode)
        assertTrue(state.dayLine, state.dayLine.endsWith("· 1 class"))
        assertEquals("Test line", state.companionLine)
        assertEquals(listOf(true, true, false, false, false, false, false), state.studiedDays)
    }

    // ── morning ─────────────────────────────────────────────────────────────────────

    @Test fun next_class_starts_in_minutes_with_its_place() {
        val timetable = mapOf("c-bioc" to listOf(WeeklySlot(iso, 540, 600, "Hall B")))
        val m = build(at(8, 35), timetable = timetable).morning!!
        assertEquals("c-bioc", m.next!!.courseId)
        assertEquals(25, m.startsInMinutes)
        assertFalse(m.nextInProgress)
        assertEquals("Hall B", m.next!!.place)
    }

    @Test fun next_class_in_progress_has_no_countdown() {
        val timetable = mapOf("c-bioc" to listOf(WeeklySlot(iso, 540, 600, "Hall B")))
        val m = build(at(9, 20), timetable = timetable).morning!!
        assertTrue(m.nextInProgress)
        assertNull(m.startsInMinutes)
    }

    @Test fun finished_classes_are_not_next() {
        val timetable = mapOf("c-bioc" to listOf(WeeklySlot(iso, 540, 600)))
        val m = build(at(11), timetable = timetable).morning!!
        assertNull(m.next)
        assertEquals(1, m.classes.size)
    }

    @Test fun calendar_event_for_a_course_adds_the_class_when_permission_is_granted() {
        val event = CalendarEvent(
            eventId = 1L, begin = at(14), end = at(15), title = "Statistics lecture", location = "Room 4",
            allDay = false, calendarName = "Uni", color = null
        )
        val m = build(at(8), events = listOf(event), calendarGranted = true).morning!!
        assertEquals(listOf("c-stat"), m.classes.map { it.courseId })
        assertEquals("Room 4", m.classes[0].place)
    }

    @Test fun warm_up_prefers_worked_problems_and_offers_choices() {
        val timetable = mapOf("c-bioc" to listOf(WeeklySlot(iso, 540, 600)))
        val acts = listOf(
            activity("rec", LearningActivityType.RECALL, "Define Km", "The substrate concentration at half Vmax"),
            activity(
                "wp", LearningActivityType.WORKED_PROBLEM, "When [S] equals Km, how fast does the reaction run?",
                "½ Vmax", options = listOf("¼ Vmax", "½ Vmax", "Vmax")
            )
        )
        val warm = build(at(8, 35), timetable = timetable, warmUps = mapOf("c-bioc" to acts)).morning!!.warmUp!!
        assertEquals("BIOC 201", warm.courseLabel)
        assertEquals(listOf("wp", "rec"), warm.questions.map { it.activityId })
        assertEquals(listOf("¼ Vmax", "½ Vmax", "Vmax"), warm.questions[0].options)
        assertTrue(warm.questions[1].options.isEmpty())
    }

    @Test fun no_warm_up_without_lecture_activities() {
        assertNull(build(at(8)).morning!!.warmUp)
    }

    @Test fun bring_back_tile_and_exam_readiness_come_from_the_round_and_the_goals() {
        val goal = LearningFakes.goal("g1", "c-bioc", examInDays = 9)
        val concepts = listOf(
            concept("k1", LearningMasteryState.STRONG, updatedAt = at(7)),
            concept("k2", LearningMasteryState.NEW, updatedAt = at(7))
        )
        val state = build(
            at(8),
            study = study(round = RoundSummary(dueCount = 12, minutes = 9, sourceTitles = emptyList())),
            inputs = inputs(concepts = concepts, exams = listOf(goal to 9))
        )
        val m = state.morning!!
        assertEquals(BringBack(count = 12, minutes = 9), m.bringBack)
        assertEquals(9, m.exam!!.daysLeft)
        assertEquals(0.5f, m.exam!!.readiness, 0.001f)
        assertEquals("c-bioc", m.exam!!.courseId)
    }

    @Test fun last_night_counts_ideas_that_became_solid_recently() {
        val concepts = listOf(
            concept("new-solid", LearningMasteryState.STRONG, updatedAt = at(8) - 3 * 3_600_000L, name = "Km"),
            concept("old-solid", LearningMasteryState.STRONG, updatedAt = at(8) - 3 * day, name = "Vmax")
        )
        val night = build(at(8), inputs = inputs(concepts = concepts)).morning!!.lastNight!!
        assertEquals(1, night.count)
        assertEquals(listOf("Km"), night.names)
    }

    // ── evening ─────────────────────────────────────────────────────────────────────

    @Test fun evening_sky_counts_shining_and_dimming_ideas() {
        val e = build(at(20), study = study(sky = sky(shining = 46, dimming = 7))).evening!!
        assertEquals(46, e.shining)
        assertEquals(7, e.dimming)
    }

    @Test fun exam_within_fourteen_days_is_a_labelled_comet() {
        val soon = LearningFakes.goal("g1", "c-bioc", examInDays = 9)
        val later = LearningFakes.goal("g2", "c-stat", examInDays = 16)
        val withComet = build(at(20), inputs = inputs(exams = listOf(soon to 9))).evening!!
        assertEquals("Biochemistry exam · 9 days", withComet.comet!!.label)
        assertNull(build(at(20), inputs = inputs(exams = listOf(later to 16))).evening!!.comet)
    }

    @Test fun tonight_path_brings_back_dimming_ideas_with_a_mixed_note() {
        val reviews = listOf(
            dueItem(LearningActivityType.WORKED_PROBLEM),
            dueItem(LearningActivityType.APPLICATION),
            dueItem(LearningActivityType.EXPLAIN_WHY),
            dueItem(LearningActivityType.RECALL)
        )
        val state = build(
            at(20),
            study = study(sky = sky(dimming = 7)),
            inputs = inputs(dueReviews = reviews)
        )
        val first = state.evening!!.path.steps.first()
        assertEquals(PathKind.BRING_BACK, first.kind)
        assertEquals("Bring back 7 dimming ideas", first.title)
        assertEquals("Mixed: 2 worked problems, 1 explain-why, 1 recall · 6 min", first.detail)
        assertEquals(6, first.minutes)
    }

    @Test fun tonight_path_finishes_the_lesson_in_progress_with_remaining_minutes() {
        val lesson = ContinueLesson(
            sessionId = "s1", title = "Enzyme inhibition", courseName = "Biochemistry",
            stoppedAt = "2 · Inhibition", progress = 0.66f
        )
        val path = build(at(20), study = study(continueLesson = lesson)).evening!!.path
        val step = path.steps.single { it.kind == PathKind.FINISH_LESSON }
        assertEquals("Finish Enzyme inhibition", step.title)
        assertEquals("n1", step.noteId)
        assertEquals(10, step.minutes) // a third of 30 minutes is left
    }

    @Test fun tonight_path_explains_one_nearly_solid_idea_aloud() {
        val nearly = concept("ci", LearningMasteryState.DEVELOPING, updatedAt = at(19), name = "competitive inhibition")
        val path = build(at(20), inputs = inputs(concepts = listOf(nearly))).evening!!.path
        val step = path.steps.single { it.kind == PathKind.EXPLAIN_ALOUD }
        assertEquals("Explain competitive inhibition aloud", step.title)
        assertEquals("n1", step.noteId)
        assertEquals(3, step.minutes)
    }

    @Test fun tonight_path_totals_minutes_and_ends_when_started_now() {
        val lesson = ContinueLesson(sessionId = "s1", title = "Enzyme inhibition", courseName = null, stoppedAt = null, progress = 0f)
        val path = build(at(20), study = study(sky = sky(dimming = 7), continueLesson = lesson)).evening!!.path
        assertEquals(path.steps.sumOf { it.minutes }, path.minutes)
        assertEquals(format.time(at(20) + path.minutes * minute), path.doneBy)
    }

    @Test fun tonight_path_is_empty_when_nothing_is_due_or_started() {
        val path = build(at(20)).evening!!.path
        assertTrue(path.steps.isEmpty())
        assertNull(path.doneBy)
    }

    @Test fun lectures_from_today_show_stressed_moments_and_readiness() {
        val lecture = LearningFakes.lecture(
            noteId = "n1", title = "Enzyme kinetics", sessionId = "s1", notebookId = "c-bioc",
            updatedAt = at(10, 5), concepts = 6, activities = 4, durationSeconds = 48 * 60L
        )
        val stressed = listOf(
            concept("a", LearningMasteryState.NEW, updatedAt = 1L).copy(emphasis = "Exam: km"),
            concept("b", LearningMasteryState.NEW, updatedAt = 1L).copy(emphasis = "Note this"),
            concept("c", LearningMasteryState.NEW, updatedAt = 1L)
        )
        val lectures = build(at(20), inputs = inputs(lectures = listOf(lecture), concepts = stressed)).evening!!.lectures
        assertEquals(1, lectures.size)
        assertEquals("BIOC 201", lectures[0].courseCode)
        assertEquals(2, lectures[0].stressedCount)
        assertEquals(3, lectures[0].ideaCount)
        assertTrue(lectures[0].ready)
    }

    @Test fun coming_up_lists_the_two_nearest_exams() {
        val g1 = LearningFakes.goal("g1", "c-bioc", examInDays = 9)
        val g2 = LearningFakes.goal("g2", "c-stat", examInDays = 16)
        val g3 = LearningFakes.goal("g3", "c-bioc", examInDays = 30)
        val upcoming = build(at(20), inputs = inputs(exams = listOf(g3 to 30, g2 to 16, g1 to 9))).evening!!.upcoming
        assertEquals(listOf(9, 16), upcoming.map { it.daysLeft })
    }

    // ── helpers ─────────────────────────────────────────────────────────────────────

    @Test fun mix_note_names_the_kinds_of_practice() {
        assertEquals("Mixed practice", MainHomeBuilder.mixNote(emptyList()))
        assertEquals(
            "Mixed: 1 worked problem, 2 explain-why",
            MainHomeBuilder.mixNote(listOf(dueItem(LearningActivityType.WORKED_PROBLEM), dueItem(LearningActivityType.EXPLAIN_WHY), dueItem(LearningActivityType.TEACH_BACK)))
        )
    }

    @Test fun warm_up_needs_an_answerable_prompt() {
        val good = activity("ok", LearningActivityType.APPLICATION, "Work it", "42")
        val blank = activity("blank", LearningActivityType.APPLICATION, " ", "42")
        val dismissed = good.copy(id = "gone", isDismissed = true)
        val picked = MainHomeBuilder.pickWarmUpQuestions(listOf(blank, dismissed, good))
        assertEquals(listOf("ok"), picked.map { it.activityId })
    }
}
