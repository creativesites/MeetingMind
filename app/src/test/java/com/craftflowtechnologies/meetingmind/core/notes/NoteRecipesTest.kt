package com.craftflowtechnologies.meetingmind.core.notes

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.notes.NotePolishEngine
import com.craftflowtechnologies.meetingmind.ai.notes.RecordingNoteBuilder
import com.craftflowtechnologies.meetingmind.core.model.ActionItem
import com.craftflowtechnologies.meetingmind.core.model.Decision
import com.craftflowtechnologies.meetingmind.core.model.MeetingSummary
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoteRecipesTest {

    private val meetingSegments = listOf(
        TranscriptSegment("s1", "m1", "spk_0", "Alex", 0L, 6_000L, "We decided to ship on Friday."),
        TranscriptSegment("s2", "m1", "spk_1", "Sam", 6_500L, 12_000L, "I will send the release notes.")
    )

    private val meetingSummary = MeetingSummary(
        title = "Release",
        summary = "The team agreed on a Friday release.",
        topics = listOf("Release timing"),
        decisions = listOf(Decision("d1", "m1", "Ship on Friday")),
        actionItems = listOf(ActionItem(id = "a1", meetingId = "m1", task = "Send release notes", assigneeName = "Sam")),
        questions = emptyList()
    )

    private fun promptFor(type: RecordingType): String {
        val model = object : LanguageModel {
            override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> =
                AiResult.Success("")
        }
        return NotePolishEngine(model).buildPrompt(type, meetingSegments, null)
    }

    @Test
    fun `every RecordingType maps to exactly one recipe`() {
        for (type in RecordingType.values()) {
            val owners = NoteRecipes.all.filter { type in it.types }
            assertEquals("$type should be in exactly one recipe", 1, owners.size)
            assertEquals(owners.single(), NoteRecipes.forType(type))
        }
    }

    @Test
    fun `no type appears in two recipes and there are twelve recipes`() {
        val allTypes = NoteRecipes.all.flatMap { it.types }
        assertEquals(allTypes.size, allTypes.toSet().size)
        assertEquals(12, NoteRecipes.all.size)
        assertEquals(RecordingType.values().toSet(), allTypes.toSet())
    }

    @Test
    fun `recipe ids are unique and every recipe has sections with unique keys`() {
        assertEquals(NoteRecipes.all.size, NoteRecipes.all.map { it.id }.toSet().size)
        NoteRecipes.all.forEach { recipe ->
            assertTrue("${recipe.id} has no sections", recipe.sections.isNotEmpty())
            assertEquals(recipe.id, recipe.sections.size, recipe.sections.map { it.key }.toSet().size)
            assertNotNull(recipe.topicsTitle)
        }
    }

    @Test
    fun `meeting prompt asks for Decided and forbids empty headings`() {
        val prompt = promptFor(RecordingType.MEETING)
        assertTrue(prompt.contains("## Decided"))
        assertTrue(prompt.contains("never write an empty heading"))
    }

    @Test
    fun `consultation prompt carries the no-diagnosis rule`() {
        val prompt = promptFor(RecordingType.CONSULTATION)
        assertTrue(prompt.contains("never add a diagnosis, medicine, dose or advice"))
    }

    @Test
    fun `meeting note uses Decided and To do headings from the recipe`() {
        val generated = RecordingNoteBuilder.build(
            noteId = "n1",
            meetingId = "m1",
            recordingType = RecordingType.MEETING,
            segments = meetingSegments,
            summary = meetingSummary
        )
        val headings = generated.blocks.filter { it.type == NoteBlockType.HEADING_2 }.map { it.content.text }
        assertTrue(headings.contains("Decided"))
        assertTrue(headings.contains("To do"))
        assertTrue(headings.contains("The gist"))
    }
}
