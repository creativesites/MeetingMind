package com.craftflowtechnologies.meetingmind.ai.asr

import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Plain JVM tests for the word-timing path of [SherpaWhisperSpeechRecognizer.buildWords]. */
class SherpaWhisperWordTimingTest {

    private object NoModels : ModelStorage {
        override fun getModelDirectory(modelId: String): File = File(".")
        override fun isInstalled(modelId: String): Boolean = false
        override fun installedSizeBytes(modelId: String): Long = 0L
        override fun delete(modelId: String): Boolean = false
    }

    private val recognizer = SherpaWhisperSpeechRecognizer(NoModels, modelId = "test-model", checkpoints = null)

    @Test
    fun `missing timestamps spread words across the window in proportion to length`() {
        val words = recognizer.buildWords(
            text = "a internationalization is",
            tokens = arrayOf(" a", " internationalization", " is"),
            timestamps = floatArrayOf(),
            windowStartMs = 1000L,
            windowEndMs = 4000L
        )

        assertEquals(listOf("a", "internationalization", "is"), words.map { it.text })
        assertEquals(listOf("w1000_0", "w1000_1", "w1000_2"), words.map { it.id })

        // 3000 ms over 23 characters: "a" gets about 130 ms, the long word about 2600 ms.
        assertEquals(1000L, words[0].startMs)
        assertEquals(1130L, words[0].endMs)
        assertEquals(words[0].endMs, words[1].startMs)
        assertEquals(2609L, words[1].durationMs)
        assertTrue(words[1].durationMs > words[0].durationMs * 10)

        // Contiguous, in order, and the last word ends exactly at the window end.
        assertEquals(words[1].endMs, words[2].startMs)
        assertEquals(4000L, words[2].endMs)
    }

    @Test
    fun `short timestamp list is treated the same as missing timestamps`() {
        val words = recognizer.buildWords(
            text = "Hello big world",
            tokens = arrayOf(" Hello", " big", " world"),
            timestamps = floatArrayOf(0.0f),
            windowStartMs = 0L,
            windowEndMs = 1800L
        )

        // 5 + 3 + 5 = 13 characters over 1800 ms.
        assertEquals(listOf("Hello", "big", "world"), words.map { it.text })
        assertEquals(0L, words[0].startMs)
        assertEquals(692L, words[0].endMs)
        assertEquals(692L, words[1].startMs)
        assertEquals(1107L, words[1].endMs)
        assertEquals(1107L, words[2].startMs)
        assertEquals(1800L, words[2].endMs)
    }

    @Test
    fun `special tokens do not take part in the proportional split`() {
        val words = recognizer.buildWords(
            text = "Hi there",
            tokens = arrayOf("<|0.00|>", " Hi", " there", "<|2.00|>"),
            timestamps = floatArrayOf(),
            windowStartMs = 0L,
            windowEndMs = 2000L
        )

        assertEquals(listOf("Hi", "there"), words.map { it.text })
        assertEquals(0L, words[0].startMs)
        assertEquals(2000L, words[1].endMs)
    }
}
