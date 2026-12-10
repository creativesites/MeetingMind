package com.craftflowtechnologies.meetingmind.ai.cloud

import android.util.Base64
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Media a model produced: decoded bytes and their type ("audio/wav", "image/png"). */
class GeneratedMedia(val bytes: ByteArray, val mimeType: String)

/**
 * `POST /v1beta/interactions` — the endpoint Gemini's speech (TTS) and image models answer on.
 * The route is chosen per request by [GeminiRoutes.resolve], like every other Gemini call: the person's own
 * key straight to Google, otherwise MeetingMind's managed service (which holds the Google key and checks the
 * plan), otherwise the tester key in private builds. No key is stored anywhere else.
 */
class GeminiInteractions(
    private val credentials: GeminiCredentialStore,
    private val client: OkHttpClient = mediaClient(),
    private val baseUrl: String = GeminiHttpTransport.DEFAULT_BASE_URL,
    /** MeetingMind's managed Gemini service (server/gemini-proxy); blank in builds that have none. */
    private val managedUrl: String = com.craftflowtechnologies.meetingmind.BuildConfig.GEMINI_PROXY_URL
) {
    suspend fun isConfigured(): Boolean = GeminiRoutes.resolve(credentials, baseUrl, managedUrl) != null

    /**
     * Sends [body] and returns the last media item of [type] ("audio" or "image") in the answer, or a
     * typed [GeminiError] saying what went wrong (and whether trying again could help).
     */
    suspend fun mediaTyped(body: JSONObject, type: String): GeminiResult<GeneratedMedia> = withContext(Dispatchers.IO) {
        val route = GeminiRoutes.resolve(credentials, baseUrl, managedUrl)
            ?: return@withContext GeminiResult.Failure(GeminiError(GeminiErrorKind.NO_KEY, null, "No Gemini connection is set up on this build."))
        try {
            // A managed request carries one operation id, so a retried request is charged once.
            val request = route.headerKeyBuilder("/v1beta/interactions", operation = true)
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (route.managed) UsageMeter.observe(response.code, response.headers)
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext GeminiResult.Failure(GeminiErrors.fromHttp(response.code, text, response.header("Retry-After")))
                }
                val json = try { JSONObject(text) } catch (e: JSONException) {
                    return@withContext GeminiResult.Failure(GeminiError(GeminiErrorKind.MALFORMED, response.code, "Gemini's answer couldn't be read."))
                }
                val found = findMedia(json, type)
                    ?: return@withContext GeminiResult.Failure(GeminiError(GeminiErrorKind.MALFORMED, response.code, "Gemini returned no $type."))
                val bytes = try { Base64.decode(found.first, Base64.DEFAULT) } catch (e: IllegalArgumentException) {
                    return@withContext GeminiResult.Failure(GeminiError(GeminiErrorKind.MALFORMED, response.code, "Gemini's $type couldn't be decoded."))
                }
                if (bytes.isEmpty()) return@withContext GeminiResult.Failure(GeminiError(GeminiErrorKind.EMPTY_AUDIO, response.code, "Gemini returned empty $type."))
                GeminiResult.Success(GeneratedMedia(bytes, found.second))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: java.io.InterruptedIOException) {
            GeminiResult.Failure(GeminiError(GeminiErrorKind.TIMEOUT, null, e.message ?: "Gemini took too long to answer."))
        } catch (e: java.io.IOException) {
            GeminiResult.Failure(GeminiError(GeminiErrorKind.NETWORK, null, e.message ?: "Couldn't reach Gemini."))
        } catch (e: Exception) {
            GeminiResult.Failure(GeminiError(GeminiErrorKind.NETWORK, null, e.message ?: "Gemini request failed."))
        }
    }

    /** [mediaTyped] for callers (the image path) that only need success or a message. */
    suspend fun media(body: JSONObject, type: String): AiResult<GeneratedMedia> = when (val r = mediaTyped(body, type)) {
        is GeminiResult.Success -> AiResult.Success(r.value)
        is GeminiResult.Failure ->
            if (r.error.kind == GeminiErrorKind.NO_KEY) AiResult.ModelUnavailable(body.optString("model"), r.error.message)
            else AiResult.Failed(r.error.legacyMessage)
    }

    companion object {
        fun mediaClient(): OkHttpClient = com.craftflowtechnologies.meetingmind.core.net.Net.base.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        /** The last `{type, data, mime_type}` item of [type] in the response's model output steps. */
        fun findMedia(response: JSONObject, type: String): Pair<String, String>? {
            var found: Pair<String, String>? = null
            val steps = response.optJSONArray("steps") ?: response.optJSONArray("outputs")?.let { JSONArray().put(JSONObject().put("content", it)) } ?: return null
            for (i in 0 until steps.length()) {
                val step = steps.optJSONObject(i) ?: continue
                val content = step.optJSONArray("content") ?: continue
                for (j in 0 until content.length()) {
                    val item = content.optJSONObject(j) ?: continue
                    if (item.optString("type") == type && item.optString("data").isNotEmpty()) {
                        found = item.getString("data") to item.optString("mime_type", if (type == "audio") "audio/wav" else "image/png")
                    }
                }
            }
            return found
        }

        /** A single-speaker speech request (Gemini TTS). */
        fun speechRequest(model: String, text: String, style: String, voice: String): JSONObject = JSONObject()
            .put("model", model)
            .put("input", JSONArray().put(JSONObject()
                .put("type", "user_input")
                .put("content", JSONArray().put(JSONObject()
                    .put("type", "text")
                    .put("text", text)
                    .put("annotations", JSONArray().put(JSONObject().put("type", "speech_metadata").put("style", style)))))))
            .put("response_format", JSONObject().put("type", "audio").put("mime_type", "audio/wav").put("sample_rate", 24000))
            .put("generation_config", JSONObject().put("speech_config", JSONArray().put(JSONObject().put("voice", voice))))

        /** An image request (Gemini image models). */
        fun imageRequest(model: String, prompt: String, aspectRatio: String = "9:16", size: String = "1K"): JSONObject = JSONObject()
            .put("model", model)
            .put("input", JSONArray().put(JSONObject().put("type", "text").put("text", prompt)))
            .put("response_format", JSONObject().put("type", "image").put("mime_type", "image/png").put("aspect_ratio", aspectRatio).put("image_size", size))
    }
}
