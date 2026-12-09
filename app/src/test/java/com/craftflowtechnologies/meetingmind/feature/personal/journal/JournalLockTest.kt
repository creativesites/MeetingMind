package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.craftflowtechnologies.meetingmind.core.applock.AppLockAvailability
import com.craftflowtechnologies.meetingmind.core.applock.AuthResult
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The journal lock: locked, the journal is not composed at all; one unlock lasts while the person
 * moves around the app; off, the gate is invisible. Plus the gate as drawn, light and dark.
 * Record screenshots with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class JournalLockTest {
    @get:Rule val rule = createComposeRule()

    private val controller = JournalLock.controller

    @After fun reset() {
        controller.onPreferenceLoaded(false)
    }

    private fun shot(name: String) =
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/journal_lock_$name.png")

    @Test fun `locked, the journal is not composed, and unlocking shows it`() {
        controller.onPreferenceLoaded(true)
        controller.lockNow()
        var composed = 0
        rule.setContent {
            JournalLockGate(onBack = {}) { composed++; Box(Modifier.fillMaxSize().testTag("secret_pages")) }
        }
        rule.onNodeWithTag("journal_lock").assertIsDisplayed()
        rule.onNodeWithTag("secret_pages").assertDoesNotExist()
        assertEquals(0, composed)

        assertTrue(controller.beginUnlock())
        controller.onUnlockSucceeded()
        rule.waitForIdle()
        rule.onNodeWithTag("secret_pages").assertIsDisplayed()
        rule.onNodeWithTag("journal_lock").assertDoesNotExist()
        // While the open journal is on screen, it is kept out of the recents preview.
        assertTrue(JournalLock.showing.value)
    }

    @Test fun `one unlock lasts while moving between the journal and the rest of the app`() {
        controller.onPreferenceLoaded(true)
        controller.lockNow()
        controller.beginUnlock()
        controller.onUnlockSucceeded()
        var inJournal by mutableStateOf(true)
        rule.setContent {
            if (inJournal) JournalLockGate(onBack = {}) { Box(Modifier.fillMaxSize().testTag("secret_pages")) }
            else Box(Modifier.fillMaxSize().testTag("another_tab"))
        }
        rule.onNodeWithTag("secret_pages").assertIsDisplayed()
        repeat(3) {
            inJournal = false
            rule.waitForIdle()
            rule.onNodeWithTag("another_tab").assertIsDisplayed()
            assertFalse(JournalLock.showing.value)
            // A rotation is not leaving the app either.
            controller.onAppBackgrounded(isChangingConfigurations = true)
            controller.onAppForegrounded()
            inJournal = true
            rule.waitForIdle()
            rule.onNodeWithTag("secret_pages").assertIsDisplayed()
            rule.onNodeWithTag("journal_lock").assertDoesNotExist()
        }
    }

    @Test fun `with the lock off the journal opens straight away and nothing is hidden`() {
        controller.onPreferenceLoaded(false)
        rule.setContent { JournalLockGate(onBack = {}) { Box(Modifier.fillMaxSize().testTag("secret_pages")) } }
        rule.onNodeWithTag("secret_pages").assertIsDisplayed()
        rule.onNodeWithTag("journal_lock").assertDoesNotExist()
        assertFalse(JournalLock.showing.value)
    }

    @Test fun `Not now leaves the gate the way the person came`() {
        controller.onPreferenceLoaded(true)
        controller.lockNow()
        var back = 0
        rule.setContent { JournalLockGate(onBack = { back++ }) { Box(Modifier.testTag("secret_pages")) } }
        rule.onNodeWithTag("journal_lock_back").performClick()
        assertEquals(1, back)
        rule.onNodeWithTag("secret_pages").assertDoesNotExist()
    }

    @Test fun `the gate offers fingerprint and the phone PIN`() {
        var unlock = 0; var pin = 0
        rule.setContent {
            JournalLockContent(false, AppLockAvailability.Available, null, { unlock++ }, { pin++ }, {}, {}, {})
        }
        rule.onNodeWithTag("journal_lock_unlock").performClick()
        rule.onNodeWithTag("journal_lock_pin").performClick()
        assertEquals(1, unlock); assertEquals(1, pin)
        rule.onNodeWithTag("journal_lock_notice").assertDoesNotExist()
        shot("light")
    }

    @Test fun `dark gate after too many tries says to use the PIN`() {
        rule.setContent {
            JournalLockContent(true, AppLockAvailability.Available, AuthResult.LockedOut(permanent = false), {}, {}, {}, {}, {})
        }
        rule.onNodeWithTag("journal_lock_notice").assertIsDisplayed()
        shot("dark")
    }

    @Test fun `a phone with no screen lock can open settings or turn the lock off`() {
        var off = 0; var settings = 0
        rule.setContent {
            JournalLockContent(false, AppLockAvailability.NoneEnrolled, null, {}, null, {}, { off++ }, { settings++ })
        }
        rule.onNodeWithTag("journal_lock_unlock").assertDoesNotExist()
        rule.onNodeWithTag("journal_lock_settings").performClick()
        rule.onNodeWithTag("journal_lock_turn_off").performClick()
        assertEquals(1, off); assertEquals(1, settings)
        shot("no_screen_lock_light")
    }
}
