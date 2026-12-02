package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.practice.PracticeRepository
import com.craftflowtechnologies.meetingmind.core.practice.PracticeState
import com.craftflowtechnologies.meetingmind.core.repository.NoteContent
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The journal's pages so far, and the blooms that can be pressed into a new one. */
data class JournalUiState(
    val pages: List<JournalPageUi> = emptyList(),
    val blooms: List<String> = emptyList(),
    val loaded: Boolean = false
) {
    /** The number the next page gets. */
    val nextPage: Int get() = pages.size + 1
}

class JournalViewModel(app: Application) : AndroidViewModel(app) {
    private val db = MeetMindDatabase.getInstance(app)
    private val notes = NoteRepository(app, db)
    private val practices = PracticeRepository(db)
    private val zone: ZoneId = ZoneId.systemDefault()

    val state: StateFlow<JournalUiState> = combine(
        notes.observeNotesForWorkflows(listOf(RecordingType.JOURNAL)),
        practices.observeGarden()
    ) { all, garden ->
        val pages = all.filterNot { NoteContent.isDraft(it) }.sortedByDescending { it.eventDate ?: it.createdAt }.map { note ->
            val excerpt = note.plainText.lines().map { it.trim() }.filter { it.isNotEmpty() && it != note.title.trim() }
                .filterNot { it == note.metadata[JournalKeys.PROMPT] }.joinToString(" ").take(320)
            JournalPageUi(
                noteId = note.id,
                date = Instant.ofEpochMilli(note.eventDate ?: note.createdAt).atZone(zone).toLocalDate(),
                excerpt = excerpt.ifBlank { note.title },
                mood = JournalNote.mood(note.metadata),
                bloom = note.metadata[JournalKeys.BLOOM],
                marginQuestion = note.metadata[JournalKeys.MARGIN],
                fromVoice = false,
                voiceLength = null
            )
        }
        JournalUiState(pages = pages, blooms = garden.filter { it.state == PracticeState.BLOOMED }.map { it.title }, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JournalUiState())

    /** Keeps the page as a private journal note and returns its id; a blank page is not kept. */
    suspend fun keep(draft: JournalPageDraft, page: Int, today: LocalDate = LocalDate.now(zone)): String? {
        if (draft.isEmpty) return null
        return notes.createNote(
            workflow = RecordingType.JOURNAL,
            title = JournalDates.title(today),
            metadata = JournalNote.metadata(draft, page),
            initialBlocks = JournalNote.blocks(draft),
            useTemplate = false
        ).id
    }
}
