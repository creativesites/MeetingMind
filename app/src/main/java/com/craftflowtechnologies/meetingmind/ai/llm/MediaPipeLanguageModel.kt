package com.craftflowtechnologies.meetingmind.ai.llm

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmEngineManager
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelStorage
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.google.mediapipe.tasks.genai.llminference.PromptTemplates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException

/**
 * On-device [LanguageModel] backed by MediaPipe's LlmInference API (`.task` model files).
 *
 * Every request runs in its own [LlmInferenceSession] so it can carry what the bare
 * `LlmInference.generateResponse` call could not:
 * - the model's own chat turn markers ([LocalPromptFormat]), without which an instruct model acts
 *   like a text-completion model;
 * - low-temperature, seeded sampling ([LocalSampling.FACTUAL]);
 * - a real output limit: generation is cancelled once [generate]'s `maxOutputTokens` is reached,
 *   instead of running until the whole context is used up;
 * - a prompt-size check against the model's real tokenizer, so an over-long prompt fails with
 *   [PromptTooLongException]'s message rather than an opaque native error.
 */
class MediaPipeLanguageModel(
    private val context: Context,
    private val modelStorage: ModelStorage,
    private val modelId: String = ModelCatalog.qwen25_1_5bInstruct.id,
    private val sampling: LocalSampling = LocalSampling.FACTUAL
) : LanguageModel {

    override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
        if (!modelStorage.isInstalled(modelId)) {
            return AiResult.ModelUnavailable(modelId, "No local language model is installed on this device.")
        }
        val manifestEntry = ModelCatalog.entries.find { it.id == modelId }
            ?: return AiResult.ModelUnavailable(modelId, "Unknown local language model id: $modelId")
        val modelFileName = manifestEntry.files.firstOrNull()?.fileName
            ?: return AiResult.ModelUnavailable(modelId, "Local language model manifest has no file entry.")
        val modelFile = File(modelStorage.getModelDirectory(modelId), modelFileName)
        if (!modelFile.exists()) {
            return AiResult.ModelUnavailable(modelId, "Local language model file is missing from local storage.")
        }
        // The engine's total token budget (prompt + generated) is fixed at load time to this build's
        // real context length.
        val contextTokens = manifestEntry.contextLengthTokens ?: maxOutputTokens.coerceAtLeast(MIN_CONTEXT_TOKENS)

        val totalRam = LocalModelFit.totalRamBytes(context)
        if (!LocalModelFit.fits(modelFile.length(), totalRam)) {
            return AiResult.InsufficientMemory(requiredMb = manifestEntry.recommendedRamMb, availableMb = (totalRam / (1024 * 1024)).toInt())
        }
        val format = LocalPromptFormat.forModel(modelId)

        return try {
            withContext(Dispatchers.Default) {
                // Held for the whole generation, so a release() elsewhere can't close it underneath.
                val response = LlmEngineManager.withEngine(context.applicationContext, modelId, modelFile.absolutePath, contextTokens) { engine ->
                    runSession(engine, prompt, maxOutputTokens, contextTokens, format)
                }
                val cleaned = ModelOutputCleaner.clean(response, format?.stopMarkers ?: ModelOutputCleaner.DEFAULT_STOP_MARKERS)
                if (cleaned.isBlank()) AiResult.Failed("The on-device model returned an empty answer.")
                else AiResult.Success(cleaned)
            }
        } catch (e: PromptTooLongException) {
            AiResult.Failed(e.message ?: "The prompt is too long for this model.", e)
        } catch (e: OutOfMemoryError) {
            AiResult.InsufficientMemory(requiredMb = manifestEntry.recommendedRamMb, availableMb = 0)
        } catch (e: LinkageError) {
            // The engine's native library isn't there for this phone's processor (e.g. a 32-bit build).
            AiResult.ModelUnavailable(modelId, "This phone can't run the on-device model.")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            AiResult.Failed(e.message ?: "Local language model inference failed.", e)
        }
    }

    private fun runSession(
        engine: LlmInference,
        prompt: String,
        maxOutputTokens: Int,
        contextTokens: Int,
        format: LocalPromptFormat?
    ): String {
        val promptTokens = runCatching { engine.sizeInTokens(prompt) }.getOrNull()
            ?: (prompt.length / TranscriptChunker.APPROX_CHARS_PER_TOKEN).toInt()
        val outputBudget = OutputBudget.forPrompt(promptTokens, maxOutputTokens, contextTokens)
            ?: throw PromptTooLongException(promptTokens, contextTokens)

        val options = LlmInferenceSession.LlmInferenceSessionOptions.builder()
            .setTemperature(sampling.temperature)
            .setTopK(sampling.topK)
            .setTopP(sampling.topP)
            .setRandomSeed(sampling.seed)
            .apply {
                if (format != null) {
                    setPromptTemplates(
                        PromptTemplates.builder()
                            .setUserPrefix(format.userPrefix)
                            .setUserSuffix(format.userSuffix)
                            .setModelPrefix(format.modelPrefix)
                            .setModelSuffix(format.modelSuffix)
                            .setSystemPrefix("")
                            .setSystemSuffix("")
                            .build()
                    )
                }
            }
            .build()

        LlmInferenceSession.createFromOptions(engine, options).use { session ->
            session.addQueryChunk(prompt)
            val out = StringBuilder()
            // Character cap: no per-token count is reported while streaming, so the budget is turned
            // into characters at a generous ratio (a little over the real budget, never under it).
            val maxChars = (outputBudget * OUTPUT_CHARS_PER_TOKEN).toInt()
            var capped = false
            val future = session.generateResponseAsync { partial, _ ->
                if (partial != null) synchronized(out) {
                    if (!capped) {
                        out.append(partial)
                        if (out.length >= maxChars) {
                            capped = true
                            runCatching { session.cancelGenerateResponseAsync() }
                        }
                    }
                }
            }
            try {
                val full = future.get()
                // The streamed text is authoritative; the final value is used only if nothing streamed.
                return synchronized(out) { if (out.isNotEmpty()) out.toString() else full.orEmpty() }
            } catch (e: CancellationException) {
                synchronized(out) { if (capped) return out.toString() }
                throw e
            } catch (e: ExecutionException) {
                synchronized(out) { if (capped) return out.toString() }
                throw (e.cause as? Exception) ?: e
            }
        }
    }

    private companion object {
        const val MIN_CONTEXT_TOKENS = 1024
        const val OUTPUT_CHARS_PER_TOKEN = 4.5
    }
}

/** A prompt that leaves no room for an answer in the model's context. */
class PromptTooLongException(promptTokens: Int, contextTokens: Int) :
    IllegalArgumentException("The prompt ($promptTokens tokens) is too long for this model's $contextTokens-token context.")

/** How many tokens a local model may generate for one prompt. Pure, for tests. */
object OutputBudget {
    /** Below this there is no room for a useful answer, and the caller should send less text. */
    const val MIN_USEFUL_OUTPUT_TOKENS = 96

    /** The output budget, or null when [promptTokens] leaves less than [MIN_USEFUL_OUTPUT_TOKENS]. */
    fun forPrompt(promptTokens: Int, requested: Int, contextTokens: Int): Int? {
        // Turn markers and the stop token take a few tokens of their own.
        val room = contextTokens - promptTokens - TEMPLATE_OVERHEAD_TOKENS
        if (room < MIN_USEFUL_OUTPUT_TOKENS) return null
        return minOf(requested.coerceAtLeast(MIN_USEFUL_OUTPUT_TOKENS), room)
    }

    private const val TEMPLATE_OVERHEAD_TOKENS = 16
}
