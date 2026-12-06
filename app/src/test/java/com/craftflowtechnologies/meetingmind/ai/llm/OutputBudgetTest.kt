package com.craftflowtechnologies.meetingmind.ai.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutputBudgetTest {

    @Test
    fun `the requested budget is kept when there is room`() {
        assertEquals(700, OutputBudget.forPrompt(promptTokens = 2_000, requested = 700, contextTokens = 4_096))
    }

    @Test
    fun `the budget shrinks to the room left`() {
        assertEquals(4_096 - 3_700 - 16, OutputBudget.forPrompt(promptTokens = 3_700, requested = 700, contextTokens = 4_096))
    }

    @Test
    fun `a prompt that leaves no useful room is refused`() {
        assertNull(OutputBudget.forPrompt(promptTokens = 4_050, requested = 700, contextTokens = 4_096))
    }

    @Test
    fun `prompt formats exist for every installed-format model`() {
        listOf("llm_qwen2_5_1_5b_instruct", "llm_qwen2_5_0_5b_instruct", "llm_phi_4_mini_instruct", "llm_deepseek_r1_distill_qwen_1_5b")
            .forEach { id -> assert(LocalPromptFormat.forModel(id) != null) { "no format for $id" } }
        // DeepSeek answers straight away: its answer turn opens with an empty, closed thinking block.
        assert(LocalPromptFormat.DEEPSEEK_R1.modelPrefix.contains("</think>"))
    }
}
