package com.craftflowtechnologies.meetingmind.feature.learn.home

import com.craftflowtechnologies.meetingmind.core.model.LearningMasteryState
import com.craftflowtechnologies.meetingmind.core.model.MeetingSource
import com.craftflowtechnologies.meetingmind.core.repository.LearningRepository
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeStyle
import com.craftflowtechnologies.meetingmind.feature.learn.StudyHomeState
import com.craftflowtechnologies.meetingmind.feature.learn.exam.ExamPlanner
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes.NOW
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes.brief
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes.concept
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes.course
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes.goal
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes.lecture
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes.session
import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType
import com.craftflowtechnologies.meetingmind.ui.theme.LearningShelfColors
import com.craftflowtechnologies.meetingmind.feature.learn.ui.home.continueLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Learning home's shelf, slipping ideas, exam week, lecture kinds and filters, and practice styles. Pure. */
class LearningShelfModelTest {

    private val day = 86_400_000L

    private fun inputs(
        courses: List<LearningRepository.LearningCourse> = emptyList(),
        lectures: List<LearningRepository.LectureNoteSummary> = emptyList(),
        sessions: List<com.craftflowtechnologies.meetingmind.core.model.LearningSession> = emptyList(),
        concepts: List<com.craftflowtechnologies.meetingmind.core.model.LearningConcept> = emptyList(),
        brief: LearningRepository.DailyCompanionBrief? = null
    ) = LearningInputs(courses, lectures, sessions, concepts, brief)

    private fun build(inputs: LearningInputs, study: StudyHomeState = StudyHomeState(loading = false, hasAnyLesson = true)) =
        LearningHomeBuilder.build(study, inputs, NOW, LearningFakes.format)

    /** A course made at [createdAt], so the shelf order is set by the test. */
    private fun madeAt(id: String, createdAt: Long, code: String = "", sessionIds: List<String> = emptyList(), due: Int = 0) =
        course(id, id.replaceFirstChar { it.uppercase() }, code = code, sessionIds = sessionIds, dueReviewCount = due)
            .let { it.copy(notebook = it.notebook.copy(createdAt = createdAt)) }

    // ---------------------------------------------------------------- shelf

    @Test fun `the shelf is in the order courses were made, and a spine keeps its colour when others change`() {
        val early = madeAt("bio", createdAt = 10, code = "BIO 201")
        val late = madeAt("stat", createdAt = 20, code = "STAT 110", due = 9)
        val state = build(inputs(courses = listOf(late, early)))

        assertEquals(listOf("bio", "stat"), state.courses.map { it.id })
        assertEquals(listOf(0, 1), state.courses.map { it.colorIndex })
        assertEquals(LearningShelfColors.at(0), LearningShelfColors.at(state.courses[0].colorIndex))
    }

    @Test fun `a spine colour wraps around the palette, so any position has one`() {
        assertEquals(LearningShelfColors.palette[0], LearningShelfColors.at(LearningShelfColors.palette.size))
        assertEquals(LearningShelfColors.palette.last(), LearningShelfColors.at(-1))
    }

    @Test fun `the spoken label names the course, its solid share and its exam`() {
        val home = HomeCourse(id = "bio", code = "BIO 201", name = "Biochemistry", solid = 5, total = 8, dueCount = 0, examInDays = 9)
        assertEquals("BIO 201 Biochemistry, 62 percent solid, exam in 9 days", home.spokenLabel)
        assertEquals(62, home.percentSolid)

        val noExam = home.copy(examInDays = null, code = null)
        assertEquals("Biochemistry, 62 percent solid", noExam.spokenLabel)

        val tomorrow = home.copy(examInDays = 1, solid = 0, total = 0)
        assertEquals("BIO 201 Biochemistry, 0 percent solid, exam in 1 day", tomorrow.spokenLabel)
    }

    @Test fun `a course with no ideas is zero percent solid, not a division by zero`() {
        val empty = HomeCourse(id = "x", code = null, name = "New", solid = 0, total = 0, dueCount = 0, examInDays = null)
        assertEquals(0, empty.percentSolid)
        assertEquals(0f, empty.progress, 0f)
    }

    @Test fun `the empty shelf is a shelf with no course and no lesson`() {
        assertTrue(build(inputs(), StudyHomeState(loading = false, hasAnyLesson = false)).shelfEmpty)
        assertFalse(build(inputs(courses = listOf(madeAt("bio", 1))), StudyHomeState(loading = false, hasAnyLesson = false)).shelfEmpty)
    }

    // ---------------------------------------------------------------- slipping

    @Test fun `slipping counts each dimming idea once, skips dismissed ones, and names the first three`() {
        val weak = listOf(
            concept("a", "s1", LearningMasteryState.NEEDS_REVIEW),
            concept("b", "s1", LearningMasteryState.NEEDS_REVIEW),
            concept("c", "s1", LearningMasteryState.NEEDS_REVIEW).copy(isDismissed = true),
            concept("d", "s1", LearningMasteryState.NEEDS_REVIEW),
            concept("e", "s1", LearningMasteryState.NEEDS_REVIEW)
        )
        val b = brief().copy(weakHighYieldConcepts = weak + weak.first())
        val state = build(inputs(brief = b), StudyHomeState(loading = false, hasAnyLesson = true, round = com.craftflowtechnologies.meetingmind.feature.learn.RoundSummary(dueCount = 4, minutes = 4, sourceTitles = emptyList())))

        val slipping = state.slipping
        assertEquals(4, slipping?.count)
        assertEquals(listOf("a", "b", "d"), slipping?.names)
        assertEquals(1, slipping?.more)
        assertEquals(4, slipping?.minutes)
    }

    @Test fun `no slipping ideas means no slipping card`() {
        assertNull(build(inputs(brief = brief())).slipping)
    }

    // ---------------------------------------------------------------- exam week

    @Test fun `an exam within fourteen days makes the home an exam week for the soonest course`() {
        val bio = madeAt("bio", 1, code = "BIO 201", sessionIds = listOf("s1"))
        val stat = madeAt("stat", 2, code = "STAT 110", sessionIds = listOf("s2"))
        val b = brief(goal("g-bio", "bio", 9) to 9, goal("g-stat", "stat", 3) to 3)
        val state = build(
            inputs(
                courses = listOf(bio, stat),
                sessions = listOf(session("s1", "n1", "A"), session("s2", "n2", "B")),
                concepts = listOf(
                    concept("a", "s1", LearningMasteryState.STRONG),
                    concept("b", "s1", LearningMasteryState.NEW),
                    concept("c", "s2", LearningMasteryState.STRONG)
                ),
                brief = b
            )
        )
        val exam = state.examWeek
        assertEquals("stat", exam?.courseId)
        assertEquals(3, exam?.daysLeft)
        assertEquals(100, exam?.percent)
        assertEquals(1, exam?.otherCourses)
    }

    @Test fun `an exam further away than fourteen days is not an exam week`() {
        val bio = madeAt("bio", 1, code = "BIO 201")
        val state = build(inputs(courses = listOf(bio), brief = brief(goal("g", "bio", 15) to 15)))
        assertNull(state.examWeek)
    }

    @Test fun `the exam week's days come from the exam plan, with a rest day dashed and the day before light`() {
        val bio = madeAt("bio", 1, code = "BIO 201", sessionIds = listOf("s1"))
        val examDays = 9
        val g = goal("g", "bio", examDays)
        val state = build(
            inputs(
                courses = listOf(bio),
                sessions = listOf(session("s1", "n1", "A")),
                // One idea: it lands on the first planned day, and the other days have nothing to do.
                concepts = listOf(concept("a", "s1", LearningMasteryState.NEW)),
                brief = brief(g to examDays)
            )
        )
        val plan = ExamPlanner.build(NOW, g.examDateMs, g.dailyMinutesTarget, listOf(com.craftflowtechnologies.meetingmind.feature.learn.exam.PlanIdea("a", LearningMasteryState.NEW)))
        val exam = state.examWeek!!

        assertEquals(plan.days.size, exam.days.size)
        assertEquals(examDays, exam.days.size)
        assertTrue(exam.days.first().today)
        assertFalse(exam.days.first().rest)
        assertTrue(exam.days.last().light)
        assertEquals(1, exam.days.count { !it.rest })
        assertEquals(plan.days.first().minutes, exam.todayMinutes)
        assertEquals(listOf("a"), exam.todayItems.map { it.name })
        assertTrue(exam.todayItems.single().review.not())
    }

    @Test fun `topic bars are the solid share of each lecture, in lecture order`() {
        val bio = madeAt("bio", 1, code = "BIO 201", sessionIds = listOf("s1", "s2"))
        val lectures = listOf(
            lecture("n1", "Enzymes", sessionId = "s1", notebookId = "bio", updatedAt = NOW - 2 * day),
            lecture("n2", "Membranes", sessionId = "s2", notebookId = "bio", updatedAt = NOW - day)
        )
        val state = build(
            inputs(
                courses = listOf(bio),
                lectures = lectures,
                sessions = listOf(session("s1", "n1", "A"), session("s2", "n2", "B")),
                concepts = listOf(
                    concept("a", "s1", LearningMasteryState.STRONG),
                    concept("b", "s1", LearningMasteryState.STRONG),
                    concept("c", "s1", LearningMasteryState.NEW),
                    concept("d", "s2", LearningMasteryState.LEARNING)
                ),
                brief = brief(goal("g", "bio", 5) to 5)
            )
        )
        assertEquals(listOf(TopicBar("Enzymes", 66), TopicBar("Membranes", 0)), state.examWeek?.topics)
    }

    // ---------------------------------------------------------------- lectures

    @Test fun `a lecture's kind follows where its recording came from, and a note with no recording is slides`() {
        assertEquals(LectureKind.RECORDING, lectureKindOf(MeetingSource.LOCAL_RECORDING))
        assertEquals(LectureKind.RECORDING, lectureKindOf(MeetingSource.IMPORTED_AUDIO))
        assertEquals(LectureKind.VIDEO, lectureKindOf(MeetingSource.YOUTUBE_VIDEO))
        assertEquals(LectureKind.VIDEO, lectureKindOf(MeetingSource.IMPORTED_VIDEO))
        assertEquals(LectureKind.SLIDES, lectureKindOf(null))
    }

    @Test fun `the filters keep only their kind, and All keeps everything`() {
        assertTrue(LectureFilter.ALL.accepts(LectureKind.VIDEO))
        assertTrue(LectureFilter.RECORDINGS.accepts(LectureKind.RECORDING))
        assertFalse(LectureFilter.RECORDINGS.accepts(LectureKind.VIDEO))
        assertTrue(LectureFilter.VIDEOS.accepts(LectureKind.VIDEO))
        assertFalse(LectureFilter.VIDEOS.accepts(LectureKind.SLIDES))
        assertTrue(LectureFilter.SLIDES.accepts(LectureKind.SLIDES))
        assertFalse(LectureFilter.SLIDES.accepts(LectureKind.RECORDING))
    }

    @Test fun `lectures are newest first, the first five are recent, and each carries its kind`() {
        val lectures = (1..7).map { i ->
            lecture("n$i", "Lecture $i", sessionId = "s$i", notebookId = null, updatedAt = NOW - i * day)
                .copy(source = if (i == 2) MeetingSource.YOUTUBE_VIDEO else MeetingSource.LOCAL_RECORDING)
        }
        val state = build(inputs(lectures = lectures))

        assertEquals((1..7).map { "Lecture $it" }, state.lectures.map { it.title })
        assertEquals(5, state.recent.size)
        assertEquals(LectureKind.VIDEO, state.lectures[1].kind)
        assertEquals(LectureKind.RECORDING, state.lectures[0].kind)
    }

    @Test fun `notes in lecture or research workflows with no lesson are offered for lessons`() {
        val notes = listOf(
            lecture("n1", "Cell membranes", sessionId = null, notebookId = null),
            lecture("n2", "Week 2 stats", sessionId = null, notebookId = null).copy(workflow = "RESEARCH"),
            lecture("n3", "Plain note", sessionId = null, notebookId = null).copy(workflow = "NOTE"),
            lecture("n4", "Has a lesson", sessionId = "s4", notebookId = null)
        )
        assertEquals(2, build(inputs(lectures = notes)).notesLikeLectures)
    }

    @Test fun `a lecture's status pill says Lesson, Making lesson, or Make lesson for a plain note`() {
        assertEquals("Lesson", HomeLecture("n", "t", "m", isLesson = true, ready = true).pillLabel)
        assertEquals("Making lesson…", HomeLecture("n", "t", "m", isLesson = true, ready = false).pillLabel)
        assertEquals("Make lesson", HomeLecture("n", "t", "m", isLesson = false, ready = false).pillLabel)
    }

    // ---------------------------------------------------------------- resume line and practice style

    @Test fun `the resume line reads the section, its title and the share through`() {
        assertEquals("Section 2 · Competitive inhibition · 60% through", continueLine("2 · Competitive inhibition", 60))
        assertEquals("Section 3 · 20% through", continueLine("3", 20))
        assertEquals("45% through", continueLine("   · ", 45))
        assertEquals("Not started yet", continueLine(null, 0))
    }

    @Test fun `each practice style takes its activity types, and past-paper takes them all`() {
        assertTrue(PracticeStyle.WORKED.accepts(LearningActivityType.WORKED_PROBLEM))
        assertFalse(PracticeStyle.WORKED.accepts(LearningActivityType.RECALL))
        assertTrue(PracticeStyle.EXPLAIN.accepts(LearningActivityType.EXPLAIN_WHY))
        assertTrue(PracticeStyle.EXPLAIN.accepts(LearningActivityType.ARGUE))
        assertTrue(PracticeStyle.EXPLAIN.accepts(LearningActivityType.APPLICATION))
        assertFalse(PracticeStyle.EXPLAIN.accepts(LearningActivityType.MULTIPLE_CHOICE))
        assertTrue(PracticeStyle.RECALL.accepts(LearningActivityType.MULTIPLE_CHOICE))
        assertTrue(PracticeStyle.RECALL.accepts(LearningActivityType.RECALL))
        LearningActivityType.entries.forEach { assertTrue(PracticeStyle.PAST_PAPER.accepts(it)) }
    }

    @Test fun `a practice style is read from its route parameter, and none or an unknown one is no style`() {
        assertEquals(PracticeStyle.PAST_PAPER, PracticeStyle.fromParam("past"))
        assertEquals(PracticeStyle.WORKED, PracticeStyle.fromParam("worked"))
        assertNull(PracticeStyle.fromParam(null))
        assertNull(PracticeStyle.fromParam("nonsense"))
    }
}
