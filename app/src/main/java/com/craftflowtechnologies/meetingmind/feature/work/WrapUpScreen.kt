@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.craftflowtechnologies.meetingmind.feature.work

import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.model.Speaker
import com.craftflowtechnologies.meetingmind.core.work.ChangeProposal
import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.DueDates
import com.craftflowtechnologies.meetingmind.core.work.Finding
import com.craftflowtechnologies.meetingmind.core.work.FindingKind
import com.craftflowtechnologies.meetingmind.core.work.Settlement
import com.craftflowtechnologies.meetingmind.core.work.SignalView
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.core.ui.work.SourceChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEmpty
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSnackbarHost
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTitle
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import kotlinx.coroutines.launch
import com.craftflowtechnologies.meetingmind.feature.work.changes.ChangeSetReviewSheet

/** Findings below this confidence wait behind "N less certain" (PLAN_PROFESSIONAL.md §1, principle 5). */
private const val SHOW_CONFIDENCE = 0.5f

/** Preference file and key for the dismissed deck hint. */
private const val HINT_PREFS = "work_wrapup"
private const val HINT_CHECKED_KEY = "checked_hint_dismissed"

/**
 * The Wrap-up (docs/PLAN_PROFESSIONAL.md §4.3), as a card deck (design/work-alive/WrapUp.dc.html). Each finding
 * comes up one at a time: keep it, drop it, or fix it. Nothing is saved until Done, and Done shows what went where.
 * Nothing is lost if the person skips it: items stay, marked unreviewed.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WrapUpScreen(
    viewModel: WrapUpViewModel,
    onNavigateBack: () -> Unit,
    onDone: (noteId: String?) -> Unit,
    onPlay: (Long?) -> Unit,
    onOpenPerson: (String) -> Unit,
    startComposing: Boolean = false,
    onStartCircle: () -> Unit = {}
) {
    val meeting by viewModel.meeting.collectAsState()
    val items by viewModel.findings.collectAsState()
    val speakers by viewModel.speakers.collectAsState()
    val note by viewModel.note.collectAsState()
    val keyMoments by viewModel.keyMoments.collectAsState()
    val notebooks by viewModel.projects.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val with by viewModel.with.collectAsState()
    val self by viewModel.self.collectAsState()
    val changes by viewModel.changes.collectAsState()
    val extras by viewModel.extras.collectAsState()
    val confirmed by viewModel.confirmedChanges.collectAsState()
    val added by viewModel.added.collectAsState()
    val settled by viewModel.settled.collectAsState()
    val decided by viewModel.decided.collectAsState()
    var editing by remember { mutableStateOf<Finding?>(null) }
    var naming by remember { mutableStateOf(false) }
    var projectPicker by remember { mutableStateOf(false) }
    var composing by remember { mutableStateOf(startComposing) }
    var showShareCircle by remember { mutableStateOf(false) }
    var contactFor by remember { mutableStateOf<WorkPerson?>(null) }
    var showAll by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf<WrapUpSummary?>(null) }
    val context = LocalContext.current
    val hintPrefs = remember { context.getSharedPreferences(HINT_PREFS, Context.MODE_PRIVATE) }
    var hintVisible by remember { mutableStateOf(!hintPrefs.getBoolean(HINT_CHECKED_KEY, false)) }
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val terms = settings.terms

    val live = items
    val shown = if (showAll) live else live.filter { (it.confidence ?: 1f) >= SHOW_CONFIDENCE }
    val hidden = live.size - shown.size
    val decisions = shown.filter { it.kind == FindingKind.DECISION }
    val tasksAll = shown.filter { it.kind == FindingKind.ACTION || it.kind == FindingKind.FOLLOW_UP }
    val myTasks = tasksAll.filter { it.isMine }
    val theirs = tasksAll.filter { !it.isMine }
    val questions = shown.filter { it.kind == FindingKind.QUESTION }
    val unnamed = viewModel.unnamed(speakers)
    val project = notebooks.firstOrNull { it.id == note?.notebookId }
    val keptCount = decided.values.count { it }
    // Keep it moving: updates to work the person already has, proposed after a project meeting.
    val proposedUpdates by viewModel.updates.collectAsState()
    val updatesApplied by viewModel.updatesApplied.collectAsState()
    var updatesOpen by remember { mutableStateOf(false) }
    val updateCount = if (updatesApplied == null) proposedUpdates?.changes?.size ?: 0 else 0

    /** Done: what was saved is summarised, then the ViewModel saves it. Every card was checked by now. */
    fun finish() {
        finished = WrapUpSummary(
            project = project?.name, decisions = decisions.size, myTasks = myTasks.size, theirTasks = theirs.size,
            questions = questions.size, changesConfirmed = changes.count { it.id in confirmed }, changesSuggested = 0
        )
        viewModel.done()
    }

    // Signature moments (Z-16/Z-33): the same ladder as the note screen, crisp in Work. The character stays in
    // the header zone at 48 dp or less and never crosses decisions or tasks; the First Keep plays over the page.
    val noteMoment = com.craftflowtechnologies.meetingmind.feature.moments.rememberNoteMoment(viewModel.meetingId, refreshKey = meeting?.status)
    val momentForm = com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings().value.form
    val createController = com.craftflowtechnologies.meetingmind.feature.create.rememberCreateController()
    val momentTitle = meeting?.title.orEmpty()
    val eyebrow = "Wrap-up" + meeting?.let { m -> " · " + dayLabel(m.createdAt) + " · " + (m.durationMs / 60000).coerceAtLeast(1) + " min" }.orEmpty()

    val usually by androidx.compose.runtime.produceState<Pair<String, String>?>(null, meeting?.id, project?.id) {
        value = meeting?.takeIf { project == null }?.let { viewModel.usualProject(it.title, it.id) }
    }
    val page = WrapUpPage(
        title = momentTitle,
        eyebrow = eyebrow,
        projectLabel = terms.project,
        projectName = project?.name,
        usually = usually,
        people = with,
        keyMoments = keyMoments,
        speakerCount = speakers.size,
        unnamedCount = unnamed.size,
        liveEmpty = live.isEmpty(),
        hintVisible = hintVisible,
        decisions = decisions,
        myTasks = myTasks,
        theirTasks = theirs,
        questions = questions,
        updates = updateCount,
        changes = changes,
        confirmedChanges = confirmed,
        unclear = extras.unclear.filter { it.id !in settled },
        more = extras.more,
        added = added,
        hidden = hidden,
        keepCount = keptCount,
        finished = finished,
        decided = decided
    )
    val actions = WrapUpActions(
        onBack = onNavigateBack,
        onPlay = onPlay,
        onOpenPerson = onOpenPerson,
        onChooseProject = { projectPicker = true },
        onFile = { viewModel.setProject(it) },
        onNameSpeakers = { naming = true },
        onHintDismiss = { hintPrefs.edit().putBoolean(HINT_CHECKED_KEY, true).apply(); hintVisible = false },
        onEdit = { editing = it },
        onDismissFinding = { f ->
            viewModel.dismiss(f)
            scope.launch { if (snackbar.showSnackbar("Removed", "Undo") == SnackbarResult.ActionPerformed) viewModel.undoDismiss() }
        },
        onConfirmChange = { viewModel.confirmChange(it) },
        onUndoChange = { viewModel.undoChange(it) },
        onRejectChange = { viewModel.rejectChange(it) },
        onSettleMine = { s -> viewModel.settle(s.id, Settlement(Direction.MINE)) },
        onSettleTheirs = { s, p -> viewModel.settle(s.id, Settlement(Direction.THEIRS, p)) },
        onDismissSignal = { viewModel.dismissSignal(it) },
        onAddSignal = { viewModel.addSignal(it) },
        onShowAll = { showAll = true },
        onAddTyped = { text, kind -> viewModel.add(text, kind) },
        onShare = { showShareCircle = true },
        onFollowUp = { composing = true },
        onDone = { finish() },
        onReviewFollowUp = { composing = true },
        onReviewUpdates = { updatesOpen = true },
        onClose = { onDone(meeting?.noteId) },
        // Keep and drop go through the ViewModel: a finding is dismissed, a change confirmed or rejected, a signal kept or dismissed.
        onKeepCard = { card ->
            card.change?.let { viewModel.confirmChange(it) }
            if (card.kind == WrapKind.MORE) card.signal?.let { viewModel.addSignal(it.id) }
            viewModel.decide(card.id, true)
        },
        onDropCard = { card ->
            card.finding?.let { viewModel.dismiss(it) }
            card.change?.let { viewModel.rejectChange(it) }
            card.signal?.let { viewModel.dismissSignal(it.id) }
            viewModel.decide(card.id, false)
        },
        onUndoKeep = { card ->
            viewModel.undecide(card.id)
            card.change?.let { viewModel.undoChange(it) }
            if (card.kind == WrapKind.MORE) viewModel.removeSignal(card.id)
        },
        onUndoDrop = { card ->
            viewModel.undecide(card.id)
            if (card.finding != null) viewModel.undoDismiss()
            card.change?.let { viewModel.undoDismissSignal(it.id) }
            card.signal?.let { viewModel.undoDismissSignal(it.id) }
        }
    )

    Box(Modifier.fillMaxSize()) {
    com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.NoteUnveil(
        plan = noteMoment.plan,
        form = momentForm,
        announcement = com.craftflowtechnologies.meetingmind.feature.moments.noteReadyAnnouncement(momentTitle),
        modifier = Modifier.fillMaxSize().background(SurfaceBase),
        key = "unveil:${viewModel.meetingId}",
        titleWords = momentTitle.split(' ').count { it.isNotBlank() }.coerceAtLeast(1)
    ) {
        val status: @androidx.compose.runtime.Composable () -> Unit = {
            com.craftflowtechnologies.meetingmind.feature.moments.NoteStatus(
                outcome = noteMoment.facts?.outcome,
                onRetry = { onPlay(null) }, onRedoOnline = { onPlay(null) }, onPlay = { onPlay(null) }
            )
        }
        // The same wrap-up, one card at a time, where the phone can draw its small world.
        if (com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable()) {
            com.craftflowtechnologies.meetingmind.feature.work.room.RoomWrapUp(page, actions, snackbar, status = status)
        } else {
            WrapUpContent(
                page = page,
                actions = actions,
                snackbar = snackbar,
                listState = listState,
                headerModifier = Modifier.momentLayer(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.StageTarget.HEADER),
                bodyModifier = Modifier.momentLayer(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.StageTarget.BODY, 0),
                statusSlot = status
            )
        }
    }
    com.craftflowtechnologies.meetingmind.feature.moments.NoteFirstKeep(
        state = noteMoment,
        meta = meeting?.let { m -> dayLabel(m.createdAt) + " · " + (m.durationMs / 60000).coerceAtLeast(1) + " min" }.orEmpty(),
        keyPoints = (decisions + tasksAll).map { it.text }.filter { it.isNotBlank() },
        actionCount = tasksAll.size,
        onShare = {
            createController.open(com.craftflowtechnologies.meetingmind.core.create.CreateSeed(com.craftflowtechnologies.meetingmind.core.create.CreateSourceKind.SELECTED_TEXT, text = momentTitle))
        }
    )
    }
    com.craftflowtechnologies.meetingmind.feature.create.CreateHost(createController)

    proposedUpdates?.let { set ->
        if (updatesOpen) ChangeSetReviewSheet(
            title = "Zuri suggests ${set.changes.size} ${if (set.changes.size == 1) "update" else "updates"}",
            set = set,
            appliedCount = updatesApplied,
            onApply = { ids -> viewModel.applyUpdates(ids) },
            onUndo = { viewModel.undoUpdates() },
            onDismiss = { updatesOpen = false }
        )
    }

    editing?.let { current ->
        val i = items.firstOrNull { it.id == current.id } ?: current
        WrapUpEditSheet(
            f = i, owners = ownerChoices(speakers, self?.name), onDismiss = { editing = null },
            onText = { viewModel.setText(i, it) }, onKind = { viewModel.setKind(i, it) }, onOwner = { viewModel.setOwner(i, it) },
            onDue = { viewModel.setDue(i, it) }, onAnswer = { viewModel.setAnswer(i, it) },
            onDelete = { editing = null; viewModel.dismiss(i) }, onPlay = { onPlay(i.startMs) },
            meetingId = meeting?.id
        )
    }
    LaunchedEffect(naming) { if (naming) viewModel.loadVoiceHints() }
    val voiceHints by viewModel.voiceHints.collectAsState()
    if (naming) NameSpeakersSheet(speakers, with.map { it.name }, voiceHints, onDismiss = { naming = false },
        onRename = { s, n -> viewModel.renameSpeaker(s, n) }, onMe = { viewModel.speakerIsMe(it) }, onPlay = onPlay)
    if (projectPicker) {
        ModalBottomSheet(onDismissRequest = { projectPicker = false }, containerColor = SurfaceBase) {
            var name by remember { mutableStateOf("") }
            Column(Modifier.navigationBarsPadding().padding(horizontal = MM.space.l).padding(bottom = MM.space.l)) {
                Text("File under a ${terms.project.lowercase()}", style = MM.type.heading, color = MM.colors.ink)
                FlowRow(Modifier.padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                    notebooks.forEach { nb -> Chip(nb.name + if (nb.confidential) " · confidential" else "", nb.id == note?.notebookId) { viewModel.setProject(nb.id); projectPicker = false } }
                    if (note?.notebookId != null) Chip("None") { viewModel.setProject(null); projectPicker = false }
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, placeholder = { Text("New ${terms.project.lowercase()}") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = MM.space.m),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    trailingIcon = { if (name.isNotBlank()) TextButton(onClick = { viewModel.newProject(name); projectPicker = false }) { Text("Create") } }
                )
                if (settings.keepOnDevice) Text("New ${terms.projects.lowercase()} are confidential: their recordings stay on this phone.", style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(top = MM.space.xs))
            }
        }
    }
    if (composing) FollowUpSheet(
        title = "Follow-up", recipients = with, settings = settings,
        compose = { c, t, l -> composeFollowUp(meeting?.title.orEmpty(), meeting?.createdAt, items, with, self?.name, settings, c, t, l) },
        onDismiss = { composing = false },
        onSent = { c -> viewModel.markSent(c); composing = false; onDone(meeting?.noteId) },
        onAddContact = { contactFor = it }
    )
    contactFor?.let { p -> ContactDialog(p, onDismiss = { contactFor = null }) { e, ph -> viewModel.addContact(p, e, ph); contactFor = null } }
    if (showShareCircle) {
        ShareToCircleSheet(
            meetingTitle = meeting?.title ?: "Meeting",
            summary = note?.plainText,
            decisions = decisions,
            tasks = tasksAll,
            meetingId = viewModel.meetingId,
            onDismiss = { showShareCircle = false },
            onNavigateCreateCircle = onStartCircle,
            onShared = { circleName, count ->
                scope.launch {
                    snackbar.showSnackbar("Shared $count items to $circleName")
                }
            }
        )
    }
}

/** What the Wrap-up shows, as plain data, so the layout can be rendered without the database. */
internal data class WrapUpPage(
    val title: String,
    /** Keep it moving: updates Zuri proposed and nobody has applied yet. */
    val updates: Int = 0,
    val eyebrow: String,
    val projectLabel: String,
    val projectName: String?,
    /** Where the last ones with this name went, when this one is in no project yet: its id and name. */
    val usually: Pair<String, String>? = null,
    val people: List<WorkPerson>,
    val keyMoments: List<Long>,
    val speakerCount: Int,
    val unnamedCount: Int,
    val liveEmpty: Boolean,
    val hintVisible: Boolean,
    val decisions: List<Finding>,
    val myTasks: List<Finding>,
    val theirTasks: List<Finding>,
    val questions: List<Finding>,
    val changes: List<ChangeProposal>,
    val confirmedChanges: Set<String>,
    val unclear: List<SignalView>,
    val more: List<SignalView>,
    val added: Set<String>,
    val hidden: Int,
    val keepCount: Int,
    val finished: WrapUpSummary?,
    /** The deck's choices so far, by card id: true kept, false dropped. */
    val decided: Map<String, Boolean> = emptyMap()
)

/** What the Wrap-up does when the person acts. Each callback is one tap's worth of change. */
internal class WrapUpActions(
    val onBack: () -> Unit,
    val onReviewUpdates: () -> Unit = {},
    val onPlay: (Long?) -> Unit,
    val onOpenPerson: (String) -> Unit,
    val onChooseProject: () -> Unit,
    val onNameSpeakers: () -> Unit,
    val onFile: (String) -> Unit = {},
    val onHintDismiss: () -> Unit,
    val onEdit: (Finding) -> Unit,
    val onDismissFinding: (Finding) -> Unit,
    val onConfirmChange: (ChangeProposal) -> Unit,
    val onUndoChange: (ChangeProposal) -> Unit,
    val onRejectChange: (ChangeProposal) -> Unit,
    val onSettleMine: (SignalView) -> Unit,
    val onSettleTheirs: (SignalView, String?) -> Unit,
    val onDismissSignal: (String) -> Unit,
    val onAddSignal: (String) -> Unit,
    val onShowAll: () -> Unit,
    val onAddTyped: (String, FindingKind) -> Unit,
    val onShare: () -> Unit,
    val onFollowUp: () -> Unit,
    val onDone: () -> Unit,
    val onReviewFollowUp: () -> Unit,
    val onClose: () -> Unit,
    /** The deck: keep a card, drop a card, and take back the last keep or drop. */
    val onKeepCard: (WrapCard) -> Unit = {},
    val onDropCard: (WrapCard) -> Unit = {},
    val onUndoKeep: (WrapCard) -> Unit = {},
    val onUndoDrop: (WrapCard) -> Unit = {}
)

/** The chip for speakers: how many there are, and whether any still need a name. */
private fun speakerChipLabel(page: WrapUpPage): String {
    val who = if (page.speakerCount == 1) "1 speaker" else "${page.speakerCount} speakers"
    return if (page.unnamedCount > 0) "$who · ${page.unnamedCount} not named · Name them" else "$who · all named"
}

/**
 * The Wrap-up's layout: the header with back, the meeting, Share and Follow-up; the chips for project, speakers,
 * people and key moments; the progress bar; the deck with its round buttons; then the add field. Once every card is
 * checked, Done saves, and the done state shows what went where (see [AliveWrapDone]).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun WrapUpContent(
    page: WrapUpPage,
    actions: WrapUpActions,
    snackbar: SnackbarHostState,
    @Suppress("UNUSED_PARAMETER") listState: LazyListState = rememberLazyListState(),
    headerModifier: Modifier = Modifier,
    bodyModifier: Modifier = Modifier,
    statusSlot: @Composable () -> Unit = {}
) {
    val c = MM.colors
    val cards = wrapCardsOf(page)
    val byId = cards.associateBy { it.id }
    val decided = page.decided
    // The order the cards came up in. A card drops out when it is decided, so the deck always shows the next one.
    val deckOrder = remember { mutableStateListOf<String>() }
    val known = remember { mutableStateMapOf<String, WrapCard>() }
    var restoreAt by remember { mutableStateOf<Int?>(null) }
    var lastChoice by remember { mutableStateOf<WrapChoice?>(null) }
    var settling by remember { mutableStateOf<WrapCard?>(null) }
    var adding by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    // New cards join the end of the deck, or where an undone drop sat.
    LaunchedEffect(cards) {
        cards.forEach { known[it.id] = it }
        val fresh = cards.map { it.id }.filter { it !in deckOrder }
        if (fresh.isNotEmpty()) {
            deckOrder.addAll((restoreAt ?: deckOrder.size).coerceIn(0, deckOrder.size), fresh)
            restoreAt = null
        }
    }

    val order = deckOrder.toList() + cards.map { it.id }.filter { it !in deckOrder }
    val queue = order.filter { it !in decided }.mapNotNull { byId[it] }
    val current = queue.firstOrNull()
    val all = order.filter { it in decided || it in byId }
    val doneCount = all.count { it in decided }
    val kept = decided.values.count { it }
    val dropped = decided.values.count { !it }
    val undoable = lastChoice?.let { it.keep || it.card.undoableDrop } ?: false

    val kindColors = HashMap<WrapKind, Color>()
    WrapKind.entries.forEach { kindColors[it] = wrapKindColor(it) }
    val segments = all.map { id ->
        val base = (byId[id] ?: known[id])?.kind?.let { kindColors[it] } ?: c.line
        when (decided[id]) {
            true -> base
            false -> c.line
            null -> base.copy(alpha = if (id == current?.id) 0.55f else 0.22f)
        }
    }
    val progressLine = when {
        current != null -> "Checking ${doneCount + 1} of ${all.size}"
        all.isNotEmpty() -> "All ${all.size} checked"
        else -> ""
    }

    fun undo() {
        val choice = lastChoice ?: return
        lastChoice = null
        if (choice.keep) {
            actions.onUndoKeep(choice.card)
        } else {
            deckOrder.remove(choice.card.id)
            restoreAt = choice.index
            actions.onUndoDrop(choice.card)
        }
    }

    fun decide(card: WrapCard, keep: Boolean) {
        lastChoice = WrapChoice(card, keep, deckOrder.indexOf(card.id).coerceAtLeast(0))
        if (keep) actions.onKeepCard(card) else actions.onDropCard(card)
        // A dropped change or signal offers Undo in the snackbar. Only the latest choice can be undone from here.
        if (!keep && (card.change != null || card.signal != null)) scope.launch {
            if (snackbar.showSnackbar("Removed", "Undo") == SnackbarResult.ActionPerformed && lastChoice?.card?.id == card.id) undo()
        }
    }

    fun fix(card: WrapCard) {
        val f = card.finding
        if (f != null) actions.onEdit(f) else if (card.kind == WrapKind.UNCLEAR) settling = card
    }

    fun submit() {
        val text = adding.trim()
        if (text.isEmpty()) return
        val kind = if (text.endsWith("?")) FindingKind.QUESTION else FindingKind.ACTION
        actions.onAddTyped(text, kind)
        adding = ""
    }

    Scaffold(containerColor = Color.Transparent, snackbarHost = { AliveSnackbarHost(snackbar) }) { padding ->
        val done = page.finished
        if (done != null) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                AliveWrapDone(
                    summary = done,
                    onBack = actions.onBack,
                    onShare = actions.onShare,
                    onReview = actions.onReviewFollowUp,
                    onClose = actions.onClose,
                    headerModifier = headerModifier
                )
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = actions.onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = c.ink) }
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp).then(headerModifier)) {
                        AliveEyebrow(page.eyebrow, color = c.accent)
                        AliveTitle(page.title, size = 22, modifier = Modifier.padding(top = 2.dp).semantics { heading() })
                    }
                    IconButton(onClick = actions.onShare) { Icon(Icons.Rounded.Groups, "Share to a team circle", tint = c.ink) }
                    IconButton(onClick = actions.onFollowUp) { Icon(Icons.AutoMirrored.Filled.Send, "Follow-up", tint = c.ink) }
                    com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK, tint = c.ink)
                }
                statusSlot()
                AliveChipRow(modifier = Modifier.padding(top = 10.dp)) {
                    AliveChip(
                        label = page.projectName?.let { "$it · Change" } ?: "Choose a ${page.projectLabel.lowercase()}",
                        onClick = actions.onChooseProject,
                        icon = Icons.Outlined.Folder
                    )
                    if (page.updates > 0) AliveChip(
                        label = "Zuri suggests ${page.updates} ${if (page.updates == 1) "update" else "updates"}",
                        onClick = actions.onReviewUpdates,
                        icon = Icons.Outlined.SwapHoriz
                    )
                    if (page.speakerCount > 0) AliveChip(label = speakerChipLabel(page), onClick = actions.onNameSpeakers)
                    page.people.forEach { p -> AliveChip(label = p.name, onClick = { actions.onOpenPerson(p.id) }) }
                    page.keyMoments.forEach { at ->
                        AliveChip(label = formatTime(at), onClick = { actions.onPlay(at) }, icon = Icons.Outlined.Star)
                    }
                }
                AliveWrapProgress(
                    segments = segments,
                    line = progressLine,
                    kept = kept,
                    dropped = dropped,
                    undoEnabled = undoable,
                    onUndo = { undo() },
                    modifier = Modifier.padding(top = 14.dp)
                )
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).then(bodyModifier)) {
                    if (current != null) {
                        AliveWrapDeckArea(
                            queue = queue,
                            firstPosition = doneCount + 1,
                            total = all.size,
                            onKeep = { decide(it, true) },
                            onDrop = { decide(it, false) },
                            onFix = { fix(it) },
                            onPlay = actions.onPlay,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (all.isNotEmpty()) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            AliveEmpty(
                                title = "All checked",
                                line = "$kept ${if (kept == 1) "thing" else "things"} go into ${page.projectName ?: "your records"}, each linked to its moment." +
                                    if (dropped > 0) " $dropped dropped." else "",
                                state = CompanionState.CELEBRATING
                            )
                            AlivePrimaryButton("Done · save $kept", onClick = actions.onDone, modifier = Modifier.fillMaxWidth())
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            AliveEmpty(
                                title = "Nothing to check",
                                line = if (page.liveEmpty) "Nothing to confirm from this recording. Add anything you want to remember below, or tap Done."
                                else "Everything here is checked.",
                                state = CompanionState.IDLE
                            )
                            AlivePrimaryButton("Done · save $kept", onClick = actions.onDone, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                if (page.hintVisible && current != null) HintRow(onDismiss = actions.onHintDismiss)
                if (page.hidden > 0) {
                    TextAction("+ ${page.hidden} more found, less certain", onClick = actions.onShowAll, modifier = Modifier.padding(horizontal = 16.dp))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = adding, onValueChange = { adding = it },
                        placeholder = { Text("Add something it missed… end with ? for a question") },
                        singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() })
                    )
                    AliveRowAction("Add", onClick = { submit() }, modifier = Modifier.padding(start = 8.dp), filled = true)
                }
            }
        }
    }

    settling?.let { card ->
        val s = card.signal
        if (s != null) WrapSettleSheet(
            signal = s,
            people = page.people,
            onMine = { actions.onSettleMine(s); actions.onKeepCard(card); settling = null },
            onTheirs = { id -> actions.onSettleTheirs(s, id); actions.onKeepCard(card); settling = null },
            onDrop = { actions.onDropCard(card); settling = null },
            onDismiss = { settling = null }
        )
    }
}

/** The quiet hint above the deck. Dismissing it is remembered. */
@Composable
private fun HintRow(onDismiss: () -> Unit) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().padding(start = MM.space.l, end = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Info, null, tint = c.inkMuted, modifier = Modifier.size(MMSize.iconSmall))
        Spacer(Modifier.width(MM.space.s))
        Text("Swipe right to keep, left to drop. Nothing is saved until Done.", style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.weight(1f))
        IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Hide this tip", tint = c.inkMuted) }
    }
}

/** Names speakers. A name typed here becomes the person everywhere: their tasks, the summary and
 * the note update as it's saved (PLAN_PROFESSIONAL.md §5.5). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun NameSpeakersSheet(
    speakers: List<Speaker>,
    suggestions: List<String>,
    /** Speaker id → a name whose voice matches (on-device only). Shown as "Is this …?"; pre-fills the field, saves nothing. */
    voiceHints: Map<String, String>,
    onDismiss: () -> Unit,
    onRename: (Speaker, String) -> Unit,
    onMe: (Speaker) -> Unit,
    onPlay: (Long?) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(start = MM.space.l, end = MM.space.l, bottom = MM.space.xl)) {
            item {
                Text("Who's speaking?", style = MM.type.heading, color = MM.colors.ink)
                Text("Names update everywhere: tasks, the summary and the note.", style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.padding(top = MM.space.xs, bottom = MM.space.s))
            }
            items(speakers, key = { it.id }) { s ->
                var text by remember(s.id, s.customName) { mutableStateOf(if (com.craftflowtechnologies.meetingmind.core.work.SpeakerNames.isGenericLabel(s.customName)) "" else s.customName) }
                Column(Modifier.padding(vertical = MM.space.s)) {
                    Text(s.originalLabel, style = MM.type.caption, color = MM.colors.inkMuted)
                    OutlinedTextField(
                        value = text, onValueChange = { text = it }, placeholder = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onRename(s, text) }),
                        trailingIcon = { if (text.isNotBlank() && text != s.customName) TextButton(onClick = { onRename(s, text) }) { Text("Save") } }
                    )
                    FlowRow(Modifier.padding(top = MM.space.xs), horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                        Chip("That's me", color = Accent) { onMe(s) }
                        voiceHints[s.id]?.takeIf { text.isEmpty() }?.let { hint -> Chip("Is this $hint?") { text = hint } }
                        suggestions.distinct().filter { !it.equals(s.customName, true) }.take(5).forEach { n -> Chip(n) { text = n; onRename(s, n) } }
                    }
                }
            }
        }
    }
}

/** Fix on an unclear promise: who owes it. Choosing one keeps the card; the promise is then saved with that owner. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WrapSettleSheet(
    signal: SignalView,
    people: List<WorkPerson>,
    onMine: () -> Unit,
    onTheirs: (String?) -> Unit,
    onDrop: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MM.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(bottom = MM.space.l).navigationBarsPadding()) {
            Text(signal.text, style = MM.type.heading, color = c.ink)
            Text("Who owes this, and when? It wasn't clear.", style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = MM.space.xs))
            FlowRow(Modifier.padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                Chip("I owe it") { onMine() }
                people.take(3).forEach { p -> Chip("${p.firstName} owes it") { onTheirs(p.id) } }
                if (people.isEmpty()) Chip("They owe it") { onTheirs(null) }
                Chip("Dismiss") { onDrop() }
            }
        }
    }
}

/** The types a finding can be, in the edit sheet. Risk is not offered: the Wrap-up has no risk kind yet. */
private enum class WrapType(val label: String) { TASK("Your task"), WAITING("Waiting on"), DECISION("Decision"), QUESTION("Question") }

private fun wrapTypeOf(f: Finding): WrapType = when (f.kind) {
    FindingKind.DECISION -> WrapType.DECISION
    FindingKind.QUESTION -> WrapType.QUESTION
    FindingKind.ACTION, FindingKind.FOLLOW_UP -> if (f.isMine) WrapType.TASK else WrapType.WAITING
}

/**
 * Edits one finding in the Wrap-up: its words, what it is ("This is a…"), who owes it, when it's due,
 * and the moment it was said. One change per tap: a type change is applied on its own, and the owner is
 * set on the next tap, once the finding is a task.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WrapUpEditSheet(
    f: Finding,
    owners: List<OwnerChoice>,
    onDismiss: () -> Unit,
    onText: (String) -> Unit,
    onKind: (FindingKind) -> Unit,
    onOwner: (OwnerChoice?) -> Unit,
    onDue: (String?) -> Unit,
    onAnswer: (String) -> Unit,
    onDelete: () -> Unit,
    onPlay: () -> Unit,
    meetingId: String? = null
) {
    var text by remember(f.id) { mutableStateOf(f.text) }
    var typedOwner by remember(f.id) { mutableStateOf("") }
    var answer by remember(f.id) { mutableStateOf(f.answer.orEmpty()) }
    val type = wrapTypeOf(f)
    val me = owners.firstOrNull { it.isSelf }
    val c = MM.colors

    fun applyType(t: WrapType) {
        when (t) {
            WrapType.DECISION -> if (f.kind != FindingKind.DECISION) onKind(FindingKind.DECISION)
            WrapType.QUESTION -> if (f.kind != FindingKind.QUESTION) onKind(FindingKind.QUESTION)
            WrapType.TASK -> when {
                f.kind != FindingKind.ACTION && f.kind != FindingKind.FOLLOW_UP -> onKind(FindingKind.ACTION)
                !f.isMine -> me?.let { onOwner(it) }
            }
            // Waiting on needs a person: the kind changes now, and the owner is picked below.
            WrapType.WAITING -> if (f.kind != FindingKind.ACTION) onKind(FindingKind.ACTION)
        }
    }

    ModalBottomSheet(onDismissRequest = { if (text != f.text) onText(text); onDismiss() }, containerColor = SurfaceBase) {
        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(bottom = MM.space.l).navigationBarsPadding()) {
            Text("Edit finding", style = MM.type.caption, color = c.inkMuted, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth().padding(top = MM.space.s), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

            WrapLabel("This is a…")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                WrapType.entries.forEach { t -> Chip(t.label, type == t, Ink) { applyType(t) } }
            }

            if (f.kind == FindingKind.ACTION || f.kind == FindingKind.FOLLOW_UP) {
                WrapLabel(if (type == WrapType.WAITING) "Who owes it" else "Who")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                    owners.filter { !it.isSelf }.forEach { o ->
                        val selected = o.speakerId != null && o.speakerId == f.ownerSpeakerId
                        Chip(o.label, selected) { onOwner(o) }
                    }
                    Chip("Nobody yet", !f.hasOwner) { onOwner(null) }
                }
                OutlinedTextField(
                    typedOwner, { typedOwner = it }, placeholder = { Text("Someone else: type a name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = MM.space.s), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    trailingIcon = { if (typedOwner.isNotBlank()) TextButton(onClick = { onOwner(OwnerChoice(typedOwner.trim(), name = typedOwner.trim())); typedOwner = "" }) { Text("Set") } }
                )

                WrapLabel("When")
                val now = System.currentTimeMillis()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                    listOf("Today" to "today", "Tomorrow" to "tomorrow", "Friday" to "Friday", "Next week" to "next week").forEach { (label, words) ->
                        val at = DueDates.parse(words, now)
                        Chip(label, at != null && at == f.dueAt) { onDue(words) }
                    }
                    Chip("No date", f.dueAt == null && f.dueText == null) { onDue(null) }
                }
                f.dueText?.takeIf { it.isNotBlank() }?.let { Text("Said: “$it”", style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = MM.space.xs)) }
            }

            if (f.kind == FindingKind.QUESTION) {
                OutlinedTextField(
                    answer, { answer = it }, label = { Text("Answer, if you have it") }, modifier = Modifier.fillMaxWidth().padding(top = MM.space.m),
                    trailingIcon = { if (answer.isNotBlank() && answer != f.answer) TextButton(onClick = { onAnswer(answer) }) { Text("Save") } }
                )
            }

            f.startMs?.takeIf { it > 0L }?.let { ms ->
                WrapLabel("Source")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SourceChip(label = formatTime(ms), onClick = onPlay)
                    Text("  Plays the moment it was said", style = MM.type.caption, color = c.inkMuted)
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = MM.space.l), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = MMSize.minTouch)) { Text("Dismiss", color = c.danger) }
                // Play's AI-content policy: a finding the AI wrote can be reported.
                com.craftflowtechnologies.meetingmind.core.aireport.ReportAiAction(source = {
                    com.craftflowtechnologies.meetingmind.core.aireport.AiReportSource(
                        com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.WORK_PULSE, f.text, meetingId = meetingId
                    )
                })
                Spacer(Modifier.weight(1f))
                PrimaryButton("Save", onClick = { if (text != f.text) onText(text); onDismiss() })
            }
        }
    }
}

@Composable
private fun WrapLabel(text: String) {
    Text(text.uppercase(), style = MM.type.overline, color = MM.colors.inkMuted, modifier = Modifier.padding(top = MM.space.m, bottom = MM.space.xs))
}

/** What a finished Wrap-up saved, shown on the done state (spec §6: "what went where"). */
internal data class WrapUpSummary(
    val project: String?,
    val decisions: Int,
    val myTasks: Int,
    val theirTasks: Int,
    val questions: Int,
    val changesConfirmed: Int,
    val changesSuggested: Int
)

/**
 * The follow-up written from what was confirmed in this Wrap-up. Same content as the Wrap-up's own
 * follow-up, with the length passed through (the ViewModel's version has no length).
 */
private fun composeFollowUp(
    meetingTitle: String,
    meetingAt: Long?,
    findings: List<Finding>,
    recipients: List<WorkPerson>,
    selfName: String?,
    settings: com.craftflowtechnologies.meetingmind.core.work.WorkSettings,
    channel: com.craftflowtechnologies.meetingmind.core.work.Channel,
    tone: com.craftflowtechnologies.meetingmind.core.work.Tone,
    length: com.craftflowtechnologies.meetingmind.core.work.FollowUpLength
): com.craftflowtechnologies.meetingmind.core.work.OutgoingMessage {
    fun line(f: Finding) = com.craftflowtechnologies.meetingmind.core.work.FollowUpLine(f.text, f.ownerName, f.dueAt, f.dueText)
    val tasks = findings.filter { it.kind == FindingKind.ACTION || it.kind == FindingKind.FOLLOW_UP }
    return com.craftflowtechnologies.meetingmind.core.work.FollowUpWriter.compose(
        com.craftflowtechnologies.meetingmind.core.work.FollowUpWriter.Input(
            meetingTitle = meetingTitle,
            meetingAt = meetingAt ?: System.currentTimeMillis(),
            recipients = recipients,
            decisions = findings.filter { it.kind == FindingKind.DECISION }.map(::line),
            myTasks = tasks.filter { it.isMine }.map(::line),
            theirTasks = tasks.filter { !it.isMine }.map(::line),
            questions = findings.filter { it.kind == FindingKind.QUESTION }.map(::line),
            senderName = selfName?.takeIf { it != "Me" },
            settings = settings,
            tone = tone,
            length = length
        ),
        channel
    )
}
