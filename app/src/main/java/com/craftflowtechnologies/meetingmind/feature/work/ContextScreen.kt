package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel as composeViewModel
import com.craftflowtechnologies.meetingmind.BuildConfig
import com.craftflowtechnologies.meetingmind.feature.assistant.AssistantSheet
import com.craftflowtechnologies.meetingmind.feature.assistant.WorkZuriViewModel
import com.craftflowtechnologies.meetingmind.ai.assistant.AskScope
import com.craftflowtechnologies.meetingmind.ai.synthesis.DeepSynthesisWorkspace
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.work.BriefTarget
import com.craftflowtechnologies.meetingmind.core.work.ContextHeader
import com.craftflowtechnologies.meetingmind.core.work.ContextRepository
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.KanbanBoardData
import com.craftflowtechnologies.meetingmind.core.work.MemoryHistory
import com.craftflowtechnologies.meetingmind.core.work.Pulse
import com.craftflowtechnologies.meetingmind.core.work.SavedFilter
import com.craftflowtechnologies.meetingmind.core.work.TimelineEntry
import com.craftflowtechnologies.meetingmind.core.work.WorkPeople
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.core.work.XRayGraph
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePulseStrip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSnackbarHost
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveStat
import com.craftflowtechnologies.meetingmind.feature.work.alive.warmSkyInk
import com.craftflowtechnologies.meetingmind.feature.work.hub.ProjectStatus
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.feature.work.pages.projectPagesItems

/** What a context page shows beyond the person, organisation or project's own screen. */
data class ContextState(
    val header: ContextHeader,
    val history: List<List<ItemEntity>>,
    val risks: List<ItemEntity>,
    val timeline: List<TimelineEntry>,
    /** An organisation's projects: id and name. */
    val projects: List<Pair<String, String>> = emptyList(),
    /** A project's members: person id, name, role. */
    val members: List<Triple<String, String, String>> = emptyList(),
    val org: PersonEntity? = null,
    val projectProps: String? = null,
    val openItems: Int = 0,
    val projectName: String? = null
)

/**
 * The tabs of a context page. Each kind has its own set; Kanban and X-Ray stay behind the
 * project-views flag, as before. The first three show as the segmented control; any more as chips.
 */
enum class ContextTab(val label: String) {
    OVERVIEW("Overview"), TIMELINE("Timeline"), NOTES("Notes & files"), KANBAN("Kanban"), XRAY("X-Ray"),
    CONVERSATIONS("Conversations"), PROJECTS("Projects"), HOW_WE_KNOW("How Zuri knows"),
    PEOPLE("People"), HISTORY("History");

    companion object {
        fun forType(type: ContextType, projectViews: Boolean): List<ContextTab> = when (type) {
            ContextType.PROJECT -> listOfNotNull(OVERVIEW, TIMELINE, NOTES, KANBAN.takeIf { projectViews }, XRAY.takeIf { projectViews })
            ContextType.PERSON -> listOf(CONVERSATIONS, PROJECTS, HOW_WE_KNOW)
            ContextType.ORG -> listOf(PEOPLE, PROJECTS, HISTORY)
        }
    }
}

/** The full-screen pages a context page opens over itself. */
internal enum class ContextOverlay { PREPARE, ASK }

/** Everything the tabs read, loaded once per change. */
internal class PageData(
    val type: ContextType,
    val id: String,
    val name: String,
    val state: ContextState,
    val now: Long,
    val monthOnly: Boolean,
    val items: List<ItemEntity>,
    val tasks: List<WorkTask>,
    val notes: List<Note>,
    val meetings: List<MeetingRef>,
    /** Projects this page is linked to: an organisation's projects, or the projects a person's items sit in. */
    val projects: List<Pair<String, String>>,
    /** An organisation's people. */
    val people: List<WorkPerson>,
    val person: WorkPerson?,
    val story: MemoryHistory?
)

/** What the tabs can ask the page to do. */
internal class PageActions(
    val onOpenMeeting: (String, Long?) -> Unit,
    val onOpenNote: (String) -> Unit,
    val onOpenContext: (ContextType, String) -> Unit,
    val onOpenSource: (SourceRef) -> Unit,
    val onToggle: (WorkTask) -> Unit,
    val onEdit: (WorkTask) -> Unit,
    val onNudge: (WorkTask) -> Unit,
    val onAddTask: (String) -> Unit,
    val onRecord: () -> Unit,
    val onWriteNote: () -> Unit,
    /** Null when the clipboard holds no text: the "Paste notes" action is not offered then. */
    val onPasteNote: (() -> Unit)? = null,
    val onAddMember: () -> Unit,
    val onRemoveMember: (String) -> Unit,
    val onToggleMonth: () -> Unit,
    /** Takes a remembered fact off a person's page. The page offers Undo. */
    val onForgetFact: (ItemEntity) -> Unit = {}
)

/**
 * The context page (docs/PLAN_PROFESSIONAL.md D5.2): one layout for a project, a person and an
 * organisation. The hero (a warm sky with the project's building; a soft hero for a person), the pulse
 * strip that overlaps it, the actions, then the page's tabs. Ask, Prepare, Brief and Record are wired
 * as before. Ask and Prepare open as full screens over the page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContextScreen(
    type: ContextType,
    id: String,
    viewModel: WorkViewModel,
    onNavigateBack: () -> Unit,
    onOpenContext: (ContextType, String) -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    onRecordInto: (noteId: String, type: RecordingType, title: String) -> Unit,
    /** Opens a brief for this page. */
    onOpenBrief: (BriefTarget) -> Unit = {},
    /** Opens the Scheduler for this project, so its agenda is drawn from the project's open items. */
    onOpenScheduler: (projectId: String) -> Unit = {},
    /** Opens Plans from the Tidy sheet's Free view. */
    onOpenPaywall: () -> Unit = {},
    /** Make a page for this project (S8). */
    onMakePage: (projectId: String) -> Unit = {},
    /** Opens the paste screen, read against this project. */
    onPaste: (projectId: String) -> Unit = {},
    /** Opens one saved page of this project (S8). */
    onOpenPage: (projectId: String, pageId: String) -> Unit = { _, _ -> }
) {
    val paidTidy = DeepSynthesisWorkspace.hasPaidAccess(LocalContext.current)
    val state by remember(type, id) { viewModel.contextState(type, id) }.collectAsState(initial = null)
    val pageVm: ContextPageViewModel = composeViewModel()
    val version by viewModel.itemVersion.collectAsState(initial = 0L)
    val settings by viewModel.settings.collectAsState()
    val everyone by viewModel.everyone.collectAsState()
    val orgs by viewModel.organisations.collectAsState()
    val duplicates by viewModel.duplicates.collectAsState()
    val person by remember(type, id) { viewModel.person(id) }.collectAsState(initial = null)
    val project by remember(type, id) { viewModel.project(id) }.collectAsState(initial = null)
    val tasks by remember(type, id) { if (type == ContextType.PERSON) viewModel.tasksWith(id) else viewModel.tasksIn(id) }
        .collectAsState(initial = emptyList())
    val notes by remember(type, id) { if (type == ContextType.PERSON) viewModel.notesWith(id) else viewModel.notesIn(id) }
        .collectAsState(initial = emptyList())
    val orgMembers by remember(type, id) { viewModel.members(id) }.collectAsState(initial = emptyList())

    val items by produceState(emptyList<ItemEntity>(), type, id, version) { value = pageVm.items(type, id) }
    val meetings by produceState(emptyList<MeetingRef>(), type, id, version) { value = pageVm.meetings(type, id) }
    val touched by produceState(emptyList<Pair<String, String>>(), type, id, version) { value = pageVm.projectsTouched(type, id) }
    val story by produceState<MemoryHistory?>(null, type, id, version) {
        value = viewModel.memory.history(type, id, tell = false)
        value = viewModel.memory.history(type, id, tell = true)
    }

    val projectViews = BuildConfig.FEATURE_PROJECT_VIEWS
    val tabs = ContextTab.forType(type, projectViews)
    var tab by rememberSaveable(type, id) { mutableStateOf(tabs.first()) }
    var overlay by remember { mutableStateOf<ContextOverlay?>(null) }
    var zuriOpen by remember { mutableStateOf(false) }
    var sourceRef by remember { mutableStateOf<SourceRef?>(null) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var detailsOpen by remember { mutableStateOf(false) }
    var dialOpen by remember { mutableStateOf(false) }
    var orgOpen by remember { mutableStateOf(false) }
    var contactOpen by remember { mutableStateOf(false) }
    var merging by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var addingMember by remember { mutableStateOf(false) }
    var recordPicker by remember { mutableStateOf(false) }
    var nudging by remember { mutableStateOf<WorkTask?>(null) }
    var editing by remember { mutableStateOf<WorkTask?>(null) }
    var savedFilter by remember { mutableStateOf<SavedFilter?>(null) }
    var monthOnly by rememberSaveable { mutableStateOf(false) }
    var confirmedSame by rememberSaveable(id) { mutableStateOf(false) }
    var kanbanRefresh by remember { mutableStateOf(0) }
    var kanbanData by remember { mutableStateOf<KanbanBoardData?>(null) }
    var xrayGraph by remember { mutableStateOf<XRayGraph?>(null) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(id, tab, kanbanRefresh) {
        when (tab) {
            ContextTab.KANBAN -> kanbanData = viewModel.loadProjectKanban(id)
            ContextTab.XRAY -> xrayGraph = viewModel.loadProjectXRay(id)
            else -> Unit
        }
    }

    val st = state
    val now = remember(version) { System.currentTimeMillis() }
    val name = (project?.name ?: person?.name ?: st?.projectName ?: st?.org?.name).orEmpty()
    val confidential = project?.confidential == true || person?.confidential == true
    val orgId = project?.orgId ?: person?.orgId
    val orgName = orgs.firstOrNull { it.id == orgId }?.name
    val header = st?.header
    val statusLine = header?.let { ContextStatus.of(it, ContextStatus.pastDueCount(items, now)) }
    val firstName = name.trim().substringBefore(' ')
    val uncertainWith: WorkPerson? = if (type != ContextType.PERSON) null else duplicates
        .firstOrNull { it.first.id == id || it.second.id == id }
        ?.let { if (it.first.id == id) it.second else it.first }

    val page: PageData? = st?.let {
        PageData(
            type = type, id = id, name = name, state = it, now = now, monthOnly = monthOnly,
            items = items, tasks = tasks, notes = notes, meetings = meetings,
            projects = if (type == ContextType.ORG) it.projects else touched,
            people = orgMembers, person = person, story = story
        )
    }
    val context = LocalContext.current
    val clipboard = rememberClipboardText()

    // The hero. A project reads from its counts; an organisation and a person from theirs.
    val projectStatus: ProjectStatus? = page?.takeIf { type == ContextType.PROJECT }?.let { projectStatusFor(it) }
    val lastMeeting = meetings.maxByOrNull { it.at }
    val meetingsCount = when (meetings.size) {
        0 -> "No meetings filed yet"
        1 -> "1 meeting"
        else -> "${meetings.size} meetings"
    }
    val meetingsPhrase = meetingsCount + (lastMeeting?.let { " · last " + dayLabel(it.at).lowercase() }.orEmpty())
    val projectSummary = projectStatus?.let { "$meetingsPhrase · ${it.reason}" } ?: meetingsPhrase
    val projectDetail = projectDetailLine(st?.projectProps)
    val orgDomains = st?.org?.let { ContextRepository.list(it.domainsJson).joinToString("  ·  ") { d -> "@$d" }.ifBlank { null } }
    val orgDetail: Pair<String, Boolean> = orgDomains?.let { it to false } ?: ("Add email domains and links" to true)
    val orgSummary = listOfNotNull(
        "${orgMembers.size} ${if (orgMembers.size == 1) "person" else "people"}",
        "${st?.projects?.size ?: 0} ${if ((st?.projects?.size ?: 0) == 1) "project" else "projects"}",
        statusLine?.reason
    ).joinToString(" · ")
    val youN = tasks.count { !it.done && !it.waitingOn }
    val themN = tasks.count { !it.done && it.waitingOn }
    val reach = person?.let { (it.emails.take(1) + it.phones.take(1)).joinToString(" · ") }.orEmpty()
    val meetingsTogether = "${meetings.size} meetings together" +
        (person?.lastSeenAt?.let { " · last seen " + dayLabel(it).lowercase() }.orEmpty())
    val theyLabel = if (type == ContextType.PERSON && firstName.isNotBlank()) "$firstName owes" else "they owe"
    val heroTint = if (type == ContextType.PERSON) MM.colors.ink else warmSkyInk()

    val topBar: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = MM.space.xs, vertical = MM.space.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = heroTint) }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More", tint = heroTint) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = true })
                    when (type) {
                        ContextType.PROJECT -> {
                            listOf("Active", "On hold", "Done").filter { it != project?.status }.forEach { s ->
                                DropdownMenuItem(text = { Text("Mark $s") }, onClick = { menu = false; project?.let { viewModel.updateProject(it, status = s) } })
                            }
                            DropdownMenuItem(text = { Text("Project details") }, onClick = { menu = false; detailsOpen = true })
                            DropdownMenuItem(text = { Text("How much Zuri does") }, onClick = { menu = false; dialOpen = true })
                            DropdownMenuItem(text = { Text("Book a meeting") }, onClick = { menu = false; onOpenScheduler(id) })
                        }
                        ContextType.PERSON -> {
                            DropdownMenuItem(text = { Text("Email or phone") }, onClick = { menu = false; contactOpen = true })
                            DropdownMenuItem(text = { Text(settings.terms.organisation) }, onClick = { menu = false; orgOpen = true })
                            DropdownMenuItem(text = { Text("Same person as…") }, onClick = { menu = false; merging = true })
                        }
                        ContextType.ORG -> DropdownMenuItem(text = { Text("About and links") }, onClick = { menu = false; detailsOpen = true })
                    }
                    if (type != ContextType.ORG) {
                        DropdownMenuItem(
                            text = { Text(if (confidential) "Not confidential" else "Confidential — keep on this phone") },
                            onClick = {
                                menu = false
                                project?.let { viewModel.updateProject(it, confidential = !it.confidential) }
                                person?.let { viewModel.updatePerson(it.copy(confidential = !it.confidential)) }
                            }
                        )
                    }
                    if (type == ContextType.PERSON) {
                        DropdownMenuItem(text = { Text("Remove…") }, onClick = { menu = false; removing = true })
                    }
                }
            }
            com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK, tint = heroTint)
        }
    }

    val actions = PageActions(
        onOpenMeeting = onOpenMeeting,
        onOpenNote = onOpenNote,
        onOpenContext = onOpenContext,
        onOpenSource = { sourceRef = it },
        onToggle = { viewModel.toggle(it) },
        onEdit = { editing = it },
        onNudge = { nudging = it },
        onAddTask = { text -> viewModel.addTask(text, noteId = notes.firstOrNull()?.id) },
        onRecord = { recordPicker = true },
        onWriteNote = { viewModel.newBlankNote(id, onOpenNote) },
        onPasteNote = clipboard?.let { { ClipboardPaste.pasteAsNote(context, viewModel, id, onOpenNote) } },
        onAddMember = { addingMember = true },
        onRemoveMember = { pid -> scope.launch { viewModel.context.removeMember(id, pid) } },
        onToggleMonth = { monthOnly = !monthOnly },
        onForgetFact = { fact ->
            scope.launch {
                pageVm.forgetFact(fact)
                val result = snackbar.showSnackbar(message = "Forgotten. Zuri will not use it again.", actionLabel = "Undo")
                if (result == SnackbarResult.ActionPerformed) pageVm.restoreFact(fact)
            }
        }
    )

    // A person's round actions: Message nudges the first thing they owe (or opens how to reach them).
    val personActions: @Composable RowScope.() -> Unit = {
        AliveRoundAction("Message", Icons.AutoMirrored.Filled.Send) {
            val waiting = tasks.firstOrNull { it.waitingOn && !it.done }
            nudging = waiting
            if (waiting == null) contactOpen = true
        }
        AliveRoundAction("Brief", Icons.Filled.Description) { onOpenBrief(briefTarget(type, id)) }
        AliveRoundAction("Prepare", Icons.Filled.Event) { overlay = ContextOverlay.PREPARE }
        AliveRoundAction("Ask", Icons.Filled.Search) { overlay = ContextOverlay.ASK }
    }

    Scaffold(containerColor = SurfaceBase, snackbarHost = { AliveSnackbarHost(snackbar) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("context_page"), contentPadding = PaddingValues(bottom = 48.dp)) {
            item(key = "ctx-hero") {
                when (type) {
                    ContextType.PROJECT -> AliveProjectHero(
                        topBar = topBar,
                        page = page,
                        name = name.ifBlank { askLabelFor(type) },
                        orgName = orgName,
                        colorId = id,
                        status = projectStatus,
                        summary = projectSummary,
                        detail = projectDetail,
                        onDetail = { detailsOpen = true }
                    )
                    ContextType.ORG -> AliveSkyHero(
                        topBar = topBar,
                        eyebrow = settings.terms.organisation,
                        title = name.ifBlank { askLabelFor(type) },
                        pill = null,
                        summary = orgSummary,
                        detail = orgDetail,
                        onDetail = { detailsOpen = true }
                    )
                    ContextType.PERSON -> AlivePersonHero(
                        topBar = topBar,
                        name = name,
                        roleLine = person?.role?.takeIf { it.isNotBlank() },
                        orgName = orgName,
                        onOrg = { orgId?.let { onOpenContext(ContextType.ORG, it) } },
                        meetingsLine = meetingsTogether,
                        reach = reach.ifBlank { "Add email or phone" },
                        reachNeedsSetting = reach.isBlank(),
                        onReach = { contactOpen = true },
                        youOwe = youN,
                        theyOwe = themN,
                        actions = personActions
                    )
                }
            }

            header?.let { h ->
                item(key = "ctx-pulse") {
                    AlivePulseStrip(
                        stats = listOf(
                            AliveStat(h.youOwe.toString(), "you owe", MM.colors.accent),
                            AliveStat(h.theyOwe.toString(), theyLabel, WorkAliveColors.KindTheyOwe),
                            AliveStat(h.open.toString(), "still open"),
                            AliveStat(h.decided.toString(), "decided", WorkAliveColors.KindDecision),
                            AliveStat(h.nextAt?.let { Pulse.shortDate(it) } ?: "None", "next")
                        ),
                        modifier = Modifier.offset(y = (-22).dp).testTag("context_pulse")
                    )
                }
            }

            if (type != ContextType.PERSON) item(key = "ctx-actions") {
                AliveChipRow(Modifier.padding(top = 14.dp)) {
                    // A project's Ask opens Zuri in that project's scope; other pages keep the scoped Ask.
                    AliveChip("Ask", onClick = { if (type == ContextType.PROJECT) zuriOpen = true else overlay = ContextOverlay.ASK }, tone = AliveChipTone.ACCENT)
                    // Hand Zuri anything: output from another tool, an email, notes. Read against this project.
                    if (type == ContextType.PROJECT) AliveChip("Paste", onClick = { onPaste(id) })
                    AliveChip(if (confidential) "Brief (on this phone)" else "Brief", onClick = { onOpenBrief(briefTarget(type, id)) })
                    AliveChip("Prepare next", onClick = { overlay = ContextOverlay.PREPARE })
                    if (type == ContextType.PROJECT) AliveChip(
                        "Record", onClick = { recordPicker = true },
                        tone = AliveChipTone.RECORD, dot = WorkAliveColors.OnScene
                    )
                }
            }

            if (confidential) item(key = "ctx-privacy") {
                Surface(
                    color = MM.colors.surfaceSunk,
                    shape = MM.radius.card,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.m).testTag("context_privacy")
                ) {
                    Text(
                        "Confidential. This stays on this phone: AI for this page runs on the phone only, and nothing here is shared to a Circle.",
                        style = MM.type.secondary,
                        color = MM.colors.inkSecondary,
                        modifier = Modifier.padding(MM.space.m)
                    )
                }
            }

            if (uncertainWith != null && !confirmedSame) item(key = "ctx-uncertain") {
                Surface(
                    color = MM.colors.surfaceSunk,
                    shape = MM.radius.card,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.m).testTag("context_uncertain")
                ) {
                    Column(Modifier.padding(MM.space.m)) {
                        Text(
                            "Is ${name.ifBlank { "this person" }} the same person as ${uncertainWith.name}?",
                            style = MM.type.bodyStrong,
                            color = MM.colors.ink
                        )
                        Text(
                            "MeetingMind found a likely match in your people. Nothing is merged until you choose.",
                            style = MM.type.secondary,
                            color = MM.colors.inkSecondary,
                            modifier = Modifier.padding(top = MM.space.xs)
                        )
                        Row(Modifier.padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                            Chip("Confirm", selected = true, color = MM.colors.accent) { confirmedSame = true }
                            Chip("Same person as…") { merging = true }
                            Chip("Not a person") { removing = true }
                        }
                    }
                }
            }

            if (type == ContextType.PERSON && page != null) item(key = "ctx-between") { AlivePersonBetween(page, actions) }

            item(key = "ctx-tabs") {
                Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    AliveTabBar(tabs = tabs, selected = tab, onSelect = { tab = it })
                }
            }
            if (BuildConfig.FEATURE_SAVED_VIEWS) item(key = "ctx-saved") { SavedFilterRow { savedFilter = it } }

            if (page != null) {
                when (tab) {
                    ContextTab.OVERVIEW -> {
                        if (type == ContextType.PROJECT) {
                            projectOverviewHeaderItems(id, page, viewModel, fullAccess = paidTidy, onOpenPaywall = onOpenPaywall)
                            projectPagesItems(id, viewModel, onMakePage = { onMakePage(id) }, onOpenPage = { pageId -> onOpenPage(id, pageId) })
                            zuriDidItems(id, changeKey = page.items.size to page.tasks.size)
                        }
                        aliveProjectOverview(page, actions)
                    }
                    ContextTab.TIMELINE -> aliveProjectTimeline(page, actions)
                    ContextTab.NOTES -> aliveProjectNotes(page, actions)
                    ContextTab.KANBAN -> item(key = "ctx-kanban") {
                        val data = kanbanData
                        if (data != null) {
                            KanbanBoard(
                                boardData = data,
                                onMoveCard = { card, col ->
                                    viewModel.moveKanbanCard(card, col)
                                    kanbanRefresh++
                                }
                            )
                        } else {
                            Text("Loading Kanban board...", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(MM.space.l))
                        }
                    }
                    ContextTab.XRAY -> item(key = "ctx-xray") {
                        val graph = xrayGraph
                        if (graph != null) XRayView(graph = graph)
                        else Text("Assembling X-Ray entity graph...", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(MM.space.l))
                    }
                    ContextTab.CONVERSATIONS -> alivePersonConversations(page, actions)
                    ContextTab.PROJECTS -> aliveProjectRows(page, actions)
                    ContextTab.HOW_WE_KNOW -> alivePersonKnows(page, actions)
                    ContextTab.PEOPLE -> aliveOrgPeople(page, actions)
                    ContextTab.HISTORY -> aliveOrgHistory(page, actions)
                }
            }
        }
    }

    // Full-screen pages over the page.
    if (overlay == ContextOverlay.PREPARE) FullScreenOverlay(onDismiss = { overlay = null }) {
        PrepareScreen(
            target = PrepTarget.Entity(type, id),
            viewModel = viewModel,
            onNavigateBack = { overlay = null },
            onOpenMeeting = { m, at -> overlay = null; onOpenMeeting(m, at) },
            onOpenNote = { n -> overlay = null; onOpenNote(n) },
            onRecordInto = { n, t, title -> overlay = null; onRecordInto(n, t, title) }
        )
    }
    if (zuriOpen && type == ContextType.PROJECT) {
        val zuri = composeViewModel<WorkZuriViewModel>()
        AssistantSheet(session = zuri.forProject(id), onOpenNote = onOpenNote, onOpenTasks = {}, onDismiss = { zuriOpen = false })
    }
    if (overlay == ContextOverlay.ASK) FullScreenOverlay(onDismiss = { overlay = null }) {
        AskScreen(
            initial = AskScope(type = type, id = id, label = name.ifBlank { askLabelFor(type) }),
            viewModel = viewModel,
            onNavigateBack = { overlay = null },
            onOpenMeeting = { m, at -> overlay = null; onOpenMeeting(m, at) },
            onOpenNote = { n -> overlay = null; onOpenNote(n) },
            confidential = confidential
        )
    }

    sourceRef?.let { s ->
        SourceSheet(
            source = s,
            onOpenInTranscript = { m, at -> sourceRef = null; onOpenMeeting(m, at) },
            onDismiss = { sourceRef = null }
        )
    }

    savedFilter?.let { f ->
        val answer by produceState<com.craftflowtechnologies.meetingmind.core.work.SavedAnswer?>(null, f) { value = viewModel.savedViews.answer(f, type to id) }
        SavedAnswerSheet(answer, f.label, viewModel, onOpenMeeting, onOpenPerson = { onOpenContext(ContextType.PERSON, it) }, onDismiss = { savedFilter = null })
    }

    if (renaming) TextDialog(
        "Rename", name,
        if (type == ContextType.PERSON) "Everywhere $firstName appears — transcripts, summaries and tasks — will use the new name." else null,
        onDismiss = { renaming = false }
    ) { new ->
        renaming = false
        project?.let { viewModel.updateProject(it, name = new) }
        person?.let { viewModel.rename(it, new) }
    }
    if (dialOpen && type == ContextType.PROJECT) project?.let { p ->
        val appContext = LocalContext.current
        ZuriDialDialog(
            current = com.craftflowtechnologies.meetingmind.core.work.ZuriDials.of(p.propertiesJson),
            mayHandle = remember { ZuriDialGate.mayHandle(appContext) },
            locked = p.confidential,
            onDismiss = { dialOpen = false },
            onOpenPaywall = { dialOpen = false; onOpenPaywall() }
        ) { picked ->
            dialOpen = false
            viewModel.updateProject(p, dial = picked)
        }
    }
    if (detailsOpen && type == ContextType.PROJECT) ProjectDetailsDialog(st?.projectProps.orEmpty(), onDismiss = { detailsOpen = false }) { status, start, end, props ->
        detailsOpen = false
        scope.launch { viewModel.context.setProjectDetails(id, status, start, end, props) }
    }
    if (detailsOpen && type == ContextType.ORG) st?.org?.let { org ->
        OrgDetailsDialog(org, onDismiss = { detailsOpen = false }) { domains, description, urls, props ->
            detailsOpen = false
            scope.launch { viewModel.context.setOrgDetails(id, domains, description, urls, props) }
        }
    }
    if (orgOpen) person?.let { p ->
        TextDialog(settings.terms.organisation, orgName.orEmpty(), null, onDismiss = { orgOpen = false }) { viewModel.setOrganisation(p, it); orgOpen = false }
    }
    if (contactOpen) person?.let { p ->
        ContactDialog(p, onDismiss = { contactOpen = false }) { email, phone ->
            viewModel.updatePerson(
                p.copy(
                    emails = (listOfNotNull(email?.trim()?.lowercase()?.takeIf { WorkPeople.looksLikeEmail(it) }) + p.emails).distinct(),
                    phones = (listOfNotNull(phone?.let(WorkPeople::normalisePhone)) + p.phones).distinct()
                )
            )
            contactOpen = false
        }
    }
    if (removing) person?.let { p ->
        AlertDialog(
            onDismissRequest = { removing = false },
            containerColor = SurfaceBase,
            title = { Text(PersonRemoval.title(p.name)) },
            text = { Text(PersonRemoval.body(p.name), style = MM.type.secondary, color = MM.colors.inkSecondary) },
            confirmButton = {
                TextButton(
                    onClick = { removing = false; viewModel.deletePerson(p); onNavigateBack() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MM.colors.danger)
                ) { Text(PersonRemoval.CONFIRM_LABEL) }
            },
            dismissButton = { TextButton(onClick = { removing = false }) { Text("Cancel") } }
        )
    }
    if (merging) person?.let { p ->
        ModalBottomSheet(onDismissRequest = { merging = false }, containerColor = SurfaceBase) {
            Column(Modifier.navigationBarsPadding().padding(bottom = MM.space.m)) {
                Text("${p.name} is the same person as…", style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.s))
                everyone.filter { it.id != p.id }.take(30).forEach { other ->
                    PersonRow(other, null) {
                        viewModel.merge(p, other)
                        merging = false
                        onOpenContext(ContextType.PERSON, other.id)
                    }
                }
            }
        }
    }
    if (addingMember) PickPersonDialog(everyone.map { it.id to it.name }, onDismiss = { addingMember = false }) { pid ->
        addingMember = false
        scope.launch { viewModel.context.addMember(id, pid) }
    }
    if (recordPicker) RecordTypeSheet(
        startsFor(settings.profile).filter { Workflows.isRecordable(it.type) },
        onPick = { t ->
            recordPicker = false
            viewModel.newNote(t, id) { nid -> onRecordInto(nid, t, "${t.displayName} · $name") }
        },
        onDismiss = { recordPicker = false }
    )
    nudging?.let { NudgeSheet(it, viewModel) { nudging = null } }
    editing?.let { t ->
        WorkTaskSheet(t, viewModel, onDismiss = { editing = null }, onOpenSource = t.meetingId?.let { m -> { editing = null; onOpenMeeting(m, t.startMs) } })
    }
}

/** Opens a full-screen page over the current one. Back and the close control both dismiss it. */
@Composable
private fun FullScreenOverlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = SurfaceBase) { content() }
    }
}

/** A plain row: a title, an optional detail under it, and the whole row is the tap target. */
@Composable
internal fun PageRow(title: String, detail: String?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = MM.space.l, vertical = MM.space.s)
    ) {
        Text(title, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        detail?.let { Text(it, style = MM.type.caption, color = MM.colors.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

/** A note in a list: its kind tile, title and kind with the day. */
@Composable
internal fun WorkNoteRow(note: Note, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = MM.space.l, vertical = MM.space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WorkTypeTile(note.workflow, note.title)
        Column(Modifier.padding(start = MM.space.m).weight(1f)) {
            Text(note.title.ifBlank { note.workflow.displayName }, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(note.workflow.displayName + " · " + dayLabel(note.eventDate ?: note.createdAt), style = MM.type.caption, color = MM.colors.inkMuted)
        }
    }
}

/** The status and dates of a project, and whether they are set yet (so the line can ask for them). */
private fun projectDetailLine(propsJson: String?): Pair<String, Boolean> {
    val json = runCatching { JSONObject(propsJson.orEmpty()) }.getOrDefault(JSONObject())
    val dates = listOf(json.optString("start"), json.optString("end")).filter { it.isNotBlank() }
    val parts = listOfNotNull(json.optString("status").ifBlank { null }, dates.takeIf { it.isNotEmpty() }?.joinToString(" → "))
    return if (parts.isEmpty()) "Add status and dates" to true else parts.joinToString("  ·  ") to false
}

internal fun briefTarget(type: ContextType, id: String) = when (type) {
    ContextType.PROJECT -> BriefTarget.forProject(id)
    ContextType.ORG -> BriefTarget.forClient(id)
    ContextType.PERSON -> BriefTarget.forPerson(id)
}

internal fun askLabelFor(type: ContextType) = when (type) {
    ContextType.PROJECT -> "This project"
    ContextType.ORG -> "This organisation"
    ContextType.PERSON -> "This person"
}

@Composable
private fun OrgDetailsDialog(org: PersonEntity, onDismiss: () -> Unit, onSave: (List<String>, String, List<String>, Map<String, String>) -> Unit) {
    var domains by remember { mutableStateOf(ContextRepository.list(org.domainsJson).joinToString(", ")) }
    var description by remember { mutableStateOf(org.description) }
    var urls by remember { mutableStateOf(ContextRepository.list(org.urlsJson).joinToString("\n")) }
    var props by remember { mutableStateOf(ContextRepository.map(org.propertiesJson).entries.joinToString("\n") { "${it.key}: ${it.value}" }) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SurfaceBase, title = { Text("About ${org.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(domains, { domains = it }, label = { Text("Email domains (comma separated)") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, minLines = 2)
                OutlinedTextField(urls, { urls = it }, label = { Text("Links (one per line)") }, minLines = 2)
                OutlinedTextField(props, { props = it }, label = { Text("Properties (name: value, one per line)") }, minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(domains.split(',', ' ').filter { it.isNotBlank() }, description, urls.lines(), parseProps(props)) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ProjectDetailsDialog(propsJson: String, onDismiss: () -> Unit, onSave: (String, String, String, Map<String, String>) -> Unit) {
    val json = remember { runCatching { JSONObject(propsJson) }.getOrDefault(JSONObject()) }
    var status by remember { mutableStateOf(json.optString("status", "Active")) }
    var start by remember { mutableStateOf(json.optString("start")) }
    var end by remember { mutableStateOf(json.optString("end")) }
    var props by remember { mutableStateOf(json.optJSONObject("custom")?.let { o -> o.keys().asSequence().joinToString("\n") { "$it: ${o.optString(it)}" } }.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SurfaceBase, title = { Text("Project details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(status, { status = it }, label = { Text("Status") }, singleLine = true)
                OutlinedTextField(start, { start = it }, label = { Text("Start (e.g. 2026-10-01)") }, singleLine = true)
                OutlinedTextField(end, { end = it }, label = { Text("End") }, singleLine = true)
                OutlinedTextField(props, { props = it }, label = { Text("Properties (name: value, one per line)") }, minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(status.trim(), start.trim(), end.trim(), parseProps(props)) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PickPersonDialog(people: List<Pair<String, String>>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SurfaceBase, title = { Text("Add a member") },
        text = {
            Column {
                people.take(30).forEach { (pid, pname) ->
                    Text(pname, style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.fillMaxWidth().clickable { onPick(pid) }.padding(vertical = MM.space.s))
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun parseProps(text: String): Map<String, String> =
    text.lines().mapNotNull { line -> line.split(':', limit = 2).takeIf { it.size == 2 && it[0].isNotBlank() }?.let { it[0].trim() to it[1].trim() } }.toMap()

/** The old person route: an organisation gets the organisation page, anyone else the person page. */
@Composable
fun PersonContextScreen(
    viewModel: WorkViewModel,
    personId: String,
    onNavigateBack: () -> Unit,
    onOpenContext: (ContextType, String) -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    onOpenBrief: (BriefTarget) -> Unit = {}
) {
    val type by produceState<ContextType?>(null, personId) {
        value = if (viewModel.people.get(personId)?.kind == com.craftflowtechnologies.meetingmind.core.work.PersonKind.ORG) ContextType.ORG else ContextType.PERSON
    }
    type?.let { ContextScreen(it, personId, viewModel, onNavigateBack, onOpenContext, onOpenNote, onOpenMeeting, onRecordInto = { _, _, _ -> }, onOpenBrief = onOpenBrief) }
}
