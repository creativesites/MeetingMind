package com.craftflowtechnologies.meetingmind.ai.llm

import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog

/**
 * The chat format an on-device model was trained on, and the sampling it should run with.
 *
 * Instruct models only follow instructions when the prompt arrives inside their own turn markers.
 * Sent as bare text, a small model treats the prompt as a document to continue: it echoes the
 * transcript, ignores "respond with JSON only" and rambles until the context runs out. The app used
 * to send every prompt bare, so the turn markers are now set explicitly per model on every request
 * rather than left to whatever the model file happens to carry.
 */
data class LocalPromptFormat(
    val userPrefix: String,
    val userSuffix: String,
    val modelPrefix: String,
    val modelSuffix: String,
    /** Text that marks the end of an answer. Cut from the output if the runtime leaves it in. */
    val stopMarkers: List<String>
) {
    companion object {
        /** Qwen2.5 Instruct (ChatML). */
        val CHATML = LocalPromptFormat(
            userPrefix = "<|im_start|>user\n",
            userSuffix = "<|im_end|>\n",
            modelPrefix = "<|im_start|>assistant\n",
            modelSuffix = "<|im_end|>\n",
            stopMarkers = listOf("<|im_end|>", "<|endoftext|>", "<|im_start|>")
        )

        /** Phi-4-mini-instruct. */
        val PHI4 = LocalPromptFormat(
            userPrefix = "<|user|>",
            userSuffix = "<|end|>",
            modelPrefix = "<|assistant|>",
            modelSuffix = "<|end|>",
            stopMarkers = listOf("<|end|>", "<|endoftext|>", "<|user|>")
        )

        /**
         * DeepSeek-R1-Distill-Qwen. The answer turn is opened with an empty, already-closed thinking
         * block, so the model answers directly instead of spending its whole context on reasoning
         * text (which is what turned summaries into "Okay, let me figure out what the user wants…").
         */
        val DEEPSEEK_R1 = LocalPromptFormat(
            userPrefix = "<｜User｜>",
            userSuffix = "",
            modelPrefix = "<｜Assistant｜><think>\n\n</think>\n\n",
            modelSuffix = "<｜end▁of▁sentence｜>",
            stopMarkers = listOf("<｜end▁of▁sentence｜>", "<｜User｜>")
        )

        /** The format for a catalog model, or null when the runtime applies the model's own template. */
        fun forModel(modelId: String): LocalPromptFormat? = when (modelId) {
            ModelCatalog.qwen25_1_5bInstruct.id, ModelCatalog.qwen25_0_5bInstruct.id -> CHATML
            ModelCatalog.phi4MiniInstruct.id -> PHI4
            ModelCatalog.deepseekR1DistillQwen15b.id -> DEEPSEEK_R1
            else -> null
        }
    }
}

/**
 * How an on-device model samples. Note-making is extraction, not creative writing: the default
 * MediaPipe sampling (temperature 0.8, top-k 40) made small models invent JSON keys, drift off the
 * transcript and give a different answer every run. A fixed seed keeps a re-run reproducible.
 */
data class LocalSampling(
    val temperature: Float,
    val topK: Int,
    val topP: Float,
    val seed: Int = 42
) {
    companion object {
        /** Summaries, extraction, titles, cleanup: close to deterministic. */
        val FACTUAL = LocalSampling(temperature = 0.2f, topK = 10, topP = 0.9f)
    }
}
