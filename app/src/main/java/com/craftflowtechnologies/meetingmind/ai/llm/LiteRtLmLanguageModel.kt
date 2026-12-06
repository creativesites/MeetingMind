package com.craftflowtechnologies.meetingmind.ai.llm

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmEngineManager
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelStorage
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

/**
 * On-device [LanguageModel] for LiteRT-LM (`.litertlm`) models such as Gemma 4.
 *
 * LiteRT-LM reads the chat template from the model file itself, so unlike
 * [MediaPipeLanguageModel] there are no turn markers to supply here. Each request runs in its own
 * conversation, so nothing from one prompt carries into the next. Thinking is turned off: notes
 * need the answer, not the reasoning.
 */
class LiteRtLmLanguageModel(
    private val context: Context,
    private val modelStorage: ModelStorage,
    private val modelId: String,
    private val sampling: LocalSampling = LocalSampling.FACTUAL
) : LanguageModel {

    override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
        if (!modelStorage.isInstalled(modelId)) {
            return AiResult.ModelUnavailable(modelId, "No local language model is installed on this device.")
        }
        val entry = ModelCatalog.entries.find { it.id == modelId }
            ?: return AiResult.ModelUnavailable(modelId, "Unknown local language model id: $modelId")
        val fileName = entry.files.firstOrNull()?.fileName
            ?: return AiResult.ModelUnavailable(modelId, "Local language model manifest has no file entry.")
        val modelFile = File(modelStorage.getModelDirectory(modelId), fileName)
        if (!modelFile.exists()) {
            return AiResult.ModelUnavailable(modelId, "Local language model file is missing from local storage.")
        }
        val contextTokens = entry.contextLengthTokens ?: DEFAULT_CONTEXT_TOKENS
        val totalRam = LocalModelFit.totalRamBytes(context)
        if (!LocalModelFit.fits(modelFile.length(), totalRam)) {
            return AiResult.InsufficientMemory(requiredMb = entry.recommendedRamMb, availableMb = (totalRam / (1024 * 1024)).toInt())
        }
        // No tokenizer is exposed before a conversation starts, so the prompt size is estimated.
        val promptTokens = (prompt.length / TranscriptChunker.APPROX_CHARS_PER_TOKEN).toInt()
        val outputBudget = OutputBudget.forPrompt(promptTokens, maxOutputTokens, contextTokens)
            ?: return PromptTooLongException(promptTokens, contextTokens).let { AiResult.Failed(it.message ?: "", it) }
        val cacheDir = File(context.cacheDir, "litertlm").apply { mkdirs() }.absolutePath

        return try {
            withContext(Dispatchers.Default) {
                val raw = LlmEngineManager.withLiteRtEngine(modelId, modelFile.absolutePath, contextTokens, cacheDir) { engine ->
                    runConversation(engine, prompt, outputBudget)
                }
                val cleaned = ModelOutputCleaner.clean(raw)
                if (cleaned.isBlank()) AiResult.Failed("The on-device model returned an empty answer.")
                else AiResult.Success(cleaned)
            }
        } catch (e: OutOfMemoryError) {
            AiResult.InsufficientMemory(requiredMb = entry.recommendedRamMb, availableMb = 0)
        } catch (e: LinkageError) {
            // LiteRT-LM ships only 64-bit native code; a 32-bit phone can't load it.
            AiResult.ModelUnavailable(modelId, "This phone can't run the on-device model.")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            AiResult.Failed(e.message ?: "Local language model inference failed.", e)
        }
    }

    private fun runConversation(engine: Engine, prompt: String, outputBudget: Int): String {
        val config = ConversationConfig(
            samplerConfig = SamplerConfig(
                topK = sampling.topK,
                topP = sampling.topP.toDouble(),
                temperature = sampling.temperature.toDouble(),
                seed = sampling.seed
            ),
            maxOutputToken = outputBudget,
            thinkingConfig = ThinkingConfig(false)
        )
        engine.createConversation(config).use { conversation ->
            val out = StringBuilder()
            // The engine is held on this thread for the whole generation (see withLiteRtEngine).
            runBlocking {
                conversation.sendMessageAsync(prompt).collect { message ->
                    message.contents.contents.filterIsInstance<Content.Text>().forEach { out.append(it.text) }
                }
            }
            return out.toString()
        }
    }

    private companion object {
        const val DEFAULT_CONTEXT_TOKENS = 4096
    }
}
