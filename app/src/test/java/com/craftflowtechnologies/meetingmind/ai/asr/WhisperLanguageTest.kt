package com.craftflowtechnologies.meetingmind.ai.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhisperLanguageTest {

    @Test
    fun `blank, null and auto mean auto-detect`() {
        assertEquals("", WhisperLanguage.toWhisperCode(null))
        assertEquals("", WhisperLanguage.toWhisperCode(""))
        assertEquals("", WhisperLanguage.toWhisperCode("   "))
        assertEquals("", WhisperLanguage.toWhisperCode("auto"))
        assertEquals("", WhisperLanguage.toWhisperCode(" AUTO "))
    }

    @Test
    fun `region suffixes are stripped`() {
        assertEquals("en", WhisperLanguage.toWhisperCode("en-US"))
        assertEquals("pt", WhisperLanguage.toWhisperCode("pt_BR"))
        assertEquals("zh", WhisperLanguage.toWhisperCode("zh-Hant"))
    }

    @Test
    fun `case and whitespace are normalised`() {
        assertEquals("en", WhisperLanguage.toWhisperCode("  EN "))
        assertEquals("fr", WhisperLanguage.toWhisperCode("Fr"))
    }

    @Test
    fun `three-letter app codes map to Whisper codes where Whisper has one`() {
        assertEquals("sn", WhisperLanguage.toWhisperCode("sna"))
        assertEquals("af", WhisperLanguage.toWhisperCode("afr"))
        assertEquals("sw", WhisperLanguage.toWhisperCode("swa"))
    }

    @Test
    fun `app codes Whisper does not support auto-detect`() {
        val unsupported = listOf("zul", "xho", "nde", "bem", "nya", "toi", "loz", "sot", "tsn", "lue", "lun", "kqn")
        for (code in unsupported) {
            assertEquals("Expected $code to auto-detect", "", WhisperLanguage.toWhisperCode(code))
        }
        assertEquals("", WhisperLanguage.toWhisperCode("zu"))
        assertEquals("", WhisperLanguage.toWhisperCode("xx"))
    }

    @Test
    fun `two-letter codes Whisper supports pass through`() {
        assertEquals("sn", WhisperLanguage.toWhisperCode("sn"))
        assertEquals("sw", WhisperLanguage.toWhisperCode("sw"))
        assertEquals("ja", WhisperLanguage.toWhisperCode("ja"))
        assertEquals("yue", WhisperLanguage.toWhisperCode("yue"))
    }

    @Test
    fun `supported set is Whisper large-v3's 100 language codes`() {
        assertEquals(100, WhisperLanguage.SUPPORTED_CODES.size)
        assertTrue(WhisperLanguage.SUPPORTED_CODES.containsAll(listOf("en", "sn", "af", "sw", "yue", "haw")))
    }
}
