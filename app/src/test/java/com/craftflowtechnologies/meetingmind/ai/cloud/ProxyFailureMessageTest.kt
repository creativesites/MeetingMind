package com.craftflowtechnologies.meetingmind.ai.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyFailureMessageTest {

    @Test
    fun `a failed plan check says so, not that Gemini is down`() {
        val message = proxyFailureMessage("Writing", 503, """{"error":"entitlement_check_failed"}""")
        assertEquals("Writing failed: MeetingMind couldn't check your plan just now. Try again in a minute.", message)
    }

    @Test
    fun `an unconfigured proxy offers the offline route`() {
        assertTrue(proxyFailureMessage("Uploading audio", 503, """{"error":"not_configured"}""")!!.contains("offline"))
    }

    @Test
    fun `Gemini's own error body is left to the usual handling`() {
        assertNull(proxyFailureMessage("Writing", 503, """{"error":{"code":503,"message":"The model is overloaded."}}"""))
    }

    @Test
    fun `a proxy refusal below 500 is left to the usual handling`() {
        assertNull(proxyFailureMessage("Writing", 429, """{"error":"allowance_exhausted"}"""))
    }

    @Test
    fun `a body that isn't JSON is left to the usual handling`() {
        assertNull(proxyFailureMessage("Writing", 502, "<html>Bad gateway</html>"))
    }

    @Test
    fun `a used-up month says so and names the two ways on, never just try again later`() {
        val message = proxyFailureMessage("Transcribing", 429, """{"error":"allowance_used_up"}""")!!
        assertTrue(message.contains("this month's internet AI time is used up"))
        assertTrue(message.contains("Pro"))
        assertTrue(message.contains("phone"))
        assertTrue(!message.contains("Try again later"))
        assertTrue(proxyFailureMessage("Writing", 402, """{"error":"upgrade_required"}""")!!.contains("Pro"))
    }
}
