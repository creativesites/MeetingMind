package com.craftflowtechnologies.meetingmind.ai.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TranscriptGoldenSetTest {

    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `case and punctuation are not errors`() {
        val ref = TranscriptGoldenSet.words("We ship on Friday.")
        val hyp = TranscriptGoldenSet.words("we ship on friday")
        assertEquals(0, TranscriptGoldenSet.wordErrors(ref, hyp))
    }

    @Test
    fun `substitutions deletions and insertions each count once`() {
        val ref = listOf("a", "b", "c", "d")
        assertEquals(1, TranscriptGoldenSet.wordErrors(ref, listOf("a", "x", "c", "d")))
        assertEquals(1, TranscriptGoldenSet.wordErrors(ref, listOf("a", "c", "d")))
        assertEquals(1, TranscriptGoldenSet.wordErrors(ref, listOf("a", "b", "c", "d", "e")))
        assertEquals(4, TranscriptGoldenSet.wordErrors(ref, emptyList()))
    }

    @Test
    fun `only recordings with a reference are cases`() {
        val dir = tmp.newFolder()
        dir.resolve("one.m4a").writeText("x")
        dir.resolve("one.ref.txt").writeText("hello")
        dir.resolve("two.wav").writeText("x")
        dir.resolve("notes.txt").writeText("x")
        assertEquals(listOf("one.m4a"), TranscriptGoldenSet.cases(dir).map { it.first.name })
    }

    @Test
    fun `the report gives overall word error rate`() {
        val report = TranscriptGoldenSet.report(listOf(
            TranscriptGoldenSet.Result("a.m4a", "asr", referenceWords = 100, errors = 10, hypothesisWords = 95, audioMs = 60_000, vadSpeechMs = 45_000, elapsedMs = 30_000),
            TranscriptGoldenSet.Result("b.m4a", "asr", referenceWords = 100, errors = 30, hypothesisWords = 80, audioMs = 60_000, vadSpeechMs = 30_000, elapsedMs = 30_000)
        ))
        assertTrue(report, report.contains("Overall word error rate: 20.0%"))
        assertTrue(report, report.contains("0.50× real time"))
        assertTrue(report, report.contains("| b.m4a | 30.0% | 100 | 80 | 50.0% | 30s |"))
    }
}
