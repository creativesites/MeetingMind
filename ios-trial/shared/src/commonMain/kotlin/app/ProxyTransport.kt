package trial.app

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiLog
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTransport
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.TextContent
import java.io.File
import java.io.IOException
import trial.shim.System
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Sends audio to MeetingMind's own Gemini proxy, the same service and the same steps as the Android
 * app's GeminiHttpTransport: upload the audio, wait until it is ready, ask for the transcript. The
 * Google key stays on the proxy. Only transcription is supported in the trial.
 */
class ProxyTransport(
    private val client: HttpClient,
    private val installId: String,
    /** The person's RevenueCat ID, so their plan's allowance applies; blank means the free allowance. */
    private val planId: () -> String,
    private val workFolder: String,
    private val baseUrl: String = PROXY_URL,
    private val retryDelayMs: Long = 2_000,
    private val pollMs: Long = 500
) : GeminiTransport {

    override fun isConfigured() = true

    override suspend fun execute(request: GeminiRequest): AiResult<String> {
        val audio = request.audioFile
        if (audio == null || request.transcription == null) return AiResult.Failed("The trial app only transcribes recordings.")
        return try {
            if (request.uploadWholeFile) transcribe(request, audio)
            else {
                val part = File(File(workFolder), "part_${request.audioStartMs}.aac")
                try {
                    if (!Adts.cut(audio, request.audioStartMs, request.audioEndMs, part)) AiResult.Failed("There was no audio in this part of the recording.")
                    else transcribe(request, part)
                } finally {
                    part.delete()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Refused) {
            AiResult.Failed(e.message!!)
        } catch (e: IOException) {
            AiResult.Failed(e.message!!, e)
        }
    }

    private suspend fun transcribe(request: GeminiRequest, audio: File): AiResult<String> {
        val uri = upload(audio)
        val config = request.transcription!!
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(
                JSONObject().put("fileData", JSONObject().put("fileUri", uri).put("mimeType", AAC))
            ))))
            .put("generationConfig", JSONObject().put("audioTranscriptionConfig", JSONObject()
                .put("mode", config.mode)
                .put("languageCodes", JSONArray(config.languageCodes))
                .put("wordTimestamp", config.wordTimestamp)
                .put("diarization", config.diarization)))
        val audioMs = (request.audioEndMs - request.audioStartMs).coerceAtLeast(0)
        // One id for both tries, so the proxy counts this part of the recording once.
        val operation = UUID.randomUUID().toString()
        suspend fun ask() = send("Transcribe ${audioMs / 1000}s", 5 * 60_000L + audioMs / 3) {
            address("/v1beta/models/${request.modelId}:generateContent")
            header("X-Operation-Id", operation)
            json(body)
        }
        var reply = ask()
        if (reply.code in RETRYABLE) {
            delay(retryDelayMs)
            reply = ask()
        }
        if (!reply.ok) refuse("Transcribing", reply)
        val transcript = collectTranscription(reply.body) ?: return AiResult.Failed("The service sent back no transcript for this audio.")
        return AiResult.Success(transcript)
    }

    private suspend fun upload(audio: File): String {
        val bytes = audio.readBytes()
        val started = send("Upload start (${bytes.size / 1024} KB)", 30_000) {
            address("/upload/v1beta/files")
            header("X-Goog-Upload-Protocol", "resumable")
            header("X-Goog-Upload-Command", "start")
            header("X-Goog-Upload-Header-Content-Length", bytes.size.toString())
            header("X-Goog-Upload-Header-Content-Type", AAC)
            json(JSONObject().put("file", JSONObject().put("display_name", "meetmind_audio")))
        }
        if (!started.ok) refuse("Uploading the audio", started)
        val uploadUrl = started.headers["X-Goog-Upload-URL"] ?: throw Refused("Uploading the audio failed: the service gave no upload address.")

        // Allow for a slow mobile connection: at least 20 KB/s, plus a minute and a half.
        val uploaded = send("Upload audio (${bytes.size / 1024} KB)", (90_000L + bytes.size / 20).coerceAtMost(30 * 60_000L)) {
            method = HttpMethod.Post
            url(uploadUrl)
            header("X-Goog-Upload-Offset", "0")
            header("X-Goog-Upload-Command", "upload, finalize")
            setBody(ByteArrayContent(bytes, ContentType.parse(AAC)))
        }
        if (!uploaded.ok) refuse("Uploading the audio", uploaded)
        val file = objectOrNull(uploaded.body)?.optJSONObject("file")
        val uri = file?.optString("uri").orEmpty()
        if (uri.isBlank()) throw Refused("Uploading the audio failed: the service's answer was unreadable.")
        waitUntilReady(file!!.optString("name"))
        return uri
    }

    /** An uploaded file can't be used until Google has processed it. */
    private suspend fun waitUntilReady(name: String) {
        if (name.isBlank()) return
        repeat(12) { attempt ->
            val reply = send("File check", 30_000) { address("/v1beta/$name"); method = HttpMethod.Get }
            when (if (reply.ok) objectOrNull(reply.body)?.optString("state") else null) {
                "ACTIVE" -> return
                "FAILED" -> throw Refused("The service could not read the uploaded audio.")
            }
            delay(pollMs * (attempt + 1))
        }
        throw Refused("The service did not finish reading the uploaded audio in time.")
    }

    private fun HttpRequestBuilder.address(path: String) {
        method = HttpMethod.Post
        url(baseUrl + path)
    }

    private fun HttpRequestBuilder.json(body: JSONObject) = setBody(TextContent(body.toString(), ContentType.Application.Json))

    private class Reply(val code: Int, val body: String, val headers: Headers) {
        val ok get() = code in 200..299
    }

    private suspend fun send(label: String, timeoutMs: Long, describe: HttpRequestBuilder.() -> Unit): Reply {
        val started = System.currentTimeMillis()
        fun seconds() = "${(System.currentTimeMillis() - started) / 1000}s"
        return try {
            val response = client.request {
                timeout { requestTimeoutMillis = timeoutMs; socketTimeoutMillis = timeoutMs }
                header("X-Install-Id", installId)
                planId().trim().takeIf { it.isNotEmpty() }?.let { header("X-RC-User", it) }
                describe()
            }
            val reply = Reply(response.status.value, response.bodyAsText(), response.headers)
            GeminiLog.add("$label: HTTP ${reply.code} in ${seconds()}" + if (reply.ok) "" else ": ${reply.body.take(300)}")
            reply
        } catch (e: CancellationException) {
            throw e
        } catch (e: kotlinx.io.IOException) {
            GeminiLog.add("$label: failed after ${seconds()}: ${e.message}")
            val slow = e is HttpRequestTimeoutException || e is ConnectTimeoutException || e is SocketTimeoutException
            throw IOException(
                if (slow) "The service took too long to answer. Check your connection and try again."
                else "Couldn't reach MeetingMind's service. Check your internet connection and try again.", e
            )
        }
    }

    /** The service answered, and the answer was no. Not worth sending again straight away. */
    private class Refused(message: String) : Exception(message)

    private fun refuse(stage: String, reply: Reply): Nothing {
        val error = objectOrNull(reply.body)?.opt("error")
        val why = when {
            error == "allowance_used_up" -> "this month's internet AI time is used up. Add your RevenueCat ID below to use your Pro allowance."
            error == "upgrade_required" -> "this needs MeetingMind Pro. Add your RevenueCat ID below."
            error == "entitlement_check_failed" -> "MeetingMind couldn't check your plan just now. Try again in a minute."
            reply.code == 429 -> "the service is busy or the allowance is used up. Try again later."
            error is String -> "MeetingMind's service answered \"$error\" (HTTP ${reply.code})."
            reply.code >= 500 -> "the service is unavailable right now. Try again shortly."
            else -> "the service answered HTTP ${reply.code}. ${(error as? JSONObject)?.optString("message").orEmpty()}".trim()
        }
        throw Refused("$stage failed: $why")
    }

    companion object {
        const val PROXY_URL = "https://meetingmind-gemini.meetingmind.workers.dev"
        private const val AAC = "audio/aac"
        private val RETRYABLE = setOf(408, 500, 502, 503, 504)

        private fun objectOrNull(text: String): JSONObject? = try { JSONObject(text) } catch (e: JSONException) { null }

        /** Every `audioTranscription` part of an answer as `{"turns":[…],"text":"…"}`, or null when there is none. */
        internal fun collectTranscription(body: String): String? {
            val parts = objectOrNull(body)?.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return null
            val turns = JSONArray()
            val text = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                (part.optJSONObject("audioTranscription") ?: part.optJSONObject("audio_transcription"))?.let { turns.put(it) }
                if (!part.optBoolean("thought")) text.append(part.optString("text"))
            }
            return if (turns.length() == 0 && text.isBlank()) null
            else JSONObject().put("turns", turns).put("text", text.toString()).toString()
        }
    }
}
