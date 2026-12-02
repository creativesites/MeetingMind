package com.craftflowtechnologies.meetingmind.ai.modelmanagement

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the (at most one) loaded language-model engine (MediaPipe [LlmInference] or LiteRT-LM [Engine]) for the whole process — a 1.5B
 * parameter model is a large native allocation that must not be reloaded per call or held as
 * multiple concurrent copies. Mirrors [SherpaEngineManager]'s reuse/mutex pattern, kept as a
 * separate object because the LLM runtime (MediaPipe) is entirely independent of the sherpa-onnx
 * runtime used for VAD/ASR/diarization — [com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel] is the only thing
 * that depends on this class; nothing outside the `ai` package should ever import it.
 */
object LlmEngineManager {
    private val mutex = Mutex()

    /** The loaded engine: a MediaPipe [LlmInference] or a LiteRT-LM [Engine]. Never both. */
    private var engine: AutoCloseable? = null
    private var engineModelId: String? = null

    suspend fun getOrCreate(context: Context, modelId: String, modelPath: String, maxTokens: Int): LlmInference =
        mutex.withLock { createLocked(context, modelId, modelPath, maxTokens) }

    private fun createLocked(context: Context, modelId: String, modelPath: String, maxTokens: Int): LlmInference =
        run {
            val existing = engine
            if (existing is LlmInference && engineModelId == modelId) {
                return@run existing
            }
            // Forget the old engine before loading the new one, so a failed load never leaves a
            // closed engine behind for the next caller.
            runCatching { existing?.close() }
            engine = null
            engineModelId = null
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelPath)
                .setMaxTokens(maxTokens)
                // CPU is the safe, universally-supported backend across "ordinary Android
                // phones" (GPU delegate support varies a lot by device/driver); predictable
                // behavior here matters more than raw speed for a background meeting-processing
                // step. Revisit if device-tier-aware backend selection becomes worthwhile.
                .setPreferredBackend(LlmInference.Backend.CPU)
                .build()
            val created = LlmInference.createFromOptions(context.applicationContext, options)
            engine = created
            engineModelId = modelId
            created
        }

    private fun createLiteRtLocked(modelId: String, modelPath: String, maxTokens: Int, cacheDir: String): Engine {
        val existing = engine
        if (existing is Engine && engineModelId == modelId) return existing
        runCatching { existing?.close() }
        engine = null
        engineModelId = null
        // CPU for the same reason as the MediaPipe engine: GPU support varies too much by phone.
        val created = Engine(
            EngineConfig(
                modelPath = modelPath,
                backend = Backend.CPU(),
                maxNumTokens = maxTokens,
                cacheDir = cacheDir
            )
        )
        try {
            created.initialize()
        } catch (t: Throwable) {
            runCatching { created.close() }
            throw t
        }
        engine = created
        engineModelId = modelId
        return created
    }

    /** [withEngine] for a LiteRT-LM (`.litertlm`) model. */
    suspend fun <T> withLiteRtEngine(modelId: String, modelPath: String, maxTokens: Int, cacheDir: String, block: (Engine) -> T): T =
        mutex.withLock {
            try {
                block(createLiteRtLocked(modelId, modelPath, maxTokens, cacheDir))
            } finally {
                if (releasePending) closeLocked()
            }
        }

    /** Set by [release] while a generation holds the engine; the user that finishes closes it. */
    @Volatile private var releasePending = false

    /**
     * Runs [block] with the engine held: one generation at a time, and [release] can't close the
     * native engine underneath it (closing mid-generation is a native crash no catch can stop).
     */
    suspend fun <T> withEngine(context: Context, modelId: String, modelPath: String, maxTokens: Int, block: (LlmInference) -> T): T =
        mutex.withLock {
            try {
                block(createLocked(context, modelId, modelPath, maxTokens))
            } finally {
                if (releasePending) closeLocked()
            }
        }

    private val holds = java.util.concurrent.atomic.AtomicInteger(0)

    /**
     * Keeps the loaded engine across every [release] made inside [block], and releases it once at
     * the end. A processing run calls the model from several stages (cleanup, notes, summary,
     * title) and each stage releases when it finishes; without a hold, the same multi-gigabyte model
     * was loaded from flash again for every stage.
     */
    suspend fun <T> retained(block: suspend () -> T): T {
        holds.incrementAndGet()
        try {
            return block()
        } finally {
            if (holds.decrementAndGet() == 0) release()
        }
    }

    /**
     * Releases the native engine. Safe to call even if nothing was ever loaded. If a generation is
     * running, the engine is closed as soon as it finishes instead of under it. Does nothing while a
     * [retained] block is running; that block releases when it ends.
     */
    suspend fun release() {
        if (holds.get() > 0) return
        if (!mutex.tryLock()) {
            releasePending = true
            return
        }
        try {
            closeLocked()
        } finally {
            mutex.unlock()
        }
    }

    private fun closeLocked() {
        releasePending = false
        runCatching { engine?.close() }
        engine = null
        engineModelId = null
    }
}
