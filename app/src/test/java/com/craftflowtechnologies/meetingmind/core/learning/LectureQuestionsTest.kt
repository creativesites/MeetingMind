package com.craftflowtechnologies.meetingmind.core.learning

import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType
import com.craftflowtechnologies.meetingmind.feature.learn.SubjectStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The validator that every AI or offline question passes, and the offline generator. */
class LectureQuestionsTest {

    private val lecture = "A car covers 60 km in 1.5 hours, so its average speed is 40 km/h. " +
        "The competitive inhibitor raises the apparent Km. The enzyme was discovered in 1913. " +
        "Hydrogen bonds hold the helix together."

    private fun grounded(prompt: String, type: LearningActivityType = LearningActivityType.EXPLAIN_WHY, quote: String = "raises the apparent Km") =
        DraftQuestion(type = type, prompt = prompt, answer = "Model answer", quote = quote)

    private fun validate(vararg d: DraftQuestion, style: SubjectStyle = SubjectStyle.SCIENCE) =
        LectureQuestions.validate(d.toList(), lecture, style)

    @Test fun `a question with no evidence is dropped`() {
        val out = validate(DraftQuestion(LearningActivityType.EXPLAIN_WHY, "Why does the inhibitor raise Km?", "Because it competes."))
        assertTrue(out.isEmpty())
    }

    @Test fun `a quote the transcript does not contain is dropped`() {
        val out = validate(grounded("Why does the inhibitor raise Km?", quote = "the enzyme doubles its speed overnight"))
        assertTrue(out.isEmpty())
    }

    @Test fun `a quote from the transcript keeps the question, and a time inside the recording does too`() {
        val byQuote = grounded("Why does the inhibitor raise Km in this case?")
        val byTime = DraftQuestion(LearningActivityType.EXPLAIN_WHY, "Why is hydrogen bonding important here?", "Answer", sourceMs = 41_000L)
        assertEquals(2, LectureQuestions.validate(listOf(byQuote, byTime), lecture, SubjectStyle.SCIENCE, lectureEndMs = 60_000L).size)
    }

    @Test fun `a time after the end of the recording is not evidence`() {
        val late = DraftQuestion(LearningActivityType.EXPLAIN_WHY, "Why is hydrogen bonding important here?", "Answer", sourceMs = 90_000L)
        assertTrue(LectureQuestions.validate(listOf(late), lecture, SubjectStyle.SCIENCE, lectureEndMs = 60_000L).isEmpty())
    }

    @Test fun `boilerplate prompts are dropped`() {
        val out = validate(grounded("Explain the significance of Km in this context."))
        assertTrue(out.isEmpty())
    }

    @Test fun `a worked problem with no number and no steps becomes an explain-why question`() {
        val out = validate(grounded("Work through how the inhibitor changes Km.", LearningActivityType.WORKED_PROBLEM))
        assertEquals(LearningActivityType.EXPLAIN_WHY, out.single().type)
    }

    @Test fun `a worked problem with a number is kept with its number`() {
        val d = DraftQuestion(
            LearningActivityType.WORKED_PROBLEM, "A car covers 60 km in 1.5 hours. What is its speed?", "40 km/h",
            quote = "covers 60 km in 1.5 hours", numericAnswer = 40.0, unit = "km/h", tolerance = 0.1
        )
        val out = validate(d, style = SubjectStyle.QUANTITATIVE).single()
        assertEquals(LearningActivityType.WORKED_PROBLEM, out.type)
        assertEquals(40.0, out.numericAnswer!!, 1e-9)
    }

    @Test fun `multiple choice needs options the lecture supports, not boilerplate`() {
        val good = DraftQuestion(
            LearningActivityType.MULTIPLE_CHOICE, "Which of these does the lecture say raises Km?",
            answer = "The competitive inhibitor", quote = "raises the apparent Km",
            options = listOf("The competitive inhibitor", "Hydrogen bonds hold the helix together", "The enzyme was discovered in 1913")
        )
        assertEquals(1, validate(good).size)

        val foils = good.copy(options = listOf("The competitive inhibitor", "An unrelated constant that remains invariant regardless of Km", "Hydrogen bonds hold the helix together"))
        assertTrue(validate(foils).isEmpty())

        val madeUp = good.copy(options = listOf("The competitive inhibitor", "A flux capacitor", "A quantum foam"))
        assertTrue(validate(madeUp).isEmpty())
    }

    @Test fun `near-identical prompts are deduplicated`() {
        val a = grounded("Why does the competitive inhibitor raise the apparent Km value?")
        val b = grounded("Why does the competitive inhibitor raise the apparent Km value here?")
        assertEquals(1, validate(a, b).size)
    }

    @Test fun `definition cards are capped at a fifth of the set`() {
        val definitions = listOf("Define the Michaelis constant.", "Define competitive inhibition.", "Define the active site.", "What is a substrate?", "What is an enzyme?")
            .map { grounded(it, LearningActivityType.RECALL) }
        val others = listOf(
            "Why does the inhibitor raise Km?", "How does temperature change the rate?",
            "Why does extreme pH denature the enzyme?", "How does substrate level affect velocity?"
        ).map { grounded(it, LearningActivityType.EXPLAIN_WHY) }
        val out = validate(*(definitions + others).toTypedArray())
        val defs = out.count { LectureQuestions.isDefinitionStyle(it) }
        assertTrue("definitions $defs of ${out.size}", defs * 5 <= out.size)
        assertEquals(1, defs)
    }

    @Test fun `an argue question needs at least two rubric points`() {
        val thin = DraftQuestion(LearningActivityType.ARGUE, "To what extent did the Act change the vote?", "Some", quote = "raises the apparent Km", rubricPoints = listOf("one"))
        assertTrue(validate(thin).isEmpty())
        val full = thin.copy(rubricPoints = listOf("names the change", "weighs its limits"))
        val kept = validate(full).single()
        assertEquals(2, kept.marks)
    }

    @Test fun `number checking is within tolerance, and reads a decimal comma`() {
        assertEquals(3.5, NumberCheck.parse("3,5")!!, 1e-9)
        assertNull(NumberCheck.parse("abc"))
        assertTrue(NumberCheck.isWithin(40.4, 40.0, 0.5))
        assertFalse(NumberCheck.isWithin(41.0, 40.0, 0.5))
        // Without a tolerance: one per cent of the answer.
        assertTrue(NumberCheck.isWithin(40.3, 40.0, null))
        assertFalse(NumberCheck.isWithin(40.6, 40.0, null))
    }

    @Test fun `a maths transcript yields no define prompts`() {
        val segments = listOf(
            0L to "Today we look at speed. Speed is distance divided by time.",
            60_000L to "Example: a car covers 60 km in 1.5 hours, so speed = 60 / 1.5 = 40 km/h.",
            120_000L to "Define the derivative as the limit of the difference quotient."
        )
        val drafts = LectureQuestionGenerator.fromSegments(segments)
        val out = LectureQuestions.validate(drafts, segments.joinToString(" ") { it.second }, SubjectStyle.QUANTITATIVE, 180_000L)
        assertTrue(out.none { it.prompt.lowercase().startsWith("define") })
        val worked = out.single()
        assertEquals(LearningActivityType.WORKED_PROBLEM, worked.type)
        assertEquals(40.0, worked.numericAnswer!!, 1e-9)
        assertEquals("km/h", worked.unit)
    }

    @Test fun `a history transcript yields an order question from its dated events`() {
        val segments = listOf(
            0L to "The Estates-General met in 1789 to raise taxes.",
            30_000L to "The constitution was adopted in 1791 after long debate.",
            60_000L to "The monarchy was abolished in 1792, and the republic declared.",
            90_000L to "Historians still argue about the causes."
        )
        val out = LectureQuestions.validate(
            LectureQuestionGenerator.fromSegments(segments), segments.joinToString(" ") { it.second }, SubjectStyle.HUMANITIES, 120_000L
        )
        val order = out.single { it.type == LearningActivityType.ORDER }
        assertEquals(3, order.options.size)
        assertTrue(order.options[0].contains("1789"))
        assertTrue(order.options[1].contains("1791"))
        assertTrue(order.options[2].contains("1792"))
        val activity = LectureQuestions.toActivity(order, "a1", "s1", null, "MEDIUM", true, 0L)
        assertEquals(order.options.joinToString("\n"), activity.expectedAnswer)
        assertNotNull(activity.extras.sourceMs)
    }

    @Test fun `a lecture with nothing grounded yields no questions`() {
        val segments = listOf(0L to "Good morning everyone, let us begin the session.")
        assertTrue(LectureQuestionGenerator.fromSegments(segments).isEmpty())
    }

    @Test fun `each subject style names its question mix`() {
        SubjectStyle.values().forEach { assertTrue(questionMixFor(it).isNotBlank()) }
        assertTrue(questionMixFor(SubjectStyle.HUMANITIES).contains("ARGUE"))
        assertTrue(questionMixFor(SubjectStyle.QUANTITATIVE).contains("WORKED_PROBLEM"))
    }
}
