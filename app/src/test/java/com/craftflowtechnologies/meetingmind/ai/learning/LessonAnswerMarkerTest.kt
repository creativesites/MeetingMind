package com.craftflowtechnologies.meetingmind.ai.learning

import com.craftflowtechnologies.meetingmind.feature.learn.CheckKind
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class LessonAnswerMarkerTest {

    /** The history lecture's ARGUE check: three rubric points, six marks. */
    private val argue = StudyCheck(
        id = "argue",
        kind = CheckKind.ARGUE,
        prompt = "\"Germany bears the main responsibility.\" Give one point for and one against.",
        answer = "For: the blank cheque on 5 July. Against: Russia mobilised first on 30 July.",
        rubric = listOf(
            "A point for, with evidence: the blank cheque on 5 July",
            "A point against, with evidence: Russia mobilised first, on 30 July",
            "Names a historian and what they argue: Fischer or Clark, from 38:45"
        ),
        marks = 6,
        sourceMs = 38 * 60_000L + 45_000L
    )

    private val answer = "For: the blank cheque on 5 July let Austria push Serbia hard. " +
        "Against: Russia mobilised first, on 30 July."

    private val lecture = "Germany's blank cheque on 5 July. Russia mobilised first, on 30 July."

    // ------------------------------------------------------------- the model's marking

    @Test
    fun `a model reply is parsed into the marking, with the out-of from the check`() {
        val reply = """{"score": 4, "outOf": 99, "headline": "4 of 6. A solid answer.", "met": ["A point for"], "toImprove": ["Name a historian, lecture 38:45"]}"""
        val result = LessonAnswerMarker.parse(reply, argue)!!
        assertEquals(4, result.score)
        assertEquals(6, result.outOf)
        assertEquals("4 of 6. A solid answer.", result.headline)
        assertEquals(listOf("A point for"), result.met)
        assertEquals(listOf("Name a historian, lecture 38:45"), result.toImprove)
    }

    @Test
    fun `a reply wrapped in a code fence still parses, and a score above the marks is capped`() {
        val reply = "```json\n{\"score\": 9, \"headline\": \"Full marks.\"}\n```"
        val result = LessonAnswerMarker.parse(reply, argue)!!
        assertEquals(6, result.score)
    }

    @Test
    fun `a reply without a score or a headline is not a marking`() {
        assertNull(LessonAnswerMarker.parse("""{"headline": "Good."}""", argue))
        assertNull(LessonAnswerMarker.parse("""{"score": 3}""", argue))
        assertNull(LessonAnswerMarker.parse("""{"score": -1, "headline": "x"}""", argue))
        assertNull(LessonAnswerMarker.parse("not json at all", argue))
    }

    @Test
    fun `the prompt marks against the rubric and the lecture, and asks for JSON`() {
        val prompt = LessonAnswerMarker.prompt(argue, answer, lecture)
        assertTrue(prompt.contains("RUBRIC, out of 6 marks"))
        assertTrue(prompt.contains("- A point for, with evidence: the blank cheque on 5 July"))
        assertTrue(prompt.contains(lecture))
        assertTrue(prompt.contains("Never give credit for facts the lecture does not contain"))
        assertTrue(prompt.contains("\"outOf\": 6"))
    }

    @Test
    fun `mark uses the model's reply when it gives one`() = runBlocking {
        var sent = ""
        val marker = LessonAnswerMarker { prompt ->
            sent = prompt
            """{"score": 5, "outOf": 6, "headline": "5 of 6. Nearly there.", "met": [], "toImprove": []}"""
        }
        val result = marker.mark(argue, answer, lecture).getOrThrow()
        assertEquals("5 of 6. Nearly there.", result.headline)
        assertEquals(5, result.score)
        assertTrue(sent.contains("STUDENT'S ANSWER"))
    }

    // ------------------------------------------------------------- the phone's fallback

    @Test
    fun `the phone check counts a rubric point met when most of its key words are in the answer`() {
        val result = LessonAnswerMarker.heuristic(argue, answer)
        assertEquals(2, result.met.size)
        assertEquals(listOf("Names a historian and what they argue: Fischer or Clark, from 38:45"), result.toImprove.map { it.substringBefore(" (lecture") .removePrefix("Add: ") })
        assertEquals(4, result.score)
        assertEquals(6, result.outOf)
        assertTrue(result.headline, result.headline.startsWith("4 of 6."))
        assertTrue(result.headline.contains("Checked on your phone"))
        assertTrue(result.toImprove.single().endsWith("(lecture 38:45)"))
    }

    @Test
    fun `an answer with none of the key words meets no point`() {
        val result = LessonAnswerMarker.heuristic(argue, "I do not know.")
        assertTrue(result.met.isEmpty())
        assertEquals(0, result.score)
        assertEquals(3, result.toImprove.size)
    }

    @Test
    fun `no model reply falls back to the phone check, and the headline says so`() = runBlocking {
        val marker = LessonAnswerMarker { null }
        val result = marker.mark(argue, answer, lecture).getOrThrow()
        assertEquals(4, result.score)
        assertTrue(result.headline.contains("Checked on your phone"))
    }

    @Test
    fun `a failing model call falls back to the phone check too`() = runBlocking {
        val marker = LessonAnswerMarker { throw IllegalStateException("network down") }
        val result = marker.mark(argue, answer, lecture).getOrThrow()
        assertTrue(result.headline.contains("Checked on your phone"))
    }

    @Test
    fun `an unreadable model reply falls back to the phone check`() = runBlocking {
        val marker = LessonAnswerMarker { "Sorry, I cannot help with that." }
        val result = marker.mark(argue, answer, lecture).getOrThrow()
        assertTrue(result.headline.contains("Checked on your phone"))
    }

    @Test
    fun `an empty answer is not marked`() = runBlocking {
        val marker = LessonAnswerMarker { fail("the model must not be asked to mark an empty answer"); null }
        assertTrue(marker.mark(argue, "   ", lecture).isFailure)
    }

    @Test
    fun `with no AI set up the engine-backed marker falls back to the phone check without any network`() = runBlocking {
        val marker = LessonAnswerMarker.forEngine(com.craftflowtechnologies.meetingmind.ai.learning.LearningAiEngine())
        val result = marker.mark(argue, answer, lecture).getOrThrow()
        assertEquals(4, result.score)
        assertFalse(result.headline.isBlank())
        assertTrue(result.headline.contains("Checked on your phone"))
    }
}
