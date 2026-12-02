package com.craftflowtechnologies.meetingmind.ai.vad

import com.craftflowtechnologies.meetingmind.ai.transcript.SpeechRegion
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechCoverageTest {

    @Test
    fun `union merges overlapping regions`() {
        val merged = SpeechCoverage.union(listOf(SpeechRegion(0, 1_000)), listOf(SpeechRegion(500, 2_000), SpeechRegion(5_000, 6_000)))
        assertEquals(listOf(SpeechRegion(0, 2_000), SpeechRegion(5_000, 6_000)), merged)
        assertEquals(3_000, SpeechCoverage.speechMs(merged))
    }

    @Test
    fun `a loud stretch the detector missed is added`() {
        val out = SpeechCoverage.withMissedEnergy(listOf(SpeechRegion(0, 2_000)), listOf(10_000L until 14_000L), audioMs = 20_000)
        assertEquals(listOf(SpeechRegion(0, 2_000), SpeechRegion(10_000, 14_000)), out)
    }

    @Test
    fun `a loud stretch mostly covered already is not added again`() {
        val out = SpeechCoverage.withMissedEnergy(listOf(SpeechRegion(0, 3_000)), listOf(500L until 3_500L), audioMs = 20_000)
        assertEquals(listOf(SpeechRegion(0, 3_000)), out)
    }

    @Test
    fun `added stretches are clamped to the recording`() {
        val out = SpeechCoverage.withMissedEnergy(emptyList(), listOf(9_000L until 15_000L), audioMs = 10_000)
        assertEquals(listOf(SpeechRegion(9_000, 10_000)), out)
    }
}
