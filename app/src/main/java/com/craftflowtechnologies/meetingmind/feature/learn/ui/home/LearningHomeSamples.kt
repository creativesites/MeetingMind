package com.craftflowtechnologies.meetingmind.feature.learn.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.craftflowtechnologies.meetingmind.feature.learn.RoundSummary
import com.craftflowtechnologies.meetingmind.feature.learn.SkyLink
import com.craftflowtechnologies.meetingmind.feature.learn.SkyState
import com.craftflowtechnologies.meetingmind.feature.learn.SkyStar
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StudyHomeState
import com.craftflowtechnologies.meetingmind.feature.learn.home.ExamWeek
import com.craftflowtechnologies.meetingmind.feature.learn.home.HomeCourse
import com.craftflowtechnologies.meetingmind.feature.learn.home.HomeLecture
import com.craftflowtechnologies.meetingmind.feature.learn.home.HomeLesson
import com.craftflowtechnologies.meetingmind.feature.learn.home.LectureKind
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeUiState
import com.craftflowtechnologies.meetingmind.feature.learn.home.PlanDayUi
import com.craftflowtechnologies.meetingmind.feature.learn.home.PlanItemUi
import com.craftflowtechnologies.meetingmind.feature.learn.home.SlippingIdeas
import com.craftflowtechnologies.meetingmind.feature.learn.home.TopicBar
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme

/**
 * Sample content for the Learning space home, from design/learning-homes/SpaceHome.dc.html,
 * SpaceExamWeek.dc.html and SpaceEmpty.dc.html. Shared by the previews below and by the screenshot and
 * behaviour tests.
 */
internal object LearningHomeSamples {

    /** An everyday day: the shelf, a lesson to resume, slipping ideas, and the lectures. */
    val everyday = LearningHomeUiState(
        study = StudyHomeState(
            loading = false,
            round = RoundSummary(dueCount = 7, minutes = 4, sourceTitles = listOf("Enzyme kinetics", "Bayes' rule")),
            sky = SkySamples.sky,
            studiedDays = listOf(true, true, false, true, true, false, false),
            todayIndex = 2,
            companionLine = "7 ideas are slipping. A quick round?",
            hasAnyLesson = true
        ),
        continueLesson = HomeLesson(
            noteId = "note-bio201-l7",
            title = "Enzyme kinetics and inhibition",
            courseName = "BIOC 201 · Lecture 7",
            stoppedAt = "2 · Competitive inhibition",
            progress = 0.6f,
            colorIndex = 0
        ),
        courses = listOf(
            HomeCourse(id = "bio201", code = "BIOC 201", name = "Biochemistry", solid = 12, total = 20, dueCount = 3, examInDays = null, colorIndex = 0),
            HomeCourse(id = "stat110", code = "STAT 110", name = "Statistics", solid = 8, total = 20, dueCount = 2, examInDays = 16, colorIndex = 1),
            HomeCourse(id = "psyc120", code = "PSYC 120", name = "Psychology", solid = 14, total = 18, dueCount = 0, examInDays = null, colorIndex = 2),
            HomeCourse(id = "arth101", code = "ARTH 101", name = "Art history", solid = 3, total = 20, dueCount = 2, examInDays = null, colorIndex = 3)
        ),
        lectures = listOf(
            HomeLecture("n-bio-kinetics", "Enzyme kinetics and inhibition", "BIOC 201 · Today · 48 min", isLesson = true, ready = true, kind = LectureKind.RECORDING),
            HomeLecture("n-stat-bayes", "Bayes' rule, visually", "STAT 110 · Today · video · 22 min", isLesson = true, ready = false, kind = LectureKind.VIDEO),
            HomeLecture("n-psyc-wm", "Working memory, Baddeley ch. 3", "PSYC 120 · Mon · slides", isLesson = false, ready = false, kind = LectureKind.SLIDES),
            HomeLecture("n-econ-supply", "Supply shocks", "ECON 101 · Mon · 52 min", isLesson = true, ready = true, kind = LectureKind.RECORDING),
            HomeLecture("n-chem-acids", "Acids and bases", "CHEM 110 · Today · 1 h 02 min", isLesson = true, ready = false, kind = LectureKind.RECORDING),
            HomeLecture("n-bio-cell", "Study note: cell signalling", "BIOC 201 · Sun · written", isLesson = false, ready = true, kind = LectureKind.SLIDES),
            HomeLecture("n-psyc-memory", "Memory models", "PSYC 120 · Fri · 40 min", isLesson = true, ready = true, kind = LectureKind.RECORDING)
        ),
        recent = emptyList(),
        slipping = SlippingIdeas(
            count = 7,
            names = listOf("Competitive inhibition", "Bayes' denominator", "Type II error"),
            minutes = 4
        ),
        planMinutes = 4
    )

    /** Exam week: BIOC 201's final in nine days. The ring, the topic bars and the days strip. */
    val examWeek = everyday.copy(
        continueLesson = null,
        slipping = null,
        examWeek = ExamWeek(
            courseId = "bio201",
            code = "BIOC 201",
            courseName = "Biochemistry",
            title = "final",
            daysLeft = 9,
            examDateLabel = "Thursday 11 Dec, 09:00",
            percent = 62,
            topics = listOf(TopicBar("Enzymes", 86), TopicBar("Membranes", 70), TopicBar("Metabolism I", 38)),
            days = listOf(
                PlanDayUi("Tue", "2", rest = false, light = false, today = true),
                PlanDayUi("Wed", "3", rest = false, light = false, today = false),
                PlanDayUi("Thu", "4", rest = false, light = false, today = false),
                PlanDayUi("Fri", "5", rest = true, light = false, today = false),
                PlanDayUi("Sat", "6", rest = false, light = false, today = false),
                PlanDayUi("Sun", "7", rest = true, light = false, today = false),
                PlanDayUi("Mon", "8", rest = false, light = false, today = false),
                PlanDayUi("Tue", "9", rest = false, light = false, today = false),
                PlanDayUi("Wed", "10", rest = false, light = true, today = false)
            ),
            todayMinutes = 26,
            todayItems = listOf(
                PlanItemUi("Metabolism I: past-paper section", review = true),
                PlanItemUi("Km and Vmax", review = false),
                PlanItemUi("Allosteric regulation", review = false)
            ),
            otherCourses = 3,
            otherDue = 12
        )
    )

    /** First use: an empty shelf, notes that look like lectures, and the three ways in. */
    val empty = LearningHomeUiState(
        study = StudyHomeState(loading = false, hasAnyLesson = false),
        courses = emptyList(),
        lectures = emptyList(),
        recent = emptyList(),
        notesLikeLectures = 3
    )
}

/** The mockup's sky (design/study/Main.dc.html): star positions and links, shared by the Learning home samples. */
internal object SkySamples {
    /** Star positions from the mockup's 352 x 190 box, as fractions. */
    private fun at(px: Float, py: Float) = px / 352f to py / 190f

    private fun star(id: String, label: String, state: StarState, p: Pair<Float, Float>) =
        SkyStar(id, label, state, p.first, p.second)

    val sky = SkyState(
        stars = listOf(
            star("km", "Km", StarState.SHINING, at(52f, 58f)),
            star("vmax", "Vmax", StarState.SHINING, at(110f, 40f)),
            star("inhibition", "Inhibition", StarState.SHINING, at(150f, 86f)),
            star("elasticity", "Elasticity", StarState.SHINING, at(280f, 92f)),
            star("supply", "Supply shock", StarState.SHINING, at(232f, 120f)),
            star("allostery", "Allostery", StarState.GROWING, at(96f, 118f)),
            star("demand", "Demand curve", StarState.GROWING, at(206f, 70f)),
            star("ph", "pH", StarState.GROWING, at(318f, 128f)),
            star("buffers", "Buffers", StarState.GROWING, at(60f, 150f)),
            star("rate", "Rate law", StarState.NEW, at(300f, 44f)),
            star("cofactors", "Cofactors", StarState.NEW, at(232f, 172f)),
            star("isotherms", "Isotherms", StarState.NEW, at(20f, 104f)),
            star("competitive", "Competitive", StarState.WORTH_A_LOOK, at(150f, 138f)),
            star("cooperativity", "Cooperativity", StarState.WORTH_A_LOOK, at(222f, 22f))
        ),
        links = listOf(
            SkyLink("km", "vmax"), SkyLink("vmax", "inhibition"),
            SkyLink("inhibition", "allostery"), SkyLink("allostery", "km"),
            SkyLink("inhibition", "demand"), SkyLink("demand", "elasticity"),
            SkyLink("supply", "elasticity"), SkyLink("elasticity", "ph")
        ),
        totalIdeas = 31
    )
}

@Preview(name = "Learning home, Paper", widthDp = 390, heightDp = 1900, showBackground = true)
@Composable
private fun LearningHomePreview() {
    MeetMindTheme(darkTheme = false) {
        LearningHomeScreen(state = LearningHomeSamples.everyday, cb = LearningHomeCallbacks())
    }
}

@Preview(name = "Learning home, Midnight", widthDp = 390, heightDp = 1900, showBackground = true)
@Composable
private fun LearningHomeDarkPreview() {
    MeetMindTheme(darkTheme = true) {
        LearningHomeScreen(state = LearningHomeSamples.everyday, cb = LearningHomeCallbacks())
    }
}

@Preview(name = "Learning home, exam week", widthDp = 390, heightDp = 1500, showBackground = true)
@Composable
private fun LearningHomeExamPreview() {
    MeetMindTheme(darkTheme = false) {
        LearningHomeScreen(state = LearningHomeSamples.examWeek, cb = LearningHomeCallbacks())
    }
}

@Preview(name = "Learning home, empty", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
private fun LearningHomeEmptyPreview() {
    MeetMindTheme(darkTheme = false) {
        LearningHomeScreen(state = LearningHomeSamples.empty, cb = LearningHomeCallbacks())
    }
}

