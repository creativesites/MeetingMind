package com.craftflowtechnologies.meetingmind.feature.work.room

import com.craftflowtechnologies.meetingmind.core.work.FilingTarget
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.agent.ZuriAsks
import androidx.compose.ui.platform.testTag
import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.craftflowtechnologies.meetingmind.ai.synthesis.DeepSynthesisWorkspace
import com.craftflowtechnologies.meetingmind.core.agent.ZuriDeed
import com.craftflowtechnologies.meetingmind.core.agent.ZuriRecord
import com.craftflowtechnologies.meetingmind.core.agent.WorkAppliers
import com.craftflowtechnologies.meetingmind.core.applock.AuthPrompt
import com.craftflowtechnologies.meetingmind.core.applock.AuthResult
import com.craftflowtechnologies.meetingmind.core.applock.BiometricPromptAuthenticator
import com.craftflowtechnologies.meetingmind.core.database.InboxItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.work.BriefKind
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.Filing
import com.craftflowtechnologies.meetingmind.core.work.FilingAction
import com.craftflowtechnologies.meetingmind.core.work.FilingCandidate
import com.craftflowtechnologies.meetingmind.core.work.InboxStatus
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.PendingPrepare
import com.craftflowtechnologies.meetingmind.core.work.PrepPack
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.core.work.ZuriDials
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
import com.craftflowtechnologies.meetingmind.core.work.picture.PagePart
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.RowKind
import com.craftflowtechnologies.meetingmind.core.work.picture.Visits
import com.craftflowtechnologies.meetingmind.feature.assistant.AssistantSheet
import com.craftflowtechnologies.meetingmind.feature.assistant.WorkZuriViewModel
import com.craftflowtechnologies.meetingmind.feature.navigation.Routes
import com.craftflowtechnologies.meetingmind.feature.work.InboxScreen
import com.craftflowtechnologies.meetingmind.feature.work.NudgeSheet
import com.craftflowtechnologies.meetingmind.feature.work.PersonContextScreen
import com.craftflowtechnologies.meetingmind.feature.work.PrefsPrepAgendaStore
import com.craftflowtechnologies.meetingmind.feature.work.PrepAsk
import com.craftflowtechnologies.meetingmind.feature.work.PrepTarget
import com.craftflowtechnologies.meetingmind.feature.work.RecordTypeSheet
import com.craftflowtechnologies.meetingmind.feature.work.ShareToCircleSheet
import com.craftflowtechnologies.meetingmind.feature.work.SourceRef
import com.craftflowtechnologies.meetingmind.feature.work.SourceSheet
import com.craftflowtechnologies.meetingmind.feature.work.TidySheet
import com.craftflowtechnologies.meetingmind.feature.work.WorkViewModel
import com.craftflowtechnologies.meetingmind.feature.work.ZuriDialDialog
import com.craftflowtechnologies.meetingmind.feature.work.ZuriDialGate
import com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInViewModel
import com.craftflowtechnologies.meetingmind.feature.work.startsFor
import com.craftflowtechnologies.meetingmind.feature.work.town.ProjectPictureViewModel
import com.craftflowtechnologies.meetingmind.feature.work.workViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the new Work pages live, beside the routes in [Routes] they take over. */
object RoomRoutes {
    const val PROJECTS = "room/projects"
    const val PROMISES = "room/promises"
    const val BOARD = "room/board?project={project}"
    const val PROMISE = "room/promise/{id}"
    const val MEETINGS = "room/meetings"
    const val PREPARE = "room/prepare/{kind}/{id}"
    const val LIBRARY = "room/library"
    const val NOTE = "room/note/{noteId}?quote={quote}"
    const val PEOPLE = "room/people"
    const val DECISIONS = "room/decisions"
    const val ASK = "room/ask?type={type}&id={id}&label={label}"
    const val SHARE = "room/share/{projectId}"
    const val QUESTIONS = "room/questions"
    const val DID = "room/zuri-did"
    const val SEARCH = "room/search"
    const val MEMORY = "room/memory"
    const val MORE = "room/more"
    const val RISKS = "room/risks"
    const val MAP = "room/map?project={project}"
    fun map(projectId: String) = "room/map?project=${Uri.encode(projectId)}"

    fun board(projectId: String? = null) = "room/board?project=${Uri.encode(projectId.orEmpty())}"
    fun promise(id: String) = "room/promise/${Uri.encode(id)}"
    fun prepareEvent(key: String) = "room/prepare/event/${Uri.encode(key)}"
    fun prepare(type: ContextType, id: String) = "room/prepare/${type.name}/${Uri.encode(id)}"
    /** A note, opened at the words [quote] when there are any. */
    fun note(id: String, quote: String? = null) = "room/note/${Uri.encode(id)}?quote=${Uri.encode(quote.orEmpty().take(200))}"
    fun share(projectId: String) = "room/share/${Uri.encode(projectId)}"
    fun askNote(id: String, title: String) = "room/ask?type=NOTE&id=${Uri.encode(id)}&label=${Uri.encode(title.ifBlank { "this note" })}"
    fun askTask(id: String, title: String) = "room/ask?type=TASK&id=${Uri.encode(id)}&label=${Uri.encode(title.ifBlank { "this task" })}"
    fun ask(type: ContextType? = null, id: String? = null, label: String = "My work") =
        "room/ask?type=${type?.name.orEmpty()}&id=${Uri.encode(id.orEmpty())}&label=${Uri.encode(label)}"
}

private fun NavController.go(route: String) = navigate(route) { launchSingleTop = true }

/** The five places swap for each other rather than piling up, and Work is always underneath. */
private fun roomNav(nav: NavController, late: Boolean): RoomNav {
    fun tab(route: String) = nav.navigate(route) {
        popUpTo(Routes.WORK) { inclusive = false }
        launchSingleTop = true
    }
    return RoomNav(
        open = { t ->
            when (t) {
                RoomTab.TODAY -> if (!nav.popBackStack(Routes.WORK, false)) tab(Routes.WORK)
                RoomTab.PROJECTS -> tab(RoomRoutes.PROJECTS)
                RoomTab.ADD -> nav.go(Routes.dropItIn(null))
                RoomTab.TASKS -> tab(RoomRoutes.PROMISES)
                RoomTab.ZURI -> nav.go(RoomRoutes.ask())
            }
        },
        ask = { nav.go(RoomRoutes.ask()) },
        late = late
    )
}

@Composable
private fun roomViewModel(nav: NavController): RoomViewModel {
    val self = checkNotNull(androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current)
    val owner = remember(self) { runCatching { nav.getBackStackEntry(Routes.WORK) }.getOrNull() ?: self }
    return viewModel<RoomViewModel>(viewModelStoreOwner = owner).also { vm -> LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load() } }
}

/** The time, a minute at a time: due words and "in 40 min" move on while a page is open. */
@Composable
private fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(60_000); value = System.currentTimeMillis() } }
    return now
}

@Composable
private fun lateFlag(vm: WorkViewModel, now: Long): Boolean {
    val mine by vm.youOwe.collectAsState()
    return mine.any { RoomRules.isLate(it, now) }
}

private tailrec fun Context.activity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** A small box to write one line in, used where a page needs a name or a task. */
@Composable
private fun AskLine(title: String, placeholder: String, action: String, initial: String = "", onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    RoomTheme {
        RoomSheet(title, onDismiss) {
            RoomField(text, { text = it }, placeholder)
            Cta(Modifier.padding(top = 10.dp)) { RoomButton(action, { onDone(text.trim()) }, enabled = text.isNotBlank()) }
        }
    }
}

// ------------------------------------------------------------------ home

/** Where a tile on Today or a line in More leads. */
internal fun placeRoute(key: String): String = when (key) {
    "meetings" -> RoomRoutes.MEETINGS
    "people" -> RoomRoutes.PEOPLE
    "inbox" -> Routes.WORK_INBOX
    "week" -> Routes.WEEKLY_REVIEW
    "decisions" -> RoomRoutes.DECISIONS
    "library" -> RoomRoutes.LIBRARY
    "questions" -> RoomRoutes.QUESTIONS
    "did" -> RoomRoutes.DID
    "memory" -> RoomRoutes.MEMORY
    "search" -> RoomRoutes.SEARCH
    "tasks" -> Routes.TASKS
    "settings" -> Routes.WORK_SETTINGS
    "more" -> RoomRoutes.MORE
    "risks" -> RoomRoutes.RISKS
    else -> RoomRoutes.ask()
}

/** The rest of Work, with what is waiting in each. */
@Composable
private fun RoomMore(nav: NavController) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val inbox by vm.inboxCount.collectAsState()
    val decisions by vm.decisionLog.collectAsState()
    val mine by vm.youOwe.collectAsState()
    val theirs by vm.theyOwe.collectAsState()
    val context = LocalContext.current
    val questions by remember { MeetMindDatabase.getInstance(context).itemDao().observeQuestions(50) }.collectAsState(initial = emptyList())
    val toConfirm = decisions.count { it.detail == "PROPOSED" }
    val open = questions.count { it.status == ItemStatus.OPEN.name }
    MorePage(
        listOf(
            MorePlace("inbox", "Inbox", if (inbox > 0) "$inbox to sort" else "Nothing to sort"),
            MorePlace("decisions", "Decisions", if (toConfirm > 0) "$toConfirm to confirm" else "What was agreed"),
            MorePlace("questions", "Open questions", if (open > 0) "$open without an answer" else "Nothing is open"),
            MorePlace("risks", "Risks and requirements", "Across your projects"),
            MorePlace("week", "This week", RoomRules.count((mine + theirs).count { (it.doneAt ?: 0) > now - 7 * 86_400_000L }, "thing") + " finished"),
            MorePlace("did", "What Zuri did", "With Undo"),
            MorePlace("memory", "What Zuri remembers", "Read it, correct it, forget it"),
            MorePlace("tasks", "Task lists and labels", "Sort tasks your own way, or change several at once"),
            MorePlace("search", "Search", "Everything in Work"),
            MorePlace("settings", "Work settings", "How Work looks, what Zuri does, reminders")
        ),
        open = { nav.go(placeRoute(it)) }, back = { nav.popBackStack() }, nav = roomNav(nav, lateFlag(vm, now))
    )
}

/** The Work home: the town and, under it, the same things as words. */
@Composable
fun RoomHome(
    nav: NavController,
    onRecord: () -> Unit,
    onWrite: (String) -> Unit,
    onSearch: () -> Unit
) {
    val vm = workViewModel(nav)
    val room = roomViewModel(nav)
    val now = rememberNow()
    val state by room.state.collectAsState()
    val mine by vm.youOwe.collectAsState()
    val theirs by vm.theyOwe.collectAsState()
    val toReview by vm.toReview.collectAsState()
    val inbox by vm.inboxCount.collectAsState()
    val people by vm.everyone.collectAsState()
    val decisions by vm.decisionLog.collectAsState()
    val failed by vm.failed.collectAsState()
    val context = LocalContext.current
    val questions by remember { MeetMindDatabase.getInstance(context).itemDao().observeQuestions(50) }.collectAsState(initial = emptyList())
    var naming by remember { mutableStateOf(false) }
    var addingTask by remember { mutableStateOf(false) }

    // A "prepare" reminder lands on Work and goes straight on to that meeting.
    val pending by PendingPrepare.event.collectAsState()
    LaunchedEffect(pending) { pending?.let { nav.go(RoomRoutes.prepareEvent(it.key)) } }

    val lines = remember(state.projects, now) { state.projects.map { it to RoomRules.lineOf(it, now) } }
    val needs = remember(lines, mine, theirs, toReview, now, state.asks, failed, questions) {
        RoomRules.needs(
            lines.map { (s, line) -> line to TodayNeeds.clashes(s) },
            mine, theirs, toReview.map(TodayNeeds::wrapUp), now, state.asks, TodayNeeds.failed(failed), TodayNeeds.questions(questions)
        )
    }
    val visits = remember { com.craftflowtechnologies.meetingmind.core.work.picture.Visits(context) }
    val lastHere = remember { visits.open(com.craftflowtechnologies.meetingmind.core.work.picture.Visits.HOME) }
    DisposableEffect(Unit) { onDispose { visits.leave(com.craftflowtechnologies.meetingmind.core.work.picture.Visits.HOME) } }
    val since = remember(state.projects, lastHere) {
        state.projects.mapNotNull { p -> com.craftflowtechnologies.meetingmind.core.work.picture.SinceVisit.lines(p, lastHere).takeIf { it.isNotEmpty() }?.let { l -> Triple(p.project.id, p.project.name, l.first() + if (l.size > 1) " · ${l.size - 1} more" else "") } }
    }
    val off by produceState<String?>(null, now) { value = com.craftflowtechnologies.meetingmind.core.work.WorkAiStatus.now(context).line }
    val doneAt = remember(mine, theirs) { (mine + theirs).mapNotNull { it.doneAt } }
    fun day(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    HomePage(
        HomeState(
            loading = state.loading, now = now, projects = lines.map { it.second }, needs = needs,
            next = state.meetings.firstOrNull(), meetings = state.meetings.size, inbox = inbox, people = people.size,
            decisionsToConfirm = decisions.count { it.detail == "PROPOSED" }, late = mine.any { RoomRules.isLate(it, now) },
            finished = doneAt.count { it > now - 7 * 86_400_000L }, streak = RoomRules.streak(doneAt.map(::day).toSet(), day(now)), since = since, off = off
        ),
        HomeActions(
            project = { nav.go(Routes.projectPictureRoute(it)) },
            projects = { nav.go(RoomRoutes.PROJECTS) },
            newProject = { naming = true },
            need = { need ->
                nav.go(
                    when (need.kind) {
                        Need.Kind.CLASH, Need.Kind.ASK -> Routes.projectPictureRoute(need.id)
                        Need.Kind.WRAP_UP -> Routes.wrapUpRoute(need.id)
                        Need.Kind.FAILED -> Routes.meetingDetailRoute(need.id)
                        Need.Kind.QUESTION -> RoomRoutes.QUESTIONS
                        Need.Kind.LATE_MINE, Need.Kind.TODAY, Need.Kind.LATE_THEIRS -> RoomRoutes.promise(need.id)
                    }
                )
            },
            prepare = { nav.go(RoomRoutes.prepareEvent(it.key)) },
            record = onRecord,
            meetings = { nav.go(RoomRoutes.MEETINGS) },
            tile = { key ->
                nav.go(placeRoute(key))
            },
            write = { vm.newBlankNote(null) { onWrite(it) } },
            add = { nav.go(Routes.dropItIn(null)) },
            plan = { nav.go(Routes.TASKS_PLAN) },
            newTask = { addingTask = true },
            done = { need -> mine.firstOrNull { it.id == need.id }?.let { vm.toggle(it) } },
            search = { nav.go(RoomRoutes.SEARCH) }
        ),
        roomNav(nav, mine.any { RoomRules.isLate(it, now) })
    )
    if (addingTask) AskLine("Add a task", QUICK, "Add", onDismiss = { addingTask = false }) { addingTask = false; vm.quickAdd(it) }
    if (naming) AskLine("New project", "What is it called?", "Make it", onDismiss = { naming = false }) { name ->
        naming = false
        vm.newProject(name, null, false) { nav.go(Routes.projectPictureRoute(it)) }
    }
}

private const val QUICK = "Send the draft Friday 3pm !1"

// ------------------------------------------------------------------ one project

/** For the little that is saved as a page closes, when the page's own scope has already ended. */
private val LeavingScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

/** "example.com" as the browser needs it. Only web addresses are opened. */
internal fun webAddress(typed: String): String = typed.trim().let { if (it.startsWith("http://", true) || it.startsWith("https://", true)) it else "https://$it" }

/** A project's page. Reading new notes, ticking and picking work as they did on the town's page. */
@Composable
fun RoomProject(nav: NavController, projectId: String) {
    val context = LocalContext.current
    val app = context.applicationContext as android.app.Application
    val vm = workViewModel(nav)
    val picture: ProjectPictureViewModel = viewModel(factory = ProjectPictureViewModel.factory(app, projectId))
    val state by picture.state.collectAsState()
    val notebook by remember(projectId) { vm.project(projectId) }.collectAsState(initial = null)
    val now = rememberNow()
    var whyOf by remember { mutableStateOf<String?>(null) }
    var tracking by remember { mutableStateOf(false) }
    var looking by remember { mutableStateOf<String?>(null) }
    var briefing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val database = remember { MeetMindDatabase.getInstance(app) }
    var tick by remember { mutableStateOf(0) }
    val deeds by produceState<List<ZuriDeed>>(emptyList(), projectId, tick, state.project?.rows) {
        value = runCatching { ZuriRecord.since(database, System.currentTimeMillis() - 14 * 86_400_000L, projectId, limit = 30) }.getOrDefault(emptyList())
    }
    val asks = remember { ZuriAsks(database, WorkAppliers.of(app)) }
    val waiting by remember { asks.observe() }.collectAsState(initial = emptyList())
    val fresh by remember { database.zuriDao().observeNew(System.currentTimeMillis() - 7 * 86_400_000L) }.collectAsState(initial = emptyList())
    val behind by produceState(0 to 0, projectId, tick, state.project) {
        val dao = database.zuriDao()
        value = dao.failedIn(projectId).size to dao.older(projectId).size
    }
    val picked = remember { mutableStateListOf<String>() }
    var addingTask by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var tidying by remember { mutableStateOf(false) }
    var dialOpen by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow?>(null) }
    val pages by remember(projectId) { database.projectPageDao().observeForProject(projectId) }.collectAsState(initial = emptyList())
    val visits = remember { Visits(app) }
    val lastHere = remember(projectId) { visits.open(projectId) }
    DisposableEffect(projectId) { onDispose { visits.leave(projectId) } }
    val pictures = remember { ProjectPictureRepository(database) }
    val bound by produceState(emptyMap<String, com.craftflowtechnologies.meetingmind.core.work.pages.BoundData>(), state.project) {
        value = state.project?.takeIf { !it.locked && it.layout.added.isNotEmpty() }?.let { p ->
            withContext(Dispatchers.IO) { runCatching { com.craftflowtechnologies.meetingmind.feature.work.pages.resolveAll(vm.pages.resolver, projectId, p.layout.added) }.getOrNull() }
        }.orEmpty()
    }
    val timeline by produceState(emptyList<com.craftflowtechnologies.meetingmind.core.work.TimelineEntry>(), state.project) {
        value = runCatching { vm.context.timeline(ContextType.PROJECT, projectId) }.getOrDefault(emptyList()).take(200)
    }
    var members by remember { mutableStateOf(0) }
    val everyone by vm.everyone.collectAsState()
    val organisations by remember { vm.people.observeOrganisations() }.collectAsState(initial = emptyList())
    val about by produceState(ProjectAbout(), state.project, members, everyone, organisations) {
        val names = everyone.associateBy { it.id }
        value = withContext(Dispatchers.IO) {
            val own = runCatching { org.json.JSONObject(state.project?.project?.propertiesJson.orEmpty()) }.getOrDefault(org.json.JSONObject())
            ProjectAbout(
                client = com.craftflowtechnologies.meetingmind.core.work.ContextRepository.orgOf(state.project?.project?.propertiesJson.orEmpty())?.let { id -> organisations.firstOrNull { it.id == id }?.name ?: vm.people.get(id)?.name },
                people = vm.context.members(projectId).map { m -> Triple(m.personId, names[m.personId]?.name ?: vm.people.get(m.personId)?.name ?: "Someone", m.role) },
                files = state.project?.notes.orEmpty().flatMap { n -> database.attachmentDao().getForNote(n.id).map { f -> Triple(n.id, f.caption?.ifBlank { null } ?: java.io.File(f.path).name, ProjectPictureRepository.title(n)) } },
                everyone = everyone.filter { !it.isSelf }.map { it.name }, organisations = organisations.map { it.name },
                start = own.optString("start"), end = own.optString("end"),
                details = own.optJSONObject("custom")?.let { o -> o.keys().asSequence().map { it to o.optString(it) }.toList() }.orEmpty()
            )
        }
    }
    /** The fact being put right: its label, or blank for a new one. */
    var fixing by remember { mutableStateOf<String?>(null) }
    var newFact by remember { mutableStateOf<String?>(null) }
    var addingItem by remember { mutableStateOf<RowKind?>(null) }
    var handling by remember { mutableStateOf<com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow?>(null) }
    fun change(what: suspend () -> Unit) { scope.launch { what(); picture.reload() } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { picture.refresh() }

    val project = state.project
    ProjectPage(
        ProjectPageState(
            loading = state.loading, project = project, news = state.news, reading = state.reading, notice = state.notice, deeds = deeds, now = now,
            settled = project?.picture?.facts.orEmpty().filter { it.key in picked && it.picked != null },
            pages = pages.map { it.id to it.title },
            status = notebook?.let { runCatching { org.json.JSONObject(it.propertiesJson).optString("status") }.getOrNull() }?.ifBlank { null } ?: "Active",
            asks = waiting.filter { it.projectId == projectId }, fresh = fresh.filter { it.projectId == projectId }.map { it.entityId }.toSet(),
            failed = behind.first, older = behind.second,
            since = project?.let { p -> remember(p, lastHere) { com.craftflowtechnologies.meetingmind.core.work.picture.SinceVisit.lines(p, lastHere) } }.orEmpty(),
            bound = bound, timeline = timeline, about = about
        ),
        ProjectActions(
            back = { nav.popBackStack() },
            openNote = { nav.go(RoomRoutes.note(it)) },
            add = { nav.go(Routes.dropItIn(projectId)) },
            addTask = { addingTask = true },
            tick = { picture.tick(it) },
            openRow = { row ->
                when (row.kind) {
                    RowKind.TASK, RowKind.PROMISE -> nav.go(RoomRoutes.promise(row.id))
                    RowKind.QUESTION -> asking = row
                    RowKind.RISK, RowKind.REQUIREMENT -> handling = row
                    RowKind.DECISION -> whyOf = row.id
                    else -> scope.launch { openSource(nav, vm, database, context, row.id) }
                }
            },
            pick = { fact, value -> picked.add(fact.key); picture.pick(fact, value) },
            unpick = { fact -> picked.remove(fact.key); picture.unpick(fact) },
            share = { nav.go(RoomRoutes.share(projectId)) },
            openRef = { ref -> if (!ref.byHand) nav.go(RoomRoutes.note(ref.noteId, ref.quote)) },
            askPage = { nav.go(RoomRoutes.ask(ContextType.PROJECT, projectId, "${project?.project?.name.orEmpty()} page")) },
            layout = { change -> change { pictures.arrange(projectId, change) } },
            looked = { keys -> LeavingScope.launch { runCatching { pictures.looked(projectId, keys) } } },
            fixFact = { fact -> if (fact == null) newFact = "" else fixing = fact.label },
            clearFact = { fact -> change { pictures.clearFact(projectId, fact.key) } },
            addItem = { addingItem = it },
            openMoment = { e -> scope.launch { if (e.meetingId != null && e.itemId == null) nav.go(Routes.meetingDetailRoute(e.meetingId)) else e.itemId?.let { openSource(nav, vm, database, context, it) } } },
            group = { note, heading -> change { pictures.setGroup(projectId, note, heading) } },
            old = { note, old -> change { pictures.setOld(projectId, note, old) } },
            about = AboutActions(
                client = { name -> change { pictures.setClient(projectId, name?.let { vm.people.createOrganisation(it).id }) } },
                addPerson = { name, role -> scope.launch { vm.people.resolve(name)?.let { vm.context.addMember(projectId, it.id, role) }; members++ } },
                removePerson = { id -> scope.launch { vm.context.removeMember(projectId, id); members++ } },
                openPerson = { nav.go(Routes.workPersonRoute(it)) },
                addLink = { name, url -> project?.let { p -> change { pictures.setLinks(projectId, p.links + (name to webAddress(url))) } } },
                details = { start, end, details -> change { pictures.setDetails(projectId, start, end, details) } },
                removeLink = { link -> project?.let { p -> change { pictures.setLinks(projectId, p.links - link) } } },
                openLink = { url ->
                    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(webAddress(url)))) }
                        .onFailure { Toast.makeText(context, "Nothing on this phone can open that.", Toast.LENGTH_SHORT).show() }
                }
            ),
            undo = { deed -> scope.launch { deed.batchId?.let { WorkAppliers.of(app).undoBatch(it) }; tick++; picture.reload() } },
            schedule = { nav.go(Routes.schedulerRoute(projectId)) },
            brief = { nav.go(Routes.brief(BriefKind.PROJECT, projectId)) },
            newTracker = { tracking = true }, openTracker = { looking = it.id }, aiBrief = { briefing = true }, map = { nav.go(RoomRoutes.map(projectId)) },
            tidy = { tidying = true },
            dial = { dialOpen = true },
            board = { nav.go(RoomRoutes.board(projectId)) },
            makePage = { nav.go(Routes.projectPageNewRoute(projectId)) },
            lock = { on -> notebook?.let { p -> scope.launch { vm.updateProject(p, confidential = on).join(); picture.refresh() } } },
            rename = { renaming = true },
            confirm = { row -> scope.launch { vm.work.confirmDecision(row.id); picture.reload() } },
            notDecided = { row -> scope.launch { vm.work.notDecided(row.id); picture.reload() } },
            openPage = { nav.go(Routes.projectPageRoute(projectId, it)) },
            status = { to -> notebook?.let { p -> vm.updateProject(p, status = to) } },
            archive = {
                vm.archiveProject(projectId)
                Toast.makeText(context, "Archived. Bring it back from Projects.", Toast.LENGTH_LONG).show()
                nav.popBackStack()
            },
            delete = { deleting = true },
            answer = { ask, yes ->
                if (ask.changeId == null) {
                    // A question of Zuri's own is answered in words, to Zuri, on this project.
                    scope.launch { asks.no(ask) }
                    if (yes) nav.go(RoomRoutes.ask(ContextType.PROJECT, projectId, project?.project?.name.orEmpty()))
                } else scope.launch {
                    if (yes && asks.yes(ask) == null) Toast.makeText(context, "That has changed since, so nothing was done.", Toast.LENGTH_SHORT).show()
                    else if (!yes) asks.no(ask)
                    tick++
                    picture.reload()
                }
            },
            keepNew = { scope.launch { database.zuriDao().clearNewIn(projectId) } },
            undoNew = {
                scope.launch {
                    val dao = database.zuriDao()
                    val batches = dao.batchesAt(projectId, fresh.filter { it.projectId == projectId }.map { it.at }.distinct())
                    batches.asReversed().forEach { WorkAppliers.of(app).undoBatch(it) }
                    tick++
                    picture.reload()
                    Toast.makeText(context, if (batches.isEmpty()) "That is too old to take back at once." else "Taken back. Your notes are as you wrote them.", Toast.LENGTH_SHORT).show()
                }
            },
            readAgain = {
                scope.launch { database.zuriDao().let { dao -> dao.forgetReads(dao.failedIn(projectId)) }; com.craftflowtechnologies.meetingmind.ai.work.ZuriReading.soon(app); tick++ }
                Toast.makeText(context, "Zuri will try again in a minute.", Toast.LENGTH_SHORT).show()
            },
            readOlder = {
                scope.launch { database.zuriDao().let { dao -> dao.forgetReads(dao.older(projectId)) }; com.craftflowtechnologies.meetingmind.ai.work.ZuriReading.soon(app); tick++ }
                Toast.makeText(context, "Zuri is reading them. What she finds is marked New.", Toast.LENGTH_SHORT).show()
            },
            unlock = {
                val activity = context.activity()
                scope.launch {
                    // The phone's own lock guards this. A phone with no lock set has nothing to ask with.
                    val result = activity?.let { BiometricPromptAuthenticator(it).authenticate(AuthPrompt("Unlock ${project?.project?.name}", "So Zuri can read it again")) }
                    if (result == null || result is AuthResult.Success || result is AuthResult.Unavailable) {
                        notebook?.let { p -> vm.updateProject(p, confidential = false).join(); picture.refresh() }
                    }
                }
            }
        ),
        roomNav(nav, lateFlag(vm, now)).let { bar ->
            val p = project?.takeIf { !it.locked } ?: return@let bar
            bar.copy(ask = { nav.go(RoomRoutes.ask(ContextType.PROJECT, projectId, p.project.name)) })
        }
    )

    if (addingTask) AskLine("Add a task", QUICK, "Add", onDismiss = { addingTask = false }) { title ->
        addingTask = false
        scope.launch { vm.work.quickAdd(title, projectId); picture.reload() }
    }
    asking?.let { q -> QuestionActions(nav, q.id, q.text, done = { picture.reload() }, onDismiss = { asking = null }) }
    fixing?.let { label ->
        AskLine("Put it right", label, "Save", project?.picture?.facts?.firstOrNull { it.label == label }?.current?.value.orEmpty(), onDismiss = { fixing = null }) { value -> fixing = null; change { pictures.setFact(projectId, label, value) } }
    }
    newFact?.let { label ->
        if (label.isEmpty()) AskLine("Add a fact", "What is it? Budget, venue, launch date…", "Next", onDismiss = { newFact = null }) { newFact = it }
        else AskLine(label, "What is the answer?", "Save", onDismiss = { newFact = null }) { value -> newFact = null; change { pictures.setFact(projectId, label, value) } }
    }
    addingItem?.let { kind ->
        AskLine(when (kind) { RowKind.RISK -> "A risk"; RowKind.QUESTION -> "A question"; else -> "Something it must do" }, "In a line", "Add", onDismiss = { addingItem = null }) { words ->
            addingItem = null
            change { vm.work.addItem(projectId, when (kind) { RowKind.RISK -> com.craftflowtechnologies.meetingmind.core.work.ItemKind.RISK; RowKind.QUESTION -> com.craftflowtechnologies.meetingmind.core.work.ItemKind.QUESTION; else -> com.craftflowtechnologies.meetingmind.core.work.ItemKind.REQUIREMENT }, words) }
        }
    }
    handling?.let { row ->
        var words by remember(row.id) { mutableStateOf(row.text) }
        val risk = row.kind == RowKind.RISK
        RoomTheme {
            RoomSheet(if (risk) "A risk" else "Something it must do", { handling = null }) {
                RoomField(words, { words = it }, "In a line", minLines = 2)
                Cta(Modifier.padding(top = 10.dp)) {
                    RoomButton(if (risk) "No longer a risk" else "It does this now", { handling = null; change { vm.work.closeItem(row.id) } }, Modifier.testTag("room_item_close"))
                    if (words.isNotBlank() && words.trim() != row.text) RoomButton("Save the words", { handling = null; change { vm.work.setItemText(row.id, words) } }, kind = Button.QUIET)
                    RoomButton("Where it came from", { handling = null; scope.launch { openSource(nav, vm, database, context, row.id) } }, kind = Button.TEXT)
                }
            }
        }
    }
    if (deleting) RoomTheme {
        RoomSheet("Delete ${project?.project?.name.orEmpty()}?", { deleting = false }) {
            Quiet("It goes to the Trash for 30 days, and you can bring it back from Projects. Its notes and tasks are kept.")
            Cta {
                RoomButton("Delete it", { deleting = false; vm.trashProject(projectId); nav.popBackStack() }, Modifier.testTag("room_delete_yes"))
                RoomButton("Keep it", { deleting = false }, kind = Button.QUIET)
            }
        }
    }
    if (renaming) notebook?.let { p ->
        AskLine("Rename", "Project name", "Save", p.name, onDismiss = { renaming = false }) { name ->
            renaming = false
            scope.launch { vm.updateProject(p, name = name).join(); picture.reload() }
        }
    }
    whyOf?.let { WhyDecided(nav, vm, it) { whyOf = null; picture.reload() } }
    if (tracking) RoomTheme {
        NewTrackerSheet({ what, columns ->
            tracking = false
            scope.launch {
                if (pictures.startTracker(projectId, what, columns) == null) Toast.makeText(context, "That is as many lists as one project can keep.", Toast.LENGTH_SHORT).show()
                picture.reload().join()
                picture.refresh()
            }
        }) { tracking = false }
    }
    project?.trackers?.firstOrNull { it.id == looking }?.let { t ->
        RoomTheme {
            TrackerSheet(
                t, noteTitle = { id -> project.notes.firstOrNull { it.id == id }?.let(ProjectPictureRepository::title) ?: "a note" }, openRef = { ref -> nav.go(RoomRoutes.note(ref.noteId, ref.quote)) },
                add = { cells -> change { pictures.editTracker(projectId, t.id) { it.copy(rows = it.rows + com.craftflowtechnologies.meetingmind.core.work.picture.TrackerRow(List(it.columns.size) { i -> cells.getOrElse(i) { "" } })) } } },
                takeOut = { row -> change { pictures.editTracker(projectId, t.id) { it.without(row) } } },
                stop = { looking = null; change { pictures.stopTracker(projectId, t.id) } }
            ) { looking = null }
        }
    }
    if (briefing) project?.takeIf { !it.locked }?.let { p ->
        fun text(ask: String, notes: Boolean) = com.craftflowtechnologies.meetingmind.core.work.picture.AiBrief.of(p, about.people.map { (_, name, role) -> if (role.isBlank()) name else "$name ($role)" }, about.client, ask, now, notes).orEmpty()
        RoomTheme {
            AiBriefSheet(
                p.project.name, ::text,
                copy = { words ->
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText(p.project.name, words))
                    briefing = false
                    Toast.makeText(context, "Copied. Paste it into your AI.", Toast.LENGTH_SHORT).show()
                },
                share = { words ->
                    briefing = false
                    com.craftflowtechnologies.meetingmind.core.work.Send.send(context, com.craftflowtechnologies.meetingmind.core.work.Channel.SHARE, com.craftflowtechnologies.meetingmind.core.work.OutgoingMessage(p.project.name, words), emptyList())
                }
            ) { briefing = false }
        }
    }
    if (tidying) TidySheet(
        projectId = projectId, projectName = project?.project?.name.orEmpty(), fullAccess = DeepSynthesisWorkspace.hasPaidAccess(context), viewModel = vm,
        onOpenPaywall = { tidying = false; nav.go(Routes.paywallRoute("PREMIUM_ACTION")) },
        onDismiss = { tidying = false; picture.reload() }
    )
    if (dialOpen) notebook?.let { p ->
        ZuriDialDialog(
            current = ZuriDials.of(p.propertiesJson), mayHandle = remember { ZuriDialGate.mayHandle(app) }, locked = project?.locked == true,
            onDismiss = { dialOpen = false },
            onOpenPaywall = { dialOpen = false; nav.go(Routes.paywallRoute("PREMIUM_ACTION")) }
        ) { dial -> dialOpen = false; vm.updateProject(p, dial = dial) }
    }
}

// ------------------------------------------------------------------ share

/** The parts of a project's page that can leave the phone. Locked projects share nothing. */
internal fun shareParts(s: ProjectState?): List<SharePart> {
    if (s == null || s.locked) return emptyList()
    fun part(title: String, lines: List<String>) = lines.takeIf { it.isNotEmpty() }?.let { SharePart(title, it.take(12)) }
    return listOfNotNull(
        part("Where it stands", s.picture.parts.filterIsInstance<PagePart.Stands>().map { it.text.text }),
        part("Key facts", s.picture.facts.filter { !it.disagrees }.map { "${it.label}: ${it.current.value}" }),
        part("Decided", s.rows.filter { it.kind == RowKind.DECISION && !it.done && !it.toConfirm }.map { it.text }),
        part("Still to do", s.rows.filter { (it.kind == RowKind.TASK || it.kind == RowKind.PROMISE) && !it.done }.map { r -> r.text + (r.owner?.let { " ($it)" } ?: "") }),
        part("Open questions", s.rows.filter { it.kind == RowKind.QUESTION && !it.done }.map { it.text }),
        part("Risks", s.rows.filter { it.kind == RowKind.RISK && !it.done }.map { it.text })
    )
}

internal fun shareText(project: String, parts: List<SharePart>): String =
    "$project: where we are\n" + parts.joinToString("") { p -> "\n${p.title}\n" + p.lines.joinToString("") { "• $it\n" } }

private fun sharePage(projectId: String, project: String, parts: List<SharePart>) = com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPage(
    "share_$projectId", projectId, "$project: where we are", com.craftflowtechnologies.meetingmind.core.work.pages.PageAudience.CLIENT,
    parts.flatMapIndexed { i, p ->
        p.lines.mapIndexed { j, line ->
            com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent(
                "c$i-$j", com.craftflowtechnologies.meetingmind.core.work.pages.ComponentType.CALLOUT, title = if (j == 0) p.title else "", text = "• $line"
            )
        }
    }
)

@Composable
private fun RoomShare(nav: NavController, projectId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember { MeetMindDatabase.getInstance(context) }
    val state by produceState<ProjectState?>(null, projectId) { value = ProjectPictureRepository(database).state(projectId) }
    var off by remember { mutableStateOf(emptySet<String>()) }
    var circle by remember { mutableStateOf(false) }
    val parts = shareParts(state)
    val chosen = parts.filter { it.title !in off }
    val name = state?.project?.name.orEmpty()

    fun send(intent: android.content.Intent) = runCatching { context.startActivity(android.content.Intent.createChooser(intent, "Share")) }
        .onFailure { Toast.makeText(context, "Nothing on this phone can take it.", Toast.LENGTH_SHORT).show() }
    fun export(mime: String, write: () -> java.io.File) {
        scope.launch {
            val file = withContext(Dispatchers.IO) { runCatching(write).getOrNull() }
            if (file == null) Toast.makeText(context, "Couldn't make the file.", Toast.LENGTH_SHORT).show()
            else send(com.craftflowtechnologies.meetingmind.feature.work.pages.PageExport.shareIntent(context, file, mime))
        }
    }
    SharePage(
        name, worldColour(projectId), parts, off, { off = if (it in off) off - it else off + it },
        ShareActions(
            back = { nav.popBackStack() },
            text = { send(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_SUBJECT, "$name: where we are").putExtra(android.content.Intent.EXTRA_TEXT, shareText(name, chosen))) },
            pdf = { export("application/pdf") { com.craftflowtechnologies.meetingmind.feature.work.pages.PageExport.writePdf(context, sharePage(projectId, name, chosen), emptyMap()) } },
            image = { export("image/png") { com.craftflowtechnologies.meetingmind.feature.work.pages.PageExport.writeImage(context, sharePage(projectId, name, chosen), emptyMap()) } },
            circle = { circle = true },
            shape = { nav.go(Routes.projectPageNewRoute(projectId)) }
        )
    )
    if (circle) ShareToCircleSheet(meetingTitle = "$name: where we are", summary = shareText(name, chosen), decisions = emptyList(), tasks = emptyList(), onDismiss = { circle = false },
        onNavigateCreateCircle = { circle = false; nav.go(Routes.circleCreateRoute("work")) },
        onShared = { to, _ -> circle = false; Toast.makeText(context, "Shared to $to", Toast.LENGTH_SHORT).show() }
    )
}

// ------------------------------------------------------------------ promises

@Composable
private fun rememberPromises(nav: NavController, projectId: String? = null): Pair<PromisesState, PromisesActions> {
    val vm = workViewModel(nav)
    val room = roomViewModel(nav)
    val now = rememberNow()
    val mine by vm.youOwe.collectAsState()
    val theirs by vm.theyOwe.collectAsState()
    val unclear by vm.unclear.collectAsState()
    val state by room.state.collectAsState()
    var nudging by remember { mutableStateOf<WorkTask?>(null) }
    var adding by remember { mutableStateOf(false) }
    val projects = remember(state.projects) { state.projects.flatMap { s -> s.rows.map { it.id to s.project.name } }.toMap() }
    nudging?.let { NudgeSheet(it, vm) { nudging = null } }
    if (adding) AskLine("New task", QUICK, "Add", onDismiss = { adding = false }) { adding = false; vm.quickAdd(it, projectId) }
    val here = projectId?.let { id -> state.projects.firstOrNull { it.project.id == id }?.rows.orEmpty().map { it.id }.toSet() }
    return PromisesState(now, mine.filter { here == null || it.id in here }, theirs.filter { here == null || it.id in here }, projects, unclear.map { it.id to it.text }) to PromisesActions(
        back = { nav.popBackStack() },
        tick = { vm.toggle(it) },
        open = { nav.go(RoomRoutes.promise(it.id)) },
        nudge = { nudging = it },
        newTask = { adding = true },
        add = { vm.quickAdd(it) },
        board = { nav.go(RoomRoutes.board()) },
        tomorrow = { vm.snooze(it, 1) },
        settle = { id, yours -> unclear.firstOrNull { it.id == id }?.let { i -> if (yours == null) vm.dismissUnclear(i) else vm.settleUnclear(i, yours) } },
        doing = { t, on -> vm.setDoing(t, on) },
        organise = { nav.go(Routes.TASKS) },
        plan = { nav.go(Routes.TASKS_PLAN) }
    )
}

@Composable
private fun RoomPromise(nav: NavController, id: String) {
    val vm = workViewModel(nav)
    val room = roomViewModel(nav)
    val now = rememberNow()
    val mine by vm.youOwe.collectAsState()
    val theirs by vm.theyOwe.collectAsState()
    val people by vm.everyone.collectAsState()
    val titles by vm.titles.collectAsState()
    val projects by room.state.collectAsState()
    var nudging by remember { mutableStateOf(false) }
    val task = (mine + theirs).firstOrNull { it.id == id }
    val project = projects.projects.firstOrNull { s -> s.rows.any { it.id == id } }
    val evidence by produceState<Pair<String?, Long?>>(null to null, id, task?.noteId) {
        val e = room.quoteFor(id)
        value = e?.quote to e?.startMs
    }
    val meetingId = task?.meetingId
    val at = evidence.second ?: task?.startMs
    val source = meetingId?.let { titles[it] ?: "A recording" } ?: project?.notes?.firstOrNull { it.id == task?.noteId }?.let { ProjectPictureRepository.title(it) }
    PromisePage(
        PromiseState(
            now = now, loading = false, task = task,
            person = task?.let { t -> people.firstOrNull { it.id == t.personId }?.name ?: t.ownerName },
            personId = task?.personId, project = project?.project?.name, projectId = project?.project?.id,
            quote = evidence.first, source = source
        ),
        PromiseActions(
            back = { nav.popBackStack() },
            tick = { task?.let { vm.toggle(it) } },
            nudge = { nudging = true },
            move = { days -> task?.let { vm.snooze(it, days) } },
            doing = { on -> task?.let { vm.setDoing(it, on) } },
            play = meetingId?.let { m -> { nav.go(Routes.meetingDetailRoute(m, at)) } },
            person = { nav.go(Routes.workPersonRoute(it)) },
            project = { nav.go(Routes.projectPictureRoute(it)) },
            note = task?.noteId?.let { n -> { nav.go(RoomRoutes.note(n)) } },
            full = task?.id?.takeIf { !it.startsWith("item_") }?.let { t -> { nav.go(Routes.tasksOpenRoute(taskId = t)) } }
        ),
        roomNav(nav, mine.any { RoomRules.isLate(it, now) }).let { bar -> task?.let { t -> bar.copy(ask = { nav.go(RoomRoutes.askTask(t.id, t.title)) }) } ?: bar }
    )
    if (nudging) task?.let { NudgeSheet(it, vm) { nudging = false } }
}

// ------------------------------------------------------------------ meetings and prepare

@Composable
private fun RoomMeetings(nav: NavController) {
    val vm = workViewModel(nav)
    val room = roomViewModel(nav)
    val now = rememberNow()
    val state by room.state.collectAsState()
    val recent by vm.recentWork.collectAsState()
    var recording by remember { mutableStateOf(false) }
    val settings by vm.settings.collectAsState()
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { room.load() }
    MeetingsPage(
        MeetingsState(now, state.meetings, recent, state.calendar || state.loading),
        MeetingsActions(
            back = { nav.popBackStack() },
            prepare = { nav.go(RoomRoutes.prepareEvent(it.key)) },
            book = { nav.go(Routes.schedulerRoute()) },
            record = { recording = true },
            open = { r ->
                nav.go(if (r.kind == com.craftflowtechnologies.meetingmind.feature.work.WorkRecent.Kind.TO_REVIEW) Routes.wrapUpRoute(r.meetingId) else Routes.meetingDetailRoute(r.meetingId))
            },
            allowCalendar = { allow.launch(Manifest.permission.READ_CALENDAR) }
        ),
        roomNav(nav, lateFlag(vm, now))
    )
    if (recording) RecordTypeSheet(
        startsFor(settings.profile).filter { Workflows.isRecordable(it.type) },
        onPick = { type -> recording = false; nav.go(Routes.recordTypeRoute(type)) },
        onDismiss = { recording = false }
    )
}

@Composable
private fun RoomPrepare(nav: NavController, kind: String, id: String) {
    val context = LocalContext.current
    val vm = workViewModel(nav)
    val room = roomViewModel(nav)
    val now = rememberNow()
    val state by room.state.collectAsState()
    val settings by vm.settings.collectAsState()
    val scope = rememberCoroutineScope()
    val pending = PendingPrepare.event.collectAsState().value
    // Kept for this visit, so the reminder is not acted on twice and the page does not lose its meeting.
    var held by remember { mutableStateOf(pending?.takeIf { kind == "event" && it.key == id }) }
    LaunchedEffect(Unit) { if (held != null) PendingPrepare.event.value = null }
    val target by produceState<PrepTarget?>(null, kind, id, state.loading, held) {
        value = if (kind == "event") (held ?: room.event(id))?.let { PrepTarget.Event(it) }
        else runCatching { ContextType.valueOf(kind) }.getOrNull()?.let { PrepTarget.Entity(it, id) }
    }
    var version by remember { mutableStateOf(0) }
    val pack by produceState<PrepPack?>(null, target, version) {
        value = when (val t = target) {
            is PrepTarget.Event -> vm.prepare.forEvent(t.event)
            is PrepTarget.Entity -> vm.prepare.forEntity(t.type, t.id)
            null -> null
        }
    }
    val projectId by produceState<String?>(null, target) {
        value = when (val t = target) {
            is PrepTarget.Entity -> t.id.takeIf { t.type == ContextType.PROJECT }
            is PrepTarget.Event -> vm.context.resolveEvent(t.event).projectId
            null -> null
        }
    }
    val key = target?.let { PrepAsk.key(it) }
    val store = remember { PrefsPrepAgendaStore(context) }
    val offs = remember { context.getSharedPreferences("prep_agenda_off", Context.MODE_PRIVATE) }
    var own by remember(key) { mutableStateOf(key?.let { store.read(it) }.orEmpty().lines().filter { it.isNotBlank() }) }
    var off by remember(key) { mutableStateOf(key?.let { offs.getStringSet(it, emptySet()) }.orEmpty().toSet()) }
    var ask by remember { mutableStateOf<String?>(null) }
    var recording by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf<SourceRef?>(null) }

    val event = (target as? PrepTarget.Event)?.event
    val title = event?.title?.ifBlank { "this meeting" } ?: pack?.title.orEmpty()
    fun agenda(): String = (pack?.agenda.orEmpty().filter { it.itemId !in off }.map { it.text } + own).joinToString("\n")
    fun save(lines: List<String>) { own = lines; key?.let { store.write(it, lines.joinToString("\n")) } }

    PreparePage(
        PrepareState(
            now = now, title = title,
            whenWords = event?.let { RoomRules.timeWords(it.begin, now) },
            people = event?.people.orEmpty().map { it to it },
            pack = pack, own = own, off = off
        ),
        PrepareActions(
            back = { nav.popBackStack() },
            record = { recording = true },
            grill = { ask = PrepAsk.grill(title, agenda()) },
            prepareMe = { ask = PrepAsk.prepare(title, agenda()) },
            addLine = { save(own + it) },
            removeLine = { save(own - it) },
            toggle = { line -> off = if (line in off) off - line else off + line; key?.let { offs.edit().putStringSet(it, off).apply() } },
            source = { itemId -> scope.launch { source = SourceRef(itemId = itemId, meetingId = vm.evidenceOf(itemId)?.first) } },
            lastTime = { pack?.lastMeeting?.let { l -> nav.go(Routes.meetingDetailRoute(l.meetingId, l.startMs)) } },
            done = { itemId -> scope.launch { room.items.setStatus(itemId, ItemStatus.COMPLETED); version++ } }
        ),
        roomNav(nav, lateFlag(vm, now))
    )

    source?.let { s ->
        SourceSheet(source = s, onOpenInTranscript = { m, at -> source = null; nav.go(Routes.meetingDetailRoute(m, at)) }, onDismiss = { source = null })
    }
    if (recording) RecordTypeSheet(
        startsFor(settings.profile).filter { Workflows.isRecordable(it.type) },
        onPick = { type ->
            recording = false
            vm.newNote(type, projectId) { noteId -> nav.navigate(Routes.recordEventRoute(noteId, type, "${type.displayName} · $title", null)) }
        },
        onDismiss = { recording = false }
    )
    ask?.let { message ->
        val zuri = viewModel<WorkZuriViewModel>()
        val session = remember(projectId) { projectId?.let(zuri::forProject) ?: zuri.work }
        LaunchedEffect(message) { session.send(message) }
        AssistantSheet(session = session, onOpenNote = { nav.go(Routes.noteRoute(it)) }, onOpenTasks = {}, onDismiss = { ask = null })
    }
}

// ------------------------------------------------------------------ the library and one note

private fun words(n: NoteEntity) = n.plainText.split(Regex("\\s+")).count { it.isNotBlank() }

@Composable
private fun RoomLibrary(nav: NavController) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val notes by remember { vm.work.observeWorkNotes(500) }.collectAsState(initial = emptyList())
    val projects by vm.projects.collectAsState()
    val names = remember(projects) { projects.associate { it.notebook.id to it.notebook.name } }
    val tasks by vm.myTasks.collectAsState()
    val withTasks = remember(tasks) { tasks.mapNotNull { it.noteId }.toSet() }
    val recorded by produceState(emptySet<String>(), notes.size) { value = vm.work.noteIndicators(notes.map { it.id }).filterValues { it.hasRecording }.keys }
    LibraryPage(
        notes.map { n ->
            LibraryEntry(
                n.id, n.notebookId, names[n.notebookId] ?: "Not in a project", ProjectPictureRepository.title(n),
                "${noteKind(n.workflow)} · ${RoomRules.timeWords(n.updatedAt, now)}", n.plainText, n.updatedAt,
                meeting = vm.work.isWork(n.workflow), recorded = n.id in recorded, openTasks = n.id in withTasks
            )
        },
        open = { nav.go(RoomRoutes.note(it)) },
        write = { vm.newBlankNote(null) { nav.navigate(Routes.noteRoute(it)) } },
        back = { nav.popBackStack() },
        nav = roomNav(nav, lateFlag(vm, now))
    )
}

/** A note's paragraphs, each marked when something was taken from it. */
internal fun passagesOf(text: String, marks: List<Pair<String, String>>, opened: String = ""): List<Passage> {
    fun flat(s: String) = s.lowercase().replace(Regex("\\s+"), " ").trim()
    val wanted = flat(opened)
    fun here(f: String) = wanted.length > 2 && (wanted in f || (f.length > 24 && f in wanted))
    return text.split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() }.map { p ->
        val f = flat(p)
        Passage(p, marks.firstOrNull { (quote, _) -> flat(quote).length > 8 && flat(quote).let { q -> q in f || (f.length > 24 && f in q) } }?.second, here(f))
    }
}

@Composable
private fun RoomNote(nav: NavController, noteId: String, quote: String = "") {
    val context = LocalContext.current
    val vm = workViewModel(nav)
    val now = rememberNow()
    val database = remember { MeetMindDatabase.getInstance(context) }
    var version by remember { mutableStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { version++ }
    val loaded by produceState<Pair<NoteEntity?, List<Passage>>?>(null, noteId, version) {
        val note = database.noteDao().getById(noteId)
        val project = note?.notebookId?.let { runCatching { ProjectPictureRepository(database).state(it) }.getOrNull() }
        val marks = mutableListOf<Pair<String, String>>()
        project?.let { s ->
            s.picture.facts.forEach { f -> f.values.filter { it.ref.noteId == noteId }.forEach { marks += it.ref.quote to f.label } }
            s.picture.parts.filterIsInstance<PagePart.Stands>().filter { it.text.ref.noteId == noteId }.forEach { marks += it.text.ref.quote to "Where it stands" }
            s.rows.filter { it.kind == RowKind.DECISION || it.kind == RowKind.PROMISE }.forEach { r ->
                database.itemDao().evidenceFor(r.id).filter { it.noteId == noteId }.forEach { e ->
                    marks += e.quote to if (r.kind == RowKind.DECISION) "Decision" else if (r.owner == null) "Your promise" else "${r.owner} promised"
                }
            }
        }
        value = note to passagesOf(note?.plainText.orEmpty(), marks, quote)
    }
    val note = loaded?.first
    val scope = rememberCoroutineScope()
    val cleaner = remember { com.craftflowtechnologies.meetingmind.ai.work.NoteCleaner(database) }
    var clean by remember(noteId) { mutableStateOf<String?>(null) }
    var tidying by remember(noteId) { mutableStateOf(false) }
    var asked by remember(noteId) { mutableStateOf(false) }
    var tidyNotice by remember(noteId) { mutableStateOf<String?>(null) }
    val locked by produceState(true, note?.notebookId) {
        value = note?.isPrivate == true || com.craftflowtechnologies.meetingmind.ai.work.KeepItMovingRules.isConfidentialProject(note?.notebookId?.let { database.notebookDao().getById(it) }?.propertiesJson)
    }
    LaunchedEffect(note) { clean = note?.let { cleaner.current(it) } }
    fun tidy() = scope.launch {
        asked = true; tidying = true; tidyNotice = null
        clean = note?.let { n -> com.craftflowtechnologies.meetingmind.ai.work.ZuriReading.cloudModel(context)?.let { runCatching { cleaner.make(n, it) }.getOrNull() } }
        if (clean == null) tidyNotice = "Zuri could not make a tidy copy that keeps every word of yours. " + (com.craftflowtechnologies.meetingmind.core.work.WorkAiStatus.now(context).line ?: "Try again in a moment.")
        tidying = false
    }
    NotePage(
        tidy = NoteTidy(clean, tidying, asked, tidyNotice, make = if (locked || note == null || note.plainText.length < 200) null else ({ tidy() })),
        kicker = note?.let { "${noteKind(it.workflow)} · ${RoomRules.timeWords(it.createdAt, now)} · ${RoomRules.count(words(it), "word")}" } ?: "Note",
        title = note?.let { ProjectPictureRepository.title(it) }.orEmpty(),
        passages = loaded?.second.orEmpty(),
        loading = loaded == null,
        edit = { nav.go(Routes.noteRoute(noteId)) },
        ask = { nav.go(RoomRoutes.askNote(noteId, note?.let { ProjectPictureRepository.title(it) }.orEmpty())) },
        back = { nav.popBackStack() },
        nav = roomNav(nav, lateFlag(vm, now)).copy(ask = { nav.go(RoomRoutes.askNote(noteId, note?.let { ProjectPictureRepository.title(it) }.orEmpty())) })
    )
}

// ------------------------------------------------------------------ people

@Composable
private fun RoomPeople(nav: NavController) {
    val vm = workViewModel(nav)
    val twins by vm.duplicates.collectAsState()
    val now = rememberNow()
    val people by vm.everyone.collectAsState()
    val orgs by vm.organisations.collectAsState()
    val mine by vm.youOwe.collectAsState()
    val theirs by vm.theyOwe.collectAsState()
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsState()
    val quiet by produceState<List<Triple<String, String, String>>>(emptyList(), people.size, orgs.size, settings.quietDays) {
        value = com.craftflowtechnologies.meetingmind.core.work.Pulse(vm.work.database).goneQuiet(quietDays = settings.quietDays).mapNotNull { r -> r.entityId?.let { Triple(it, r.title, r.detail) } }
    }
    PeoplePage(
        people.filter { !it.isSelf }.map { p -> PersonLine(p, mine.count { !it.done && it.personId == p.id }, theirs.count { !it.done && it.personId == p.id }) }
            .sortedByDescending { it.youOwe + it.owesYou },
        orgs, open = { nav.go(Routes.workPersonRoute(it)) },
        add = { name -> vm.addPerson(name, null, null, null, null) { nav.go(Routes.workPersonRoute(it)) } },
        back = { nav.popBackStack() }, nav = roomNav(nav, mine.any { RoomRules.isLate(it, now) }),
        twins = twins.map { (a, b) -> if (a.name.length > b.name.length) b to a else a to b }, same = { a, b -> vm.merge(a, b) }, different = { a, b -> vm.markDifferent(a, b) },
        quiet = quiet, addOrganisation = { name -> scope.launch { nav.go(Routes.workPersonRoute(vm.people.createOrganisation(name).id)) } }
    )
}

/** A person, on the new page; an organisation, or "everything", on the page Work already had. */
@Composable
fun RoomPerson(nav: NavController, personId: String) {
    val vm = workViewModel(nav)
    val room = roomViewModel(nav)
    val now = rememberNow()
    val people by vm.everyone.collectAsState()
    val mine by vm.youOwe.collectAsState()
    val theirs by vm.theyOwe.collectAsState()
    val state by room.state.collectAsState()
    val notes by remember(personId) { vm.notesWith(personId) }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf(false) }
    var version by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var nudging by remember { mutableStateOf<WorkTask?>(null) }
    var adding by remember { mutableStateOf(false) }
    val person = people.firstOrNull { it.id == personId }
    val organisations by vm.organisations.collectAsState()
    val organisation = organisations.firstOrNull { it.id == personId }
    if (organisation != null) { RoomOrganisation(nav, vm, organisation, now); return }
    val duplicates by vm.duplicates.collectAsState()
    val twin = duplicates.firstOrNull { it.first.id == personId || it.second.id == personId }
    val more by produceState(PersonMore(), person, twin, version) {
        value = withContext(Dispatchers.IO) { personMore(vm, personId, now) }.copy(
            organisation = organisations.firstOrNull { it.id == person?.orgId }, twin = twin?.let { if (it.first.id == personId) it.second else it.first }
        )
    }
    val meeting = person?.let { p -> state.meetings.firstOrNull { m -> m.people.any { it.equals(p.name, true) } } }
    PersonPage(
        PersonState(
            now = now, person = person,
            youOwe = mine.filter { it.personId == personId },
            owesYou = theirs.filter { it.personId == personId },
            notes = notes.map { Triple(it.id, it.title.ifBlank { "Untitled" }, RoomRules.timeWords(it.updatedAt, now)) },
            meeting = meeting, more = more
        ),
        PersonActions(
            more = PersonMoreActions(
                edit = { editing = true }, openPerson = { nav.go(Routes.workPersonRoute(it)) }, openProject = { nav.go(Routes.projectPictureRoute(it)) },
                forget = { id -> scope.launch { room.items.setStatus(id, ItemStatus.CANCELLED); version++ } },
                // The one with more behind it is kept; the other's things move across.
                same = { more.twin?.let { t -> if (person != null) { if (t.name.length > person.name.length) { vm.merge(person, t); nav.go(Routes.workPersonRoute(t.id)) } else vm.merge(t, person); version++ } } },
                different = { more.twin?.let { t -> person?.let { vm.markDifferent(it, t) } } },
                entry = { e -> scope.launch { openEntry(nav, vm, context, e) } },
                brief = { nav.navigate(Routes.brief(com.craftflowtechnologies.meetingmind.core.work.BriefKind.RELATIONSHIP, personId)) }
            ),
            back = { nav.popBackStack() },
            tick = { vm.toggle(it) },
            openTask = { nav.go(RoomRoutes.promise(it.id)) },
            nudge = { nudging = it },
            prepare = { meeting?.let { nav.go(RoomRoutes.prepareEvent(it.key)) } },
            book = { nav.go(Routes.schedulerRoute()) },
            ask = { nav.go(RoomRoutes.ask(ContextType.PERSON, personId, person?.name ?: "them")) },
            addTask = { adding = true },
            openNote = { nav.go(RoomRoutes.note(it)) },
        ),
        roomNav(nav, mine.any { RoomRules.isLate(it, now) }).copy(ask = { nav.go(RoomRoutes.ask(ContextType.PERSON, personId, person?.name ?: "them")) })
    )
    if (editing && person != null) PersonSheet(person, more.organisation?.name, save = { p, org ->
        editing = false
        scope.launch { vm.people.update(p); if (p.name != person.name) vm.people.rename(p.id, p.name); if (org != more.organisation?.name) vm.setOrganisation(p, org).join(); version++ }
    }, remove = { editing = false; vm.deletePerson(person); nav.popBackStack() }) { editing = false }
    nudging?.let { NudgeSheet(it, vm) { nudging = null } }
    if (adding) AskLine("Something you owe ${person?.name?.substringBefore(' ').orEmpty()}", "What is it?", "Add", onDismiss = { adding = false }) { adding = false; vm.addTask(it, forPersonId = personId) }
}

/** What the person told Zuri to remember. */
@Composable
private fun RoomMemory(nav: NavController) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val scope = rememberCoroutineScope()
    val dao = remember { vm.work.database.zuriDao() }
    val memories by remember { dao.observeMemory() }.collectAsState(initial = emptyList())
    val projects by vm.projects.collectAsState()
    MemoryPage(
        memories, projects.associate { it.notebook.id to it.notebook.name },
        save = { was, words ->
            val at = System.currentTimeMillis()
            scope.launch { dao.upsertMemory(was?.copy(text = words, updatedAt = at) ?: com.craftflowtechnologies.meetingmind.core.database.ZuriMemoryEntity("mem_${java.util.UUID.randomUUID()}", null, words, at, at)) }
        },
        forget = { m -> scope.launch { dao.forget(m.id) } }, back = { nav.popBackStack() }, nav = roomNav(nav, lateFlag(vm, now))
    )
}

@Composable
private fun RoomMap(nav: NavController, projectId: String) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val project by remember(projectId) { vm.project(projectId) }.collectAsState(initial = null)
    val graph by produceState<com.craftflowtechnologies.meetingmind.core.work.XRayGraph?>(null, projectId) { value = runCatching { vm.loadProjectXRay(projectId) }.getOrNull() }
    var why by remember { mutableStateOf<String?>(null) }
    MapPage(
        project?.name.orEmpty(), graph,
        open = { n ->
            when (n.type) {
                com.craftflowtechnologies.meetingmind.core.work.XRayNodeType.PERSON -> nav.go(Routes.workPersonRoute(n.id))
                com.craftflowtechnologies.meetingmind.core.work.XRayNodeType.MEETING -> nav.go(Routes.meetingDetailRoute(n.id))
                com.craftflowtechnologies.meetingmind.core.work.XRayNodeType.TASK -> nav.go(RoomRoutes.promise(n.id))
                com.craftflowtechnologies.meetingmind.core.work.XRayNodeType.DECISION -> why = n.id
                com.craftflowtechnologies.meetingmind.core.work.XRayNodeType.RISK -> scope.launch { openSource(nav, vm, vm.work.database, context, n.id) }
                com.craftflowtechnologies.meetingmind.core.work.XRayNodeType.PROJECT -> nav.go(Routes.projectPictureRoute(projectId))
            }
        },
        back = { nav.popBackStack() }, nav = roomNav(nav, lateFlag(vm, now))
    )
    why?.let { WhyDecided(nav, vm, it) { why = null } }
}

/** Offers to make a project of loose notes that keep naming the same thing. Turned down once, it is not offered again. */
@Composable
private fun ProjectIdea(nav: NavController, vm: WorkViewModel, names: List<String>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("work_state", Context.MODE_PRIVATE) }
    var no by remember { mutableStateOf(prefs.getStringSet("ideas_no", emptySet()).orEmpty()) }
    val loose by remember { vm.work.observeWorkNotes(300) }.collectAsState(initial = emptyList())
    val projects by vm.projects.collectAsState()
    val idea by produceState<com.craftflowtechnologies.meetingmind.core.work.ProjectIdeas.Idea?>(null, loose, names, no) {
        val homes = projects.map { it.notebook.id }.toSet()
        value = withContext(Dispatchers.Default) {
            com.craftflowtechnologies.meetingmind.core.work.ProjectIdeas.find(
                loose.filter { it.notebookId !in homes && !it.isPrivate }.map { com.craftflowtechnologies.meetingmind.core.work.ProjectIdeas.Loose(it.id, it.title, it.plainText) }, names, no
            )
        }
    }
    idea?.let { found ->
        IdeaCard(found, make = { name ->
            vm.newProject(name, null, false) { id -> scope.launch { found.noteIds.forEach { vm.work.setProject(it, id) }; nav.go(Routes.projectPictureRoute(id)) } }
        }) {
            no = no + found.key
            prefs.edit().putStringSet("ideas_no", no).apply()
        }
    }
}

/** What was said about someone, the projects you share and what happened, from your own record. */
private suspend fun personMore(vm: WorkViewModel, personId: String, now: Long): PersonMore {
    val database = vm.work.database
    val items = vm.context.items(ContextType.PERSON, personId)
    val names = items.mapNotNull { it.projectId }.distinct().mapNotNull { id -> database.notebookDao().getById(id)?.takeIf { it.deletedAt == null }?.let { id to it.name } }
    return PersonMore(
        projects = names,
        known = items.filter { it.itemKind != ItemKind.COMMITMENT && it.itemKind != ItemKind.QUESTION && !it.itemStatus.isEnd }.sortedByDescending { it.createdAt }.take(8)
            .map { i -> Triple(i.id, i.text, listOfNotNull(i.meetingId?.let { database.meetingDao().getMeetingById(it)?.title?.ifBlank { null } }, RoomRules.timeWords(i.createdAt, now)).joinToString(" · ")) },
        story = vm.context.timeline(ContextType.PERSON, personId)
    )
}

/** Opens the meeting a moment in the story stands for, or where the thing was said. */
private suspend fun openEntry(nav: NavController, vm: WorkViewModel, context: Context, e: com.craftflowtechnologies.meetingmind.core.work.TimelineEntry) {
    val item = e.itemId
    if (item != null) openSource(nav, vm, vm.work.database, context, item) else e.meetingId?.let { nav.go(Routes.meetingDetailRoute(it)) }
}

@Composable
private fun RoomOrganisation(nav: NavController, vm: WorkViewModel, o: com.craftflowtechnologies.meetingmind.core.work.WorkPerson, now: Long) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableStateOf(0) }
    val members by remember(o.id) { vm.members(o.id) }.collectAsState(initial = emptyList())
    val s by produceState(OrganisationState(now, o), o, version) {
        value = withContext(Dispatchers.IO) {
            val row = vm.work.database.peopleDao().getById(o.id)
            OrganisationState(
                now, o, about = row?.description.orEmpty(), links = com.craftflowtechnologies.meetingmind.core.work.ContextRepository.list(row?.urlsJson ?: "[]"),
                projects = vm.context.projectsOf(o.id).map { it.id to it.name },
                open = vm.context.items(ContextType.ORG, o.id).filter { it.itemStatus in setOf(ItemStatus.OPEN, ItemStatus.UNCLEAR, ItemStatus.PROPOSED) }.sortedBy { it.dueAt ?: Long.MAX_VALUE }.take(20)
                    .map { i -> Triple(i.id, i.text, listOfNotNull(i.itemKind.name.lowercase().replaceFirstChar(Char::uppercase), i.dueAt?.let { RoomRules.dueWords(it, now) }).joinToString(" · ")) },
                story = vm.context.timeline(ContextType.ORG, o.id)
            )
        }
    }
    val ask = { nav.go(RoomRoutes.ask(ContextType.ORG, o.id, o.name)) }
    OrganisationPage(
        s.copy(people = members),
        OrganisationActions(
            back = { nav.popBackStack() }, openPerson = { nav.go(Routes.workPersonRoute(it)) }, openProject = { nav.go(Routes.projectPictureRoute(it)) },
            openItem = { id -> scope.launch { openSource(nav, vm, vm.work.database, context, id) } },
            entry = { e -> scope.launch { openEntry(nav, vm, context, e) } },
            brief = { nav.navigate(Routes.brief(com.craftflowtechnologies.meetingmind.core.work.BriefKind.CLIENT, o.id)) }, ask = ask,
            save = { name, about, links ->
                scope.launch {
                    if (name != o.name) vm.people.rename(o.id, name)
                    val row = vm.work.database.peopleDao().getById(o.id)
                    vm.context.setOrgDetails(o.id, com.craftflowtechnologies.meetingmind.core.work.ContextRepository.list(row?.domainsJson ?: "[]"), about, links, com.craftflowtechnologies.meetingmind.core.work.ContextRepository.map(row?.propertiesJson ?: "{}"))
                    version++
                }
            },
            remove = { vm.deletePerson(o); nav.popBackStack() }
        ),
        roomNav(nav, lateFlag(vm, now)).copy(ask = ask)
    )
}

@Composable
private fun RoomSearch(nav: NavController) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    var query by rememberSaveable { mutableStateOf("") }
    val hits by produceState<List<com.craftflowtechnologies.meetingmind.core.work.WorkHit>?>(null, query) {
        value = null
        if (query.isNotBlank()) { delay(200); value = com.craftflowtechnologies.meetingmind.core.work.WorkSearch(vm.work.database).find(query) }
    }
    var why by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    SearchPage(
        query, { query = it }, hits,
        open = { h ->
            when (h.kind) {
                com.craftflowtechnologies.meetingmind.core.work.WorkHit.Kind.PROJECT -> nav.go(Routes.projectPictureRoute(h.id))
                com.craftflowtechnologies.meetingmind.core.work.WorkHit.Kind.PERSON -> nav.go(Routes.workPersonRoute(h.id))
                com.craftflowtechnologies.meetingmind.core.work.WorkHit.Kind.TASK -> nav.go(RoomRoutes.promise(h.id))
                com.craftflowtechnologies.meetingmind.core.work.WorkHit.Kind.DECISION -> why = h.id
                com.craftflowtechnologies.meetingmind.core.work.WorkHit.Kind.NOTE -> nav.go(RoomRoutes.note(h.id, h.quote))
                else -> scope.launch { openSource(nav, vm, vm.work.database, context, h.id) }
            }
        },
        everywhere = { nav.navigate(Routes.SEARCH) }, ask = { nav.go(RoomRoutes.ask()) }, back = { nav.popBackStack() }, nav = roomNav(nav, lateFlag(vm, now))
    )
    why?.let { WhyDecided(nav, vm, it) { why = null } }
}

/** Why one decision was made: the reason, the words, where, who, and what it replaced. */
@Composable
private fun WhyDecided(nav: NavController, vm: WorkViewModel, id: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = rememberNow()
    var version by remember { mutableStateOf(0) }
    var replacing by remember { mutableStateOf(false) }
    val why by produceState<Why?>(null, id, version) { value = withContext(Dispatchers.IO) { whyOf(vm.work.database, id, now) } }
    if (replacing) {
        ReplaceDecision(id) { replacing = false; onDismiss() }
        return
    }
    why?.let { w ->
        WhySheet(
            w,
            setReason = { text -> scope.launch { vm.work.database.itemDao().getById(id)?.let { vm.work.database.itemDao().update(it.copy(reason = text, updatedAt = System.currentTimeMillis())) }; version++ } },
            open = { onDismiss(); scope.launch { openSource(nav, vm, vm.work.database, context, id) } },
            replace = { replacing = true }, onDismiss = onDismiss
        )
    }
}

internal suspend fun whyOf(database: MeetMindDatabase, id: String, now: Long): Why? {
    val item = database.itemDao().getById(id)?.takeIf { it.deletedAt == null } ?: return null
    val said = database.itemDao().evidenceFor(id).firstOrNull()
    val meetingId = item.meetingId ?: said?.meetingId
    val meeting = meetingId?.let { database.meetingDao().getMeetingById(it) }
    val note = (item.noteId ?: said?.noteId ?: meeting?.noteId)?.let { database.noteDao().getById(it) }
    val chain = com.craftflowtechnologies.meetingmind.core.work.ItemRepository(database).chain(id)
    return Why(
        id, item.text, item.reason, said?.quote?.ifBlank { null },
        source = listOfNotNull(meeting?.title?.ifBlank { null } ?: note?.let { ProjectPictureRepository.title(it) } ?: "Written down by you", RoomRules.timeWords(item.createdAt, now)).joinToString(" · "),
        people = meeting?.noteId?.let { database.peopleDao().observeForNote(it).first() }.orEmpty().filter { !it.isSelf }.map { it.name },
        before = chain.filter { it.id != id && it.createdAt <= item.createdAt }.sortedByDescending { it.createdAt }.map { it.text }
    )
}

/** Writes what was decided instead. The old decision stays, marked as replaced. */
@Composable
private fun ReplaceDecision(id: String, done: () -> Unit) {
    val context = LocalContext.current
    AskLine("Replace this decision", "What was decided instead?", "Replace", onDismiss = done) { text ->
        LeavingScope.launch {
            val database = MeetMindDatabase.getInstance(context)
            val was = database.itemDao().getById(id) ?: return@launch
            val time = System.currentTimeMillis()
            com.craftflowtechnologies.meetingmind.core.work.ItemRepository(database)
                .supersede(id, was.copy(id = "item_${java.util.UUID.randomUUID()}", text = text, status = ItemStatus.ACTIVE.name, supersedesId = id, reason = null, createdAt = time, updatedAt = time))
        }
        done()
    }
}

// ------------------------------------------------------------------ decisions and ask

@Composable
private fun RoomDecisions(nav: NavController) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val log by vm.decisionLog.collectAsState()
    var why by remember { mutableStateOf<String?>(null) }
    fun line(d: com.craftflowtechnologies.meetingmind.core.database.FindingRow) =
        DecisionLine(d.id, d.text, listOf(d.meetingTitle.ifBlank { "Written down" }, RoomRules.timeWords(d.createdAt, now)).joinToString(" · "))
    fun open(id: String) {
        scope.launch { openSource(nav, vm, MeetMindDatabase.getInstance(context), context, id) }
    }
    DecisionsPage(
        proposed = log.filter { it.detail == "PROPOSED" }.map(::line),
        inForce = log.filter { it.detail == "ACTIVE" }.map(::line),
        replaced = log.filter { it.detail == "SUPERSEDED" }.map(::line),
        confirm = { id -> scope.launch { vm.work.confirmDecision(id) } },
        notDecided = { id -> scope.launch { vm.work.notDecided(id) } },
        open = ::open,
        why = { why = it },
        everything = { nav.go(RoomRoutes.QUESTIONS) },
        back = { nav.popBackStack() },
        nav = roomNav(nav, lateFlag(vm, now))
    )
    why?.let { WhyDecided(nav, vm, it) { why = null } }
}

/** Work's one Zuri, for the page it was opened from. The conversation is kept while the app is open. */
@Composable
private fun RoomAsk(nav: NavController, type: String, id: String, label: String) {
    val context = LocalContext.current
    val vm = workViewModel(nav)
    val now = rememberNow()
    val self = checkNotNull(androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current)
    val owner = remember(self) { runCatching { nav.getBackStackEntry(Routes.WORK) }.getOrNull() ?: self }
    val zuri = viewModel<WorkZuriViewModel>(viewModelStoreOwner = owner)
    val database = remember { MeetMindDatabase.getInstance(context) }
    // The project of the note or task on screen comes with it, so a locked project stays off the cloud.
    val session by produceState<com.craftflowtechnologies.meetingmind.feature.assistant.AssistantSession?>(null, type, id) {
        val project = when (type) {
            "NOTE" -> database.noteDao().getById(id)?.notebookId
            "TASK" -> if (id.startsWith("item_")) database.itemDao().getById(id)?.projectId else database.workDao().projectOfTask(id)
            else -> null
        }?.takeIf { database.notebookDao().getById(it)?.kind == "PROJECT" }
        value = zuri.forPage(type, id, label, project)
    }
    val s = session
    if (s == null) {
        AskPage(AskRoomState(scope = label), AskActions(back = { nav.popBackStack() }), roomNav(nav, lateFlag(vm, now)).copy(ask = {}))
        return
    }
    val turns by s.messages.collectAsState()
    val working by s.working.collectAsState()
    val busy by s.busyActionIds.collectAsState()
    val live by s.liveState.collectAsState()
    val heard by s.liveInputTranscript.collectAsState()
    val liveError by s.liveError.collectAsState()
    val scope by s.assistantScope.collectAsState()
    val off by produceState<String?>(null, working) {
        value = com.craftflowtechnologies.meetingmind.core.work.WorkAiStatus.now(context).line
    }
    val drafting = rememberCoroutineScope()
    val talking = live != com.craftflowtechnologies.meetingmind.ai.live.LiveSessionState.DISCONNECTED && live != com.craftflowtechnologies.meetingmind.ai.live.LiveSessionState.ERROR
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) s.startVoice() else s.voiceUnavailable("The microphone is off for this app. Turn it on in the phone's settings to talk to Zuri.")
    }
    androidx.compose.runtime.DisposableEffect(s) { onDispose { s.stopVoice() } }
    AskPage(
        AskRoomState(
            scope = label, turns = turns, working = working, busy = busy, voice = talking, heard = heard, off = liveError ?: off,
            suggestions = remember(scope) { s.suggestions().map { it.label to it.prompt } }
        ),
        AskActions(
            ask = s::send, stop = s::stop, retry = s::retry, clear = s::clear,
            confirm = { s.confirm(it) }, keep = { s.discard(it) }, undo = { s.undo(it) },
            source = { src ->
                when {
                    src.meetingId != null -> nav.go(Routes.meetingDetailRoute(src.meetingId, src.startMs))
                    src.noteId != null -> nav.go(RoomRoutes.note(src.noteId))
                    src.taskId != null -> nav.go(RoomRoutes.promise(src.taskId))
                }
            },
            note = { nav.go(RoomRoutes.note(it)) },
            send = { d ->
                drafting.launch {
                    val person = d.personId?.let { vm.people.get(it) }
                    val sent = com.craftflowtechnologies.meetingmind.core.work.Send.send(
                        context, if (person == null) com.craftflowtechnologies.meetingmind.core.work.Channel.SHARE else com.craftflowtechnologies.meetingmind.core.work.ChannelChooser.pick(listOf(person), vm.settings.value),
                        com.craftflowtechnologies.meetingmind.core.work.OutgoingMessage(d.subject, d.body), listOfNotNull(person)
                    )
                    if (!sent) Toast.makeText(context, "No app here can send that. Copy it instead.", Toast.LENGTH_SHORT).show()
                }
            },
            copy = { text ->
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Message", text))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            },
            voice = {
                when {
                    talking -> s.stopVoice()
                    androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED -> s.startVoice()
                    else -> mic.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            back = { nav.popBackStack() }
        ),
        roomNav(nav, lateFlag(vm, now)).copy(ask = {})
    )
}

/** Opens where an item was said or written, or says plainly that nothing is kept. */
private suspend fun openSource(nav: NavController, vm: WorkViewModel, database: MeetMindDatabase, context: Context, itemId: String) {
    val at = vm.evidenceOf(itemId)
    val note = database.itemDao().getById(itemId)?.noteId
    val quote = database.itemDao().evidenceFor(itemId).firstOrNull { it.noteId == note }?.quote
    when {
        at != null -> nav.go(Routes.meetingDetailRoute(at.first, at.second))
        note != null -> nav.go(RoomRoutes.note(note, quote))
        else -> Toast.makeText(context, "You added this by hand, so there is no note behind it.", Toast.LENGTH_SHORT).show()
    }
}

/** The sheet for one question, wired to the database. [done] runs after anything changed. */
@Composable
private fun QuestionActions(nav: NavController, id: String, text: String, done: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val vm = workViewModel(nav)
    val scope = rememberCoroutineScope()
    val database = remember { MeetMindDatabase.getInstance(context) }
    val people by vm.everyone.collectAsState()
    QuestionSheet(
        text, people.filter { !it.isSelf }.map { it.name },
        answer = { words -> onDismiss(); scope.launch { vm.work.resolveQuestion(id, "", words); done() } },
        give = { name -> onDismiss(); scope.launch { vm.work.giveQuestion(id, name); done() } },
        drop = { onDismiss(); scope.launch { vm.work.dropQuestion(id); done() } },
        source = { onDismiss(); scope.launch { openSource(nav, vm, database, context, id) } },
        onDismiss = onDismiss
    )
}

@Composable
private fun RoomQuestions(nav: NavController) {
    val context = LocalContext.current
    val vm = workViewModel(nav)
    val now = rememberNow()
    val scope = rememberCoroutineScope()
    val database = remember { MeetMindDatabase.getInstance(context) }
    val rows by remember { database.itemDao().observeQuestions(300) }.collectAsState(initial = emptyList())
    val projects by vm.projects.collectAsState()
    val people by vm.everyone.collectAsState()
    var acting by remember { mutableStateOf<QuestionLine?>(null) }
    val names = remember(projects) { projects.associate { it.notebook.id to it.notebook.name } }
    val who = remember(people) { people.associate { it.id to it.name } }
    fun line(i: com.craftflowtechnologies.meetingmind.core.database.ItemEntity) = QuestionLine(
        i.id, i.text,
        listOfNotNull(names[i.projectId], i.answerText?.let { "Answer: $it" } ?: i.ownerPersonId?.let { id -> who[id]?.let { "Asked $it" } }, RoomRules.timeWords(i.createdAt, now)).joinToString(" · ")
    )
    QuestionsPage(
        rows.filter { it.status == ItemStatus.OPEN.name }.map(::line), rows.filter { it.status == ItemStatus.ANSWERED.name }.map(::line).take(20),
        act = { acting = it }, source = { scope.launch { openSource(nav, vm, database, context, it) } },
        everything = { nav.go(RoomRoutes.RISKS) }, back = { nav.popBackStack() }, nav = roomNav(nav, lateFlag(vm, now))
    )
    acting?.let { q -> QuestionActions(nav, q.id, q.text, done = {}, onDismiss = { acting = null }) }
}

@Composable
private fun RoomRisks(nav: NavController) {
    val vm = workViewModel(nav)
    val state by roomViewModel(nav).state.collectAsState()
    RisksPage(
        state.projects.filter { !it.locked }.flatMap { s ->
            s.rows.filter { it.kind == RowKind.RISK || it.kind == RowKind.REQUIREMENT }.map { RiskLine(s.project.id, s.project.name, it.text, it.kind == RowKind.REQUIREMENT, it.done) }
        },
        open = { nav.go(Routes.projectPictureRoute(it)) }, back = { nav.popBackStack() }, nav = roomNav(nav, lateFlag(vm, rememberNow()))
    )
}

/** What an address of the older lists shows now. */
@Composable
fun RoomWorkAll(nav: NavController, tab: String) = when (tab) {
    "DECISIONS" -> RoomDecisions(nav)
    "QUESTIONS" -> RoomQuestions(nav)
    "RISKS" -> RoomRisks(nav)
    "PEOPLE" -> RoomPeople(nav)
    else -> RoomTasks(nav)
}

@Composable
private fun RoomTasks(nav: NavController) {
    val (state, actions) = rememberPromises(nav)
    PromisesPage(state, actions, roomNav(nav, state.mine.any { RoomRules.isLate(it, state.now) }))
}

@Composable
private fun RoomDid(nav: NavController) {
    val context = LocalContext.current
    val vm = workViewModel(nav)
    val now = rememberNow()
    val scope = rememberCoroutineScope()
    val database = remember { MeetMindDatabase.getInstance(context) }
    val projects by vm.projects.collectAsState()
    var tick by remember { mutableStateOf(0) }
    val deeds by produceState<List<ZuriDeed>?>(null, tick) {
        value = runCatching { ZuriRecord.since(database, System.currentTimeMillis() - 14 * 86_400_000L, limit = 200) }.getOrDefault(emptyList())
    }
    DidPage(
        deeds.orEmpty(), remember(projects) { projects.associate { it.notebook.id to it.notebook.name } }, now, deeds == null,
        undo = { d -> scope.launch { d.batchId?.let { WorkAppliers.of(context).undoBatch(it) }; tick++ } },
        open = { d ->
            when (d.entityType) {
                "TASK" -> nav.go(RoomRoutes.promise(d.entityId))
                "NOTE" -> nav.go(RoomRoutes.note(d.entityId))
                else -> d.projectId?.let { nav.go(Routes.projectPictureRoute(it)) }
            }
        },
        back = { nav.popBackStack() }, nav = roomNav(nav, lateFlag(vm, now))
    )
}

// ------------------------------------------------------------------ inbox

/** The inbox as cards with a guess each. Voice notes, filed items and search stay on the full inbox. */
@Composable
fun RoomInbox(nav: NavController, onImportAudio: (String) -> Unit, onOpenProcessing: (String) -> Unit) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val items by vm.inboxItems.collectAsState()
    val filed by vm.inboxFiledItems.collectAsState()
    // The full inbox, opened on one thing ("item:…") or with an action already chosen.
    var full by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<InboxItemEntity?>(null) }
    // What has no project waits here too, so nothing is only in the library.
    val loose by remember { vm.work.observeWorkNotes(300) }.collectAsState(initial = emptyList())
    val projects by vm.projects.collectAsState()
    var filing by remember { mutableStateOf<String?>(null) }
    if (full != null) {
        InboxScreen(
            viewModel = vm, start = full, onNavigateBack = { full = null },
            onOpenNote = { nav.navigate(Routes.noteRoute(it)) },
            onImportAudio = onImportAudio,
            onOpenMeeting = { id, at -> nav.navigate(Routes.meetingDetailRoute(id, at)) },
            onOpenProcessing = onOpenProcessing,
            onOpenDocument = { id, page -> nav.navigate(Routes.documentRoute(id, page)) },
            onOpenProject = { nav.navigate(Routes.projectPictureRoute(it)) }
        )
        return
    }
    // As on the full inbox: each new item gets one guess. Nothing is filed by guessing.
    LaunchedEffect(items.size) { items.filter { it.status == InboxStatus.NEW.name }.forEach { runCatching { vm.proposeInbox(it) } } }

    fun file(item: InboxItemEntity, filing: Filing) = scope.launch {
        if (!vm.fileInbox(item, filing)) Toast.makeText(context, "Couldn't file it. It is still here.", Toast.LENGTH_SHORT).show()
    }
    InboxPage(
        items.map { item ->
            val guess = Filing.fromJson(item.proposedJson)
            InboxRow(
                item.id,
                item.title?.takeIf { it.isNotBlank() } ?: item.text?.lineSequence()?.firstOrNull { it.isNotBlank() }?.take(80) ?: item.kind.lowercase().replaceFirstChar { it.uppercase() },
                listOfNotNull(item.kind.lowercase().replaceFirstChar { it.uppercase() }, RoomRules.timeWords(item.createdAt, now), guess?.reason).joinToString(" · "),
                guess?.let { g -> g.targetLabel?.let { "File to $it" } ?: "Keep as ${g.action.label.lowercase()}" },
                words = "${item.title.orEmpty()} ${item.text.orEmpty()}"
            )
        },
        InboxRoomActions(
            back = { nav.popBackStack() },
            file = { id -> items.firstOrNull { it.id == id }?.let { item -> Filing.fromJson(item.proposedJson)?.let { file(item, it) } } },
            elsewhere = { id -> picking = items.firstOrNull { it.id == id } },
            fileIn = { id, project ->
                val target = projects.firstOrNull { it.notebook.id == project }?.notebook
                items.firstOrNull { it.id == id }?.let { item -> if (target != null) file(item, Filing(FilingAction.NOTE, FilingTarget.PROJECT, target.id, target.name, title = item.title)) }
            },
            dismiss = { id -> items.firstOrNull { it.id == id }?.let { vm.dismissInbox(it) } },
            open = { full = "item:$it" },
            fileAll = { items.forEach { item -> Filing.fromJson(item.proposedJson)?.let { file(item, it) } } },
            add = { nav.go(Routes.dropItIn(null)) },
            voice = { full = "voice" }, pickFile = { full = "file" },
            bringBack = { id -> filed.firstOrNull { it.id == id }?.let { if (it.status == InboxStatus.FILED.name) vm.unfileInbox(id) else vm.restoreInbox(id) } },
            openNote = { nav.go(RoomRoutes.note(it)) },
            fileNote = { filing = it }
        ),
        roomNav(nav, lateFlag(vm, now)),
        boxes = projects.take(3).map { Triple(it.notebook.id, it.notebook.name, worldColour(it.notebook.id)) },
        filed = filed.map { f ->
            InboxRow(f.id, f.title?.ifBlank { null } ?: f.text?.lineSequence()?.firstOrNull { it.isNotBlank() }?.take(80) ?: f.kind.lowercase().replaceFirstChar { it.uppercase() },
                listOfNotNull(Filing.fromJson(f.proposedJson)?.targetLabel, RoomRules.timeWords(f.processedAt ?: f.createdAt, now)).joinToString(" · "), words = "${f.title.orEmpty()} ${f.text.orEmpty()}")
        },
        loose = loose.filter { it.notebookId !in projects.map { p -> p.notebook.id } }.take(30)
            .map { InboxRow(it.id, ProjectPictureRepository.title(it), "${noteKind(it.workflow)} · ${RoomRules.timeWords(it.updatedAt, now)}") }
    )
    filing?.let { id ->
        RoomTheme {
            RoomSheet("Which project?", { filing = null }) {
                if (projects.isEmpty()) Quiet("No projects yet. Make one from Projects first.")
                RowList(projects) { p -> LineRow(p.notebook.name, onClick = { filing = null; scope.launch { vm.work.setProject(id, p.notebook.id) } }) }
            }
        }
    }
    picking?.let { item ->
        val candidates by produceState<List<FilingCandidate>>(emptyList(), item.id) { value = vm.inboxCandidates() }
        RoomTheme {
            RoomSheet("File it to…", { picking = null }) {
                RowList(candidates.take(20).map { it as FilingCandidate? } + listOf<FilingCandidate?>(null)) { c ->
                    LineRow(c?.name ?: "Just a note", c?.target?.name?.lowercase()?.replaceFirstChar { it.uppercase() }, onClick = {
                        picking = null
                        file(item, Filing(FilingAction.NOTE, c?.target, c?.id, c?.name, title = item.title))
                    })
                }
            }
        }
    }
}

// ------------------------------------------------------------------ add

@Composable
fun RoomAdd(nav: NavController, projectId: String?) {
    val context = LocalContext.current
    val app = context.applicationContext as android.app.Application
    val drop: DropItInViewModel = viewModel(factory = DropItInViewModel.Factory(app))
    val vm = workViewModel(nav)
    val now = rememberNow()
    val state by drop.state.collectAsState()
    var recording by remember { mutableStateOf(false) }
    val settings by vm.settings.collectAsState()
    LaunchedEffect(projectId) { drop.readAgainst(projectId) }
    AddPage(
        state,
        AddActions(
            back = { nav.popBackStack() },
            text = drop::setText,
            paste = { com.craftflowtechnologies.meetingmind.feature.work.ClipboardPaste.text(context)?.let(drop::setText) },
            read = drop::split,
            record = { recording = true },
            say = { nav.go(Routes.workInboxAdd(projectId, "voice")) },
            write = { vm.newBlankNote(projectId) { nav.navigate(Routes.noteRoute(it)) } },
            files = { nav.go(Routes.workInboxAdd(projectId, "file")) },
            toggle = drop::toggle,
            move = drop::setProject,
            file = drop::file,
            oneNote = drop::keepAsOneNote,
            startOver = drop::backToPaste,
            undo = drop::undo,
            project = if (projectId == null) drop::readAgainst else null
        ),
        roomNav(nav, lateFlag(vm, now))
    )
    if (recording) RecordTypeSheet(
        startsFor(settings.profile).filter { Workflows.isRecordable(it.type) },
        onPick = { type ->
            recording = false
            // From a project, the recording goes into a note that is already in it.
            if (projectId == null) nav.go(Routes.recordTypeRoute(type))
            else vm.newNote(type, projectId) { noteId -> nav.navigate(Routes.recordEventRoute(noteId, type, type.displayName, null)) }
        },
        onDismiss = { recording = false }
    )
}

// ------------------------------------------------------------------ the graph

/** The pages that are new. Pages that replace an existing screen are chosen at that screen's own route. */
fun NavGraphBuilder.roomPages(nav: NavController) {
    val text = { name: String -> navArgument(name) { type = NavType.StringType; defaultValue = "" } }
    composable(RoomRoutes.PROJECTS) {
        val vm = workViewModel(nav)
        val room = roomViewModel(nav)
        val now = rememberNow()
        val state by room.state.collectAsState()
        var naming by remember { mutableStateOf(false) }
        val putAway by vm.putAwayProjects.collectAsState()
        ProjectsPage(
            state.projects.map { RoomRules.lineOf(it, now) }, state.loading,
            open = { nav.go(Routes.projectPictureRoute(it)) }, newProject = { naming = true }, back = { nav.popBackStack() },
            nav = roomNav(nav, lateFlag(vm, now)),
            putAway = putAway.map { Triple(it.id, it.name, it.deletedAt != null) }, bringBack = { vm.bringBackProject(it) },
            idea = { ProjectIdea(nav, vm, state.projects.map { it.project.name }) }
        )
        if (naming) AskLine("New project", "What is it called?", "Make it", onDismiss = { naming = false }) { name ->
            naming = false
            vm.newProject(name, null, false) { nav.go(Routes.projectPictureRoute(it)) }
        }
    }
    composable(RoomRoutes.PROMISES) { RoomTasks(nav) }
    composable(RoomRoutes.BOARD, listOf(text("project"))) {
        val projectId = it.arguments?.getString("project").orEmpty().ifBlank { null }
        val (state, actions) = rememberPromises(nav, projectId)
        val room by roomViewModel(nav).state.collectAsState()
        BoardPage(state, actions, roomNav(nav, state.mine.any { t -> RoomRules.isLate(t, state.now) }), room.projects.firstOrNull { p -> p.project.id == projectId }?.project?.name)
    }
    composable(RoomRoutes.PROMISE, listOf(text("id"))) { RoomPromise(nav, it.arguments?.getString("id").orEmpty()) }
    composable(RoomRoutes.MEETINGS) { RoomMeetings(nav) }
    composable(RoomRoutes.PREPARE, listOf(text("kind"), text("id"))) { RoomPrepare(nav, it.arguments?.getString("kind").orEmpty(), it.arguments?.getString("id").orEmpty()) }
    composable(RoomRoutes.LIBRARY) { RoomLibrary(nav) }
    composable(RoomRoutes.NOTE, listOf(text("noteId"), text("quote"))) { RoomNote(nav, it.arguments?.getString("noteId").orEmpty(), it.arguments?.getString("quote").orEmpty()) }
    composable(RoomRoutes.PEOPLE) { RoomPeople(nav) }
    composable(RoomRoutes.DECISIONS) { RoomDecisions(nav) }
    composable(RoomRoutes.QUESTIONS) { RoomQuestions(nav) }
    composable(RoomRoutes.DID) { RoomDid(nav) }
    composable(RoomRoutes.RISKS) { RoomRisks(nav) }
    composable(RoomRoutes.SEARCH) { RoomSearch(nav) }
    composable(RoomRoutes.MORE) { RoomMore(nav) }
    composable(RoomRoutes.MEMORY) { RoomMemory(nav) }
    composable(RoomRoutes.MAP, listOf(text("project"))) { RoomMap(nav, it.arguments?.getString("project").orEmpty()) }
    composable(RoomRoutes.ASK, listOf(text("type"), text("id"), text("label"))) {
        RoomAsk(nav, it.arguments?.getString("type").orEmpty(), it.arguments?.getString("id").orEmpty(), it.arguments?.getString("label").orEmpty().ifBlank { "My work" })
    }
    composable(RoomRoutes.SHARE, listOf(text("projectId"))) { RoomShare(nav, it.arguments?.getString("projectId").orEmpty()) }
}

