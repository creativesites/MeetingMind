@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.craftflowtechnologies.meetingmind.feature.work

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.model.Speaker
import com.craftflowtechnologies.meetingmind.core.work.ChangeProposal
import com.craftflowtechnologies.meetingmind.core.work.DueDates
import com.craftflowtechnologies.meetingmind.core.work.Finding
import com.craftflowtechnologies.meetingmind.core.work.FindingKind
import com.craftflowtechnologies.meetingmind.core.work.SignalView
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.core.ui.work.SourceChip
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import kotlinx.coroutines.launch
import com.craftflowtechnologies.meetingmind.feature.work.changes.ChangeSetReviewSheet

/** Findings below this confidence wait behind "N more found" (PLAN_PROFESSIONAL.md §1, principle 5). */
private const val SHOW_CONFIDENCE = 0.5f

/** Preference file and key for the dismissed "Everything is checked" hint. */
private const val HINT_PREFS = "work_wrapup"
private const val HINT_CHECKED_KEY = "checked_hint_dismissed"

/**
 * The Wrap-up (docs/PLAN_PROFESSIONAL.md §4.3). Everything found is already checked; swipe away
 * what's wrong, tap to fix, then send the follow-up. Nothing is lost if the person skips it: items
 * stay, marked unreviewed.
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
    var editing by remember { mutableStateOf<Finding?>(null) }
    var naming by remember { mutableStateOf(false) }
    var projectPicker by remember { mutableStateOf(false) }
    var composing by remember { mutableStateOf(startComposing) }
    var showShareCircle by remember { mutableStateOf(false) }
    var contactFor by remember { mutableStateOf<WorkPerson?>(null) }
    var showAll by remember { mutableStateOf(false) }
    var checkSheet by remember { mutableStateOf(false) }
    var warned by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf<WrapUpSummary?>(null) }
    val context = LocalContext.current
    val hintPrefs = remember { context.getSharedPreferences(HINT_PREFS, Context.MODE_PRIVATE) }
    var hintVisible by remember { mutableStateOf(!hintPrefs.getBoolean(HINT_CHECKED_KEY, false)) }
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val terms = settings.terms
    val selfId = self?.id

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
    val pendingChanges = changes.filter { it.id !in confirmed }
    val keepCount = tasksAll.size + decisions.size + questions.size
    val proposedUpdates by viewModel.updates.collectAsState()
    val updatesApplied by viewModel.updatesApplied.collectAsState()
    var updatesOpen by remember { mutableStateOf(false) }
    val updateCount = if (updatesApplied == null) proposedUpdates?.changes?.size ?: 0 else 0

    fun finish(confirmAll: Boolean) {
        checkSheet = false
        if (confirmAll) pendingChanges.forEach { viewModel.confirmChange(it) }
        val unconfirmed = if (confirmAll) 0 else pendingChanges.size
        finished = WrapUpSummary(
            project = project?.name, decisions = decisions.size, myTasks = myTasks.size, theirTasks = theirs.size,
            questions = questions.size, changesConfirmed = changes.size - unconfirmed, changesSuggested = unconfirmed
        )
        viewModel.done()
    }
    /** Done with unconfirmed changes asks once (spec §6 Wrap-up); the second Done saves them as suggested. */
    fun attemptDone() {
        if (pendingChanges.isNotEmpty() && !warned) { warned = true; checkSheet = true; return }
        finish(confirmAll = false)
    }

    // Signature moments (Z-16/Z-33): the same ladder as the note screen, crisp in Work. The character stays in
    // the header zone at 48 dp or less and never crosses decisions or tasks; the First Keep plays over the page.
    val noteMoment = com.craftflowtechnologies.meetingmind.feature.moments.rememberNoteMoment(viewModel.meetingId, refreshKey = meeting?.status)
    val momentForm = com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings().value.form
    val createController = com.craftflowtechnologies.meetingmind.feature.create.rememberCreateController()
    val momentTitle = meeting?.title.orEmpty()
    val eyebrow = "Wrap-up" + meeting?.let { m -> " · " + dayLabel(m.createdAt) + " · " + (m.durationMs / 60000).coerceAtLeast(1) + " min" }.orEmpty()

    val page = WrapUpPage(
        title = momentTitle,
        eyebrow = eyebrow,
        projectLabel = terms.project,
        projectName = project?.name,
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
        changes = changes,
        updates = updateCount,
        confirmedChanges = confirmed,
        unclear = extras.unclear.filter { it.id !in settled },
        more = extras.more,
        added = added,
        hidden = hidden,
        keepCount = keepCount,
        finished = finished
    )
    val actions = WrapUpActions(
        onBack = onNavigateBack,
        onPlay = onPlay,
        onOpenPerson = onOpenPerson,
        onChooseProject = { projectPicker = true },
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
        onSettleMine = { s -> viewModel.settle(s.id, com.craftflowtechnologies.meetingmind.core.work.Settlement(com.craftflowtechnologies.meetingmind.core.work.Direction.MINE)) },
        onSettleTheirs = { s, p -> viewModel.settle(s.id, com.craftflowtechnologies.meetingmind.core.work.Settlement(com.craftflowtechnologies.meetingmind.core.work.Direction.THEIRS, p)) },
        onDismissSignal = { viewModel.dismissSignal(it) },
        onAddSignal = { viewModel.addSignal(it) },
        onShowAll = { showAll = true },
        onAddTyped = { text, kind -> viewModel.add(text, kind) },
        onShare = { showShareCircle = true },
        onFollowUp = { composing = true },
        onDone = { attemptDone() },
        onReviewFollowUp = { composing = true },
        onReviewUpdates = { updatesOpen = true },
        onClose = { onDone(meeting?.noteId) }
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
        WrapUpContent(
            page = page,
            actions = actions,
            snackbar = snackbar,
            listState = listState,
            headerModifier = Modifier.momentLayer(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.StageTarget.HEADER),
            bodyModifier = Modifier.momentLayer(com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.StageTarget.BODY, 0),
            statusSlot = {
                com.craftflowtechnologies.meetingmind.feature.moments.NoteStatus(
                    outcome = noteMoment.facts?.outcome,
                    onRetry = { onPlay(null) }, onRedoOnline = { onPlay(null) }, onPlay = { onPlay(null) }
                )
            }
        )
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
    if (checkSheet) WrapUpCheckSheet(
        pending = pendingChanges,
        onCheck = { checkSheet = false },
        onConfirmAll = { finish(confirmAll = true) },
        onDismiss = { checkSheet = false }
    )
    if (naming) NameSpeakersSheet(speakers, with.map { it.name }, onDismiss = { naming = false },
        onRename = { s, n -> viewModel.renameSpeaker(s, n) }, onMe = { viewModel.speakerIsMe(it) }, onPlay = onPlay)
    if (projectPicker) {
        ModalBottomSheet(onDismissRequest = { projectPicker = false }, containerColor = SurfaceBase) {
            var name by remember { mutableStateOf("") }
            Column(Modifier.navigationBarsPadding().padding(horizontal = MM.space.l).padding(bottom = MM.space.l)) {
                Text("File under a ${terms.project.lowercase()}", style = MM.type.heading, color = MM.colors.ink)
                FlowRow(Modifier.padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                    notebooks.forEach { nb -> Chip(nb.name + if (nb.confidential) " 🔒" else "", nb.id == note?.notebookId) { viewModel.setProject(nb.id); projectPicker = false } }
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
    val finished: WrapUpSummary?
)

/** What the Wrap-up does when the person acts. Each callback is one tap's worth of change. */
internal class WrapUpActions(
    val onBack: () -> Unit,
    val onReviewUpdates: () -> Unit = {},
    val onPlay: (Long?) -> Unit,
    val onOpenPerson: (String) -> Unit,
    val onChooseProject: () -> Unit,
    val onNameSpeakers: () -> Unit,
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
    val onClose: () -> Unit
)

/**
 * The Wrap-up's layout: a top bar with back, the eyebrow and title, a count strip that scrolls to each
 * section, the people and project card, then the sections, and a bottom bar with the actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun WrapUpContent(
    page: WrapUpPage,
    actions: WrapUpActions,
    snackbar: SnackbarHostState,
    listState: LazyListState = rememberLazyListState(),
    headerModifier: Modifier = Modifier,
    bodyModifier: Modifier = Modifier,
    statusSlot: @Composable () -> Unit = {}
) {
    val c = MM.colors
    val decisionTint = DecisionTint
    val questionTint = QuestionTint
    val scope = rememberCoroutineScope()
    var moreOpen by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf("") }
    val live = page.finished == null

    // Item positions for the count strip. The list emits its items in exactly this order.
    var next = if (page.finished != null) 2 else 1
    fun place(show: Boolean, count: Int): Int { val at = next; if (show) next += 1 + count; return at }
    val changesAt = place(live && page.changes.isNotEmpty(), page.changes.size)
    val decisionsAt = place(live && page.decisions.isNotEmpty(), page.decisions.size)
    val myAt = place(live && page.myTasks.isNotEmpty(), page.myTasks.size)
    val theirAt = place(live && page.theirTasks.isNotEmpty(), page.theirTasks.size)
    val questionsAt = place(live && page.questions.isNotEmpty(), page.questions.size)
    val unclearAt = place(page.unclear.isNotEmpty(), page.unclear.size)

    val pills = buildList {
        if (live) {
            if (page.decisions.isNotEmpty()) add(Pill(plural(page.decisions.size, "decision"), decisionsAt))
            if (page.myTasks.isNotEmpty()) add(Pill("${page.myTasks.size} for you", myAt))
            if (page.theirTasks.isNotEmpty()) add(Pill("${page.theirTasks.size} waiting", theirAt))
            if (page.questions.isNotEmpty()) add(Pill(plural(page.questions.size, "question"), questionsAt))
            if (page.changes.isNotEmpty()) add(Pill(plural(page.changes.size, "change"), changesAt))
        }
        if (page.unclear.isNotEmpty()) add(Pill("${page.unclear.size} unclear", unclearAt))
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { WrapUpBottomBar(page, actions) }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = MM.space.xxl)
        ) {
            item(key = "top") {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = MM.space.xs, top = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = actions.onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = c.ink) }
                }
                Column(Modifier.padding(horizontal = MM.space.l).then(headerModifier)) {
                    Text(page.eyebrow, style = MM.type.caption, color = c.inkSecondary)
                    Text(page.title, style = MM.type.title, color = c.ink, modifier = Modifier.padding(top = MM.space.xs).semantics { heading() })
                }
                statusSlot()
                if (pills.isNotEmpty()) {
                    // One row that scrolls sideways, so the pills never wrap onto a second line.
                    Row(
                        Modifier.fillMaxWidth().padding(top = MM.space.m).horizontalScroll(rememberScrollState()).padding(horizontal = MM.space.l),
                        horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalAlignment = Alignment.CenterVertically
                    ) {
                        pills.forEach { p -> CountPill(p.label) { scope.launch { listState.animateScrollToItem(p.at) } } }
                    }
                }
                MeetingCard(page, actions, bodyModifier)
                if (page.liveEmpty) {
                    EmptyLine("Nothing to confirm from this recording. Add anything you want to remember below, or tap Done.")
                } else if (page.hintVisible) {
                    HintRow(onDismiss = actions.onHintDismiss)
                }
            }
            page.finished?.let { summary -> item(key = "completion") { WrapUpCompletion(summary) } }
            // Changes: what this recording replaces, to confirm with one tap (D6).
            if (live && page.updates > 0) {
                item(key = "updates") { UpdatesCard(page.updates, actions.onReviewUpdates) }
            }
            if (live && page.changes.isNotEmpty()) {
                item(key = "h-changes") { SectionHeader("Changes", Icons.Outlined.SwapHoriz, c.accent, page.changes.size) }
                items(page.changes, key = { "c-" + it.id }) { ch ->
                    ChangeCard(ch, confirmed = ch.id in page.confirmedChanges,
                        onConfirm = { actions.onConfirmChange(ch) }, onUndo = { actions.onUndoChange(ch) },
                        onReject = { actions.onRejectChange(ch) }, onPlay = actions.onPlay)
                }
            }
            if (live) findingSection("Decisions", Icons.Outlined.Gavel, decisionTint, page.decisions, "d", actions)
            if (live) findingSection("You owe", Icons.Outlined.CheckCircleOutline, c.accent, page.myTasks, "m", actions)
            if (live) findingSection("They owe", Icons.Outlined.Schedule, c.inkSecondary, page.theirTasks, "w", actions)
            if (live) findingSection("Open questions", Icons.Outlined.HelpOutline, questionTint, page.questions, "q", actions)
            // Unclear: a promise nobody could place. Settle it or dismiss it; left alone it is kept as unclear, never guessed.
            if (page.unclear.isNotEmpty()) {
                item(key = "h-unclear") { SectionHeader("Unclear", Icons.Outlined.ErrorOutline, c.warning, page.unclear.size) }
                items(page.unclear, key = { "u-" + it.id }) { s ->
                    UnclearRow(s, page.people,
                        onMine = { actions.onSettleMine(s) },
                        onTheirs = { p -> actions.onSettleTheirs(s, p) },
                        onDismiss = { actions.onDismissSignal(s.id) }, onPlay = { actions.onPlay(s.startMs) })
                }
            }
            if (live && page.more.isNotEmpty()) {
                item(key = "more-signals") {
                    TextAction(if (moreOpen) "Hide" else "+ ${page.more.size} more found", onClick = { moreOpen = !moreOpen }, modifier = Modifier.padding(horizontal = MM.space.s))
                }
                if (moreOpen) items(page.more, key = { "s-" + it.id }) { s ->
                    ExtraSignalRow(s, added = s.id in page.added, onAdd = { actions.onAddSignal(s.id) },
                        onDismiss = { actions.onDismissSignal(s.id) }, onPlay = { actions.onPlay(s.startMs) })
                }
            }
            if (live && page.hidden > 0) item {
                TextAction("+ ${page.hidden} more found, less certain", onClick = actions.onShowAll, modifier = Modifier.padding(horizontal = MM.space.s))
            }
            if (live) item {
                OutlinedTextField(
                    value = adding, onValueChange = { adding = it }, placeholder = { Text("Add a task, decision or question") },
                    singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.m),
                    leadingIcon = { Icon(Icons.Filled.Add, null, tint = c.inkMuted) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        val kind = if (adding.trim().endsWith("?")) FindingKind.QUESTION else FindingKind.ACTION
                        actions.onAddTyped(adding, kind); adding = ""
                    })
                )
            }
        }
    }
}

private data class Pill(val label: String, val at: Int)

private fun plural(n: Int, word: String) = "$n ${if (n == 1) word else word + "s"}"

/** The people and project card: one row per fact, each with a leading icon. */
@Composable
private fun MeetingCard(page: WrapUpPage, actions: WrapUpActions, modifier: Modifier) {
    val c = MM.colors
    Surface(
        shape = MM.radius.card, color = c.surfaceSunk,
        modifier = Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.m).then(modifier)
    ) {
        Column(Modifier.padding(horizontal = MM.space.m, vertical = MM.space.xs)) {
            MetaRow(Icons.Outlined.Folder, page.projectLabel) {
                if (page.projectName != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(page.projectName, style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                        TextAction("Change", onClick = actions.onChooseProject)
                    }
                } else {
                    SecondaryButton("Choose a project", onClick = actions.onChooseProject)
                }
            }
            if (page.people.isNotEmpty() || page.unnamedCount > 0) {
                MetaRow(Icons.Outlined.PersonOutline, "People") {
                    Column(verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                        if (page.unnamedCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (page.unnamedCount == 1) "1 speaker not named yet" else "${page.unnamedCount} speakers not named yet",
                                    style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f)
                                )
                                FilledSmallButton("Name them", onClick = actions.onNameSpeakers)
                            }
                        }
                        if (page.people.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                                    page.people.forEach { p -> Chip(p.name) { actions.onOpenPerson(p.id) } }
                                }
                                if (page.unnamedCount == 0) TextAction("Edit", onClick = actions.onNameSpeakers)
                            }
                        }
                    }
                }
            }
            if (page.keyMoments.isNotEmpty()) {
                MetaRow(Icons.Outlined.Star, "Key moments") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                        page.keyMoments.forEach { at -> Chip("⭐ " + formatTime(at)) { actions.onPlay(at) } }
                    }
                }
            }
        }
    }
}

/** A row on the grid: a leading icon in a fixed column, the label above the content. */
@Composable
private fun MetaRow(icon: ImageVector, label: String, content: @Composable () -> Unit) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().padding(vertical = MM.space.s), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = c.inkMuted, modifier = Modifier.padding(top = MM.space.xs).size(MMSize.iconSmall))
        Spacer(Modifier.width(MM.space.m))
        Column(Modifier.weight(1f)) {
            Text(label, style = MM.type.caption, color = c.inkMuted)
            Spacer(Modifier.height(MM.space.xs))
            content()
        }
    }
}

/** A filled, small button for the one thing to do in a row. The touch target is still 48 dp. */
@Composable
private fun FilledSmallButton(text: String, onClick: () -> Unit) {
    val c = MM.colors
    Button(
        onClick = onClick, shape = MM.radius.pill,
        modifier = Modifier.heightIn(min = MMSize.minTouch),
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
        contentPadding = PaddingValues(horizontal = MM.space.m, vertical = MM.space.xs)
    ) { Text(text, style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), maxLines = 1) }
}

/** A tappable count that jumps to its section. Zero counts are never shown. */
@Composable
private fun CountPill(label: String, onClick: () -> Unit) {
    val c = MM.colors
    Surface(
        onClick = onClick, shape = MM.radius.pill, color = c.accentWash,
        modifier = Modifier.heightIn(min = MMSize.minTouch).semantics { contentDescription = "Go to $label" }
    ) {
        Row(Modifier.padding(horizontal = MM.space.m), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = c.accent, maxLines = 1)
        }
    }
}

/** Keep it moving: "Zuri suggests N updates", opening the review sheet. */
@Composable
private fun UpdatesCard(count: Int, onReview: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs)
            .clip(MM.radius.card).background(MM.colors.accentWash).padding(MM.space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Zuri suggests $count ${if (count == 1) "update" else "updates"}", style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
            Text("Updates to work you already have. Nothing changes until you apply.", style = MM.type.caption, color = MM.colors.inkSecondary)
        }
        TextButton(onClick = onReview) { Text("Review", color = MM.colors.accent) }
    }
}

/** The quiet hint above the first section. Dismissing it is remembered. */
@Composable
private fun HintRow(onDismiss: () -> Unit) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().padding(start = MM.space.l, end = MM.space.xs, top = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Info, null, tint = c.inkMuted, modifier = Modifier.size(MMSize.iconSmall))
        Spacer(Modifier.width(MM.space.s))
        Text("Everything is checked. Swipe away what's wrong, tap to fix.", style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.weight(1f))
        IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Hide this tip", tint = c.inkMuted) }
    }
}

/** A section's title row: kind icon, title and count. */
@Composable
private fun SectionHeader(title: String, icon: ImageVector, tint: Color, count: Int) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().padding(start = MM.space.l, end = MM.space.l, top = MM.space.xl, bottom = MM.space.xs).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(MMSize.iconSmall))
        Spacer(Modifier.width(MM.space.s))
        Text(title, style = MM.type.heading, color = c.ink, modifier = Modifier.weight(1f))
        Text("$count", style = MM.type.bodyStrong, color = c.inkMuted)
    }
}

private fun LazyListScope.findingSection(title: String, icon: ImageVector, tint: Color, list: List<Finding>, key: String, actions: WrapUpActions) {
    if (list.isEmpty()) return
    item(key = "h-$key") { SectionHeader(title, icon, tint, list.size) }
    items(list, key = { it.id }) { f ->
        DismissibleItem(f, onDismiss = { actions.onDismissFinding(f) }) {
            FindingRow(f, actions)
        }
    }
}

/** The bottom bar: two one-line secondary actions, then the primary action full width. */
@Composable
private fun WrapUpBottomBar(page: WrapUpPage, actions: WrapUpActions) {
    val c = MM.colors
    Surface(color = SurfaceBase, shadowElevation = MM.elevation.floating) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = MM.space.l, vertical = MM.space.s),
            verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            if (page.finished == null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    SecondaryLine("Share", Icons.Rounded.Groups, Modifier.weight(1f), actions.onShare)
                    SecondaryLine("Follow-up", Icons.AutoMirrored.Filled.Send, Modifier.weight(1f), actions.onFollowUp)
                }
                PrimaryButton("Done · save ${page.keepCount}", onClick = actions.onDone, modifier = Modifier.fillMaxWidth())
            } else {
                PrimaryButton("Review follow-up", onClick = actions.onReviewFollowUp, modifier = Modifier.fillMaxWidth())
                SecondaryButton("Close", onClick = actions.onClose, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** A one-line outlined action with an icon. Kept narrow enough for two per row at 1.3x. */
@Composable
private fun SecondaryLine(text: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val c = MM.colors
    OutlinedButton(
        onClick = onClick, shape = MM.radius.pill, modifier = modifier.heightIn(min = MMSize.minTouch),
        border = BorderStroke(MMSize.hairline, c.line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.ink),
        contentPadding = PaddingValues(horizontal = MM.space.s, vertical = MM.space.xs)
    ) {
        Icon(icon, null, modifier = Modifier.size(MMSize.iconSmall), tint = c.ink)
        Spacer(Modifier.width(MM.space.xs))
        Text(text, style = MM.type.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StartChip(ms: Long, onClick: () -> Unit) {
    val c = MM.colors
    Box(Modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
        Surface(
            onClick = onClick, shape = MM.radius.pill, color = c.accentWash,
            modifier = Modifier.width(WrapStartWidth).height(WrapStartHeight).semantics { contentDescription = "Play from ${formatTime(ms)}" }
        ) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PlayArrow, null, tint = c.accent, modifier = Modifier.size(MM.space.m))
                Spacer(Modifier.width(MM.space.xs))
                Text(formatTime(ms), style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.accent, maxLines = 1)
            }
        }
    }
}

private val WrapStartWidth = 76.dp
private val WrapStartHeight = 32.dp

/** Kind glyph: what the row is, in one small coloured circle. */
@Composable
private fun KindGlyph(f: Finding) {
    val c = MM.colors
    val (icon, tint) = when (f.kind) {
        FindingKind.DECISION -> Icons.Outlined.Gavel to DecisionTint
        FindingKind.QUESTION -> Icons.Outlined.HelpOutline to QuestionTint
        FindingKind.ACTION, FindingKind.FOLLOW_UP ->
            if (f.isMine) Icons.Outlined.CheckCircleOutline to c.accent else Icons.Outlined.Schedule to c.inkSecondary
    }
    Box(Modifier.size(MM.space.xl).clip(CircleShape).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(MMSize.iconSmall))
    }
}

/** Text that shows up to three lines with an ellipsis, then a compact "More" under it when it overflows. */
@Composable
private fun ExpandableText(text: String) {
    val c = MM.colors
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflowing by remember(text) { mutableStateOf(false) }
    Column {
        Text(
            text, style = MM.type.body, color = c.ink,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = if (expanded) TextOverflow.Clip else TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded && it.hasVisualOverflow) overflowing = true }
        )
        if (overflowing || expanded) {
            // A compact link under the text, at its start. The whole row is the touch target for opening the item.
            Text(
                if (expanded) "Less" else "More",
                style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
                modifier = Modifier.clickable(role = Role.Button) { expanded = !expanded }.padding(vertical = MM.space.xs)
            )
        }
    }
}

/** A small grey tag: owner, due date, "Marked". */
@Composable
private fun MetaTag(text: String, danger: Boolean = false) {
    val c = MM.colors
    Surface(shape = MM.radius.pill, color = c.surfaceSunk) {
        Text(
            text, style = MM.type.caption, color = if (danger) c.danger else c.inkSecondary, maxLines = 1,
            modifier = Modifier.padding(horizontal = MM.space.s, vertical = MM.space.xs)
        )
    }
}

/** One finding in the Wrap-up: what it is, the words in full, who and when, and the moment it was said. */
@Composable
private fun FindingRow(f: Finding, actions: WrapUpActions) {
    val start = f.startMs?.takeIf { it > 0L }
    val task = f.kind == FindingKind.ACTION || f.kind == FindingKind.FOLLOW_UP
    val due = dueLabel(f.dueAt, true)
    Row(
        Modifier.fillMaxWidth().clickable { actions.onEdit(f) }.padding(horizontal = MM.space.l, vertical = MM.space.s),
        verticalAlignment = Alignment.Top
    ) {
        KindGlyph(f)
        Column(Modifier.weight(1f).padding(start = MM.space.m, end = MM.space.s)) {
            ExpandableText(f.text)
            val tags = buildList<Pair<String, Boolean>> {
                if (task) add((if (f.ownerIsSelf) "You" else f.ownerName ?: "You") to false)
                if (due != null) add(due.first to due.second)
                else f.dueText?.takeIf { it.isNotBlank() }?.let { add(it to false) }
                if ((f.confidence ?: 1f) >= 0.95f && f.id.startsWith("mark_")) add("Marked" to false)
            }
            if (tags.isNotEmpty()) {
                FlowRow(Modifier.padding(top = MM.space.xs), horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                    tags.forEach { (t, overdue) -> MetaTag(t, danger = overdue) }
                }
            }
        }
        start?.let { StartChip(it) { actions.onPlay(it) } }
    }
}

/** "This replaces: Launch Oct 14?" with the words that say so, and one tap each way. */
@Composable
private fun ChangeCard(c: ChangeProposal, confirmed: Boolean, onConfirm: () -> Unit, onUndo: () -> Unit, onReject: () -> Unit, onPlay: (Long?) -> Unit) {
    val colors = MM.colors
    val start = c.startMs?.takeIf { it > 0L }
    Surface(shape = MM.radius.card, color = colors.surfaceSunk, modifier = Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs)) {
        Column(Modifier.padding(MM.space.m)) {
            Text(if (confirmed) "Replaces: ${c.target.text}" else c.question, style = MM.type.secondary, color = colors.inkMuted)
            Text(c.newText, style = MM.type.bodyStrong, color = colors.ink, modifier = Modifier.padding(top = MM.space.xs))
            FlowRow(Modifier.padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                start?.let { StartChip(it) { onPlay(it) } }
                if (confirmed) Chip("✓ Confirmed · Undo", true) { onUndo() }
                else {
                    Chip("Confirm", true) { onConfirm() }
                    Chip("Not the same") { onReject() }
                }
            }
        }
    }
}

@Composable
private fun UnclearRow(s: SignalView, people: List<WorkPerson>, onMine: () -> Unit, onTheirs: (String?) -> Unit, onDismiss: () -> Unit, onPlay: () -> Unit) {
    val c = MM.colors
    val start = s.startMs?.takeIf { it > 0L }
    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.s)) {
        Text(s.text, style = MM.type.body, color = c.ink)
        Text("Who owes this, and when? It wasn't clear.", style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = MM.space.xs))
        FlowRow(Modifier.padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            start?.let { StartChip(it, onPlay) }
            Chip("I owe it") { onMine() }
            people.take(3).forEach { p -> Chip("${p.firstName} owes it") { onTheirs(p.id) } }
            if (people.isEmpty()) Chip("They owe it") { onTheirs(null) }
            Chip("Dismiss") { onDismiss() }
        }
    }
}

@Composable
private fun ExtraSignalRow(s: SignalView, added: Boolean, onAdd: () -> Unit, onDismiss: () -> Unit, onPlay: () -> Unit) {
    val c = MM.colors
    val start = s.startMs?.takeIf { it > 0L }
    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs)) {
        Text(s.kind.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }, style = MM.type.caption, color = c.inkMuted, fontWeight = FontWeight.SemiBold)
        Text(s.text, style = MM.type.body, color = c.ink)
        FlowRow(Modifier.padding(top = MM.space.xs), horizontalArrangement = Arrangement.spacedBy(MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            start?.let { StartChip(it, onPlay) }
            if (added) Chip("✓ Added", true) {} else { Chip("Add") { onAdd() }; Chip("Dismiss") { onDismiss() } }
        }
    }
}

/** What a finished Wrap-up saved, shown on the completion card (spec §6: "what went where"). */
internal data class WrapUpSummary(
    val project: String?,
    val decisions: Int,
    val myTasks: Int,
    val theirTasks: Int,
    val questions: Int,
    val changesConfirmed: Int,
    val changesSuggested: Int
)

/** Saved to the project, with what went where and the next step. Nothing confirmed was overwritten. */
@Composable
private fun WrapUpCompletion(summary: WrapUpSummary) {
    val c = MM.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.m, bottom = MM.space.s)) {
        Text("Saved to ${summary.project ?: "your records"}", style = MM.type.heading, color = c.ink, modifier = Modifier.semantics { heading() })
        Text("Everything is linked to this recording. Tomorrow's Pulse picks it up.", style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs))
        Surface(shape = MM.radius.card, color = c.surfaceSunk, modifier = Modifier.fillMaxWidth().padding(top = MM.space.m)) {
            Column(Modifier.padding(horizontal = MM.space.m, vertical = MM.space.xs)) {
                WrapUpSummaryRow("Decisions", "${summary.decisions}")
                WrapUpSummaryRow("Your tasks", "${summary.myTasks}")
                WrapUpSummaryRow("Waiting on others", "${summary.theirTasks}")
                WrapUpSummaryRow("Open questions", "${summary.questions}")
                WrapUpSummaryRow("Changes confirmed", "${summary.changesConfirmed}")
                if (summary.changesSuggested > 0) WrapUpSummaryRow("Left as suggested", "${summary.changesSuggested}")
            }
        }
        Text(
            if (summary.changesSuggested > 0) "Unconfirmed changes stay \"suggested\". They don't overwrite older decisions or dates."
            else "Next: send the follow-up. It is written from what you just confirmed.",
            style = MM.type.secondary, color = c.inkMuted, modifier = Modifier.padding(top = MM.space.m)
        )
    }
}

@Composable
private fun WrapUpSummaryRow(label: String, value: String) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().padding(vertical = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MM.type.body, color = c.ink, modifier = Modifier.weight(1f))
        Text(value, style = MM.type.bodyStrong, color = c.ink)
    }
}

@Composable
private fun DismissibleItem(item: Finding, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v == SwipeToDismissBoxValue.EndToStart) { onDismiss(); true } else false
    })
    SwipeToDismissBox(
        state = state, enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(MM.colors.dangerWash).padding(horizontal = MM.space.l), contentAlignment = Alignment.CenterEnd) {
                Text("Remove", style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = MM.colors.danger)
            }
        }
    ) { Box(Modifier.background(SurfaceBase)) { content() } }
}

/**
 * Names speakers. A name typed here becomes the person everywhere: their tasks, the summary and
 * the note update as it's saved (PLAN_PROFESSIONAL.md §5.5).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun NameSpeakersSheet(
    speakers: List<Speaker>,
    suggestions: List<String>,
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
                        suggestions.distinct().filter { !it.equals(s.customName, true) }.take(5).forEach { n -> Chip(n) { text = n; onRename(s, n) } }
                    }
                }
            }
        }
    }
}

/** Done with unconfirmed changes: "Check them" goes back to the list, "Confirm all" confirms and saves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WrapUpCheckSheet(
    pending: List<ChangeProposal>,
    onCheck: () -> Unit,
    onConfirmAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MM.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = MM.space.l).padding(bottom = MM.space.l)) {
            Text(
                if (pending.size == 1) "One change isn't confirmed" else "${pending.size} changes aren't confirmed",
                style = MM.type.heading, color = c.ink
            )
            Text("Unconfirmed changes don't overwrite older decisions or dates. They stay suggested.", style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs))
            Column(Modifier.padding(top = MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                pending.forEach { ch -> Text("• " + ch.newText, style = MM.type.body, color = c.ink) }
            }
            Row(Modifier.fillMaxWidth().padding(top = MM.space.l), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                SecondaryButton("Check them", onClick = onCheck, modifier = Modifier.weight(1f))
                PrimaryButton("Confirm all", onClick = onConfirmAll, modifier = Modifier.weight(1f))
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
