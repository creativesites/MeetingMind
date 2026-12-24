package com.craftflowtechnologies.meetingmind.feature.youtube

import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoment
import java.util.UUID

private const val KEPT_SECTION = "kept_moments"

/** Puts the moments the person kept at the top of the note, each able to play from its time. */
suspend fun keepMoments(notes: NoteRepository, noteId: String, kept: List<YouTubeMoment>) {
    if (kept.isEmpty()) return
    val doc = notes.getDocument(noteId) ?: return
    fun block(type: NoteBlockType, text: String, startMs: Long? = null) = NoteBlock(
        id = "block_${UUID.randomUUID()}",
        noteId = noteId,
        position = 0,
        type = type,
        content = RichText.plain(text),
        payload = startMs?.let { mapOf(NoteBlock.PAYLOAD_START_MS to it.toString()) }.orEmpty(),
        source = BlockSource.AI,
        sectionKey = KEPT_SECTION
    )
    val top = listOf(block(NoteBlockType.HEADING_2, "Moments to keep")) +
        kept.map { block(NoteBlockType.BULLET, "${it.title}: ${it.detail}", it.startMs) }
    notes.saveBlocks(noteId, top + doc.blocks.filterNot { it.sectionKey == KEPT_SECTION })
}
