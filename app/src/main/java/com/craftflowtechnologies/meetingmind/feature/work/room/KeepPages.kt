package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.database.ZuriMemoryEntity
import com.craftflowtechnologies.meetingmind.core.work.ProjectIdeas
import com.craftflowtechnologies.meetingmind.core.work.XRayGraph
import com.craftflowtechnologies.meetingmind.core.work.XRayNode
import com.craftflowtechnologies.meetingmind.core.work.XRayNodeType
import com.craftflowtechnologies.meetingmind.core.work.picture.SourceRef
import com.craftflowtechnologies.meetingmind.core.work.picture.Tracker
import com.craftflowtechnologies.meetingmind.core.work.picture.TrackerRow
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// ------------------------------------------------------------------ what Zuri remembers

/** Everything the person told Zuri to remember, to read, correct and forget. [projects] names each project by id. */
@Composable
internal fun MemoryPage(memories: List<ZuriMemoryEntity>, projects: Map<String, String>, save: (ZuriMemoryEntity?, String) -> Unit, forget: (ZuriMemoryEntity) -> Unit, back: () -> Unit, nav: RoomNav) {
    var editing by remember { mutableStateOf<ZuriMemoryEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    RoomPage("What Zuri remembers", "room_memory", null, null, nav, back) {
        Lead(
            "Zuri", if (memories.isEmpty()) "Nothing yet." else "Zuri remembers ${RoomRules.count(memories.size, "thing")}.",
            "Only what you tell Zuri to remember, like “call Samantha Sam” or “I never work Fridays”. Nothing from a locked project is kept here."
        )
        Cta { RoomButton("Tell Zuri something", { adding = true }, Modifier.testTag("room_memory_add")) }
        memories.groupBy { it.projectId }.entries.sortedBy { it.key != null }.forEach { (project, rows) ->
            Section(if (project == null) "Everywhere" else projects[project] ?: "A project that is gone") {
                RowList(rows) { m -> LineRow(m.text, null, Modifier.testTag("room_memory_line"), onClick = { editing = m }, trailing = { RoomLink("Forget", { forget(m) }, Modifier.testTag("room_memory_forget")) }) }
            }
        }
    }
    if (adding || editing != null) {
        val was = editing
        var words by remember(was?.id, adding) { mutableStateOf(was?.text.orEmpty()) }
        fun close() { adding = false; editing = null }
        RoomSheet(if (was == null) "What should Zuri remember?" else "Put it right", ::close) {
            RoomField(words, { words = it }, "In a line", Modifier.testTag("room_memory_field"), minLines = 2)
            Cta(Modifier.padding(top = 10.dp)) { RoomButton("Save", { close(); save(was, words.trim()) }, Modifier.testTag("room_memory_save"), enabled = words.isNotBlank()) }
        }
    }
}

// ------------------------------------------------------------------ brief my AI

@Composable
internal fun AiBriefSheet(name: String, make: (ask: String, withNotes: Boolean) -> String, copy: (String) -> Unit, share: (String) -> Unit, onDismiss: () -> Unit) {
    var ask by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf(false) }
    val text = remember(ask, notes) { make(ask, notes) }
    RoomSheet("Brief my AI on $name", onDismiss) {
        Quiet("Paste this into ChatGPT, Claude, Gemini or any other. It says where the project stands, what was decided and what is open.")
        RoomField(ask, { ask = it }, "What do you want from it? (optional)", Modifier.padding(top = 8.dp).testTag("room_ai_ask"), minLines = 2)
        LineRow("Put my five newest notes in too", "Whole, so check them first. Private notes are never included.", trailing = { RoomSwitch(notes, { notes = it }, "Put my notes in too") })
        Cta(Modifier.padding(top = 10.dp)) {
            RoomButton("Copy it", { copy(text) }, Modifier.testTag("room_ai_copy"))
            RoomButton("Send to an app", { share(text) }, kind = Button.QUIET)
        }
        Section("What it will say") {
            RoomCard { Text(text.take(1_500) + if (text.length > 1_500) "…" else "", style = inter(13), color = room.ink, modifier = Modifier.testTag("room_ai_text")) }
        }
    }
}

// ------------------------------------------------------------------ keeping track

@Composable
internal fun NewTrackerSheet(save: (what: String, columns: List<String>) -> Unit, onDismiss: () -> Unit) {
    var what by remember { mutableStateOf("") }
    var columns by remember { mutableStateOf("") }
    RoomSheet("Keep track of something", onDismiss) {
        Quiet("Zuri fills the list from this project's notes, old and new, and shows where each line came from.")
        RoomField(what, { what = it }, "Every supplier quote, each candidate, bugs people report…", Modifier.padding(top = 8.dp).testTag("room_track_what"), minLines = 2)
        RoomField(columns, { columns = it }, "What to note for each, with commas (optional)", Modifier.padding(top = 8.dp).testTag("room_track_columns"))
        Cta(Modifier.padding(top = 10.dp)) {
            RoomButton("Start", { save(what.trim(), columns.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(Tracker.MAX_COLUMNS)) }, Modifier.testTag("room_track_save"), enabled = what.isNotBlank())
        }
    }
}

@Composable
internal fun TrackerSheet(t: Tracker, noteTitle: (String) -> String, openRef: (SourceRef) -> Unit, add: (List<String>) -> Unit, takeOut: (TrackerRow) -> Unit, stop: () -> Unit, onDismiss: () -> Unit) {
    var line by remember { mutableStateOf("") }
    RoomSheet(t.title, onDismiss) {
        if (t.shown.isEmpty()) Quiet("Nothing in your notes yet. It fills as you add to the project.")
        else RowList(t.shown) { r ->
            LineRow(
                r.cells.filter { it.isNotBlank() }.joinToString(" · "), if (r.noteId.isEmpty()) "You added this" else "From ${noteTitle(r.noteId)}", Modifier.testTag("room_track_row"),
                onClick = if (r.noteId.isEmpty()) null else ({ onDismiss(); openRef(SourceRef(r.noteId, noteTitle(r.noteId), r.quote)) }), trailing = { RoomLink("Take out", { takeOut(r) }) }
            )
        }
        if (t.columns.isNotEmpty()) {
            RoomField(line, { line = it }, t.columns.joinToString(", "), Modifier.padding(top = 10.dp).testTag("room_track_line"))
            Cta(Modifier.padding(top = 8.dp)) {
                RoomButton("Add a line", { add(line.split(',').map { it.trim() }); line = "" }, enabled = line.isNotBlank())
                RoomButton("Stop keeping track", stop, Modifier.testTag("room_track_stop"), kind = Button.TEXT)
            }
        } else Cta(Modifier.padding(top = 8.dp)) { RoomButton("Stop keeping track", stop, Modifier.testTag("room_track_stop"), kind = Button.TEXT) }
    }
}

// ------------------------------------------------------------------ notes that belong together

@Composable
internal fun IdeaCard(idea: ProjectIdeas.Idea, make: (String) -> Unit, no: () -> Unit) {
    var naming by remember { mutableStateOf(false) }
    RoomCard(Modifier.padding(top = 14.dp).testTag("room_idea")) {
        Text("${RoomRules.count(idea.noteIds.size, "note")} look like one thing: ${idea.name}.", style = outfit(17), color = room.ink)
        Text("Make it a project and they move in together.", style = inter(14), color = room.soft, modifier = Modifier.padding(top = 4.dp))
        Cta(Modifier.padding(top = 8.dp)) {
            RoomButton("Make the project", { naming = true }, Modifier.testTag("room_idea_yes"))
            RoomButton("No", no, Modifier.testTag("room_idea_no"), kind = Button.TEXT)
        }
    }
    if (naming) {
        var name by remember { mutableStateOf(idea.name) }
        RoomSheet("What is it called?", { naming = false }) {
            RoomField(name, { name = it }, "Project name")
            Cta(Modifier.padding(top = 10.dp)) { RoomButton("Make it", { naming = false; make(name.trim()) }, Modifier.testTag("room_idea_make"), enabled = name.isNotBlank()) }
        }
    }
}

// ------------------------------------------------------------------ how it connects

/** Where each thing sits on the map: the project in the middle, meetings and people near, the rest around. Pure. */
internal object MapPlaces {
    const val MAX = 28
    data class Place(val node: XRayNode, val x: Float, val y: Float)

    fun of(g: XRayGraph): List<Place> {
        val links = g.edges.filter { it.toNodeId != g.projectId && it.fromNodeId != g.projectId }.flatMap { listOf(it.fromNodeId, it.toNodeId) }.groupingBy { it }.eachCount()
        // The most connected first; a finished task tells the map little.
        val rest = g.nodes.filter { it.type != XRayNodeType.PROJECT }.sortedWith(compareBy({ it.status == "DONE" }, { -(links[it.id] ?: 0) })).take(MAX)
        val (near, far) = rest.partition { it.type == XRayNodeType.PERSON || it.type == XRayNodeType.MEETING }
        fun ring(nodes: List<XRayNode>, r: Float, turn: Float) = nodes.mapIndexed { i, n ->
            val a = turn + i * 2f * Math.PI.toFloat() / nodes.size
            Place(n, .5f + r * cos(a), .5f + r * sin(a))
        }
        return listOfNotNull(g.nodes.firstOrNull { it.type == XRayNodeType.PROJECT }?.let { Place(it, .5f, .5f) }) + ring(near, .24f, -1.2f) + ring(far.sortedBy { it.type }, .44f, -1.57f)
    }

    /** What is joined to [id], and how. */
    fun joined(g: XRayGraph, id: String): List<Pair<XRayNode, String>> {
        val byId = g.nodes.associateBy { it.id }
        return g.edges.mapNotNull { e ->
            when (id) {
                e.fromNodeId -> byId[e.toNodeId]?.let { it to e.label }
                e.toNodeId -> byId[e.fromNodeId]?.let { it to e.label }
                else -> null
            }
        }.distinctBy { it.first.id }
    }
}

private fun word(t: XRayNodeType) = when (t) {
    XRayNodeType.PROJECT -> "Project"; XRayNodeType.PERSON -> "Person"; XRayNodeType.DECISION -> "Decision"; XRayNodeType.RISK -> "Risk"; XRayNodeType.MEETING -> "Meeting"; XRayNodeType.TASK -> "Task"
}

@Composable
internal fun MapPage(name: String, graph: XRayGraph?, open: (XRayNode) -> Unit, back: () -> Unit, nav: RoomNav) {
    var picked by remember(graph?.projectId) { mutableStateOf<String?>(null) }
    RoomPage("How it connects", "room_map", null, null, nav, back) {
        if (graph == null) { Quiet("Drawing the map…"); return@RoomPage }
        val places = remember(graph) { MapPlaces.of(graph) }
        val others = graph.nodes.size - 1
        Lead(name, if (others <= 0) "Nothing to connect yet." else "${RoomRules.count(others, "thing")} around it.", if (others <= 0) "People, meetings, decisions and tasks appear here as you add them." else "Tap a dot to see what it is joined to.")
        if (others > 0) {
            val at = places.associateBy { it.node.id }
            val now = picked?.let { graph.nodes.firstOrNull { n -> n.id == it } }
            val joined = now?.let { MapPlaces.joined(graph, it.id) }.orEmpty()
            val lit = joined.map { it.first.id }.toSet() + listOfNotNull(picked)
            val ink = room.ink
            val accents = mapOf(XRayNodeType.PERSON to room.warn, XRayNodeType.MEETING to room.accent, XRayNodeType.DECISION to room.ok, XRayNodeType.RISK to room.bad, XRayNodeType.TASK to room.soft, XRayNodeType.PROJECT to room.ink)
            RoomCard(padding = 0.dp) {
                Canvas(
                    Modifier.fillMaxWidth().height(330.dp).testTag("room_map_canvas").semantics { contentDescription = "Map of $name. The list below holds the same things." }
                        .pointerInput(places) {
                            detectTapGestures { tap ->
                                val hit = places.minByOrNull { hypot(it.x * size.width - tap.x, it.y * size.height - tap.y) }
                                picked = hit?.takeIf { hypot(it.x * size.width - tap.x, it.y * size.height - tap.y) < 28.dp.toPx() }?.node?.id
                            }
                        }
                ) {
                    fun p(id: String) = at[id]?.let { Offset(it.x * size.width, it.y * size.height) }
                    graph.edges.forEach { e ->
                        val a = p(e.fromNodeId); val b = p(e.toNodeId)
                        if (a != null && b != null) {
                            val on = picked != null && (e.fromNodeId == picked || e.toNodeId == picked)
                            drawLine(ink.copy(alpha = if (on) .7f else if (picked != null) .06f else .16f), a, b, (if (on) 2.dp else 1.dp).toPx())
                        }
                    }
                    places.forEach { pl ->
                        val c = accents.getValue(pl.node.type)
                        val r = (if (pl.node.type == XRayNodeType.PROJECT) 16.dp else if (pl.node.id == picked) 11.dp else 8.dp).toPx()
                        drawCircle(c.copy(alpha = if (picked == null || pl.node.id in lit) 1f else .25f), r, Offset(pl.x * size.width, pl.y * size.height))
                    }
                }
            }
            if (now != null) Section(now.title) {
                RoomCard(Modifier.testTag("room_map_picked")) {
                    Text(listOfNotNull(word(now.type), now.subtitle).joinToString(" · "), style = inter(14), color = room.soft)
                    now.citationQuote?.takeIf { it.isNotBlank() }?.let { Text("“$it”", style = inter(14), color = room.ink, modifier = Modifier.padding(top = 6.dp)) }
                    if (now.type != XRayNodeType.PROJECT) RoomLink("Open", { open(now) })
                }
                val near = joined.filter { it.first.type != XRayNodeType.PROJECT }
                if (near.isEmpty()) Quiet("Joined to the project only.") else RowList(near.take(20)) { (n, how) -> LineRow(n.title, "${word(n.type)} · $how", onClick = { picked = n.id }) }
            }
            // The map shows the busiest; the lists hold everything.
            graph.clusters.forEach { c -> Section(c.label) { RowList(c.nodes.take(30)) { n -> LineRow(n.title, n.subtitle, Modifier.testTag("room_map_line"), done = n.status == "DONE", onClick = { open(n) }) } } }
        }
    }
}
