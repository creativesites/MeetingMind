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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec.toDomain
import com.craftflowtechnologies.meetingmind.core.tasks.Task
import com.craftflowtechnologies.meetingmind.core.tasks.TaskRepository
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The journal's pages so far, and the blooms that can be pressed into a new one. */
data class JournalUiState(
    val pages: List<JournalPageUi> = emptyList(),
    /** Every page, newest first: written, spoken and from the Living journal. */
    val entries: List<JournalEntry> = emptyList(),
    val blooms: List<String> = emptyList(),
    val loaded: Boolean = false
) {
    /** The number the next page gets. */
    val nextPage: Int get() = pages.size + 1
}

/** Ask your journal: the question asked, and the answer once it is written. */
data class JournalAskState(
    val question: String = "",
    val asking: Boolean = false,
    val answer: JournalAnswer? = null,
    val error: String? = null,
    /** Zuri's letter for this week, when the helper is on and the week has pages. */
    val letter: String? = null,
    val letterLoading: Boolean = false
)

class JournalViewModel @JvmOverloads constructor(
    app: Application,
    private val models: JournalModelSource = JournalModelSource.device(app)
) : AndroidViewModel(app) {
    private val db = MeetMindDatabase.getInstance(app)
    private val notes = NoteRepository(app, db)
    private val practices = PracticeRepository(db)
    private val tasks by lazy { TaskRepository(db.taskDao(), db.peopleDao()) }
    private val zone: ZoneId = ZoneId.systemDefault()

    init {
        // Once: v61 appended recording summaries to spoken pages' text, so the summary showed inside the page.
        viewModelScope.launch {
            val prefs = app.getSharedPreferences(REPAIR_PREFS, android.content.Context.MODE_PRIVATE)
            if (!prefs.getBoolean(REPAIR_SUMMARY_OUT, false)) {
                runCatching { notes.repairJournalPageText() }
                    .onSuccess { prefs.edit().putBoolean(REPAIR_SUMMARY_OUT, true).apply() }
            }
        }
    }

    /** The recordings behind spoken pages, by note id. */
    private val audioByNote = db.meetingDao().getAllMeetings().map { meetings ->
        meetings.filter { it.noteId != null }.associate { m ->
            m.noteId!! to JournalAudio(m.id, m.audioFilePath, m.durationMs, processing = m.status in STILL_WRITING)
        }
    }

    val state: StateFlow<JournalUiState> = combine(
        notes.observeNotesForWorkflows(JOURNAL_WORKFLOWS),
        practices.observeGarden(),
        audioByNote
    ) { all, garden, audio ->
        val kept = all.filterNot { NoteContent.isDraft(it) && audio[it.id] == null }
        val journal = kept.filter { it.workflow == RecordingType.JOURNAL }.sortedByDescending { it.eventDate ?: it.createdAt }
        val pages = journal.map { note ->
            val excerpt = note.plainText.lines().map { it.trim() }.filter { it.isNotEmpty() && it != note.title.trim() }
                .filterNot { it == note.metadata[JournalKeys.PROMPT] }.joinToString(" ").take(320)
            JournalPageUi(
                noteId = note.id,
                date = Instant.ofEpochMilli(note.eventDate ?: note.createdAt).atZone(zone).toLocalDate(),
                excerpt = excerpt.ifBlank { note.title },
                mood = JournalEntries.moodOf(note.metadata),
                bloom = note.metadata[JournalKeys.BLOOM],
                marginQuestion = note.metadata[JournalKeys.MARGIN],
                fromVoice = audio[note.id] != null || note.metadata[SpokenKeys.VOICE] == "1",
                voiceLength = audio[note.id]?.durationMs?.takeIf { it > 0 }?.let(::clock)
            )
        }
        val entries = JournalEntries.newestFirst(kept.map { JournalEntries.from(it, audio[it.id], zone) })
        JournalUiState(pages = pages, entries = entries, blooms = garden.filter { it.state == PracticeState.BLOOMED }.map { it.title }, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JournalUiState())

    val helpers: StateFlow<JournalHelpers?> = JournalHelpersStore.observe(app)

    fun setHelpers(h: JournalHelpers) = JournalHelpersStore.write(getApplication(), h)

    private val _ask = MutableStateFlow(JournalAskState())
    val ask: StateFlow<JournalAskState> = _ask.asStateFlow()

    fun askJournal(question: String, today: LocalDate = LocalDate.now(zone)) {
        val q = question.trim()
        if (q.isEmpty() || _ask.value.asking) return
        _ask.value = _ask.value.copy(question = q, asking = true, answer = null, error = null)
        viewModelScope.launch {
            val r = runCatching { JournalAsk.ask(q, state.value.entries, today, models) }
                .getOrElse { AiResult.Failed("Zuri couldn't read your pages just now.", it, retryable = true) }
            _ask.value = when (r) {
                is AiResult.Success -> _ask.value.copy(asking = false, answer = r.value)
                else -> _ask.value.copy(asking = false, error = r.describeFailure())
            }
        }
    }

    /** Loads (or writes, once a week) Zuri's letter. Off when the person turned the helper off. */
    fun loadLetter(today: LocalDate = LocalDate.now(zone)) {
        val app = getApplication<Application>()
        if (!JournalHelpersStore.read(app).letter || _ask.value.letterLoading) return
        val prefs = app.getSharedPreferences("journal_letters", android.content.Context.MODE_PRIVATE)
        val week = JournalAsk.weekKey(today)
        prefs.getString(week, null)?.let { _ask.value = _ask.value.copy(letter = it); return }
        _ask.value = _ask.value.copy(letterLoading = true)
        viewModelScope.launch {
            val text = runCatching { JournalAsk.letter(state.value.entries, today, models) }.getOrNull()
            if (text != null) prefs.edit().putString(week, text).apply()
            _ask.value = _ask.value.copy(letter = text, letterLoading = false)
        }
    }

    /**
     * Sends a finished recording to be transcribed and written into a page by the processing
     * worker ([JournalPageStep]); [onError] hears if it could not be started.
     */
    fun startWriting(meetingId: String, audioPath: String, durationMs: Long, onError: (String) -> Unit) {
        viewModelScope.launch {
            val id = runCatching {
                com.craftflowtechnologies.meetingmind.ai.pipeline.ProcessingScheduler.enqueue(getApplication(), meetingId, audioPath, durationMs, 1)
            }.getOrNull()
            if (id == null) onError("This recording's audio could not be found.")
        }
    }

    /** The person circles a mood; tapping the circled one again clears it. */
    fun setMood(noteId: String, mood: JournalMood?) = write {
        notes.setMetadata(noteId, JournalKeys.MOOD, mood?.name.orEmpty())
    }

    /** Keeps a spoken page: the mood the person chose, marked as theirs. */
    fun keepSpoken(noteId: String, mood: JournalMood?) = write {
        mood?.let { notes.setMetadata(noteId, JournalKeys.MOOD, it.name) }
        notes.setMetadata(noteId, SpokenKeys.KEPT, "1")
        notes.keepDraft(noteId)
    }

    /** Replaces a page's words with the person's edit; the recording stays. */
    fun editPage(noteId: String, text: String) = write {
        val keep = db.noteDao().getBlocks(noteId).map { it.toDomain() }
            .filter { it.type == NoteBlockType.RECORDING || it.type == NoteBlockType.AUDIO }
        notes.saveBlocks(noteId, SpokenNote.blocks(text) + keep.mapIndexed { i, b -> b.copy(position = 1_000 + i) })
    }

    /** Answers Zuri's question in the margin: the question and the answer join the page. */
    fun answerWonder(noteId: String, question: String, answer: String) = write {
        if (answer.isBlank()) return@write
        val blocks = db.noteDao().getBlocks(noteId).map { it.toDomain() }.sortedBy { it.position }
        val text = blocks.filter { it.type != NoteBlockType.RECORDING && it.type != NoteBlockType.AUDIO }
        val rest = blocks - text.toSet()
        val stamp = System.nanoTime()
        val added = listOf(
            NoteBlock(id = "block_wonder_q_$stamp", noteId = noteId, position = 0, type = NoteBlockType.QUOTE, content = RichText.plain(question)),
            NoteBlock(id = "block_wonder_a_$stamp", noteId = noteId, position = 0, type = NoteBlockType.PARAGRAPH, content = RichText.plain(answer.trim()))
        )
        notes.saveBlocks(noteId, (text + added).mapIndexed { i, b -> b.copy(position = i) } + rest.mapIndexed { i, b -> b.copy(position = 1_000 + i) })
        notes.setMetadata(noteId, JournalKeys.MARGIN, question)
    }

    /** Sends a to-do from a page to Tasks, linked back to the page. Returns at once; saved in the background. */
    fun sendToTasks(noteId: String, todo: String) = write {
        tasks.save(Task(id = "", title = todo.trim(), noteId = noteId, space = "PERSONAL"))
    }

    private fun write(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("JournalViewModel", "A journal change was not saved", e)
        }
    }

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

    companion object {
        /** A recording in one of these states has not been written into its page yet. */
        private val STILL_WRITING = setOf("RECORDING", "SAVED", "QUEUED", "PROCESSING")
        private const val REPAIR_PREFS = "journal_repairs"
        private const val REPAIR_SUMMARY_OUT = "v62_summary_out_of_pages"
        /** Every kind of page the journal shows: journal pages, reflections and gratitude. */
        val JOURNAL_WORKFLOWS = listOf(RecordingType.JOURNAL, RecordingType.REFLECTION, RecordingType.GRATITUDE)

        fun clock(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }
    }
}
