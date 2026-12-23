package com.craftflowtechnologies.meetingmind.feature.world

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.feature.personal.StillFrame
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalEntry
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalShelf
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.JournalGladeScene
import com.craftflowtechnologies.meetingmind.feature.world.ui.JournalWorld
import com.craftflowtechnologies.meetingmind.feature.world.ui.LocalWorldEnabled
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldAction
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldCard
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldPlace
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The card over a place, the way to the classic screen and back, and what the journal shows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class WorldPlaceTest {
    @get:Rule val rule = createComposeRule()

    private fun show(world: Boolean = true, content: @Composable () -> Unit) = rule.setContent {
        StillFrame(false) { CompositionLocalProvider(LocalWorldEnabled provides world) { content() } }
    }

    @Test fun `everything here opens the classic screen, and World comes back`() {
        var tapped = 0
        show {
            WorldPlace("test", JournalGladeScene(), WorldCard("A place", "A line.", listOf(WorldAction("Do it", "do_it") { tapped++ })), onTap = {}) {
                Text("The classic screen")
            }
        }
        rule.onNodeWithText("A place").assertIsDisplayed()
        rule.onNodeWithText("The classic screen").assertDoesNotExist()
        rule.onNodeWithTag("do_it").performClick()
        assertEquals(1, tapped)
        rule.onNodeWithTag("world_everything").performClick()
        rule.onNodeWithText("The classic screen").assertIsDisplayed()
        rule.onNodeWithTag("world_return").performClick()
        rule.onNodeWithText("A place").assertIsDisplayed()
    }

    @Test fun `without the world only the classic screen shows`() {
        show(world = false) {
            WorldPlace("test", JournalGladeScene(), WorldCard("A place", ""), onTap = {}) { Text("The classic screen") }
        }
        rule.onNodeWithText("The classic screen").assertIsDisplayed()
        rule.onNodeWithTag("world_card").assertDoesNotExist()
    }

    private fun journalWorld(entries: List<JournalEntry>, opened: MutableList<String> = mutableListOf(), written: () -> Unit = {}) = show {
        JournalWorld(
            entries = entries, shelf = JournalShelf(), loaded = true, today = LocalDate.of(2026, 12, 23),
            onSpeak = {}, onWrite = written, onOpenPage = { opened += it }, onShelf = {}, onSearch = {}, onBack = {}
        ) { Text("The classic journal") }
    }

    private fun entry(id: String, day: Int, title: String, sealedUntil: LocalDate? = null) = JournalEntry(
        id = id, date = LocalDate.of(2026, 12, day), createdAt = day.toLong(), title = title, paragraphs = listOf("Words."), sealedUntil = sealedUntil
    )

    @Test fun `the glade names no page until the book is opened`() {
        val opened = mutableListOf<String>()
        journalWorld(listOf(entry("new", 22, "The new one"), entry("old", 20, "The old one")), opened)
        rule.onNodeWithText("The new one").assertDoesNotExist()
        rule.onNodeWithTag("world_book").performClick()
        rule.onNodeWithText("The new one").assertIsDisplayed()
        rule.onNodeWithTag("world_older").performClick()
        rule.onNodeWithText("The old one").assertIsDisplayed()
        rule.onNodeWithTag("world_read").performClick()
        assertEquals(listOf("old"), opened)
    }

    @Test fun `a sealed page keeps its title in the book`() {
        journalWorld(listOf(entry("s", 22, "Not yet", sealedUntil = LocalDate.of(2027, 6, 1))))
        rule.onNodeWithTag("world_book").performClick()
        rule.onNodeWithText("Sealed").assertIsDisplayed()
        rule.onNodeWithText("Not yet").assertDoesNotExist()
        rule.onNodeWithTag("world_inside").assertDoesNotExist()
    }

    @Test fun `an empty journal invites a first page`() {
        var written = 0
        journalWorld(emptyList(), written = { written++ })
        rule.onNodeWithTag("world_book").performClick()
        rule.onNodeWithText("Your first page is waiting").assertIsDisplayed()
        rule.onNodeWithTag("world_write").performClick()
        assertEquals(1, written)
    }
}
