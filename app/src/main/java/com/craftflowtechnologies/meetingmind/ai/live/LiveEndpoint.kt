package com.craftflowtechnologies.meetingmind.ai.live

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiCredentialStore
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRoutes
import com.craftflowtechnologies.meetingmind.ai.cloud.InstallId
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter
import com.craftflowtechnologies.meetingmind.core.billing.Billing
import com.craftflowtechnologies.meetingmind.core.billing.Capability
import com.craftflowtechnologies.meetingmind.core.billing.FeatureGate
import com.craftflowtechnologies.meetingmind.core.billing.TieringMode
import com.craftflowtechnologies.meetingmind.core.billing.TieringModeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Where one live voice socket connects, already signed: the full `wss://` URL.
 *
 * Own key: straight to Google's `BidiGenerateContent` with `?key=`. Managed (MeetingMind Pro, or a
 * free allowance): MeetingMind's proxy checks the plan with RevenueCat and hands back a short-lived
 * ephemeral token for one conversation and one model; the phone connects to Google with
 * `?access_token=` and never holds the Google API key. This is the live-voice counterpart of
 * [com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRoute], and resolves in the same order.
 */
data class LiveEndpoint(val url: String, val managed: Boolean)

/** Why a live session can't start, in words for the screen. [retryable] false means retrying now won't help. */
data class LiveUnavailable(val message: String, val retryable: Boolean)

sealed interface LiveEndpointResult {
    data class Ready(val endpoint: LiveEndpoint) : LiveEndpointResult
    data class Unavailable(val reason: LiveUnavailable) : LiveEndpointResult
}

/** Without the network: is there any route a live session could use on this install? */
enum class LiveAvailability { OWN_KEY, MANAGED, TESTER_KEY, NONE }

object LiveEndpoints {
    const val DIRECT_WS_URL =
        "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

    private val JSON = "application/json".toMediaType()

    /** For tests: replaces the HTTP call to the proxy. */
    internal var tokenFetcher: (suspend (url: String, headers: Map<String, String>, body: String) -> Pair<Int, String>)? = null

    /**
     * Which route a live session would take, decided the same way as [GeminiRoutes.resolve] so the
     * two can never disagree: a paid plan's own key first, then the managed service when this build
     * has one, then the tester key of a private build.
     */
    suspend fun availability(
        context: Context,
        managedUrl: String = com.craftflowtechnologies.meetingmind.BuildConfig.GEMINI_PROXY_URL
    ): LiveAvailability {
        val credentials = GeminiCredentialStore(context)
        if (canUseOwnKey(context) && credentials.getUserKey() != null) return LiveAvailability.OWN_KEY
        if (GeminiRoutes.managedBase(managedUrl) != null) return LiveAvailability.MANAGED
        if (GeminiCredentialStore.systemKey != null) return LiveAvailability.TESTER_KEY
        return LiveAvailability.NONE
    }

    /**
     * Resolves the socket address for one conversation. [conversationId] is the same for every
     * reconnect of one conversation, so the managed service charges the conversation once.
     */
    suspend fun resolve(
        context: Context,
        model: String,
        conversationId: String = UUID.randomUUID().toString(),
        managedUrl: String = com.craftflowtechnologies.meetingmind.BuildConfig.GEMINI_PROXY_URL
    ): LiveEndpointResult {
        val credentials = GeminiCredentialStore(context)
        if (canUseOwnKey(context)) {
            credentials.getUserKey()?.let { return LiveEndpointResult.Ready(direct(it)) }
        }
        GeminiRoutes.managedBase(managedUrl)?.let { base ->
            val headers = mutableMapOf("X-Install-Id" to InstallId.get(context.applicationContext), "X-Operation-Id" to conversationId)
            Billing.gateway.appUserId()?.let { headers["X-RC-User"] = it }
            return managedToken(base, model, headers)
        }
        GeminiCredentialStore.systemKey?.let { return LiveEndpointResult.Ready(direct(it)) }
        return LiveEndpointResult.Unavailable(
            LiveUnavailable("Live voice isn't available on this build. Add your own Gemini key in Settings, or use a build with MeetingMind's AI service.", retryable = false)
        )
    }

    fun direct(key: String): LiveEndpoint = LiveEndpoint("$DIRECT_WS_URL?key=${key.trim()}", managed = false)

    private suspend fun canUseOwnKey(context: Context): Boolean =
        TieringModeStore.current(context.applicationContext) == TieringMode.CLOSED_TESTING || FeatureGate.can(Capability.BYOK_KEY)

    internal suspend fun managedToken(base: String, model: String, headers: Map<String, String>): LiveEndpointResult {
        val body = JSONObject().put("model", model).toString()
        val (code, text) = runCatching {
            (tokenFetcher ?: ::post)("$base/v1beta/live-token", headers, body)
        }.getOrElse {
            return LiveEndpointResult.Unavailable(LiveUnavailable("Couldn't reach MeetingMind's AI service. Check your connection and try again.", retryable = true))
        }
        return interpret(code, text)
    }

    /** The proxy's answer, in words. Pure, so every refusal is tested. */
    internal fun interpret(code: Int, text: String): LiveEndpointResult {
        val o = runCatching { JSONObject(text) }.getOrNull()
        if (code in 200..299) {
            val token = o?.optString("token").orEmpty()
            val ws = o?.optString("wsUrl").orEmpty()
            if (token.isBlank() || !ws.startsWith("wss://")) {
                return LiveEndpointResult.Unavailable(LiveUnavailable("MeetingMind's AI service gave an unusable answer. Try again in a moment.", retryable = true))
            }
            val sep = if ('?' in ws) '&' else '?'
            return LiveEndpointResult.Ready(LiveEndpoint("$ws${sep}access_token=${java.net.URLEncoder.encode(token, "UTF-8")}", managed = true))
        }
        val error = o?.optString("error").orEmpty()
        val reason = when {
            code == 402 || error == "upgrade_required" ->
                LiveUnavailable("Live voice isn't included in your current plan. MeetingMind Pro includes it.", retryable = false)
            error == "allowance_used_up" ->
                LiveUnavailable("You've used this month's AI allowance. It renews at the start of next month.", retryable = false)
            error == "entitlement_check_failed" ->
                LiveUnavailable("Couldn't confirm your plan just now. Try again in a moment.", retryable = true)
            error == "model_not_allowed" ->
                LiveUnavailable("MeetingMind's AI service doesn't offer this voice model yet. Please update the app.", retryable = false)
            error == "not_configured" ->
                LiveUnavailable("MeetingMind's AI service isn't set up yet. Please try again later.", retryable = false)
            code == 429 -> LiveUnavailable("Google's live voice is busy right now. Try again in a minute.", retryable = true)
            else -> LiveUnavailable("Couldn't start live voice (service error $code). Try again in a moment.", retryable = true)
        }
        return LiveEndpointResult.Unavailable(reason)
    }

    private val client: OkHttpClient by lazy {
        com.craftflowtechnologies.meetingmind.core.net.Net.base.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    }

    private suspend fun post(url: String, headers: Map<String, String>, body: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).post(body.toRequestBody(JSON)).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        client.newCall(request).execute().use { r ->
            UsageMeter.observe(r.code, r.headers)
            r.code to (r.body?.string().orEmpty())
        }
    }
}
