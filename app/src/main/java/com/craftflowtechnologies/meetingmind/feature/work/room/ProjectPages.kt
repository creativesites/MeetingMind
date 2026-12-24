package com.craftflowtechnologies.meetingmind.feature.work.room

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
    bringBack: (String) -> Unit = {}
) {
    val sorted = RoomRules.worstFirst(projects)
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
            if (projects.isEmpty()) "A project keeps its notes, promises and decisions together." else "Each house is a project. It grows as things get done.",
            tone = if (late > 0) Tone.BAD else if (decide > 0) Tone.WARN else Tone.PLAIN
        )
        Cta {
            if (worst != null) RoomButton("Open ${worst.name}", { open(worst.id) })
            RoomButton("New project", newProject, Modifier.testTag("room_new_project"), kind = if (worst != null) Button.QUIET else Button.PRIMARY)
        }
        if (sorted.isNotEmpty()) Section("All projects") { RowList(sorted) { ProjectRow(it, open) } }
        if (putAway.isNotEmpty()) Section("Put away") {
            RowList(putAway) { (id, name, trashed) ->
                LineRow(name, if (trashed) "In the Trash" else "Archived", trailing = { RoomLink("Bring back", { bringBack(id) }, Modifier.testTag("room_bring_back")) })
            }
        }
    }
}

// ------------------------------------------------------------------ one project

internal enum class ProjectView(val label: String) { NOW("Now"), PAGE("Page"), NOTES("Notes & meetings"), HISTORY("History") }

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
    val everything: () -> Unit = {},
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
    val readOlder: () -> Unit = {}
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
    val older: Int = 0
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
        ProjectWorld(houseOf(line), sign.takeIf { !line.locked })
    }
    var view by rememberSaveable { mutableStateOf(ProjectView.NOW) }
    var more by remember { mutableStateOf(false) }

    RoomPage(
        s.project.name, "room_project_page", scene, RoomTab.PROJECTS, nav, actions.back,
        askLabel = if (line.locked) "Ask Zuri anything" else "Ask about ${s.project.name}",
        topEnd = { RoundButton(Icons.Outlined.MoreHoriz, "More", { more = true }, Modifier.testTag("room_more")) }
    ) {
        if (line.locked) {
            Lead("Locked project", "You locked this project.", "Nothing in it is read by Zuri or shown in the town until you unlock it.")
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
                line.total > 0 -> "On track" to Tone.OK
                else -> s.project.name to Tone.PLAIN
            }
            Lead(
                kicker, standsSentence(s, line),
                listOfNotNull("Made from ${RoomRules.count(s.notes.size, "note")}", if (line.total > 0) "${line.done} of ${line.total} done" else null).joinToString(" · "),
                tone
            )
            Cta {
                RoomButton("Add to this project", actions.add, Modifier.testTag("room_add_to_project"))
                RoomButton("Share", actions.share, kind = Button.QUIET)
            }
            state.notice?.let { RoomCard(Modifier.padding(top = 12.dp).testTag("room_notice"), tone = CardTone.ALERT) { Text(it, style = inter(14), color = room.ink) } }
            if (state.reading) Quiet("Zuri is reading your newest notes…")
            Chips(ProjectView.entries.map { it to it.label }, view, { view = it }, tag = "room_project_views")
            when (view) {
                ProjectView.NOW -> NowPart(s, state, actions)
                ProjectView.PAGE -> PagePartList(s, state.pages, actions)
                ProjectView.NOTES -> NotesPart(s, state, state.now, actions)
                ProjectView.HISTORY -> HistoryPart(s, state, actions)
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
            "Make a page from it" to actions.makePage,
            "Tidy up" to actions.tidy,
            "How much Zuri does here" to actions.dial,
            "Lock this project" to { actions.lock(true) },
            "Board" to actions.board,
            "Timeline, risks and map" to actions.everything,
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
private fun Source(ref: SourceRef, open: (String) -> Unit) {
    RoomLink("From ${ref.noteTitle.ifBlank { "a note" }}", { open(ref.noteId) }, Modifier.testTag("room_source"))
}

@Composable
private fun NowPart(s: ProjectState, state: ProjectPageState, actions: ProjectActions) {
    state.news?.let { news ->
        Section("Since your last note") {
            RoomCard { news.lines.forEach { Text("• $it", style = inter(14), color = room.ink, modifier = Modifier.padding(vertical = 2.dp)) }; Source(SourceRef(news.noteId, news.noteTitle, ""), actions.openNote) }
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
                            Source(v.ref, actions.openNote)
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
                        Source(fact.current.ref, actions.openNote)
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
    Section("You owe", action = "Add", onAction = actions.addTask) {
        if (mine.isEmpty()) Quiet("Nothing on you here.") else RowList(mine) { PictureLine(it, state.now, actions) }
    }
    if (waiting.isNotEmpty()) Section("Waiting on") { RowList(waiting) { PictureLine(it, state.now, actions) } }
    val questions = s.rows.filter { it.kind == RowKind.QUESTION && !it.done }
    if (questions.isNotEmpty()) Section("Needs an answer") {
        RowList(questions) { q -> LineRow(q.text, q.owner?.let { "Asked $it" } ?: "Tap to answer", Modifier.testTag("room_project_question"), onClick = { actions.openRow(q) }) }
    }
    if (mine.size + waiting.size >= 5) Cta(Modifier.padding(top = 14.dp)) { RoomButton("Tidy up this list", actions.tidy, Modifier.testTag("room_tidy"), kind = Button.TEXT) }
}

private fun kindWord(row: PictureRow): String = when (row.kind) {
    RowKind.TASK, RowKind.PROMISE -> if (row.owner == null) "To do" else "Waiting on"
    RowKind.DECISION -> if (row.toConfirm) "Decision to confirm" else "Decision"
    RowKind.QUESTION -> "Question"
    RowKind.RISK -> "Risk"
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
        ask.noteId?.let { id -> RoomLink("Where it came from", { actions.openNote(id) }) }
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

@Composable
private fun PagePartList(s: ProjectState, pages: List<Pair<String, String>>, actions: ProjectActions) {
    if (pages.isNotEmpty()) Section("Pages you made") {
        RowList(pages) { (id, title) -> LineRow(title.ifBlank { "Untitled page" }, onClick = { actions.openPage(id) }, modifier = Modifier.testTag("room_saved_page")) }
    }
    val parts = s.picture.parts.filter { it !is PagePart.SinceLast && it !is PagePart.Disagree && it !is PagePart.ToDo && it !is PagePart.Waiting }
    if (parts.isEmpty()) Quiet("The page is built from your notes. Add one, or paste something long, and its facts, steps and open questions appear here.")
    parts.forEach { part ->
        Section(if (part is PagePart.Missing) "Not said yet" else part.title) {
            RoomCard {
                when (part) {
                    is PagePart.Stands -> { Text(part.text.text, style = inter(15), color = room.ink); Source(part.text.ref, actions.openNote) }
                    is PagePart.Facts -> part.facts.forEach { f ->
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.openNote(f.current.ref.noteId) }.padding(vertical = 8.dp)) {
                            Text(f.label, style = inter(14), color = room.soft, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(f.current.value, style = inter(15, FontWeight.SemiBold), color = room.ink)
                                f.changedFrom?.let { Text("changed from ${it.value}", style = inter(13), color = room.soft, modifier = Modifier.testTag("room_changed_from")) }
                            }
                        }
                    }
                    is PagePart.Steps -> part.lists.forEach { list ->
                        Text(list.title, style = outfit(15), color = room.ink, modifier = Modifier.padding(top = 4.dp))
                        list.steps.forEachIndexed { i, step -> Text("${i + 1}.  $step", style = inter(14), color = room.ink, modifier = Modifier.padding(vertical = 2.dp)) }
                        Source(list.ref, actions.openNote)
                    }
                    is PagePart.Questions -> part.rows.forEach { q -> Fact(q.text, q.owner?.let { "Asked $it" } ?: "Tap to answer") { actions.openRow(q) } }
                    is PagePart.Answered -> part.answers.forEach { a -> Fact(a.question, a.answer) { actions.openNote(a.ref.noteId) } }
                    is PagePart.Decided -> part.rows.filter { !it.toConfirm }.forEach { d -> Fact(d.text, if (d.done) "Replaced since" else null) { actions.openRow(d) } }
                    is PagePart.Risks -> part.rows.forEach { r -> Fact(r.text, null) { actions.openRow(r) } }
                    is PagePart.Tools -> part.tools.forEach { t -> Fact(t.text, t.ref.noteTitle) { actions.openNote(t.ref.noteId) } }
                    is PagePart.Ideas -> part.ideas.forEach { t -> Fact(t.text, t.ref.noteTitle) { actions.openNote(t.ref.noteId) } }
                    is PagePart.Missing -> {
                        part.gaps.forEach { Fact(it, null) }
                        RoomLink("Add a task to find out", actions.addTask)
                    }
                    is PagePart.SinceLast, is PagePart.Disagree, is PagePart.ToDo, is PagePart.Waiting -> Unit
                }
            }
        }
    }
    Cta(Modifier.padding(top = 18.dp)) {
        RoomButton("Share this page", actions.share)
        RoomButton("Make a page from it", actions.makePage, kind = Button.QUIET)
    }
}

@Composable
private fun Fact(text: String, sub: String?, onClick: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(vertical = 6.dp)) {
        Text(text, style = inter(15), color = room.ink)
        if (!sub.isNullOrBlank()) Text(sub, style = inter(13), color = room.soft)
    }
}

@Composable
private fun NotesPart(s: ProjectState, state: ProjectPageState, now: Long, actions: ProjectActions) {
    Section("Notes and recordings", action = "Add", onAction = actions.add) {
        if (s.notes.isEmpty()) Quiet("Nothing yet. Paste, record or write something into this project.")
        else RowList(s.notes.asReversed()) { n ->
            LineRow(
                n.title.ifBlank { "Untitled" },
                listOf(noteKind(n.workflow), RoomRules.timeWords(n.createdAt, now)).joinToString(" · "),
                dot = projectColor(s.project.id, MM.colors.isDark),
                onClick = { actions.openNote(n.id) }
            )
        }
        if (state.older > 0) {
            Quiet("${RoomRules.count(state.older, "older note")} here ${if (state.older == 1) "was" else "were"} written before Zuri read notes by herself.")
            RoomLink("Read them for tasks and decisions", actions.readOlder, Modifier.testTag("room_read_older"))
        }
    }
}

@Composable
private fun HistoryPart(s: ProjectState, state: ProjectPageState, actions: ProjectActions) {
    val decided = s.rows.filter { it.kind == RowKind.DECISION && !it.toConfirm }
    val kept = s.rows.filter { it.done && (it.kind == RowKind.TASK || it.kind == RowKind.PROMISE) }
    Section("Decided") {
        if (decided.isEmpty()) Quiet("No decisions recorded yet.")
        else RowList(decided) { d -> LineRow(d.text, if (d.done) "Replaced since" else null, onClick = { actions.openRow(d) }) }
    }
    Section("What Zuri did") {
        if (state.deeds.isEmpty()) Quiet("Nothing in the last two weeks.")
        else RowList(state.deeds) { deed ->
            LineRow(
                deed.what, listOfNotNull(deed.source, RoomRules.timeWords(deed.at, state.now), if (deed.undone) "Undone" else null).joinToString(" · "),
                done = deed.undone,
                trailing = { if (deed.canUndo) RoomLink("Undo", { actions.undo(deed) }, Modifier.testTag("room_deed_undo")) }
            )
        }
    }
    if (kept.isNotEmpty()) Section("Done") { RowList(kept) { PictureLine(it, state.now, actions) } }
}

// ------------------------------------------------------------------ the library and one note

data class LibraryEntry(val noteId: String, val projectId: String?, val project: String, val title: String, val sub: String, val words: String = "")

@Composable
internal fun LibraryPage(entries: List<LibraryEntry>, open: (String) -> Unit, write: () -> Unit, back: () -> Unit, nav: RoomNav) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(entries, query) {
        if (query.isBlank()) entries else entries.filter { it.title.contains(query.trim(), true) || it.words.contains(query.trim(), true) }
    }
    val grouped = remember(shown) { shown.groupBy { it.project }.toList() }
    val scene = remember(entries) { LibraryWorld(entries.groupBy { it.project }.map { it.key to it.value.size }.take(4)) }
    RoomPage("Library", "room_library", scene, null, nav, back) {
        Lead("Library", "${RoomRules.count(entries.size, "note")}, kept whole.", "Everything you wrote, pasted or recorded for work.")
        RoomField(query, { query = it }, "Search your work", Modifier.testTag("room_library_search"))
        Cta(Modifier.padding(top = 10.dp)) { RoomButton("Write a note", write, kind = Button.QUIET) }
        if (shown.isEmpty()) Quiet(if (entries.isEmpty()) "No work notes yet." else "Nothing matches that.")
        grouped.forEach { (project, rows) ->
            Section(project) { RowList(rows) { e -> LineRow(e.title, e.sub, onClick = { open(e.noteId) }) } }
        }
    }
}

/** A paragraph of a note, and what was taken from it. */
data class Passage(val text: String, val mark: String? = null)

/** The tidy copy of a note. [make] is null where it can't be made: a locked project, or no cloud. */
class NoteTidy(val clean: String? = null, val busy: Boolean = false, val asked: Boolean = false, val notice: String? = null, val make: (() -> Unit)? = null)

@Composable
internal fun NotePage(kicker: String, title: String, passages: List<Passage>, loading: Boolean, edit: () -> Unit, ask: () -> Unit, back: () -> Unit, nav: RoomNav, tidy: NoteTidy = NoteTidy()) {
    var asWritten by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(tidy.clean != null, tidy.asked) { if (tidy.clean != null && tidy.asked) asWritten = false }
    val scene = remember(title, passages.any { it.mark != null }) { NoteWorld(passages.any { it.mark != null }, title) }
    RoomPage(title, "room_note", scene, null, nav, back, askLabel = "Ask about this note", windowShare = .28f) {
        Lead(kicker, title.ifBlank { "Untitled" })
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
                if (p.mark == null) Text(p.text, style = inter(16), color = room.ink)
                else RoomCard(Modifier.testTag("room_marked"), tone = CardTone.ALERT, padding = 12.dp) {
                    Text(p.mark.uppercase(), style = inter(11, FontWeight.SemiBold), color = room.warn)
                    Spacer(Modifier.height(4.dp))
                    Text(p.text, style = inter(16), color = room.ink)
                }
            }
        }
    }
}
