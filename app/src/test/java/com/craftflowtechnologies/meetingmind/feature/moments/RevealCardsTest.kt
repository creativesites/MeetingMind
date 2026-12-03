package com.craftflowtechnologies.meetingmind.feature.moments

import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RevealCardsTest {

    private var position = 0

    private fun block(
        type: NoteBlockType,
        text: String,
        source: BlockSource = BlockSource.AI,
        sectionKey: String? = null,
        checked: Boolean = false,
        payload: Map<String, String> = emptyMap()
    ) = NoteBlock(
        id = "b${position}", noteId = "n1", position = position++, type = type, content = RichText.plain(text),
        payload = payload, source = source, sectionKey = sectionKey, checked = checked
    )

    @Test
    fun `a meeting note gives the summary, the decision and the next action`() {
        val blocks = listOf(
            block(NoteBlockType.HEADING_1, "Launch sync"),
            block(NoteBlockType.CALLOUT, "We agreed to move the launch to June.", payload = mapOf(NoteBlock.PAYLOAD_CALLOUT_KIND to "DEFINITION")),
            block(NoteBlockType.HEADING_2, "Decisions"),
            block(NoteBlockType.BULLET, "Ship the beta on June 3 [2]"),
            block(NoteBlockType.HEADING_2, "Actions"),
            block(NoteBlockType.CHECKLIST, "- [ ] Send the revised plan to Grace"),
            block(NoteBlockType.CHECKLIST, "Book the room", checked = true),
        )

        val cards = RevealCards.from(blocks, RecordingType.MEETING, "Launch sync")

        assertEquals(
            listOf(
                RevealCard("The gist", "We agreed to move the launch to June."),
                RevealCard("Decided", "Ship the beta on June 3"),
                RevealCard("Next for you", "Send the revised plan to Grace"),
            ),
            cards
        )
    }

    @Test
    fun `a journal note gives the reflection, a noticed bullet and an open practice`() {
        val blocks = listOf(
            block(NoteBlockType.PARAGRAPH, "Today I noticed I was calmer after the walk.", source = BlockSource.USER),
            block(NoteBlockType.BULLET, "Walk after lunch", source = BlockSource.USER),
            block(NoteBlockType.CHECKLIST, "Call Mum", source = BlockSource.USER),
        )

        val cards = RevealCards.from(blocks, RecordingType.JOURNAL, "Evening")

        assertEquals(
            listOf(
                RevealCard("In your words", "Today I noticed I was calmer after the walk."),
                RevealCard("You noticed", "Walk after lunch"),
                RevealCard("Come back to", "Call Mum"),
            ),
            cards
        )
    }

    @Test
    fun `a note with only a transcript gives no cards`() {
        val blocks = listOf(
            block(NoteBlockType.PARAGRAPH, "so um the budget is fine we think", source = BlockSource.TRANSCRIPT, sectionKey = "ai_transcript"),
            block(NoteBlockType.TRANSCRIPT_EXCERPT, "the budget is fine", source = BlockSource.TRANSCRIPT),
            block(NoteBlockType.DIVIDER, "", source = BlockSource.TRANSCRIPT),
        )

        assertTrue(RevealCards.from(blocks, RecordingType.MEETING, "Budget").isEmpty())
    }

    @Test
    fun `citation markers are removed from every card`() {
        val blocks = listOf(
            block(NoteBlockType.CALLOUT, "The launch moved to June [1][3].", payload = mapOf(NoteBlock.PAYLOAD_CALLOUT_KIND to "THEOREM")),
            block(NoteBlockType.BULLET, "Grace takes the van [4]"),
        )

        val cards = RevealCards.from(blocks, RecordingType.MEETING, "Plans")

        assertEquals("The launch moved to June.", cards[0].text)
        assertEquals("Grace takes the van", cards[1].text)
        assertTrue(cards.none { it.text.contains("[") })
    }

    @Test
    fun `a lecture gives the big idea, the exam callout and a question`() {
        val blocks = listOf(
            block(NoteBlockType.PARAGRAPH, "Demand falls when the price rises.", sectionKey = "lecture_polished"),
            block(NoteBlockType.CALLOUT, "Elasticity compares the two.", payload = mapOf(NoteBlock.PAYLOAD_CALLOUT_KIND to "EXAM_TIP")),
            block(NoteBlockType.NUMBERED, "What drives demand?"),
        )

        val cards = RevealCards.from(blocks, RecordingType.LECTURE, "Economics 101")

        assertEquals(
            listOf(
                RevealCard("The big idea", "Demand falls when the price rises."),
                RevealCard("On the exam", "Elasticity compares the two."),
                RevealCard("Try it now", "What drives demand?"),
            ),
            cards
        )
    }

    @Test
    fun `a sermon gives the message, the passage and an open application`() {
        val blocks = listOf(
            block(NoteBlockType.PARAGRAPH, "God keeps his promises when we cannot see the way.", sectionKey = "key_message"),
            block(NoteBlockType.SCRIPTURE, "Romans 8:28", source = BlockSource.SCRIPTURE),
            block(NoteBlockType.CHECKLIST, "Pray for Sam this week"),
        )

        val cards = RevealCards.from(blocks, RecordingType.SERMON, "Promises")

        assertEquals(listOf("The message", "The passage", "This week"), cards.map { it.label })
        assertEquals("Romans 8:28", cards[1].text)
        assertEquals("Pray for Sam this week", cards[2].text)
    }

    @Test
    fun `a title repeated in the body is not a card and long text clips at a word`() {
        val long = "word ".repeat(60).trim()
        val blocks = listOf(
            block(NoteBlockType.PARAGRAPH, "Weekly plan"),
            block(NoteBlockType.PARAGRAPH, long),
        )

        val cards = RevealCards.from(blocks, RecordingType.WEEKLY_REVIEW, "Weekly plan")

        assertEquals(1, cards.size)
        assertTrue(cards[0].text.endsWith("…"))
        assertTrue(cards[0].text.length <= 141)
        assertTrue(cards[0].text.removeSuffix("…").endsWith("word"))
    }
}
