package com.craftflowtechnologies.meetingmind.feature.work.room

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
import com.craftflowtechnologies.meetingmind.ai.assistant.AskScope
import com.craftflowtechnologies.meetingmind.ai.assistant.ScopedAskStreamEvent
import com.craftflowtechnologies.meetingmind.ai.synthesis.DeepSynthesisWorkspace
import com.craftflowtechnologies.meetingmind.core.agent.ZuriDeed
import com.craftflowtechnologies.meetingmind.core.agent.ZuriRecord
import com.craftflowtechnologies.meetingmind.core.agent.ZuriUndo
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
import com.craftflowtechnologies.meetingmind.feature.work.town.TownPreference
import com.craftflowtechnologies.meetingmind.feature.work.workViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the new Work pages live, beside the routes in [Routes] they take over. */
object RoomRoutes {
    const val PROJECTS = "room/projects"
    const val PROMISES = "room/promises"
    const val BOARD = "room/board"
    const val PROMISE = "room/promise/{id}"
    const val MEETINGS = "room/meetings"
    const val PREPARE = "room/prepare/{kind}/{id}"
    const val LIBRARY = "room/library"
    const val NOTE = "room/note/{noteId}"
    const val PEOPLE = "room/people"
    const val DECISIONS = "room/decisions"
    const val ASK = "room/ask?type={type}&id={id}&label={label}"
    const val SHARE = "room/share/{projectId}"

    fun promise(id: String) = "room/promise/${Uri.encode(id)}"
    fun prepareEvent(key: String) = "room/prepare/event/${Uri.encode(key)}"
    fun prepare(type: ContextType, id: String) = "room/prepare/${type.name}/${Uri.encode(id)}"
    fun note(id: String) = "room/note/${Uri.encode(id)}"
    fun share(projectId: String) = "room/share/${Uri.encode(projectId)}"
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
                RoomTab.WORK -> if (!nav.popBackStack(Routes.WORK, false)) tab(Routes.WORK)
                RoomTab.PROJECTS -> tab(RoomRoutes.PROJECTS)
                RoomTab.ADD -> nav.go(Routes.dropItIn(null))
                RoomTab.MEETINGS -> tab(RoomRoutes.MEETINGS)
                RoomTab.PROMISES -> tab(RoomRoutes.PROMISES)
            }
        },
        ask = { nav.go(RoomRoutes.ask()) },
        paste = { nav.go(Routes.dropItIn(null)) },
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

/** The Work home: the town and, under it, the same things as words. */
@Composable
fun RoomHome(
    nav: NavController,
    onRecord: () -> Unit,
    onWrite: (String) -> Unit,
    onShowList: () -> Unit,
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
    var naming by remember { mutableStateOf(false) }

    // A "prepare" reminder lands on Work and goes straight on to that meeting.
    val pending by PendingPrepare.event.collectAsState()
    LaunchedEffect(pending) { pending?.let { nav.go(RoomRoutes.prepareEvent(it.key)) } }

    val lines = remember(state.projects, now) { state.projects.map { it to RoomRules.lineOf(it, now) } }
    val needs = remember(lines, mine, theirs, toReview, now) {
        RoomRules.needs(
            lines.map { (s, line) -> line to s.picture.facts.filter { it.disagrees }.map { f -> "${f.label}: " + f.values.joinToString(" or ") { it.value } } },
            mine, theirs, toReview.map { RoomWrapUp(it.meetingId, it.title.ifBlank { "a recording" }, it.at) }, now
        )
    }
    val doneAt = remember(mine, theirs) { (mine + theirs).mapNotNull { it.doneAt } }
    fun day(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    HomePage(
        HomeState(
            loading = state.loading, now = now, projects = lines.map { it.second }, needs = needs,
            next = state.meetings.firstOrNull(), meetings = state.meetings.size, inbox = inbox, people = people.size,
            decisionsToConfirm = decisions.count { it.detail == "PROPOSED" }, late = mine.any { RoomRules.isLate(it, now) },
            finished = doneAt.count { it > now - 7 * 86_400_000L }, streak = RoomRules.streak(doneAt.map(::day).toSet(), day(now))
        ),
        HomeActions(
            project = { nav.go(Routes.projectPictureRoute(it)) },
            projects = { nav.go(RoomRoutes.PROJECTS) },
            newProject = { naming = true },
            need = { need ->
                nav.go(
                    when (need.kind) {
                        Need.Kind.CLASH -> Routes.projectPictureRoute(need.id)
                        Need.Kind.WRAP_UP -> Routes.wrapUpRoute(need.id)
                        Need.Kind.LATE_MINE, Need.Kind.LATE_THEIRS -> RoomRoutes.promise(need.id)
                    }
                )
            },
            prepare = { nav.go(RoomRoutes.prepareEvent(it.key)) },
            record = onRecord,
            meetings = { nav.go(RoomRoutes.MEETINGS) },
            tile = { key ->
                nav.go(
                    when (key) {
                        "meetings" -> RoomRoutes.MEETINGS
                        "people" -> RoomRoutes.PEOPLE
                        "inbox" -> Routes.WORK_INBOX
                        "week" -> Routes.WEEKLY_REVIEW
                        "decisions" -> RoomRoutes.DECISIONS
                        "library" -> RoomRoutes.LIBRARY
                        else -> RoomRoutes.ask()
                    }
                )
            },
            asList = onShowList,
            write = { vm.newBlankNote(null) { onWrite(it) } },
            add = { nav.go(Routes.dropItIn(null)) },
            settings = { nav.go(Routes.WORK_SETTINGS) },
            search = onSearch
        ),
        roomNav(nav, mine.any { RoomRules.isLate(it, now) })
    )
    if (naming) AskLine("New project", "What is it called?", "Make it", onDismiss = { naming = false }) { name ->
        naming = false
        vm.newProject(name, null, false) { nav.go(Routes.projectPictureRoute(it)) }
    }
}

// ------------------------------------------------------------------ one project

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
    val scope = rememberCoroutineScope()
    val database = remember { MeetMindDatabase.getInstance(app) }
    var tick by remember { mutableStateOf(0) }
    val deeds by produceState<List<ZuriDeed>>(emptyList(), projectId, tick, state.project?.rows) {
        value = runCatching { ZuriRecord.since(database, System.currentTimeMillis() - 14 * 86_400_000L, projectId, limit = 30) }.getOrDefault(emptyList())
    }
    val picked = remember { mutableStateListOf<String>() }
    var addingTask by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var tidying by remember { mutableStateOf(false) }
    var dialOpen by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { picture.refresh() }

    val project = state.project
    ProjectPage(
        ProjectPageState(
            loading = state.loading, project = project, news = state.news, reading = state.reading, notice = state.notice, deeds = deeds, now = now,
            settled = project?.picture?.facts.orEmpty().filter { it.key in picked && it.picked != null }
        ),
        ProjectActions(
            back = { nav.popBackStack() },
            openNote = { nav.go(RoomRoutes.note(it)) },
            add = { nav.go(Routes.dropItIn(projectId)) },
            addTask = { addingTask = true },
            tick = { picture.tick(it) },
            openRow = { row ->
                if (row.kind == RowKind.TASK || row.kind == RowKind.PROMISE) nav.go(RoomRoutes.promise(row.id))
                else scope.launch {
                    val at = vm.evidenceOf(row.id)
                    if (at != null) nav.go(Routes.meetingDetailRoute(at.first, at.second))
                    else database.itemDao().getById(row.id)?.noteId?.let { nav.go(RoomRoutes.note(it)) }
                        ?: Toast.makeText(context, "No source is kept for this one.", Toast.LENGTH_SHORT).show()
                }
            },
            pick = { fact, value -> picked.add(fact.key); picture.pick(fact, value) },
            unpick = { fact -> picked.remove(fact.key); picture.unpick(fact) },
            share = { nav.go(RoomRoutes.share(projectId)) },
            undo = { deed -> scope.launch { deed.changeId?.let { ZuriUndo.undo(it) }; tick++; picture.reload() } },
            schedule = { nav.go(Routes.schedulerRoute(projectId)) },
            brief = { nav.go(Routes.brief(BriefKind.PROJECT, projectId)) },
            tidy = { tidying = true },
            dial = { dialOpen = true },
            makePage = { nav.go(Routes.projectPageNewRoute(projectId)) },
            everything = { nav.go(Routes.projectRoute(projectId)) },
            lock = { on -> notebook?.let { p -> scope.launch { vm.updateProject(p, confidential = on).join(); picture.refresh() } } },
            rename = { renaming = true },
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

    if (addingTask) AskLine("Add a task", "What needs doing?", "Add", onDismiss = { addingTask = false }) { title ->
        addingTask = false
        scope.launch { vm.work.addTask(title, listId = projectId); picture.reload() }
    }
    if (renaming) notebook?.let { p ->
        AskLine("Rename", "Project name", "Save", p.name, onDismiss = { renaming = false }) { name ->
            renaming = false
            scope.launch { vm.updateProject(p, name = name).join(); picture.reload() }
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
        part("Decided", s.rows.filter { it.kind == RowKind.DECISION && !it.done }.map { it.text }),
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
private fun rememberPromises(nav: NavController): Pair<PromisesState, PromisesActions> {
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
    if (adding) AskLine("New task", "What needs doing? A date in the words is picked up.", "Add", onDismiss = { adding = false }) { adding = false; vm.addTask(it) }
    return PromisesState(now, mine, theirs, projects, unclear.map { it.id to it.text }) to PromisesActions(
        back = { nav.popBackStack() },
        tick = { vm.toggle(it) },
        open = { nav.go(RoomRoutes.promise(it.id)) },
        nudge = { nudging = it },
        newTask = { adding = true },
        board = { nav.go(RoomRoutes.BOARD) },
        settle = { id, yours -> unclear.firstOrNull { it.id == id }?.let { i -> if (yours == null) vm.dismissUnclear(i) else vm.settleUnclear(i, yours) } },
        all = { nav.go(Routes.workAllRoute("MINE")) }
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
            play = meetingId?.let { m -> { nav.go(Routes.meetingDetailRoute(m, at)) } },
            person = { nav.go(Routes.workPersonRoute(it)) },
            project = { nav.go(Routes.projectPictureRoute(it)) },
            note = task?.noteId?.let { n -> { nav.go(RoomRoutes.note(n)) } }
        ),
        roomNav(nav, mine.any { RoomRules.isLate(it, now) })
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
    LibraryPage(
        notes.map { n ->
            LibraryEntry(
                n.id, n.notebookId, names[n.notebookId] ?: "Not in a project", ProjectPictureRepository.title(n),
                "${noteKind(n.workflow)} · ${RoomRules.timeWords(n.updatedAt, now)}", n.plainText
            )
        },
        open = { nav.go(RoomRoutes.note(it)) },
        write = { vm.newBlankNote(null) { nav.navigate(Routes.noteRoute(it)) } },
        back = { nav.popBackStack() },
        nav = roomNav(nav, lateFlag(vm, now))
    )
}

/** A note's paragraphs, each marked when something was taken from it. */
internal fun passagesOf(text: String, marks: List<Pair<String, String>>): List<Passage> {
    fun flat(s: String) = s.lowercase().replace(Regex("\\s+"), " ").trim()
    return text.split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() }.map { p ->
        val f = flat(p)
        Passage(p, marks.firstOrNull { (quote, _) -> flat(quote).length > 8 && flat(quote).let { q -> q in f || (f.length > 24 && f in q) } }?.second)
    }
}

@Composable
private fun RoomNote(nav: NavController, noteId: String) {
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
        value = note to passagesOf(note?.plainText.orEmpty(), marks)
    }
    val note = loaded?.first
    NotePage(
        kicker = note?.let { "${noteKind(it.workflow)} · ${RoomRules.timeWords(it.createdAt, now)} · ${RoomRules.count(words(it), "word")}" } ?: "Note",
        title = note?.let { ProjectPictureRepository.title(it) }.orEmpty(),
        passages = loaded?.second.orEmpty(),
        loading = loaded == null,
        edit = { nav.go(Routes.noteRoute(noteId)) },
        ask = { nav.go(Routes.noteRoute(noteId)) },
        back = { nav.popBackStack() },
        nav = roomNav(nav, lateFlag(vm, now)).copy(ask = { nav.go(Routes.noteRoute(noteId)) })
    )
}

// ------------------------------------------------------------------ people

@Composable
private fun RoomPeople(nav: NavController) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val people by vm.everyone.collectAsState()
    val orgs by vm.organisations.collectAsState()
    val mine by vm.youOwe.collectAsState()
    val theirs by vm.theyOwe.collectAsState()
    PeoplePage(
        people.filter { !it.isSelf }.map { p -> PersonLine(p, mine.count { !it.done && it.personId == p.id }, theirs.count { !it.done && it.personId == p.id }) }
            .sortedByDescending { it.youOwe + it.owesYou },
        orgs, open = { nav.go(Routes.workPersonRoute(it)) },
        add = { name -> vm.addPerson(name, null, null, null, null) { nav.go(Routes.workPersonRoute(it)) } },
        back = { nav.popBackStack() }, nav = roomNav(nav, mine.any { RoomRules.isLate(it, now) })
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
    var full by rememberSaveable { mutableStateOf(false) }
    var nudging by remember { mutableStateOf<WorkTask?>(null) }
    var adding by remember { mutableStateOf(false) }
    val person = people.firstOrNull { it.id == personId }
    val organisations by vm.organisations.collectAsState()
    if (full || organisations.any { it.id == personId }) {
        PersonContextScreen(
            viewModel = vm, personId = personId,
            onNavigateBack = { if (full) full = false else nav.popBackStack() },
            onOpenContext = { t, id -> nav.navigate(Routes.context(t, id)) },
            onOpenNote = { nav.navigate(Routes.noteRoute(it)) },
            onOpenMeeting = { id, at -> nav.navigate(Routes.meetingDetailRoute(id, at)) },
            onOpenBrief = { nav.navigate(Routes.brief(it.kind, it.scope.cacheKey.second)) }
        )
        return
    }
    val meeting = person?.let { p -> state.meetings.firstOrNull { m -> m.people.any { it.equals(p.name, true) } } }
    PersonPage(
        PersonState(
            now = now, person = person,
            youOwe = mine.filter { it.personId == personId },
            owesYou = theirs.filter { it.personId == personId },
            notes = notes.map { Triple(it.id, it.title.ifBlank { "Untitled" }, RoomRules.timeWords(it.updatedAt, now)) },
            meeting = meeting
        ),
        PersonActions(
            back = { nav.popBackStack() },
            tick = { vm.toggle(it) },
            openTask = { nav.go(RoomRoutes.promise(it.id)) },
            nudge = { nudging = it },
            prepare = { meeting?.let { nav.go(RoomRoutes.prepareEvent(it.key)) } },
            book = { nav.go(Routes.schedulerRoute()) },
            ask = { nav.go(RoomRoutes.ask(ContextType.PERSON, personId, person?.name ?: "them")) },
            addTask = { adding = true },
            openNote = { nav.go(RoomRoutes.note(it)) },
            everything = { full = true }
        ),
        roomNav(nav, mine.any { RoomRules.isLate(it, now) }).copy(ask = { nav.go(RoomRoutes.ask(ContextType.PERSON, personId, person?.name ?: "them")) })
    )
    nudging?.let { NudgeSheet(it, vm) { nudging = null } }
    if (adding) AskLine("Something you owe ${person?.name?.substringBefore(' ').orEmpty()}", "What is it?", "Add", onDismiss = { adding = false }) { adding = false; vm.addTask("$it (for ${person?.name.orEmpty()})") }
}

// ------------------------------------------------------------------ decisions and ask

@Composable
private fun RoomDecisions(nav: NavController) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val log by vm.decisionLog.collectAsState()
    var replacing by remember { mutableStateOf<String?>(null) }
    fun line(d: com.craftflowtechnologies.meetingmind.core.database.FindingRow) =
        DecisionLine(d.id, d.text, listOf(d.meetingTitle.ifBlank { "Written down" }, RoomRules.timeWords(d.createdAt, now)).joinToString(" · "))
    fun open(id: String) {
        val row = log.firstOrNull { it.id == id } ?: return
        scope.launch {
            val at = vm.evidenceOf(id)
            when {
                at != null -> nav.go(Routes.meetingDetailRoute(at.first, at.second))
                row.noteId != null -> nav.go(RoomRoutes.note(row.noteId!!))
                else -> Toast.makeText(context, "No source is kept for this one.", Toast.LENGTH_SHORT).show()
            }
        }
    }
    DecisionsPage(
        proposed = log.filter { it.detail == "PROPOSED" }.map(::line),
        inForce = log.filter { it.detail == "ACTIVE" }.map(::line),
        replaced = log.filter { it.detail == "SUPERSEDED" }.map(::line),
        confirm = { id -> scope.launch { vm.work.confirmDecision(id) } },
        open = ::open,
        replace = { replacing = it },
        everything = { nav.go(Routes.workAllRoute("DECISIONS")) },
        back = { nav.popBackStack() },
        nav = roomNav(nav, lateFlag(vm, now))
    )
    replacing?.let { old ->
        AskLine("Replace this decision", "What was decided instead?", "Replace", onDismiss = { replacing = null }) { text ->
            replacing = null
            scope.launch {
                val database = MeetMindDatabase.getInstance(context)
                val items = com.craftflowtechnologies.meetingmind.core.work.ItemRepository(database)
                val was = database.itemDao().getById(old) ?: return@launch
                val time = System.currentTimeMillis()
                items.supersede(old, was.copy(id = "item_${java.util.UUID.randomUUID()}", text = text, status = ItemStatus.ACTIVE.name, supersedesId = old, createdAt = time, updatedAt = time))
            }
        }
    }
}

@Composable
private fun RoomAsk(nav: NavController, type: String, id: String, label: String) {
    val vm = workViewModel(nav)
    val now = rememberNow()
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(AskRoomState(scope = label)) }
    var cited by remember { mutableStateOf<List<com.craftflowtechnologies.meetingmind.ai.assistant.AskSource>>(emptyList()) }
    val askScope = remember(type, id, label) { AskScope(runCatching { ContextType.valueOf(type) }.getOrNull(), id.ifBlank { null }, label = label) }
    fun labels(sources: List<com.craftflowtechnologies.meetingmind.ai.assistant.AskSource>) =
        sources.map { s -> listOfNotNull(s.title.ifBlank { "Untitled" }, s.date?.let { RoomRules.timeWords(it, now) }).joinToString(" · ") }
    AskPage(
        state,
        ask = { q ->
            state = AskRoomState(scope = label, question = q, thinking = true)
            scope.launch {
                runCatching {
                    vm.scopedAsk.askStream(q, askScope).collect { event ->
                        when (event) {
                            is ScopedAskStreamEvent.Partial -> { cited = event.sources; state = state.copy(answer = event.text, sources = labels(event.sources)) }
                            is ScopedAskStreamEvent.Complete -> {
                                val a = event.answer
                                cited = a.cited.ifEmpty { a.sources }
                                state = state.copy(
                                    answer = a.text ?: "Zuri could not answer that with a source to stand on. These are the closest places to look.",
                                    thinking = false, answered = true, sources = labels(cited)
                                )
                            }
                        }
                    }
                }.onFailure { state = state.copy(thinking = false, answer = "Zuri could not answer just now. Your notes are unchanged; try again in a moment.") }
            }
        },
        open = { i ->
            cited.getOrNull(i)?.let { s ->
                when {
                    s.meetingId != null -> nav.go(Routes.meetingDetailRoute(s.meetingId, s.startMs))
                    s.noteId != null -> nav.go(RoomRoutes.note(s.noteId))
                    s.taskId != null -> nav.go(RoomRoutes.promise(s.taskId))
                }
            }
        },
        back = { nav.popBackStack() },
        nav = roomNav(nav, lateFlag(vm, now)).copy(ask = {})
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
    var full by rememberSaveable { mutableStateOf(false) }
    var picking by remember { mutableStateOf<InboxItemEntity?>(null) }
    if (full) {
        InboxScreen(
            viewModel = vm, onNavigateBack = { full = false },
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
                guess?.let { g -> g.targetLabel?.let { "File to $it" } ?: "Keep as ${g.action.label.lowercase()}" }
            )
        },
        InboxRoomActions(
            back = { nav.popBackStack() },
            file = { id -> items.firstOrNull { it.id == id }?.let { item -> Filing.fromJson(item.proposedJson)?.let { file(item, it) } } },
            elsewhere = { id -> picking = items.firstOrNull { it.id == id } },
            dismiss = { id -> items.firstOrNull { it.id == id }?.let { vm.dismissInbox(it) } },
            open = { full = true },
            fileAll = { items.forEach { item -> Filing.fromJson(item.proposedJson)?.let { file(item, it) } } },
            add = { nav.go(Routes.dropItIn(null)) },
            full = { full = true }
        ),
        roomNav(nav, lateFlag(vm, now))
    )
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
            say = { nav.go(Routes.WORK_INBOX) },
            write = { vm.newBlankNote(projectId) { nav.navigate(Routes.noteRoute(it)) } },
            files = { nav.go(Routes.WORK_INBOX) },
            toggle = drop::toggle,
            move = drop::setProject,
            file = drop::file,
            oneNote = drop::keepAsOneNote,
            startOver = drop::backToPaste,
            undo = drop::undo
        ),
        roomNav(nav, lateFlag(vm, now)).copy(paste = { com.craftflowtechnologies.meetingmind.feature.work.ClipboardPaste.text(context)?.let(drop::setText) })
    )
    if (recording) RecordTypeSheet(
        startsFor(settings.profile).filter { Workflows.isRecordable(it.type) },
        onPick = { type -> recording = false; nav.go(Routes.recordTypeRoute(type)) },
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
        ProjectsPage(
            state.projects.map { RoomRules.lineOf(it, now) }, state.loading,
            open = { nav.go(Routes.projectPictureRoute(it)) }, newProject = { naming = true }, back = { nav.popBackStack() },
            nav = roomNav(nav, lateFlag(vm, now))
        )
        if (naming) AskLine("New project", "What is it called?", "Make it", onDismiss = { naming = false }) { name ->
            naming = false
            vm.newProject(name, null, false) { nav.go(Routes.projectPictureRoute(it)) }
        }
    }
    composable(RoomRoutes.PROMISES) {
        val (state, actions) = rememberPromises(nav)
        PromisesPage(state, actions, roomNav(nav, state.mine.any { RoomRules.isLate(it, state.now) }))
    }
    composable(RoomRoutes.BOARD) {
        val (state, actions) = rememberPromises(nav)
        BoardPage(state, actions, roomNav(nav, state.mine.any { RoomRules.isLate(it, state.now) }))
    }
    composable(RoomRoutes.PROMISE, listOf(text("id"))) { RoomPromise(nav, it.arguments?.getString("id").orEmpty()) }
    composable(RoomRoutes.MEETINGS) { RoomMeetings(nav) }
    composable(RoomRoutes.PREPARE, listOf(text("kind"), text("id"))) { RoomPrepare(nav, it.arguments?.getString("kind").orEmpty(), it.arguments?.getString("id").orEmpty()) }
    composable(RoomRoutes.LIBRARY) { RoomLibrary(nav) }
    composable(RoomRoutes.NOTE, listOf(text("noteId"))) { RoomNote(nav, it.arguments?.getString("noteId").orEmpty()) }
    composable(RoomRoutes.PEOPLE) { RoomPeople(nav) }
    composable(RoomRoutes.DECISIONS) { RoomDecisions(nav) }
    composable(RoomRoutes.ASK, listOf(text("type"), text("id"), text("label"))) {
        RoomAsk(nav, it.arguments?.getString("type").orEmpty(), it.arguments?.getString("id").orEmpty(), it.arguments?.getString("label").orEmpty().ifBlank { "My work" })
    }
    composable(RoomRoutes.SHARE, listOf(text("projectId"))) { RoomShare(nav, it.arguments?.getString("projectId").orEmpty()) }
}

