package com.craftflowtechnologies.meetingmind.ai.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelOutputCleanerTest {

    @Test
    fun `a closed reasoning block is removed`() {
        val raw = "<think>\nOkay, let me figure out what the user wants.\n</think>\n{\"summary\":\"Budget review\"}"
        assertEquals("{\"summary\":\"Budget review\"}", ModelOutputCleaner.clean(raw))
    }

    @Test
    fun `an unclosed reasoning block leaves nothing to save`() {
        assertEquals("", ModelOutputCleaner.clean("<think>The meeting seems to be about"))
    }

    @Test
    fun `a stray closing tag drops the reasoning before it`() {
        assertEquals("Answer.", ModelOutputCleaner.clean("so the answer is clear.</think>\nAnswer."))
    }

    @Test
    fun `turn markers and what follows them are cut`() {
        assertEquals("{\"a\":1}", ModelOutputCleaner.clean("{\"a\":1}<|im_end|>\n<|im_start|>user"))
        assertEquals("Hello", ModelOutputCleaner.clean("Hello<|end|><|user|>more"))
    }

    @Test
    fun `reasoning text is never salvaged as a summary`() {
        val raw = "<think>Okay, let me think about what this recording is about and what to write here.</think>"
        assertNull(MeetingIntelligenceJsonParser.salvagePlainSummary(raw))
    }
}
