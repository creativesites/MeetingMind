package com.craftflowtechnologies.meetingmind.ai.asr

import com.craftflowtechnologies.meetingmind.ai.transcript.CanonicalWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhisperHallucinationFilterTest {

    private fun words(vararg texts: String): List<CanonicalWord> =
        texts.mapIndexed { i, text ->
            CanonicalWord(id = "w0_$i", text = text, startMs = i * 100L, endMs = i * 100L + 100L)
        }

    private fun texts(list: List<CanonicalWord>): List<String> = list.map { it.text }

    @Test
    fun `drops a window that is only a silence phrase, ignoring case and punctuation`() {
        assertTrue(WhisperHallucinationFilter.clean(words("Thank", "you.")).isEmpty())
        assertTrue(WhisperHallucinationFilter.clean(words("Thanks", "for", "watching!")).isEmpty())
        assertTrue(WhisperHallucinationFilter.clean(words("Please", "subscribe")).isEmpty())
        assertTrue(WhisperHallucinationFilter.clean(words("Bye.")).isEmpty())
        assertTrue(WhisperHallucinationFilter.clean(words("you")).isEmpty())
        assertTrue(WhisperHallucinationFilter.clean(words("Music")).isEmpty())
    }

    @Test
    fun `matches the Amara subtitle credit despite the dot in amara org`() {
        val credit = words("Subtitles", "by", "the", "Amara.org", "community")
        assertTrue(WhisperHallucinationFilter.clean(credit).isEmpty())
    }

    @Test
    fun `keeps a silence phrase that is part of real speech`() {
        val speech = words("thank", "you", "for", "the", "update", "on", "the", "budget")
        assertEquals(listOf("thank", "you", "for", "the", "update", "on", "the", "budget"), texts(WhisperHallucinationFilter.clean(speech)))
    }

    @Test
    fun `collapses a one-word run repeated three or more times`() {
        val cleaned = WhisperHallucinationFilter.clean(words("so", "so", "so", "we", "go"))
        assertEquals(listOf("so", "we", "go"), texts(cleaned))
    }

    @Test
    fun `collapses a two-word phrase repeated`() {
        val cleaned = WhisperHallucinationFilter.clean(words("I", "think", "I", "think", "I", "think", "I", "think"))
        assertEquals(listOf("I", "think"), texts(cleaned))
    }

    @Test
    fun `collapses a four-word phrase repeated three times and keeps what follows`() {
        val input = words("a", "b", "c", "d", "a", "b", "c", "d", "a", "b", "c", "d", "end")
        assertEquals(listOf("a", "b", "c", "d", "end"), texts(WhisperHallucinationFilter.clean(input)))
    }

    @Test
    fun `keeps a phrase repeated only twice`() {
        val input = words("no", "no", "we", "should", "go")
        assertEquals(listOf("no", "no", "we", "should", "go"), texts(WhisperHallucinationFilter.clean(input)))
    }

    @Test
    fun `keeps the first occurrence timing of a collapsed run`() {
        val input = words("the", "the", "the", "plan")
        val cleaned = WhisperHallucinationFilter.clean(input)
        assertEquals(0L, cleaned[0].startMs)
        assertEquals("plan", cleaned[1].text)
        assertEquals(300L, cleaned[1].startMs)
    }

    @Test
    fun `drops bracketed and music-symbol annotation words`() {
        val input = words("[Music]", "We", "(applause)", "ship", "♪", "it")
        assertEquals(listOf("We", "ship", "it"), texts(WhisperHallucinationFilter.clean(input)))
    }

    @Test
    fun `keeps ordinary words and returns empty for empty input`() {
        assertEquals(listOf("Hello", "team"), texts(WhisperHallucinationFilter.clean(words("Hello", "team"))))
        assertTrue(WhisperHallucinationFilter.clean(emptyList()).isEmpty())
    }
}
