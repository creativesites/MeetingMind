package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.core.work.TimelineEntry
import com.craftflowtechnologies.meetingmind.core.work.pages.Binding
import com.craftflowtechnologies.meetingmind.core.work.pages.BoundData
import com.craftflowtechnologies.meetingmind.core.work.pages.ChartKind
import com.craftflowtechnologies.meetingmind.core.work.pages.ComponentType
import com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent
import com.craftflowtechnologies.meetingmind.core.work.picture.FactGroup
import com.craftflowtechnologies.meetingmind.core.work.picture.PageLayout
import com.craftflowtechnologies.meetingmind.core.work.picture.PagePart
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.RowKind
import com.craftflowtechnologies.meetingmind.core.work.picture.SourceRef
import com.craftflowtechnologies.meetingmind.feature.work.pages.PagePartView
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** Who and what belongs to a project. */
data class ProjectAbout(
    val client: String? = null,
    /** Person id, name, and what they do here. */
    val people: List<Triple<String, String, String>> = emptyList(),
    /** Files in the project's notes: the note's id, the file's name, the note's title. */
    val files: List<Triple<String, String, String>> = emptyList(),
    /** People and organisations to choose from. */
    val everyone: List<String> = emptyList(),
    val organisations: List<String> = emptyList(),
    /** yyyy-MM-dd, or blank. */
    val start: String = "",
    val end: String = "",
    /** The person's own details: name and value. */
    val details: List<Pair<String, String>> = emptyList()
) {
    companion object {
        /** A day as it is kept, blank for none, null when the words are not a day. */
        fun day(words: String): String? = words.trim().let { w ->
            if (w.isEmpty()) "" else runCatching { java.time.LocalDate.parse(w).toString() }.getOrNull()
        }

        /** "Budget: K12,000", one on each line. A line with no name is left out. */
        fun details(lines: String): List<Pair<String, String>> =
            lines.lines().map { it.substringBefore(':').trim() to it.substringAfter(':', "").trim() }.filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
    }
}

class AboutActions(
    val client: (String?) -> Unit = {},
    val addPerson: (String, String) -> Unit = { _, _ -> },
    val removePerson: (String) -> Unit = {},
    val openPerson: (String) -> Unit = {},
    val addLink: (String, String) -> Unit = { _, _ -> },
    val removeLink: (Pair<String, String>) -> Unit = {},
    val openLink: (String) -> Unit = {},
    val details: (start: String, end: String, details: List<Pair<String, String>>) -> Unit = { _, _, _ -> }
)

/** Parts shown on the Now view, or above the page, so not again among the page's own. */
internal fun pageParts(s: ProjectState): List<PagePart> =
    s.picture.parts.filter { it !is PagePart.SinceLast && it !is PagePart.Disagree && it !is PagePart.ToDo && it !is PagePart.Waiting }

/** Charts, tables and lists that can be put on a page. Their figures are the app's own, counted when the page opens. */
internal val AddableParts: List<PageComponent> = listOf(
    PageComponent("figures", ComponentType.METRIC_TILES, "Figures", Binding.METRICS),
    PageComponent("done-weekly", ComponentType.CHART, "Done each week", Binding.TASKS_DONE_PER_WEEK, chart = ChartKind.BAR),
    PageComponent("by-person", ComponentType.CHART, "Open tasks by person", Binding.TASKS_BY_OWNER, chart = ChartKind.BAR),
    PageComponent("by-state", ComponentType.CHART, "Tasks by state", Binding.TASKS_BY_STATUS, chart = ChartKind.DONUT),
    PageComponent("meetings-weekly", ComponentType.CHART, "Meetings each week", Binding.MEETINGS_PER_WEEK, chart = ChartKind.LINE),
    PageComponent("tasks-table", ComponentType.TABLE, "Table of open tasks", Binding.OPEN_TASKS),
    PageComponent("dates", ComponentType.TIMELINE, "Dates ahead", Binding.TIMELINE),
    PageComponent("people", ComponentType.PEOPLE, "Who has what", Binding.PEOPLE_LOAD)
)

@Composable
internal fun SourceLine(ref: SourceRef, open: (SourceRef) -> Unit) {
    if (ref.byHand) Quiet("You put this right.")
    else RoomLink("From ${ref.noteTitle.ifBlank { "a note" }}", { open(ref) }, Modifier.testTag("room_source"))
}

// ------------------------------------------------------------------ page

@Composable
internal fun PageView(s: ProjectState, state: ProjectPageState, actions: ProjectActions) {
    val parts = pageParts(s)
    val keys = parts.map { it.key }
    val byKey = parts.associateBy { it.key }
    val added = s.layout.added.associateBy { PageLayout.keyOf(it) }
    val shown = s.layout.arrange(keys)
    var arranging by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var fact by remember { mutableStateOf<String?>(null) }

    Section("Project page") {}
    if (state.pages.isNotEmpty()) Section("Pages you made") {
        RowList(state.pages) { (id, title) -> LineRow(title.ifBlank { "Untitled page" }, onClick = { actions.openPage(id) }, modifier = Modifier.testTag("room_saved_page")) }
    }
    if (shown.isEmpty()) Quiet("The page is built from your notes. Add one, or paste something long, and its facts, steps and open questions appear here.")
    Cta(Modifier.padding(top = 12.dp)) {
        if (shown.isNotEmpty()) RoomButton(if (arranging) "Done" else "Arrange", { arranging = !arranging }, Modifier.testTag("room_arrange"), kind = Button.QUIET)
        RoomButton("Add a part", { adding = true }, Modifier.testTag("room_add_part"), kind = Button.QUIET)
        RoomButton("Say what to change", actions.askPage, Modifier.testTag("room_ask_page"), kind = Button.TEXT)
    }
    val one: @Composable (String) -> Unit = { key ->
        val part = byKey[key]
        val mine = added[key]
        val title = part?.let { if (it is PagePart.Missing) "Not said yet" else it.title } ?: mine?.title.orEmpty()
        Column(Modifier.fillMaxWidth().padding(top = 22.dp).testTag("part_$key")) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = outfit(17), color = room.ink, modifier = Modifier.weight(1f))
                if (key in s.layout.pinned && !arranging) Text("Pinned", style = inter(12, FontWeight.SemiBold), color = room.soft)
                if (s.layout.isNew(key)) NewPill()
            }
            if (arranging) ArrangeRow(key, s.layout, keys, shown, actions)
            Spacer(Modifier.padding(top = 6.dp))
            when {
                part != null -> RoomCard { PartBody(part, actions, openFact = { fact = it.key }) }
                mine != null -> RoomCard(padding = 6.dp) { PagePartView(mine.copy(title = ""), state.bound[mine.id]) }
            }
        }
    }
    // Side by side where there is room; in one line while they are being moved, so up and down mean what they say.
    if (LocalWide.current && !arranging) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        (0..1).forEach { side -> Column(Modifier.weight(1f)) { shown.filterIndexed { i, _ -> i % 2 == side }.forEach { one(it) } } }
    } else shown.forEach { one(it) }
    Cta(Modifier.padding(top = 18.dp)) {
        RoomButton("Share this page", actions.share)
        RoomButton("Make a page from it", actions.makePage, kind = Button.QUIET)
    }

    if (adding) RoomSheet("Add a part", { adding = false }) {
        fun go(run: () -> Unit): () -> Unit = { adding = false; run() }
        val hidden = parts.filter { it.key in s.layout.hidden }
        if (hidden.isNotEmpty()) Section("Hidden") { RowList(hidden) { p -> LineRow(p.title, "Bring it back", onClick = go { actions.layout { it.show(p.key) } }) } }
        Section("From your notes") {
            RowList(listOf("Keep track of something" to actions.newTracker, "A fact" to { actions.fixFact(null) }, "A risk" to { actions.addItem(RowKind.RISK) }, "Something it must do" to { actions.addItem(RowKind.REQUIREMENT) }, "A question" to { actions.addItem(RowKind.QUESTION) })) { (label, run) ->
                LineRow(label, onClick = go(run))
            }
        }
        Section("Charts and lists") {
            RowList(AddableParts.filter { a -> s.layout.added.none { it.id == a.id } }) { p -> LineRow(p.title, onClick = go { actions.layout { it.add(p) } }, modifier = Modifier.testTag("add_${p.id}")) }
        }
    }
    s.picture.facts.firstOrNull { it.key == fact }?.let { f -> FactSheet(f, actions) { fact = null } }
}

@Composable
private fun ArrangeRow(key: String, layout: PageLayout, keys: List<String>, shown: List<String>, actions: ProjectActions) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("room_arrange_row")) {
        if (key != shown.first()) RoomLink("Up", { actions.layout { it.move(keys, key, PageLayout.Move.UP) } })
        if (key != shown.last()) RoomLink("Down", { actions.layout { it.move(keys, key, PageLayout.Move.DOWN) } })
        RoomLink(if (key in layout.pinned) "Unpin" else "Pin to the top", { actions.layout { it.pin(key, key !in layout.pinned) } })
        RoomLink(if (layout.added.any { PageLayout.keyOf(it) == key }) "Remove" else "Hide", { actions.layout { it.remove(key) } }, Modifier.testTag("hide_$key"))
    }
}

@Composable
private fun PartBody(part: PagePart, actions: ProjectActions, openFact: (FactGroup) -> Unit) {
    when (part) {
        is PagePart.Stands -> { Text(part.text.text, style = inter(15), color = room.ink); SourceLine(part.text.ref, actions.openRef) }
        is PagePart.Facts -> part.facts.forEach { f ->
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { openFact(f) }.padding(vertical = 8.dp).testTag("room_fact")) {
                Text(f.label, style = inter(14), color = room.soft, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 220.dp)) {
                    Text(f.current.value, style = inter(15, FontWeight.SemiBold), color = room.ink)
                    f.changedFrom?.let { Text("changed from ${it.value}", style = inter(13), color = room.soft, modifier = Modifier.testTag("room_changed_from")) }
                }
            }
        }
        is PagePart.Steps -> part.lists.forEach { list ->
            Text(list.title, style = outfit(15), color = room.ink, modifier = Modifier.padding(top = 4.dp))
            list.steps.forEachIndexed { i, step -> Text("${i + 1}.  $step", style = inter(14), color = room.ink, modifier = Modifier.padding(vertical = 2.dp)) }
            SourceLine(list.ref, actions.openRef)
        }
        is PagePart.Questions -> part.rows.forEach { q -> FactLine(q.text, q.owner?.let { "Asked $it" } ?: "Tap to answer") { actions.openRow(q) } }
        is PagePart.Answered -> part.answers.forEach { a -> FactLine(a.question, a.answer) { actions.openRef(a.ref) } }
        is PagePart.Decided -> part.rows.filter { !it.toConfirm }.forEach { d -> FactLine(d.text, if (d.done) "Replaced since" else null) { actions.openRow(d) } }
        is PagePart.Risks -> part.rows.forEach { r -> FactLine(r.text, null) { actions.openRow(r) } }
        is PagePart.Needs -> part.rows.forEach { r -> FactLine(r.text, null) { actions.openRow(r) } }
        is PagePart.Tables -> part.tables.forEach { t -> NoteTable(t.title, t.header, t.rows); SourceLine(t.ref, actions.openRef) }
        is PagePart.Code -> part.pieces.forEach { c ->
            Text(listOf(c.title, c.language).filter { it.isNotBlank() }.joinToString(" · "), style = outfit(15), color = room.ink)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(room.ink.copy(alpha = .06f), RoundedCornerShape(12.dp)).horizontalScroll(rememberScrollState()).padding(12.dp).testTag("room_code")) {
                Text(c.code, style = inter(13).copy(fontFamily = FontFamily.Monospace), color = room.ink, softWrap = false)
            }
            SourceLine(c.ref, actions.openRef)
        }
        is PagePart.Tracked -> {
            val t = part.tracker
            if (t.shown.isEmpty()) Text(if (t.read.isEmpty()) "Zuri looks through your notes for this next time they are read." else "Nothing in your notes yet.", style = inter(14), color = room.soft)
            else NoteTable("", t.columns, t.shown.map { it.cells })
            RoomLink("Lines and where they came from", { actions.openTracker(t) }, Modifier.testTag("room_open_tracker"))
        }
        is PagePart.Tools -> part.tools.forEach { t -> FactLine(t.text, t.ref.noteTitle) { actions.openRef(t.ref) } }
        is PagePart.Ideas -> part.ideas.forEach { t -> FactLine(t.text, t.ref.noteTitle) { actions.openRef(t.ref) } }
        is PagePart.Missing -> {
            part.gaps.forEach { FactLine(it, null) }
            RoomLink("Add a task to find out", actions.addTask)
        }
        is PagePart.SinceLast, is PagePart.Disagree, is PagePart.ToDo, is PagePart.Waiting -> Unit
    }
}

/** A wide table scrolls sideways inside its card, never the page. */
@Composable
private fun NoteTable(title: String, header: List<String>, rows: List<List<String>>) {
    if (title.isNotBlank()) Text(title, style = outfit(15), color = room.ink)
    val columns = maxOf(header.size, rows.maxOfOrNull { it.size } ?: 0)
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).horizontalScroll(rememberScrollState()).testTag("room_table"), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        repeat(columns) { c ->
            Column(Modifier.widthIn(max = 200.dp)) {
                Text(header.getOrNull(c).orEmpty(), style = inter(13, FontWeight.SemiBold), color = room.soft, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))
                rows.forEach { r -> Text(r.getOrNull(c).orEmpty().ifBlank { "–" }, style = inter(14), color = room.ink, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp)) }
            }
        }
    }
}

@Composable
internal fun FactLine(text: String, sub: String?, onClick: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(vertical = 6.dp)) {
        Text(text, style = inter(15), color = room.ink)
        if (!sub.isNullOrBlank()) Text(sub, style = inter(13), color = room.soft)
    }
}

/** One fact: every value it has had, where each came from, and the person's own word on it. */
@Composable
private fun FactSheet(fact: FactGroup, actions: ProjectActions, onDismiss: () -> Unit) {
    RoomSheet(fact.label, onDismiss) {
        fact.values.asReversed().forEach { v ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(v.value, style = outfit(17), color = if (v == fact.current) room.ink else room.soft, modifier = Modifier.weight(1f))
                SourceLine(v.ref) { onDismiss(); actions.openRef(it) }
            }
        }
        Cta(Modifier.padding(top = 12.dp)) {
            RoomButton("Put it right", { onDismiss(); actions.fixFact(fact) }, Modifier.testTag("room_fix_fact"))
            if (fact.values.any { it.ref.byHand }) RoomButton("Undo my change", { onDismiss(); actions.clearFact(fact) }, Modifier.testTag("room_clear_fact"), kind = Button.TEXT)
        }
    }
}

// ------------------------------------------------------------------ notes

@Composable
internal fun NotesView(s: ProjectState, state: ProjectPageState, actions: ProjectActions) {
    var open by remember { mutableStateOf<NoteEntity?>(null) }
    val notes = s.notes.asReversed()
    val headed = notes.filter { s.groups[it.id] != null }.groupBy { s.groups.getValue(it.id) }

    @Composable
    fun Rows(list: List<NoteEntity>) = RowList(list) { n ->
        LineRow(
            n.title.ifBlank { "Untitled" },
            listOfNotNull(noteKind(n.workflow), RoomRules.timeWords(n.createdAt, state.now), "may be out of date".takeIf { n.id in s.old }).joinToString(" · "),
            dot = projectColor(s.project.id, MM.colors.isDark),
            onClick = { actions.openNote(n.id) },
            trailing = { RoomLink("•••", { open = n }, Modifier.testTag("room_note_more")) }
        )
    }
    headed.forEach { (heading, list) -> Section(heading, Modifier.testTag("room_heading")) { Rows(list) } }
    Section(if (headed.isEmpty()) "Notes and recordings" else "Everything else", action = "Add", onAction = actions.add) {
        val rest = notes.filter { s.groups[it.id] == null }
        if (notes.isEmpty()) Quiet("Nothing yet. Paste, record or write something into this project.")
        else if (rest.isEmpty()) Quiet("Every note is under a heading.")
        else Rows(rest)
        if (state.older > 0) {
            Quiet("${RoomRules.count(state.older, "older note")} here ${if (state.older == 1) "was" else "were"} written before Zuri read notes by herself.")
            RoomLink("Read them for tasks and decisions", actions.readOlder, Modifier.testTag("room_read_older"))
        }
    }
    open?.let { n ->
        var heading by remember(n.id) { mutableStateOf("") }
        RoomSheet(n.title.ifBlank { "Untitled" }, { open = null }) {
            fun put(to: String?) { open = null; actions.group(n.id, to) }
            Section("Put it under a heading") {
                val used = s.groups.values.distinct()
                if (used.isNotEmpty()) RowList(used) { h -> LineRow(h, if (s.groups[n.id] == h) "It is here" else null, onClick = { put(h) }) }
                RoomField(heading, { heading = it }, "A new heading", Modifier.padding(top = 8.dp).testTag("room_heading_field"))
                Cta(Modifier.padding(top = 8.dp)) {
                    RoomButton("Put it there", { put(heading) }, Modifier.testTag("room_heading_save"), enabled = heading.isNotBlank())
                    if (s.groups[n.id] != null) RoomButton("Take it out", { put(null) }, kind = Button.TEXT)
                }
            }
            Section("Is it still right?") {
                val old = n.id in s.old
                Quiet(if (old) "Marked as possibly out of date: newer notes are used instead of it." else "Mark it, and what newer notes say is used instead.")
                RoomLink(if (old) "It is still right" else "This may be out of date", { open = null; actions.old(n.id, !old) }, Modifier.testTag("room_note_old"))
            }
        }
    }
}

// ------------------------------------------------------------------ history

@Composable
internal fun HistoryView(s: ProjectState, state: ProjectPageState, actions: ProjectActions, row: @Composable (com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow) -> Unit) {
    val decided = s.rows.filter { it.kind == RowKind.DECISION && !it.toConfirm }
    val kept = s.rows.filter { it.done && (it.kind == RowKind.TASK || it.kind == RowKind.PROMISE) }
    val ahead = s.rows.filter { !it.done && it.dueAt != null }.sortedBy { it.dueAt }
    var all by rememberSaveable { mutableStateOf(false) }
    if (ahead.isNotEmpty()) Section("Dates ahead", Modifier.testTag("room_ahead")) { RowList(ahead.take(8)) { row(it) } }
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
    if (state.timeline.isNotEmpty()) Section("Everything that happened", Modifier.testTag("room_timeline"), action = if (state.timeline.size > SHORT) (if (all) "Show less" else "Show all") else null, onAction = { all = !all }) {
        RowList(if (all) state.timeline else state.timeline.take(SHORT)) { e -> LineRow(e.text, RoomRules.timeWords(e.at, state.now), onClick = { actions.openMoment(e) }) }
    }
    if (kept.isNotEmpty()) Section("Done") { RowList(kept) { row(it) } }
}

private const val SHORT = 12

// ------------------------------------------------------------------ about

@Composable
internal fun AboutView(s: ProjectState, about: ProjectAbout, actions: AboutActions, openNote: (String) -> Unit) {
    var asking by remember { mutableStateOf<String?>(null) }
    Section("Who it is for", action = if (about.client == null) "Add" else "Change", onAction = { asking = "client" }) {
        if (about.client == null) Quiet("No client or organisation set.") else RoomCard(Modifier.testTag("room_client")) { Text(about.client, style = outfit(17), color = room.ink) }
    }
    Section("People", action = "Add", onAction = { asking = "person" }) {
        if (about.people.isEmpty()) Quiet("Nobody is on it yet.")
        else RowList(about.people) { (id, name, role) ->
            LineRow(name, role.ifBlank { null }, onClick = { actions.openPerson(id) }, trailing = { RoomLink("Take off", { actions.removePerson(id) }, Modifier.testTag("room_member_off")) })
        }
    }
    Section("Links", action = "Add", onAction = { asking = "link" }) {
        if (s.links.isEmpty()) Quiet("Keep the project's web addresses here.")
        else RowList(s.links) { link -> LineRow(link.first.ifBlank { link.second }, link.second, onClick = { actions.openLink(link.second) }, trailing = { RoomLink("Remove", { actions.removeLink(link) }) }) }
    }
    Section("Dates and details", action = if (about.start.isBlank() && about.end.isBlank() && about.details.isEmpty()) "Add" else "Change", onAction = { asking = "details" }) {
        val lines = listOfNotNull(about.start.ifBlank { null }?.let { "Starts" to it }, about.end.ifBlank { null }?.let { "Ends" to it }) + about.details
        if (lines.isEmpty()) Quiet("When it starts and ends, and anything else worth keeping, like a budget or a reference.")
        else RowList(lines) { (name, value) -> LineRow(name, value) }
    }
    if (asking == "details") {
        var start by remember { mutableStateOf(about.start) }
        var end by remember { mutableStateOf(about.end) }
        var more by remember { mutableStateOf(about.details.joinToString("\n") { "${it.first}: ${it.second}" }) }
        val from = ProjectAbout.day(start); val to = ProjectAbout.day(end)
        RoomSheet("Dates and details", { asking = null }) {
            RoomField(start, { start = it }, "Starts, like 2026-10-01", Modifier.testTag("room_details_start"))
            RoomField(end, { end = it }, "Ends", Modifier.padding(top = 8.dp).testTag("room_details_end"))
            RoomField(more, { more = it }, "Budget: K12,000 (one on each line)", Modifier.padding(top = 8.dp).testTag("room_details_more"), minLines = 3)
            if (from == null || to == null) Quiet("Write a day as 2026-10-01.")
            else if (from.isNotEmpty() && to.isNotEmpty() && to < from) Quiet("It ends before it starts.")
            Cta(Modifier.padding(top = 10.dp)) {
                RoomButton("Save", { asking = null; actions.details(from.orEmpty(), to.orEmpty(), ProjectAbout.details(more)) }, Modifier.testTag("room_details_save"),
                    enabled = from != null && to != null && (from.isEmpty() || to.isEmpty() || to >= from))
            }
        }
    }
    Section("Files") {
        if (about.files.isEmpty()) Quiet("Files and pictures in the project's notes appear here.")
        else RowList(about.files) { (noteId, name, note) -> LineRow(name, "In $note", onClick = { openNote(noteId) }, modifier = Modifier.testTag("room_file")) }
    }
    asking?.takeIf { it != "details" }?.let { what ->
        var first by remember(what) { mutableStateOf("") }
        var second by remember(what) { mutableStateOf("") }
        RoomSheet(when (what) { "client" -> "Who is it for?"; "person" -> "Who is on it?"; else -> "Add a link" }, { asking = null }) {
            RoomField(first, { first = it }, when (what) { "client" -> "Client or organisation"; "person" -> "Name"; else -> "Address, like example.com/plan" }, Modifier.testTag("room_about_first"))
            if (what != "client") RoomField(second, { second = it }, if (what == "person") "What they do here (optional)" else "What it is (optional)", Modifier.padding(top = 8.dp))
            val known = (if (what == "client") about.organisations else if (what == "person") about.everyone else emptyList()).filter { it.contains(first.trim(), ignoreCase = true) && !it.equals(first.trim(), ignoreCase = true) }.take(5)
            if (known.isNotEmpty()) RowList(known) { LineRow(it, onClick = { first = it }) }
            Cta(Modifier.padding(top = 10.dp)) {
                RoomButton("Save", {
                    asking = null
                    when (what) { "client" -> actions.client(first.trim()); "person" -> actions.addPerson(first.trim(), second.trim()); else -> actions.addLink(second.trim(), first.trim()) }
                }, Modifier.testTag("room_about_save"), enabled = first.isNotBlank())
                if (what == "client" && about.client != null) RoomButton("Nobody", { asking = null; actions.client(null) }, kind = Button.TEXT)
            }
        }
    }
}
