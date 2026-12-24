package com.craftflowtechnologies.meetingmind.ai.cloud

import android.util.Log
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.core.audio.AudioFormatConverter
import com.craftflowtechnologies.meetingmind.core.audio.CloudAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * The real Gemini transport: audio uploaded through the Files API, then `generateContent`.
 *
 * Audio does not go inline. A meeting chunk is megabytes of PCM, and inlining it means holding the
 * whole thing in memory as base64 — roughly a third larger again — for every request. The Files
 * API takes a streamed upload from disk and hands back a URI that both passes of the transcription
 * engine can reference, so one chunk is uploaded once and read twice.
 *
 * ### Credential
 *
 * Read per-request from [GeminiCredentialStore], not captured at construction, so a key the user
 * enters (or clears) takes effect immediately and a cleared key cannot be used by a transport
 * instance that happens to still be alive. No key in the repository, the build or the APK — see
 * [GeminiCredentialStore]'s own note.
 */
class GeminiHttpTransport(
    private val credentials: GeminiCredentialStore,
    private val client: OkHttpClient = defaultClient(),
    private val baseUrl: String = DEFAULT_BASE_URL,
    /** MeetingMind's managed Gemini service (server/gemini-proxy); blank in builds that have none. */
    private val managedUrl: String = com.craftflowtechnologies.meetingmind.BuildConfig.GEMINI_PROXY_URL
) : GeminiTransport {

    /**
     * Whether a key has been entered. Cached from the last read so the UI can ask this cheaply and
     * synchronously; [execute] always re-reads the real value rather than trusting it.
     */
    @Volatile
    private var lastKnownConfigured: Boolean = false

    override fun isConfigured(): Boolean = lastKnownConfigured

    /** Refreshes [isConfigured] from storage. */
    override suspend fun refreshConfigured(): Boolean {
        lastKnownConfigured = GeminiRoutes.resolve(credentials, baseUrl, managedUrl) != null
        return lastKnownConfigured
    }

    override suspend fun execute(request: GeminiRequest): AiResult<String> = withContext(Dispatchers.IO) {
        GeminiLog.attach(credentials.appContext)
        val result = executeLogged(request)
        if (result !is AiResult.Success) GeminiLog.add("✗ ${request.modelId}: ${(result as? AiResult.Failed)?.message ?: (result as? AiResult.ModelUnavailable)?.message ?: result.javaClass.simpleName}")
        result
    }

    override fun stream(request: GeminiRequest): Flow<AiStreamEvent> = flow {
        GeminiLog.attach(credentials.appContext)
        val route = GeminiRoutes.resolve(credentials, baseUrl, managedUrl)
        if (route == null) {
            lastKnownConfigured = false
            emit(
                AiStreamEvent.Failed(
                    AiResult.ModelUnavailable(
                        request.modelId,
                        "No Gemini API key is set. Add one in Settings to use Internet mode."
                    )
                )
            )
            return@flow
        }
        lastKnownConfigured = true

        if (request.transcription != null) {
            when (val res = execute(request)) {
                is AiResult.Success -> {
                    if (res.value.isNotEmpty()) emit(AiStreamEvent.TextDelta(res.value))
                    emit(AiStreamEvent.Completed(text = res.value))
                }
                else -> emit(AiStreamEvent.Failed(res as AiResult<Nothing>))
            }
            return@flow
        }

        val startedAt = System.currentTimeMillis()
        try {
            val fileUri = request.audioFile?.let { file ->
                coroutineContext.ensureActive()
                when (val upload = uploadAudio(route, file, request)) {
                    is AiResult.Success -> upload.value.first
                    else -> {
                        emit(AiStreamEvent.Failed(upload as AiResult<Nothing>))
                        return@flow
                    }
                }
            }
            coroutineContext.ensureActive()

            val body = buildGenerateBody(request, fileUri)
            val httpRequest = route.builder("/v1beta/models/${request.modelId}:streamGenerateContent?alt=sse", operation = true)
                .addHeader("Accept", "text/event-stream")
                .apply { if (route.managed) request.teaId?.let { header("X-Tea-Id", it) } }
                .post(body.toString().toRequestBody(JSON_MIME))
                .build()

            val hasMedia = fileUri != null || !request.externalMediaUri.isNullOrBlank()
            val timeoutMs = request.timeoutMs ?: if (hasMedia) LONG_TIMEOUT_MS else TEXT_TIMEOUT_MS
            val call = client.newBuilder().callTimeout(timeoutMs, TimeUnit.MILLISECONDS).build().newCall(httpRequest)
            val cancelReg = coroutineContext[Job]?.invokeOnCompletion { call.cancel() }
            try {
                call.execute().use { response ->
                    UsageMeter.observe(response.code, response.headers)
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty()
                        val failure = describeHttpFailure(if (fileUri != null) "Analysing the recording" else "Writing", response.code, errBody)
                        GeminiLog.add("Stream ${request.modelId} → HTTP ${response.code}")
                        emit(AiStreamEvent.Failed(failure))
                        return@flow
                    }
                    val source = response.body?.source() ?: run {
                        emit(AiStreamEvent.Failed(AiResult.Failed("Gemini returned an empty stream.")))
                        return@flow
                    }
                    val fullText = StringBuilder()
                    val collectedCalls = mutableListOf<GeminiFunctionCall>()
                    var lastUsage: GeminiUsage? = null
                    var lastFinishReason: String? = null
                    var ttftMs: Long? = null

                    SseStreamReader.readEvents(source) { payload ->
                        coroutineContext.ensureActive()
                        val chunk = SseStreamReader.parseGeminiChunk(payload) ?: return@readEvents
                        if (chunk.thoughtDelta.isNotEmpty()) {
                            if (ttftMs == null) ttftMs = System.currentTimeMillis() - startedAt
                            emit(AiStreamEvent.ThinkingDelta(chunk.thoughtDelta))
                        }
                        if (chunk.textDelta.isNotEmpty()) {
                            if (ttftMs == null) ttftMs = System.currentTimeMillis() - startedAt
                            fullText.append(chunk.textDelta)
                            emit(AiStreamEvent.TextDelta(chunk.textDelta))
                        }
                        if (chunk.functionCalls.isNotEmpty()) {
                            if (ttftMs == null) ttftMs = System.currentTimeMillis() - startedAt
                            collectedCalls += chunk.functionCalls
                            emit(AiStreamEvent.FunctionCalls(chunk.functionCalls))
                        }
                        chunk.usage?.let { lastUsage = it }
                        chunk.finishReason?.let { lastFinishReason = it }
                    }

                    val finalText = fullText.toString()
                    val durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
                    val succeeded = !(finalText.isBlank() && collectedCalls.isEmpty())
                    AiTelemetry.record(
                        AiCallMetric(
                            timestampMs = System.currentTimeMillis(),
                            provider = if (route.managed) "Gemini Proxy" else "Gemini",
                            modelId = request.modelId,
                            streamed = true,
                            ttftMs = ttftMs,
                            durationMs = durationMs,
                            promptTokens = lastUsage?.promptTokens ?: 0,
                            cachedTokens = lastUsage?.cachedTokens ?: 0,
                            outputTokens = lastUsage?.outputTokens ?: 0,
                            success = succeeded
                        )
                    )

                    if (!succeeded) {
                        val reason = when (lastFinishReason) {
                            "SAFETY", "RECITATION", "PROHIBITED_CONTENT" -> "Gemini stopped early ($lastFinishReason)."
                            "MAX_TOKENS" -> "Gemini's answer was cut off (token limit reached)."
                            else -> "Gemini returned no usable content."
                        }
                        emit(AiStreamEvent.Failed(AiResult.Failed(reason)))
                    } else {
                        emit(AiStreamEvent.Completed(finalText, collectedCalls.toList(), lastUsage, ttftMs))
                    }
                }
            } finally {
                cancelReg?.dispose()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: java.io.InterruptedIOException) {
            emit(AiStreamEvent.Failed(AiResult.Failed("Gemini took too long to answer. Check your connection and try again.", e)))
        } catch (e: java.net.UnknownHostException) {
            emit(AiStreamEvent.Failed(AiResult.Failed("No internet connection — couldn't reach Gemini.", e)))
        } catch (e: java.io.IOException) {
            emit(AiStreamEvent.Failed(AiResult.Failed("Couldn't reach Gemini: ${e.message ?: "network error"}", e)))
        } catch (e: Exception) {
            emit(AiStreamEvent.Failed(AiResult.Failed(e.message ?: "Gemini stream failed.", e)))
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun executeLogged(request: GeminiRequest): AiResult<String> = withContext(Dispatchers.IO) {
        val route = GeminiRoutes.resolve(credentials, baseUrl, managedUrl)
        if (route == null) {
            lastKnownConfigured = false
            return@withContext AiResult.ModelUnavailable(
                request.modelId,
                "No Gemini API key is set. Add one in Settings to use Internet mode."
            )
        }
        lastKnownConfigured = true

        try {
            val uploaded = request.audioFile?.let { file ->
                coroutineContext.ensureActive()
                when (val upload = uploadAudio(route, file, request)) {
                    is AiResult.Success -> upload.value
                    else -> return@withContext upload as AiResult<String>
                }
            }

            coroutineContext.ensureActive()
            if (request.transcription != null) transcribeContent(route, request, uploaded?.first, uploaded?.second ?: AUDIO_MIME)
            else generateContent(route, request, uploaded?.first)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: java.io.InterruptedIOException) {
            AiResult.Failed("Gemini took too long to answer. Check your connection and try again.", e)
        } catch (e: java.net.UnknownHostException) {
            AiResult.Failed("No internet connection — couldn't reach Gemini.", e)
        } catch (e: java.io.IOException) {
            AiResult.Failed("Couldn't reach Gemini: ${e.message ?: "network error"}", e)
        } catch (e: Exception) {
            AiResult.Failed(e.message ?: "Gemini request failed.", e)
        }
    }

    /**
     * Uploads the audio a request needs and returns its URI and MIME type.
     *
     * For transcription the file goes as it is when it is the whole recording in a format Gemini
     * reads; a part of a long recording, or the sound of a video, is cut out without decoding
     * ([CloudAudio.cut]). Only when neither works is the audio decoded to a WAV slice.
     */
    private suspend fun uploadAudio(route: GeminiRoute, file: File, request: GeminiRequest): AiResult<Pair<String, String>> {
        if (request.transcription != null) {
            val mime = directMimeType(file)
            val video = CloudAudio.hasVideo(file)
            if (request.uploadWholeFile && mime != null && !video) {
                return uploadFile(route, file, mime).withMime(mime)
            }
            val dir = File(file.parentFile ?: File(System.getProperty("java.io.tmpdir") ?: "."), "gemini_parts")
            val part = CloudAudio.cut(file, if (request.uploadWholeFile) 0 else request.audioStartMs, if (request.uploadWholeFile) -1 else request.audioEndMs, dir)
            if (part != null) {
                return try { uploadFile(route, part.first, part.second).withMime(part.second) } finally { part.first.delete() }
            }
        }
        return uploadAudioSlice(route, file, request.audioStartMs, request.audioEndMs).withMime(AUDIO_MIME)
    }

    @Suppress("UNCHECKED_CAST")
    private fun AiResult<String>.withMime(mime: String): AiResult<Pair<String, String>> =
        if (this is AiResult.Success) AiResult.Success(value to mime) else this as AiResult<Pair<String, String>>

    /** One HTTP exchange that can be cancelled and never outlives [timeoutMs]. */
    private class Reply(val code: Int, val body: String, val headers: okhttp3.Headers) {
        val ok: Boolean get() = code in 200..299
    }

    private suspend fun send(request: Request, timeoutMs: Long, label: String): Reply {
        val started = System.currentTimeMillis()
        fun secs() = "%.1fs".format((System.currentTimeMillis() - started) / 1000.0)
        return try {
            val reply = sendRaw(request, timeoutMs)
            // The managed service reports what the person has used on every reply; Google's own replies carry none.
            UsageMeter.observe(reply.code, reply.headers)
            GeminiLog.add(
                if (reply.ok) "$label → OK ${reply.code} in ${secs()}"
                else "$label → HTTP ${reply.code} in ${secs()}: ${serverMessage(reply.body) ?: reply.body.take(300)}"
            )
            reply
        } catch (e: kotlinx.coroutines.CancellationException) {
            GeminiLog.add("$label → cancelled after ${secs()}")
            throw e
        } catch (e: java.io.IOException) {
            GeminiLog.add("$label → ${e.javaClass.simpleName} after ${secs()} (limit ${timeoutMs / 1000}s): ${e.message ?: "no detail"}")
            throw e
        }
    }

    private fun serverMessage(body: String): String? = runCatching {
        JSONObject(body).optJSONObject("error")?.let { e -> listOfNotNull(e.optString("status").takeIf { it.isNotBlank() }, e.optString("message").takeIf { it.isNotBlank() }).joinToString(": ") }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private suspend fun sendRaw(request: Request, timeoutMs: Long): Reply = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        val call = client.newBuilder().callTimeout(timeoutMs, TimeUnit.MILLISECONDS).build().newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                if (cont.isActive) cont.resumeWith(Result.failure(e))
            }
            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                val reply = runCatching { response.use { Reply(it.code, it.body?.string().orEmpty(), it.headers) } }
                if (cont.isActive) cont.resumeWith(reply)
            }
        })
    }

    // ── Files API ────────────────────────────────────────────────────────────────────────────

    /**
     * Extracts the requested slice of audio, writes it as a 16 kHz mono WAV, and uploads it.
     *
     * A WAV is written rather than re-encoding because the audio is already decoded to PCM by
     * [AudioFormatConverter] for the local pipeline, the header is forty-four bytes of arithmetic,
     * and the alternative — handing Gemini the original container and asking it to look at one
     * time range — is not something the API offers. The temporary file is always deleted.
     */
    private suspend fun uploadAudioSlice(
        route: GeminiRoute,
        audioFile: File,
        startMs: Long,
        endMs: Long
    ): AiResult<String> {
        val decoded = AudioFormatConverter.decodeToMono16k(audioFile)
        if (decoded.samples.isEmpty()) return AiResult.Failed("The recording contains no audio to upload.")

        val sampleRate = decoded.sampleRate
        val fromSample = (startMs * sampleRate / 1000L).toInt().coerceIn(0, decoded.samples.size)
        val toSample = if (endMs > startMs) {
            (endMs * sampleRate / 1000L).toInt().coerceIn(fromSample, decoded.samples.size)
        } else {
            decoded.samples.size
        }
        if (toSample <= fromSample) return AiResult.Failed("The requested audio range is empty.")

        val wav = File.createTempFile("meetmind_chunk_", ".wav")
        return try {
            writeWav(wav, decoded.samples, fromSample, toSample, sampleRate)
            uploadFile(route, wav)
        } finally {
            wav.delete()
        }
    }

    private suspend fun uploadFile(route: GeminiRoute, file: File, mime: String = AUDIO_MIME): AiResult<String> {
        val start = route.builder("/upload/v1beta/files")
            .addHeader("X-Goog-Upload-Protocol", "resumable")
            .addHeader("X-Goog-Upload-Command", "start")
            .addHeader("X-Goog-Upload-Header-Content-Length", file.length().toString())
            .addHeader("X-Goog-Upload-Header-Content-Type", mime)
            .post(
                JSONObject().put("file", JSONObject().put("display_name", "meetmind_audio"))
                    .toString().toRequestBody(JSON_MIME)
            )
            .build()

        val started = send(start, SHORT_TIMEOUT_MS, "Upload start ($mime, ${file.length() / 1024} KB)")
        if (!started.ok) return describeHttpFailure("Uploading audio", started.code, started.body)
        val uploadUrl = started.headers["X-Goog-Upload-URL"] ?: return AiResult.Failed("Gemini did not return an upload URL.")

        // Managed: the proxy handed back its own upload URL, which needs the same sign-in headers.
        val upload = route.withHeaders(Request.Builder().url(uploadUrl))
            .addHeader("X-Goog-Upload-Offset", "0")
            .addHeader("X-Goog-Upload-Command", "upload, finalize")
            .post(file.asRequestBody(mime.toMediaType()))
            .build()

        // Allow for a slow mobile connection: at least 20 KB/s, plus a minute and a half.
        val uploaded = send(upload, (90_000L + file.length() / 20).coerceAtMost(30 * 60_000L), "Upload audio (${file.length() / 1024} KB)")
        if (!uploaded.ok) return describeHttpFailure("Uploading audio", uploaded.code, uploaded.body)
        val fileJson = runCatching { JSONObject(uploaded.body).optJSONObject("file") }.getOrNull()
            ?: return AiResult.Failed("Gemini's upload response was unreadable.")

        val uri = fileJson.optString("uri").takeIf { it.isNotBlank() }
            ?: return AiResult.Failed("Gemini's upload response contained no file URI.")

        // An uploaded file is PROCESSING before it can be referenced; using it too early fails
        // with an opaque error, so wait for it rather than letting that surface to the user.
        return when (val ready = awaitFileActive(route, fileJson.optString("name"))) {
            is AiResult.Success -> AiResult.Success(uri)
            else -> ready as AiResult<String>
        }
    }

    private suspend fun awaitFileActive(route: GeminiRoute, name: String): AiResult<Unit> {
        if (name.isBlank()) return AiResult.Success(Unit)
        repeat(FILE_READY_ATTEMPTS) { attempt ->
            coroutineContext.ensureActive()
            val request = route.builder("/v1beta/$name").get().build()
            val state = send(request, SHORT_TIMEOUT_MS, "File state check").let { r -> if (r.ok) runCatching { JSONObject(r.body).optString("state") }.getOrNull() else null }
            when (state) {
                "ACTIVE" -> return AiResult.Success(Unit)
                "FAILED" -> return AiResult.Failed("Gemini could not process the uploaded audio.")
            }
            kotlinx.coroutines.delay(FILE_READY_POLL_MS * (attempt + 1))
        }
        return AiResult.Failed("Gemini did not finish processing the uploaded audio in time.")
    }

    // ── generateContent ──────────────────────────────────────────────────────────────────────

    private fun buildGenerateBody(request: GeminiRequest, fileUri: String?): JSONObject {
        val contents = request.contentsJson?.let { runCatching { JSONArray(it) }.getOrNull() }
            ?: run {
                val parts = JSONArray()
                val extUri = request.externalMediaUri?.takeIf { it.isNotBlank() }
                if (extUri != null) {
                    val part = JSONObject().put(
                        "file_data",
                        JSONObject().put("mime_type", request.externalMediaMimeType).put("file_uri", extUri)
                    )
                    val from = request.externalMediaStartSeconds
                    val to = request.externalMediaEndSeconds
                    if (from != null || to != null) {
                        val clip = JSONObject()
                        from?.let { clip.put("start_offset", "${it}s") }
                        to?.let { clip.put("end_offset", "${it}s") }
                        part.put("video_metadata", clip)
                    }
                    parts.put(part)
                }
                parts.put(JSONObject().put("text", buildPrompt(request)))
                if (fileUri != null) {
                    parts.put(
                        JSONObject().put(
                            "file_data",
                            JSONObject().put("mime_type", AUDIO_MIME).put("file_uri", fileUri)
                        )
                    )
                }
                JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            }

        val generationConfig = JSONObject().put("temperature", request.temperature.toDouble())
        request.maxOutputTokens?.let { generationConfig.put("maxOutputTokens", it) }
        if (request.responseSchema != null) {
            // Structured output, so nothing downstream has to parse prose. See
            // GeminiTranscriptParser and GeminiIntelligenceEngine's schemas.
            generationConfig.put("response_mime_type", "application/json")
            generationConfig.put("response_schema", JSONObject(request.responseSchema))
        } else if (request.jsonOutput) {
            generationConfig.put("response_mime_type", "application/json")
        }
        if (request.thinkingLevel != null || request.includeThoughts) {
            val thinking = JSONObject()
            request.thinkingLevel?.let { thinking.put("thinkingLevel", it.name) }
            if (request.includeThoughts) thinking.put("includeThoughts", true)
            generationConfig.put("thinkingConfig", thinking)
        }

        val body = JSONObject()
            .put("contents", contents)
            .put("generationConfig", generationConfig)
        if (request.systemInstruction.isNotBlank()) {
            body.put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", request.systemInstruction)))
            )
        }
        request.cachedContent?.takeIf { it.isNotBlank() }?.let { body.put("cachedContent", it) }
        request.toolsJson?.let { runCatching { JSONArray(it) }.getOrNull() }?.let { tools ->
            body.put("tools", tools)
            request.toolMode?.takeIf { it.isNotBlank() }?.let { mode ->
                body.put(
                    "toolConfig",
                    JSONObject().put("functionCallingConfig", JSONObject().put("mode", mode))
                )
            }
        }
        return body
    }

    private suspend fun generateContent(route: GeminiRoute, request: GeminiRequest, fileUri: String?): AiResult<String> {
        val body = buildGenerateBody(request, fileUri)

        val httpRequest = route.builder("/v1beta/models/${request.modelId}:generateContent", operation = true)
            .post(body.toString().toRequestBody(JSON_MIME))
            .build()

        val hasMedia = fileUri != null || !request.externalMediaUri.isNullOrBlank()
        val reply = sendWithRetry(httpRequest, request.timeoutMs ?: if (hasMedia) LONG_TIMEOUT_MS else TEXT_TIMEOUT_MS, "${if (hasMedia) "Analyse media" else "Write"} with ${request.modelId}")
        if (!reply.ok) return describeHttpFailure(if (hasMedia) "Analysing the recording" else "Writing", reply.code, reply.body)
        return extractText(reply.body)?.let { AiResult.Success(it) }
            ?: AiResult.Failed(describeEmptyResponse(reply.body))
    }

    /**
     * The dedicated transcription model's request: the audio and `audioTranscriptionConfig`,
     * nothing else (https://ai.google.dev/gemini-api/docs/generate-content/transcribe). Its answer
     * comes back as `audioTranscription` parts — one per speaker turn, each with timed words —
     * which are handed on as JSON for [GeminiTranscriptParser].
     */
    private suspend fun transcribeContent(route: GeminiRoute, request: GeminiRequest, fileUri: String?, mime: String): AiResult<String> {
        if (fileUri == null) return AiResult.Failed("There was no audio to transcribe.")
        val config = request.transcription!!
        val transcription = JSONObject()
            .put("mode", config.mode)
            .put("languageCodes", JSONArray(config.languageCodes))
        if (config.wordTimestamp) transcription.put("wordTimestamp", true)
        if (config.diarization) transcription.put("diarization", true)
        if (config.customVocabulary.isNotEmpty() && !config.wordTimestamp && !config.diarization) {
            transcription.put("customVocabulary", JSONArray(config.customVocabulary.take(1000)))
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(
                JSONObject().put("fileData", JSONObject().put("fileUri", fileUri).put("mimeType", mime))
            ))))
            .put("generationConfig", JSONObject().put("audioTranscriptionConfig", transcription))

        val httpRequest = route.builder("/v1beta/models/${request.modelId}:generateContent", operation = true)
            .post(body.toString().toRequestBody(JSON_MIME))
            .build()
        // Transcription runs at several times real speed; allow a third of the audio's length on top of five minutes.
        val audioMs = (request.audioEndMs - request.audioStartMs).coerceAtLeast(0)
        val reply = sendWithRetry(httpRequest, request.timeoutMs ?: (5 * 60_000L + audioMs / 3), "Transcribe ${audioMs / 1000}s of $mime with ${request.modelId}")
        if (!reply.ok) return describeHttpFailure("Transcribing", reply.code, reply.body)
        return collectTranscription(reply.body)?.let { AiResult.Success(it) }
            ?: run {
                GeminiLog.add("Transcribe → answer had no transcript: ${reply.body.replace(Regex("\\s+"), " ").take(300)}")
                AiResult.Failed("Gemini returned no transcript for this audio.")
            }
    }

    /** A transient 408/500/502/503/504 gets one more try after a pause, then the error stands. */
    private suspend fun sendWithRetry(request: Request, timeoutMs: Long, label: String): Reply {
        val first = send(request, timeoutMs, label)
        if (first.code !in RETRYABLE_HTTP_CODES) return first
        kotlinx.coroutines.delay(RETRY_DELAY_MS)
        return send(request, timeoutMs, "$label (retry)")
    }

    private fun buildPrompt(request: GeminiRequest): String = buildString {
        append(request.prompt)
        if (request.vocabularyHints.isNotEmpty()) {
            appendLine()
            appendLine()
            // Framed as a preference, never an instruction to substitute: a hint must not license
            // rewriting a word that was clearly said into one from this list.
            appendLine(
                "These terms are likely to appear. Prefer them when a word is genuinely ambiguous, " +
                    "but never replace a word you heard clearly with one from this list:"
            )
            append(request.vocabularyHints.joinToString(", "))
        }
    }

    private fun describeEmptyResponse(responseBody: String): String = runCatching {
        val root = JSONObject(responseBody)
        val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason")?.takeIf { it.isNotBlank() }
        val finishReason = root.optJSONArray("candidates")?.optJSONObject(0)?.optString("finishReason")?.takeIf { it.isNotBlank() }
        when {
            blockReason != null -> "Gemini blocked this request ($blockReason)."
            finishReason == "SAFETY" || finishReason == "RECITATION" || finishReason == "PROHIBITED_CONTENT" ->
                "Gemini stopped early ($finishReason)."
            finishReason == "MAX_TOKENS" -> "Gemini's answer was cut off (token limit reached). Try a shorter selection."
            finishReason != null && finishReason != "STOP" -> "Gemini returned no usable content ($finishReason)."
            else -> "Gemini returned no usable content."
        }
    }.getOrDefault("Gemini returned no usable content.")

    private fun extractText(responseBody: String): String? = try {
        val candidates = JSONObject(responseBody).optJSONArray("candidates")
        val parts = candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
        buildString {
            for (i in 0 until (parts?.length() ?: 0)) {
                val part = parts!!.optJSONObject(i) ?: continue
                if (part.optBoolean("thought")) continue // a thinking summary, not the answer
                append(part.optString("text"))
            }
        }.takeIf { it.isNotBlank() }
    } catch (e: org.json.JSONException) {
        null
    }

    /**
     * Turns an HTTP failure into something a person can act on.
     *
     * The distinctions matter: a bad key is fixed in Settings, a quota error is fixed by waiting
     * or upgrading, and neither is "something went wrong". The server's own message is included
     * when there is one, because it is usually more specific than anything guessed from a code.
     */
    private fun describeHttpFailure(stage: String, code: Int, body: String?): AiResult<Nothing> {
        val rawBody = body.orEmpty()
        proxyFailureMessage(stage, code, rawBody)?.let { return AiResult.Failed(it) }
        val parsed = GeminiErrors.fromHttp(code, rawBody)
        val serverMessage = try {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        } catch (e: org.json.JSONException) {
            null
        }
        // Never log the body: a failed transcription request's error can echo prompt content.
        Log.w(TAG, "$stage failed with HTTP $code")
        return when {
            parsed.kind == GeminiErrorKind.AUTH -> AiResult.Failed(
                "$stage failed: your Gemini API key was rejected. Check it in Settings. ${serverMessage.orEmpty()}".trim(), retryable = false
            )
            code == 400 -> AiResult.Failed("$stage failed: Gemini rejected the request. ${serverMessage.orEmpty()}".trim(), retryable = false)
            code == 402 -> AiResult.Failed("$stage needs a MeetingMind plan. See Plans in Settings, or process this recording offline.", retryable = false)
            // A quota reached now may well have room again shortly, so this one stays retryable.
            code == 429 -> AiResult.Failed("$stage failed: the cloud allowance or quota is used up. Try again later, or process this recording offline.")
            code in 500..599 -> AiResult.Failed("$stage failed: Gemini is unavailable right now. Try again shortly.")
            else -> AiResult.Failed("$stage failed (HTTP $code). ${serverMessage.orEmpty()}".trim())
        }
    }

    // ── WAV ──────────────────────────────────────────────────────────────────────────────────

    /** Writes `[from, to)` of a float sample buffer as 16-bit PCM mono WAV. */
    internal fun writeWav(target: File, samples: FloatArray, from: Int, to: Int, sampleRate: Int) {
        val sampleCount = to - from
        val dataBytes = sampleCount * 2
        val header = ByteArrayOutputStream(44)

        fun ascii(text: String) = header.write(text.toByteArray(Charsets.US_ASCII))
        fun int32(value: Int) = repeat(4) { header.write((value shr (it * 8)) and 0xFF) }
        fun int16(value: Int) = repeat(2) { header.write((value shr (it * 8)) and 0xFF) }

        ascii("RIFF"); int32(36 + dataBytes); ascii("WAVE")
        ascii("fmt "); int32(16); int16(1); int16(1)
        int32(sampleRate); int32(sampleRate * 2); int16(2); int16(16)
        ascii("data"); int32(dataBytes)

        target.outputStream().buffered().use { out ->
            out.write(header.toByteArray())
            for (i in from until to) {
                // Clamped before scaling: a sample marginally outside [-1, 1] would otherwise wrap
                // to the opposite extreme and produce an audible click in the uploaded audio.
                val clamped = samples[i].coerceIn(-1f, 1f)
                val value = (clamped * Short.MAX_VALUE).toInt()
                out.write(value and 0xFF)
                out.write((value shr 8) and 0xFF)
            }
        }
    }

    companion object {
        /**
         * Pulls every `audioTranscription` part out of a transcription response, plus any plain
         * text, as `{"turns":[…],"text":"…"}`. Null when there is neither.
         */
        internal fun collectTranscription(responseBody: String): String? = try {
            val parts = JSONObject(responseBody).optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")
            val turns = JSONArray()
            val text = StringBuilder()
            for (i in 0 until (parts?.length() ?: 0)) {
                val part = parts!!.optJSONObject(i) ?: continue
                (part.optJSONObject("audioTranscription") ?: part.optJSONObject("audio_transcription"))?.let { turns.put(it) }
                if (!part.optBoolean("thought")) part.optString("text").takeIf { it.isNotBlank() }?.let { text.append(it) }
            }
            if (turns.length() == 0 && text.isBlank()) null
            else JSONObject().put("turns", turns).put("text", text.toString()).toString()
        } catch (e: org.json.JSONException) {
            null
        }

        /** Formats the transcription model reads directly, by file extension. */
        internal fun directMimeType(file: File): String? = CloudAudio.sniffMime(file) ?: when (file.extension.lowercase()) {
            "wav" -> "audio/wav"
            "mp3" -> "audio/mp3"
            "m4a" -> "audio/m4a"
            "aac" -> "audio/aac"
            "ogg", "oga" -> "audio/ogg"
            "opus" -> "audio/opus"
            "flac" -> "audio/flac"
            "webm" -> "audio/webm"
            "aif", "aiff" -> "audio/aiff"
            else -> null
        }

        const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com"
        private const val TAG = "MeetMindGemini"
        private const val AUDIO_MIME = "audio/wav"
        private val JSON_MIME = "application/json".toMediaType()
        private const val FILE_READY_ATTEMPTS = 12
        private const val FILE_READY_POLL_MS = 500L
        private const val SHORT_TIMEOUT_MS = 30_000L
        private const val TEXT_TIMEOUT_MS = 3 * 60_000L
        private const val LONG_TIMEOUT_MS = 10 * 60_000L
        private val RETRYABLE_HTTP_CODES = setOf(408, 500, 502, 503, 504)
        internal var RETRY_DELAY_MS = 2_000L

        /** Generous timeouts: a meeting chunk is a large upload and transcription is not fast. */
        fun defaultClient(): OkHttpClient = com.craftflowtechnologies.meetingmind.core.net.Net.base.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.MINUTES)
            .readTimeout(5, TimeUnit.MINUTES)
            .build()
    }
}

/**
 * MeetingMind's own proxy answers some failures itself, with `{"error":"<code>"}`. Those are not
 * Gemini being down, and saying so sent people (and us) looking in the wrong place: on 2026-12-01
 * every managed call failed with `entitlement_check_failed` while the app said "Gemini is unavailable".
 * Null when the body isn't one of the proxy's own answers.
 */
internal fun proxyFailureMessage(stage: String, code: Int, body: String): String? {
    val error = try {
        JSONObject(body).opt("error") as? String
    } catch (e: org.json.JSONException) {
        null
    } ?: return null
    return when {
        error == "entitlement_check_failed" ->
            "$stage failed: MeetingMind couldn't check your plan just now. Try again in a minute."
        // The month's free internet AI time is spent: waiting won't help, Pro or the phone will.
        error == "allowance_used_up" ->
            "$stage stopped: this month's internet AI time is used up. Get Pro for more hours, or finish this recording on your phone (Settings > Your phone's AI)."
        error == "upgrade_required" ->
            "$stage needs MeetingMind Pro. See Plans in Settings, or finish this recording on your phone."
        error == "not_configured" ->
            "$stage failed: MeetingMind's AI service isn't available right now. Try again later, or process this recording offline."
        code in 500..599 -> "$stage failed: MeetingMind's AI service had a problem ($error). Try again shortly."
        else -> null
    }
}
