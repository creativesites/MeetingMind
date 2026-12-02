package com.craftflowtechnologies.meetingmind.ai.modelmanagement

import com.craftflowtechnologies.meetingmind.ai.llm.LocalLanguageModels
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogPinningTest {

    @Test
    fun `every offered model file has a pinned size and checksum`() {
        ModelCatalog.entries.flatMap { it.files }.forEach { file ->
            assertTrue("${file.fileName} has no sha256", file.sha256.length == 64)
            assertTrue("${file.fileName} has no size", file.sizeBytes > 0)
        }
    }

    @Test
    fun `a model waiting for its checksum is never offered`() {
        val offered = ModelCatalog.entries.map { it.id }.toSet()
        ModelCatalog.awaitingChecksum.forEach { assertFalse(it.id in offered) }
    }

    @Test
    fun `Gemma 4 is offered and runs on LiteRT-LM`() {
        assertTrue(ModelCatalog.gemma4E2bInstruct in ModelCatalog.entries)
        assertTrue(LocalLanguageModels.isLiteRtLm(ModelCatalog.gemma4E2bInstruct.id))
    }

    @Test
    fun `task files run on MediaPipe`() {
        assertFalse(LocalLanguageModels.isLiteRtLm(ModelCatalog.qwen25_1_5bInstruct.id))
        assertFalse(LocalLanguageModels.isLiteRtLm(ModelCatalog.phi4MiniInstruct.id))
    }
}
