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
    /** Titles of bloomed practices, the one to press first at the front (today's bloom, else the latest). */
    val blooms: List<String> = emptyList(),
    /** Every bloomed practice and the day it bloomed, the most recent first. */
    val bloomed: List<JournalBloom> = emptyList(),
    val shelf: JournalShelf = JournalShelf(),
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

    /** Photos, video, voice notes, doodles and tickets on journal pages, by note id. */
    private val mediaByNote = db.attachmentDao().observeForWorkflows(JOURNAL_WORKFLOWS.map { it.name }).map { list ->
        list.map { it.toDomain() }.groupBy { it.noteId }.mapValues { (_, a) -> a.sortedBy { it.createdAt }.mapNotNull(PageMedia::from) }
    }

    val shelf: StateFlow<JournalShelf?> = JournalShelfStore.observe(app)

    val state: StateFlow<JournalUiState> = combine(
        notes.observeNotesForWorkflows(JOURNAL_WORKFLOWS),
        practices.observeGarden(),
        audioByNote,
        mediaByNote,
        shelf
    ) { all, garden, audio, media, shelfNow ->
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
                bloom = note.metadata[JournalKeys.BLOOM]?.takeIf { it.isNotBlank() },
                marginQuestion = note.metadata[JournalKeys.MARGIN]?.lineSequence()?.firstOrNull { it.isNotBlank() },
                fromVoice = audio[note.id] != null || note.metadata[SpokenKeys.VOICE] == "1",
                voiceLength = audio[note.id]?.durationMs?.takeIf { it > 0 }?.let(::clock)
            )
        }
        val entries = JournalEntries.newestFirst(kept.map { JournalEntries.from(it, audio[it.id], zone, media[it.id].orEmpty()) })
        val bloomed = JournalBlooms.of(garden.filter { it.state == PracticeState.BLOOMED }.map { it.title to it.endedAt }, zone)
        JournalUiState(
            pages = pages, entries = entries, blooms = JournalBlooms.forNewPage(bloomed, LocalDate.now(zone)), bloomed = bloomed,
            shelf = shelfNow ?: JournalShelf(), loaded = true
        )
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
            val r = runCatching { JournalAsk.ask(q, state.value.entries.filterNot { it.isSealed(today) }, today, models) }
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
        // A letter kept before the JSON fix is cleaned on the way out, and kept clean.
        prefs.getString(week, null)?.let { kept ->
            val clean = com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.plainReply(kept)
            if (clean != kept) prefs.edit().putString(week, clean).apply()
            _ask.value = _ask.value.copy(letter = clean); return
        }
        _ask.value = _ask.value.copy(letterLoading = true)
        viewModelScope.launch {
            val text = runCatching { JournalAsk.letter(state.value.entries.filterNot { it.isSealed(today) }, today, models) }.getOrNull()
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
        JournalShelfStore.writingInto?.let { notes.setMetadata(noteId, PageKeys.BOOK, it) }
        notes.keepDraft(noteId)
    }

    /** Replaces a page's words with the person's edit; the recording and media stay. */
    fun editPage(noteId: String, text: String) = write {
        val keep = db.noteDao().getBlocks(noteId).map { it.toDomain() }.filter { it.type in KEPT_BLOCKS }
        notes.saveBlocks(noteId, SpokenNote.blocks(text) + placeKept(keep))
    }

    /** Answers Zuri's question in the margin: the question and the answer join the page. */
    fun answerWonder(noteId: String, question: String, answer: String) = write {
        if (answer.isBlank()) return@write
        val blocks = db.noteDao().getBlocks(noteId).map { it.toDomain() }.sortedBy { it.position }
        val text = blocks.filter { it.type !in KEPT_BLOCKS }
        val rest = blocks - text.toSet()
        val stamp = System.nanoTime()
        val added = listOf(
            NoteBlock(id = "block_wonder_q_$stamp", noteId = noteId, position = 0, type = NoteBlockType.QUOTE, content = RichText.plain(question)),
            NoteBlock(id = "block_wonder_a_$stamp", noteId = noteId, position = 0, type = NoteBlockType.PARAGRAPH, content = RichText.plain(answer.trim()))
        )
        notes.saveBlocks(noteId, (text + added).mapIndexed { i, b -> b.copy(position = i) } + placeKept(rest))
        val asked = notes.getNote(noteId)?.metadata?.get(JournalKeys.MARGIN).orEmpty().split('\n').filter { it.isNotBlank() }
        notes.setMetadata(noteId, JournalKeys.MARGIN, (asked + question).distinct().joinToString("\n"))
    }

    /** Holds on to one line of a page (null lets it go): it comes back on this day. */
    fun keepLine(noteId: String, line: String?) = write { notes.setMetadata(noteId, JournalKeys.LINE, line?.trim()?.take(200).orEmpty()) }

    /** Asks Zuri whether there is a question worth asking about the page being written. */
    suspend fun question(request: WritingAsk, today: LocalDate = LocalDate.now(zone)): WritingOutcome =
        runCatching { JournalQuestions.ask(request, state.value.entries, today, models) }
            .getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it else WritingOutcome.Unavailable("Zuri couldn’t read just now. Keep writing.") }

    /** Sends a to-do from a page to Tasks, linked back to the page. Returns at once; saved in the background. */
    fun sendToTasks(noteId: String, todo: String) = write {
        tasks.save(Task(id = "", title = todo.trim(), noteId = noteId, space = "PERSONAL"))
    }

    // ---------------------------------------------------------------- media on a page

    private val importer by lazy { com.craftflowtechnologies.meetingmind.feature.notes.editor.MediaImporter(app, notes) }

    private val _notice = MutableStateFlow<String?>(null)
    /** A short line for the person when something could not be added. */
    val notice: StateFlow<String?> = _notice.asStateFlow()
    fun clearNotice() { _notice.value = null }

    /** Copies photos or videos from the picker onto a page. Videos over a minute are turned away. */
    fun addMedia(noteId: String, uris: List<android.net.Uri>, caption: String? = null) = write {
        var tooLong = 0
        uris.take(MAX_MEDIA_AT_ONCE).forEach { uri ->
            val a = importer.import(noteId, uri, caption) ?: run { _notice.value = "That one couldn't be read."; return@forEach }
            if (a.kind == com.craftflowtechnologies.meetingmind.core.model.AttachmentKind.VIDEO && (a.durationMs ?: 0) > MAX_VIDEO_MS) {
                notes.deleteAttachment(a.id); tooLong++
            } else appendMediaBlock(noteId, a)
        }
        if (tooLong > 0) _notice.value = "Videos up to a minute fit on a page. Trim it in your gallery and add it again."
    }

    /** A file the camera, the voice recorder or the doodle pad wrote into the page's folder. */
    fun adopt(noteId: String, file: java.io.File, mime: String, caption: String? = null) = write {
        val a = importer.adopt(noteId, file, mime) ?: return@write
        if (a.kind == com.craftflowtechnologies.meetingmind.core.model.AttachmentKind.VIDEO && (a.durationMs ?: 0) > MAX_VIDEO_MS) {
            notes.deleteAttachment(a.id)
            _notice.value = "Videos up to a minute fit on a page. Try a shorter one."
            return@write
        }
        val withCaption = if (caption != null) notes.addAttachment(a.copy(caption = caption)) else a
        appendMediaBlock(noteId, withCaption)
    }

    /** Saves a doodle as a picture on the page. */
    fun addDoodle(noteId: String, bitmap: android.graphics.Bitmap) = write {
        val (file, _) = importer.newCaptureTarget(noteId, "png")
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        val a = importer.adopt(noteId, file, "image/png") ?: return@write
        appendMediaBlock(noteId, notes.addAttachment(a.copy(caption = PageMedia.DOODLE)))
    }

    /** Where the camera or recorder writes, inside the page's own folder. */
    fun captureTarget(noteId: String, extension: String): Pair<java.io.File, android.net.Uri> = importer.newCaptureTarget(noteId, extension)

    fun removeMedia(noteId: String, attachmentId: String) = write {
        val blocks = db.noteDao().getBlocks(noteId).map { it.toDomain() }
        val left = blocks.filterNot { it.payload[NoteBlock.PAYLOAD_ATTACHMENT_ID] == attachmentId }
        if (left.size != blocks.size) notes.saveBlocks(noteId, left)
        notes.deleteAttachment(attachmentId)
    }

    private suspend fun appendMediaBlock(noteId: String, a: com.craftflowtechnologies.meetingmind.core.model.Attachment) {
        val blocks = db.noteDao().getBlocks(noteId).map { it.toDomain() }
        val type = when (a.kind) {
            com.craftflowtechnologies.meetingmind.core.model.AttachmentKind.IMAGE -> NoteBlockType.IMAGE
            com.craftflowtechnologies.meetingmind.core.model.AttachmentKind.VIDEO -> NoteBlockType.VIDEO
            else -> NoteBlockType.AUDIO
        }
        val position = maxOf(MEDIA_POSITION, (blocks.maxOfOrNull { it.position } ?: 0) + 1)
        notes.saveBlocks(noteId, blocks + NoteBlock(
            id = NoteRepository.newId("block"), noteId = noteId, position = position, type = type,
            payload = mapOf(NoteBlock.PAYLOAD_ATTACHMENT_ID to a.id)
        ))
    }

    // ---------------------------------------------------------------- stickers, stamp, song, seal, book

    fun setStickers(noteId: String, stickers: List<JournalSticker>) = write {
        notes.setMetadata(noteId, PageKeys.STICKERS, stickers.take(PageKeys.MAX_STICKERS).joinToString(",") { it.name })
    }

    fun setStamp(noteId: String, place: String?, weather: JournalWeather?, temperature: String?) = write {
        notes.setMetadata(noteId, PageKeys.PLACE, place?.trim()?.take(40).orEmpty())
        notes.setMetadata(noteId, PageKeys.WEATHER, weather?.name.orEmpty())
        notes.setMetadata(noteId, PageKeys.TEMPERATURE, temperature?.trim()?.take(8).orEmpty())
    }

    /** Presses a bloomed practice's flower into the page, or takes it out (null). */
    fun setBloom(noteId: String, title: String?) = write { notes.setMetadata(noteId, JournalKeys.BLOOM, title?.trim()?.take(80).orEmpty()) }

    fun setSong(noteId: String, song: String?) = write { notes.setMetadata(noteId, PageKeys.SONG, song?.trim()?.take(80).orEmpty()) }

    /** Seals a page until [until]; a notification says when it can be opened. */
    fun seal(noteId: String, until: LocalDate, line: String?) = write {
        notes.setMetadata(noteId, PageKeys.SEALED_UNTIL, until.toString())
        notes.setMetadata(noteId, PageKeys.SEAL_LINE, line?.trim()?.take(60).orEmpty())
        JournalReminders.scheduleSealOpen(getApplication(), noteId, until, zone)
    }

    fun setResurface(noteId: String, allowed: Boolean) = write { notes.setMetadata(noteId, PageKeys.NO_RESURFACE, if (allowed) "" else "1") }

    fun setBook(noteId: String, bookId: String?) = write { notes.setMetadata(noteId, PageKeys.BOOK, bookId.orEmpty()) }

    fun saveShelf(update: (JournalShelf) -> JournalShelf) {
        val app = getApplication<Application>()
        val before = JournalShelfStore.read(app)
        val after = update(before)
        JournalShelfStore.write(app, after)
        if (after.sundayMemories != before.sundayMemories) JournalReminders.syncSundayMemories(app, after.sundayMemories)
    }

    /** Binds a new book for one thing and returns its id. */
    fun bindBook(name: String, cover: BookCover, paper: BookPaper): String {
        val id = "book_" + System.currentTimeMillis().toString(36)
        saveShelf { it.copy(books = it.books + TopicBook(id, name.trim().ifBlank { "A book" }.take(30), cover, paper, System.currentTimeMillis())) }
        return id
    }

    /** Recordings sit at 1000+, photos and video at 2000+, each in their old order. */
    private fun placeKept(kept: List<NoteBlock>): List<NoteBlock> {
        val (sound, pictures) = kept.sortedBy { it.position }.partition { it.type == NoteBlockType.RECORDING || it.type == NoteBlockType.AUDIO }
        return sound.mapIndexed { i, b -> b.copy(position = 1_000 + i) } + pictures.mapIndexed { i, b -> b.copy(position = MEDIA_POSITION + i) }
    }

    private fun write(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("JournalViewModel", "A journal change was not saved", e)
        }
    }

    /** Keeps the page as a private journal note and returns its id; a blank page is not kept. */
    suspend fun keep(draft: JournalPageDraft, page: Int, today: LocalDate = LocalDate.now(zone)): String? {
        if (draft.isEmpty) return null
        val book = JournalShelfStore.writingInto
        return notes.createNote(
            workflow = RecordingType.JOURNAL,
            title = JournalDates.title(today),
            metadata = JournalNote.metadata(draft, page) + (book?.let { mapOf(PageKeys.BOOK to it) } ?: emptyMap()),
            initialBlocks = JournalNote.blocks(draft),
            useTemplate = false
        ).id
    }

    companion object {
        /** A recording in one of these states has not been written into its page yet. */
        private val STILL_WRITING = setOf("RECORDING", "SAVED", "QUEUED", "PROCESSING")
        private const val REPAIR_PREFS = "journal_repairs"
        private const val REPAIR_SUMMARY_OUT = "v62_summary_out_of_pages"
        /** Blocks that are not the page's words: kept when the words change. */
        val KEPT_BLOCKS = setOf(NoteBlockType.RECORDING, NoteBlockType.AUDIO, NoteBlockType.IMAGE, NoteBlockType.VIDEO)
        const val MEDIA_POSITION = 2_000
        const val MAX_VIDEO_MS = 61_000L
        const val MAX_MEDIA_AT_ONCE = 10

        /** Every kind of page the journal shows: journal pages, reflections and gratitude. */
        val JOURNAL_WORKFLOWS = listOf(RecordingType.JOURNAL, RecordingType.REFLECTION, RecordingType.GRATITUDE)

        fun clock(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }
    }
}
