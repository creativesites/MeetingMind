package com.craftflowtechnologies.meetingmind.feature.learn.lesson

import com.craftflowtechnologies.meetingmind.feature.learn.CheckKind
import com.craftflowtechnologies.meetingmind.feature.learn.ConceptCard
import com.craftflowtechnologies.meetingmind.feature.learn.LessonSection
import com.craftflowtechnologies.meetingmind.feature.learn.LessonTerm
import com.craftflowtechnologies.meetingmind.feature.learn.PartState
import com.craftflowtechnologies.meetingmind.feature.learn.QuickCheck
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StressReason
import com.craftflowtechnologies.meetingmind.feature.learn.StressedMoment
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LessonPartsTest {
    private val minute = 60_000L

    private fun concept(id: String, star: StarState) =
        ConceptCard(id = id, sessionId = "s", name = id, definition = "", star = star)

    private fun section(index: Int, startMs: Long?, vararg conceptIds: String, endMs: Long? = null) = LessonSection(
        index = index,
        title = "Part $index",
        body = "",
        terms = conceptIds.map { LessonTerm(it, it) },
        startMs = startMs,
        endMs = endMs
    )

    @Test
    fun `the section the playhead is in is the current part`() {
        val sections = listOf(section(1, 0L), section(2, 31 * minute + 40_000L), section(3, 50 * minute))

        assertNull(currentSectionIndex(sections, 0L))
        assertEquals(0, currentSectionIndex(sections, 1 * minute))
        assertEquals(1, currentSectionIndex(sections, 31 * minute + 40_000L))
        assertEquals(1, currentSectionIndex(sections, 49 * minute))
        assertEquals(2, currentSectionIndex(sections, 58 * minute))
    }

    @Test
    fun `a section with no start time is never the current part`() {
        val sections = listOf(section(1, null), section(2, 10 * minute))

        assertEquals(null, currentSectionIndex(sections, 5 * minute))
        assertEquals(1, currentSectionIndex(sections, 12 * minute))
    }

    @Test
    fun `the current part wins over the section's own stars`() {
        val concepts = listOf(concept("km", StarState.SHINING))
        val s = section(1, 0L, "km")

        assertEquals(PartState.CURRENT, partStateOf(s, concepts, isCurrent = true))
        assertEquals(PartState.SOLID, partStateOf(s, concepts, isCurrent = false))
    }

    @Test
    fun `a section whose concepts are all solid is solid`() {
        val concepts = listOf(concept("a", StarState.SHINING), concept("b", StarState.SHINING))

        assertEquals(PartState.SOLID, partStateOf(section(1, 0L, "a", "b"), concepts, isCurrent = false))
    }

    @Test
    fun `one concept still getting there makes the section shaky`() {
        val concepts = listOf(concept("a", StarState.SHINING), concept("b", StarState.GROWING))

        assertEquals(PartState.SHAKY, partStateOf(section(1, 0L, "a", "b"), concepts, isCurrent = false))
    }

    @Test
    fun `worth a look also makes the section shaky`() {
        val concepts = listOf(concept("a", StarState.WORTH_A_LOOK))

        assertEquals(PartState.SHAKY, partStateOf(section(1, 0L, "a"), concepts, isCurrent = false))
    }

    @Test
    fun `new concepts, a mix of solid and new, and no concepts at all are new`() {
        val concepts = listOf(concept("a", StarState.SHINING), concept("b", StarState.NEW))

        assertEquals(PartState.NEW, partStateOf(section(1, 0L, "a", "b"), concepts, isCurrent = false))
        assertEquals(PartState.NEW, partStateOf(section(1, 0L, "missing"), concepts, isCurrent = false))
        assertEquals(PartState.NEW, partStateOf(section(1, 0L), concepts, isCurrent = false))
    }

    @Test
    fun `concepts come from terms, checks and the recall question`() {
        val s = LessonSection(
            index = 1,
            title = "t",
            body = "",
            terms = listOf(LessonTerm("Km", "km")),
            quickCheck = QuickCheck("q", "a", conceptId = "vmax"),
            checks = listOf(StudyCheck(id = "c", kind = CheckKind.RECALL, prompt = "p", answer = "a", conceptId = "inh"))
        )

        assertEquals(setOf("km", "vmax", "inh"), sectionConceptIds(s))
    }

    @Test
    fun `part states follow the playhead and the stars together`() {
        val concepts = listOf(
            concept("a", StarState.SHINING),
            concept("b", StarState.SHINING),
            concept("c", StarState.GROWING)
        )
        val sections = listOf(section(1, 0L, "a"), section(2, 30 * minute, "b"), section(3, 60 * minute, "c"))

        val states = partStates(sections, concepts, playheadMs = 31 * minute)

        assertEquals(listOf(PartState.SOLID, PartState.CURRENT, PartState.SHAKY), states)
    }

    @Test
    fun `stressed moments go to the section whose range holds them`() {
        val sections = listOf(
            section(1, 0L, endMs = 30 * minute),
            section(2, 30 * minute),
            section(3, 60 * minute)
        )
        val early = moment(14 * minute)
        val middle = moment(41 * minute)
        val late = moment(61 * minute)

        val split = stressedBySection(sections, listOf(early, middle, late))

        assertEquals(listOf(listOf(early), listOf(middle), listOf(late)), split.bySection)
        assertEquals(emptyList<StressedMoment>(), split.unplaced)
    }

    @Test
    fun `a moment before any timed section, or in a section with no start, is unplaced`() {
        // The first section has no start time, so it owns nothing. The second owns from 5 min on.
        val sections = listOf(section(1, null), section(2, 5 * minute))
        val before = moment(1 * minute)
        val inside = moment(6 * minute)

        val split = stressedBySection(sections, listOf(before, inside))

        assertEquals(listOf(emptyList<StressedMoment>(), listOf(inside)), split.bySection)
        assertEquals(listOf(before), split.unplaced)
    }

    @Test
    fun `a section with an end stops where it says, not at the next start`() {
        val sections = listOf(section(1, 0L, endMs = 10 * minute), section(2, 20 * minute))
        val gap = moment(15 * minute)

        val split = stressedBySection(sections, listOf(gap))

        assertEquals(listOf(emptyList<StressedMoment>(), emptyList()), split.bySection)
        assertEquals(listOf(gap), split.unplaced)
    }

    private fun moment(startMs: Long) = StressedMoment(
        startMs = startMs,
        endMs = startMs + 5_000L,
        quote = "q",
        reason = StressReason.REPEATED
    )
}
