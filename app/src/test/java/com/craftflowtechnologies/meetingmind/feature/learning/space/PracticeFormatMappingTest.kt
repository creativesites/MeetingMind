package com.craftflowtechnologies.meetingmind.feature.learning.space

import com.craftflowtechnologies.meetingmind.core.model.ActivityExtras
import com.craftflowtechnologies.meetingmind.core.model.LearningActivity
import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType
import com.craftflowtechnologies.meetingmind.core.model.ExamImportance
import org.junit.Assert.assertFalse
import com.craftflowtechnologies.meetingmind.core.model.LearningConcept
import com.craftflowtechnologies.meetingmind.core.model.LearningMasteryState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the new question types are asked: ORDER, ARGUE, EXPLAIN_WHY and number entry. */
class PracticeFormatMappingTest {
    private val now = 1_763_000_000_000L

    private fun activity(
        type: LearningActivityType,
        prompt: String,
        answer: String = "",
        options: List<String> = emptyList(),
        extras: ActivityExtras = ActivityExtras.NONE
    ) = LearningActivity(
        id = "a-${type.name.lowercase()}", sessionId = "s1", conceptId = null, type = type, prompt = prompt,
        expectedAnswer = answer, options = options, createdAt = now, updatedAt = now, extras = extras
    )

    private val ctx = VariantContext(concept = null)

    @Test fun `an order question is asked as put in order, with its items shuffled`() {
        val items = listOf("Estates-General met", "Constitution adopted", "Monarchy abolished")
        val a = activity(LearningActivityType.ORDER, "Put these events in order.", items.joinToString("\n"), items)
        val v = nativeVariant(a)
        assertEquals(PracticeFormat.ORDER, v.format)
        assertEquals(items, v.steps)
        assertEquals(items.indices.toSet(), v.displayOrder.toSet())
        assertEquals(PracticeFormat.ORDER, candidateVariants(a, ctx).first { it.format == PracticeFormat.ORDER }.format)
    }

    @Test fun `argue and explain-why are written answers marked on their rubric points`() {
        val points = listOf("names the change", "weighs its limits")
        val argue = activity(
            LearningActivityType.ARGUE, "To what extent did the Act change the vote?", "It widened it a little.",
            extras = ActivityExtras(rubricPoints = points, marks = 2)
        )
        val v = nativeVariant(argue)
        assertEquals(PracticeFormat.WRITTEN, v.format)
        assertEquals(points, v.keyPoints)
        assertEquals(2, v.marks)
        // No recall card made from an argue question.
        assertTrue(candidateVariants(argue, ctx).none { it.format == PracticeFormat.RECALL })

        val why = activity(LearningActivityType.EXPLAIN_WHY, "Why does Km rise?", "It competes with substrate.")
        assertEquals(PracticeFormat.WRITTEN, nativeVariant(why).format)
    }

    @Test fun `a worked problem with a number is asked as number entry with its unit and tolerance`() {
        val a = activity(
            LearningActivityType.WORKED_PROBLEM, "A car covers 60 km in 1.5 h. What is its speed?", "40 km/h",
            extras = ActivityExtras(numericAnswer = 40.0, unit = "km/h", tolerance = 0.5, steps = listOf("v = d / t", "60 / 1.5 = 40"))
        )
        val v = nativeVariant(a)
        assertEquals(PracticeFormat.NUMBER, v.format)
        assertEquals(40.0, v.numericAnswer!!, 1e-9)
        assertEquals("km/h", v.unit)
        assertEquals(0.5, v.tolerance!!, 1e-9)
        assertTrue(candidateVariants(a, ctx).any { it.format == PracticeFormat.NUMBER })
    }

    @Test fun `a worked problem without a number keeps the reveal-by-step format`() {
        val a = activity(LearningActivityType.WORKED_PROBLEM, "Work out the Km.", "8 mM")
        val formats = candidateVariants(a, ctx).map { it.format }
        assertTrue(formats.contains(PracticeFormat.WORKED))
        assertTrue(formats.none { it == PracticeFormat.NUMBER })
    }

    @Test fun `old attempts map to a format by their activity type`() {
        assertEquals(PracticeFormat.ORDER, inferredFormat(LearningActivityType.ORDER))
        assertEquals(PracticeFormat.EXPLAIN, inferredFormat(LearningActivityType.ARGUE))
        assertEquals(PracticeFormat.EXPLAIN, inferredFormat(LearningActivityType.EXPLAIN_WHY))
    }

    @Test fun `offline cloze blanks the stressed term in the lecturer's own sentence`() {
        val concept = LearningConcept(
            id = "c-vmax", sessionId = "s1", name = "Vmax",
            definition = "A competitive inhibitor leaves Vmax unchanged because excess substrate still reaches the maximum rate.",
            state = LearningMasteryState.NEW, examImportance = ExamImportance.HIGH_YIELD, createdAt = now, updatedAt = now
        )
        val a = activity(LearningActivityType.APPLICATION, "Why is the maximum rate unchanged by a competitive inhibitor?", "Excess substrate.")
        val cloze = candidateVariants(a, VariantContext(concept)).single { it.format == PracticeFormat.CLOZE }
        assertTrue(cloze.body.contains(ClozeBlank))
        assertFalse(cloze.body.contains("Vmax"))
    }

    @Test fun `number format tags round trip`() {
        assertEquals(PracticeFormat.NUMBER, PracticeFormat.fromTag(PracticeFormat.NUMBER.tag))
        assertNotNull(PracticeFormat.NUMBER.stage)
    }
}
