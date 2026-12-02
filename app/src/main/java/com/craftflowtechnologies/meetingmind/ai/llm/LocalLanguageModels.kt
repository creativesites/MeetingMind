package com.craftflowtechnologies.meetingmind.ai.llm

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelStorage

/** Picks the on-device runtime for a language model from its file format. */
object LocalLanguageModels {

    /** True when [modelId]'s file is a LiteRT-LM (`.litertlm`) model rather than a MediaPipe `.task`. */
    fun isLiteRtLm(modelId: String): Boolean =
        ModelCatalog.entries.find { it.id == modelId }
            ?.files?.firstOrNull()?.fileName?.endsWith(".litertlm", ignoreCase = true) == true

    /** False for a LiteRT-LM model on a 32-bit phone: the runtime ships only 64-bit native code. */
    fun runsOnThisPhone(modelId: String): Boolean =
        !isLiteRtLm(modelId) || com.craftflowtechnologies.meetingmind.core.common.DeviceCapabilityDetector.is64BitPhone()

    fun create(context: Context, modelStorage: ModelStorage, modelId: String): LanguageModel =
        if (isLiteRtLm(modelId)) LiteRtLmLanguageModel(context, modelStorage, modelId)
        else MediaPipeLanguageModel(context, modelStorage, modelId = modelId)
}
