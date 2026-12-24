package com.craftflowtechnologies.meetingmind.core.faith

import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalNotes
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.ScriptureRef
import com.craftflowtechnologies.meetingmind.core.prayer.PrayedPrayer
import com.craftflowtechnologies.meetingmind.core.scripture.BibleBooks
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One thing that happened: a note written, or a prayer prayed. [noteId] is null for a prayer. */
data class Looked(val at: Long, val title: String, val kind: String, val noteId: String?)

data class VerseSeen(val reference: ScriptureReference, val noteIds: List<String>)

/** A step still to take, from a checklist in one of the person's own notes. */
data class ToLive(val note: Note, val block: NoteBlock)

/**
 * Looking back, read only from what the person already kept. It lists what was done and never what
 * was not: no counts of days, no gaps.
 */
object LookBack {
    fun thisMonth(notes: List<Note>, prayed: List<PrayedPrayer>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Looked> {
        fun inMonth(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let { it.year == today.year && it.month == today.month }
        return (notes.map { Looked(it.eventDate ?: it.createdAt, it.title.ifBlank { it.workflow.displayName }, it.workflow.displayName, it.id) } +
            prayed.map { Looked(it.at, it.title, "Prayer prayed", null) })
            .filter { inMonth(it.at) }.sortedByDescending { it.at }
    }

    /** Verses in [noteIds]' notes, the most often kept first. */
    fun verses(refs: List<ScriptureRef>, noteIds: Set<String>): List<VerseSeen> =
        refs.filter { it.noteId in noteIds }
            .mapNotNull { r -> BibleBooks.byUsfm(r.bookUsfm)?.let { ScriptureReference(it, r.chapter, r.verseStart, r.verseEnd) to r.noteId } }
            .groupBy({ it.first }, { it.second })
            .map { VerseSeen(it.key, it.value.distinct()) }
            .sortedByDescending { it.noteIds.size }

    private val SECTIONS = setOf("my_response", "today", DevotionalNotes.S_APPLICATION)

    /** Unticked steps from "My response", "Today I will" and a devotional's application. */
    fun toLive(note: Note, blocks: List<NoteBlock>): List<ToLive> = blocks
        .filter { it.type == NoteBlockType.CHECKLIST && !it.checked && it.sectionKey in SECTIONS && it.content.text.isNotBlank() }
        .map { ToLive(note, it) }
}
