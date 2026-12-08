package com.craftflowtechnologies.meetingmind.core.notes

import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.SectionSource
import com.craftflowtechnologies.meetingmind.core.model.Workflows

/**
 * Takes out a recording's untouched template sections once processing has written the note.
 *
 * A recording's note starts with the person's own template sections (Agenda, Notes, Decisions…)
 * and no words under them. Processing writes the AI sections above them. A person's section they
 * never filled in would otherwise stay as an empty heading beside the AI text, so it goes.
 *
 * A section is removed only when every part of it is untouched: the note has a recording and some
 * AI or transcript text, the heading is the template's own title for a [SectionSource.USER]
 * section, and every block under it is blank, not edited by the person, and a text block (or a
 * divider). Anything the person typed in, and any note without a recording, is left as it is.
 */
object EmptyTemplateSections {

    private val AI_SOURCES = setOf(BlockSource.AI, BlockSource.ENRICHED, BlockSource.TRANSCRIPT)

    /** [blocks] without the untouched template sections of [workflow]; [blocks] itself when none. */
    fun prune(blocks: List<NoteBlock>, workflow: RecordingType): List<NoteBlock> {
        if (blocks.none { it.type == NoteBlockType.RECORDING }) return blocks
        // The recording's own card is not AI text: wait until processing has written something.
        if (blocks.none { it.type != NoteBlockType.RECORDING && it.source in AI_SOURCES }) return blocks
        val userSections = Workflows.template(workflow).sections.filter { it.source == SectionSource.USER }
        if (userSections.isEmpty()) return blocks
        val removable = userSections.filter { section -> isUntouched(blocks, section.key, section.title) }.map { it.key }.toSet()
        if (removable.isEmpty()) return blocks
        return blocks.filter { it.sectionKey !in removable }
    }

    /**
     * [blocks] without the untouched sections of a written note's template: the note has no recording,
     * so every section of its template that was never typed into goes. A section the person has typed
     * in, or any block with words in it, stays. [blocks] itself when none.
     */
    fun pruneWritten(blocks: List<NoteBlock>, workflow: RecordingType): List<NoteBlock> {
        if (blocks.any { it.type == NoteBlockType.RECORDING }) return blocks
        val removable = Workflows.template(workflow).sections
            .filter { section -> isUntouched(blocks, section.key, section.title) }
            .map { it.key }.toSet()
        if (removable.isEmpty()) return blocks
        return blocks.filter { it.sectionKey !in removable }
    }

    private fun isUntouched(blocks: List<NoteBlock>, key: String, title: String): Boolean {
        val heading = blocks.firstOrNull { it.sectionKey == key && it.type == NoteBlockType.HEADING_2 && it.content.text == title }
            ?: return false
        return blocks.all { b ->
            b.sectionKey != key || b === heading ||
                (b.content.text.isBlank() && !b.isUserEdited && (b.type.isText || b.type == NoteBlockType.DIVIDER))
        }
    }
}
