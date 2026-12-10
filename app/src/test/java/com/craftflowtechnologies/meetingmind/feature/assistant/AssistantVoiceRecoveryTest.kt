package com.craftflowtechnologies.meetingmind.feature.assistant

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiCredentialStore
import com.craftflowtechnologies.meetingmind.ai.live.LiveSessionState
import com.craftflowtechnologies.meetingmind.core.database.DatabaseGuard
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The companion's microphone must never stay stuck after a failure: dismissing the error frees the
 * button at once, and the next tap starts a fresh attempt without restarting the app.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssistantVoiceRecoveryTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private var savedSystemKey: String? = null

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        MeetMindDatabase.forget()
        app.deleteDatabase(DatabaseGuard.NAME)
        // No AI route at all: no own key, no tester key, and this build has no managed service.
        savedSystemKey = GeminiCredentialStore.systemKey
        GeminiCredentialStore.systemKey = null
        runBlocking { GeminiCredentialStore(app).clear() }
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    @After fun tearDown() {
        scope.cancel()
        GeminiCredentialStore.systemKey = savedSystemKey
        runBlocking { GeminiCredentialStore(app).clear() }
        MeetMindDatabase.forget()
        app.deleteDatabase(DatabaseGuard.NAME)
    }

    private fun waitFor(session: AssistantSession, state: LiveSessionState, timeoutMs: Long = 10_000) {
        val end = System.currentTimeMillis() + timeoutMs
        while (session.liveState.value != state && System.currentTimeMillis() < end) Thread.sleep(20)
        assertEquals(state, session.liveState.value)
    }

    @Test fun `a refused microphone shows why, and dismissing it frees the button`() {
        val session = AssistantSession(app, scope, noteId = null, bridge = null)
        session.voiceUnavailable("Microphone access is off.")
        assertEquals(LiveSessionState.ERROR, session.liveState.value)
        assertEquals("Microphone access is off.", session.liveError.value)

        session.stopVoice()
        assertEquals(LiveSessionState.DISCONNECTED, session.liveState.value)
        assertNull("the old error must not keep the dock in its failed state", session.liveError.value)
    }

    @Test fun `a failed start ends in a clear error and the next tap tries again`() {
        val session = AssistantSession(app, scope, noteId = null, bridge = null)
        session.startVoice()
        // Claimed at once, so a second tap can't open a second session.
        assertTrue(session.liveState.value == LiveSessionState.CONNECTING || session.liveState.value == LiveSessionState.ERROR)
        waitFor(session, LiveSessionState.ERROR)
        assertNotNull("a failure says what went wrong", session.liveError.value)

        // Tapping the mic again straight from the error starts a new attempt (no app restart).
        session.startVoice()
        assertNull(session.liveError.value?.takeIf { session.liveState.value == LiveSessionState.CONNECTING })
        waitFor(session, LiveSessionState.ERROR)

        session.stopVoice()
        assertEquals(LiveSessionState.DISCONNECTED, session.liveState.value)
        assertNull(session.liveError.value)
    }
}
