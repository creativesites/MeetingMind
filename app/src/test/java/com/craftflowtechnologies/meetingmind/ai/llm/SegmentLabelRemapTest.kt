package com.craftflowtechnologies.meetingmind.ai.llm

import com.craftflowtechnologies.meetingmind.core.model.Decision
import org.junit.Assert.assertEquals
import org.junit.Test

class SegmentLabelRemapTest {

    @Test
    fun `short line labels map back to real segment ids`() {
        val extraction = ChunkExtraction(
            decisions = listOf(Decision(id = "d1", meetingId = "m", text = "Ship Friday", sourceSegmentIds = listOf("L2", "L3", "L2")))
        )
        val out = extraction.withSegmentIds(mapOf("L1" to "seg-a", "L2" to "seg-b", "L3" to "seg-c"))
        assertEquals(listOf("seg-b", "seg-c"), out.decisions.single().sourceSegmentIds)
    }

    @Test
    fun `a real id the model copied anyway is kept`() {
        val extraction = ChunkExtraction(
            decisions = listOf(Decision(id = "d1", meetingId = "m", text = "x", sourceSegmentIds = listOf("seg-a")))
        )
        assertEquals(listOf("seg-a"), extraction.withSegmentIds(mapOf("L1" to "seg-a")).decisions.single().sourceSegmentIds)
    }
}
