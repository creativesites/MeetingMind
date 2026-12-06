package com.craftflowtechnologies.meetingmind.core.setup

import com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.model.AiModelInfo
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability

/**
 * Every model in a person's words: a short name, what it's good for, and the trade-off. The catalog
 * names ("Parakeet TDT 0.6B v3 (INT8)") stay for "For the curious"; screens use these.
 */
data class ModelWords(
    /** "Parakeet", "Qwen 2.5 · 1.5B". */
    val name: String,
    /** What it is good for, one sentence. */
    val goodFor: String,
    /** Speed against quality, a short phrase. */
    val tradeoff: String
) {
    companion object {
        fun of(model: AiModelInfo): ModelWords = of(model.id) ?: ModelWords(
            name = model.name.substringBefore(" (").trim(),
            goodFor = model.description.substringBefore(". ").trim().removeSuffix("."),
            tradeoff = ""
        )

        fun of(modelId: String): ModelWords? {
            AsrModelResolver.guide(modelId)?.let { g ->
                val name = when (modelId) {
                    ModelCatalog.parakeetTdtV3Int8.id -> "Parakeet"
                    ModelCatalog.omnilingualAsr300mInt8.id -> "Omnilingual · small"
                    ModelCatalog.omnilingualAsr1bInt8.id -> "Omnilingual · large"
                    ModelCatalog.whisperTurboInt8.id -> "Whisper Turbo"
                    ModelCatalog.whisperLargeV3Int8.id -> "Whisper Large"
                    else -> return null
                }
                return ModelWords(name, g.languages.removeSuffix("."), g.tradeoff)
            }
            return when (modelId) {
                ModelCatalog.sileroVad.id -> ModelWords("Silence detector", "Skips the quiet parts so Hearing only listens to speech", "Tiny, part of Hearing")
                ModelCatalog.speakerDiarization.id -> ModelWords("Speaker detection", "Tells voices apart, in every language", "Small and quick")
                ModelCatalog.qwen25_1_5bInstruct.id -> ModelWords("Qwen 2.5 · 1.5B", "Good notes, and runs well on most phones", "Balanced")
                ModelCatalog.qwen25_0_5bInstruct.id -> ModelWords("Qwen 2.5 · 0.5B", "Shorter notes, for older phones or little space", "Fastest, smallest")
                ModelCatalog.deepseekR1DistillQwen15b.id -> ModelWords("DeepSeek R1 · 1.5B", "Thinks harder about long, tangled conversations", "Slower")
                ModelCatalog.phi4MiniInstruct.id -> ModelWords("Phi-4 mini", "The best notes, for recent phones with plenty of memory", "Largest, slowest")
                ModelCatalog.gemma4E2bInstruct.id -> ModelWords("Gemma 4 · E2B", "Clear, well-organised notes, built for phones", "Needs a recent phone with 6 GB of memory")
                else -> null
            }
        }
    }
}

/** Which job a model does, for grouping on Your phone's AI. The silence detector belongs to Hearing. */
fun SetupPart.Companion.of(model: AiModelInfo): SetupPart? = when {
    model.id == ModelCatalog.sileroVad.id -> SetupPart.HEAR
    ModelCapability.TRANSCRIPTION in model.capability -> SetupPart.HEAR
    ModelCapability.DIARIZATION in model.capability -> SetupPart.SPEAKERS
    ModelCapability.SUMMARIZATION in model.capability -> SetupPart.THINK
    else -> null
}

/** The models a person chooses between for a job: speech models, the speaker model, or the language models. Never the silence helper. */
/**
 * The models this job offers. Retired models (DeepSeek R1, see [ModelCatalog.retiredLlmIds]) and models this phone
 * cannot run (LiteRT-LM on a 32-bit phone) are never offered.
 */
fun SetupPart.choices(): List<AiModelInfo> = ModelCatalog.entries.filter {
    it.id != ModelCatalog.sileroVad.id && it.id !in ModelCatalog.retiredLlmIds &&
        com.craftflowtechnologies.meetingmind.ai.llm.LocalLanguageModels.runsOnThisPhone(it.id) && SetupPart.of(it) == this
}
