package com.craftflowtechnologies.meetingmind.core.setup

import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupGuideTest {
    private val all = SetupPart.entries.flatMap { SetupGuide.modelsFor(it, 8f) }.map { it.id }.toSet()

    @Test fun `a new phone needs all three jobs`() {
        val s = SetupGuide.compute(8f, { false })
        assertFalse(s.ready)
        assertTrue(s.needsAttention)
        assertEquals(0, s.doneCount)
        assertEquals(SetupPart.entries.flatMap { SetupGuide.modelsFor(it, 8f) }.sumOf { it.sizeBytes }, s.remainingBytes)
        assertEquals("0 of 3 ready on this phone", s.headline)
        assertTrue(s.detail.contains("One of each is enough"))
        assertEquals(s.part(SetupPart.HEAR).remainingBytes, s.essentialBytes)
    }

    @Test fun `a phone that can transcribe isn't blocked, and is still told about the other two jobs`() {
        val hearing = SetupGuide.modelsFor(SetupPart.HEAR, 8f).map { it.id }.toSet()
        val s = SetupGuide.compute(8f, { it in hearing })
        assertTrue(s.canTranscribe)
        assertFalse(s.needsAttention) // the record screen doesn't warn
        assertFalse(s.offlineReady) // but one speech model is not "ready" (founder brief, 2026-12-03)
        assertEquals("1 of 3 ready on this phone", s.headline)
        assertEquals("Recordings become transcripts. Add Who spoke and Thinking for real notes.", s.detail)
        assertEquals(0L, s.essentialBytes)
    }

    @Test fun `with internet mode a lone language model is not an alarm`() {
        val s = SetupGuide.compute(8f, { it == ModelCatalog.phi4MiniInstruct.id }, profile = ProcessingProfile.INTERNET, hasGeminiKey = true)
        assertFalse(s.thinkingOnly)
        assertFalse(s.needsAttention)
    }

    @Test fun `a language model alone is the classic mistake, and is called out`() {
        val s = SetupGuide.compute(8f, { it == ModelCatalog.phi4MiniInstruct.id })
        assertTrue(s.part(SetupPart.THINK).installed) // any thinker counts, not just the recommended one
        assertTrue(s.thinkingOnly)
        assertEquals("1 of 3 ready on this phone", s.headline)
        assertTrue(s.detail.startsWith("Get Hearing"))
    }

    @Test fun `everything installed means ready and quiet`() {
        val s = SetupGuide.compute(8f, { it in all })
        assertTrue(s.offlineReady && s.ready)
        assertFalse(s.needsAttention)
        assertEquals(0L, s.remainingBytes)
    }

    @Test fun `internet mode with a key is ready without downloads, without a key it isn't`() {
        assertTrue(SetupGuide.compute(8f, { false }, profile = ProcessingProfile.INTERNET, hasGeminiKey = true).let { it.ready && !it.needsAttention })
        assertTrue(SetupGuide.compute(8f, { false }, profile = ProcessingProfile.INTERNET, hasGeminiKey = false).needsAttention)
    }

    @Test fun `smaller phones get the smaller thinker`() {
        assertEquals(ModelCatalog.qwen25_0_5bInstruct.id, SetupGuide.recommendedThinker(3f).id)
        assertEquals(ModelCatalog.qwen25_1_5bInstruct.id, SetupGuide.recommendedThinker(5f).id)
        assertEquals(ModelCatalog.gemma4E2bInstruct.id, SetupGuide.recommendedThinker(8f).id)
    }

    @Test fun `downloads show as progress for their job`() {
        val parakeet = ModelCatalog.parakeetTdtV3Int8
        val s = SetupGuide.compute(8f, { it == ModelCatalog.sileroVad.id }, mapOf(parakeet.id to DownloadProgress(parakeet.sizeBytes / 2, parakeet.sizeBytes, running = true)))
        val hear = s.part(SetupPart.HEAR)
        assertTrue(hear.downloading)
        assertEquals(0.5f, hear.progress, 0.02f)
        assertTrue(s.downloading && s.headline.startsWith("Getting your phone ready"))
    }

    @Test fun `sizes read like people talk`() {
        assertEquals("1.6 GB", SetupGuide.formatBytes(1_598_556_720L))
        assertEquals("652 MB", SetupGuide.formatBytes(652_184_281L))
    }

    @Test fun `any speech model counts as hearing, not only Parakeet`() {
        val have = setOf(ModelCatalog.sileroVad.id, ModelCatalog.whisperTurboInt8.id)
        val hear = SetupGuide.compute(8f, { it in have }).part(SetupPart.HEAR)
        assertTrue(hear.installed)
        assertFalse(hear.models.any { it.id == ModelCatalog.parakeetTdtV3Int8.id })
    }

    @Test fun `with a speech model but no helper only the small helper is left to fetch`() {
        val hear = SetupGuide.compute(8f, { it == ModelCatalog.omnilingualAsr300mInt8.id }).part(SetupPart.HEAR)
        assertFalse(hear.installed)
        assertEquals(ModelCatalog.sileroVad.sizeBytes, hear.models.filterNot { it.id == ModelCatalog.omnilingualAsr300mInt8.id }.sumOf { it.sizeBytes })
        assertTrue(hear.models.any { it.id == ModelCatalog.omnilingualAsr300mInt8.id })
    }

    @Test fun `with no speech model the one suggested follows the language`() {
        val shona = SetupGuide.compute(8f, { false }, language = "sna").part(SetupPart.HEAR)
        assertTrue(shona.models.any { it.id == ModelCatalog.omnilingualAsr300mInt8.id })
        val english = SetupGuide.compute(8f, { false }, language = "en").part(SetupPart.HEAR)
        assertTrue(english.models.any { it.id == ModelCatalog.parakeetTdtV3Int8.id })
    }

    @Test fun `a speech model other than the suggested one downloading shows as progress`() {
        val turbo = ModelCatalog.whisperTurboInt8
        val s = SetupGuide.compute(8f, { it == ModelCatalog.sileroVad.id }, mapOf(turbo.id to DownloadProgress(turbo.sizeBytes / 4, turbo.sizeBytes, running = true)))
        val hear = s.part(SetupPart.HEAR)
        assertTrue(hear.downloading)
        assertEquals(0.25f, hear.progress, 0.02f)
    }

    @Test fun `a speech model that can't hear the language doesn't count, and is named`() {
        val have = setOf(ModelCatalog.sileroVad.id, ModelCatalog.parakeetTdtV3Int8.id)
        val s = SetupGuide.compute(8f, { it in have }, language = "sna")
        val hear = s.part(SetupPart.HEAR)
        assertFalse(hear.installed)
        assertTrue(hear.languageMismatch)
        assertEquals(listOf(ModelCatalog.parakeetTdtV3Int8.id), hear.notForLanguage.map { it.id })
        assertEquals(ModelCatalog.omnilingualAsr300mInt8.id, hear.suggested?.id)
        assertFalse(s.canTranscribe)
        assertEquals("Parakeet can't hear Shona", s.headline)
    }

    @Test fun `the model doing each job is the one on the phone, not the suggested one`() {
        val have = setOf(ModelCatalog.sileroVad.id, ModelCatalog.whisperTurboInt8.id, ModelCatalog.speakerDiarization.id, ModelCatalog.deepseekR1DistillQwen15b.id)
        val s = SetupGuide.compute(8f, { it in have }, language = "en")
        assertTrue(s.offlineReady)
        assertEquals(ModelCatalog.whisperTurboInt8.id, s.part(SetupPart.HEAR).inUse?.id)
        assertEquals(ModelCatalog.speakerDiarization.id, s.part(SetupPart.SPEAKERS).inUse?.id)
        assertEquals(ModelCatalog.deepseekR1DistillQwen15b.id, s.part(SetupPart.THINK).inUse?.id)
        assertEquals("All set on this phone", s.headline)
    }

    @Test fun `the selected language model is the one in use when it is installed`() {
        val have = setOf(ModelCatalog.qwen25_0_5bInstruct.id, ModelCatalog.phi4MiniInstruct.id)
        val s = SetupGuide.compute(8f, { it in have }, selectedLlmId = ModelCatalog.qwen25_0_5bInstruct.id)
        assertEquals(ModelCatalog.qwen25_0_5bInstruct.id, s.part(SetupPart.THINK).inUse?.id)
    }

    @Test fun `asking for Hearing also brings Who spoke`() {
        assertEquals(setOf(SetupPart.HEAR, SetupPart.SPEAKERS), SetupGuide.partsToFetch(listOf(SetupPart.HEAR)))
        assertEquals(setOf(SetupPart.THINK), SetupGuide.partsToFetch(listOf(SetupPart.THINK)))
    }

    @Test fun `every model has plain words and a job`() {
        ModelCatalog.entries.forEach { m ->
            val w = ModelWords.of(m.id)
            assertTrue(m.id, w != null && w.name.isNotBlank() && w.goodFor.isNotBlank())
            assertTrue(m.id, SetupPart.of(m) != null)
        }
        assertFalse(SetupPart.HEAR.choices().any { it.id == ModelCatalog.sileroVad.id })
        assertEquals(4, SetupPart.THINK.choices().size)
    }
}
