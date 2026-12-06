package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType
import com.craftflowtechnologies.meetingmind.core.model.LearningMasteryState
import com.craftflowtechnologies.meetingmind.feature.learn.ContinueLesson
import com.craftflowtechnologies.meetingmind.feature.learn.RoundSummary
import com.craftflowtechnologies.meetingmind.feature.learn.SkyState
import com.craftflowtechnologies.meetingmind.feature.learn.SkyStar
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StudyHomeState
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFakes
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeBuilder
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningInputs
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFormat
import com.craftflowtechnologies.meetingmind.feature.learn.ui.LearnHarness
import com.craftflowtechnologies.meetingmind.core.model.LearningActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The Learn home style in light and dark: a class-day morning, the study night and the first day.
 * Writes build/outputs/roborazzi/mainhome_*.png. Sample data is built by the real builder on a pinned clock.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h1900dp-xxhdpi", sdk = [34])
class MainHomeShotsTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("UTC")
    private val wednesday = LocalDate.of(2026, 12, 2)
    private val iso = wednesday.dayOfWeek.value
    private fun at(hour: Int, minute: Int = 0): Long = wednesday.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    /** Clock wording as the phone shows it (9:40 PM), never raw milliseconds. */
    private val format = LearningFormat(
        time = { ms -> SimpleDateFormat("h:mm a", Locale.ENGLISH).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(Date(ms)) },
        day = { ms -> SimpleDateFormat("EEE d MMM", Locale.ENGLISH).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(Date(ms)) }
    )

    /** The same Learning data for both modes, so the morning tile and the evening ring agree. */
    private val shared = listOf(
        LearningFakes.concept("km", "s1", LearningMasteryState.STRONG).copy(name = "Km", updatedAt = at(7)),
        LearningFakes.concept("vmax", "s1", LearningMasteryState.STRONG).copy(name = "Vmax", updatedAt = at(7)),
        LearningFakes.concept("allo", "s1", LearningMasteryState.DEVELOPING),
        LearningFakes.concept("ci", "s1", LearningMasteryState.DEVELOPING).copy(name = "competitive inhibition", updatedAt = at(19))
    )

    private val bioc = LearningFakes.course("c-bioc", "Biochemistry", "BIOC 201", listOf("s1"))
    private val stat = LearningFakes.course("c-stat", "Statistics", "STAT 110")

    private fun star(id: String, state: StarState, x: Float, y: Float) = SkyStar(id, id, state, x, y)

    private fun sky(): SkyState {
        val stars = listOf(
            star("a", StarState.SHINING, 0.2f, 0.3f), star("b", StarState.SHINING, 0.3f, 0.5f),
            star("c", StarState.SHINING, 0.45f, 0.35f), star("d", StarState.GROWING, 0.6f, 0.55f),
            star("e", StarState.WORTH_A_LOOK, 0.75f, 0.3f), star("f", StarState.NEW, 0.85f, 0.6f)
        )
        return SkyState(stars, emptyList(), stars.size)
    }

    private fun study(sky: SkyState = SkyState.Empty, round: RoundSummary? = null, lesson: ContinueLesson? = null) = StudyHomeState(
        loading = false,
        round = round,
        sky = sky,
        continueLesson = lesson,
        studiedDays = listOf(true, true, false, false, false, false, false),
        todayIndex = 2,
        companionLine = "8 cards are due. A quick round?",
        hasAnyLesson = true
    )

    private fun state(
        now: Long,
        study: StudyHomeState,
        inputs: LearningInputs,
        timetable: ClassTimetable = emptyMap(),
        warm: Map<String, List<LearningActivity>> = emptyMap()
    ): MainHomeState {
        val home = LearningHomeBuilder.build(study, inputs, now, format)
        return MainHomeBuilder.build(
            MainHomeInput(now, zone, study, home, inputs, timetable, emptyList(), false, warm, format)
        )
    }

    private fun inputs(
        courses: List<com.craftflowtechnologies.meetingmind.core.repository.LearningRepository.LearningCourse> = listOf(bioc, stat),
        lectures: List<com.craftflowtechnologies.meetingmind.core.repository.LearningRepository.LectureNoteSummary> = emptyList(),
        concepts: List<com.craftflowtechnologies.meetingmind.core.model.LearningConcept> = emptyList(),
        exams: List<Pair<com.craftflowtechnologies.meetingmind.core.model.LearningGoal, Int>> = emptyList()
    ) = LearningInputs(
        courses = courses,
        lectures = lectures,
        sessions = listOf(LearningFakes.session("s1", "n1", "Metabolism I", "Biochemistry")),
        concepts = concepts,
        brief = if (exams.isEmpty()) null else LearningFakes.brief(*exams.toTypedArray())
    )

    private fun morningState(): MainHomeState {
        val concepts = shared
        val acts = listOf(
            LearningActivity(
                id = "wp", sessionId = "s1", type = LearningActivityType.WORKED_PROBLEM,
                prompt = "When [S] equals Km, how fast does the reaction run?", expectedAnswer = "½ Vmax",
                options = listOf("¼ Vmax", "½ Vmax", "Vmax"), createdAt = 1L, updatedAt = 1L
            )
        )
        val goal = LearningFakes.goal("g1", "c-bioc", examInDays = 8)
        return state(
            now = at(8, 35),
            study = study(round = RoundSummary(12, 9, emptyList())),
            inputs = inputs(concepts = concepts, exams = listOf(goal to 8)),
            timetable = mapOf(
                "c-bioc" to listOf(WeeklySlot(iso, 540, 600, "Hall B")),
                "c-stat" to listOf(WeeklySlot(iso, 660, 710, "Room 4"))
            ),
            warm = mapOf("c-bioc" to acts)
        )
    }

    private fun eveningState(): MainHomeState {
        val lesson = ContinueLesson("s1", "Enzyme inhibition", "Biochemistry", "2 · Inhibition", 0.66f)
        val lectures = listOf(
            LearningFakes.lecture("n1", "Enzyme kinetics and inhibition", "s1", "c-bioc", updatedAt = at(10, 5), concepts = 6, activities = 4, durationSeconds = 48 * 60L)
        )
        val concepts = shared
        val goals = listOf(
            LearningFakes.goal("g1", "c-bioc", examInDays = 9) to 9,
            LearningFakes.goal("g2", "c-stat", examInDays = 16) to 16
        )
        return state(
            now = at(20),
            study = study(sky = sky(), round = RoundSummary(7, 6, emptyList()), lesson = lesson),
            inputs = inputs(lectures = lectures, concepts = concepts, exams = goals)
        )
    }

    private fun shoot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            LearnHarness(dark = dark) { content() }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/mainhome_${name}_${if (dark) "dark" else "light"}.png")
    }

    @Test fun morning_light() = shoot("morning", dark = false) { MainHomeScreen(morningState(), MainHomeCallbacks()) }
    @Test fun morning_dark() = shoot("morning", dark = true) { MainHomeScreen(morningState(), MainHomeCallbacks()) }

    @Test fun evening_light() = shoot("evening", dark = false) { MainHomeScreen(eveningState(), MainHomeCallbacks()) }
    @Test fun evening_dark() = shoot("evening", dark = true) { MainHomeScreen(eveningState(), MainHomeCallbacks()) }

    private fun firstDayState() = state(at(9), study(), inputs(courses = emptyList()))

    private val firstDaySetup: @Composable () -> Unit = {
        FirstDaySetup(
            courses = listOf(CourseRef("c-bioc", "BIOC 201", "Biochemistry"), CourseRef("c-stat", "STAT 110", "Statistics")),
            calendarOn = false,
            timetableCourses = 0,
            callbacks = FirstDayCallbacks(
                onAddCourse = {}, onUseCalendar = {}, onAddByHand = {}, onMakeLesson = {}, onRecord = {}
            )
        )
    }

    @Test fun first_day_light() = shoot("firstday", dark = false) {
        MainHomeScreen(firstDayState(), MainHomeCallbacks(), setup = firstDaySetup)
    }
    @Test fun first_day_dark() = shoot("firstday", dark = true) {
        MainHomeScreen(firstDayState(), MainHomeCallbacks(), setup = firstDaySetup)
    }
}
