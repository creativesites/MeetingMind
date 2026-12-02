package com.craftflowtechnologies.meetingmind.core.common

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.model.DeviceCapabilities

object DeviceCapabilityDetector {

    fun detect(context: Context): DeviceCapabilities {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)

        val totalRamBytes = if (memoryInfo.totalMem > 0) memoryInfo.totalMem else Runtime.getRuntime().maxMemory()
        val availRamBytes = if (memoryInfo.availMem > 0) memoryInfo.availMem else Runtime.getRuntime().freeMemory()
        val totalRamGb = (totalRamBytes.toDouble() / (1024 * 1024 * 1024)).toFloat().coerceAtLeast(1.0f)
        val availRamGb = (availRamBytes.toDouble() / (1024 * 1024 * 1024)).toFloat().coerceAtLeast(0.5f)

        val cpuArch = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        val isArm64 = Build.SUPPORTED_64_BIT_ABIS.any { it.contains("arm64") || it.contains("aarch64") } ||
                Build.SUPPORTED_ABIS.any { it.contains("arm64") || it.contains("aarch64") } ||
                cpuArch.contains("arm64") || cpuArch.contains("aarch64") || cpuArch.contains("x86_64")

        // Performance Tier
        val tier = when {
            totalRamGb >= 8.0f -> "High Performance"
            totalRamGb >= 5.5f -> "Standard Mobile"
            else -> "Entry Level / Battery Saver"
        }

        // Several speech models exist (Parakeet, Whisper, Omnilingual); which one suits depends on
        // the phone's memory and the language. The phone's own language is the best guess here.
        val recommendedAsr = recommendedAsrModelId(totalRamGb, java.util.Locale.getDefault().language)
        val recommendedLlm = recommendedLlmModelId(totalRamGb, is64Bit = isArm64)

        return DeviceCapabilities(
            totalRamGb = "%.1f".format(totalRamGb).toFloat(),
            availableRamGb = "%.1f".format(availRamGb).toFloat(),
            cpuArch = cpuArch,
            isArm64 = isArm64,
            recommendedAsrModelId = recommendedAsr,
            recommendedLlmModelId = recommendedLlm,
            devicePerformanceTier = tier
        )
    }

    /**
     * The language model to suggest: Gemma 4 E2B on a 64-bit phone with its recommended memory
     * (LiteRT-LM ships only 64-bit code), Qwen2.5 1.5B on a phone with enough for that, else
     * Qwen2.5 0.5B. Only ever a starting suggestion the user can override in Model Manager; it
     * never downloads anything. Pure (no Context), so the thresholds are unit-testable.
     */
    fun recommendedLlmModelId(totalRamGb: Float, is64Bit: Boolean = is64BitPhone()): String {
        val totalRamMb = totalRamGb * 1024f
        return when {
            is64Bit && totalRamMb >= ModelCatalog.gemma4E2bInstruct.recommendedRamMb -> ModelCatalog.gemma4E2bInstruct.id
            totalRamMb >= ModelCatalog.qwen25_1_5bInstruct.recommendedRamMb -> ModelCatalog.qwen25_1_5bInstruct.id
            else -> ModelCatalog.qwen25_0_5bInstruct.id
        }
    }

    /** True when this phone runs 64-bit code (and so can run LiteRT-LM models). True where unknown. */
    fun is64BitPhone(): Boolean =
        runCatching { android.os.Build.SUPPORTED_64_BIT_ABIS.isNotEmpty() }.getOrDefault(true)

    /** The speech model to suggest for [language] on a phone with [totalRamGb]. Pure, see [AsrModelResolver.recommended]. */
    fun recommendedAsrModelId(totalRamGb: Float, language: String?): String =
        AsrModelResolver.recommended(AsrModelResolver.ramMbOf(totalRamGb), language).id

    fun getAvailableStorageMb(): Long {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            (stat.availableBlocksLong * stat.blockSizeLong) / (1024 * 1024)
        } catch (e: Exception) {
            1024L
        }
    }
}
