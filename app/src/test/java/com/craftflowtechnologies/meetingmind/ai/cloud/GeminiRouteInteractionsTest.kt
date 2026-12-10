package com.craftflowtechnologies.meetingmind.ai.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The Interactions endpoint (Gemini voices and images) must work for managed Pro users without any
 * Google key on the phone, and an own key must travel in a header, never in the address.
 */
class GeminiRouteInteractionsTest {

    @Test fun `managed route sends no key, carries the sign-in headers and one operation id`() {
        val route = GeminiRoute("https://proxy.example", null, mapOf("X-Install-Id" to "install-1", "X-RC-User" to "rc-1"))
        val request = route.headerKeyBuilder("/v1beta/interactions", operation = true).get().build()
        assertEquals("https://proxy.example/v1beta/interactions", request.url.toString())
        assertNull(request.header("x-goog-api-key"))
        assertFalse(request.url.toString().contains("key="))
        assertEquals("install-1", request.header("X-Install-Id"))
        assertEquals("rc-1", request.header("X-RC-User"))
        assertNotNull(request.header("X-Operation-Id"))
    }

    @Test fun `own key goes in the header, not the address, and is not metered`() {
        val route = GeminiRoute("https://generativelanguage.googleapis.com", "own-key", emptyMap())
        val request = route.headerKeyBuilder("/v1beta/interactions", operation = true).get().build()
        assertEquals("own-key", request.header("x-goog-api-key"))
        assertFalse(request.url.toString().contains("own-key"))
        assertNull(request.header("X-Operation-Id"))
    }
}
