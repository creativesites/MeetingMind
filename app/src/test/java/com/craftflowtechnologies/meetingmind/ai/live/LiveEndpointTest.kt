package com.craftflowtechnologies.meetingmind.ai.live

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pray With Me and the companion's voice used to need a Gemini key on the phone, so a MeetingMind Pro
 * subscriber with no key of their own was told to add one. These pin the managed route: the phone asks
 * MeetingMind's service for a short-lived token and never holds the Google key.
 */
class LiveEndpointTest {
    @After fun tearDown() { LiveEndpoints.tokenFetcher = null }

    private fun ready(r: LiveEndpointResult) = (r as LiveEndpointResult.Ready).endpoint
    private fun unavailable(r: LiveEndpointResult) = (r as LiveEndpointResult.Unavailable).reason

    @Test fun `a managed token becomes a signed socket address without any API key`() {
        val e = ready(LiveEndpoints.interpret(200, """{"token":"auth_tokens/a b","wsUrl":"wss://generativelanguage.googleapis.com/ws/x.BidiGenerateContentConstrained"}"""))
        assertTrue(e.managed)
        assertTrue(e.url.startsWith("wss://generativelanguage.googleapis.com/ws/"))
        assertTrue(e.url.endsWith("?access_token=auth_tokens%2Fa+b"))
        assertFalse(e.url.contains("key="))
    }

    @Test fun `an own key connects straight to Google`() {
        val e = LiveEndpoints.direct(" mykey ")
        assertFalse(e.managed)
        assertEquals("${LiveEndpoints.DIRECT_WS_URL}?key=mykey", e.url)
    }

    @Test fun `the service's refusals are explained honestly and never ask a Pro user for a key`() {
        val upgrade = unavailable(LiveEndpoints.interpret(402, """{"error":"upgrade_required"}"""))
        assertFalse(upgrade.retryable)
        assertTrue(upgrade.message.contains("Pro"))
        val usedUp = unavailable(LiveEndpoints.interpret(429, """{"error":"allowance_used_up"}"""))
        assertFalse(usedUp.retryable)
        assertTrue(usedUp.message.contains("allowance"))
        val rc = unavailable(LiveEndpoints.interpret(503, """{"error":"entitlement_check_failed"}"""))
        assertTrue(rc.retryable)
        val busy = unavailable(LiveEndpoints.interpret(429, """{"error":"live_token_failed"}"""))
        assertTrue(busy.retryable)
        for (r in listOf(upgrade, usedUp, rc, busy)) assertFalse(r.message.contains("API key", ignoreCase = true))
    }

    @Test fun `a success without a usable token is not treated as a connection`() {
        assertTrue(LiveEndpoints.interpret(200, """{"token":"","wsUrl":"wss://x"}""") is LiveEndpointResult.Unavailable)
        assertTrue(LiveEndpoints.interpret(200, """{"token":"t","wsUrl":"http://x"}""") is LiveEndpointResult.Unavailable)
        assertTrue(LiveEndpoints.interpret(200, "not json") is LiveEndpointResult.Unavailable)
    }

    @Test fun `the managed request carries the conversation id so reconnects are charged once`() = runBlocking {
        var seen: Map<String, String> = emptyMap()
        var url = ""
        LiveEndpoints.tokenFetcher = { u, h, _ -> url = u; seen = h; 200 to """{"token":"t","wsUrl":"wss://g/ws"}""" }
        val r = LiveEndpoints.managedToken("https://proxy.test", "gemini-3.8-live", mapOf("X-Operation-Id" to "conv-1", "X-Install-Id" to "i"))
        assertTrue(r is LiveEndpointResult.Ready)
        assertEquals("https://proxy.test/v1beta/live-token", url)
        assertEquals("conv-1", seen["X-Operation-Id"])
    }

    @Test fun `no connection to the service is a retryable failure, not a crash`() = runBlocking {
        LiveEndpoints.tokenFetcher = { _, _, _ -> throw java.io.IOException("offline") }
        val r = unavailable(LiveEndpoints.managedToken("https://proxy.test", "m", emptyMap()))
        assertTrue(r.retryable)
    }
}
