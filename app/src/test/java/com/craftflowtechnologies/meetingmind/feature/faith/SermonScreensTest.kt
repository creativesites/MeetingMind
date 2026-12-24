package com.craftflowtechnologies.meetingmind.feature.faith

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.scene.Scene
import com.craftflowtechnologies.meetingmind.ai.scene.SceneMap
import com.craftflowtechnologies.meetingmind.ai.scene.SemanticActivity
import com.craftflowtechnologies.meetingmind.core.audio.AcousticActivity
import com.craftflowtechnologies.meetingmind.core.faith.SermonEntry
import com.craftflowtechnologies.meetingmind.core.faith.SermonRecord
import com.craftflowtechnologies.meetingmind.feature.faith.sermons.SermonList
import com.craftflowtechnologies.meetingmind.feature.faith.sermons.SermonPageScreen
import com.craftflowtechnologies.meetingmind.feature.faith.sermons.SermonsState
import com.craftflowtechnologies.meetingmind.feature.faith.sermons.SermonsViewModel
import com.craftflowtechnologies.meetingmind.feature.faith.sermons.bandShares
import com.craftflowtechnologies.meetingmind.feature.faith.sermons.saying
import com.craftflowtechnologies.meetingmind.feature.faith.sermons.unsure
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class SermonScreensTest {
    @get:Rule val rule = createComposeRule()

    private fun scene(a: Int, b: Int, what: SemanticActivity, confidence: Double = .9, langs: List<String> = emptyList()) =
        Scene(a * 60_000L, b * 60_000L, AcousticActivity.SPEECH, what, confidence, languages = langs)

    private val map = SceneMap(listOf(
        scene(0, 18, SemanticActivity.SONG), scene(18, 24, SemanticActivity.PRAYER, langs = listOf("Shona")),
        scene(24, 28, SemanticActivity.TESTIMONY, .4), scene(28, 70, SemanticActivity.SERMON, langs = listOf("Shona", "English"))
    ))
    private val records = listOf(
        SermonRecord(SermonEntry("a", "Abide in me", 1_766_000_000_000, church = "Living Waters", gathering = "Sunday service", preacher = "Pastor Moyo", reference = "John 15:1-11", book = "John", languages = listOf("Shona", "English")), "m1", null, map),
        SermonRecord(SermonEntry("b", "Good soil", 1_765_000_000_000, church = "Grace Chapel", gathering = "Midweek", preacher = "Ruth Daniels", reference = "Matthew 13:1-9", book = "Matthew"), "m2", null, null)
    )

    @Test fun `a correction is the person's and no longer asked about`() {
        val part = map.scenes[2]
        assertTrue(unsure(part))
        val changed = map.saying(part.startMs, SemanticActivity.ANNOUNCEMENT)
        assertEquals(SemanticActivity.ANNOUNCEMENT, changed.scenes[2].activity)
        assertEquals(Scene.BY_PERSON, changed.scenes[2].labelledBy)
        assertFalse(unsure(changed.scenes[2]))
        assertEquals(1f, bandShares(map).sumOf { it.second.toDouble() }.toFloat(), .001f)
    }

    @Test fun `the library lists sermons by church and opens one`() {
        val vm = SermonsViewModel(ApplicationProvider.getApplicationContext<Application>())
        var opened = ""
        rule.setContent { MeetMindTheme { SermonList(vm, SermonsState(records, loaded = true), onRecord = {}, onOpen = { opened = it }, onBack = {}) } }
        rule.onNodeWithText("Living Waters").assertIsDisplayed()
        rule.onNodeWithText("Grace Chapel").assertIsDisplayed()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/sermon_list.png")
        rule.onNodeWithTag("sermon_b").performClick()
        assertEquals("b", opened)
    }

    @Test fun `be still shows a verse and three ways on`() {
        var read = ""
        rule.setContent {
            CompositionLocalProvider(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion provides true) {
                MeetMindTheme { StillScreen(onRead = { read = it }, onPray = {}, onDone = {}, start = 0) }
            }
        }
        rule.onNodeWithText("Be still, and know that I am God.").assertIsDisplayed()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/still.png")
        rule.onNodeWithText("Read it").performClick()
        assertEquals("Psalm 46:10", read)
    }

    @Test fun `the verse board covers words and shows them again`() {
        val words = verseWords("Be still, and know that I am God.")
        val once = coverMore(words, emptySet(), 2)
        assertEquals(2, once.size)
        assertTrue(words.indexOf("still,") in once)
        assertEquals(words.indices.toSet(), coverMore(words, once, 100))
    }
}
