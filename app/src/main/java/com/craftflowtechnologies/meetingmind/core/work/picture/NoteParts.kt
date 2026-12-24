package com.craftflowtechnologies.meetingmind.core.work.picture

import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport

/** A table as it stands in a note. */
data class SourcedTable(val title: String, val header: List<String>, val rows: List<List<String>>, val ref: SourceRef)

/** A piece of code as it stands in a note. */
data class SourcedCode(val title: String, val language: String, val code: String, val ref: SourceRef)

/** The tables and code in a project's notes, copied exactly. No model: they are found by how they are written. */
object NoteParts {
    const val MAX_EACH = 6
    const val MAX_ROWS = 40

    fun of(noteId: String, noteTitle: String, blocks: List<NoteBlock>): Pair<List<SourcedTable>, List<SourcedCode>> {
        val tables = mutableListOf<SourcedTable>()
        val code = mutableListOf<SourcedCode>()
        var heading = ""
        for (b in MarkdownImport.expand(blocks)) when (b.type) {
            NoteBlockType.HEADING_1, NoteBlockType.HEADING_2, NoteBlockType.HEADING_3 -> heading = b.content.text.trim()
            NoteBlockType.TABLE -> MarkdownImport.Table.fromJson(b.payload[NoteBlock.PAYLOAD_TABLE])?.takeIf { it.rows.isNotEmpty() }?.let {
                tables += SourcedTable(heading.ifBlank { noteTitle }, it.header, it.rows.take(MAX_ROWS), SourceRef(noteId, noteTitle, it.header.firstOrNull { h -> h.isNotBlank() }.orEmpty()))
            }
            NoteBlockType.CODE -> b.content.text.trim('\n').takeIf { it.isNotBlank() }?.let {
                code += SourcedCode(heading.ifBlank { noteTitle }, b.payload[NoteBlock.PAYLOAD_LANGUAGE].orEmpty(), it, SourceRef(noteId, noteTitle, it.lineSequence().first { l -> l.isNotBlank() }.trim()))
            }
            else -> Unit
        }
        return tables to code
    }
}
