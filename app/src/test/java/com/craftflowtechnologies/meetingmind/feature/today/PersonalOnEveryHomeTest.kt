package com.craftflowtechnologies.meetingmind.feature.today

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.identity.AppIdentity
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.feature.personal.LocalPersonalNav
import com.craftflowtechnologies.meetingmind.feature.personal.PersonalNav
import com.craftflowtechnologies.meetingmind.feature.today.home.CalmHome
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A home other than Personal's still offers Personal: its card and a place in the quick-access row. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class PersonalOnEveryHomeTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: MeetMindDatabase

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        MeetMindDatabase.setInstanceForTest(db)
    }
    @After fun tearDown() { MeetMindDatabase.setInstanceForTest(null); db.close() }

    private val went = mutableListOf<String>()
    private val nav = PersonalNav(
        onAnswerAloud = { went += "answer" }, onOpenNote = { went += "note" }, onOpenSeedJar = { went += "jar" },
        onCaptureIdea = { went += "idea" }, onOpenSky = {}, onOpenPractices = {}, onBack = {}, onOpenGarden = { went += "garden" }
    )

    private fun calm(spaces: Set<NotebookSpace>) {
        val vm = TodayViewModel(ApplicationProvider.getApplicationContext())
        compose.setContent {
            MeetMindTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalPersonalNav provides nav, LocalAppIdentity provides AppIdentity(spaces = spaces),
                    // The companion's frame clock never lets Compose go idle in tests (agents/TESTING.md, gotcha 2).
                    com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion provides true,
                    com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas provides true
                ) {
                    CalmHome(
                        today = vm, onRecord = {}, onNewNote = {}, onImport = {}, onSearch = {}, onOpenInbox = {}, onOpenNote = {}, onOpenProcessing = {},
                        onOpenFaith = {}, onOpenWork = {}, onOpenDevotional = {}, onOpenPrayer = {}, onOpenWord = {}, onOpenTestimonies = {},
                        onOpenCircles = {}, onOpenStories = {}, onCustomize = {}, onNavigateBottomNav = {}
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun `the Calm home shows the Personal card and a Personal shortcut`() {
        calm(NotebookSpace.entries.toSet())
        compose.onNodeWithText("Personal").performClick()
        compose.onNodeWithTag("calm_home").performScrollToNode(hasTestTag("personal_card"))
        compose.onNodeWithTag("personal_card_idea").performClick()
        compose.onNodeWithTag("personal_card_question").performClick()
        assertEquals(listOf("garden", "idea", "answer"), went)
    }

    @Test fun `with Personal turned off, no home shows it`() {
        calm(setOf(NotebookSpace.WORK, NotebookSpace.FAITH))
        compose.onNodeWithTag("personal_card").assertDoesNotExist()
        compose.onNodeWithText("Personal").assertDoesNotExist()
    }
}
