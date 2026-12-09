package com.craftflowtechnologies.meetingmind.feature.notes.editor

import com.craftflowtechnologies.meetingmind.feature.work.RecordTypeSheet
import com.craftflowtechnologies.meetingmind.feature.work.WorkStarts
import com.craftflowtechnologies.meetingmind.ui.theme.Danger
import com.craftflowtechnologies.meetingmind.ui.theme.forTheme
import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.testTag
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceSunk
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackController
import com.craftflowtechnologies.meetingmind.core.notes.NoteOpenView
import com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool
import com.craftflowtechnologies.meetingmind.feature.notes.ai.ZuriAction
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.displayName
import com.craftflowtechnologies.meetingmind.core.common.Formatters
import com.craftflowtechnologies.meetingmind.core.export.ExportFormat
import com.craftflowtechnologies.meetingmind.core.model.Attachment
import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.InlineStyle
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkFaint
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    viewModel: NoteEditorViewModel,
    onNavigateBack: () -> Unit,
    onOpenRecording: (meetingId: String, startAtMs: Long?) -> Unit,
    onOpenNote: (noteId: String) -> Unit,
    onRecordHere: (noteId: String) -> Unit,
    /** Opens straight into the photo picker, for "New → Photo or video". */
    startWithMediaPicker: Boolean = false,
    onShareCard: (com.craftflowtechnologies.meetingmind.feature.share.ShareRequest) -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onCreateCircle: () -> Unit = {},
    onOpenStudyStudio: (noteId: String) -> Unit = {},
    onOpenPaywall: (com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger, com.craftflowtechnologies.meetingmind.core.billing.PaywallFeature?) -> Unit = { _, _ -> },
    /** Opens the Study lesson for a Lecture or Research note (docs/mvp/STUDY_AUDIT.md §3.1). */
    onOpenLesson: ((noteId: String) -> Unit)? = null,
    /** Where the note opens, when the caller chose (Notes home's "Open transcript"); null follows the person's choice per type. */
    initialView: com.craftflowtechnologies.meetingmind.core.notes.NoteOpenView? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val snackbar = remember { SnackbarHostState() }

    val note by viewModel.note.collectAsState()

    // Private Faith notes (prayers, reflections) sit behind the optional Faith lock.
    var faithUnlocked by remember { mutableStateOf(com.craftflowtechnologies.meetingmind.feature.faith.FaithLock.isUnlocked()) }
    val lockNeeded = note?.let { it.isPrivate && com.craftflowtechnologies.meetingmind.core.model.Workflows.space(it.workflow) == com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH } == true
    if (lockNeeded && !faithUnlocked) {
        com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = onNavigateBack) { LaunchedEffect(Unit) { faithUnlocked = true } }
        return
    }
    // A journal page opened from anywhere (search, a link, a notification) asks for the journal lock first.
    // While the lock is locked, nothing is drawn until the note is known, so a journal page never flashes.
    val journalHidden by com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLock.hidesJournal.collectAsState()
    val noteGone by viewModel.gone.collectAsState()
    if (journalHidden && note == null && !noteGone) {
        Box(Modifier.fillMaxSize().background(com.craftflowtechnologies.meetingmind.ui.theme.MM.colors.background))
        return
    }
    if (journalHidden && com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.isJournal(note?.workflow)) {
        com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = onNavigateBack) {}
        return
    }
    val blocks by viewModel.blocks.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    val gone by viewModel.gone.collectAsState()
    val focus by viewModel.focus.collectAsState()
    val selection by viewModel.selection.collectAsState()
    val pendingOn by viewModel.pendingOn.collectAsState()
    val pendingOff by viewModel.pendingOff.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val saved by viewModel.saved.collectAsState()
    val attachments by viewModel.attachments.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    val notebooks by viewModel.notebooks.collectAsState()
    val backlinks by viewModel.backlinks.collectAsState()
    val recordings by viewModel.recordings.collectAsState()
    val recordingsLoaded by viewModel.recordingsLoaded.collectAsState()
    // Reporting AI-written blocks (Play's AI-generated content policy): one sheet for the screen.
    val aiReport = com.craftflowtechnologies.meetingmind.core.aireport.rememberAiReportState()
    // Reports [run]: one block, or the whole AI section under a section's flag. Hide hides all of it.
    val reportAi: (List<NoteBlock>) -> Unit = report@{ run ->
        val b = run.firstOrNull() ?: return@report
        val feature = when {
            recordings.values.any { it.youtube != null } -> com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.YOUTUBE_IMPORT
            note?.workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.SERMON -> com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.SERMON
            else -> com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.NOTE_BLOCK
        }
        val text = run.joinToString("\n") { r ->
            when (r.type) {
                NoteBlockType.MARKDOWN -> com.craftflowtechnologies.meetingmind.core.notes.NoteText.plain(listOf(r))
                NoteBlockType.CALLOUT -> listOfNotNull(r.payload[NoteBlock.PAYLOAD_CALLOUT_TITLE]?.takeIf { it.isNotBlank() }, r.content.text).joinToString(": ")
                else -> r.content.text
            }
        }.trim()
        aiReport.open(com.craftflowtechnologies.meetingmind.core.aireport.AiReportSource(feature = feature, text = text, noteId = b.noteId), onHide = { viewModel.setHiddenAfterReport(run.map { it.id }, true) })
    }
    val linkedTitles by viewModel.linkedTitles.collectAsState()
    val message by viewModel.message.collectAsState()
    val aiEdit by viewModel.aiEdit.collectAsState()
    val polishingNote by viewModel.polishingNote.collectAsState()

    // The Unveil (docs/mvp/ZURI_SIGNATURE_MOMENTS.md §3.2): a fresh open of this note plays the planner's moment,
    // the same as the meeting detail. Its facts come from the note's first recording, or from the note itself
    // when it has none; the Faith lock and the loading note plan nothing yet. A return to this entry (sub-screens, rotation, resume) never replays.
    val pendingReady by com.craftflowtechnologies.meetingmind.feature.moments.NoteReadyEvents.pending.collectAsState()
    val pendingReadyIds = remember(pendingReady) { pendingReady.map { it.noteId }.toSet() }
    val momentSubject = com.craftflowtechnologies.meetingmind.feature.moments.selectNoteMomentSubject(
        noteLoaded = note != null && recordingsLoaded,
        locked = lockNeeded && !faithUnlocked,
        recordingIds = recordings.keys,
        noteId = viewModel.noteId,
        pendingIds = pendingReadyIds
    )
    val momentCard = recordings[momentSubject]
    val noteMoment = com.craftflowtechnologies.meetingmind.feature.moments.rememberNoteMoment(
        momentSubject,
        refreshKey = momentCard?.status,
        openReveal = true
    )
    val momentForm = com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings().value.form
    val createController = com.craftflowtechnologies.meetingmind.feature.create.rememberCreateController()

    var showInsert by remember { mutableStateOf(false) }
    var showLink by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var showNotebooks by remember { mutableStateOf(false) }
    var showTemplates by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showShareToCircle by remember { mutableStateOf(false) }
    var noteStayOnDevice by remember(note?.id, note?.notebookId) { mutableStateOf(false) }
    LaunchedEffect(note?.id, note?.notebookId, note?.workflow) {
        noteStayOnDevice = note?.let { n ->
            com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy.mustStayOnDevice(context, noteId = n.id)
        } ?: false
    }
    var showCopyAs by remember { mutableStateOf(false) }
    var showExcerpts by remember { mutableStateOf(false) }
    var recordingPick by remember { mutableStateOf<NoteEditorViewModel.RecordingContent?>(null) }
    var showNoteLinks by remember { mutableStateOf(false) }
    var showScriptureEntry by remember { mutableStateOf(false) }
    var showPrayerUpdate by remember { mutableStateOf(false) }
    val coverPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.setCover(uri) }
    val aiJobs by viewModel.aiJobs.collectAsState()
    val pendingDiffs by viewModel.pendingDiffs.collectAsState()
    val pendingDiffByBlock = remember(pendingDiffs) { pendingDiffs.associateBy { it.blockId } }
    var showAiMenu by remember { mutableStateOf(false) }
    var showDeepSynthesis by remember { mutableStateOf(false) }
    var showAutopilot by remember { mutableStateOf(false) }
    var showReadToMe by remember { mutableStateOf(false) }
    var showAsk by remember { mutableStateOf(false) }
    var aiSheetOpen by remember { mutableStateOf(false) }
    var related by remember { mutableStateOf<List<Pair<com.craftflowtechnologies.meetingmind.core.model.Note, com.craftflowtechnologies.meetingmind.ai.notes.RelatedNote>>?>(null) }
    var showRelated by remember { mutableStateOf(false) }
    var bibleDialog by remember { mutableStateOf<Boolean?>(null) } // null = closed; true = open in search
    var verseSheetFor by remember { mutableStateOf<NoteBlock?>(null) }
    var showDetails by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showVersions by remember { mutableStateOf(false) }
    var blockMenuFor by remember { mutableStateOf<NoteBlock?>(null) }
    var showPeople by remember { mutableStateOf(false) }
    // Observed only where they matter: on notes about people, and while the people sheet is open.
    val wantsPeople = note?.workflow in PEOPLE_WORKFLOWS
    val notePeople by remember(wantsPeople || showPeople) { if (wantsPeople || showPeople) viewModel.notePeople else kotlinx.coroutines.flow.flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val allPeople by remember(showPeople) { if (showPeople) viewModel.people else kotlinx.coroutines.flow.flowOf(emptyList()) }.collectAsState(initial = emptyList())
    var showAssistant by remember { mutableStateOf(false) }
    var taskDraft by remember { mutableStateOf<com.craftflowtechnologies.meetingmind.core.tasks.Task?>(null) }
    // A line planted as a practice in Your garden (Personal): the line's text, then the Plant sheet.
    var plantDraft by remember { mutableStateOf<String?>(null) }
    val usesPersonal = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL in com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity.current.spaces
    var exporting by remember { mutableStateOf(false) }
    var pendingCapture by remember { mutableStateOf<Pair<File, Boolean>?>(null) }

    // A note, three ways in (Notes redesign N2): its recording docked under the title, then
    // Notes · Transcript · Ask. Only a recording with words to show is docked; one still being
    // made keeps its card in the note, where its progress and retry live.
    val playback by PlaybackController.state.collectAsState()
    val dockCard = remember(blocks, recordings) {
        blocks.firstOrNull { it.type == NoteBlockType.RECORDING }
            ?.payload?.get(NoteBlock.PAYLOAD_MEETING_ID)?.let { recordings[it] }
            ?.takeIf { it.status == "READY" || it.status == "COMPLETED" }
    }
    val openViews = remember { com.craftflowtechnologies.meetingmind.core.notes.NoteOpenViewStore.from(context) }
    var chosenView by rememberSaveable { mutableStateOf(initialView) }
    var switchedEarly by rememberSaveable { mutableStateOf(initialView != null) }
    var viewSuggestion by remember { mutableStateOf<NoteOpenView?>(null) }
    val openedAt = remember { android.os.SystemClock.elapsedRealtime() }
    LaunchedEffect(dockCard != null, note?.workflow) {
        val type = note?.workflow ?: return@LaunchedEffect
        if (dockCard == null) return@LaunchedEffect
        if (chosenView == null) chosenView = openViews.preferred(type)
        viewSuggestion = openViews.suggestion(type)
        // Staying where the note opened, past the first moments, ends any streak toward a new default.
        kotlinx.coroutines.delay(OPEN_VIEW_SETTLE_MS)
        if (!switchedEarly) openViews.recordStayed(type)
    }
    val currentView = if (dockCard == null) NoteOpenView.NOTES else chosenView ?: NoteOpenView.NOTES
    val selectView: (NoteOpenView) -> Unit = { next ->
        val type = note?.workflow
        if (type != null && next != currentView && !switchedEarly &&
            android.os.SystemClock.elapsedRealtime() - openedAt < OPEN_VIEW_SETTLE_MS
        ) {
            switchedEarly = true
            openViews.recordSwitch(type, next)
        }
        chosenView = next
    }
    var transcript by remember(dockCard?.meetingId) {
        mutableStateOf<Pair<List<com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment>, List<com.craftflowtechnologies.meetingmind.core.model.Speaker>>?>(null)
    }
    val transcriptView = remember { TranscriptViewState() }
    var transcriptCopied by remember { mutableStateOf(false) }
    suspend fun loadTranscript(card: RecordingCard) = transcript ?: viewModel.transcriptWithSpeakers(card.meetingId).also {
        transcript = it
        PlaybackController.setSegments(card.meetingId, it.first)
    }
    LaunchedEffect(dockCard?.meetingId, currentView) {
        val card = dockCard ?: return@LaunchedEffect
        if (currentView == NoteOpenView.TRANSCRIPT || playback.isFor(card)) loadTranscript(card)
    }
    // One tap, the words as said; the options only when the person chose them.
    val copyTranscript: (com.craftflowtechnologies.meetingmind.core.notes.TranscriptCopyOptions) -> Unit = { options ->
        dockCard?.let { card ->
            scope.launch {
                val (segments, speakers) = loadTranscript(card)
                val text = com.craftflowtechnologies.meetingmind.core.notes.TranscriptText.format(segments, speakers, options)
                if (text.isBlank()) { snackbar.showSnackbar("There's no transcript to copy yet"); return@launch }
                val clip = android.content.ClipData.newPlainText(card.title.ifBlank { "Transcript" }, text)
                // A private note's words stay out of clipboard previews.
                if (note?.isPrivate == true && android.os.Build.VERSION.SDK_INT >= 24) {
                    clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                }
                context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(clip)
                transcriptCopied = true
                snackbar.showSnackbar("Transcript copied · ${com.craftflowtechnologies.meetingmind.core.notes.TranscriptText.wordCount(text)} words")
                transcriptCopied = false
            }
        }
    }
    val playDock: () -> Unit = {
        dockCard?.let { card ->
            val video = card.youtube
            val path = card.audioPath
            when {
                video != null -> if (!com.craftflowtechnologies.meetingmind.core.youtube.YouTubeSource.open(context, video, null)) onOpenRecording(card.meetingId, null)
                playback.isActiveFor(card) -> PlaybackController.togglePlayPause()
                path != null -> PlaybackController.play(context, card.meetingId, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.mediaTitle(card.title, note?.workflow?.name), File(path))
                else -> onOpenRecording(card.meetingId, null)
            }
        }
    }
    // A line of the transcript plays from where it was said, right here in the note.
    val playDockAt: (Long) -> Unit = { ms ->
        dockCard?.let { card ->
            val video = card.youtube
            val path = card.audioPath
            when {
                video != null -> if (!com.craftflowtechnologies.meetingmind.core.youtube.YouTubeSource.open(context, video, ms)) onOpenRecording(card.meetingId, ms)
                path != null -> PlaybackController.playAt(context, card.meetingId, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.mediaTitle(card.title, note?.workflow?.name), File(path), ms)
                else -> onOpenRecording(card.meetingId, ms)
            }
        }
    }
    // A picture of the note to share (also Zuri's "A verse card").
    val sharePicture: () -> Unit = {
        note?.let { n ->
            val body = n.plainText.lineSequence().map { it.trim() }
                .filter { it.isNotEmpty() && it != n.title.trim() && it !in com.craftflowtechnologies.meetingmind.core.model.Workflows.template(n.workflow).sections.map { s -> s.title } }
                .joinToString(" ").take(300).ifBlank { n.title }
            val eyebrow = when (n.workflow) {
                com.craftflowtechnologies.meetingmind.core.model.RecordingType.TESTIMONY -> "TESTIMONY"
                com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER_REQUEST -> "PRAYER REQUEST"
                com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER -> "PRAYER"
                com.craftflowtechnologies.meetingmind.core.model.RecordingType.SERMON -> "SERMON NOTE"
                else -> n.workflow.displayName
            }
            val theme = when (n.workflow) {
                com.craftflowtechnologies.meetingmind.core.model.RecordingType.TESTIMONY -> "praise report, celebration and answered prayer: ${n.title.ifBlank { body.take(120) }}"
                com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER_REQUEST -> "prayer request, hope, faith and trust: ${n.title.ifBlank { body.take(120) }}"
                com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER -> "prayer, quiet reflection and peace: ${n.title.ifBlank { body.take(120) }}"
                com.craftflowtechnologies.meetingmind.core.model.RecordingType.SERMON -> "sermon, reverence, scripture and worship: ${n.title.ifBlank { body.take(120) }}"
                else -> n.title.ifBlank { body.take(120) }
            }
            onShareCard(com.craftflowtechnologies.meetingmind.feature.share.ShareRequest(
                com.craftflowtechnologies.meetingmind.core.share.ShareCardContent(eyebrow, body, n.title.takeIf { it.isNotBlank() && it != body }, null, quoted = false),
                theme = theme
            ))
        }
    }
    val companionSettings = com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings().value
    val companionName = companionSettings.displayName(companionSettings.form ?: com.craftflowtechnologies.meetingmind.core.companion.CompanionForm.ZURI)

    LaunchedEffect(gone) { if (gone) onNavigateBack() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() } }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushOnPause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val back = { viewModel.flushAndExit(onNavigateBack) }
    BackHandler { back() }

    // ---- launchers
    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris -> viewModel.insertMedia(uris) }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris -> viewModel.insertMedia(uris) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        pendingCapture?.let { (file, video) -> if (ok) viewModel.adoptCapture(file, video) else file.delete() }
        pendingCapture = null
    }
    val captureVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { ok ->
        pendingCapture?.let { (file, video) -> if (ok) viewModel.adoptCapture(file, video) else file.delete() }
        pendingCapture = null
    }
    // The file picker is asked for this format's own type, so the name keeps its extension.
    val createDocument = rememberLauncherForActivityResult(object : androidx.activity.result.contract.ActivityResultContract<Pair<String, String>, Uri?>() {
        override fun createIntent(context: android.content.Context, input: Pair<String, String>) =
            android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE)
                .setType(input.second).putExtra(android.content.Intent.EXTRA_TITLE, input.first)
        override fun parseResult(resultCode: Int, intent: android.content.Intent?): Uri? = intent?.data.takeIf { resultCode == android.app.Activity.RESULT_OK }
    }) { uri: Uri? ->
        val request = viewModel.pendingExport
        viewModel.pendingExport = null
        showExport = false
        if (uri != null && request != null) viewModel.saveExportTo(uri, request.first, request.second)
    }

    LaunchedEffect(loaded) {
        if (loaded && startWithMediaPicker) pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }

    fun openAttachment(a: Attachment) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(viewModel.shareableUri(File(a.path)), a.mimeType)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
        }.onFailure { Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show() }
    }

    fun onInsert(action: InsertAction) {
        showInsert = false
        when (action) {
            InsertAction.TEXT -> viewModel.insertText(NoteBlockType.PARAGRAPH)
            InsertAction.HEADING -> viewModel.insertText(NoteBlockType.HEADING_2)
            InsertAction.BULLETS -> viewModel.insertText(NoteBlockType.BULLET)
            InsertAction.NUMBERS -> viewModel.insertText(NoteBlockType.NUMBERED)
            InsertAction.CHECKLIST -> viewModel.insertText(NoteBlockType.CHECKLIST)
            InsertAction.QUOTE -> viewModel.insertText(NoteBlockType.QUOTE)
            InsertAction.DIVIDER -> viewModel.insertDivider()
            InsertAction.MARKDOWN -> viewModel.insertMarkdown()
            InsertAction.PHOTO -> pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            InsertAction.CAMERA -> viewModel.captureTarget(video = false).let { (file, uri) -> pendingCapture = file to false; takePicture.launch(uri) }
            InsertAction.VIDEO -> viewModel.captureTarget(video = true).let { (file, uri) -> pendingCapture = file to true; captureVideo.launch(uri) }
            InsertAction.AUDIO -> pickAudio.launch("audio/*")
            InsertAction.RECORD -> scope.launch { viewModel.flush(); onRecordHere(viewModel.noteId) }
            InsertAction.EXCERPT -> showExcerpts = true
            InsertAction.SUMMARY, InsertAction.TRANSCRIPT -> {
                val what = if (action == InsertAction.SUMMARY) NoteEditorViewModel.RecordingContent.SUMMARY else NoteEditorViewModel.RecordingContent.TRANSCRIPT
                recordings.values.singleOrNull()?.let { viewModel.insertFromRecording(it.meetingId, what) } ?: run { recordingPick = what }
            }
            InsertAction.NOTE_LINK -> showNoteLinks = true
            InsertAction.SCRIPTURE -> showScriptureEntry = true
            InsertAction.MATH -> viewModel.insertMath()
            InsertAction.CALLOUT -> viewModel.insertCallout()
            InsertAction.DIAGRAM -> viewModel.insertDiagram()
        }
    }

    val listState = rememberLazyListState()
    // Bring a block into view when something asks for it (a citation, a new block) and it's off screen.
    LaunchedEffect(focus?.serial) {
        val target = focus?.target?.blockId ?: return@LaunchedEffect
        if (currentView != NoteOpenView.NOTES) { chosenView = NoteOpenView.NOTES; kotlinx.coroutines.yield() }
        if (listState.layoutInfo.visibleItemsInfo.any { it.key == target }) return@LaunchedEffect
        val index = blocks.indexOfFirst { it.id == target }.takeIf { it >= 0 } ?: return@LaunchedEffect
        val leading = 2 + (if (aiJobs.isNotEmpty() && !aiSheetOpen) 1 else 0) +
            (if (note?.workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER_REQUEST) 1 else 0) +
            (if (dockCard != null) 2 + (if (viewSuggestion != null) 1 else 0) else 0)
        runCatching { listState.animateScrollToItem(leading + index) }
    }
    val drag = remember { BlockDragState() }
    val titleFocus = remember { FocusRequester() }
    var titleFocused by remember { mutableStateOf(false) }
    // A brand-new, empty note opens with the caret in the title.
    // Take it with you (Notes redesign N6): one sheet for copying, documents, subtitles, audio and a picture.
    var takeIt by remember { mutableStateOf<TakeWhat?>(null) }
    val saveTakeIt = rememberLauncherForActivityResult(object : androidx.activity.result.contract.ActivityResultContract<Pair<String, String>, Uri?>() {
        override fun createIntent(context: android.content.Context, input: Pair<String, String>) =
            android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE)
                .setType(input.second).putExtra(android.content.Intent.EXTRA_TITLE, input.first)
        override fun parseResult(resultCode: Int, intent: android.content.Intent?): Uri? = intent?.data.takeIf { resultCode == android.app.Activity.RESULT_OK }
    }) { uri: Uri? ->
        val file = viewModel.pendingTakeFile
        viewModel.pendingTakeFile = null
        takeIt = null
        if (uri != null && file != null) viewModel.saveFileTo(uri, file)
    }

    LaunchedEffect(loaded) {
        if (loaded && note?.title.isNullOrBlank() && blocks.all { it.type == NoteBlockType.PARAGRAPH && it.content.isEmpty } && !startWithMediaPicker) {
            // A note opened to write in ("Write a note", a draft) starts with the cursor in its body.
            val writing = note?.metadata?.containsKey(com.craftflowtechnologies.meetingmind.core.repository.NoteContent.DRAFT) == true
            if (writing) blocks.firstOrNull()?.let { viewModel.focusBlock(it.id, 0) }
            else runCatching { titleFocus.requestFocus() }
        }
    }

    val serif = note?.workflow?.let { com.craftflowtechnologies.meetingmind.core.model.Workflows.usesSerif(it) } == true
    val words = remember(blocks) { BlockEditing.wordCount(blocks) }
    val textFocused = selection != null
    val activeStyles = remember(selection, pendingOn, pendingOff, blocks) {
        InlineStyle.entries.filter { viewModel.isActive(it) }.toSet()
    }

    Box(Modifier.fillMaxSize()) {
    com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.NoteUnveil(
        plan = noteMoment.plan,
        form = momentForm,
        announcement = com.craftflowtechnologies.meetingmind.feature.moments.noteReadyAnnouncement(note?.title.orEmpty()),
        // The stage draws Dawn's glow behind the header, so the screen's colour lives here.
        modifier = Modifier.fillMaxSize().background(SurfaceBase),
        key = "unveil:${viewModel.noteId}",
        titleWords = note?.title.orEmpty().split(' ').count { it.isNotBlank() }.coerceAtLeast(1)
    ) {
    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.onPreviewKeyEvent { ev ->
            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val mod = ev.isCtrlPressed || ev.isMetaPressed
            when {
                mod && ev.key == Key.Z && ev.isShiftPressed && canRedo -> { viewModel.redo(); true }
                mod && ev.key == Key.Z && !ev.isShiftPressed && canUndo -> { viewModel.undo(); true }
                mod && ev.key == Key.Y && canRedo -> { viewModel.redo(); true }
                ev.key == Key.Escape -> { focusManager.clearFocus(); keyboard?.hide(); true }
                else -> false
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Ink) }
                Text(
                    if (saved) "Saved" else "Saving…",
                    fontSize = 12.sp, color = InkMuted,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
                )
                if (textFocused || titleFocused) {
                    IconButton(onClick = viewModel::undo, enabled = canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) Ink else InkFaint) }
                    IconButton(onClick = viewModel::redo, enabled = canRedo) { Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) Ink else InkFaint) }
                } else {
                    IconButton(onClick = { viewModel.setPinned(!(note?.pinned ?: false)) }) {
                        Icon(if (note?.pinned == true) Icons.Filled.PushPin else Icons.Outlined.PushPin, contentDescription = if (note?.pinned == true) "Unpin" else "Pin", tint = if (note?.pinned == true) Accent else Ink)
                    }
                    IconButton(onClick = { takeIt = if (currentView == NoteOpenView.TRANSCRIPT) TakeWhat.TRANSCRIPT else TakeWhat.NOTE }) { Icon(Icons.Filled.IosShare, contentDescription = "Take it with you", tint = Ink) }
                }
                Box {
                    IconButton(onClick = { showMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Note options", tint = Ink) }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, containerColor = SurfaceBase) {
                        DropdownMenuItem(text = { Text("Cover image") }, leadingIcon = { Icon(Icons.Filled.Image, null) }, onClick = {
                            showMenu = false
                            coverPicker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                        DropdownMenuItem(text = { Text("Assistant") }, leadingIcon = { Icon(com.craftflowtechnologies.meetingmind.ui.icons.AiMark, null, tint = Accent) }, onClick = { showMenu = false; showAssistant = true })
                        DropdownMenuItem(text = { Text(companionName) }, leadingIcon = { Icon(com.craftflowtechnologies.meetingmind.ui.icons.AiMark, null, tint = Accent) }, onClick = { showMenu = false; showAiMenu = true })
                        if (note?.plainText?.isNotBlank() == true && com.craftflowtechnologies.meetingmind.ai.voice.read.ReadToMeFlags.enabled(androidx.compose.ui.platform.LocalContext.current)) {
                            DropdownMenuItem(text = { Text("Read to me") }, leadingIcon = { Icon(androidx.compose.material.icons.Icons.Filled.GraphicEq, null) }, onClick = { showMenu = false; showReadToMe = true })
                        }
                        DropdownMenuItem(text = { Text("Share as a picture") }, leadingIcon = { Icon(Icons.Filled.Image, null) }, onClick = {
                            showMenu = false
                            sharePicture()
                        })
                        DropdownMenuItem(text = { Text("Tidy into fewer blocks") }, leadingIcon = { Icon(Icons.Filled.ViewAgenda, null) }, onClick = { showMenu = false; viewModel.combineTextIntoMarkdown() })
                        DropdownMenuItem(text = { Text("Copy as…") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) }, onClick = { showMenu = false; showCopyAs = true })
                        DropdownMenuItem(text = { Text("Take it with you") }, leadingIcon = { Icon(Icons.Filled.IosShare, null) }, onClick = { showMenu = false; takeIt = TakeWhat.NOTE })
                        val canShareToFaithCircle = note?.let { n ->
                            !n.isPrivate && !noteStayOnDevice &&
                                com.craftflowtechnologies.meetingmind.core.model.Workflows.space(n.workflow) != com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK
                        } == true
                        if (canShareToFaithCircle) {
                            DropdownMenuItem(
                                text = { Text("Share to Circle") },
                                leadingIcon = { Icon(Icons.Rounded.Groups, null, tint = Accent) },
                                onClick = {
                                    showMenu = false
                                    if (note?.plainText.isNullOrBlank()) {
                                        scope.launch { snackbar.showSnackbar("Add some reflection text before sharing to a Circle.") }
                                    } else {
                                        showShareToCircle = true
                                    }
                                }
                            )
                        }
                        DropdownMenuItem(text = { Text("Move to notebook") }, leadingIcon = { Icon(Icons.Filled.Folder, null) }, onClick = { showMenu = false; showNotebooks = true })
                        if (note?.workflow != com.craftflowtechnologies.meetingmind.core.model.RecordingType.JOURNAL) {
                            val editorContext = androidx.compose.ui.platform.LocalContext.current
                            DropdownMenuItem(
                                text = { Text("Reflect in Personal Journal") },
                                leadingIcon = { Icon(Icons.Filled.EditNote, null, tint = Accent) },
                                onClick = {
                                    showMenu = false
                                    val srcId = note?.id ?: return@DropdownMenuItem
                                    scope.launch {
                                        val created = com.craftflowtechnologies.meetingmind.core.personal.PersonalRepository(editorContext)
                                            .createPrivateReflectionForNote(srcId)
                                        if (created != null) onOpenNote(created.id)
                                    }
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Create course from note") },
                            leadingIcon = { Icon(Icons.Rounded.School, null, tint = Accent) },
                            onClick = {
                                showMenu = false
                                viewModel.createCourseFromNote()
                            }
                        )
                        DropdownMenuItem(text = { Text("Tags") }, leadingIcon = { Icon(Icons.Outlined.Tag, null) }, onClick = { showMenu = false; showTags = true })
                        DropdownMenuItem(
                            text = { Text(if (note?.isPrivate == true) "Make not private" else "Make private") },
                            leadingIcon = { Icon(if (note?.isPrivate == true) Icons.Filled.LockOpen else Icons.Filled.Lock, null) },
                            onClick = { showMenu = false; viewModel.setPrivate(note?.isPrivate != true) }
                        )
                        DropdownMenuItem(text = { Text("Version history") }, leadingIcon = { Icon(Icons.Filled.History, null) }, onClick = { showMenu = false; showVersions = true })
                        HorizontalDivider(color = Line)
                        DropdownMenuItem(text = { Text("Archive") }, leadingIcon = { Icon(Icons.Filled.Archive, null) }, onClick = { showMenu = false; viewModel.archive(onNavigateBack) })
                        DropdownMenuItem(text = { Text("Delete", color = Danger) }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Danger) }, onClick = { showMenu = false; confirmDelete = true })
                    }
                }
            }
        },
        bottomBar = {
            // The gesture bar's space is kept whenever the keyboard isn't up — including when a field still has focus but the keyboard was dismissed.
            val keyboardUp = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
            Box(Modifier.imePadding().then(if (!keyboardUp) Modifier.navigationBarsPadding() else Modifier)) {
                if (textFocused) {
                    FormattingToolbar(
                        isActive = { style -> style in activeStyles },
                        blockType = selection?.let { s -> blocks.firstOrNull { it.id == s.blockId }?.type },
                        canUndo = canUndo,
                        canRedo = canRedo,
                        onInsert = { showInsert = true },
                        onAiEdit = { viewModel.startAiEdit() },
                        onInline = viewModel::toggleInline,
                        onLink = { showLink = true },
                        onBlockType = viewModel::toggleBlockType,
                        onIndent = viewModel::indent,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onDone = { focusManager.clearFocus(); keyboard?.hide() }
                    )
                } else if (!titleFocused) {
                    IdleEditorBar(words = words, onInsert = { showInsert = true })
                }
            }
        }
    ) { padding ->
        if (!loaded) {
            NoteEditorSkeleton(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        val currentNote = note ?: return@Scaffold
        // Folded headings hide their sections; positions still refer to the whole note.
        val visibleRaw = remember(blocks) { BlockEditing.visibleBlocks(blocks) }
        var lessonFilter by rememberSaveable { mutableStateOf(LessonViewFilter.ALL) }
        val showLessonFilter = remember(currentNote.workflow, blocks) {
            shouldShowLessonFilterBar(currentNote.workflow, null, blocks)
        }
        val visible = remember(visibleRaw, lessonFilter, showLessonFilter, dockCard?.meetingId) {
            val shown = if (showLessonFilter) lessonFilter.apply(visibleRaw) else visibleRaw
            // The docked recording sits under the title; its card isn't repeated in the body.
            val docked = dockCard?.meetingId
            if (docked == null) shown
            else shown.filterNot { it.type == NoteBlockType.RECORDING && it.payload[NoteBlock.PAYLOAD_MEETING_ID] == docked }
        }
        val indexOf = remember(blocks) { blocks.withIndex().associate { (i, b) -> b.id to i } }
        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 14.dp, end = 20.dp, bottom = 120.dp)
        ) {
            // The lecture's view switch, at the top of its note: Notes is selected, Study opens the lesson.
            if (onOpenLesson != null && com.craftflowtechnologies.meetingmind.feature.learn.LessonEntry.shows(
                    currentNote.workflow,
                    notebooks.firstOrNull { it.id == currentNote.notebookId }?.space
                )
            ) item(key = "lesson_tabs") {
                com.craftflowtechnologies.meetingmind.feature.learn.ui.common.LectureTabs(
                    selected = com.craftflowtechnologies.meetingmind.feature.learn.ui.common.LectureTab.NOTES,
                    onSelect = { tab ->
                        if (tab == com.craftflowtechnologies.meetingmind.feature.learn.ui.common.LectureTab.STUDY) onOpenLesson(currentNote.id)
                    },
                    showPractice = false,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)
                )
            }
            if (showLessonFilter) {
                item(key = "lesson_filter") {
                    LessonNoteFilterBar(
                        selected = lessonFilter,
                        onSelect = { lessonFilter = it },
                        enrichedCount = blocks.count { it.source == BlockSource.ENRICHED }
                    )
                }
            }
            val coverPath = currentNote.metadata[com.craftflowtechnologies.meetingmind.core.repository.NoteRepository.COVER_KEY]?.let { attachments[it]?.path }
            if (coverPath != null && java.io.File(coverPath).exists()) item(key = "cover") {
                Box(Modifier.padding(start = 8.dp, bottom = 12.dp).fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp))) {
                    coil.compose.AsyncImage(
                        model = java.io.File(coverPath), contentDescription = "Cover",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()
                    )
                    Row(Modifier.align(Alignment.BottomEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(onClick = { coverPicker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.55f)) {
                            Text("Change cover", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                        Surface(onClick = { viewModel.removeCover() }, shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.55f)) {
                            Text("Remove", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                }
            }
            item(key = "title") {
                Column(
                    Modifier
                        .momentLayer(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.StageTarget.HEADER)
                        .padding(start = 22.dp, top = 6.dp)
                ) {
                    // The field owns what's being typed. The keyboard's word-in-progress is never
                    // reset by the saved (trimmed) title coming back from the database; an outside
                    // change (a restored version, a recording's name) shows when not typing.
                    var titleValue by remember(currentNote.id) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(currentNote.title, androidx.compose.ui.text.TextRange(currentNote.title.length))) }
                    if (!titleFocused && titleValue.text.trim() != currentNote.title.trim()) {
                        titleValue = androidx.compose.ui.text.input.TextFieldValue(currentNote.title, androidx.compose.ui.text.TextRange(currentNote.title.length))
                    }
                    Box {
                        if (titleValue.text.isEmpty()) Text("Title", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = InkFaint, letterSpacing = (-0.6).sp)
                        BasicTextField(
                            value = titleValue,
                            onValueChange = { next ->
                                val clean = if ('\n' in next.text) next.copy(text = next.text.replace("\n", "")) else next
                                val changed = clean.text != titleValue.text
                                titleValue = clean
                                if (changed) viewModel.setTitle(clean.text)
                            },
                            textStyle = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = Ink, letterSpacing = (-0.6).sp),
                            cursorBrush = SolidColor(Accent),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = {
                                blocks.firstOrNull { it.type.isText }?.let { viewModel.onSelectionChanged(it.id, 0, 0) }
                                focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                            }),
                            modifier = Modifier.fillMaxWidth().focusRequester(titleFocus).onFocusChanged { titleFocused = it.isFocused }
                        )
                    }
                }
            }
            item(key = "meta") {
                NoteMeta(
                    notebookName = notebooks.firstOrNull { it.id == currentNote.notebookId }?.name ?: "No notebook",
                    date = Formatters.formatDateRelative(currentNote.eventDate ?: currentNote.createdAt),
                    workflowLabel = currentNote.workflow.displayName.takeIf { currentNote.workflow.name != "GENERAL" },
                    isPrivate = currentNote.isPrivate,
                    tags = tags.map { it.name },
                    onNotebook = { showNotebooks = true },
                    onTags = { showTags = true },
                    details = if (currentNote.workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.SERMON) {
                        listOfNotNull(currentNote.metadata["speaker"], currentNote.metadata["church"]).ifEmpty { listOf("Add speaker & church") }
                    } else listOfNotNull(
                        // A note made from a calendar event: who was invited, and where.
                        currentNote.metadata["participants"]?.let { p -> "With " + p.split(", ").let { if (it.size <= 3) it.joinToString(", ") else it.take(2).joinToString(", ") + " +${it.size - 2}" } },
                        currentNote.metadata["location"]
                    ),
                    onDetails = { if (currentNote.workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.SERMON) showDetails = true },
                    // Offered on a written note with nothing in it yet; a template only ever fills a blank note.
                    onUseTemplate = if (blocks.all { it.type.isText && it.content.isEmpty } && currentNote.workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL) ({ showTemplates = true }) else null
                )
            }
            dockCard?.let { card ->
                item(key = "dock") {
                    NoteRecordingDock(
                        card = card,
                        playback = playback,
                        copied = transcriptCopied,
                        onPlayPause = playDock,
                        onOpenRecording = { onOpenRecording(card.meetingId, if (playback.isFor(card)) playback.positionMs else null) },
                        onTranscript = { selectView(NoteOpenView.TRANSCRIPT) },
                        onCopyTranscript = { copyTranscript(com.craftflowtechnologies.meetingmind.core.notes.TranscriptCopyOptions()) },
                        modifier = Modifier.padding(start = 8.dp, top = 14.dp)
                    )
                }
                item(key = "view_tabs") {
                    NoteViewTabs(currentView, selectView, Modifier.padding(start = 8.dp, top = 12.dp))
                }
                viewSuggestion?.let { suggested ->
                    item(key = "view_suggestion") {
                        OpenViewSuggestion(
                            typeLabel = currentNote.workflow.displayName,
                            view = suggested,
                            onAccept = { openViews.setPreferred(currentNote.workflow, suggested); chosenView = suggested; viewSuggestion = null },
                            onDecline = { openViews.decline(currentNote.workflow); viewSuggestion = null },
                            modifier = Modifier.padding(start = 8.dp, top = 12.dp)
                        )
                    }
                }
            }
            val currentNotebook = notebooks.firstOrNull { it.id == currentNote.notebookId }
            // The one lesson entry: Lecture and Research notes, and notes in a Learning notebook.
            if (onOpenLesson != null && com.craftflowtechnologies.meetingmind.feature.learn.LessonEntry.shows(currentNote.workflow, currentNotebook?.space)) item(key = "lesson") {
                com.craftflowtechnologies.meetingmind.feature.learn.LessonEntryBanner(
                    onOpenLesson = { onOpenLesson(currentNote.id) },
                    modifier = Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)
                )
            }
            // A work meeting made from a calendar event: prepare for it from what's on record.
            if (currentNote.metadata[com.craftflowtechnologies.meetingmind.core.repository.NoteRepository.CALENDAR_EVENT_KEY] != null &&
                com.craftflowtechnologies.meetingmind.core.model.Workflows.space(currentNote.workflow) == com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK
            ) item(key = "prepare") {
                com.craftflowtechnologies.meetingmind.feature.work.NotePrepareRow(currentNote.title, currentNote.metadata, onOpenRecording)
            }
            item(key = "polish-banner") {
                AnimatedVisibility(
                    visible = polishingNote,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Accent.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp).testTag("note_polish_banner")
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = Accent, strokeWidth = 2.dp)
                            Text("Polishing note with AI…", fontSize = 14.sp, color = Ink, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
            aiJobs.firstOrNull()?.let { job ->
                item(key = "ai-banner") {
                    AnimatedVisibility(
                        visible = !aiSheetOpen,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val working = job.status == com.craftflowtechnologies.meetingmind.ai.notes.NoteAiStatus.QUEUED || job.status == com.craftflowtechnologies.meetingmind.ai.notes.NoteAiStatus.RUNNING
                        Surface(
                            onClick = { aiSheetOpen = true }, shape = RoundedCornerShape(14.dp), color = Accent.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp).testTag("note_ai_banner")
                        ) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(com.craftflowtechnologies.meetingmind.ui.icons.AiMark, contentDescription = null, tint = Accent, modifier = Modifier.size(17.dp))
                                Text(
                                    when {
                                        working -> "${job.tool.label}: working…"
                                        job.status == com.craftflowtechnologies.meetingmind.ai.notes.NoteAiStatus.SUCCEEDED -> "${job.tool.label}: ready to view"
                                        else -> "${job.tool.label} didn't finish"
                                    },
                                    fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f).padding(start = 10.dp)
                                )
                                Text("View", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Accent)
                            }
                        }
                    }
                }
            }
            if (currentNote.workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER_REQUEST) {
                item(key = "prayer") {
                    PrayerRequestBanner(
                        note = currentNote,
                        testimony = backlinks.firstOrNull { it.workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.TESTIMONY },
                        onAddUpdate = { showPrayerUpdate = true },
                        onMarkAnswered = { viewModel.markAnswered(onOpenNote) },
                        onReopen = { viewModel.reopenRequest() },
                        onTestimony = { existing -> if (existing != null) onOpenNote(existing) else viewModel.startTestimony(onOpenNote) }
                    )
                }
            }
            if (pendingDiffs.isNotEmpty()) {
                item(key = "pending_diffs_bar") {
                    PendingDiffsBanner(
                        count = pendingDiffs.size,
                        onAcceptAll = viewModel::acceptAllDiffs,
                        onDiscardAll = viewModel::rejectAllDiffs
                    )
                }
            }
            // A note that arrived as dozens of one-line blocks (older pastes) is offered one tap to fix.
            val looseText = blocks.count { it.source == com.craftflowtechnologies.meetingmind.core.model.BlockSource.USER && it.type.isText && it.content.text.isNotBlank() }
            if (looseText >= TIDY_SUGGEST_AT) {
                item(key = "tidy") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)
                            .clip(RoundedCornerShape(14.dp)).background(com.craftflowtechnologies.meetingmind.ui.theme.AccentWash).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("This note is split into $looseText separate lines.", fontSize = 13.5.sp, color = Ink, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.combineTextIntoMarkdown() }) { Text("Make it one block", color = Accent, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
            if (currentView == NoteOpenView.TRANSCRIPT) noteTranscriptItems(
                segments = transcript?.first,
                speakers = transcript?.second.orEmpty(),
                state = transcriptView,
                currentSegmentId = playback.currentSegmentId.takeIf { dockCard?.let(playback::isFor) == true },
                copied = transcriptCopied,
                onCopyAll = { copyTranscript(transcriptView.options) },
                onPlayAt = playDockAt
            ) else if (currentView == NoteOpenView.ASK) noteAskItems(
                companionName = companionName,
                hint = "Ask about this recording",
                suggestions = askSuggestions(com.craftflowtechnologies.meetingmind.core.model.Workflows.space(currentNote.workflow)),
                onAsk = { q -> viewModel.runAi(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.ASK, q); aiSheetOpen = true }
            ) else {
            itemsIndexed(visible, key = { _, b -> b.id }) { _, block ->
                val index = indexOf[block.id] ?: 0
                val dragging = drag.draggingId == block.id
                Row(
                    Modifier
                        .momentLayer(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.StageTarget.BODY, index.coerceAtMost(4))
                        .fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragging) drag.offset else 0f
                            shadowElevation = if (dragging) 12f else 0f
                        }
                        .background(if (dragging) com.craftflowtechnologies.meetingmind.ui.theme.SurfaceRaised else Color.Transparent, RoundedCornerShape(8.dp))
                        .then(if (dragging) Modifier else Modifier.animateItem()),
                    verticalAlignment = Alignment.Top
                ) {
                    // A note reads as a page: only the line you're in (and pictures, cards) shows its handle.
                    val showHandle = dragging || selection?.blockId == block.id || !(block.type.isText || block.type == NoteBlockType.MARKDOWN)
                    BlockHandle(
                        Modifier
                            .alpha(if (showHandle) 1f else 0f)
                            .padding(top = if (block.type.isText) blockTopPadding(block.type) + if (block.type.name.startsWith("HEADING")) 4.dp else 1.dp else 10.dp)
                            .clickable { blockMenuFor = block }
                            .pointerInput(block.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { viewModel.beginMove(); drag.start(block.id) },
                                    onDragEnd = { drag.stop() },
                                    onDragCancel = { drag.stop() },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        drag.dragBy(amount.y, listState, blocks) { from, to -> viewModel.move(from, to) }
                                    }
                                )
                            }
                    )
                    Column(Modifier.weight(1f)) {
                        EnrichedFoldableContainer(
                            block = block,
                            onToggleUnpacked = { viewModel.toggleFold(it, NoteBlock.PAYLOAD_UNPACKED) }
                        ) {
                            BlockContent(
                                block = block,
                                index = index,
                                blocks = blocks,
                                serif = serif,
                                focusRequest = focus,
                                attachments = attachments,
                                recordings = recordings,
                                linkedTitle = block.payload[NoteBlock.PAYLOAD_NOTE_ID]?.let { linkedTitles[it] ?: block.payload["title"] },
                                viewModel = viewModel,
                                isOnlyBlock = blocks.size == 1,
                                onOpenAttachment = ::openAttachment,
                                onOpenRecording = onOpenRecording,
                                onOpenNote = onOpenNote,
                                onPlay = { card -> card.audioPath?.let { PlaybackController.play(context, card.meetingId, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.mediaTitle(card.title, note?.workflow?.name), File(it)) } },
                                onOpenScripture = { verseSheetFor = it },
                                onReportAi = reportAi
                            )
                        }
                        pendingDiffByBlock[block.id]?.let { diff ->
                            InlineBlockDiffCard(
                                diff = diff,
                                onAccept = { viewModel.acceptBlockDiff(diff.id) },
                                onReject = { viewModel.rejectBlockDiff(diff.id) }
                            )
                        }
                    }
                }
            }
            if (backlinks.isNotEmpty()) {
                item(key = "backlinks") {
                    Column(Modifier.padding(start = 22.dp, top = 32.dp)) {
                        Text("LINKED FROM", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = InkMuted, letterSpacing = 0.8.sp)
                        backlinks.forEach { n ->
                            Text(
                                n.title.ifBlank { "Untitled note" }, fontSize = 15.sp, color = Accent, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 8.dp).clickable { onOpenNote(n.id) }
                            )
                        }
                    }
                }
            }
            item(key = "tail") {
                // Generous space to tap into and continue writing at the end.
                Box(
                    Modifier.fillMaxWidth().height(160.dp).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                        val last = blocks.lastOrNull()
                        if (last != null && last.type.isText) viewModel.onSelectionChanged(last.id, last.content.text.length, last.content.text.length)
                        if (last == null || !last.type.isText || last.content.text.isNotEmpty()) viewModel.insertText(NoteBlockType.PARAGRAPH)
                        else viewModel.focusBlock(last.id, 0)
                    }
                )
            }
            }
        }
        // While this note's recording plays, a small player stays in reach at the bottom.
        val miniCard = dockCard
        androidx.compose.animation.AnimatedVisibility(
            visible = miniCard != null && playback.isActiveFor(miniCard) && !textFocused && !titleFocused,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it },
            exit = fadeOut() + androidx.compose.animation.slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter).padding(padding).padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            NoteMiniPlayer(
                playback = playback,
                speakerLine = transcript?.let { (segments, speakers) ->
                    segments.firstOrNull { it.id == playback.currentSegmentId }
                        ?.let { com.craftflowtechnologies.meetingmind.core.notes.TranscriptBlocks.speakerLabel(it, speakers) }
                } ?: miniCard?.title,
                askLabel = "Ask",
                onToggle = { PlaybackController.togglePlayPause() },
                onAsk = {
                    selectView(NoteOpenView.ASK)
                    scope.launch { runCatching { listState.animateScrollToItem(0) } }
                }
            )
        }
        }
    }
    }

    // The First Keep over the note (§2.2): its card shows the note's title, recording length, and key points.
    com.craftflowtechnologies.meetingmind.feature.moments.NoteFirstKeep(
        state = noteMoment,
        meta = momentCard?.let { Formatters.formatDurationHms(it.durationMs) }.orEmpty(),
        keyPoints = remember(blocks, note?.title) {
            val titleTrim = note?.title?.trim()
            val bodyBlocks = blocks.filter {
                it.type != NoteBlockType.HEADING_1 &&
                    it.type != NoteBlockType.HEADING_2 &&
                    it.type != NoteBlockType.HEADING_3 &&
                    it.type != NoteBlockType.TRANSCRIPT_EXCERPT &&
                    it.type != NoteBlockType.RECORDING &&
                    it.content.text.isNotBlank() &&
                    it.content.text.trim() != titleTrim
            }
            val prioritized = bodyBlocks.filter {
                it.type == NoteBlockType.BULLET || it.type == NoteBlockType.CHECKLIST || it.type == NoteBlockType.NUMBERED
            }.ifEmpty { bodyBlocks }
            prioritized.map { it.content.text.trim().removePrefix("- [ ] ").removePrefix("- [x] ").removePrefix("- ").trim() }
                .filter { it.isNotBlank() }
                .take(3)
        },
        actionCount = remember(blocks) { blocks.count { it.type == NoteBlockType.CHECKLIST } },
        // The opening reveal shows what this kind of note holds, then offers its three ways in.
        cards = remember(blocks, note?.workflow, note?.title) {
            note?.let { n -> com.craftflowtechnologies.meetingmind.feature.moments.RevealCards.from(blocks, n.workflow, n.title) }.orEmpty()
        },
        onTranscript = dockCard?.let { { selectView(NoteOpenView.TRANSCRIPT) } },
        onListen = dockCard?.takeIf { it.audioPath != null || it.youtube != null }?.let { { playDock() } },
        onShare = {
            createController.open(
                com.craftflowtechnologies.meetingmind.core.create.CreateSeed(
                    com.craftflowtechnologies.meetingmind.core.create.CreateSourceKind.SELECTED_TEXT,
                    text = note?.title.orEmpty()
                )
            )
        }
    )
    com.craftflowtechnologies.meetingmind.feature.create.CreateHost(createController)
    }

    // ---- sheets and dialogs
    if (showInsert) InsertSheet(hasRecordings = recordings.isNotEmpty(), onPick = ::onInsert, onDismiss = { showInsert = false })
    if (showLink) LinkDialog(initial = viewModel.currentLink(), onSave = { viewModel.setLink(it); showLink = false }, onDismiss = { showLink = false })
    if (showPeople) PeopleSheet(notePeople, allPeople, onAdd = { viewModel.addPersonToNote(it) }, onLink = { viewModel.linkPerson(it) }, onUnlink = { viewModel.unlinkPerson(it) }, onDismiss = { showPeople = false })
    if (showTemplates) RecordTypeSheet(WorkStarts, title = "Use a template", onPick = { t -> showTemplates = false; viewModel.applyTemplate(t) }, onDismiss = { showTemplates = false })
    if (showTags) TagSheet(tags, allTags, onAdd = { viewModel.addTag(it) }, onRemove = { viewModel.removeTag(it.id) }, onDismiss = { showTags = false })
    if (showNotebooks) NotebookSheet(
        notebooks = notebooks,
        currentId = note?.notebookId,
        onPick = { viewModel.moveToNotebook(it.id); showNotebooks = false },
        onCreate = { name -> viewModel.createNotebookAndMove(name); showNotebooks = false },
        onDismiss = { showNotebooks = false }
    )
    val pasteTools by viewModel.pasteTools.collectAsState()
    pasteTools?.let { state ->
        val target = blocks.firstOrNull { it.id == state.blockId }
        PasteToolsSheet(
            state = state,
            block = target,
            history = target?.let { viewModel.historyOf(it) }.orEmpty(),
            onRun = viewModel::runPasteTool,
            onTidy = { viewModel.tidyWithoutAi(state.blockId) },
            onAccept = viewModel::acceptPasteTool,
            onStepBack = { viewModel.stepBack(state.blockId) },
            onOriginal = { viewModel.restoreOriginal(state.blockId) },
            onCancel = viewModel::cancelPasteTool,
            onDismiss = viewModel::closePasteTools
        )
    }
    aiEdit?.let { edit ->
        AiEditSheet(
            edit = edit,
            onRun = viewModel::runAiEdit,
            onReplace = { viewModel.applyAiEdit(replace = true) },
            onStageInline = viewModel::stageAiEditAsDiff,
            onInsertBelow = { viewModel.applyAiEdit(replace = false) },
            onCancel = viewModel::cancelAiEdit,
            onDismiss = viewModel::dismissAiEdit
        )
    }
    if (showCopyAs) CopyAsSheet(
        onPick = { kind ->
            val (text, html) = viewModel.copyText(kind)
            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
            val clip = if (html != null) android.content.ClipData.newHtmlText(note?.title ?: "Note", text, html)
                else android.content.ClipData.newPlainText(note?.title ?: "Note", text)
            clipboard?.setPrimaryClip(clip)
            showCopyAs = false
            scope.launch { snackbar.showSnackbar("Copied as ${kind.label}") }
        },
        onDismiss = { showCopyAs = false }
    )
    takeIt?.let { initial ->
        TakeItSheet(
            title = note?.title?.ifBlank { null } ?: "Untitled note",
            hasRecording = dockCard != null,
            hasAudioFile = dockCard?.audioPath?.let { File(it).isFile } == true,
            isPrivate = note?.isPrivate == true || noteStayOnDevice,
            busy = exporting,
            initialWhat = initial,
            onCopy = { what ->
                scope.launch {
                    val text = viewModel.takeItText(what)
                    if (text.isBlank()) { snackbar.showSnackbar("Nothing to copy yet"); return@launch }
                    val clip = android.content.ClipData.newPlainText(note?.title ?: "Note", text)
                    if (note?.isPrivate == true && android.os.Build.VERSION.SDK_INT >= 24) {
                        clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                    }
                    context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(clip)
                    takeIt = null
                    snackbar.showSnackbar("Copied · ${com.craftflowtechnologies.meetingmind.core.notes.TranscriptText.wordCount(text)} words")
                }
            },
            onSave = { what, how ->
                if (how == TakeHow.PICTURE) { takeIt = null; sharePicture() } else scope.launch {
                    exporting = true
                    val file = viewModel.takeItFile(what, how)
                    exporting = false
                    if (file == null) { snackbar.showSnackbar("Couldn't make that file"); return@launch }
                    viewModel.pendingTakeFile = file
                    saveTakeIt.launch(file.name to takeItMime(file, viewModel.mimeFor(how)))
                }
            },
            onShare = { what, how ->
                if (how == TakeHow.PICTURE) { takeIt = null; sharePicture() } else scope.launch {
                    exporting = true
                    val file = viewModel.takeItFile(what, how)
                    exporting = false
                    if (file == null) { snackbar.showSnackbar("Couldn't make that file"); return@launch }
                    takeIt = null
                    val send = Intent(Intent.ACTION_SEND)
                        .setType(takeItMime(file, viewModel.mimeFor(how)))
                        .putExtra(Intent.EXTRA_STREAM, viewModel.shareableUri(file))
                        .putExtra(Intent.EXTRA_SUBJECT, note?.title?.ifBlank { null } ?: "Note")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(Intent.createChooser(send, "Send to an app"))
                }
            },
            onDismiss = { takeIt = null }
        )
    }
    if (showExport) ExportSheet(
        isPrivate = note?.isPrivate == true,
        busy = exporting,
        onSave = { format, includePrivate ->
            viewModel.pendingExport = format to includePrivate
            createDocument.launch("${viewModel.fileSafeTitle()}.${format.extension}" to format.mimeType)
        },
        onShare = { format, includePrivate ->
            scope.launch {
                exporting = true
                val file = viewModel.exportForSharing(format, includePrivate)
                exporting = false
                if (file == null) { snackbar.showSnackbar("Export failed"); return@launch }
                showExport = false
                val send = Intent(Intent.ACTION_SEND)
                    .setType(format.mimeType)
                    .putExtra(Intent.EXTRA_STREAM, viewModel.shareableUri(file))
                    .putExtra(Intent.EXTRA_SUBJECT, note?.title?.ifBlank { null } ?: "Note")
                    .putExtra(
                        Intent.EXTRA_TEXT,
                        com.craftflowtechnologies.meetingmind.core.share.AppLinks.shortCaptionWithLink(note?.title?.ifBlank { null })
                    )
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(Intent.createChooser(send, "Share note"))
            }
        },
        onDismiss = { showExport = false }
    )
    if (showShareToCircle) {
        note?.let { n ->
            com.craftflowtechnologies.meetingmind.feature.circles2.ShareArtifactToCircleSheet(
                title = n.title.ifBlank { n.workflow.displayName },
                rawText = n.plainText.trim().ifBlank { n.title },
                verseRef = null,
                readingDate = null,
                onDismiss = { showShareToCircle = false },
                onNavigateCreateCircle = { showShareToCircle = false; onCreateCircle() },
                onShared = { circleName -> scope.launch { snackbar.showSnackbar("Shared to $circleName") } }
            )
        }
    }
    recordingPick?.let { what ->
        RecordingPickerSheet(
            title = if (what == NoteEditorViewModel.RecordingContent.SUMMARY) "Insert summary from" else "Insert transcript from",
            recordings = recordings.values.toList(),
            onPick = { viewModel.insertFromRecording(it.meetingId, what); recordingPick = null },
            onDismiss = { recordingPick = null }
        )
    }
    if (showExcerpts) ExcerptPickerSheet(load = { viewModel.excerptCandidates() }, onPick = { viewModel.insertExcerpt(it); showExcerpts = false }, onDismiss = { showExcerpts = false })
    if (showDetails) note?.let { n ->
        SermonDetailsDialog(
            speaker = n.metadata["speaker"].orEmpty(),
            church = n.metadata["church"].orEmpty(),
            onSave = { speaker, church -> viewModel.setMetadata(mapOf("speaker" to speaker.trim(), "church" to church.trim())); showDetails = false },
            onDismiss = { showDetails = false }
        )
    }
    if (showScriptureEntry) ScriptureEntryDialog(
        onInsert = { refs, own, label -> viewModel.insertScriptures(refs, own, label); showScriptureEntry = false },
        onDismiss = { showScriptureEntry = false },
        onOpenBible = { search -> showScriptureEntry = false; bibleDialog = search }
    )
    if (showReadToMe) com.craftflowtechnologies.meetingmind.feature.readtome.ReadToMeSheet(viewModel.noteId, onDismiss = { showReadToMe = false })
    // Zuri in a note (Notes redesign N5): what this kind of note needs first, then changes, then work across notes.
    if (showAiMenu) note?.let { n ->
        val space = notebooks.firstOrNull { it.id == n.notebookId }?.space ?: com.craftflowtechnologies.meetingmind.core.model.Workflows.space(n.workflow)
        fun run(tool: com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool, question: String? = null) {
            viewModel.runAi(tool, question); aiSheetOpen = true
        }
        fun firstLine(): String = blocks.firstOrNull { (it.type == NoteBlockType.CHECKLIST || it.type == NoteBlockType.BULLET) && it.content.text.isNotBlank() }
            ?.content?.text?.trim() ?: n.title
        com.craftflowtechnologies.meetingmind.feature.notes.ai.NoteZuriSheet(
            menu = remember(n.workflow, space, dockCard != null) {
                com.craftflowtechnologies.meetingmind.feature.notes.ai.NoteZuriMenus.forNote(n.workflow, space, dockCard != null)
            },
            companionName = companionName,
            contextLine = if (dockCard != null) "Reads this note and its recording" else "Reads this note",
            onThisPhone = n.isPrivate || noteStayOnDevice,
            busyAction = if (polishingNote) com.craftflowtechnologies.meetingmind.feature.notes.ai.ZuriAction.POLISH_NOTE else null,
            onAsk = { q -> showAiMenu = false; run(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.ASK, q) },
            onAction = { action ->
                showAiMenu = false
                when (action) {
                    ZuriAction.FOLLOW_UP -> run(NoteAiTool.FOLLOW_UP_BRIEF)
                    ZuriAction.ACTIONS_TO_TASKS -> run(NoteAiTool.EXTRACT_ACTIONS)
                    ZuriAction.OPEN_QUESTIONS, ZuriAction.FILL_GAPS -> run(NoteAiTool.UNRESOLVED_GAPS)
                    ZuriAction.SUMMARIZE -> run(NoteAiTool.SUMMARIZE)
                    ZuriAction.ORGANIZE -> run(NoteAiTool.ORGANIZE)
                    ZuriAction.SMALL_GROUP_GUIDE -> run(NoteAiTool.STUDY_GUIDE)
                    ZuriAction.QUESTION_BACK -> run(NoteAiTool.ASK, "From what I said here, what is one gentle question I could sit with?")
                    ZuriAction.POLISH_NOTE, ZuriAction.TIDY_WORDS -> viewModel.polishWholeNote()
                    ZuriAction.READ_PASSAGES -> bibleDialog = false
                    ZuriAction.PLANT_STEP, ZuriAction.KEEP_SEED -> plantDraft = firstLine()
                    ZuriAction.SHARE_CARD -> sharePicture()
                    ZuriAction.PRACTISE, ZuriAction.EXPLAIN_BACK, ZuriAction.CRAM_SHEET ->
                        onOpenLesson?.invoke(n.id) ?: onOpenStudyStudio(n.id)
                    ZuriAction.DEEP_SYNTHESIS -> showDeepSynthesis = true
                    ZuriAction.AUTOPILOT -> showAutopilot = true
                    ZuriAction.RELATED_NOTES -> { showRelated = true; related = null; scope.launch { related = viewModel.relatedNotes() } }
                    ZuriAction.READ_TO_ME -> showReadToMe = true
                }
            },
            onDismiss = { showAiMenu = false }
        )
    }
    if (showAutopilot) {
        com.craftflowtechnologies.meetingmind.feature.automation.AutopilotSheet(
            target = com.craftflowtechnologies.meetingmind.feature.automation.AutopilotTarget.Note(viewModel.noteId),
            onDismiss = { showAutopilot = false },
            onOpenPaywall = { trigger, feature ->
                showAutopilot = false
                onOpenPaywall(trigger, feature)
            },
            onOpenNote = { nId ->
                showAutopilot = false
                if (nId != viewModel.noteId) onOpenNote(nId)
            }
        )
    }
    if (showDeepSynthesis) {
        com.craftflowtechnologies.meetingmind.feature.synthesis.DeepSynthesisSheet(
            target = com.craftflowtechnologies.meetingmind.feature.synthesis.DeepSynthesisTarget.Note(viewModel.noteId),
            onDismiss = { showDeepSynthesis = false },
            onOpenPaywall = { trigger, feature ->
                showDeepSynthesis = false
                onOpenPaywall(trigger, feature)
            },
            onOpenNote = { nId ->
                showDeepSynthesis = false
                if (nId != viewModel.noteId) onOpenNote(nId)
            },
            onOpenMeeting = { mId, startMs ->
                showDeepSynthesis = false
                onOpenRecording(mId, startMs)
            }
        )
    }
    if (showAsk) com.craftflowtechnologies.meetingmind.feature.notes.ai.AskDialog(
        forNotebook = false,
        onAsk = { q -> showAsk = false; viewModel.runAi(com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.ASK, q); aiSheetOpen = true },
        onDismiss = { showAsk = false }
    )
    if (showRelated) com.craftflowtechnologies.meetingmind.feature.notes.ai.RelatedNotesSheet(
        related = related,
        onOpen = { showRelated = false; onOpenNote(it) },
        onDismiss = { showRelated = false }
    )
    if (aiSheetOpen) {
        val job = aiJobs.firstOrNull()
        if (job == null) {
            // The job row appears a moment after the tap; until then there's nothing to show.
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(4000); if (viewModel.aiJobs.value.isEmpty()) aiSheetOpen = false }
        } else com.craftflowtechnologies.meetingmind.feature.notes.ai.NoteAiResultSheet(
            job = job,
            primaryLabel = when (job.tool) {
                com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.EXTRACT_ACTIONS -> "Add to note"
                com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.UNRESOLVED_GAPS -> "Add gaps to note"
                com.craftflowtechnologies.meetingmind.ai.notes.NoteAiTool.FOLLOW_UP_BRIEF -> "Add recap to note"
                else -> "Add summary to note"
            },
            onPrimary = { items ->
                aiSheetOpen = false
                viewModel.applyPointsTool(job.id, job.tool, items)
            },
            onApplyOrganized = { result -> aiSheetOpen = false; viewModel.applyOrganized(job.id, result) },
            onShowSource = { p ->
                aiSheetOpen = false
                when {
                    blocks.any { it.id == p.id } -> viewModel.focusBlock(p.id, 0)
                    p.noteId != null && p.noteId != viewModel.noteId -> onOpenNote(p.noteId)
                    else -> scope.launch { snackbar.showSnackbar("That's from the recording: “${p.text.take(80)}…”") }
                }
            },
            onCancel = { viewModel.cancelAi(job.id) },
            onRetry = { viewModel.runAi(job.tool, job.question) },
            onClose = { aiSheetOpen = false },
            onDiscard = { aiSheetOpen = false; viewModel.dismissAi(job.id) }
        )
    }
    if (showPrayerUpdate) PrayerUpdateDialog(
        onSave = { viewModel.addPrayerUpdate(it); showPrayerUpdate = false },
        onDismiss = { showPrayerUpdate = false }
    )
    bibleDialog?.let { search ->
        com.craftflowtechnologies.meetingmind.feature.bible.BibleDialog(
            onDismiss = { bibleDialog = null },
            onInsert = { ref, versionId -> viewModel.insertScripture(ref, versionId) },
            startInSearch = search
        )
    }
    verseSheetFor?.let { b ->
        val ref = b.payload["reference"]?.let { com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser.parse(it) }
        if (ref == null) verseSheetFor = null else {
            val meetingId = b.payload[NoteBlock.PAYLOAD_MEETING_ID]
            val at = b.payload[NoteBlock.PAYLOAD_START_MS]?.toLongOrNull()
            val verseContext = androidx.compose.ui.platform.LocalContext.current
            com.craftflowtechnologies.meetingmind.feature.scripture.VerseSheet(
                reference = ref,
                heardAtMs = at,
                onPlay = if (meetingId != null && at != null) ({
                    // Heard in a YouTube import: play that moment on YouTube.
                    val video = recordings[meetingId]?.youtube
                    if (video == null || !com.craftflowtechnologies.meetingmind.core.youtube.YouTubeSource.open(verseContext, video, at)) onOpenRecording(meetingId, at)
                }) else null,
                onDismiss = { verseSheetFor = null }
            )
        }
    }
    if (showNoteLinks) NoteLinkPickerSheet(search = { viewModel.linkableNotes(it) }, onPick = { viewModel.insertNoteLink(it); showNoteLinks = false }, onDismiss = { showNoteLinks = false })
    blockMenuFor?.let { b ->
        BlockMenu(
            type = b.type,
            onTurnInto = { viewModel.turnInto(b.id, it); blockMenuFor = null },
            onMoveUp = { viewModel.moveBy(b.id, -1); blockMenuFor = null },
            onMoveDown = { viewModel.moveBy(b.id, 1); blockMenuFor = null },
            onDuplicate = { viewModel.duplicateBlock(b.id); blockMenuFor = null },
            onDelete = { viewModel.deleteBlock(b.id); blockMenuFor = null },
            onDismiss = { blockMenuFor = null },
            onEditMarkdown = if (b.type == NoteBlockType.MARKDOWN) ({ viewModel.editMarkdown(b.id); blockMenuFor = null }) else null,
            onAiTools = if (b.type == NoteBlockType.MARKDOWN) ({ viewModel.openPasteTools(b.id); blockMenuFor = null }) else null,
            onSplitMarkdown = if (b.type == NoteBlockType.MARKDOWN) ({ viewModel.convertToBlocks(b.id); blockMenuFor = null }) else null,
            onMakeTask = if (b.type.isText && b.type != NoteBlockType.MARKDOWN && b.content.text.isNotBlank()) ({
                blockMenuFor = null
                scope.launch { taskDraft = viewModel.taskFor(b.id) }
            }) else null,
            onPlantIt = if (usesPersonal && b.type.isText && b.type != NoteBlockType.MARKDOWN && b.content.text.isNotBlank()) ({
                blockMenuFor = null
                plantDraft = b.content.text.trim()
            }) else null,
            onReportAi = if (com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.isAiSource(b.source)) ({ blockMenuFor = null; reportAi(listOf(b)) }) else null
        )
    }
    if (showAssistant) com.craftflowtechnologies.meetingmind.feature.assistant.AssistantSheet(
        viewModel.assistant, onOpenNote = { showAssistant = false; onOpenNote(it) }, onOpenTasks = { showAssistant = false; onOpenTasks() }, onDismiss = { showAssistant = false }
    )
    plantDraft?.let { line ->
        com.craftflowtechnologies.meetingmind.feature.personal.PlantSheet(
            initialTitle = line,
            source = com.craftflowtechnologies.meetingmind.feature.personal.PlantSource(viewModel.noteId, note?.title?.ifBlank { null } ?: "this note"),
            onDismiss = { plantDraft = null },
            onPlant = { viewModel.plantPractice(it); plantDraft = null }
        )
    }
    taskDraft?.let { t ->
        val people by viewModel.people.collectAsState()
        com.craftflowtechnologies.meetingmind.feature.tasks.TaskEditorSheet(
            task = t, people = people,
            onSave = { task, newPerson -> viewModel.saveTask(task, newPerson); taskDraft = null },
            onDelete = null, onOpenSource = null,
            onDismiss = { taskDraft = null }
        )
    }
    com.craftflowtechnologies.meetingmind.core.aireport.AiReportSheetHost(aiReport)
    val citation by viewModel.citation.collectAsState()
    citation?.let { (block, cite) ->
        val meetingId = block.payload[NoteBlock.PAYLOAD_MEETING_ID]
        com.craftflowtechnologies.meetingmind.feature.learning.components.CitationSheet(
            evidence = com.craftflowtechnologies.meetingmind.core.model.LearningEvidence(
                noteId = block.noteId, blockId = block.id, meetingId = meetingId,
                segmentIds = listOfNotNull(cite.segmentId), startMs = cite.startMs, endMs = cite.endMs, quote = cite.quote
            ),
            sourceTitle = note?.title?.ifBlank { null } ?: "This recording",
            onDismiss = { viewModel.closeCitation() },
            resolveAudio = { viewModel.citationAudioFor(it) },
            onShowInTranscript = meetingId?.let { m -> { viewModel.closeCitation(); onOpenRecording(m, cite.startMs) } }
        )
    }
    if (showVersions) {
        val versionList by viewModel.versionList.collectAsState()
        val currentBlocks by viewModel.blocks.collectAsState()
        VersionHistorySheet(
            versions = versionList,
            current = currentBlocks,
            load = { viewModel.loadVersion(it) },
            onRestore = { viewModel.restoreVersion(it) },
            onSaveNow = { viewModel.saveVersion() },
            onDismiss = { showVersions = false }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = SurfaceBase,
            title = { Text("Delete this note?") },
            text = {
                Text("It moves to the Trash, where you can restore it for ${com.craftflowtechnologies.meetingmind.core.repository.NoteRepository.TRASH_DAYS} days. Its recordings always stay in your library.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete { onNavigateBack() }
                }) { Text("Delete", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

/** Where naming the people a note is about makes sense — the rest can still show them if they're linked. */
private val PEOPLE_WORKFLOWS = setOf(
    com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER_REQUEST, com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER, com.craftflowtechnologies.meetingmind.core.model.RecordingType.TESTIMONY,
    com.craftflowtechnologies.meetingmind.core.model.RecordingType.GRATITUDE, com.craftflowtechnologies.meetingmind.core.model.RecordingType.REFLECTION, com.craftflowtechnologies.meetingmind.core.model.RecordingType.JOURNAL
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteMeta(
    notebookName: String,
    date: String,
    workflowLabel: String?,
    isPrivate: Boolean,
    tags: List<String>,
    onNotebook: () -> Unit,
    onTags: () -> Unit,
    people: List<String> = emptyList(),
    offerPeople: Boolean = false,
    onPeople: () -> Unit = {},
    details: List<String> = emptyList(),
    onDetails: () -> Unit = {},
    onUseTemplate: (() -> Unit)? = null
) {
    // Chips here are compact; the whole row is the touch area people aim for.
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides 0.dp) {
    FlowRow(
        Modifier.padding(start = 22.dp, top = 10.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MetaChip(notebookName, Icons.Filled.Folder, onNotebook)
        MetaText(date)
        workflowLabel?.let { MetaText(it) }
        details.forEach { MetaChip(it, Icons.Outlined.PersonOutline, onDetails) }
        if (isPrivate) MetaChip("Private", Icons.Filled.Lock, null)
        people.forEach { MetaChip(it, Icons.Outlined.PersonOutline, onPeople, accent = true) }
        onUseTemplate?.let { MetaChip("Use a template", null, it) }
        if (offerPeople && people.isEmpty()) MetaChip(if (workflowLabel == "Prayer request") "Praying for…" else "Add person", Icons.Outlined.PersonOutline, onPeople)
        tags.forEach { MetaChip("#$it", null, onTags, accent = true) }
        MetaChip(if (tags.isEmpty()) "Add tag" else "+", Icons.Outlined.Tag.takeIf { tags.isEmpty() }, onTags)
    }
    }
}

@Composable
private fun MetaChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: (() -> Unit)?, accent: Boolean = false) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        shape = RoundedCornerShape(50),
        color = if (accent) com.craftflowtechnologies.meetingmind.ui.theme.AccentWash else com.craftflowtechnologies.meetingmind.ui.theme.SurfaceSunk
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Icon(it, contentDescription = null, tint = if (accent) Accent else InkSecondary, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)) }
            Text(label, fontSize = 12.sp, color = if (accent) Accent else InkSecondary, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun MetaText(text: String) {
    Text(text, fontSize = 12.sp, color = InkMuted, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
}

@Composable
private fun BlockContent(
    block: NoteBlock,
    index: Int,
    blocks: List<NoteBlock>,
    serif: Boolean,
    focusRequest: NoteEditorViewModel.FocusRequest?,
    attachments: Map<String, Attachment>,
    recordings: Map<String, RecordingCard>,
    linkedTitle: String?,
    viewModel: NoteEditorViewModel,
    isOnlyBlock: Boolean,
    onOpenAttachment: (Attachment) -> Unit,
    onOpenRecording: (String, Long?) -> Unit,
    onOpenNote: (String) -> Unit,
    onPlay: (RecordingCard) -> Unit,
    onOpenScripture: (NoteBlock) -> Unit,
    onReportAi: (List<NoteBlock>) -> Unit = {}
) {
    val hiddenKey = com.craftflowtechnologies.meetingmind.core.aireport.AiReport.PAYLOAD_HIDDEN_AFTER_REPORT
    // Blocks that belong together: the same source and section (an AI section, say).
    fun together(a: NoteBlock, b: NoteBlock) = a.source == b.source && a.sectionKey == b.sectionKey
    // Reported and hidden by the person: one quiet line for the hidden run, until they show it again.
    if (block.payload[hiddenKey] == "true") {
        val prev = blocks.getOrNull(index - 1)
        if (prev != null && prev.payload[hiddenKey] == "true" && together(prev, block)) return
        val hiddenRun = blocks.drop(index).takeWhile { it.payload[hiddenKey] == "true" && together(it, block) }
        com.craftflowtechnologies.meetingmind.core.aireport.HiddenAfterReportLine(onShow = { viewModel.setHiddenAfterReport(hiddenRun.map { it.id }, false) })
        return
    }
    val attachment = block.payload[NoteBlock.PAYLOAD_ATTACHMENT_ID]?.let { attachments[it] }
    // "Written by AI" once per run of AI blocks from one section, not under every line.
    val showSourceLabel = blocks.getOrNull(index - 1)?.let { prev -> !together(prev, block) || prev.payload[hiddenKey] == "true" } ?: true
    // The section flag reports the whole run it captions, so a report about its sixth line carries that line.
    val sectionRun = if (showSourceLabel) blocks.drop(index).takeWhile { together(it, block) && it.payload[hiddenKey] != "true" } else listOf(block)
    // A moment in a YouTube import opens the video at that time; any other recording opens in the app.
    val context = androidx.compose.ui.platform.LocalContext.current
    val openMoment: (String, Long?) -> Unit = { meetingId, ms ->
        val video = recordings[meetingId]?.youtube
        if (video == null || !com.craftflowtechnologies.meetingmind.core.youtube.YouTubeSource.open(context, video, ms)) onOpenRecording(meetingId, ms)
    }
    val headingLevel = BlockEditing.headingLevel(block.type)
    // A heading with something under it can fold that section away.
    val section = if (headingLevel == null) 0 else remember(blocks, index) {
        var n = 0
        for (i in index + 1 until blocks.size) {
            val level = BlockEditing.headingLevel(blocks[i].type)
            if (level != null && level <= headingLevel) break
            n++
        }
        n
    }
    when {
        headingLevel != null && section > 0 -> Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.weight(1f)) {
                TextBlock(
                    block = block, number = 0, serif = serif,
                    placeholder = block.payload[NoteBlock.PAYLOAD_HINT] ?: blockPlaceholderTypes[block.type],
                    focusRequest = focusRequest,
                    onText = { text, cursor -> viewModel.onTextChanged(block.id, text, cursor) },
                    onSelection = { s, e -> viewModel.onSelectionChanged(block.id, s, e) },
                    onBackspaceAtStart = { viewModel.onBackspaceAtStart(block.id) },
                    onFocusLost = { viewModel.onBlockFocusLost(block.id) },
                    onToggleChecked = {},
                    onReportAi = { onReportAi(sectionRun) },
                    showSourceLabel = showSourceLabel
                )
            }
            Box(Modifier.padding(top = blockTopPadding(block.type) + 2.dp)) {
                FoldChevron(block.payload[NoteBlock.PAYLOAD_FOLDED] == "1", section) { viewModel.toggleFold(block.id) }
            }
        }
        block.type == NoteBlockType.MARKDOWN -> {
            val editingId by viewModel.editingMarkdown.collectAsState()
            Column {
                MarkdownBlock(
                    block = block,
                    serif = serif,
                    editing = editingId == block.id,
                    onEdit = { open -> viewModel.editMarkdown(if (open) block.id else null) },
                    onText = { viewModel.setCaption(block.id, it) },
                    onToggleExpanded = { viewModel.toggleFold(block.id, PAYLOAD_EXPANDED) }
                )
                if (editingId != block.id && block.content.text.isNotBlank()) {
                    MarkdownFooter(
                        block = block,
                        canStepBack = block.payload[NoteBlock.PAYLOAD_HISTORY]?.let { it.length > 2 } == true,
                        onTools = { viewModel.openPasteTools(block.id) },
                        onStepBack = { viewModel.stepBack(block.id) }
                    )
                }
                if (editingId != block.id && com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.isAiSource(block.source)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        com.craftflowtechnologies.meetingmind.core.aireport.ReportAiButton(onClick = { onReportAi(listOf(block)) })
                    }
                }
            }
        }
        block.type.isText -> TextBlock(
            block = block,
            number = if (block.type == NoteBlockType.NUMBERED) BlockEditing.numberFor(blocks, index) else 0,
            serif = serif,
            placeholder = block.payload[NoteBlock.PAYLOAD_HINT] ?: blockPlaceholderTypes[block.type] ?: if (isOnlyBlock) "Start writing…" else null,
            focusRequest = focusRequest,
            onText = { text, cursor -> viewModel.onTextChanged(block.id, text, cursor) },
            onSelection = { s, e -> viewModel.onSelectionChanged(block.id, s, e) },
            onBackspaceAtStart = { viewModel.onBackspaceAtStart(block.id) },
            onFocusLost = { viewModel.onBlockFocusLost(block.id) },
            onToggleChecked = { viewModel.toggleChecked(block.id) },
            onCite = { meetingId, ms -> openMoment(meetingId, ms) },
            onCitation = { b, cite ->
                // A cited moment in a YouTube import plays on YouTube; a recording plays in the sheet.
                val m = b.payload[NoteBlock.PAYLOAD_MEETING_ID]
                if (m != null && recordings[m]?.youtube != null) openMoment(m, cite.startMs) else viewModel.openCitation(b, cite)
            },
            onReportAi = { onReportAi(sectionRun) },
            showSourceLabel = showSourceLabel
        )
        block.type == NoteBlockType.DIVIDER -> DividerBlock()
        block.type == NoteBlockType.CODE -> CodeBlock(block) { viewModel.setCaption(block.id, it) }
        block.type == NoteBlockType.TABLE -> TableBlock(block)
        block.type == NoteBlockType.EMBED -> EmbedBlock(block)
        block.type == NoteBlockType.IMAGE -> ImageBlock(block, attachment, onOpenAttachment) { viewModel.setCaption(block.id, it) }
        block.type == NoteBlockType.VIDEO -> VideoBlock(block, attachment, onOpenAttachment) { viewModel.setCaption(block.id, it) }
        block.type == NoteBlockType.AUDIO -> AudioBlock(block, attachment) { viewModel.setCaption(block.id, it) }
        block.type == NoteBlockType.RECORDING -> RecordingBlock(
            card = block.payload[NoteBlock.PAYLOAD_MEETING_ID]?.let { recordings[it] },
            onPlay = onPlay,
            onOpen = { onOpenRecording(it.meetingId, null) },
            loadTranscript = { viewModel.transcriptOf(it) },
            onPlayAt = { meetingId, ms -> openMoment(meetingId, ms) }
        )
        block.type == NoteBlockType.TRANSCRIPT_EXCERPT -> ExcerptBlock(block) {
            block.payload[NoteBlock.PAYLOAD_MEETING_ID]?.let { openMoment(it, block.payload[NoteBlock.PAYLOAD_START_MS]?.toLongOrNull()) }
        }
        block.type == NoteBlockType.NOTE_LINK -> NoteLinkBlock(linkedTitle ?: "Linked note") {
            block.payload[NoteBlock.PAYLOAD_NOTE_ID]?.let(onOpenNote)
        }
        block.type == NoteBlockType.SCRIPTURE -> {
            val ref = remember(block.payload["reference"]) { block.payload["reference"]?.let { com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser.parse(it) } }
            if (ref == null) ScriptureBlock(block) else {
                val meetingId = block.payload[NoteBlock.PAYLOAD_MEETING_ID]
                val at = block.payload[NoteBlock.PAYLOAD_START_MS]?.toLongOrNull()
                val pinned by viewModel.scriptureVersions.collectAsState()
                com.craftflowtechnologies.meetingmind.feature.scripture.ScriptureCard(
                    reference = ref,
                    heardAtMs = at,
                    versionId = block.payload[NoteBlock.PAYLOAD_SCRIPTURE_REF_ID]?.let { pinned[it] },
                    userText = block.payload[NoteBlock.PAYLOAD_USER_TEXT],
                    userLabel = block.payload[NoteBlock.PAYLOAD_USER_LABEL],
                    onOpen = { onOpenScripture(block) },
                    onPlay = if (meetingId != null && at != null) ({ openMoment(meetingId, at) }) else null,
                    modifier = Modifier.padding(vertical = 5.dp)
                )
            }
        }
        block.type == NoteBlockType.MATH -> MathBlock(
            block = block,
            onEdit = { text -> viewModel.updateMathBlock(block.id, text) },
            onCite = { meetingId, ms -> openMoment(meetingId, ms) },
            onReportAi = { onReportAi(listOf(block)) }
        )
        block.type == NoteBlockType.CALLOUT -> CalloutBlock(
            block = block,
            onText = { text ->
                val kind = block.payload[NoteBlock.PAYLOAD_CALLOUT_KIND] ?: "DEFINITION"
                val title = block.payload[NoteBlock.PAYLOAD_CALLOUT_TITLE]
                viewModel.updateCalloutBlock(block.id, kind, title, text)
            },
            onUpdatePayload = { payload ->
                val kind = payload[NoteBlock.PAYLOAD_CALLOUT_KIND] ?: "DEFINITION"
                val title = payload[NoteBlock.PAYLOAD_CALLOUT_TITLE]
                viewModel.updateCalloutBlock(block.id, kind, title, block.content.text)
            },
            onCite = { meetingId, ms -> openMoment(meetingId, ms) },
            onReportAi = { onReportAi(listOf(block)) }
        )
        block.type == NoteBlockType.DIAGRAM -> DiagramBlock(
            block = block,
            onEdit = { syntax -> viewModel.updateDiagramBlock(block.id, syntax) }
        )
    }
}

/**
 * Drag-to-reorder for the block list. The dragged block follows the finger; when its centre
 * passes the middle of a neighbour the two swap, and the offset is corrected so the block stays
 * under the finger.
 */
private class BlockDragState {
    var draggingId by mutableStateOf<String?>(null)
    var offset by mutableFloatStateOf(0f)

    fun start(id: String) { draggingId = id; offset = 0f }
    fun stop() { draggingId = null; offset = 0f }

    fun dragBy(dy: Float, list: LazyListState, blocks: List<NoteBlock>, move: (Int, Int) -> Unit) {
        val id = draggingId ?: return
        offset += dy
        val items = list.layoutInfo.visibleItemsInfo
        val current = items.firstOrNull { it.key == id } ?: return
        val centre = current.offset + offset + current.size / 2f
        val target = items.firstOrNull { item ->
            item.key != id && item.key is String && blocks.any { it.id == item.key } &&
                centre > item.offset && centre < item.offset + item.size
        } ?: return
        val from = blocks.indexOfFirst { it.id == id }
        val to = blocks.indexOfFirst { it.id == target.key }
        if (from < 0 || to < 0) return
        move(from, to)
        offset += (current.offset - target.offset).toFloat()
    }
}

/** A prayer request's lifecycle: praying since, updates, answered, testimony. */
@Composable
private fun PrayerRequestBanner(
    note: com.craftflowtechnologies.meetingmind.core.model.Note,
    testimony: com.craftflowtechnologies.meetingmind.core.model.Note?,
    onAddUpdate: () -> Unit,
    onMarkAnswered: () -> Unit,
    onReopen: () -> Unit,
    onTestimony: (existingId: String?) -> Unit
) {
    val answered = note.status == com.craftflowtechnologies.meetingmind.core.model.NoteStatus.ANSWERED
    val gold = Color(0xFFB7791F).forTheme()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (answered) Color(0x14B7791F).forTheme() else SurfaceSunk,
        border = BorderStroke(1.dp, if (answered) gold.copy(alpha = 0.35f) else Line),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp).testTag("prayer_banner")
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                if (answered) "Answered ${Formatters.formatDateRelative(note.answeredAt ?: note.updatedAt)}"
                else "Praying since ${Formatters.formatDateRelative(note.createdAt)}",
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (answered) gold else Ink
            )
            Text(
                if (answered) "Remember what God did — write it down while it's fresh."
                else "Add updates as things change. When it's answered, mark it and tell the story.",
                fontSize = 13.sp, lineHeight = 18.sp, color = InkSecondary, modifier = Modifier.padding(top = 2.dp)
            )
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (answered) {
                    Surface(onClick = { onTestimony(testimony?.id) }, shape = RoundedCornerShape(50), color = Ink) {
                        Text(if (testimony != null) "Open testimony" else "Write testimony", color = OnInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                    Surface(onClick = onReopen, shape = RoundedCornerShape(50), color = SurfaceBase, border = BorderStroke(1.dp, Line)) {
                        Text("Still praying", color = Ink, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                } else {
                    Surface(onClick = onAddUpdate, shape = RoundedCornerShape(50), color = SurfaceBase, border = BorderStroke(1.dp, Line)) {
                        Text("Add update", color = Ink, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                    Surface(onClick = onMarkAnswered, shape = RoundedCornerShape(50), color = Ink, modifier = Modifier.testTag("prayer_mark_answered")) {
                        Text("Mark answered", color = OnInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PrayerUpdateDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceBase,
        title = { Text("Prayer update") },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, minLines = 3,
                placeholder = { Text("What has changed? What are you still asking for?") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { onSave(text) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun NoteEditorSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 22.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth(0.68f).height(28.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceSunk))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.width(84.dp).height(24.dp).clip(RoundedCornerShape(50)).background(SurfaceSunk))
            Box(Modifier.width(64.dp).height(24.dp).clip(RoundedCornerShape(50)).background(SurfaceSunk))
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(6.dp)).background(SurfaceSunk))
        Box(Modifier.fillMaxWidth(0.88f).height(16.dp).clip(RoundedCornerShape(6.dp)).background(SurfaceSunk))
        Box(Modifier.fillMaxWidth(0.72f).height(16.dp).clip(RoundedCornerShape(6.dp)).background(SurfaceSunk))
    }
}

/** How many separate lines of your own text before the editor offers to make them one block. */
private const val TIDY_SUGGEST_AT = 25

/** The type to send [file] as: what its extension says, else [fallback]. */
private fun takeItMime(file: File, fallback: String): String = when (file.extension.lowercase()) {
    "txt" -> "text/plain"
    "md" -> "text/markdown"
    "pdf" -> "application/pdf"
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "srt" -> "application/x-subrip"
    "vtt" -> "text/vtt"
    else -> android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: fallback
}

/** A switch of view this soon after opening counts toward the person's own default for the type. */
private const val OPEN_VIEW_SETTLE_MS = 15_000L

@Composable
private fun PendingDiffsBanner(count: Int, onAcceptAll: () -> Unit, onDiscardAll: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(com.craftflowtechnologies.meetingmind.ui.theme.AccentWash)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(com.craftflowtechnologies.meetingmind.ui.icons.AiMark, contentDescription = null, tint = Accent, modifier = Modifier.size(16.dp))
        Text(
            if (count == 1) "1 inline AI change ready" else "$count inline AI changes ready",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Ink,
            modifier = Modifier.weight(1f).padding(start = 8.dp)
        )
        TextButton(onClick = onDiscardAll) {
            Text("Discard", fontSize = 12.5.sp, color = InkMuted)
        }
        TextButton(onClick = onAcceptAll) {
            Text("Accept all", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Accent)
        }
    }
}

@Composable
private fun InlineBlockDiffCard(
    diff: NoteEditorViewModel.PendingBlockDiff,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = com.craftflowtechnologies.meetingmind.ui.theme.SurfaceRaised,
        border = androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, end = 16.dp)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(com.craftflowtechnologies.meetingmind.ui.icons.AiMark, contentDescription = null, tint = Accent, modifier = Modifier.size(14.dp))
                Text(
                    diff.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Accent,
                    modifier = Modifier.weight(1f).padding(start = 6.dp)
                )
                TextButton(onClick = onReject) {
                    Text("Reject", fontSize = 12.5.sp, color = com.craftflowtechnologies.meetingmind.ui.theme.Danger)
                }
                TextButton(onClick = onAccept) {
                    Text("Accept", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = com.craftflowtechnologies.meetingmind.ui.theme.Success)
                }
            }
            Text(
                text = "− ${diff.originalText}",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = com.craftflowtechnologies.meetingmind.ui.theme.Danger,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(com.craftflowtechnologies.meetingmind.ui.theme.Danger.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
            Text(
                text = "+ ${diff.proposedMarkdown}",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(com.craftflowtechnologies.meetingmind.ui.theme.Success.copy(alpha = 0.10f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}
