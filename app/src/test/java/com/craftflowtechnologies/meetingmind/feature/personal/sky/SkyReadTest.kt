package com.craftflowtechnologies.meetingmind.feature.personal.sky

import com.craftflowtechnologies.meetingmind.core.billing.TieringMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyReadTest {

    @Test fun `at most twelve of the newest reflections are sent`() {
        val entries = (1..15).map { ReflectionEntry("e$it", "reflection $it", createdAt = it.toLong()) }
        val sent = SkyReadInput.select(entries)
        assertEquals(12, sent.size)
        assertEquals("reflection 15", sent.first())
        assertEquals("reflection 4", sent.last())
    }

    @Test fun `each reflection is cut to twelve hundred characters`() {
        val long = "x".repeat(3_000)
        val sent = SkyReadInput.select(listOf(ReflectionEntry("a", long, 1)))
        assertEquals(SkyReadInput.MAX_CHARS, sent.single().length)
    }

    @Test fun `the prompt names the theme and asks for no advice`() {
        val prompt = SkyReadPrompt.prompt("Inbox", listOf("first", "second"))
        assertTrue(prompt.contains("\"Inbox\""))
        assertTrue(prompt.contains("Entry 1: first"))
        assertTrue(prompt.contains("Entry 2: second"))
        assertTrue(prompt.contains("Do not give advice"))
    }

    @Test fun `a blank reply is not a read`() {
        assertNull(SkyReadPrompt.parse("   "))
        assertEquals("You kept coming back to it.", SkyReadPrompt.parse("  \"You kept coming back to it.\"  "))
    }

    @Test fun `the paid read is refused without a paid plan`() {
        assertFalse(SkyAccess.allows(canDeepSynthesis = false, mode = TieringMode.PRODUCTION))
    }

    @Test fun `the paid read is allowed with the paid capability`() {
        assertTrue(SkyAccess.allows(canDeepSynthesis = true, mode = TieringMode.PRODUCTION))
    }

    @Test fun `the paid read is allowed in closed testing, as Deep Synthesis allows it`() {
        assertTrue(SkyAccess.allows(canDeepSynthesis = false, mode = TieringMode.CLOSED_TESTING))
    }

    @Test fun `twelve long reflections are cut to what the small on-device model can hold`() {
        // The crash: twelve reflections of 1,200 characters were sent whole, far past a 1,280-token model.
        val entries = (1..12).map { ReflectionEntry("e$it", "word ".repeat(400), createdAt = it.toLong()) }
        val budget = SkyReadInput.budgetChars(SkyReadInput.SMALLEST_CONTEXT_TOKENS)
        val sent = SkyReadInput.fit(SkyReadInput.select(entries), budget)
        assertTrue("sent ${sent.sumOf { it.length }} of $budget", sent.sumOf { it.length } <= budget)
        assertTrue(sent.isNotEmpty())
        // The prompt, at 2.5 characters a token, leaves the reply its room.
        val promptChars = SkyReadPrompt.prompt("Inbox", sent).length
        assertTrue("prompt $promptChars chars", promptChars * 2 / 5 + SkyReadInput.REPLY_TOKENS <= SkyReadInput.SMALLEST_CONTEXT_TOKENS)
    }

    @Test fun `a larger model takes more of the month`() {
        val entries = (1..12).map { ReflectionEntry("e$it", "word ".repeat(400), createdAt = it.toLong()) }
        val small = SkyReadInput.fit(SkyReadInput.select(entries), SkyReadInput.budgetChars(1280))
        val large = SkyReadInput.fit(SkyReadInput.select(entries), SkyReadInput.budgetChars(4096))
        assertTrue(large.sumOf { it.length } > small.sumOf { it.length })
        assertEquals(SkyReadInput.select(entries).first().take(small.first().length), small.first())
    }

    @Test fun `a prompt is only sent when the reply still has room`() {
        val budget = com.craftflowtechnologies.meetingmind.ai.llm.OutputBudget
        assertEquals(SkyReadInput.REPLY_TOKENS, budget.forPrompt(promptTokens = 900, requested = SkyReadInput.REPLY_TOKENS, contextTokens = 1280))
        assertEquals(null, budget.forPrompt(promptTokens = 1200, requested = SkyReadInput.REPLY_TOKENS, contextTokens = 1280))
        assertEquals(null, budget.forPrompt(promptTokens = 4000, requested = SkyReadInput.REPLY_TOKENS, contextTokens = 4096))
        // Even a call asking for a tiny reply keeps some room for it.
        assertEquals(null, budget.forPrompt(promptTokens = 1279, requested = 1, contextTokens = 1280))
    }
}
