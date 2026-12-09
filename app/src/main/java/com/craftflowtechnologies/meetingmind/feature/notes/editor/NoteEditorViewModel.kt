package com.craftflowtechnologies.meetingmind.feature.notes.editor

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.export.ExportFormat
import com.craftflowtechnologies.meetingmind.core.export.NoteExportOptions
import com.craftflowtechnologies.meetingmind.core.export.NoteExportService
import com.craftflowtechnologies.meetingmind.core.export.SubtitleExporter
import com.craftflowtechnologies.meetingmind.core.model.Speaker
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptCopyOptions
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptText
import com.craftflowtechnologies.meetingmind.core.model.Attachment
import com.craftflowtechnologies.meetingmind.core.model.AttachmentKind
import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.Notebook
import com.craftflowtechnologies.meetingmind.core.model.Tag
import com.craftflowtechnologies.meetingmind.core.notes.InlineStyle
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

/** A recording inside a note, as its card shows it. */
data class RecordingCard(
    val meetingId: String,
    val title: String,
    val durationMs: Long,
    val status: String,
    val summary: String?,
    val audioPath: String?,
    /** Set when the recording is a YouTube video: it plays on YouTube, not from a file. */
    val youtube: com.craftflowtechnologies.meetingmind.core.youtube.ParsedYouTubeUrl? = null
)

/** One transcript segment offered by the "Quote from a recording" picker. */
data class ExcerptCandidate(
    val meetingId: String,
    val meetingTitle: String,
    val segmentId: String,
    val speaker: String?,
    val startMs: Long,
    val text: String
)

/**
 * The note editor's state.
 *
 * The block list lives here and is the source of truth while the note is open. It is written to
 * the database shortly after every change, and once more when the editor closes, so nothing is
 * lost to a crash or a swipe-away. The database is read once on open; after that only the parts
 * the editor doesn't own (attachments, tags, recordings, backlinks) are observed.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class NoteEditorViewModel(application: Application, val noteId: String) : AndroidViewModel(application) {

    private val database = MeetMindDatabase.getInstance(application)
    private val notes = NoteRepository(application, database)
    private val media = MediaImporter(application, notes)
    private val history = UndoHistory()

    private val _note = MutableStateFlow<Note?>(null)
    val note: StateFlow<Note?> = _note.asStateFlow()

    private val _blocks = MutableStateFlow<List<NoteBlock>>(emptyList())
    val blocks: StateFlow<List<NoteBlock>> = _blocks.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    /** Set when the note no longer exists (deleted elsewhere); the screen closes. */
    private val _gone = MutableStateFlow(false)
    val gone: StateFlow<Boolean> = _gone.asStateFlow()

    /** Where the caret should go next. The counter makes a repeat request for the same spot fire. */
    data class FocusRequest(val target: FocusTarget, val serial: Long)
    private val _focus = MutableStateFlow<FocusRequest?>(null)
    val focus: StateFlow<FocusRequest?> = _focus.asStateFlow()
    private var focusSerial = 0L

    /** The block with the caret and its selection, as the formatting toolbar needs them. */
    data class Selection(val blockId: String, val start: Int, val end: Int)
    private val _selection = MutableStateFlow<Selection?>(null)
    val selection: StateFlow<Selection?> = _selection.asStateFlow()

    /** Styles switched on (or off) with no text selected; they apply to what is typed next. */
    private val _pendingOn = MutableStateFlow<Set<InlineStyle>>(emptySet())
    val pendingOn: StateFlow<Set<InlineStyle>> = _pendingOn.asStateFlow()
    private val _pendingOff = MutableStateFlow<Set<InlineStyle>>(emptySet())
    val pendingOff: StateFlow<Set<InlineStyle>> = _pendingOff.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _saved = MutableStateFlow(true)
    /** False while a change is waiting to be written. */
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun consumeMessage() { _message.value = null }

    val attachments: StateFlow<Map<String, Attachment>> = database.attachmentDao().observeForNote(noteId)
        .map { list -> list.associate { e -> e.id to Attachment(e.id, e.noteId, runCatching { AttachmentKind.valueOf(e.kind) }.getOrDefault(AttachmentKind.FILE), e.path, e.mimeType, e.sizeBytes, e.width, e.height, e.durationMs, e.caption, e.createdAt) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val tags: StateFlow<List<Tag>> = notes.observeDocument(noteId).map { it?.tags.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Scripture reference id to the translation it was saved with (only those pinned to one). The card shows that translation, as export and Read to Me do. */
    val scriptureVersions: StateFlow<Map<String, Int>> = notes.observeDocument(noteId)
        .map { doc -> doc?.scriptureRefs.orEmpty().mapNotNull { r -> r.versionId?.let { r.id to it } }.toMap() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val allTags: StateFlow<List<Tag>> = notes.observeTags().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val notebooks: StateFlow<List<Notebook>> = notes.observeNotebooks().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val backlinks: StateFlow<List<Note>> = notes.observeBacklinks(noteId)
        .let { f -> with(com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility) { f.withoutJournalWhenLocked { it.workflow.name } } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Null until the database has answered, so the moment never plans on the empty first frame.
    private val recordingCards = database.noteDao().observeMeetingsForNote(noteId)
        .map { list ->
            list.associate {
                it.id to RecordingCard(it.id, it.title, it.durationMs, it.status, it.summaryText, it.audioFilePath,
                    youtube = com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser.parse(it.audioFilePath))
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val recordings: StateFlow<Map<String, RecordingCard>> = recordingCards.map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** False until the note's recordings have been read. */
    val recordingsLoaded: StateFlow<Boolean> = recordingCards.map { it != null }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Titles of notes that NOTE_LINK blocks point to, kept current if a linked note is renamed. */
    val linkedTitles: StateFlow<Map<String, String>> = _blocks
        .map { blocks -> blocks.mapNotNull { it.payload[NoteBlock.PAYLOAD_NOTE_ID] }.toSet() }
        .flatMapLatest { ids ->
            if (ids.isEmpty()) flowOf(emptyMap())
            else combine(ids.map { id -> notes.observeNote(id).map { id to (it?.title?.ifBlank { "Untitled note" } ?: "Deleted note") } }) { it.toMap() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private var saveJob: Job? = null

    // ------------------------------------------------------------ version history (PRD_M0 §4.6)

    private val versions = com.craftflowtechnologies.meetingmind.core.notes.NoteVersionRepository(database, notes)
    val versionList: StateFlow<List<com.craftflowtechnologies.meetingmind.core.database.NoteVersionSummary>> =
        versions.observe(noteId).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The note as it was opened: saved as a version when this session first changes it. */
    private var opened: com.craftflowtechnologies.meetingmind.core.notes.NoteSnapshot? = null
    private var sessionStarted = false
    private var lastSessionSnapshotAt = 0L

    /** Saves the note as it was when opened (once), and every [SESSION_SNAPSHOT_MS] of editing after. */
    private suspend fun sessionSnapshot() {
        val now = System.currentTimeMillis()
        if (!sessionStarted) {
            sessionStarted = true
            lastSessionSnapshotAt = now
            opened?.let { versions.snapshot(noteId, com.craftflowtechnologies.meetingmind.core.notes.VersionReason.EDIT_SESSION, blocks = it.blocks, title = it.title) }
        } else if (now - lastSessionSnapshotAt >= SESSION_SNAPSHOT_MS) {
            lastSessionSnapshotAt = now
            versions.snapshot(noteId, com.craftflowtechnologies.meetingmind.core.notes.VersionReason.EDIT_SESSION, blocks = _blocks.value)
        }
    }

    /** Saves the note as it is right now, before something changes a lot of it. */
    private fun snapshotBefore(reason: com.craftflowtechnologies.meetingmind.core.notes.VersionReason, label: String? = null) {
        val current = _blocks.value
        val title = _note.value?.title
        viewModelScope.launch { versions.snapshot(noteId, reason, label, blocks = current, title = title) }
    }

    fun saveVersion() = viewModelScope.launch {
        flush()
        val id = versions.snapshot(noteId, com.craftflowtechnologies.meetingmind.core.notes.VersionReason.MANUAL)
        _message.value = if (id != null) "Version saved" else "Nothing new to save"
    }

    suspend fun loadVersion(versionId: String) = versions.load(versionId)

    fun restoreVersion(versionId: String) = viewModelScope.launch {
        flush()
        val restored = versions.restore(versionId) ?: return@launch
        history.record(_blocks.value)
        _blocks.value = BlockEditing.ensureTrailingParagraph(restored.blocks, noteId)
        _note.value = _note.value?.copy(title = restored.title)
        refreshHistory()
        _message.value = "Restored. The version you replaced is in history too."
    }

    init {
        viewModelScope.launch {
            // A note made from a YouTube video carries its source line at the bottom (older ones get it now).
            runCatching { notes.ensureYouTubeSource(noteId) }
            val doc = notes.getDocument(noteId)
            if (doc == null) { _gone.value = true; return@launch }
            _note.value = doc.note
            var lastObservedUpdatedAt = doc.note.updatedAt
            synced = doc.blocks.sortedBy { it.position }
            // AI paragraphs saved with the model's JSON wrapper read as the Markdown inside (no migration).
            // Untouched template sections of a recording's note are not shown (display only; the next save writes the note without them).
            // Written notes drop their untouched template sections the same way (see EmptyTemplateSections.pruneWritten).
            val shownOnLoad = com.craftflowtechnologies.meetingmind.core.notes.EmptyTemplateSections.pruneWritten(
                com.craftflowtechnologies.meetingmind.core.notes.EmptyTemplateSections.prune(
                    com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.repairBlocks(doc.blocks.sortedBy { it.position }),
                    doc.note.workflow
                ),
                doc.note.workflow
            )
            _blocks.value = BlockEditing.ensureTrailingParagraph(shownOnLoad, noteId)
            opened = com.craftflowtechnologies.meetingmind.core.notes.NoteSnapshot(doc.note.title, doc.blocks.sortedBy { it.position })
            _loaded.value = true
            // Keep note-level fields (title from a recording, status) current, and reload blocks
            // written underneath (a retry's or polish's notes, another screen) whenever this editor has
            // nothing unsaved. With unsaved edits the next save merges them with what is stored.
            notes.observeNote(noteId).collect { fresh ->
                if (fresh == null) _gone.value = true
                else {
                    _note.value = _note.value?.let { mine ->
                        // The title the user is typing wins over one arriving from the database.
                        // The saved title is trimmed; the one on screen keeps the space just typed.
                        fresh.copy(title = if (titleDirty || mine.title.trim() == fresh.title.trim()) mine.title else fresh.title)
                    } ?: fresh
                    // (Before: no reload once a session started and the note had generated content. A
                    // recording card counts as generated, and a pause save started a session, so an
                    // editor left open on a failed import never saw its retry's notes and then saved
                    // the empty note back over them.)
                    if (fresh.updatedAt > lastObservedUpdatedAt && _saved.value && !dirty) {
                        lastObservedUpdatedAt = fresh.updatedAt
                        notes.getDocument(noteId)?.let { refreshed ->
                            val stored = refreshed.blocks.sortedBy { it.position }
                            // Its own save comes back unchanged: nothing to reload.
                            if (!dirty && !NoteMerge.sameList(stored, synced)) {
                                synced = stored
                                val sorted = BlockEditing.ensureTrailingParagraph(com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.repairBlocks(stored), noteId)
                                _blocks.value = sorted
                                if (!sessionStarted) opened = com.craftflowtechnologies.meetingmind.core.notes.NoteSnapshot(refreshed.note.title, sorted)
                            }
                        }
                    } else {
                        lastObservedUpdatedAt = maxOf(lastObservedUpdatedAt, fresh.updatedAt)
                    }
                }
            }
        }
        // A recording added while the note is open (Record here) gets its card.
        viewModelScope.launch {
            recordings.collect { cards ->
                if (!_loaded.value) return@collect
                val shown = _blocks.value.mapNotNull { it.payload[NoteBlock.PAYLOAD_MEETING_ID] }.toSet()
                val missing = cards.keys.filter { it !in shown }
                if (missing.isNotEmpty()) {
                    val added = missing.map { recordingBlock(it) }
                    update(BlockEditing.insertAfter(_blocks.value, lastContentIndex(), added).blocks, recordUndo = false)
                }
            }
        }
    }

    // ------------------------------------------------------------ text

    /** The text of block [blockId] changed to [newText]; [cursor] is where the caret now is. */
    fun onTextChanged(blockId: String, newText: String, cursor: Int) {
        val blocks = _blocks.value
        val index = blocks.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = blocks[index]
        if (newText == block.content.text) return
        if (pasteAsMarkdown(blocks, index, newText)) return
        val content = block.content.withEditedText(newText, _pendingOn.value, _pendingOff.value)
        var result = BlockEditing.applyTextEdit(blocks, index, content, cursor)
        BlockEditing.applyShortcut(result.blocks, index, cursor)?.let { result = it }
        val structural = result.blocks.size != blocks.size || result.blocks[index].type != block.type
        history.record(blocks, typingBlockId = if (structural) null else blockId)
        update(result.blocks, recordUndo = false)
        if (structural || result.focus?.blockId != blockId) result.focus?.let { requestFocus(it) }
    }

    /** A Markdown paste becomes formatted blocks, as one undo step with a version saved first. */
    private fun pasteAsMarkdown(blocks: List<NoteBlock>, index: Int, newText: String): Boolean {
        val inserted = BlockEditing.insertion(blocks[index].content.text, newText)
        if (inserted.text.length < 2) return false
        val result = BlockEditing.pasteMarkdown(blocks, index, inserted, clipboardMarkdown(inserted.text)) ?: return false
        val structural = result.blocks.size != blocks.size || result.blocks[index].type != blocks[index].type
        if (structural) snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_PASTE)
        history.record(blocks)
        update(result.blocks, recordUndo = false)
        result.focus?.let { requestFocus(it) }
        if (structural) _message.value = "Pasted as one block · tap it to edit · Undo to take it back"
        return true
    }

    /**
     * The clipboard's formatted copy of [pasted] as Markdown, when the clipboard holds HTML for
     * the very text that arrived (a selection copied from ChatGPT, a web page, Docs). Null
     * otherwise, and whenever the clipboard can't be read.
     */
    private fun clipboardMarkdown(pasted: String): String? = runCatching {
        if ('\n' !in pasted.trim()) return null
        val clipboard = getApplication<android.app.Application>().getSystemService(android.content.ClipboardManager::class.java) ?: return null
        val item = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
        val html = item.htmlText?.takeIf { it.isNotBlank() } ?: return null
        fun norm(s: CharSequence) = s.toString().replace(Regex("\\s+"), " ").trim()
        val plain = item.text ?: android.text.Html.fromHtml(html, android.text.Html.FROM_HTML_MODE_COMPACT)
        if (norm(plain) != norm(pasted)) return null
        com.craftflowtechnologies.meetingmind.core.notes.HtmlToMarkdown.convert(html).takeIf { it.isNotBlank() }
    }.getOrNull()

    fun onSelectionChanged(blockId: String, start: Int, end: Int) {
        if (_editingMarkdown.value != null) editMarkdown(null)
        val previous = _selection.value
        _selection.value = Selection(blockId, minOf(start, end), maxOf(start, end))
        // Moving the caret somewhere else ends any "bold is on for what I type next".
        if (previous != null && (previous.blockId != blockId || previous.start != start)) {
            _pendingOn.value = emptySet()
            _pendingOff.value = emptySet()
        }
    }

    fun onBlockFocusLost(blockId: String) {
        if (_selection.value?.blockId == blockId) _selection.value = null
    }

    fun onBackspaceAtStart(blockId: String) {
        val blocks = _blocks.value
        val index = blocks.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val result = BlockEditing.backspaceAtStart(blocks, index)
        if (result.blocks != blocks) update(result.blocks)
        result.focus?.let { requestFocus(it) }
    }

    // ------------------------------------------------------------ formatting

    /** Bold, italic and the rest. With nothing selected it applies to what is typed next. */
    fun toggleInline(style: InlineStyle) {
        val sel = _selection.value ?: return
        val blocks = _blocks.value
        val index = blocks.indexOfFirst { it.id == sel.blockId }.takeIf { it >= 0 } ?: return
        val block = blocks[index]
        if (sel.start == sel.end) {
            val activeNow = isActive(style)
            if (activeNow) { _pendingOn.value -= style; _pendingOff.value += style }
            else { _pendingOff.value -= style; _pendingOn.value += style }
            return
        }
        val content = block.content.toggleStyle(style, sel.start, sel.end)
        update(blocks.replace(index, block.copy(content = content)))
    }

    /** Whether [style] shows as on in the toolbar for the current caret or selection. */
    fun isActive(style: InlineStyle): Boolean {
        val sel = _selection.value ?: return false
        if (style in _pendingOff.value) return false
        if (style in _pendingOn.value) return true
        val block = _blocks.value.firstOrNull { it.id == sel.blockId } ?: return false
        return block.content.hasStyle(style, sel.start, sel.end)
    }

    fun setLink(url: String?) {
        val sel = _selection.value ?: return
        val blocks = _blocks.value
        val index = blocks.indexOfFirst { it.id == sel.blockId }.takeIf { it >= 0 } ?: return
        val block = blocks[index]
        val (start, end) = if (sel.start == sel.end) {
            block.content.linkAt(sel.start)?.let { it.start to it.end } ?: return
        } else sel.start to sel.end
        val clean = url?.trim()?.takeIf { it.isNotEmpty() }?.let { if ("://" in it || it.startsWith("mailto:")) it else "https://$it" }
        val content = if (clean == null) block.content.removeStyle(InlineStyle.LINK, start, end)
        else block.content.applyStyle(InlineStyle.LINK, start, end, clean)
        update(blocks.replace(index, block.copy(content = content)))
    }

    fun currentLink(): String? {
        val sel = _selection.value ?: return null
        return _blocks.value.firstOrNull { it.id == sel.blockId }?.content?.linkAt(sel.start)?.url
    }

    // ------------------------------------------------------------ AI edit on a selection

    /** Selected text (or the whole block, with nothing selected) being rewritten by AI. */
    data class AiEdit(
        val blockId: String,
        val start: Int,
        val end: Int,
        val original: String,
        val action: String? = null,
        val instruction: String = "",
        val busy: Boolean = false,
        val partial: String? = null,
        val result: String? = null,
        val error: String? = null,
        val provider: String? = null
    )

    /** Pending inline diff staged on the note canvas for explicit per-block Accept / Discard review. */
    data class PendingBlockDiff(
        val id: String,
        val blockId: String,
        val start: Int,
        val end: Int,
        val label: String,
        val originalText: String,
        val proposedMarkdown: String
    )

    private val _aiEdit = MutableStateFlow<AiEdit?>(null)
    val aiEdit: StateFlow<AiEdit?> = _aiEdit.asStateFlow()

    // ---------------------------------------------------------- [n] citations: play the moment in place

    /** The cited moment open in the citation sheet, with the block that cites it. */
    private val _citation = MutableStateFlow<Pair<NoteBlock, com.craftflowtechnologies.meetingmind.core.notes.NoteCitations.Cite>?>(null)
    val citation: StateFlow<Pair<NoteBlock, com.craftflowtechnologies.meetingmind.core.notes.NoteCitations.Cite>?> = _citation.asStateFlow()

    fun openCitation(block: NoteBlock, cite: com.craftflowtechnologies.meetingmind.core.notes.NoteCitations.Cite) { _citation.value = block to cite }
    fun closeCitation() { _citation.value = null }

    /** The recording behind a meeting id, if its audio file is on this phone. */
    suspend fun citationAudioFor(meetingId: String): com.craftflowtechnologies.meetingmind.feature.learning.components.CitationAudio? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val m = runCatching { database.meetingDao().getMeetingById(meetingId) }.getOrNull() ?: return@withContext null
            val path = m.audioFilePath?.takeIf { java.io.File(it).exists() } ?: return@withContext null
            com.craftflowtechnologies.meetingmind.feature.learning.components.CitationAudio(recordingId = m.id, title = m.title.ifBlank { "Recording" }, filePath = path)
        }
    private val _pendingDiffs = MutableStateFlow<List<PendingBlockDiff>>(emptyList())
    val pendingDiffs: StateFlow<List<PendingBlockDiff>> = _pendingDiffs.asStateFlow()
    private var aiEditJob: kotlinx.coroutines.Job? = null
    private val geminiTransport by lazy {
        com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(getApplication())
    }

    /** Opens AI edit on the selection; with only a caret, on the whole block. False when there is nothing to edit. */
    fun startAiEdit(): Boolean {
        val sel = _selection.value ?: return false
        val block = _blocks.value.firstOrNull { it.id == sel.blockId } ?: return false
        val (start, end) = if (sel.end > sel.start) sel.start to sel.end else 0 to block.content.text.length
        val text = block.content.text.substring(start.coerceAtMost(block.content.text.length), end.coerceAtMost(block.content.text.length))
        if (text.isBlank()) { _message.value = "Write or select some text first"; return false }
        _aiEdit.value = AiEdit(block.id, start, end, text)
        return true
    }

    fun runAiEdit(action: String, instruction: String) {
        val edit = _aiEdit.value ?: return
        aiEditJob?.cancel()
        _aiEdit.value = edit.copy(action = action, instruction = instruction, busy = true, partial = null, result = null, error = null, provider = null)
        aiEditJob = viewModelScope.launch {
            val block = _blocks.value.firstOrNull { it.id == edit.blockId }
            val title = _note.value?.title.orEmpty()
            val prompt = buildString {
                append("Instruction: ").append(instruction).append("\n\n")
                if (title.isNotBlank()) append("The note is titled: ").append(title).append("\n")
                if (block != null && block.content.text.length > edit.original.length) {
                    append("The paragraph it sits in, for context only:\n").append(block.content.text).append("\n\n")
                }
                append("Text to edit:\n").append(edit.original)
            }
            val requestedProfile = withContext(Dispatchers.IO) {
                com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(getApplication())
                    .preferencesFlow.first().processingProfile
            }
            val effectiveProfile = withContext(Dispatchers.IO) {
                com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy.forNote(getApplication(), noteId, requestedProfile)
            }
            val cloudReady = effectiveProfile == com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.INTERNET &&
                runCatching { geminiTransport.refreshConfigured() }.getOrDefault(false)

            val raw = StringBuilder()
            var doneText: String? = null
            var provider: String? = null
            var failure: String? = null
            if (cloudReady) {
                geminiTransport.stream(
                    com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest(
                        modelId = com.craftflowtechnologies.meetingmind.ai.routing.DefaultAiModelRouter.GEMINI_INTELLIGENCE_MODEL,
                        systemInstruction = AI_EDIT_SYSTEM,
                        prompt = prompt,
                        thinkingLevel = com.craftflowtechnologies.meetingmind.ai.cloud.ThinkingLevel.LOW,
                        temperature = 0.4f,
                        timeoutMs = 60_000L
                    )
                ).collect { ev ->
                    when (ev) {
                        is com.craftflowtechnologies.meetingmind.ai.cloud.AiStreamEvent.TextDelta -> {
                            raw.append(ev.text)
                            val cur = _aiEdit.value
                            if (cur != null) _aiEdit.value = cur.copy(partial = com.craftflowtechnologies.meetingmind.core.notes.PasteTool.clean(raw.toString()))
                        }
                        is com.craftflowtechnologies.meetingmind.ai.cloud.AiStreamEvent.Completed -> {
                            doneText = ev.text
                            provider = com.craftflowtechnologies.meetingmind.ai.cloud.DeepSeek.lastProvider
                        }
                        is com.craftflowtechnologies.meetingmind.ai.cloud.AiStreamEvent.Failed -> failure = ev.error.describeFailure()
                        else -> Unit
                    }
                }
            }

            // One-way local LLM fallback when offline, privacy-restricted, free-tier exhausted, or no key configured.
            if (doneText.isNullOrBlank() && raw.isEmpty()) {
                val localResolved = withContext(Dispatchers.IO) {
                    com.craftflowtechnologies.meetingmind.ai.routing.LanguageModelFactory(
                        context = getApplication(),
                        modelStorage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(getApplication()),
                        geminiTransport = geminiTransport
                    ).resolveLocal(
                        com.craftflowtechnologies.meetingmind.core.model.ModelCapability.SUMMARIZATION,
                        com.craftflowtechnologies.meetingmind.core.model.ModelTier.RECOMMENDED
                    )
                }
                if (localResolved != null) {
                    failure = null
                    val localPrompt = "$AI_EDIT_SYSTEM\n\n$prompt"
                    try {
                        localResolved.languageModel.generateStream(localPrompt, maxOutputTokens = 1024).collect { ev ->
                            when (ev) {
                                is com.craftflowtechnologies.meetingmind.ai.cloud.AiStreamEvent.TextDelta -> {
                                    raw.append(ev.text)
                                    val cur = _aiEdit.value
                                    if (cur != null) _aiEdit.value = cur.copy(partial = com.craftflowtechnologies.meetingmind.core.notes.PasteTool.clean(raw.toString()))
                                }
                                is com.craftflowtechnologies.meetingmind.ai.cloud.AiStreamEvent.Completed -> {
                                    doneText = ev.text
                                    provider = localResolved.modelId
                                }
                                is com.craftflowtechnologies.meetingmind.ai.cloud.AiStreamEvent.Failed -> {
                                    failure = ev.error.describeFailure()
                                }
                                else -> Unit
                            }
                        }
                        if (provider == null && (doneText != null || raw.isNotEmpty())) {
                            provider = localResolved.modelId
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        // A native on-device engine failure (or out of memory) must not take the app down.
                        failure = "On-device AI stopped before finishing. Try again, or use Internet mode."
                    } finally {
                        com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmEngineManager.release()
                    }
                } else if (!cloudReady) {
                    val cur = _aiEdit.value ?: return@launch
                    _aiEdit.value = cur.copy(
                        busy = false,
                        error = "AI editing needs Internet mode with a Gemini key, or an installed on-device AI model in Settings."
                    )
                    return@launch
                }
            }
            val current = _aiEdit.value ?: return@launch
            val finalRaw = (doneText ?: raw.toString())
            val cleaned = com.craftflowtechnologies.meetingmind.core.notes.PasteTool.clean(finalRaw)
            _aiEdit.value = when {
                cleaned.isNotBlank() -> current.copy(busy = false, partial = null, result = cleaned, provider = provider ?: com.craftflowtechnologies.meetingmind.ai.cloud.DeepSeek.lastProvider)
                failure != null -> current.copy(busy = false, partial = null, error = failure)
                else -> current.copy(busy = false, partial = null, error = "The AI returned nothing. Try again.")
            }
        }
    }

    /** Puts the AI's text in place of the original ([replace]) or as new blocks under it. One undo step. */
    fun applyAiEdit(replace: Boolean) {
        val edit = _aiEdit.value ?: return
        val text = edit.result ?: return
        val blocks = _blocks.value
        val index = blocks.indexOfFirst { it.id == edit.blockId }.takeIf { it >= 0 } ?: run { _aiEdit.value = null; return }
        applyReplacementToBlock(blocks, index, edit.start, edit.end, text, replace, edit.action)
        _aiEdit.value = null
        _pendingDiffs.value = _pendingDiffs.value.filterNot { it.blockId == edit.blockId }
        _message.value = if (replace) "Replaced · Undo puts the original back" else "Added below · Undo to remove it"
    }

    /** Stages the current AI rewrite as an inline green/red diff proposal directly on the note canvas. */
    fun stageAiEditAsDiff() {
        val edit = _aiEdit.value ?: return
        val text = edit.result ?: return
        val diff = PendingBlockDiff(
            id = "diff_${java.util.UUID.randomUUID().toString().take(8)}",
            blockId = edit.blockId,
            start = edit.start,
            end = edit.end,
            label = edit.action ?: "AI edit",
            originalText = edit.original,
            proposedMarkdown = text
        )
        _pendingDiffs.value = _pendingDiffs.value.filterNot { it.blockId == edit.blockId } + diff
        _aiEdit.value = null
        _message.value = "Staged inline diff on canvas"
    }

    fun acceptBlockDiff(diffId: String) {
        val diff = _pendingDiffs.value.firstOrNull { it.id == diffId } ?: return
        val blocks = _blocks.value
        val index = blocks.indexOfFirst { it.id == diff.blockId }
        if (index >= 0) {
            applyReplacementToBlock(blocks, index, diff.start, diff.end, diff.proposedMarkdown, replace = true, label = diff.label)
        }
        _pendingDiffs.value = _pendingDiffs.value.filterNot { it.id == diffId }
        _message.value = "Applied edit · Undo puts the original back"
    }

    fun rejectBlockDiff(diffId: String) {
        _pendingDiffs.value = _pendingDiffs.value.filterNot { it.id == diffId }
    }

    fun acceptAllDiffs() {
        val diffs = _pendingDiffs.value
        if (diffs.isEmpty()) return
        snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, "Apply ${diffs.size} AI edits")
        var current = _blocks.value
        history.record(current)
        diffs.forEach { diff ->
            val idx = current.indexOfFirst { it.id == diff.blockId }
            if (idx >= 0) {
                val res = computeReplacement(current, idx, diff.start, diff.end, diff.proposedMarkdown, replace = true)
                current = res.blocks
            }
        }
        update(current, recordUndo = false)
        _pendingDiffs.value = emptyList()
        _message.value = "Applied ${diffs.size} edits · Undo puts originals back"
    }

    fun rejectAllDiffs() {
        _pendingDiffs.value = emptyList()
    }

    private fun applyReplacementToBlock(
        blocks: List<NoteBlock>,
        index: Int,
        start: Int,
        end: Int,
        text: String,
        replace: Boolean,
        label: String?
    ) {
        snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, label)
        val result = computeReplacement(blocks, index, start, end, text, replace)
        history.record(blocks)
        update(result.blocks, recordUndo = false)
        result.focus?.let { requestFocus(it) }
    }

    private fun computeReplacement(
        blocks: List<NoteBlock>,
        index: Int,
        start: Int,
        end: Int,
        text: String,
        replace: Boolean
    ): EditResult {
        val block = blocks[index]
        return if (replace) {
            val clampedEnd = end.coerceAtMost(block.content.text.length)
            val clampedStart = start.coerceAtMost(clampedEnd)
            BlockEditing.pasteMarkdown(blocks, index, BlockEditing.Insertion(clampedStart, clampedEnd, text)) ?: run {
                val (before, _) = block.content.splitAt(clampedStart)
                val after = block.content.splitAt(clampedEnd).second
                val content = before.append(RichText.plain(text)).append(after)
                BlockEditing.applyTextEdit(blocks, index, content, before.text.length + text.length)
            }
        } else {
            BlockEditing.insertAfter(blocks, index, com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport.parse(text, noteId))
        }
    }

    fun dismissAiEdit() {
        aiEditJob?.cancel()
        _aiEdit.value = null
    }

    fun cancelAiEdit() {
        aiEditJob?.cancel()
        _aiEdit.value = _aiEdit.value?.copy(busy = false)
    }

    fun toggleBlockType(type: NoteBlockType) {
        val id = _selection.value?.blockId ?: return
        val index = _blocks.value.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        update(BlockEditing.toggleType(_blocks.value, index, type))
    }

    fun focusedType(): NoteBlockType? = _selection.value?.let { sel -> _blocks.value.firstOrNull { it.id == sel.blockId }?.type }

    fun indent(delta: Int) {
        val id = _selection.value?.blockId ?: return
        val index = _blocks.value.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        update(BlockEditing.indent(_blocks.value, index, delta))
    }

    fun toggleChecked(blockId: String) {
        val index = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        update(BlockEditing.toggleChecked(_blocks.value, index))
        val checked = _blocks.value.getOrNull(index)?.checked ?: return
        viewModelScope.launch { tasks.forBlock(blockId)?.takeIf { it.done != checked }?.let { tasks.toggleDone(it.id) } }
    }

    // ------------------------------------------------------------ tasks

    private val tasks by lazy { com.craftflowtechnologies.meetingmind.core.tasks.TaskReminders.repository(getApplication()) }
    /** The people this note is about (a prayer request's "praying for", a testimony's "who it touched"). */
    val notePeople: StateFlow<List<com.craftflowtechnologies.meetingmind.core.tasks.Person>> by lazy {
        tasks.observePeopleForNote(noteId).stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptyList())
    }
    fun addPersonToNote(name: String) = viewModelScope.launch { tasks.savePerson(name).let { tasks.linkNote(noteId, it.id) } }
    fun linkPerson(p: com.craftflowtechnologies.meetingmind.core.tasks.Person) = viewModelScope.launch { tasks.linkNote(noteId, p.id) }
    fun unlinkPerson(p: com.craftflowtechnologies.meetingmind.core.tasks.Person) = viewModelScope.launch { tasks.unlinkNote(noteId, p.id) }
    val people: StateFlow<List<com.craftflowtechnologies.meetingmind.core.tasks.Person>> by lazy {
        tasks.observePeople().stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptyList())
    }

    /** A task drafted from one line of the note — the existing one if the line is already a task. */
    suspend fun taskFor(blockId: String): com.craftflowtechnologies.meetingmind.core.tasks.Task? {
        tasks.forBlock(blockId)?.let { return it }
        val b = _blocks.value.firstOrNull { it.id == blockId } ?: return null
        val text = b.content.text.trim().ifEmpty { return null }
        val workflow = _note.value?.workflow
        val faith = com.craftflowtechnologies.meetingmind.ai.faith.AskSermon.isFaith(workflow)
        val kind = when {
            b.sectionKey?.contains("apply", ignoreCase = true) == true || (faith && b.sectionKey?.contains("action") == true) -> com.craftflowtechnologies.meetingmind.core.tasks.TaskKind.APPLY
            workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER_REQUEST -> com.craftflowtechnologies.meetingmind.core.tasks.TaskKind.PRAYER
            else -> com.craftflowtechnologies.meetingmind.core.tasks.TaskKind.TASK
        }
        val person = com.craftflowtechnologies.meetingmind.core.tasks.TaskRules.personMentioned(text, tasks.allPeople())
        return com.craftflowtechnologies.meetingmind.core.tasks.Task(
            id = "", title = text, kind = kind, personId = person?.id, noteId = noteId, blockId = b.id,
            meetingId = b.payload[NoteBlock.PAYLOAD_MEETING_ID], startMs = b.payload[NoteBlock.PAYLOAD_START_MS]?.toLongOrNull()
        )
    }

    /** Plants a line of this note as a practice in Your garden; the practice remembers the note. */
    fun plantPractice(request: com.craftflowtechnologies.meetingmind.feature.personal.PlantRequest) = viewModelScope.launch {
        val app = getApplication<android.app.Application>()
        com.craftflowtechnologies.meetingmind.core.practice.PracticeRepository(
            com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase.getInstance(app),
            onRemindersChanged = { com.craftflowtechnologies.meetingmind.core.tasks.TaskReminders.sync(app) }
        ).plant(
            title = request.title,
            rhythm = com.craftflowtechnologies.meetingmind.feature.personal.PlantMapping.rhythm(request.rhythm),
            remindMinutes = request.nudge.minutes,
            checkInWeeks = request.checkInWeeks,
            sourceNoteId = request.sourceNoteId,
            sourceTitle = request.sourceTitle
        )
        android.widget.Toast.makeText(app, "Planted in your garden", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun saveTask(task: com.craftflowtechnologies.meetingmind.core.tasks.Task, newPersonName: String?) = viewModelScope.launch {
        val personId = newPersonName?.takeIf { it.isNotBlank() }?.let { tasks.savePerson(it).id } ?: task.personId
        tasks.save(task.copy(personId = personId))
        personId?.let { tasks.linkNote(noteId, it) }
        // A line that became a task reads as one: it gets a checkbox.
        task.blockId?.let { id ->
            val i = _blocks.value.indexOfFirst { it.id == id }
            val b = _blocks.value.getOrNull(i)
            if (b != null && b.type != NoteBlockType.CHECKLIST && b.type.isText) update(_blocks.value.toMutableList().also { it[i] = b.copy(type = NoteBlockType.CHECKLIST) })
        }
    }

    // ------------------------------------------------------------ blocks

    fun move(from: Int, to: Int, recordUndo: Boolean = false) {
        update(BlockEditing.move(_blocks.value, from, to), recordUndo)
    }

    /** Called once when a drag starts, so the whole drag undoes as one step. */
    fun beginMove() {
        history.record(_blocks.value)
        refreshHistory()
    }

    fun moveBy(blockId: String, delta: Int) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        update(BlockEditing.move(_blocks.value, i, (i + delta).coerceIn(0, _blocks.value.lastIndex)))
    }

    fun deleteBlock(blockId: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        update(BlockEditing.ensureTrailingParagraph(BlockEditing.delete(_blocks.value, i), noteId))
        // A deleted photo's file goes too; a deleted recording card keeps its recording.
        block.payload[NoteBlock.PAYLOAD_ATTACHMENT_ID]?.let { id ->
            if (_blocks.value.none { it.payload[NoteBlock.PAYLOAD_ATTACHMENT_ID] == id }) {
                viewModelScope.launch { notes.deleteAttachment(id) }
            }
        }
    }

    fun duplicateBlock(blockId: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        update(BlockEditing.duplicate(_blocks.value, i))
    }

    fun turnInto(blockId: String, type: NoteBlockType) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        if (!block.type.isText) return
        update(_blocks.value.replace(i, block.copy(type = type, indent = if (type.isListItem) block.indent else 0)))
        requestFocus(FocusTarget(blockId, block.content.text.length))
    }

    fun setCaption(blockId: String, caption: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        history.record(_blocks.value, typingBlockId = blockId)
        update(_blocks.value.replace(i, block.copy(content = RichText.plain(caption))), recordUndo = false)
    }

    /** Inserts a fresh text block of [type] after the caret's block (or at the end). */
    fun insertText(type: NoteBlockType) {
        val block = NoteBlock(id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = type)
        insert(listOf(block))
    }

    // ------------------------------------------------------------ paste tools

    /** The tools sheet for one Markdown block: what ran, and its result waiting to be accepted. */
    data class PasteToolState(
        val blockId: String,
        val tool: com.craftflowtechnologies.meetingmind.core.notes.PasteTool? = null,
        val busy: Boolean = false,
        val progress: String? = null,
        val result: String? = null,
        val error: String? = null,
        val provider: String? = null
    )

    private val _pasteTools = MutableStateFlow<PasteToolState?>(null)
    val pasteTools: StateFlow<PasteToolState?> = _pasteTools.asStateFlow()
    private var pasteToolJob: kotlinx.coroutines.Job? = null

    fun openPasteTools(blockId: String) { _pasteTools.value = PasteToolState(blockId) }
    fun closePasteTools() { pasteToolJob?.cancel(); _pasteTools.value = null }
    fun cancelPasteTool() {
        pasteToolJob?.cancel()
        _pasteTools.value = _pasteTools.value?.copy(busy = false, progress = null)
    }

    fun runPasteTool(tool: com.craftflowtechnologies.meetingmind.core.notes.PasteTool) {
        val state = _pasteTools.value ?: return
        val block = _blocks.value.firstOrNull { it.id == state.blockId } ?: return
        val text = block.content.text
        if (text.isBlank()) {
            _pasteTools.value = state.copy(tool = tool, busy = false, error = "Write or paste some text first.", progress = null)
            return
        }
        pasteToolJob?.cancel()
        _pasteTools.value = state.copy(tool = tool, busy = true, result = null, error = null, progress = "${tool.label}…")
        pasteToolJob = viewModelScope.launch {
            val T = com.craftflowtechnologies.meetingmind.core.notes.PasteTool
            val pieces = if (T.rewritesWhole(tool)) T.chunks(text) else listOf(text.take(120_000))
            val done = StringBuilder()
            for ((i, piece) in pieces.withIndex()) {
                if (pieces.size > 1) _pasteTools.value = _pasteTools.value?.copy(progress = "${tool.label} · part ${i + 1} of ${pieces.size}…")
                val r = geminiTransport.execute(
                    com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest(
                        modelId = com.craftflowtechnologies.meetingmind.ai.routing.DefaultAiModelRouter.GEMINI_INTELLIGENCE_MODEL,
                        systemInstruction = T.SYSTEM,
                        prompt = T.prompt(tool, piece),
                        temperature = 0.3f,
                        timeoutMs = 60_000L
                    )
                )
                if (r !is com.craftflowtechnologies.meetingmind.ai.common.AiResult.Success) {
                    val why = (r as? com.craftflowtechnologies.meetingmind.ai.common.AiResult.Failed)?.message ?: (r as? com.craftflowtechnologies.meetingmind.ai.common.AiResult.ModelUnavailable)?.message ?: "The AI couldn't do that just now."
                    _pasteTools.value = _pasteTools.value?.copy(busy = false, error = why, progress = null)
                    return@launch
                }
                if (done.isNotEmpty()) done.append("\n\n")
                done.append(T.clean(r.value))
            }
            _pasteTools.value = _pasteTools.value?.copy(busy = false, result = done.toString().trim(), progress = null, provider = com.craftflowtechnologies.meetingmind.ai.cloud.DeepSeek.lastProvider)
        }
    }

    /** The free tidy: chat buttons out, code boxed, tables rebuilt. No AI, instant. */
    fun tidyWithoutAi(blockId: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        val tidy = com.craftflowtechnologies.meetingmind.core.notes.AiPasteCleanup.clean(block.content.text)
        if (tidy.markdown == block.content.text.trim()) { _message.value = "Already tidy"; return }
        replaceMarkdown(i, tidy.markdown, "Tidy")
        _message.value = tidy.changes.joinToString(" · ").ifBlank { "Tidied" }
    }

    fun acceptPasteTool(replace: Boolean) {
        val state = _pasteTools.value ?: return
        val result = state.result ?: return
        val i = _blocks.value.indexOfFirst { it.id == state.blockId }.takeIf { it >= 0 } ?: return
        val tool = state.tool
        if (replace && tool?.output != com.craftflowtechnologies.meetingmind.core.notes.PasteTool.Output.BELOW) {
            replaceMarkdown(i, result, tool?.label ?: "AI")
            _message.value = "${tool?.label ?: "Done"} · Step back from the block's tools"
        } else {
            val added = NoteBlock(id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = NoteBlockType.MARKDOWN,
                content = RichText.plain(result), sectionKey = _blocks.value[i].sectionKey)
            update(BlockEditing.insertAfter(_blocks.value, i, listOf(added)).blocks)
            _message.value = "${tool?.label ?: "Result"} added below"
        }
        _pasteTools.value = null
    }

    /** Replaces a Markdown block's text, keeping the old text in its history for Step back. */
    private fun replaceMarkdown(index: Int, text: String, label: String) {
        val block = _blocks.value[index]
        val history = historyOf(block) + (label to block.content.text)
        val payload = block.payload + (NoteBlock.PAYLOAD_HISTORY to encodeHistory(history.takeLast(8)))
        snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, label)
        update(_blocks.value.replace(index, block.copy(content = RichText.plain(text), payload = payload)))
    }

    fun stepBack(blockId: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        val history = historyOf(block)
        val (label, text) = history.lastOrNull() ?: return
        update(_blocks.value.replace(i, block.copy(content = RichText.plain(text), payload = block.payload + (NoteBlock.PAYLOAD_HISTORY to encodeHistory(history.dropLast(1))))))
        _message.value = "Back to before \"$label\""
        _pasteTools.value = _pasteTools.value?.copy(result = null, tool = null, error = null)
    }

    fun restoreOriginal(blockId: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val raw = _blocks.value[i].payload[NoteBlock.PAYLOAD_RAW] ?: return
        replaceMarkdown(i, raw, "Original")
        _message.value = "Showing the paste as it arrived · Step back to undo"
        _pasteTools.value = null
    }

    internal fun historyOf(block: NoteBlock): List<Pair<String, String>> = runCatching {
        val a = org.json.JSONArray(block.payload[NoteBlock.PAYLOAD_HISTORY] ?: return emptyList())
        (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("tool") to o.getString("text") } }
    }.getOrDefault(emptyList())

    private fun encodeHistory(h: List<Pair<String, String>>) =
        org.json.JSONArray(h.map { (tool, text) -> org.json.JSONObject().put("tool", tool).put("text", text) }).toString()

    /**
     * "Use a template" on an empty written note: the template's sections replace the blank line, and
     * the note takes that template's type. Does nothing once the note has anything typed in it.
     */
    fun applyTemplate(type: com.craftflowtechnologies.meetingmind.core.model.RecordingType) {
        val note = _note.value ?: return
        if (!_blocks.value.all { it.type.isText && it.content.isEmpty }) return
        val sections = com.craftflowtechnologies.meetingmind.core.model.Workflows.startingBlocks(type, noteId, forRecording = false)
        if (sections.isEmpty()) return
        val updated = note.copy(workflow = type)
        _note.value = updated
        update(BlockEditing.ensureTrailingParagraph(sections, noteId))
        viewModelScope.launch { runCatching { notes.updateNote(updated) } }
    }

    /** A new, empty Markdown block, opened for writing. */
    fun insertMarkdown() {
        val block = NoteBlock(id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = NoteBlockType.MARKDOWN)
        insert(listOf(block))
        _editingMarkdown.value = block.id
    }

    /** Inserts a native math formula block with default derivation template. */
    fun insertMath(latex: String = "\\frac{d}{dx}[f(x)] = \\lim_{h \\to 0} \\frac{f(x+h) - f(x)}{h}") {
        val block = NoteBlock(
            id = NoteRepository.newId("block"),
            noteId = noteId,
            position = 0,
            type = NoteBlockType.MATH,
            content = com.craftflowtechnologies.meetingmind.core.notes.RichText.plain(latex)
        )
        insert(listOf(block))
    }

    /** Inserts a semantic academic callout (definition, theorem, exam tip). */
    fun insertCallout(kind: String = "DEFINITION", title: String = "Definition", body: String = "") {
        val payload = mapOf(
            NoteBlock.PAYLOAD_CALLOUT_KIND to kind,
            NoteBlock.PAYLOAD_CALLOUT_TITLE to title
        )
        val block = NoteBlock(
            id = NoteRepository.newId("block"),
            noteId = noteId,
            position = 0,
            type = NoteBlockType.CALLOUT,
            content = com.craftflowtechnologies.meetingmind.core.notes.RichText.plain(body),
            payload = payload
        )
        insert(listOf(block))
    }

    /** Inserts a Mermaid architecture or state diagram block. */
    fun insertDiagram(syntax: String = "graph TD\n    A[Input] --> B[Process]\n    B --> C[Output]") {
        val payload = mapOf(NoteBlock.PAYLOAD_DIAGRAM_SYNTAX to syntax)
        val block = NoteBlock(
            id = NoteRepository.newId("block"),
            noteId = noteId,
            position = 0,
            type = NoteBlockType.DIAGRAM,
            content = com.craftflowtechnologies.meetingmind.core.notes.RichText.plain(syntax),
            payload = payload
        )
        insert(listOf(block))
    }

    fun updateMathBlock(blockId: String, text: String, steps: String? = null) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        val payload = if (steps != null) block.payload + (NoteBlock.PAYLOAD_MATH_STEPS to steps) else block.payload - NoteBlock.PAYLOAD_MATH_STEPS
        update(_blocks.value.replace(i, block.copy(content = com.craftflowtechnologies.meetingmind.core.notes.RichText.plain(text), payload = payload)))
    }

    fun updateCalloutBlock(blockId: String, kind: String, title: String?, text: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        var payload = block.payload + (NoteBlock.PAYLOAD_CALLOUT_KIND to kind)
        payload = if (!title.isNullOrBlank()) payload + (NoteBlock.PAYLOAD_CALLOUT_TITLE to title) else payload - NoteBlock.PAYLOAD_CALLOUT_TITLE
        update(_blocks.value.replace(i, block.copy(content = com.craftflowtechnologies.meetingmind.core.notes.RichText.plain(text), payload = payload)))
    }

    fun updateDiagramBlock(blockId: String, syntax: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        val payload = block.payload + (NoteBlock.PAYLOAD_DIAGRAM_SYNTAX to syntax)
        update(_blocks.value.replace(i, block.copy(content = com.craftflowtechnologies.meetingmind.core.notes.RichText.plain(syntax), payload = payload)))
    }

    /** The Markdown block open as source, if any. */
    private val _editingMarkdown = MutableStateFlow<String?>(null)
    val editingMarkdown: StateFlow<String?> = _editingMarkdown.asStateFlow()
    fun editMarkdown(blockId: String?) {
        val closing = _editingMarkdown.value
        _editingMarkdown.value = blockId
        // A Markdown block closed with nothing in it goes away.
        if (closing != null && closing != blockId) {
            val i = _blocks.value.indexOfFirst { it.id == closing }
            if (i >= 0 && _blocks.value[i].type == NoteBlockType.MARKDOWN && _blocks.value[i].content.text.isBlank()) {
                update(BlockEditing.ensureTrailingParagraph(BlockEditing.delete(_blocks.value, i), noteId))
            }
        }
    }

    /** Opens a Markdown block out into ordinary blocks, one per heading, paragraph and list item. */
    fun convertToBlocks(blockId: String) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        if (block.type != NoteBlockType.MARKDOWN) return
        val parsed = com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport.parse(block.content.text, noteId).map { it.copy(sectionKey = block.sectionKey) }
        snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_PASTE, "Before splitting into blocks")
        update(BlockEditing.ensureTrailingParagraph(_blocks.value.subList(0, i) + parsed + _blocks.value.subList(i + 1, _blocks.value.size), noteId))
        _message.value = "Split into ${parsed.size} blocks · Undo puts it back"
    }

    /** Every run of your own text in the note becomes one Markdown block (media and recordings stay). */
    fun combineTextIntoMarkdown() {
        val blocks = _blocks.value
        if (blocks.isEmpty()) return
        val combined = BlockEditing.ensureTrailingParagraph(BlockEditing.combineIntoMarkdown(blocks, 0, blocks.lastIndex), noteId)
        if (combined.size >= blocks.size) { _message.value = "Nothing to combine"; return }
        snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.MANUAL, "Before combining")
        update(combined)
        _message.value = "${blocks.size} blocks → ${combined.size} · Undo puts them back"
    }

    /** Hides AI blocks the person reported (a line, or a whole AI section), or shows them again. */
    fun setHiddenAfterReport(blockIds: Collection<String>, hidden: Boolean) {
        val ids = blockIds.toSet()
        if (ids.isEmpty()) return
        val key = com.craftflowtechnologies.meetingmind.core.aireport.AiReport.PAYLOAD_HIDDEN_AFTER_REPORT
        val next = _blocks.value.map { b ->
            if (b.id !in ids) b else b.copy(payload = if (hidden) b.payload + (key to "true") else b.payload - key)
        }
        update(next, recordUndo = false)
    }

    /** Folds a heading's section away, or a long block down to its first lines; again to unfold. */
    fun toggleFold(blockId: String, key: String = NoteBlock.PAYLOAD_FOLDED) {
        val i = _blocks.value.indexOfFirst { it.id == blockId }.takeIf { it >= 0 } ?: return
        val block = _blocks.value[i]
        val on = block.payload[key] == "1"
        val payload = if (on) block.payload - key else block.payload + (key to "1")
        update(_blocks.value.replace(i, block.copy(payload = payload)), recordUndo = false)
    }

    fun insertDivider() = insert(listOf(NoteBlock(id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = NoteBlockType.DIVIDER)))

    fun insertMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = uris.mapNotNull { media.import(noteId, it) }
            if (imported.size < uris.size) _message.value = "Couldn't add ${uris.size - imported.size} of the items"
            insert(imported.map { mediaBlock(it) })
        }
    }

    /** A recording's transcript, for reading it in place inside the note. */
    suspend fun transcriptOf(meetingId: String): List<com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment> =
        com.craftflowtechnologies.meetingmind.core.repository.TranscriptRepository(database).getTranscriptDirect(meetingId).segments

    /** A recording's words and who said them: the note's Transcript view and its one-tap copy. */
    suspend fun transcriptWithSpeakers(meetingId: String): Pair<List<com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment>, List<com.craftflowtechnologies.meetingmind.core.model.Speaker>> {
        val segments = transcriptOf(meetingId)
        val speakers = database.speakerDao().getSpeakersForMeetingDirect(meetingId).map {
            com.craftflowtechnologies.meetingmind.core.model.Speaker(it.id, it.meetingId, it.speakerIndex, it.originalLabel, it.customName, it.colorHex, it.confidence)
        }
        return segments to speakers
    }

    /** The note's cover picture: shown on its timeline card and at the top of the note. */
    fun setCover(uri: Uri) {
        viewModelScope.launch {
            val attachment = media.import(noteId, uri) ?: run { _message.value = "Couldn't use that picture"; return@launch }
            val old = _note.value?.metadata?.get(NoteRepository.COVER_KEY)
            setMetadata(mapOf(NoteRepository.COVER_KEY to attachment.id)).join()
            old?.let { dropUnusedAttachment(it) }
        }
    }

    fun removeCover() {
        viewModelScope.launch {
            val old = _note.value?.metadata?.get(NoteRepository.COVER_KEY) ?: return@launch
            setMetadata(mapOf(NoteRepository.COVER_KEY to "")).join()
            dropUnusedAttachment(old)
        }
    }

    private suspend fun dropUnusedAttachment(id: String) {
        if (_blocks.value.none { it.payload[NoteBlock.PAYLOAD_ATTACHMENT_ID] == id }) notes.deleteAttachment(id)
    }

    /** A capture target for the camera; call [adoptCapture] once it has written the file. */
    fun captureTarget(video: Boolean) = media.newCaptureTarget(noteId, if (video) "mp4" else "jpg")

    fun adoptCapture(file: File, video: Boolean) {
        viewModelScope.launch {
            val attachment = media.adopt(noteId, file, if (video) "video/mp4" else "image/jpeg")
            if (attachment != null) insert(listOf(mediaBlock(attachment)))
        }
    }

    fun shareableUri(file: File): Uri = media.shareableUri(file)

    /** Adds a Bible passage the person chose. Its text is fetched live wherever it's shown. */
    fun insertScripture(reference: com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference, versionId: Int? = null) =
        insertScriptures(listOf(reference), versionId = versionId)

    /**
     * Adds passages in the order given, as one block each. [userText] is text the person typed
     * for a single passage; it is shown instead of the fetched text, labelled as theirs.
     */
    fun insertScriptures(
        references: List<com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference>,
        userText: String? = null,
        userLabel: String? = null,
        versionId: Int? = null
    ) {
        if (references.isEmpty()) return
        val made = references.map { reference ->
            scriptureBlock(reference, userText.takeIf { references.size == 1 }, userLabel, versionId)
        }
        insert(made.map { it.first })
        viewModelScope.launch { notes.addScriptureRefs(made.map { it.second }) }
    }

    // ------------------------------------------------------------ assistant

    val assistant by lazy { com.craftflowtechnologies.meetingmind.feature.assistant.AssistantSession(getApplication(), viewModelScope, noteId, assistantBridge) }

    /** The assistant's hands in this note: every change goes through [update], so it undoes like typing. */
    val assistantBridge = object : com.craftflowtechnologies.meetingmind.feature.assistant.EditorBridge {
        override val noteId: String get() = this@NoteEditorViewModel.noteId
        override fun blocks(): List<NoteBlock> = _blocks.value

        override fun insert(afterId: String?, blocks: List<NoteBlock>): List<String> {
            val list = _blocks.value.toMutableList()
            val after = afterId?.let { id -> list.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
            // At the end, but before a trailing empty line the person left for typing.
            val at = if (afterId == com.craftflowtechnologies.meetingmind.feature.assistant.AppAssistantHost.FIRST) 0 else after?.plus(1) ?: list.indexOfLast { !(it.type == NoteBlockType.PARAGRAPH && it.content.isEmpty) }.plus(1)
            list.addAll(at.coerceIn(0, list.size), blocks.map { it.copy(noteId = noteId) })
            update(list)
            return blocks.map { it.id }
        }

        override fun remove(ids: Set<String>): List<Pair<Int, NoteBlock>> {
            val removed = _blocks.value.withIndex().filter { it.value.id in ids }.map { it.index to it.value }
            if (removed.isNotEmpty()) update(_blocks.value.filterNot { it.id in ids })
            return removed
        }

        override fun restore(removed: List<Pair<Int, NoteBlock>>, dropIds: Set<String>) {
            val list = _blocks.value.filterNot { it.id in dropIds }.toMutableList()
            removed.sortedBy { it.first }.forEach { (i, b) -> list.add(i.coerceIn(0, list.size), b) }
            update(list)
        }

        override fun scripture(reference: com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference): NoteBlock {
            val (block, ref) = scriptureBlock(reference, null, null, null)
            viewModelScope.launch { notes.addScriptureRefs(listOf(ref)) }
            return block
        }
    }

    private fun scriptureBlock(
        reference: com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference, userText: String?, userLabel: String?, versionId: Int?
    ): Pair<NoteBlock, com.craftflowtechnologies.meetingmind.core.model.ScriptureRef> {
        val blockId = NoteRepository.newId("block")
        val refId = NoteRepository.newId("scripture")
        val payload = buildMap {
            put(NoteBlock.PAYLOAD_SCRIPTURE_REF_ID, refId)
            put("reference", reference.display())
            if (userText != null) {
                put(NoteBlock.PAYLOAD_USER_TEXT, userText)
                userLabel?.let { put(NoteBlock.PAYLOAD_USER_LABEL, it) }
            }
        }
        val block = NoteBlock(
            id = blockId, noteId = noteId, position = 0, type = NoteBlockType.SCRIPTURE,
            content = RichText.plain(reference.display()), payload = payload, source = BlockSource.SCRIPTURE
        )
        return block to com.craftflowtechnologies.meetingmind.core.model.ScriptureRef(
            refId, noteId, blockId, reference.usfm, reference.chapter, reference.verseStart, reference.verseEnd,
            versionId, com.craftflowtechnologies.meetingmind.core.model.ScriptureOrigin.USER, createdAt = System.currentTimeMillis()
        )
    }

    fun insertNoteLink(target: Note) {
        insert(
            listOf(
                NoteBlock(
                    id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = NoteBlockType.NOTE_LINK,
                    payload = mapOf(NoteBlock.PAYLOAD_NOTE_ID to target.id, "title" to target.title)
                )
            )
        )
    }

    fun insertExcerpt(candidate: ExcerptCandidate) {
        insert(
            listOf(
                NoteBlock(
                    id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = NoteBlockType.TRANSCRIPT_EXCERPT,
                    content = RichText.plain(candidate.text),
                    payload = buildMap {
                        put(NoteBlock.PAYLOAD_MEETING_ID, candidate.meetingId)
                        put(NoteBlock.PAYLOAD_START_MS, candidate.startMs.toString())
                        candidate.speaker?.let { put(NoteBlock.PAYLOAD_SPEAKER, it) }
                    },
                    source = BlockSource.TRANSCRIPT,
                    sourceSegmentIds = listOf(candidate.segmentId)
                )
            )
        )
    }

    /** Which part of a recording "Insert from a recording" adds. */
    enum class RecordingContent { SUMMARY, TRANSCRIPT }

    /**
     * Adds a recording's summary or transcript as blocks after the focused block (or at the end), as one
     * undoable step. The transcript is the text the app shows, with speakers' current names.
     */
    fun insertFromRecording(meetingId: String, what: RecordingContent) {
        viewModelScope.launch {
            val blocks = withContext(Dispatchers.IO) { recordingBlocks(meetingId, what) }
            if (blocks.isEmpty()) {
                _message.value = if (what == RecordingContent.SUMMARY) "This recording has no summary yet" else "This recording has no transcript yet"
                return@launch
            }
            insert(blocks)
        }
    }

    private suspend fun recordingBlocks(meetingId: String, what: RecordingContent): List<NoteBlock> {
        val segments = database.transcriptDao().getSegmentsForMeetingDirect(meetingId).map {
            com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment(
                id = it.id, meetingId = it.meetingId, speakerId = it.speakerId, speakerName = it.speakerName, startMs = it.startMs,
                endMs = it.endMs, text = it.text, confidence = it.confidence, isUserEdited = it.isUserEdited, cleanedText = it.cleanedText
            )
        }
        return when (what) {
            RecordingContent.TRANSCRIPT -> {
                val speakers = database.speakerDao().getSpeakersForMeetingDirect(meetingId).map {
                    com.craftflowtechnologies.meetingmind.core.model.Speaker(it.id, it.meetingId, it.speakerIndex, it.originalLabel, it.customName, it.colorHex, it.confidence)
                }
                val body = com.craftflowtechnologies.meetingmind.core.notes.TranscriptBlocks.build(noteId, meetingId, segments, speakers)
                if (body.isEmpty()) emptyList() else {
                    val title = recordings.value.takeIf { it.size > 1 }?.get(meetingId)?.title?.takeIf { it.isNotBlank() }
                    listOf(headingBlock(if (title != null) "Transcript: $title" else "Transcript")) + body
                }
            }
            RecordingContent.SUMMARY -> {
                fun ids(json: String) = runCatching { org.json.JSONArray(json).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
                val meeting = database.meetingDao().getMeetingById(meetingId)
                com.craftflowtechnologies.meetingmind.core.notes.SummaryBlocks.build(
                    noteId, meetingId, meeting?.summaryText,
                    decisions = database.decisionDao().getDecisionsForMeetingDirect(meetingId).map {
                        com.craftflowtechnologies.meetingmind.core.model.Decision(it.id, it.meetingId, it.text, sourceSegmentIds = ids(it.sourceSegmentIdsJson))
                    },
                    actionItems = database.actionItemDao().getActionItemsForMeetingDirect(meetingId).map {
                        com.craftflowtechnologies.meetingmind.core.model.ActionItem(
                            it.id, it.meetingId, it.task, assigneeName = it.assigneeName, deadline = it.deadline,
                            isCompleted = it.isCompleted, sourceSegmentIds = ids(it.sourceSegmentIdsJson)
                        )
                    },
                    questions = database.questionDao().getQuestionsForMeetingDirect(meetingId).map {
                        com.craftflowtechnologies.meetingmind.core.model.Question(
                            it.id, it.meetingId, it.text, resolved = it.resolved, answer = it.answer, sourceSegmentIds = ids(it.sourceSegmentIdsJson)
                        )
                    },
                    segmentStarts = segments.associate { it.id to it.startMs }
                )
            }
        }
    }

    private fun headingBlock(text: String) = NoteBlock(
        id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = NoteBlockType.HEADING_2,
        content = RichText.plain(text), source = BlockSource.TRANSCRIPT
    )

    suspend fun excerptCandidates(): List<ExcerptCandidate> = withContext(Dispatchers.IO) {
        recordings.value.values.flatMap { card ->
            database.transcriptDao().getSegmentsForMeetingDirect(card.meetingId).map {
                ExcerptCandidate(card.meetingId, card.title, it.id, it.speakerName, it.startMs, it.cleanedText ?: it.text)
            }
        }
    }

    suspend fun linkableNotes(query: String): List<Note> {
        val all = if (query.isBlank()) notes.observeNotes().first().take(50) else notes.searchNotes(query)
        return com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.filter(all.filter { it.id != noteId }) { it.workflow.name }
    }

    private fun insert(newBlocks: List<NoteBlock>) {
        if (newBlocks.isEmpty()) return
        val blocks = _blocks.value
        val at = _selection.value?.blockId?.let { id -> blocks.indexOfFirst { it.id == id } }?.takeIf { it >= 0 } ?: lastContentIndex()
        val result = BlockEditing.insertAfter(blocks, at, newBlocks)
        update(result.blocks)
        result.focus?.let { requestFocus(it) }
    }

    /** The last block that isn't the empty trailing paragraph. */
    private fun lastContentIndex(): Int {
        val blocks = _blocks.value
        val last = blocks.lastIndex
        return if (last >= 0 && blocks[last].type == NoteBlockType.PARAGRAPH && blocks[last].content.isEmpty) last - 1 else last
    }

    private fun mediaBlock(a: Attachment) = NoteBlock(
        id = NoteRepository.newId("block"), noteId = noteId, position = 0,
        type = when (a.kind) { AttachmentKind.IMAGE -> NoteBlockType.IMAGE; AttachmentKind.VIDEO -> NoteBlockType.VIDEO; else -> NoteBlockType.AUDIO },
        payload = mapOf(NoteBlock.PAYLOAD_ATTACHMENT_ID to a.id)
    )

    private fun recordingBlock(meetingId: String) = NoteBlock(
        id = "block_rec_$meetingId", noteId = noteId, position = 0, type = NoteBlockType.RECORDING,
        payload = mapOf(NoteBlock.PAYLOAD_MEETING_ID to meetingId), source = BlockSource.TRANSCRIPT, sectionKey = "recording"
    )

    // ------------------------------------------------------------ undo

    fun undo() {
        history.undo(_blocks.value)?.let { update(it, recordUndo = false) }
        refreshHistory()
    }

    fun redo() {
        history.redo(_blocks.value)?.let { update(it, recordUndo = false) }
        refreshHistory()
    }

    private fun refreshHistory() {
        _canUndo.value = history.canUndo
        _canRedo.value = history.canRedo
    }

    // ------------------------------------------------------------ note fields

    private var titleDirty = false
    private var titleJob: Job? = null

    fun setTitle(title: String) {
        _note.value = _note.value?.copy(title = title)
        titleDirty = true
        _saved.value = false
        titleJob?.cancel()
        titleJob = viewModelScope.launch {
            delay(SAVE_DELAY_MS)
            if (!promoteDraftIfNeeded()) { titleDirty = false; _saved.value = true; return@launch }
            notes.renameNote(noteId, title)
            titleDirty = false
            _saved.value = saveJob?.isActive != true
        }
    }

    /** Workflow fields such as a sermon's speaker and church. Blank removes the field. */
    fun setMetadata(values: Map<String, String>) = viewModelScope.launch {
        val current = _note.value ?: return@launch
        val merged = (current.metadata + values).filterValues { it.isNotBlank() }
        _note.value = current.copy(metadata = merged)
        notes.updateNote(current.copy(metadata = merged))
    }

    // ---------------------------------------------------------------- prayer requests

    /** Adds a dated update to this prayer request, in the open editor's own blocks. */
    fun addPrayerUpdate(text: String) {
        if (text.isBlank()) return
        update(NoteRepository.withPrayerUpdate(_blocks.value, noteId, text, System.currentTimeMillis()))
        _message.value = "Update added"
    }

    /** Marks this request answered and opens a testimony pre-filled from it. */
    fun markAnswered(onTestimony: (String) -> Unit) = viewModelScope.launch {
        flush()
        notes.markAnswered(noteId)
        _note.value = _note.value?.copy(status = com.craftflowtechnologies.meetingmind.core.model.NoteStatus.ANSWERED, answeredAt = System.currentTimeMillis())
        onTestimony(notes.startTestimony(noteId).id)
    }

    fun reopenRequest() = viewModelScope.launch {
        notes.reopenRequest(noteId)
        _note.value = _note.value?.copy(status = com.craftflowtechnologies.meetingmind.core.model.NoteStatus.OPEN, answeredAt = null)
    }

    fun startTestimony(onCreated: (String) -> Unit) = viewModelScope.launch {
        flush()
        onCreated(notes.startTestimony(noteId).id)
    }

    fun setPinned(pinned: Boolean) = viewModelScope.launch { notes.setPinned(noteId, pinned) }
    fun setPrivate(private: Boolean) = viewModelScope.launch { notes.setPrivate(noteId, private) }
    fun moveToNotebook(notebookId: String) = viewModelScope.launch {
        notes.moveToNotebook(noteId, notebookId)
        _message.value = "Moved to ${notebooks.value.firstOrNull { it.id == notebookId }?.name ?: "notebook"}"
    }
    fun createNotebookAndMove(name: String) = viewModelScope.launch {
        val notebook = notes.createNotebook(name, com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL)
        notes.moveToNotebook(noteId, notebook.id)
        _message.value = "Moved to ${notebook.name}"
    }
    fun addTag(name: String) = viewModelScope.launch { notes.addTag(noteId, name) }
    fun removeTag(tagId: String) = viewModelScope.launch { notes.removeTag(noteId, tagId) }
    fun archive(onDone: () -> Unit) = viewModelScope.launch { flush(); notes.archiveNote(noteId); onDone() }

    fun delete(onDone: (detachedRecordings: Int) -> Unit) = viewModelScope.launch {
        saveJob?.cancel()
        titleJob?.cancel()
        deleted = true
        notes.moveToTrash(noteId)
        onDone(0)
    }

    // ------------------------------------------------------------ export

    enum class CopyKind(val label: String, val hint: String) {
        MARKDOWN("Markdown", "For ChatGPT, Claude, Notion, Obsidian"),
        RICH("Formatted text", "For Google Docs, Gmail, Word"),
        WHATSAPP("WhatsApp", "Bold and lists as WhatsApp shows them"),
        PLAIN("Plain text", "Just the words")
    }

    /** The note as text for the clipboard: the text, and HTML alongside it for [CopyKind.RICH]. Private sections stay out. */
    fun copyText(kind: CopyKind): Pair<String, String?> {
        val workflow = _note.value?.workflow ?: com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL
        val hidden = com.craftflowtechnologies.meetingmind.core.model.Workflows.template(workflow).privateKeys
        val blocks = _blocks.value.filter { it.sectionKey == null || it.sectionKey !in hidden }
        val title = _note.value?.title
        val T = com.craftflowtechnologies.meetingmind.core.notes.NoteText
        return when (kind) {
            CopyKind.MARKDOWN -> T.markdown(blocks, title) to null
            CopyKind.RICH -> T.plain(blocks, title) to T.html(blocks, title)
            CopyKind.WHATSAPP -> T.whatsApp(blocks, title) to null
            CopyKind.PLAIN -> T.plain(blocks, title) to null
        }
    }

    /** What the person chose in the export sheet before the system file picker opened; lives here so it survives the picker. */
    var pendingExport: Pair<ExportFormat, Boolean>? = null
    /** A "Take it with you" file waiting for the person to pick where it's saved. */
    var pendingTakeFile: File? = null

    /** Copies [file] to where the person chose to save it. */
    fun saveFileTo(uri: Uri, file: File) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } != null }.getOrDefault(false)
            }
            _message.value = if (ok) "Saved ${file.name}" else "Couldn't save that file"
        }
    }
    private var lastExportError: String? = null

    /**
     * Writes an export to the place the person picked. Runs in this view-model's scope, not the
     * screen's: the file picker takes the app away, and whatever happens to the screen meanwhile
     * (a lock, a rotation) must not cancel the save. Says what happened either way.
     */
    fun saveExportTo(uri: android.net.Uri, format: ExportFormat, includePrivate: Boolean) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            lastExportError = null
            val ok = runCatching {
                withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri, "wt") }?.use { out -> exportTo(format, includePrivate, out) } ?: false
            }.onFailure { lastExportError = it.message ?: it::class.simpleName }.getOrDefault(false)
            _message.value = if (ok) "Saved ${format.displayName}" else "Couldn't save: ${lastExportError ?: "the file couldn't be written"}"
        }
    }

    suspend fun exportTo(format: ExportFormat, includePrivate: Boolean, out: OutputStream): Boolean {
        flush()
        return withContext(Dispatchers.IO) {
            val workflow = _note.value?.workflow ?: com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL
            val options = NoteExportOptions(
                includePrivateSections = includePrivate,
                privateSectionKeys = com.craftflowtechnologies.meetingmind.core.model.Workflows.template(workflow).privateKeys,
                serifBody = com.craftflowtechnologies.meetingmind.core.model.Workflows.usesSerif(workflow)
            )
            runCatching { NoteExportService(getApplication(), database).export(noteId, format, out, options).also { out.flush() } }
                .onFailure { lastExportError = it.message ?: it::class.simpleName }
                .getOrDefault(false)
        }
    }

    /** Writes an export into the shareable cache folder and returns the file. */
    suspend fun exportForSharing(format: ExportFormat, includePrivate: Boolean): File? {
        val dir = File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "${fileSafeTitle()}.${format.extension}")
        val ok = file.outputStream().use { exportTo(format, includePrivate, it) }
        return file.takeIf { ok && it.length() > 0 }
    }

    fun fileSafeTitle(): String =
        (_note.value?.title?.ifBlank { null } ?: "Note").replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().take(60).ifBlank { "Note" }

    // ------------------------------------------------------------ take it with you

    /** The meeting of the note's first recording block, or null when the note has no recording. */
    private fun firstRecordingMeetingId(): String? =
        _blocks.value.firstOrNull { it.type == NoteBlockType.RECORDING }?.payload?.get(NoteBlock.PAYLOAD_MEETING_ID)

    /** A recording's transcript as plain text, with speakers' current names. */
    private suspend fun transcriptText(meetingId: String): String {
        val (segments, speakers) = transcriptWithSpeakers(meetingId)
        return TranscriptText.format(segments, speakers, TranscriptCopyOptions(speakers = true))
    }

    /** The text of what [what] names, as plain words. A note with a transcript puts a rule and a heading between them. */
    suspend fun takeItText(what: TakeWhat): String {
        val note = copyText(CopyKind.PLAIN).first
        if (what == TakeWhat.NOTE) return note
        val transcript = firstRecordingMeetingId()?.let { transcriptText(it) }.orEmpty()
        return when {
            what == TakeWhat.TRANSCRIPT -> transcript
            transcript.isBlank() -> note
            else -> "$note\n\n---\n\nTranscript\n\n$transcript"
        }
    }

    /**
     * Writes what [what] names as [how] into the shareable cache folder and returns the file, or null
     * when the format does not apply or the write fails. Whole-note PDF, Word and Markdown reuse the
     * note exporter. Transcript and combined takes have no PDF or Word writer, so they fall back to a
     * text file: check the returned file's extension for its real type.
     */
    suspend fun takeItFile(what: TakeWhat, how: TakeHow): File? {
        val dir = File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val title = fileSafeTitle()
        val exportFormat = exportFormatFor(how)
        val meetingId = firstRecordingMeetingId()
        return runCatching {
            when {
                what == TakeWhat.NOTE && exportFormat != null -> exportForSharing(exportFormat, includePrivate = false)
                // The transcript alone as a document: the recording's own transcript exporter, with times and speakers.
                what == TakeWhat.TRANSCRIPT && meetingId != null && exportFormat != null -> transcriptDocument(meetingId, exportFormat, dir, title)
                exportFormat != null || how == TakeHow.TEXT ->
                    writeCacheText(File(dir, "$title.${if (how == TakeHow.MARKDOWN) "md" else "txt"}"), takeItText(what))
                what == TakeWhat.TRANSCRIPT && meetingId != null && how == TakeHow.SRT ->
                    writeCacheText(File(dir, "$title.srt"), SubtitleExporter.srt(transcriptOf(meetingId)))
                what == TakeWhat.TRANSCRIPT && meetingId != null && how == TakeHow.VTT ->
                    writeCacheText(File(dir, "$title.vtt"), SubtitleExporter.vtt(transcriptOf(meetingId)))
                what == TakeWhat.TRANSCRIPT && meetingId != null && how == TakeHow.AUDIO -> copyRecordingAudio(meetingId, dir, title)
                else -> null
            }
        }.getOrNull()
    }

    /** The recording's transcript as a PDF, Word or Markdown document, the way the recording page exports it. */
    private suspend fun transcriptDocument(meetingId: String, format: ExportFormat, dir: File, title: String): File? = withContext(Dispatchers.IO) {
        val meeting = com.craftflowtechnologies.meetingmind.core.repository.MeetingRepository(getApplication(), database).getMeetingByIdDirect(meetingId)
            ?: return@withContext null
        val file = File(dir, "$title transcript.${format.extension}")
        file.outputStream().use { out ->
            com.craftflowtechnologies.meetingmind.core.export.ExportManager.write(
                format = format,
                contentType = com.craftflowtechnologies.meetingmind.core.export.ExportContentType.TRANSCRIPT,
                meeting = meeting,
                segments = transcriptOf(meetingId),
                decisions = emptyList(),
                actionItems = emptyList(),
                summaryText = null,
                out = out
            )
        }
        file.takeIf { it.length() > 0 }
    }

    /** The export writer a format uses, or null for the formats that are not whole-note exports. */
    private fun exportFormatFor(how: TakeHow): ExportFormat? = when (how) {
        TakeHow.PDF -> ExportFormat.PDF
        TakeHow.WORD -> ExportFormat.DOCX
        TakeHow.MARKDOWN -> ExportFormat.MARKDOWN
        else -> null
    }

    private suspend fun writeCacheText(file: File, text: String): File = withContext(Dispatchers.IO) {
        file.apply { writeText(text) }
    }

    /** Copies the recording's audio file into the cache folder, keeping its extension. Null when it is not a local file. */
    private suspend fun copyRecordingAudio(meetingId: String, dir: File, title: String): File? {
        val source = recordings.value[meetingId]?.audioPath?.let { File(it) }?.takeIf { it.isFile } ?: return null
        val name = if (source.extension.isEmpty()) title else "$title.${source.extension}"
        return withContext(Dispatchers.IO) { source.copyTo(File(dir, name), overwrite = true) }
    }

    /** The MIME type to give the share sheet for [how]. */
    fun mimeFor(how: TakeHow): String = when (how) {
        TakeHow.COPY, TakeHow.TEXT -> "text/plain"
        TakeHow.PDF -> ExportFormat.PDF.mimeType
        TakeHow.WORD -> ExportFormat.DOCX.mimeType
        TakeHow.MARKDOWN -> ExportFormat.MARKDOWN.mimeType
        TakeHow.SRT -> ExportFormat.SRT.mimeType
        TakeHow.VTT -> ExportFormat.VTT.mimeType
        TakeHow.AUDIO -> "audio/*"
        TakeHow.PICTURE -> "image/png"
    }

    // ------------------------------------------------------------ saving

    private var deleted = false

    /** The blocks as stored when this editor last read or wrote them. */
    private var synced: List<NoteBlock> = emptyList()
    /** The editor has block changes of its own not yet saved. Only then does it write the note. */
    private var dirty = false
    /** Counts edits, so a save that finishes after a newer edit leaves the editor dirty. */
    private var editGeneration = 0L

    private fun update(newBlocks: List<NoteBlock>, recordUndo: Boolean = true) {
        if (recordUndo) history.record(_blocks.value)
        dirty = true
        editGeneration++
        _blocks.value = newBlocks
        refreshHistory()
        scheduleSave()
    }

    private fun scheduleSave() {
        _saved.value = false
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DELAY_MS)
            persist()
        }
    }

    private suspend fun persist() {
        if (deleted || !_loaded.value) return
        // Nothing of its own to save: never write (an untouched editor would put back an old copy).
        if (!dirty) { _saved.value = titleJob?.isActive != true; return }
        // A draft with nothing of the person's in it isn't written (PLAN_V2 F0).
        if (!promoteDraftIfNeeded()) { _saved.value = true; return }
        val generation = editGeneration
        val toWrite = withStored(_blocks.value, synced)
        if (toWrite !== _blocks.value) _blocks.value = toWrite
        try {
            notes.saveBlocks(noteId, toWrite)
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            // The note was deleted under the editor (elsewhere, or by an empty-note cleanup): nothing to save into.
            if (notes.getNote(noteId) != null) throw e
            deleted = true
            return
        }
        synced = toWrite.mapIndexed { i, b -> b.copy(noteId = noteId, position = i) }
        if (editGeneration == generation) dirty = false
        _saved.value = titleJob?.isActive != true
        runCatching { sessionSnapshot() }
    }

    /**
     * [ours] ready to write: as it is when the stored note hasn't changed since [base], or merged with
     * what was written meanwhile, so neither the person's edits nor the new blocks are lost.
     */
    private suspend fun withStored(ours: List<NoteBlock>, base: List<NoteBlock>): List<NoteBlock> {
        val stored = notes.getDocument(noteId)?.blocks?.sortedBy { it.position } ?: return ours
        if (NoteMerge.sameList(stored, base)) return ours
        // Compared as shown: saved AI replies are repaired on screen, and repairing never counts as an edit.
        val shownBase = com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.repairBlocks(base)
        val shownStored = com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.repairBlocks(stored)
        val merged = NoteMerge.merge(shownBase, NoteMerge.core(ours), shownStored)
        return BlockEditing.ensureTrailingParagraph(merged, noteId)
    }

    /**
     * For a draft: true (and it becomes a real note) once it has content; false while it's still
     * empty. Always true for a note that isn't a draft.
     */
    private suspend fun promoteDraftIfNeeded(): Boolean {
        val note = _note.value ?: return true
        if (!com.craftflowtechnologies.meetingmind.core.repository.NoteContent.isDraft(note)) return true
        val hasContent = com.craftflowtechnologies.meetingmind.core.repository.NoteContent.hasUserContent(note, _blocks.value) || notes.hasUserContent(noteId)
        if (!hasContent) return false
        notes.keepDraft(noteId)
        // The current note, not the one read before the database calls: its title may have moved on.
        _note.value = _note.value?.let { it.copy(metadata = it.metadata - com.craftflowtechnologies.meetingmind.core.repository.NoteContent.DRAFT - com.craftflowtechnologies.meetingmind.core.repository.NoteContent.DRAFT_TITLE) }
        return true
    }

    /** Writes anything pending right now. */
    suspend fun flush() {
        flushInternal()
    }

    private suspend fun flushInternal() {
        saveJob?.cancel()
        titleJob?.cancel()
        if (deleted || !_loaded.value) return
        if (titleDirty && promoteDraftIfNeeded()) {
            notes.renameNote(noteId, _note.value?.title.orEmpty())
            titleDirty = false
        }
        persist()
    }

    /**
     * Flushes pending title/block edits in [closingScope] so navigating back never loses what
     * the user just typed, even if they tap Back immediately after the last keystroke.
     */
    fun flushAndExit(onComplete: () -> Unit) {
        closingScope.launch {
            withContext(NonCancellable) {
                withTimeoutOrNull(1_500L) {
                    flushInternal()
                }
            }
            withContext(Dispatchers.Main.immediate) {
                onComplete()
            }
        }
    }

    /** Best-effort non-blocking save when the editor pauses or stops. */
    fun flushOnPause() {
        closingScope.launch {
            withContext(NonCancellable) {
                flushInternal()
            }
        }
    }

    // ------------------------------------------------------------ note AI

    private val noteAi = com.craftflowtechnologies.meetingmind.ai.notes.NoteAiRepository(application)

    /** This note's AI runs: the one in flight, or the last result waiting to be used. */
    val aiJobs: StateFlow<List<com.craftflowtechnologies.meetingmind.ai.notes.NoteAiJob>> =
        noteAi.observe(noteId).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun runAi(tool: com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool, question: String? = null) = viewModelScope.launch {
        flush()
        noteAi.run(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTarget.NOTE, noteId, tool, question)
    }

    suspend fun relatedNotes() = notes.relatedNotes(noteId)

    fun cancelAi(jobId: String) = viewModelScope.launch { noteAi.cancel(jobId) }
    fun dismissAi(jobId: String) = viewModelScope.launch { noteAi.dismiss(jobId) }

    private val _polishingNote = MutableStateFlow(false)
    val polishingNote: StateFlow<Boolean> = _polishingNote.asStateFlow()

    /**
     * Polishes the entire note into structured, formatted blocks using [NotePolishEngine].
     * Uses the note's linked recording transcript when available, or the note's own text blocks
     * otherwise. Records an undo snapshot so one tap restores the previous state.
     */
    fun polishWholeNote() {
        if (_polishingNote.value) return
        val currentNote = _note.value ?: return
        _polishingNote.value = true
        _message.value = "Polishing note with AI…"
        viewModelScope.launch {
            try {
                flush()
                val linkedMeetingId = recordings.value.keys.firstOrNull()
                val segments = withContext(Dispatchers.IO) {
                    if (linkedMeetingId != null) {
                        database.transcriptDao().getSegmentsForMeetingDirect(linkedMeetingId).map {
                            com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment(
                                id = it.id, meetingId = it.meetingId, speakerId = it.speakerId,
                                speakerName = it.speakerName, startMs = it.startMs, endMs = it.endMs,
                                text = it.text, confidence = it.confidence, cleanedText = it.cleanedText
                            )
                        }
                    } else {
                        _blocks.value
                            .filter { it.type.isText && it.content.text.isNotBlank() }
                            .mapIndexed { idx, b ->
                                com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment(
                                    id = b.id, meetingId = noteId, startMs = idx * 1000L,
                                    endMs = (idx + 1) * 1000L, text = b.content.text
                                )
                            }
                    }
                }
                if (segments.isEmpty()) {
                    _message.value = "Nothing to polish yet — record or write some notes first."
                    return@launch
                }
                val profile = withContext(Dispatchers.IO) {
                    com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(getApplication())
                        .preferencesFlow.first().processingProfile
                }
                val resolved = withContext(Dispatchers.IO) {
                    val factory = com.craftflowtechnologies.meetingmind.ai.routing.LanguageModelFactory(
                        context = getApplication(),
                        modelStorage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(getApplication()),
                        geminiTransport = com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(getApplication())
                    )
                    factory.resolveWithFallback(profile, com.craftflowtechnologies.meetingmind.core.model.ModelCapability.SYNTHESIS)
                }
                if (resolved == null) {
                    _message.value = "No AI model is available. Add a Gemini key or download an on-device model in Settings."
                    return@launch
                }
                val result = try {
                    val userBlocks = _blocks.value.filter { it.source == BlockSource.USER && it.content.text.isNotBlank() }
                    val marks = linkedMeetingId?.let { mid ->
                        withContext(Dispatchers.IO) { runCatching { com.craftflowtechnologies.meetingmind.core.work.Marks.forMeeting(database, mid) }.getOrDefault(emptyList()) }
                    }.orEmpty()
                    withContext(Dispatchers.Default) {
                        com.craftflowtechnologies.meetingmind.ai.notes.NotePolishEngine(
                            resolved.languageModel, resolved.contextLengthTokens
                        ).polish(noteId, linkedMeetingId ?: noteId, currentNote.workflow, segments, userNotes = userBlocks, marks = marks)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    // The model can throw (a native engine error, out of memory): the note stays as it was.
                    com.craftflowtechnologies.meetingmind.ai.common.AiResult.Failed("Note polish stopped: ${t.message ?: t::class.simpleName}", t)
                } finally {
                    val ranLocal = !resolved.isCloud ||
                        (resolved.languageModel as? com.craftflowtechnologies.meetingmind.ai.routing.ResilientLanguageModel)?.lastRanLocally == true
                    if (ranLocal) com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmEngineManager.release()
                }
                when (result) {
                    is com.craftflowtechnologies.meetingmind.ai.common.AiResult.Success -> {
                        snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, "Polish note")
                        val kept = _blocks.value.filterNot {
                            it.sectionKey == com.craftflowtechnologies.meetingmind.ai.notes.NotePolishEngine.KEY_POLISHED &&
                                !it.isUserEdited && it.source != BlockSource.USER
                        }
                        val insertAt = kept.indexOfLast { it.type == NoteBlockType.RECORDING }.let { if (it < 0) 0 else it + 1 }
                        val merged = kept.toMutableList().apply { addAll(insertAt, result.value) }
                        update(BlockEditing.ensureTrailingParagraph(merged, noteId))
                        _message.value = "Note polished — Undo to restore"
                    }
                    else -> _message.value = "Couldn't polish the note right now. Try again."
                }
            } finally {
                _polishingNote.value = false
            }
        }
    }

    fun applySummary(jobId: String, points: List<com.craftflowtechnologies.meetingmind.ai.notes.CitedItem>) {
        snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, "Summary")
        update(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiApply.withSummary(_blocks.value, noteId, points))
        dismissAi(jobId); _message.value = "Summary added — Undo to remove it"
    }

    fun applyPointsTool(jobId: String, tool: com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool, points: List<com.craftflowtechnologies.meetingmind.ai.notes.CitedItem>) {
        when (tool) {
            com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.EXTRACT_ACTIONS -> applyActions(jobId, points)
            com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.UNRESOLVED_GAPS -> {
                snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, tool.label)
                update(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiApply.withGaps(_blocks.value, noteId, points))
                dismissAi(jobId); _message.value = "Open questions added — Undo to remove"
            }
            com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.FOLLOW_UP_BRIEF -> {
                snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, tool.label)
                update(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiApply.withRecap(_blocks.value, noteId, points))
                dismissAi(jobId); _message.value = "Recap added — Undo to remove"
            }
            else -> applySummary(jobId, points)
        }
    }

    fun applyActions(jobId: String, actions: List<com.craftflowtechnologies.meetingmind.ai.notes.CitedItem>) {
        snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, "Action items")
        update(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiApply.withActions(_blocks.value, noteId, actions))
        dismissAi(jobId); _message.value = "${actions.size} action ${if (actions.size == 1) "item" else "items"} added"
    }

    fun applyOrganized(jobId: String, result: com.craftflowtechnologies.meetingmind.ai.notes.NoteAiOutcome.Sections) {
        val job = aiJobs.value.firstOrNull { it.id == jobId }
        if (job?.tool == com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.STUDY_GUIDE) {
            snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, "Discussion guide")
            update(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiApply.withStudyGuide(_blocks.value, noteId, result))
            dismissAi(jobId); _message.value = "Discussion guide added"
        } else {
            snapshotBefore(com.craftflowtechnologies.meetingmind.core.notes.VersionReason.BEFORE_AI, "Organise")
            update(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiApply.organized(_blocks.value, noteId, result))
            dismissAi(jobId); _message.value = "Organised — Undo puts it back as it was"
        }
    }

    /** Puts the caret in [blockId] at [cursor]. */
    fun focusBlock(blockId: String, cursor: Int) = requestFocus(FocusTarget(blockId, cursor))

    private fun requestFocus(target: FocusTarget) {
        _focus.value = FocusRequest(target, ++focusSerial)
    }

    /**
     * Creates a Learning Course from this recorded lesson / study note, links the note and its
     * LearningSession to the new course notebook, and synthesizes study concepts & flashcards.
     */
    fun createCourseFromNote(
        courseName: String? = null,
        courseCode: String = "",
        domain: com.craftflowtechnologies.meetingmind.core.learning.SubjectDomain? = null,
        onCreated: ((courseId: String) -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            flush()
            val repo = com.craftflowtechnologies.meetingmind.core.repository.LearningRepository(database)
            val course = repo.createCourseFromNotes(
                noteIds = listOf(noteId),
                courseName = courseName,
                courseCode = courseCode,
                domain = domain
            )
            _note.value = notes.getNote(noteId)
            _message.value = "Course '${course.notebook.name}' created"
            if (onCreated != null) {
                withContext(Dispatchers.Main) {
                    onCreated(course.notebook.id)
                }
            }
        }
    }

    override fun onCleared() {
        // The view model's own scope is already cancelled here, so the last save runs on its own.
        if (!deleted && _loaded.value) {
            val blocks = _blocks.value
            val note = _note.value
            val title = note?.title.takeIf { titleDirty }
            val hasEdits = dirty
            val base = synced
            closingScope.launch {
                val draft = note != null && com.craftflowtechnologies.meetingmind.core.repository.NoteContent.isDraft(note)
                if (draft) {
                    val hasContent = com.craftflowtechnologies.meetingmind.core.repository.NoteContent.hasUserContent(note!!, blocks) || notes.hasUserContent(noteId)
                    if (!hasContent) { notes.deleteNote(noteId); return@launch }
                    notes.keepDraft(noteId)
                }
                title?.let { notes.renameNote(noteId, it) }
                // Only the person's own unsaved changes are written, merged with anything stored meanwhile.
                if (hasEdits) {
                    val toWrite = withStored(blocks, base)
                    notes.saveBlocks(noteId, toWrite)
                    // The session's last state joins the history (skipped if nothing changed).
                    if (sessionStarted) runCatching { versions.snapshot(noteId, com.craftflowtechnologies.meetingmind.core.notes.VersionReason.EDIT_SESSION, blocks = toWrite) }
                }
                discardIfEmpty()
            }
        }
        super.onCleared()
    }

    /** A note opened and left without a word in it isn't kept. */
    private suspend fun discardIfEmpty() {
        if (notes.getNote(noteId) != null && !notes.hasUserContent(noteId)) notes.deleteNote(noteId)
    }

    private fun <T> List<T>.replace(index: Int, value: T): List<T> = toMutableList().apply { this[index] = value }

    companion object {
        const val SAVE_DELAY_MS = 350L
        private const val AI_EDIT_SYSTEM =
            "You edit a passage from the user's own notes as instructed. Reply with only the edited " +
                "passage, in Markdown where formatting helps (**bold**, '- ' bullets, '1.' numbers). " +
                "No preamble, no explanation, no quotation marks around it. Keep the user's language."
        const val SESSION_SNAPSHOT_MS = 10 * 60 * 1000L
        /** Saves that outlive the screen. One that fails (the note deleted meanwhile, a full disk) is logged, never a crash. */
        private val closingScope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO +
                kotlinx.coroutines.CoroutineExceptionHandler { _, t -> android.util.Log.w("NoteEditor", "Closing save failed", t) }
        )
    }
}
