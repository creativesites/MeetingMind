package com.craftflowtechnologies.meetingmind.feature.work.room

import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ParcelItem
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import com.craftflowtechnologies.meetingmind.core.work.picture.SinceVisit
import com.craftflowtechnologies.meetingmind.core.work.picture.PageLayout
import com.craftflowtechnologies.meetingmind.core.work.pages.BoundData
import com.craftflowtechnologies.meetingmind.core.work.TimelineEntry
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import com.craftflowtechnologies.meetingmind.core.agent.ZuriAsk
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.agent.ZuriDeed
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.core.work.picture.FactGroup
import com.craftflowtechnologies.meetingmind.core.work.picture.PagePart
import com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectNews
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.RowKind
import com.craftflowtechnologies.meetingmind.core.work.picture.SourceRef
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ClashSign
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.LibraryWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.NoteWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ProjectWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ProjectsWorld
import com.craftflowtechnologies.meetingmind.ui.theme.MM

// ------------------------------------------------------------------ all projects

@Composable
internal fun ProjectsPage(
    projects: List<RoomProject>, loading: Boolean, open: (String) -> Unit, newProject: () -> Unit, back: () -> Unit, nav: RoomNav,
    /** Projects put away: id, name, and whether it is in the Trash. */
    putAway: List<Triple<String, String, Boolean>> = emptyList(),
    bringBack: (String) -> Unit = {},
    /** Notes with no project that look like one thing, with what to do about it. */
    idea: @Composable () -> Unit = {}
) {
    val sorted = RoomRules.worstFirst(projects)
    var sort by rememberSaveable { mutableStateOf(ProjectSort.NEEDS) }
    val worst = sorted.firstOrNull { !it.locked && (it.late > 0 || it.toDecide > 0) }
    val scene = remember(projects) { ProjectsWorld(projects.map { houseOf(it) }) }
    RoomPage("Projects", "room_projects", scene, RoomTab.PROJECTS, nav, back, onSceneTap = { if (it.startsWith("project:")) open(it.substringAfter(':')) }) {
        val late = projects.count { it.late > 0 }
        val decide = projects.count { it.toDecide > 0 }
        Lead(
            RoomRules.count(projects.size, "project"),
            when {
                loading -> "Opening your projects…"
                projects.isEmpty() -> "No projects yet."
                late > 0 -> "$late ${if (late == 1) "is" else "are"} running late."
                decide > 0 -> "$decide ${if (decide == 1) "has" else "have"} something to decide."
                else -> "Nothing is late."
            },
            if (projects.isEmpty()) "A project keeps its notes, tasks and decisions together." else null, mark = "",
            tone = if (late > 0) Tone.BAD else if (decide > 0) Tone.WARN else Tone.PLAIN,
            scenery = if (projects.isEmpty()) null else "Each building is a project. It grows as things get done."
        )
        Cta {
            if (worst != null) RoomButton("Open ${worst.name}", { open(worst.id) })
            RoomButton("New project", newProject, Modifier.testTag("room_new_project"), kind = if (worst != null) Button.QUIET else Button.PRIMARY)
        }
        idea()
        if (sorted.isNotEmpty()) Section("All projects") {
            if (sorted.size > 3) Chips(ProjectSort.entries.map { it to it.label }, sort, { sort = it }, tag = "room_project_sort")
            val rows = when (sort) { ProjectSort.NEEDS -> sorted; ProjectSort.NAME -> sorted.sortedBy { it.name.lowercase() }; ProjectSort.QUIET -> sorted.sortedByDescending { it.quiet } }
            if (room.pro && LocalWide.current) ProjectTable(rows, open) else RowList(rows) { ProjectRow(it, open) }
        }
        if (putAway.isNotEmpty()) Section("Put away") {
            RowList(putAway) { (id, name, trashed) ->
                LineRow(name, if (trashed) "In the Trash" else "Archived", trailing = { RoomLink("Bring back", { bringBack(id) }, Modifier.testTag("room_bring_back")) })
            }
        }
    }
}

internal enum class ProjectSort(val label: String) { NEEDS("Needs you first"), NAME("A to Z"), QUIET("Quiet longest") }

/** Every project at a glance, where there is room for columns. */
@Composable
private fun ProjectTable(rows: List<RoomProject>, open: (String) -> Unit) {
    val c = room
    val dark = MM.colors.isDark
    Column(Modifier.fillMaxWidth().testTag("room_project_table")) {
        Row(Modifier.padding(vertical = 8.dp)) {
            listOf("Project" to 2f, "Next" to 1.2f, "Done" to 1.2f, "Status" to 1f).forEach { (t, w) -> Text(t, style = inter(13), color = c.soft, modifier = Modifier.weight(w)) }
        }
        rows.forEach { p ->
            androidx.compose.material3.HorizontalDivider(color = c.line)
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(p.id) }.padding(vertical = 12.dp).testTag("room_project"), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(2f), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.padding(end = 10.dp).size(10.dp).background(com.craftflowtechnologies.meetingmind.core.ui.work.projectColor(p.id, dark), androidx.compose.foundation.shape.CircleShape))
                    Text(p.name, style = inter(15, FontWeight.SemiBold), color = c.ink)
                }
                Text(if (p.locked) "Locked" else p.nextDue?.let { RoomRules.format("EEE d MMM", it) } ?: "Nothing dated", style = inter(14), color = c.soft, modifier = Modifier.weight(1.2f))
                Row(Modifier.weight(1.2f), verticalAlignment = Alignment.CenterVertically) {
                    if (p.total > 0) {
                        androidx.compose.foundation.layout.Box(Modifier.width(72.dp).height(6.dp).background(c.line, androidx.compose.foundation.shape.CircleShape)) {
                            androidx.compose.foundation.layout.Box(Modifier.width((72 * p.done / p.total).dp).height(6.dp).background(c.accent, androidx.compose.foundation.shape.CircleShape))
                        }
                        Text("${p.done} of ${p.total}", style = inter(13), color = c.soft, modifier = Modifier.padding(start = 8.dp))
                    } else Text("No tasks", style = inter(13), color = c.soft)
                }
                Row(Modifier.weight(1f)) { RoomRules.statusWord(p)?.let { (word, tone) -> Pill(word, tone) } ?: Text("Fine", style = inter(13), color = c.soft) }
            }
        }
    }
}

// ------------------------------------------------------------------ one project

internal enum class ProjectView(val label: String) { OVERVIEW("Overview"), TASKS("Tasks"), NOTES("Notes"), HISTORY("History"), ABOUT("People & files") }

class ProjectActions(
    val back: () -> Unit = {},
    val openNote: (String) -> Unit = {},
    val add: () -> Unit = {},
    val addTask: () -> Unit = {},
    val tick: (PictureRow) -> Unit = {},
    val openRow: (PictureRow) -> Unit = {},
    val pick: (FactGroup, String) -> Unit = { _, _ -> },
    val unpick: (FactGroup) -> Unit = {},
    val share: () -> Unit = {},
    val undo: (ZuriDeed) -> Unit = {},
    val schedule: () -> Unit = {},
    val brief: () -> Unit = {},
    val tidy: () -> Unit = {},
    val dial: () -> Unit = {},
    val makePage: () -> Unit = {},
    val board: () -> Unit = {},
    val lock: (Boolean) -> Unit = {},
    val rename: () -> Unit = {},
    val unlock: () -> Unit = {},
    val confirm: (PictureRow) -> Unit = {},
    val notDecided: (PictureRow) -> Unit = {},
    val openPage: (String) -> Unit = {},
    /** "Active", "Paused" or "Done". */
    val status: (String) -> Unit = {},
    val archive: () -> Unit = {},
    val delete: () -> Unit = {},
    val answer: (ZuriAsk, Boolean) -> Unit = { _, _ -> },
    /** Everything Zuri added is fine: the New marks go. */
    val keepNew: () -> Unit = {},
    val undoNew: () -> Unit = {},
    val readAgain: () -> Unit = {},
    val readOlder: () -> Unit = {},
    /** Opens a note at the words something came from. */
    val openRef: (SourceRef) -> Unit = {},
    /** Zuri, on this project, to change the page in words. */
    val askPage: () -> Unit = {},
    val layout: ((PageLayout) -> PageLayout) -> Unit = {},
    /** The page was looked at with these parts on it. */
    val looked: (List<String>) -> Unit = {},
    /** Asks for the right value of a fact, or for a new fact. */
    val fixFact: (FactGroup?) -> Unit = {},
    val clearFact: (FactGroup) -> Unit = {},
    val addItem: (RowKind) -> Unit = {},
    val openMoment: (TimelineEntry) -> Unit = {},
    val group: (String, String?) -> Unit = { _, _ -> },
    val old: (String, Boolean) -> Unit = { _, _ -> },
    val about: AboutActions = AboutActions(),
    val newTracker: () -> Unit = {},
    val openTracker: (com.craftflowtechnologies.meetingmind.core.work.picture.Tracker) -> Unit = {},
    /** The project written out for ChatGPT, Claude or another. */
    val aiBrief: () -> Unit = {},
    val map: () -> Unit = {}
)

data class ProjectPageState(
    val loading: Boolean = true,
    val project: ProjectState? = null,
    val news: ProjectNews? = null,
    val reading: Boolean = false,
    val notice: String? = null,
    val deeds: List<ZuriDeed> = emptyList(),
    val now: Long = 0,
    /** The values picked on this visit, so a settled clash can be taken back. */
    val settled: List<FactGroup> = emptyList(),
    /** The pages made from this project: id and title. */
    val pages: List<Pair<String, String>> = emptyList(),
    /** "Active", "Paused" or "Done", as the person set it. */
    val status: String = "Active",
    /** What Zuri asks before changing something here. */
    val asks: List<ZuriAsk> = emptyList(),
    /** The tasks and items Zuri added by herself that the person has not looked at yet. */
    val fresh: Set<String> = emptySet(),
    /** Notes Zuri could not read after several tries. */
    val failed: Int = 0,
    /** Notes from before Zuri read on her own, which are read only when asked. */
    val older: Int = 0,
    /** What moved since the person last had the project open. */
    val since: List<String> = emptyList(),
    /** The figures behind the charts and lists on the page, by part id. */
    val bound: Map<String, BoundData> = emptyMap(),
    val timeline: List<TimelineEntry> = emptyList(),
    val about: ProjectAbout = ProjectAbout()
)

private fun todo(s: ProjectState) = s.rows.filter { !it.done && it.kind == RowKind.TASK || !it.done && it.kind == RowKind.PROMISE }

/** Where the project stands, in one sentence: its own words first, then what is waiting. */
internal fun standsSentence(s: ProjectState, line: RoomProject): String {
    s.picture.parts.filterIsInstance<PagePart.Stands>().firstOrNull()?.let { return it.text.text }
    return when {
        line.late > 0 -> "${RoomRules.count(line.late, "thing")} past due."
        line.toDecide > 0 -> "Your notes give two answers."
        line.total > line.done -> "${RoomRules.count(line.total - line.done, "thing")} still to do."
        line.total > 0 -> "Everything on the list is done."
        line.notes > 0 -> "Nothing to do yet."
        else -> "Nothing is in it yet."
    }
}

@Composable
internal fun ProjectPage(state: ProjectPageState, actions: ProjectActions, nav: RoomNav) {
    val s = state.project
    val dark = MM.colors.isDark
    if (s == null) {
        RoomPage("Project", "room_project_page", tab = RoomTab.PROJECTS, nav = nav, onBack = actions.back) {
            Quiet(if (state.loading) "Opening the project…" else "This project is not here any more.")
        }
        return
    }
    val line = remember(s, state.now) { RoomRules.lineOf(s, state.now) }
    val clash = s.picture.facts.firstOrNull { it.disagrees }
    val scene = remember(line, clash, state.settled) {
        val sign = clash?.let { ClashSign(it.values.first().value, it.values.last().value) }
            ?: state.settled.lastOrNull()?.let { ClashSign(it.values.first().value, it.values.last().value, picked = if (it.picked == 0) 0 else 1) }
        ProjectWorld(houseOf(line), sign.takeIf { !line.locked }, if (line.locked) emptyList() else todo(s).take(4).map { ParcelItem(it.id, worldColour(s.project.id), it.dueAt?.let { d -> d < com.craftflowtechnologies.meetingmind.core.work.DueDates.startOfDay(state.now) } == true) })
    }
    var view by rememberSaveable { mutableStateOf(ProjectView.OVERVIEW) }
    var more by remember { mutableStateOf(false) }

    RoomPage(
        s.project.name, "room_project_page", scene, RoomTab.PROJECTS, nav, actions.back,
        onSceneTap = { id ->
            s.rows.firstOrNull { id.endsWith(":${it.id}") }?.let { row -> if (id.startsWith("drop:done:")) actions.tick(row) else actions.openRow(row) }
        },
        askLabel = if (line.locked) "Ask Zuri anything" else "Ask about ${s.project.name}",
        topEnd = { RoundButton(Icons.Outlined.MoreHoriz, "More", { more = true }, Modifier.testTag("room_more")) }
    ) {
        if (line.locked) {
            Lead("Locked project", "You locked this project.", "Nothing in it is read by Zuri or shown outside it until you unlock it.")
            Cta { RoomButton("Unlock with your phone", actions.unlock, Modifier.testTag("room_unlock"), icon = Icons.Outlined.Lock) }
            Section("Still yours to open") {
                if (s.notes.isEmpty()) Quiet("No notes in it yet.")
                else RowList(s.notes.asReversed()) { n -> LineRow(n.title.ifBlank { "Untitled" }, RoomRules.timeWords(n.createdAt, state.now), onClick = { actions.openNote(n.id) }) }
            }
        } else {
            val (kicker, tone) = when {
                state.status == "Paused" -> "Paused" to Tone.PLAIN
                state.status == "Done" -> "Finished" to Tone.OK
                line.late > 0 -> "Late · ${RoomRules.count(line.late, "thing")} past due" to Tone.BAD
                line.toDecide > 0 -> (if (line.toDecide == 1) "One thing to decide" else "${line.toDecide} things to decide") to Tone.WARN
                else -> RoomRules.statusWord(line) ?: (s.project.name to Tone.PLAIN)
            }
            Lead(
                kicker, standsSentence(s, line),
                listOfNotNull(RoomRules.statusWhy(line, state.now), s.notes.size.takeIf { it > 0 }?.let { "made from ${RoomRules.count(it, "note")}" }).joinToString(" · ").replaceFirstChar { it.uppercase() },
                tone
            )
            Cta {
                RoomButton("Add to this project", actions.add, Modifier.testTag("room_add_to_project"))
                RoomButton("Share", actions.share, kind = Button.QUIET)
                RoomButton("Brief my AI", actions.aiBrief, Modifier.testTag("room_ai_brief"), kind = Button.TEXT)
            }
            state.notice?.let { RoomCard(Modifier.padding(top = 12.dp).testTag("room_notice"), tone = CardTone.ALERT) { Text(it, style = inter(14), color = room.ink) } }
            if (state.reading) Quiet("Zuri is reading your newest notes…")
            Chips(ProjectView.entries.map { it to it.label }, view, { view = it }, tag = "room_project_views")
            when (view) {
                ProjectView.TASKS -> TasksPart(s, state, actions)
                ProjectView.OVERVIEW -> {
                    NowPart(s, state, actions) { view = ProjectView.TASKS }
                    val keys = androidx.compose.runtime.rememberUpdatedState(pageParts(s).map { it.key })
                    androidx.compose.runtime.DisposableEffect(s.project.id) { onDispose { actions.looked(keys.value) } }
                    PageView(s, state, actions)
                }
                ProjectView.NOTES -> NotesView(s, state, actions)
                ProjectView.HISTORY -> HistoryView(s, state, actions) { PictureLine(it, state.now, actions) }
                ProjectView.ABOUT -> AboutView(s, state.about, actions.about, actions.openNote)
            }
        }
    }

    if (more) RoomSheet(s.project.name, { more = false }) {
        fun go(run: () -> Unit): () -> Unit = { more = false; run() }
        val items: List<Pair<String, () -> Unit>> = if (line.locked) listOf(
            "Unlock this project" to actions.unlock,
            "Rename" to actions.rename,
            "Archive it" to actions.archive,
            "Delete it" to actions.delete
        ) else listOf(
            "Book a meeting" to actions.schedule,
            "Brief: this week on a page" to actions.brief,
            "Brief my AI" to actions.aiBrief,
            "How it connects" to actions.map,
            "Keep track of something" to actions.newTracker,
            "Make a page from it" to actions.makePage,
            "Tidy up" to actions.tidy,
            "How much Zuri does here" to actions.dial,
            "Lock this project" to { actions.lock(true) },
            "Board" to actions.board,
            "Rename" to actions.rename,
            if (state.status == "Paused") "Start it again" to { actions.status("Active") } else "Pause it" to { actions.status("Paused") },
            if (state.status == "Done") "Not finished after all" to { actions.status("Active") } else "Mark it finished" to { actions.status("Done") },
            "Archive it" to actions.archive,
            "Delete it" to actions.delete
        )
        RowList(items) { (label, run) -> LineRow(label, onClick = go(run)) }
    }
}

@Composable
private fun NowPart(s: ProjectState, state: ProjectPageState, actions: ProjectActions, allTasks: () -> Unit) {
    if (state.since.isNotEmpty()) Section("Since you were last here", Modifier.testTag("room_since")) {
        RoomCard {
            state.since.take(SinceVisit.MAX_LINES).forEach { Text("• $it", style = inter(14), color = room.ink, modifier = Modifier.padding(vertical = 2.dp)) }
            if (state.since.size > SinceVisit.MAX_LINES) Quiet("And ${state.since.size - SinceVisit.MAX_LINES} more.")
        }
    } else state.news?.let { news ->
        Section("Since your last note") {
            RoomCard { news.lines.forEach { Text("• $it", style = inter(14), color = room.ink, modifier = Modifier.padding(vertical = 2.dp)) }; SourceLine(SourceRef(news.noteId, news.noteTitle, ""), actions.openRef) }
        }
    }
    if (state.asks.isNotEmpty()) Section(if (state.asks.size == 1) "Zuri asks" else "Zuri asks ${state.asks.size} things") {
        state.asks.take(6).forEach { ask -> AskCard(ask, actions) }
        if (state.asks.size > 6) Quiet("${state.asks.size - 6} more after these.")
    }
    val fresh = s.rows.filter { it.id in state.fresh && !it.done }
    if (fresh.isNotEmpty()) Section("New from Zuri", action = "Keep all", onAction = actions.keepNew) {
        RowList(fresh.take(8)) { row ->
            LineRow(row.text, listOfNotNull(kindWord(row), row.owner, row.dueAt?.let { RoomRules.dueWords(it, state.now) }).joinToString(" · "), Modifier.testTag("room_new_row"), onClick = { actions.openRow(row) }, trailing = { NewPill() })
        }
        Row { if (fresh.size > 8) Quiet("And ${fresh.size - 8} more, below."); RoomLink("Take them back", actions.undoNew, Modifier.testTag("room_undo_new")) }
    }
    if (state.failed > 0) RoomCard(Modifier.padding(top = 12.dp).testTag("room_read_failed"), tone = CardTone.ALERT) {
        Text("Zuri could not read ${RoomRules.count(state.failed, "note")}. Your words are safe.", style = inter(14), color = room.ink)
        RoomLink("Try again", actions.readAgain)
    }
    s.picture.facts.filter { it.disagrees }.forEach { fact ->
        Section("Your notes disagree · ${fact.label}") {
            RoomCard(Modifier.testTag("room_clash"), tone = CardTone.ALERT) {
                fact.values.forEach { v ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(v.value, style = outfit(17), color = room.ink)
                            SourceLine(v.ref, actions.openRef)
                        }
                        Spacer(Modifier.width(8.dp))
                        RoomButton("This one", { actions.pick(fact, v.value) }, Modifier.testTag("room_pick"), kind = Button.QUIET)
                    }
                }
            }
        }
    }
    state.settled.forEach { fact ->
        Section("Settled · ${fact.label}") {
            RoomCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(fact.current.value, style = outfit(17), color = room.ink)
                        SourceLine(fact.current.ref, actions.openRef)
                    }
                    RoomLink("Undo", { actions.unpick(fact) }, Modifier.testTag("room_unpick"))
                }
            }
        }
    }
    val unconfirmed = s.rows.filter { it.toConfirm && !it.done }
    if (unconfirmed.isNotEmpty()) Section("To confirm") {
        unconfirmed.forEach { d ->
            RoomCard(Modifier.padding(bottom = 8.dp).testTag("room_project_confirm")) {
                Text(d.text, style = outfit(16), color = room.ink)
                RoomLink("Where it came from", { actions.openRow(d) })
                Cta(Modifier.padding(top = 4.dp)) {
                    RoomButton("Yes, decided", { actions.confirm(d) }, Modifier.testTag("room_project_yes"))
                    RoomButton("Not decided", { actions.notDecided(d) }, Modifier.testTag("room_project_no"), kind = Button.QUIET)
                }
            }
        }
    }
    val mine = todo(s).filter { it.owner == null }
    val waiting = todo(s).filter { it.owner != null }
    Section("On you", action = "Add", onAction = actions.addTask) {
        if (mine.isEmpty()) Quiet("Nothing on you here.") else RowList(mine.take(FEW_TASKS)) { PictureLine(it, state.now, actions) }
    }
    if (waiting.isNotEmpty()) Section("Waiting on") { RowList(waiting.take(FEW_TASKS)) { PictureLine(it, state.now, actions) } }
    if (mine.size > FEW_TASKS || waiting.size > FEW_TASKS) RoomLink("All ${mine.size + waiting.size} tasks", allTasks, Modifier.testTag("room_all_tasks"))
    val questions = s.rows.filter { it.kind == RowKind.QUESTION && !it.done }
    if (questions.isNotEmpty()) Section("Needs an answer") {
        RowList(questions) { q -> LineRow(q.text, q.owner?.let { "Asked $it" } ?: "Tap to answer", Modifier.testTag("room_project_question"), onClick = { actions.openRow(q) }) }
    }
    if (mine.size + waiting.size >= 5) Cta(Modifier.padding(top = 14.dp)) { RoomButton("Tidy up this list", actions.tidy, Modifier.testTag("room_tidy"), kind = Button.TEXT) }
}

private const val FEW_TASKS = 5

/** Every task of the project, and what is done. */
@Composable
private fun TasksPart(s: ProjectState, state: ProjectPageState, actions: ProjectActions) {
    val mine = todo(s).filter { it.owner == null }
    val waiting = todo(s).filter { it.owner != null }
    val done = s.rows.filter { it.done && (it.kind == RowKind.TASK || it.kind == RowKind.PROMISE) }
    Halves({
        Section("On you · ${mine.size}", action = "Add", onAction = actions.addTask) { if (mine.isEmpty()) Quiet("Nothing on you here.") else RowList(mine) { PictureLine(it, state.now, actions) } }
    }) {
        Section("Waiting on · ${waiting.size}") { if (waiting.isEmpty()) Quiet("Nobody owes this project anything.") else RowList(waiting) { PictureLine(it, state.now, actions) } }
        if (done.isNotEmpty()) Section("Done · ${done.size}") { RowList(done.takeLast(20).asReversed()) { PictureLine(it, state.now, actions) } }
    }
    Cta(Modifier.padding(top = 14.dp)) {
        RoomButton("Board", actions.board, Modifier.testTag("room_project_board"), kind = Button.QUIET)
        if (mine.isNotEmpty() || waiting.isNotEmpty()) RoomButton("Tidy up this list", actions.tidy, kind = Button.TEXT)
    }
}

private fun kindWord(row: PictureRow): String = when (row.kind) {
    RowKind.TASK, RowKind.PROMISE -> if (row.owner == null) "To do" else "Waiting on"
    RowKind.DECISION -> if (row.toConfirm) "Decision to confirm" else "Decision"
    RowKind.QUESTION -> "Question"
    RowKind.RISK -> "Risk"
    RowKind.REQUIREMENT -> "Needed"
}

/** Put on what Zuri added by herself, until the person has seen it. */
@Composable
internal fun NewPill() {
    Text(
        "New", style = inter(12, FontWeight.SemiBold), color = room.accent,
        modifier = Modifier.background(room.accent.copy(alpha = .12f), androidx.compose.foundation.shape.RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

/** One question of Zuri's: what would change, the words it rests on, and a yes or a no. */
@Composable
internal fun AskCard(ask: ZuriAsk, actions: ProjectActions) {
    RoomCard(Modifier.padding(bottom = 8.dp).testTag("room_zuri_ask")) {
        Text(ask.title, style = outfit(16), color = room.ink)
        ask.detail?.let { Text(it, style = inter(14), color = room.soft, modifier = Modifier.padding(top = 2.dp)) }
        ask.line?.let { line -> Text("“${line.take(160)}”", style = inter(13), color = room.soft, modifier = Modifier.padding(top = 4.dp)) }
        ask.noteId?.let { id -> RoomLink("Where it came from", { actions.openRef(SourceRef(id, "", ask.line.orEmpty())) }) }
        Cta(Modifier.padding(top = 4.dp)) {
            RoomButton(ask.yes, { actions.answer(ask, true) }, Modifier.testTag("room_ask_yes"))
            RoomButton(ask.no, { actions.answer(ask, false) }, Modifier.testTag("room_ask_no"), kind = Button.QUIET)
        }
    }
}

@Composable
private fun PictureLine(row: PictureRow, now: Long, actions: ProjectActions) {
    val late = !row.done && row.dueAt != null && RoomRules.days(now, row.dueAt) < 0
    LineRow(
        row.text,
        listOfNotNull(row.owner, row.dueAt?.let { RoomRules.dueWords(it, now) }).joinToString(" · ").ifBlank { null },
        late = late, done = row.done,
        onTick = { actions.tick(row) },
        onClick = { actions.openRow(row) },
        modifier = Modifier.testTag("room_row")
    )
}


// ------------------------------------------------------------------ the library and one note

data class LibraryEntry(val noteId: String, val projectId: String?, val project: String, val title: String, val sub: String, val words: String = "", val at: Long = 0, val meeting: Boolean = false, val recorded: Boolean = false, val openTasks: Boolean = false)

/** How the library is ordered, and what of it shows. */
internal enum class LibrarySort(val label: String) { PROJECT("By project"), NEWEST("Newest"), TITLE("A to Z") }
internal enum class LibraryShow(val label: String) { ALL("Everything"), MEETINGS("Meetings"), NOTES("My notes"), OPEN("With open tasks"), RECORDED("Recorded"), LOOSE("No project") }

internal fun libraryRows(entries: List<LibraryEntry>, query: String, show: LibraryShow, sort: LibrarySort): List<Pair<String, List<LibraryEntry>>> {
    val words = com.craftflowtechnologies.meetingmind.core.work.WorkSearch.words(query)
    val shown = entries.filter { e ->
        words.all { it in e.title.lowercase() || it in e.words.lowercase() || it in e.project.lowercase() } && when (show) {
            LibraryShow.ALL -> true
            LibraryShow.MEETINGS -> e.meeting
            LibraryShow.NOTES -> !e.meeting
            LibraryShow.OPEN -> e.openTasks
            LibraryShow.RECORDED -> e.recorded
            LibraryShow.LOOSE -> e.projectId == null
        }
    }
    return when (sort) {
        LibrarySort.PROJECT -> shown.groupBy { it.project }.toList()
        LibrarySort.NEWEST -> shown.sortedByDescending { it.at }.groupBy { RoomRules.format("MMMM yyyy", it.at) }.toList()
        LibrarySort.TITLE -> shown.sortedBy { it.title.lowercase() }.groupBy { it.title.trim().take(1).uppercase().ifBlank { "#" } }.toList()
    }
}

@Composable
internal fun LibraryPage(entries: List<LibraryEntry>, open: (String) -> Unit, write: () -> Unit, back: () -> Unit, nav: RoomNav) {
    var query by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(LibraryShow.ALL) }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.PROJECT) }
    val grouped = remember(entries, query, show, sort) { libraryRows(entries, query, show, sort) }
    val scene = remember(entries) { LibraryWorld(entries.groupBy { it.project }.map { it.key to it.value.size }.take(4)) }
    RoomPage("Library", "room_library", scene, null, nav, back) {
        Lead("Library", "${RoomRules.count(entries.size, "note")}, kept whole.", "Everything you wrote, pasted or recorded for work.")
        RoomField(query, { query = it }, "Search your work", Modifier.testTag("room_library_search"))
        Cta(Modifier.padding(top = 10.dp)) { RoomButton("Write a note", write, kind = Button.QUIET) }
        if (entries.size > 3) {
            Chips(LibraryShow.entries.map { it to it.label }, show, { show = it }, Modifier.padding(top = 10.dp), tag = "room_library_show")
            Chips(LibrarySort.entries.map { it to it.label }, sort, { sort = it }, tag = "room_library_sort")
        }
        if (grouped.isEmpty()) Quiet(if (entries.isEmpty()) "No work notes yet." else "Nothing matches that.")
        grouped.forEach { (project, rows) ->
            Section(project) { RowList(rows) { e -> LineRow(e.title, if (sort == LibrarySort.PROJECT) e.sub else "${e.project} · ${e.sub}", onClick = { open(e.noteId) }) } }
        }
    }
}

/** A paragraph of a note, and what was taken from it. [here] is the one the page was opened for. */
data class Passage(val text: String, val mark: String? = null, val here: Boolean = false)

/** The tidy copy of a note. [make] is null where it can't be made: a locked project, or no cloud. */
class NoteTidy(val clean: String? = null, val busy: Boolean = false, val asked: Boolean = false, val notice: String? = null, val make: (() -> Unit)? = null)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun NotePage(kicker: String, title: String, passages: List<Passage>, loading: Boolean, edit: () -> Unit, ask: () -> Unit, back: () -> Unit, nav: RoomNav, tidy: NoteTidy = NoteTidy()) {
    var asWritten by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(tidy.clean != null, tidy.asked) { if (tidy.clean != null && tidy.asked) asWritten = false }
    val scene = remember(title, passages.any { it.mark != null }) { NoteWorld(passages.any { it.mark != null }, title) }
    RoomPage(title, "room_note", scene, null, nav, back, askLabel = "Ask about this note", windowShare = .28f) {
        if (room.pro) { if (kicker.isNotBlank()) Quiet(kicker) } else Lead(kicker, title.ifBlank { "Untitled" })
        Cta {
            RoomButton("Edit", edit, Modifier.testTag("room_note_edit"))
            RoomButton("Ask about this", ask, kind = Button.QUIET)
            if (tidy.make != null && tidy.clean == null) RoomButton(if (tidy.busy) "Tidying…" else "Tidy a copy", tidy.make, Modifier.testTag("room_note_tidy"), kind = Button.TEXT, enabled = !tidy.busy)
        }
        tidy.notice?.let { Quiet(it) }
        if (tidy.clean != null) Chips(listOf(true to "As I wrote it", false to "Cleaned up"), asWritten, { asWritten = it }, tag = "room_note_versions")
        if (tidy.clean != null && !asWritten) {
            Quiet("A copy Zuri tidied. Your own words are untouched.")
            Text(com.craftflowtechnologies.meetingmind.feature.assistant.markdown(tidy.clean), style = inter(16), color = room.ink)
            return@RoomPage
        }
        Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (passages.isEmpty()) Quiet(if (loading) "Opening…" else "Nothing is written here yet.")
            passages.forEach { p ->
                val here = remember { BringIntoViewRequester() }
                if (p.here) LaunchedEffect(p.text) { kotlinx.coroutines.delay(250); here.bringIntoView() }
                if (p.mark == null && !p.here) Text(p.text, style = inter(16), color = room.ink)
                else RoomCard(Modifier.bringIntoViewRequester(here).testTag(if (p.here) "room_here" else "room_marked"), tone = CardTone.ALERT, padding = 12.dp) {
                    Text((p.mark ?: "From here").uppercase(), style = inter(11, FontWeight.SemiBold), color = room.warn)
                    Spacer(Modifier.height(4.dp))
                    Text(p.text, style = inter(16), color = room.ink)
                }
            }
        }
    }
}
