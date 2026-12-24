package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.prayer.PrayStep
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerCare
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerGarden
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerWays
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class PrayAndWriteTest {
    @get:Rule val rule = createComposeRule()

    private fun garden() = PrayerGarden(File(ApplicationProvider.getApplicationContext<android.app.Application>().filesDir, "t${System.nanoTime()}/prayers.json"))

    @Test fun `there are ten ways and every passage they name is real`() {
        assertEquals(10, PrayerWays.all.size)
        assertEquals(10, PrayerWays.all.map { it.id }.toSet().size)
        PrayerWays.all.flatMap { it.steps }.filterIsInstance<PrayStep.Passage>()
            .forEach { assertNotNull(it.reference, ScriptureReferenceParser.parse(it.reference)) }
        assertEquals("for them", "for ${PrayerWays.fill("{who}", "")}")
        assertTrue(PrayerCare.needsHelp("I want to die"))
        assertFalse(PrayerCare.needsHelp("My mum's surgery on Friday"))
    }

    @Test fun `the garden keeps a name, then the answer`() {
        val g = garden()
        val p = g.add("For Mum", "For someone", 1L)
        g.answer(p.id, "She is home.")
        assertEquals("She is home.", g.all().single().answer)
        g.remove(p.id)
        assertTrue(g.all().isEmpty())
    }

    @Test fun `praying for someone plants a flower with their name and keeps nothing else typed`() {
        val g = garden()
        rule.setContent { MeetMindTheme { PrayWaysScreen(g, loadPassage = { null }, onRead = {}, onGarden = {}, onBack = {}) } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/pray_ways.png")
        rule.onNodeWithTag("way_someone").performScrollTo().performClick()
        rule.onNodeWithTag("way_write").performTextInput("Mum")
        rule.onNodeWithTag("way_next").performScrollTo().performClick()
        rule.onNodeWithText("Lord, you know Mum better than I do. You see what they need tonight.").assertIsDisplayed()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/pray_step.png")
        repeat(2) { rule.onNodeWithTag("way_next").performScrollTo().performClick() }
        rule.onNodeWithTag("way_hold").performScrollTo()
        rule.onNodeWithTag("way_hold").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.onNodeWithText("Amen.").assertIsDisplayed()
        assertEquals("For Mum", g.all().single().title)
    }

    @Test fun `words of danger stop the prayer and plant nothing`() {
        val g = garden()
        rule.setContent { MeetMindTheme { PrayWaysScreen(g, loadPassage = { null }, onRead = {}, onGarden = {}, onBack = {}, startWay = "give") } }
        rule.onNodeWithTag("way_write").performTextInput("I want to end my life")
        rule.onNodeWithTag("way_next").performScrollTo().performClick()
        rule.onNodeWithText(PrayerCare.MESSAGE).assertExists()
        assertTrue(g.all().isEmpty())
    }

    @Test fun `a written page keeps only the parts that were written`() {
        val count = Workflows.template(RecordingType.TESTIMONY).sections.size
        val answers = List(count) { if (it == 0) "No work since June" else if (it == 2) "It came" else "" }
        val blocks = writtenBlocks(RecordingType.TESTIMONY, "n", answers)
        assertEquals(setOf("situation", "what_happened"), blocks.map { it.sectionKey }.toSet())
        assertEquals("No work since June", writtenTitle(WriteKind.TESTIMONY, answers))
    }

    @Test fun `keeping a request saves it and offers the prayer list`() {
        var savedKind: WriteKind? = null
        rule.setContent { MeetMindTheme { WriteScreen(2, save = { k, _ -> savedKind = k; "id" }, onOpenNote = {}, onPrayerList = {}, onWall = {}, onCard = {}, onBack = {}) } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/write_pick.png")
        rule.onNodeWithTag("write_request").performScrollTo().performClick()
        rule.onNodeWithTag("write_field").performTextInput("Dad's knee")
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/write_page.png")
        rule.onNodeWithText("Keep it").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("See the list").assertExists()
        assertEquals(WriteKind.REQUEST, savedKind)
    }

    @Test fun `this month lists what was done and nothing from before`() {
        val zone = java.time.ZoneOffset.UTC
        val at = { d: java.time.LocalDate -> d.atStartOfDay(zone).toInstant().toEpochMilli() }
        val today = java.time.LocalDate.of(2026, 12, 20)
        val prayed = listOf(
            com.craftflowtechnologies.meetingmind.core.prayer.PrayedPrayer("a", "For Mum", "For someone", at(today.minusDays(2))),
            com.craftflowtechnologies.meetingmind.core.prayer.PrayedPrayer("b", "ACTS", "ACTS", at(today.minusMonths(1)))
        )
        assertEquals(listOf("For Mum"), com.craftflowtechnologies.meetingmind.core.faith.LookBack.thisMonth(emptyList(), prayed, today, zone).map { it.title })
    }

    @Test fun `only unticked steps are waiting to be lived out`() {
        val note = com.craftflowtechnologies.meetingmind.core.model.Note(id = "n", title = "Abide", workflow = RecordingType.SERMON, notebookId = null, createdAt = 1L, updatedAt = 1L, eventDate = null, pinned = false, isPrivate = false, status = com.craftflowtechnologies.meetingmind.core.model.NoteStatus.OPEN, answeredAt = null, metadata = emptyMap())
        fun step(id: String, text: String, done: Boolean) = com.craftflowtechnologies.meetingmind.core.model.NoteBlock(
            id, "n", 0, com.craftflowtechnologies.meetingmind.core.model.NoteBlockType.CHECKLIST,
            com.craftflowtechnologies.meetingmind.core.notes.RichText.plain(text), sectionKey = "my_response", checked = done)
        val left = com.craftflowtechnologies.meetingmind.core.faith.LookBack.toLive(note, listOf(step("1", "Ring Dad", false), step("2", "Rest", true)))
        assertEquals(listOf("Ring Dad"), left.map { it.block.content.text })
        var done = ""
        rule.setContent { MeetMindTheme { LookBackScreen(emptyList(), emptyList(), left, {}, {}, {}, { done = it.block.id }, {}) } }
        rule.onNodeWithTag("look_2").performClick()
        rule.onNodeWithTag("live_1").performClick()
        assertEquals("1", done)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/look_back.png")
    }

    @Test fun `a prayer time can be turned on from the short ways`() {
        var saved = com.craftflowtechnologies.meetingmind.core.faith.ReminderSettings()
        rule.setContent { MeetMindTheme { PrayWaysScreen(garden(), { null }, {}, {}, {}, reminders = saved, onReminders = { saved = it }) } }
        rule.onNodeWithTag("remind_evening").performScrollTo().performClick()
        assertEquals(setOf(com.craftflowtechnologies.meetingmind.core.faith.PrayerTime.EVENING), saved.prayerTimes)
    }
}
