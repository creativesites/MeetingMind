package com.craftflowtechnologies.meetingmind.feature.today

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.feature.personal.DayDotUi
import com.craftflowtechnologies.meetingmind.feature.personal.DayState
import com.craftflowtechnologies.meetingmind.feature.personal.GardenPlantUi
import com.craftflowtechnologies.meetingmind.feature.personal.PersonalHomeData
import com.craftflowtechnologies.meetingmind.feature.personal.PersonalUiState
import com.craftflowtechnologies.meetingmind.feature.personal.RecentKind
import com.craftflowtechnologies.meetingmind.feature.personal.RecentUi
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.ui.theme.Appearance
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPhase
import com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Personal home: Today's frame with the day's question in the sky and the garden under it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2000dp-xxhdpi", sdk = [34])
class PersonalHomeStyleTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: MeetMindDatabase

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        MeetMindDatabase.setInstanceForTest(db)
    }
    @After fun tearDown() { MeetMindDatabase.setInstanceForTest(null); db.close() }

    private fun week(vararg s: DayState) = listOf("M", "T", "W", "T", "F", "S", "S").mapIndexed { i, l -> DayDotUi(l, s.getOrElse(i) { DayState.OFF }) }

    private val state = PersonalUiState(
        phase = GardenPhase.DAY, whenLine = "Wednesday morning", question = "What would make today feel well spent?", lights = 3, ideas = 2, loaded = true,
        plants = listOf(
            GardenPlantUi("a", "Protect the first hour", PlantLook(leaves = 3), false, false, false,
                week(DayState.KEPT, DayState.KEPT, DayState.TODAY), "2 days this week", "Weekdays", null, null, "", false)
        ),
        recent = listOf(RecentUi("j1", "What took more energy than it should have", "Journal", "Today 07:40", RecentKind.JOURNAL))
    )

    private class Taps { var answered = 0; val tended = mutableListOf<Pair<String, Boolean>>(); var opened: String? = null }

    private fun show(dark: Boolean, taps: Taps = Taps()) {
        val vm = TodayViewModel(ApplicationProvider.getApplicationContext())
        val data = PersonalHomeData(
            state = state, onAnswerAloud = { taps.answered++ }, onOpenGarden = {}, onOpenPractices = {}, onPlantNew = {},
            onTend = { id, d -> taps.tended += id to d }, onOpenSeedJar = {}, onOpenSky = {}, onOpenNote = { taps.opened = it }
        )
        compose.setContent {
            MeetMindTheme(darkTheme = dark, appearance = Appearance(homeStyle = HomeStyle.PERSONAL)) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas provides true,
                    com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion provides true
                ) {
                    TodayScreen(vm, onOpenNote = {}, onOpenProcessing = {}, onRecord = {}, onRecordType = {},
                        onRecordEvent = { _, _, _, _ -> }, onSearch = {}, onNavigateBottomNav = {}, personal = data)
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun `the question is in the sky and answers out loud`() {
        val taps = Taps()
        show(false, taps)
        compose.onNodeWithTag("hero_question_banner").assertIsDisplayed().performClick()
        assertEquals(1, taps.answered)
        compose.onNodeWithTag("hero_scripture_banner").assertDoesNotExist()
    }

    @Test fun `the garden sits under the hero, and tending and recent work from home`() {
        val taps = Taps()
        show(false, taps)
        compose.onNodeWithTag("today_list").performScrollToNode(hasTestTag("personal_home_section"))
        compose.onNodeWithTag("personal_tend_toggle_a").performClick()
        compose.onNodeWithTag("personal_recent_j1").performClick()
        assertEquals(listOf("a" to true), taps.tended)
        assertEquals("j1", taps.opened)
    }

    @Test fun personal_home_light() {
        show(false)
        compose.onRoot().captureRoboImage("src/test/screenshots/personal/home_style_light.png")
    }

    @Test fun personal_home_dark() {
        show(true)
        compose.onRoot().captureRoboImage("src/test/screenshots/personal/home_style_dark.png")
    }
}
