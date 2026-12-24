package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Robolectric for org.json. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalQuestionsTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val text = "Back to back meetings again, and I said yes to two more things I didn't need to. The walk at lunch helped."

    private fun entry(id: String, daysAgo: Long, vararg paragraphs: String, sealed: Boolean = false, hidden: Boolean = false) = JournalEntry(
        id, today.minusDays(daysAgo), 100 - daysAgo, id, paragraphs.toList(),
        sealedUntil = if (sealed) today.plusDays(30) else null, noResurface = hidden
    )

    private class Silent : LanguageModel {
        var sent = ""
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
            sent = prompt
            return AiResult.Success("""{"ask":false,"why":"w"}""")
        }
    }

    @Test fun `a question must quote the page, or nobody sees it`() {
        assertNotNull(JournalQuestions.grounded("said yes to two more things", "What would no have cost you?", text, emptyList()))
        // Curly marks and case are forgiven.
        assertNotNull(JournalQuestions.grounded("I DIDN’T NEED TO", "Who was it for?", text, emptyList()))
        assertNull(JournalQuestions.grounded("my manager shouted", "What happened?", text, emptyList()))
        // Never inside a longer word, never one word, never a statement.
        assertNull(JournalQuestions.grounded("back to back meet", "What happened?", text, emptyList()))
        assertNull(JournalQuestions.grounded("meetings", "What happened?", text, emptyList()))
        assertNull(JournalQuestions.grounded("two more things", "You should rest.", text, emptyList()))
        val asked = listOf(WritingQuestion("two more things", "Which one first?"))
        assertNull(JournalQuestions.grounded("Two more things", "Why did you agree?", text, asked))
    }

    @Test fun `silence, care and nonsense are read as they are`() {
        val ask = WritingAsk(text)
        assertEquals(WritingOutcome.Quiet("just chores"), JournalQuestions.parse("""{"ask":false,"why":"just chores"}""", ask))
        assertEquals(WritingOutcome.Care, JournalQuestions.parse("""{"ask":false,"care":true,"why":"x"}""", ask))
        assertEquals(WritingOutcome.Quiet(""), JournalQuestions.parse("Sure! How was your day?", ask))
        assertEquals(WritingOutcome.Quiet(""), JournalQuestions.parse("""{"ask":true,"quote":"not on the page","question":"Why?"}""", ask))
        val asked = JournalQuestions.parse("""Here: {"ask":true,"quote":"The walk at lunch helped","question":"What did it give you?"}""", ask)
        assertEquals(WritingOutcome.Asked(WritingQuestion("The walk at lunch helped", "What did it give you?")), asked)
    }

    @Test fun `a pause counts only after enough new writing, three times a page at most`() {
        assertFalse(JournalQuestions.due("Short.", 0, 0))
        assertTrue(JournalQuestions.due(text, 0, 0))
        assertFalse(JournalQuestions.due(text, text.length - 10, 1))
        assertFalse(JournalQuestions.due(text, 0, JournalQuestions.MAX_PER_PAGE))
        assertTrue(JournalQuestions.pauseMs("A thought.") < JournalQuestions.pauseMs("A thought and"))
    }

    @Test fun `the model never reads sealed or hidden pages, and a phone model gets this page alone`() = runBlocking {
        val entries = listOf(
            entry("a", 1, "Open words about the garden."),
            entry("b", 2, "Sealed words.", sealed = true),
            entry("c", 3, "Hidden words.", hidden = true)
        )
        for (tokens in listOf(32_000, 4_000)) {
            val model = Silent()
            JournalQuestions.ask(WritingAsk(text), entries, today) { model to tokens }
            assertTrue(model.sent.contains(text))
            assertEquals(tokens >= 32_000, model.sent.contains("Open words about the garden."))
            assertFalse(model.sent.contains("Sealed words."))
            assertFalse(model.sent.contains("Hidden words."))
        }
        assertTrue(JournalQuestions.ask(WritingAsk(text), entries, today) { null } is WritingOutcome.Unavailable)
    }

    @Test fun `a blank page starts from your own unfinished lines`() {
        val entries = listOf(
            entry("a", 1, "Tomorrow I will call the landlord about the roof."),
            entry("b", 2, "I am worried about the exam on Friday."),
            entry("c", 3, "I am afraid of the hidden thing here.", hidden = true)
        )
        val starters = JournalQuestions.starters(entries, today)
        assertEquals(listOf("Did it happen?", "Where is that now?"), starters.map { it.question })
        assertEquals("Yesterday", starters[0].whenLine(today))
        assertTrue(starters.none { it.line.contains("hidden") })
        // A plan written today hasn't had its tomorrow.
        assertTrue(JournalQuestions.starters(listOf(entry("d", 0, "Tomorrow I will call the landlord.")), today).isEmpty())
    }

    @Test fun `lines worth keeping are whole sentences, not questions`() {
        assertEquals(listOf("The walk at lunch helped."), JournalQuestions.keepable("Ok then. The walk at lunch helped. Why do I always do this?"))
    }
}
