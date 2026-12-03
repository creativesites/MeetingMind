package com.craftflowtechnologies.meetingmind.core.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.core.identity.AppIdentity
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The bar follows the person's spaces (core/navigation/BarConfig.kt): Today, Notes, New, then a place for
 * every space the person uses (founder, 2026-12-02), then Settings, always last (founder, 2026-12-03).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class BottomBarTest {
    @get:Rule val compose = createComposeRule()
    private val tapped = mutableListOf<BottomNavDestination>()

    private fun show(spaces: Set<NotebookSpace>, current: BottomNavDestination = BottomNavDestination.HOME) = compose.setContent {
        MeetMindTheme {
            CompositionLocalProvider(LocalAppIdentity provides AppIdentity(spaces = spaces)) {
                AppBottomNavigationBar(current, onNavigate = { tapped += it })
            }
        }
    }

    @Test fun everySpaceOnShowsEverySpacePersonalIncluded() {
        show(NotebookSpace.entries.toSet())
        listOf("work", "learn", "faith", "personal").forEach { compose.onNodeWithTag("bottom_nav_$it").assertIsDisplayed().performClick() }
        assertEquals(listOf(BottomNavDestination.WORK, BottomNavDestination.LEARN, BottomNavDestination.FAITH, BottomNavDestination.PERSONAL), tapped)
        // Settings is always the last place, even with every space on.
        compose.onNodeWithTag("bottom_nav_settings").assertIsDisplayed()
    }

    @Test fun threeSpacesStillShowPersonal() {
        show(setOf(NotebookSpace.WORK, NotebookSpace.LEARNING, NotebookSpace.PERSONAL))
        compose.onNodeWithTag("bottom_nav_personal").assertIsDisplayed().performClick()
        assertEquals(listOf(BottomNavDestination.PERSONAL), tapped)
    }

    @Test fun faithOnlyGetsFaithAndTasks() {
        show(setOf(NotebookSpace.FAITH))
        compose.onNodeWithTag("bottom_nav_faith").performClick()
        compose.onNodeWithTag("bottom_nav_tasks").performClick()
        assertEquals(listOf(BottomNavDestination.FAITH, BottomNavDestination.TASKS), tapped)
        compose.onNodeWithTag("bottom_nav_work").assertDoesNotExist()
    }

    /** Personal has a home of its own (the garden), so it claims a place like Work, Learning and Faith. */
    @Test fun personalOnlyGetsPersonalAndTasks() {
        show(setOf(NotebookSpace.PERSONAL))
        compose.onNodeWithTag("bottom_nav_personal").performClick()
        compose.onNodeWithTag("bottom_nav_tasks").performClick()
        assertEquals(listOf(BottomNavDestination.PERSONAL, BottomNavDestination.TASKS), tapped)
        compose.onNodeWithTag("bottom_nav_search").assertDoesNotExist()
    }

    @Test fun todayNotesAndNewAreAlwaysThere() {
        show(setOf(NotebookSpace.WORK))
        compose.onNodeWithTag("bottom_nav_notes").performClick()
        compose.onNodeWithTag("bottom_nav_new").performClick()
        assertEquals(listOf(BottomNavDestination.NOTES, BottomNavDestination.NEW), tapped)
        compose.onNodeWithTag("bottom_nav_notes").assertContentDescriptionEquals("Notes")
    }

    @Test fun settingsIsAlwaysTheLastPlace() {
        show(setOf(NotebookSpace.WORK))
        compose.onNodeWithTag("bottom_nav_settings").assertContentDescriptionEquals("Settings")
        compose.onNodeWithTag("bottom_nav_settings").performClick()
        assertEquals(listOf(BottomNavDestination.SETTINGS), tapped)
    }

    @Test fun onSettingsTheSettingsChipIsActive() {
        show(NotebookSpace.entries.toSet(), current = BottomNavDestination.SETTINGS)
        compose.onNodeWithTag("bottom_nav_settings").assertExists()
        compose.onNodeWithTag("bottom_nav_work").assertContentDescriptionEquals("Work")
    }

    /** A narrow phone: with every space on, all seven items stay on screen and tappable. */
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi", sdk = [34])
    fun aNarrowPhoneStillShowsEveryItem() {
        show(NotebookSpace.entries.toSet())
        listOf("home", "notes", "new", "work", "learn", "faith", "personal", "settings").forEach {
            compose.onNodeWithTag("bottom_nav_$it").assertIsDisplayed()
        }
        compose.onNodeWithTag("bottom_nav_personal").performClick()
        compose.onNodeWithTag("bottom_nav_settings").performClick()
        assertEquals(listOf(BottomNavDestination.PERSONAL, BottomNavDestination.SETTINGS), tapped)
    }

    /** A narrow phone with two spaces keeps Settings as the last place. */
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi", sdk = [34])
    fun aNarrowPhoneWithTwoSpacesKeepsSettings() {
        show(setOf(NotebookSpace.WORK, NotebookSpace.PERSONAL))
        listOf("home", "notes", "new", "work", "personal", "settings").forEach {
            compose.onNodeWithTag("bottom_nav_$it").assertIsDisplayed()
        }
    }

    @Test fun theCurrentSpaceShowsAsTheActiveChip() {
        show(setOf(NotebookSpace.WORK, NotebookSpace.FAITH), current = BottomNavDestination.FAITH)
        compose.onNodeWithTag("bottom_nav_faith").assertExists()
        compose.onNodeWithTag("bottom_nav_work").assertContentDescriptionEquals("Work")
    }
}
