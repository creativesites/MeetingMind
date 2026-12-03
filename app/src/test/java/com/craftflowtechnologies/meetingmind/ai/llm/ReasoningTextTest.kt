package com.craftflowtechnologies.meetingmind.ai.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReasoningTextTest {

    @Test
    fun `text without thinking is returned unchanged`() {
        assertEquals("Weekly planning call", ReasoningText.strip("Weekly planning call"))
    }

    @Test
    fun `a whole think block is removed`() {
        assertEquals("Budget review", ReasoningText.strip("<think>\nThe user wants a title.\n</think>\n\nBudget review"))
    }

    @Test
    fun `a closing tag alone means everything before it was thinking`() {
        assertEquals("Morning journal", ReasoningText.strip("The prompt asks for a short title.\n</think>\nMorning journal"))
    }

    @Test
    fun `an unclosed think block is cut off`() {
        assertEquals("Answer first", ReasoningText.strip("Answer first\n<think>and then it ran out of tokens"))
    }

    @Test
    fun `tags in any case are removed`() {
        assertEquals("Sprint retro", ReasoningText.strip("<THINK>hmm</Think>Sprint retro"))
    }

    @Test
    fun `only thinking leaves nothing`() {
        assertEquals("", ReasoningText.strip("<think>only reasoning here</think>"))
    }

    @Test
    fun `a title made of a think tag is never accepted`() {
        assertNull(RecordingTitles.parseTitleCandidate("</think>"))
        assertNull(RecordingTitles.parseTitleCandidate("<think>"))
        assertEquals("Morning journal", RecordingTitles.parseTitleCandidate("<think>\nShort title needed.\n</think>\nMorning journal"))
    }
}
