package com.craftflowtechnologies.meetingmind.core.notes

import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Untouched template sections come out of a recording's note once processing has written it. */
class EmptyTemplateSectionsTest {

    private var n = 0
    private fun block(
        type: NoteBlockType,
        text: String = "",
        key: String? = null,
        source: BlockSource = BlockSource.USER,
        edited: Boolean = false,
    ) = NoteBlock("b${n++}", "note", n, type, RichText.plain(text), source = source, sectionKey = key, isUserEdited = edited)

    private fun heading(title: String, key: String) = block(NoteBlockType.HEADING_2, title, key)

    /** A meeting's note as processing leaves it: the recording, AI sections, then the person's untouched sections. */
    private fun meetingNote(): List<NoteBlock> = listOf(
        block(NoteBlockType.RECORDING, source = BlockSource.TRANSCRIPT),
        heading("Summary", "ai_summary"),
        block(NoteBlockType.PARAGRAPH, "Team agreed on the launch.", "ai_summary", source = BlockSource.AI),
        heading("Agenda", "agenda"), block(NoteBlockType.BULLET, key = "agenda"),
        heading("Notes", "my_notes"), block(NoteBlockType.PARAGRAPH, key = "my_notes"),
        heading("Decisions", "decisions"), block(NoteBlockType.BULLET, key = "decisions"),
        heading("Next steps", "next_steps"), block(NoteBlockType.CHECKLIST, key = "next_steps"),
    )

    private fun keysOf(blocks: List<NoteBlock>) = blocks.mapNotNull { it.sectionKey }.distinct()

    @Test fun `removes untouched Agenda, Notes, Decisions and Next steps for a meeting with a recording`() {
        val note = meetingNote()
        val pruned = EmptyTemplateSections.prune(note, RecordingType.MEETING)
        assertEquals(listOf("ai_summary"), keysOf(pruned))
        assertEquals(listOf(NoteBlockType.RECORDING, NoteBlockType.HEADING_2, NoteBlockType.PARAGRAPH), pruned.map { it.type })
        assertEquals(false, pruned.any { it.type == NoteBlockType.HEADING_2 && it.content.text == "Agenda" })
    }

    @Test fun `keeps a section the person typed in`() {
        val note = meetingNote().map {
            if (it.sectionKey == "decisions" && it.type == NoteBlockType.BULLET) it.copy(content = RichText.plain("Ship on Friday")) else it
        }
        val pruned = EmptyTemplateSections.prune(note, RecordingType.MEETING)
        assertEquals(setOf("ai_summary", "decisions"), keysOf(pruned).toSet())
        assertEquals(false, pruned.any { it.sectionKey == "agenda" })
    }

    @Test fun `keeps a section whose body the person edited even when blank`() {
        val note = meetingNote().map { if (it.sectionKey == "next_steps" && it.type == NoteBlockType.CHECKLIST) it.copy(isUserEdited = true) else it }
        assertEquals(true, keysOf(EmptyTemplateSections.prune(note, RecordingType.MEETING)).contains("next_steps"))
    }

    @Test fun `keeps everything in a hand-written note with no recording`() {
        val handWritten = listOf(
            heading("Agenda", "agenda"), block(NoteBlockType.BULLET, key = "agenda"),
            heading("Notes", "my_notes"), block(NoteBlockType.PARAGRAPH, key = "my_notes"),
        )
        assertSame(handWritten, EmptyTemplateSections.prune(handWritten, RecordingType.MEETING))
    }

    @Test fun `a recording with no AI text yet keeps its sections`() {
        val note = listOf(block(NoteBlockType.RECORDING, source = BlockSource.TRANSCRIPT), heading("Agenda", "agenda"), block(NoteBlockType.BULLET, key = "agenda"))
        assertSame(note, EmptyTemplateSections.prune(note, RecordingType.MEETING))
    }

    @Test fun `returns the same list when nothing is empty`() {
        val note = meetingNote().map { if (it.sectionKey == "agenda" && it.type == NoteBlockType.BULLET) it.copy(content = RichText.plain("Budget")) else it }
            .map { if (it.sectionKey == "my_notes" && it.type == NoteBlockType.PARAGRAPH) it.copy(content = RichText.plain("x")) else it }
            .map { if (it.sectionKey == "decisions" && it.type == NoteBlockType.BULLET) it.copy(content = RichText.plain("y")) else it }
            .map { if (it.sectionKey == "next_steps" && it.type == NoteBlockType.CHECKLIST) it.copy(content = RichText.plain("z")) else it }
        assertSame(note, EmptyTemplateSections.prune(note, RecordingType.MEETING))
    }
}

/** A written note's untouched template sections come out too (no recording needed). */
class EmptyTemplateSectionsWrittenTest {

    private var n = 0
    private fun block(type: NoteBlockType, text: String = "", key: String? = null, edited: Boolean = false) =
        NoteBlock("w${n++}", "note", n, type, RichText.plain(text), source = BlockSource.USER, sectionKey = key, isUserEdited = edited)

    /** A meeting template applied to a written note, with the person typing under Notes only. */
    private fun written(): List<NoteBlock> = listOf(
        block(NoteBlockType.HEADING_2, "Agenda", "agenda"), block(NoteBlockType.BULLET, key = "agenda"),
        block(NoteBlockType.HEADING_2, "Notes", "my_notes"), block(NoteBlockType.PARAGRAPH, "Ship on Friday", "my_notes"),
        block(NoteBlockType.HEADING_2, "Decisions", "decisions"), block(NoteBlockType.BULLET, key = "decisions", edited = true),
    )

    @Test fun `an untouched section of a written note goes, the typed one stays`() {
        val pruned = EmptyTemplateSections.pruneWritten(written(), RecordingType.MEETING)
        assertEquals(setOf("my_notes", "decisions"), pruned.mapNotNull { it.sectionKey }.toSet())
        assertEquals(false, pruned.any { it.sectionKey == "agenda" })
    }

    @Test fun `a note with a recording is left to the recording rules`() {
        val note = written() + block(NoteBlockType.RECORDING)
        assertSame(note, EmptyTemplateSections.pruneWritten(note, RecordingType.MEETING))
    }

    @Test fun `a note with no template sections is returned as it is`() {
        val note = listOf(block(NoteBlockType.PARAGRAPH, "Just words"))
        assertSame(note, EmptyTemplateSections.pruneWritten(note, RecordingType.GENERAL))
    }
}
