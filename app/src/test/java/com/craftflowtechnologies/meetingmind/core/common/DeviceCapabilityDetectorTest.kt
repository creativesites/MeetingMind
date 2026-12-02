package com.craftflowtechnologies.meetingmind.core.common

import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceCapabilityDetectorTest {

    @Test
    fun `recommends the Lightweight model well below the 1_5B recommendedRamMb threshold`() {
        assertEquals(
            ModelCatalog.qwen25_0_5bInstruct.id,
            DeviceCapabilityDetector.recommendedLlmModelId(totalRamGb = 2.0f)
        )
    }

    @Test
    fun `recommends Gemma 4 on a 64-bit phone with plenty of memory`() {
        assertEquals(
            ModelCatalog.gemma4E2bInstruct.id,
            DeviceCapabilityDetector.recommendedLlmModelId(totalRamGb = 8.0f)
        )
    }

    @Test
    fun `recommends the Recommended model between its threshold and Gemma's`() {
        assertEquals(
            ModelCatalog.qwen25_1_5bInstruct.id,
            DeviceCapabilityDetector.recommendedLlmModelId(totalRamGb = 5.0f)
        )
    }

    @Test
    fun `never recommends Gemma 4 on a 32-bit phone, which can't run it`() {
        assertEquals(
            ModelCatalog.qwen25_1_5bInstruct.id,
            DeviceCapabilityDetector.recommendedLlmModelId(totalRamGb = 8.0f, is64Bit = false)
        )
    }

    @Test
    fun `recommends the Recommended model exactly at the threshold`() {
        val thresholdGb = ModelCatalog.qwen25_1_5bInstruct.recommendedRamMb / 1024f
        assertEquals(
            ModelCatalog.qwen25_1_5bInstruct.id,
            DeviceCapabilityDetector.recommendedLlmModelId(totalRamGb = thresholdGb)
        )
    }

    @Test
    fun `recommends the Lightweight model just under the threshold`() {
        val thresholdGb = ModelCatalog.qwen25_1_5bInstruct.recommendedRamMb / 1024f
        assertEquals(
            ModelCatalog.qwen25_0_5bInstruct.id,
            DeviceCapabilityDetector.recommendedLlmModelId(totalRamGb = thresholdGb - 0.1f)
        )
    }

    @Test
    fun `the speech model suggestion follows the language and the phone's memory`() {
        assertEquals(ModelCatalog.parakeetTdtV3Int8.id, DeviceCapabilityDetector.recommendedAsrModelId(8.0f, "en"))
        assertEquals(ModelCatalog.omnilingualAsr300mInt8.id, DeviceCapabilityDetector.recommendedAsrModelId(8.0f, "sn"))
        assertEquals(ModelCatalog.whisperTurboInt8.id, DeviceCapabilityDetector.recommendedAsrModelId(8.0f, "ja"))
    }
}
