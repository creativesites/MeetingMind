package com.craftflowtechnologies.meetingmind.feature.today

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.setup.GuideLevel
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import com.craftflowtechnologies.meetingmind.feature.phoneai.PhoneAiGuideView
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home on day one: record up front, the local-AI guide under the greeting, getting started, and the tour. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class HomeStartTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: MeetMindDatabase
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        MeetMindDatabase.setInstanceForTest(db)
    }
    @After fun tearDown() { MeetMindDatabase.setInstanceForTest(null); db.close() }

    private fun settle() = repeat(12) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS)
        Thread.sleep(40); compose.waitForIdle()
    }

    @Test fun `a new person sees record first, what to set up, and first steps`() {
        val vm = TodayViewModel(app)
        var recorded = 0
        var setUp = 0
        val thinkingOnly = SetupGuide.compute(8f, { it == com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog.qwen25_1_5bInstruct.id })
        compose.setContent {
            MeetMindTheme { androidx.compose.runtime.CompositionLocalProvider(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas provides true, com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion provides true) {
                TodayScreen(vm, onOpenNote = {}, onOpenProcessing = {}, onRecord = { recorded++ }, onRecordType = {}, onRecordEvent = { _, _, _, _ -> },
                    onSearch = {}, onNavigateBottomNav = {},
                    phoneAiGuide = {
                        PhoneAiGuideView(
                            level = GuideLevel.CARD, setup = thinkingOnly, usage = UsageState(),
                            onOpen = {}, onGet = { setUp++ }, onLater = {}, onHideChip = {}, onOk = {}
                        )
                    })
            }}
        }
        settle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/home_new_user.png")
        compose.onNodeWithTag("home_record").performClick()
        // The guide says what this phone still needs (Hearing is missing: recordings have no transcript yet).
        compose.onNodeWithText("Get Hearing so recordings", substring = true)
        // YouTube notes and the spaces row sit above the guide, so it can start below the fold.
        compose.onNodeWithTag("today_list").performScrollToNode(hasTestTag("phone_ai_get"))
        compose.onNodeWithTag("phone_ai_get").performClick()
        assertEquals(1, recorded); assertEquals(1, setUp)
        assertTrue(vm.gettingStarted.value?.isNew == true)
    }

    @Test fun `the tour spotlights record first, and finishing it is remembered`() {
        val vm = TodayViewModel(app)
        compose.setContent {
            MeetMindTheme { androidx.compose.runtime.CompositionLocalProvider(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas provides true, com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion provides true) {
                TodayScreen(vm, onOpenNote = {}, onOpenProcessing = {}, onRecord = {}, onRecordType = {}, onRecordEvent = { _, _, _, _ -> },
                    onSearch = {}, onNavigateBottomNav = {}, tourEnabled = true)
            }}
        }
        settle()
        compose.mainClock.advanceTimeBy(1500)
        settle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/home_tour_record.png")
        compose.onNodeWithTag("coach_next").performClick()
        settle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/home_tour_new.png")
        compose.onNodeWithTag("coach_skip").performClick()
        settle()
        // Skipping closes the tour at once; if it is still up, the tap never reached "Skip tour".
        compose.onAllNodesWithTag("coach_overlay").assertCountEquals(0)
        // The skip is saved on Dispatchers.IO and posts back to the paused looper; idle it until the save lands.
        runBlocking {
            var saved = false
            for (i in 0 until 100) {
                saved = UserPreferencesManager(app).preferencesFlow.first().tourCompleted
                if (saved) break
                org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
                Thread.sleep(50)
            }
            assertTrue("the tour closed but its completion was never saved (view model says ${vm.tourCompleted.value})", saved)
        }
    }
}
