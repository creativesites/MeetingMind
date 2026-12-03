package com.craftflowtechnologies.meetingmind.ai.pipeline

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProcessingAttemptsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the first run and three interrupted re-runs are allowed, the next start gives up`() {
        val id = "meeting-loop"
        repeat(ProcessingAttempts.MAX_STARTS) { assertFalse(ProcessingAttempts.exhausted(ProcessingAttempts.begin(context, id))) }
        assertTrue(ProcessingAttempts.exhausted(ProcessingAttempts.begin(context, id)))
    }

    @Test
    fun `clearing starts the count again`() {
        val id = "meeting-retry"
        repeat(3) { ProcessingAttempts.begin(context, id) }
        ProcessingAttempts.clear(context, id)
        assertEquals(1, ProcessingAttempts.begin(context, id))
    }

    @Test
    fun `each recording keeps its own count`() {
        repeat(3) { ProcessingAttempts.begin(context, "a") }
        assertEquals(1, ProcessingAttempts.begin(context, "b"))
    }
}
