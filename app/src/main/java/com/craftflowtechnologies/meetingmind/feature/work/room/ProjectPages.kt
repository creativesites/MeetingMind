package com.craftflowtechnologies.meetingmind.feature.work.room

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
import com.craftflowtechnologies.meetingmind.core.agent.ZuriUndo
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
internal fun ProjectsPage(projects: List<RoomProject>, loading: Boolean, open: (String) -> Unit, newProject: () -> Unit, back: () -> Unit, nav: RoomNav) {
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
    val everything: () -> Unit = {},
    val lock: (Boolean) -> Unit = {},
    val rename: () -> Unit = {},
    val unlock: () -> Unit = {}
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
    val settled: List<FactGroup> = emptyList()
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
                ProjectView.PAGE -> PagePartList(s, actions)
                ProjectView.NOTES -> NotesPart(s, state.now, actions)
                ProjectView.HISTORY -> HistoryPart(s, state, actions)
            }
        }
    }

    if (more) RoomSheet(s.project.name, { more = false }) {
        fun go(run: () -> Unit): () -> Unit = { more = false; run() }
        val items: List<Pair<String, () -> Unit>> = if (line.locked) listOf(
            "Unlock this project" to actions.unlock,
            "Rename, pause or delete" to actions.rename
        ) else listOf(
            "Book a meeting" to actions.schedule,
            "Brief: this week on a page" to actions.brief,
            "Make a page from it" to actions.makePage,
            "Tidy up" to actions.tidy,
            "How much Zuri does here" to actions.dial,
            "Lock this project" to { actions.lock(true) },
            "Board, timeline, risks and map" to actions.everything,
            "Rename, pause or delete" to actions.rename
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
    val mine = todo(s).filter { it.owner == null }
    val waiting = todo(s).filter { it.owner != null }
    Section("You owe", action = "Add", onAction = actions.addTask) {
        if (mine.isEmpty()) Quiet("Nothing on you here.") else RowList(mine) { PictureLine(it, state.now, actions) }
    }
    if (waiting.isNotEmpty()) Section("Waiting on") { RowList(waiting) { PictureLine(it, state.now, actions) } }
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
private fun PagePartList(s: ProjectState, actions: ProjectActions) {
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
                            Text(f.current.value, style = inter(15, FontWeight.SemiBold), color = room.ink)
                        }
                    }
                    is PagePart.Steps -> part.lists.forEach { list ->
                        Text(list.title, style = outfit(15), color = room.ink, modifier = Modifier.padding(top = 4.dp))
                        list.steps.forEachIndexed { i, step -> Text("${i + 1}.  $step", style = inter(14), color = room.ink, modifier = Modifier.padding(vertical = 2.dp)) }
                        Source(list.ref, actions.openNote)
                    }
                    is PagePart.Questions -> part.rows.forEach { q -> Fact(q.text, q.owner?.let { "Ask $it" }) }
                    is PagePart.Answered -> part.answers.forEach { a -> Fact(a.question, a.answer) { actions.openNote(a.ref.noteId) } }
                    is PagePart.Decided -> part.rows.forEach { d -> Fact(d.text, if (d.done) "Replaced since" else null) { actions.openRow(d) } }
                    is PagePart.Risks -> part.rows.forEach { r -> Fact(r.text, null) { actions.openRow(r) } }
                    is PagePart.Tools -> part.tools.forEach { t -> Fact(t.text, t.ref.noteTitle) { actions.openNote(t.ref.noteId) } }
                    is PagePart.Ideas -> part.ideas.forEach { t -> Fact(t.text, t.ref.noteTitle) { actions.openNote(t.ref.noteId) } }
                    is PagePart.Missing -> {
                        part.gaps.forEach { Fact(it, null) }
                        RoomLink("Ask who should", actions.addTask)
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
private fun NotesPart(s: ProjectState, now: Long, actions: ProjectActions) {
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
    }
}

@Composable
private fun HistoryPart(s: ProjectState, state: ProjectPageState, actions: ProjectActions) {
    val decided = s.rows.filter { it.kind == RowKind.DECISION }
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
                trailing = { if (!deed.undone && ZuriUndo.canUndo(deed.changeId)) RoomLink("Undo", { actions.undo(deed) }, Modifier.testTag("room_deed_undo")) }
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

@Composable
internal fun NotePage(kicker: String, title: String, passages: List<Passage>, loading: Boolean, edit: () -> Unit, ask: () -> Unit, back: () -> Unit, nav: RoomNav) {
    val scene = remember(title, passages.any { it.mark != null }) { NoteWorld(passages.any { it.mark != null }, title) }
    RoomPage(title, "room_note", scene, null, nav, back, askLabel = "Ask about this note", windowShare = .28f) {
        Lead(kicker, title.ifBlank { "Untitled" })
        Cta {
            RoomButton("Edit", edit, Modifier.testTag("room_note_edit"))
            RoomButton("Ask about this", ask, kind = Button.QUIET)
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
