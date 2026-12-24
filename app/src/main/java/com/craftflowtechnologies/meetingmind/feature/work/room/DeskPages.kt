package com.craftflowtechnologies.meetingmind.feature.work.room

import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ParcelItem
import androidx.compose.ui.Alignment
import com.craftflowtechnologies.meetingmind.ai.assistant.AskSource
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantAction
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantMessage
import com.craftflowtechnologies.meetingmind.core.agent.ZuriDeed
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.feature.work.drop.DropCopy
import com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInState
import com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInViewModel
import com.craftflowtechnologies.meetingmind.feature.work.drop.DropRows
import com.craftflowtechnologies.meetingmind.feature.work.drop.DropStep
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.AddWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.AskWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.DecisionsWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.InboxWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.PeopleWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.PersonWorld
import com.craftflowtechnologies.meetingmind.ui.theme.WorkRoomColors

private fun faceColour(id: String) = WorkRoomColors.People[RoomRules.personColour(id, WorkRoomColors.People.size)]

// ------------------------------------------------------------------ add anything

class AddActions(
    val back: () -> Unit = {},
    val text: (String) -> Unit = {},
    val paste: () -> Unit = {},
    val read: () -> Unit = {},
    val record: () -> Unit = {},
    val say: () -> Unit = {},
    val write: () -> Unit = {},
    val files: () -> Unit = {},
    val toggle: (String) -> Unit = {},
    val move: (String, String?) -> Unit = { _, _ -> },
    val file: () -> Unit = {},
    val oneNote: () -> Unit = {},
    val startOver: () -> Unit = {},
    val undo: () -> Unit = {},
    /** Chooses the project the paste is read against. Null when the page was opened from one. */
    val project: ((String?) -> Unit)? = null
)

@Composable
internal fun AddPage(state: DropItInState, actions: AddActions, nav: RoomNav) {
    val scene = remember(state.step, state.selected.size) { AddWorld(state.step == DropStep.READING, state.selected.size) }
    var moving by remember { mutableStateOf<Change?>(null) }
    var choosing by remember { mutableStateOf(false) }
    val names = state.projects.associate { it.id to it.name }
    val words = state.text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    RoomPage(if (state.inHand != null) "Hand it to Zuri" else "Add", "room_add", scene, RoomTab.ADD, nav, actions.back, windowShare = .3f) {
        when (state.step) {
            DropStep.IDLE -> {
                Lead("Anything long is fine", "Paste a chat, an email thread or your notes.", DropCopy.lead(state.inHand?.name))
                state.notice?.let { Quiet(it) }
                if (state.home == null && state.projects.isNotEmpty()) RoomLink("Which project is it for? Tap to choose", { choosing = true }, Modifier.testTag("room_choose_project"))
                else if (state.home != null && actions.project != null) RoomLink("For ${state.home.name} · Change", { choosing = true }, Modifier.testTag("room_choose_project"))
                RoomField(state.text, actions.text, "Paste it here. It is kept word for word.", Modifier.testTag("room_paste_field"), minLines = 7)
                Cta(Modifier.padding(top = 10.dp)) {
                    RoomButton("Read it", actions.read, Modifier.testTag("room_read"), enabled = state.text.isNotBlank())
                    RoomButton("Paste from clipboard", actions.paste, kind = Button.QUIET)
                }
                Quiet(if (state.projects.isEmpty()) "Pieces will go to your Work inbox." else "Pieces can go to ${RoomRules.count(state.projects.size, "project")}. Confidential projects stay on your phone.")
                Section("Or") {
                    Tiles(
                        listOf(
                            Tile("record", "Record a meeting", "Heard and written down", Icons.Outlined.Mic),
                            Tile("say", "Say it", "A short voice note", Icons.Outlined.GraphicEq),
                            Tile("write", "Write a note", "A blank page", Icons.Outlined.EditNote),
                            Tile("files", "Files and links", "PDF, photo, audio, a link", Icons.Outlined.AttachFile)
                        ),
                        { key -> when (key) { "record" -> actions.record(); "say" -> actions.say(); "write" -> actions.write(); else -> actions.files() } }
                    )
                }
            }
            DropStep.READING -> {
                Lead("Reading $words words", "Zuri is reading your paste in parts.", "Finding the notes, tasks and decisions in it. Nothing is filed until you say so.")
                LinearProgressIndicator(Modifier.fillMaxWidth().testTag("room_reading"), color = room.accent, trackColor = room.line)
            }
            DropStep.REVIEW -> {
                val chosen = state.pieces.count { it.id in state.selected }
                Lead(
                    listOfNotNull(state.inHand?.name, RoomRules.count(state.pieces.size, "change")).joinToString(" · "),
                    if (state.pieces.isEmpty()) "Nothing to file from that." else "This is what would change.",
                    if (state.pieces.isEmpty()) "Keep it as one note instead, or start over." else DropRows.countLine(state.pieces) + ". Untick anything that is wrong."
                )
                if (state.filedAtOnce > 0) RoomCard(Modifier.testTag("room_handled")) {
                    Text("Filed ${RoomRules.count(state.filedAtOnce, "new thing")}", style = inter(15, FontWeight.SemiBold), color = room.ink)
                    Text(DropItInViewModel.HANDLED, style = inter(13), color = room.soft)
                    RoomLink("Undo", actions.undo)
                }
                state.summary?.let { Text(it, style = inter(15), color = room.ink, modifier = Modifier.padding(vertical = 6.dp)) }
                state.question?.let { q ->
                    RoomCard(Modifier.padding(top = 8.dp), tone = CardTone.ALERT) {
                        Text("One thing Zuri was not sure about", style = inter(13, FontWeight.SemiBold), color = room.warn)
                        Text(q, style = inter(15), color = room.ink)
                    }
                }
                state.notice?.let { Quiet(it) }
                state.freeLeft?.let { Quiet("Free plan: ${RoomRules.count(it, "paste")} left this month.") }
                if (state.pieces.isNotEmpty()) Spacer(Modifier.height(8.dp))
                if (state.pieces.isNotEmpty()) RowList(state.pieces) { change ->
                    val projectId = DropRows.projectOf(change)
                    val where = if (DropRows.isUpdate(change)) null else projectId?.let { names[it] } ?: "No project"
                    LineRow(
                        DropRows.titleOf(change),
                        listOfNotNull(DropRows.kindLabel(change).lowercase().replaceFirstChar { it.uppercase() }, where).joinToString(" · "),
                        onClick = if (where != null) ({ moving = change }) else null,
                        modifier = Modifier.testTag("room_piece"),
                        trailing = { RoomSwitch(change.id in state.selected, { actions.toggle(change.id) }, "Include ${DropRows.titleOf(change)}") }
                    )
                }
                if (state.dropped.isNotEmpty()) Quiet("${RoomRules.count(state.dropped.size, "piece")} left out. ${state.dropped.first().reason}")
                Cta(Modifier.padding(top = 14.dp)) {
                    RoomButton("File ${RoomRules.count(chosen, "change")}", actions.file, Modifier.testTag("room_file"), enabled = chosen > 0)
                    RoomButton("Keep as one note", actions.oneNote, kind = Button.QUIET)
                    RoomButton("Cancel", actions.startOver, kind = Button.TEXT)
                }
            }
            DropStep.DONE -> {
                Lead(
                    "Filed", "${RoomRules.count(state.filed, "change")} filed.",
                    listOfNotNull(
                        state.pagesUpdated.takeIf { it > 0 }?.let { "${RoomRules.count(it, "page")} brought up to date." },
                        state.skipped.firstOrNull()?.let { "${RoomRules.count(state.skipped.size, "piece")} skipped: ${it.reason}" }
                    ).joinToString(" ").ifBlank { null },
                    Tone.OK
                )
                Cta {
                    RoomButton("Done", actions.back)
                    RoomButton("Undo", actions.undo, Modifier.testTag("room_undo"), kind = Button.QUIET)
                    RoomButton("Add something else", actions.startOver, kind = Button.TEXT)
                }
            }
            DropStep.UNDONE -> {
                Lead("Undone", "Everything Zuri made from that paste is taken back.", "The paste itself is still kept, as a note.")
                Cta { RoomButton("Done", actions.back); RoomButton("Start again", actions.startOver, kind = Button.QUIET) }
            }
        }
    }
    if (choosing) RoomSheet("Which project?", { choosing = false }) {
        RowList(state.projects.map { it.id as String? to it.name } + (null to "Let Zuri work it out")) { (id, name) -> LineRow(name, onClick = { choosing = false; actions.project?.invoke(id) }) }
    }
    moving?.let { change ->
        RoomSheet("Where does it go?", { moving = null }) {
            val choices = state.projects.map { it.id to it.name } + if (change !is Change.CreateItem) listOf<Pair<String?, String>>(null to "No project") else emptyList()
            RowList(choices) { (id, name) -> LineRow(name, onClick = { moving = null; actions.move(change.id, id) }) }
        }
    }
}

// ------------------------------------------------------------------ inbox

data class InboxRow(
    val id: String, val title: String, val sub: String, /** Zuri's guess, as a button: "File to Atlas". */ val guess: String? = null,
    /** What search looks in. */ val words: String = "$title $sub"
)

class InboxRoomActions(
    val back: () -> Unit = {},
    val file: (String) -> Unit = {},
    val elsewhere: (String) -> Unit = {},
    /** Files one thing in the project it was dropped on. */
    val fileIn: (String, String) -> Unit = { _, _ -> },
    val dismiss: (String) -> Unit = {},
    val open: (String) -> Unit = {},
    val fileAll: () -> Unit = {},
    val add: () -> Unit = {},
    val full: () -> Unit = {},
    val openNote: (String) -> Unit = {},
    val fileNote: (String) -> Unit = {},
    val voice: () -> Unit = {},
    val pickFile: () -> Unit = {},
    /** Takes a filed or dismissed thing back into the inbox. */
    val bringBack: (String) -> Unit = {}
)

@Composable
internal fun InboxPage(rows: List<InboxRow>, actions: InboxRoomActions, nav: RoomNav, loose: List<InboxRow> = emptyList(), filed: List<InboxRow> = emptyList(), boxes: List<Triple<String, String, Int>> = emptyList()) {
    var query by rememberSaveable { mutableStateOf("") }
    val all = rows
    fun List<InboxRow>.found() = if (query.isBlank()) this else filter { r -> query.trim() in r.words || r.words.contains(query.trim(), true) }
    val scene = remember(rows, boxes) { InboxWorld(rows.size, rows.take(3).map { ParcelItem(it.id, worldColour(it.id)) }, boxes) }
    val guessed = rows.count { it.guess != null }
    RoomPage(
        "Inbox", "room_inbox", scene, null, nav, actions.back, windowShare = .34f,
        onSceneTap = { id ->
            val row = rows.firstOrNull { id.endsWith(":${it.id}") }
            if (row != null) boxes.firstOrNull { id == "drop:${it.first}:${row.id}" }?.let { actions.fileIn(row.id, it.first) } ?: actions.open(row.id)
        }
    ) {
        Lead(
            "${rows.size} to sort",
            if (rows.isEmpty()) "Nothing to sort." else "Zuri has a guess for each.",
            if (rows.isEmpty()) "Things you share into MeetingMind wait here." else "Nothing files itself."
        )
        Cta {
            if (guessed > 1) RoomButton("File all $guessed", actions.fileAll, Modifier.testTag("room_file_all"))
            RoomButton(if (rows.isEmpty()) "Add something" else "Add", actions.add, kind = if (guessed > 1) Button.QUIET else Button.PRIMARY)
        }
        Cta {
            RoomButton("Say it", actions.voice, Modifier.testTag("room_inbox_voice"), kind = Button.QUIET, icon = androidx.compose.material.icons.Icons.Outlined.Mic)
            RoomButton("A file", actions.pickFile, kind = Button.QUIET)
        }
        if (all.size + loose.size + filed.size > 5) RoomField(query, { query = it }, "Search the inbox", Modifier.padding(top = 8.dp).testTag("room_inbox_search"))
        if (query.isNotBlank() && (all.found() + loose.found() + filed.found()).isEmpty()) Quiet("Nothing here matches that.")
        rows.found().forEach { r ->
            RoomCard(Modifier.padding(top = 10.dp).testTag("room_inbox_item"), padding = 14.dp) {
                LineRow(r.title, r.sub, onClick = { actions.open(r.id) })
                Cta {
                    r.guess?.let { RoomButton(it, { actions.file(r.id) }) }
                    RoomButton(if (r.guess != null) "Elsewhere" else "File to…", { actions.elsewhere(r.id) }, kind = Button.QUIET)
                    RoomButton("Dismiss", { actions.dismiss(r.id) }, kind = Button.TEXT)
                }
            }
        }
        if (loose.found().isNotEmpty()) Section("Notes with no project") {
            RowList(loose.found()) { r -> LineRow(r.title, r.sub, Modifier.testTag("room_loose_note"), onClick = { actions.openNote(r.id) }, trailing = { RoomLink("File", { actions.fileNote(r.id) }) }) }
        }
        if (filed.found().isNotEmpty()) Section("Filed") {
            RowList(filed.found().take(if (query.isBlank()) 6 else 30)) { r -> LineRow(r.title, r.sub, Modifier.testTag("room_filed"), onClick = { actions.open(r.id) }, trailing = { RoomLink("Take back", { actions.bringBack(r.id) }) }) }
        }
    }
}

// ------------------------------------------------------------------ people

data class PersonLine(val person: WorkPerson, val youOwe: Int, val owesYou: Int)

@Composable
internal fun PeoplePage(
    people: List<PersonLine>, organisations: List<WorkPerson>, open: (String) -> Unit, add: (String) -> Unit, back: () -> Unit, nav: RoomNav,
    /** Something is open with them and nobody has met: id, name and how long. */
    quiet: List<Triple<String, String, String>> = emptyList(),
    addOrganisation: (String) -> Unit = {},
    /** Two entries that look like one person. */
    twins: List<Pair<WorkPerson, WorkPerson>> = emptyList(),
    same: (WorkPerson, WorkPerson) -> Unit = { _, _ -> },
    different: (WorkPerson, WorkPerson) -> Unit = { _, _ -> }
) {
    var addingOrg by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf<Pair<WorkPerson, WorkPerson>?>(null) }
    joining?.let { (a, b) ->
        RoomTheme {
            RoomSheet("Join ${a.name} and ${b.name}?", { joining = null }) {
                Quiet("Everything about ${a.name} moves to ${b.name}. This can't be undone.")
                Cta(Modifier.padding(top = 10.dp)) {
                    RoomButton("Join them", { joining = null; same(a, b) }, Modifier.testTag("room_join_people"))
                    RoomButton("Cancel", { joining = null }, kind = Button.QUIET)
                }
            }
        }
    }
    var adding by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val scene = remember(people) { PeopleWorld(people.take(4).map { personSpot(it.person.id, it.person.name, it.youOwe + it.owesYou) }) }
    RoomPage("People", "room_people", scene, null, nav, back, onSceneTap = { if (it.startsWith("person:")) open(it.substringAfter(':')) }) {
        Lead(RoomRules.count(people.size, "person", "people"), "Who you work with.", "What you owe them, and what they owe you.")
        Cta { RoomButton("Add a person", { adding = true }, Modifier.testTag("room_add_person")) }
        if (twins.isNotEmpty()) Section("Same person?") {
            twins.take(3).forEach { (a, b) ->
                RoomCard(Modifier.padding(bottom = 8.dp).testTag("room_twins")) {
                    Text("${a.name} and ${b.name}", style = inter(15), color = room.ink)
                    Row {
                        RoomLink("Yes, join them", { joining = a to b }, Modifier.testTag("room_same_person"))
                        RoomLink("No", { different(a, b) }, Modifier.testTag("room_different_people"))
                    }
                }
            }
        }
        if (quiet.isNotEmpty()) Section("Gone quiet") {
            RowList(quiet) { (id, who, why) -> LineRow(who, why, Modifier.testTag("room_quiet_person"), onClick = { open(id) }) }
        }
        if (people.isEmpty()) Quiet("People appear as you record and write about them.")
        else Section("People") {
            RowList(people) { p ->
                LineRow(
                    p.person.name,
                    listOfNotNull(
                        p.person.role?.ifBlank { null },
                        p.youOwe.takeIf { it > 0 }?.let { "you owe $it" },
                        p.owesYou.takeIf { it > 0 }?.let { "owes you $it" }
                    ).joinToString(" · ").ifBlank { null },
                    face = p.person.name to faceColour(p.person.id),
                    onClick = { open(p.person.id) }, modifier = Modifier.testTag("room_person_row")
                )
            }
        }
        Section("Organisations and clients", action = "Add", onAction = { addingOrg = true }) {
            if (organisations.isEmpty()) Quiet("Add a client or a company to see its people, projects and history in one place.")
            else RowList(organisations) { o -> LineRow(o.name, face = o.name to faceColour(o.id), onClick = { open(o.id) }) }
        }
    }
    if (addingOrg) RoomSheet("Add an organisation", { addingOrg = false }) {
        RoomField(name, { name = it }, "Name")
        Cta(Modifier.padding(top = 10.dp)) { RoomButton("Add", { addOrganisation(name.trim()); name = ""; addingOrg = false }, enabled = name.isNotBlank()) }
    }
    if (adding) RoomSheet("Add a person", { adding = false }) {
        RoomField(name, { name = it }, "Name")
        Cta(Modifier.padding(top = 10.dp)) { RoomButton("Add", { add(name.trim()); name = ""; adding = false }, enabled = name.isNotBlank()) }
    }
}

data class PersonState(
    val now: Long = 0,
    val person: WorkPerson? = null,
    val youOwe: List<WorkTask> = emptyList(),
    val owesYou: List<WorkTask> = emptyList(),
    /** Conversations with them: note id, title and when. */
    val notes: List<Triple<String, String, String>> = emptyList(),
    val meeting: RoomMeeting? = null,
    val more: PersonMore = PersonMore()
)

class PersonActions(
    val more: PersonMoreActions = PersonMoreActions(),
    val back: () -> Unit = {},
    val tick: (WorkTask) -> Unit = {},
    val openTask: (WorkTask) -> Unit = {},
    val nudge: (WorkTask) -> Unit = {},
    val prepare: () -> Unit = {},
    val book: () -> Unit = {},
    val ask: () -> Unit = {},
    val addTask: () -> Unit = {},
    val openNote: (String) -> Unit = {},
    val everything: () -> Unit = {}
)

@Composable
internal fun PersonPage(state: PersonState, actions: PersonActions, nav: RoomNav) {
    val p = state.person
    if (p == null) {
        RoomPage("Person", "room_person", nav = nav, onBack = actions.back) { Quiet("Opening…") }
        return
    }
    val mine = state.youOwe.filter { !it.done }
    val theirs = state.owesYou.filter { !it.done }
    val scene = remember(p.id, mine.size, theirs.size) {
        PersonWorld(personSpot(p.id, p.name, mine.size + theirs.size), mine.map { worldColour(it.id) }, theirs.map { worldColour(it.id) })
    }
    val first = p.name.substringBefore(' ')
    RoomPage(p.name, "room_person", scene, null, nav, actions.back, askLabel = "Ask about $first") {
        Lead(
            listOfNotNull(p.name, p.role?.ifBlank { null }).joinToString(" · "),
            "You owe $first ${if (mine.isEmpty()) "nothing" else mine.size}. $first owes you ${if (theirs.isEmpty()) "nothing" else theirs.size}."
        )
        Cta {
            if (state.meeting != null) RoomButton("Prepare for ${RoomRules.timeWords(state.meeting.begin, state.now)}", actions.prepare)
            else RoomButton("Book a meeting", actions.book)
            RoomButton("Ask", actions.ask, kind = Button.QUIET)
        }
        Section("You owe $first", action = "Add", onAction = actions.addTask) {
            if (mine.isEmpty()) Quiet("Nothing on you.")
            else RowList(mine) { t -> LineRow(t.title, RoomRules.dueWords(t.dueAt, state.now), late = RoomRules.isLate(t, state.now), onTick = { actions.tick(t) }, onClick = { actions.openTask(t) }) }
        }
        if (theirs.isNotEmpty()) Section("$first owes you") {
            RowList(theirs) { t ->
                LineRow(t.title, RoomRules.dueWords(t.dueAt, state.now), late = RoomRules.isLate(t, state.now), onTick = { actions.tick(t) }, onClick = { actions.openTask(t) }, trailing = { RoomLink("Nudge", { actions.nudge(t) }) })
            }
        }
        Section("Conversations") {
            if (state.notes.isEmpty()) Quiet("Nothing written with them yet.")
            else RowList(state.notes) { (id, title, whenWords) -> LineRow(title, whenWords, onClick = { actions.openNote(id) }) }
        }
        PersonDetails(p, state.more, state.now, actions.more)
    }
}

// ------------------------------------------------------------------ decisions

data class DecisionLine(val id: String, val text: String, val source: String, val quote: String? = null)

@Composable
internal fun DecisionsPage(
    proposed: List<DecisionLine>,
    inForce: List<DecisionLine>,
    replaced: List<DecisionLine>,
    confirm: (String) -> Unit,
    notDecided: (String) -> Unit,
    open: (String) -> Unit,
    why: (String) -> Unit,
    everything: () -> Unit,
    back: () -> Unit,
    nav: RoomNav
) {
    val waiting = proposed
    val scene = remember(inForce.size, waiting.size) { DecisionsWorld(List(inForce.size.coerceAtMost(6)) { true } + List(waiting.size.coerceAtMost(4)) { false }) }
    RoomPage("Decisions", "room_decisions", scene, null, nav, back, windowShare = .3f) {
        Lead(
            if (waiting.isEmpty()) "Decisions" else "${waiting.size} to confirm",
            if (waiting.isEmpty()) "Everything here is confirmed." else "Were these really decided?"
        )
        waiting.forEach { d ->
            RoomCard(Modifier.padding(bottom = 10.dp).testTag("room_to_confirm")) {
                if (d.quote != null) Quote(d.quote, d.source, { open(d.id) }) else {
                    Text(d.text, style = outfit(17), color = room.ink)
                    RoomLink(d.source.ifBlank { "Where it was said" }, { open(d.id) })
                }
                if (d.quote != null) Text(d.text, style = outfit(17), color = room.ink, modifier = Modifier.padding(top = 8.dp))
                Cta(Modifier.padding(top = 8.dp)) {
                    RoomButton("Confirm", { confirm(d.id) }, Modifier.testTag("room_confirm"))
                    RoomButton("Not decided", { notDecided(d.id) }, Modifier.testTag("room_not_decided"), kind = Button.QUIET)
                }
            }
        }
        Section("In force") {
            if (inForce.isEmpty()) Quiet("Nothing confirmed yet.")
            else RowList(inForce) { d -> LineRow(d.text, d.source, Modifier.testTag("room_decision"), onClick = { why(d.id) }, trailing = { RoomLink("Why", { why(d.id) }) }) }
        }
        if (replaced.isNotEmpty()) Section("Replaced") { RowList(replaced) { d -> LineRow(d.text, d.source, done = true, onClick = { why(d.id) }) } }
        Cta(Modifier.padding(top = 16.dp)) { RoomButton("Open questions", everything, kind = Button.TEXT) }
    }
}

// ------------------------------------------------------------------ ask

data class AskRoomState(
    val scope: String = "My work",
    val turns: List<AssistantMessage> = emptyList(),
    /** What Zuri is doing right now, or null when it is not working. */
    val working: String? = null,
    /** Changes being applied or undone this moment. */
    val busy: Set<String> = emptySet(),
    /** Listening and speaking. */
    val voice: Boolean = false,
    val heard: String = "",
    /** Why Zuri can't answer, when it can't. */
    val off: String? = null,
    val suggestions: List<Pair<String, String>> = emptyList()
)

class AskActions(
    val ask: (String) -> Unit = {},
    val stop: () -> Unit = {},
    val retry: () -> Unit = {},
    val clear: () -> Unit = {},
    val confirm: (AssistantAction) -> Unit = {},
    val keep: (AssistantAction) -> Unit = {},
    val undo: (AssistantAction) -> Unit = {},
    val source: (AskSource) -> Unit = {},
    val note: (String) -> Unit = {},
    val voice: () -> Unit = {},
    val back: () -> Unit = {},
    /** Hands a draft to the app that sends it. */
    val send: (com.craftflowtechnologies.meetingmind.ai.assistant.MessageDraft) -> Unit = {},
    val copy: (String) -> Unit = {}
)

/** Zuri, on every Work page: it answers, keeps the conversation, and makes changes the person can take back. */
@Composable
internal fun AskPage(state: AskRoomState, actions: AskActions, nav: RoomNav) {
    var q by rememberSaveable { mutableStateOf("") }
    val scene = remember(state.working != null) { AskWorld(state.working != null) }
    fun send(text: String) { val t = text.trim(); if (t.isNotEmpty()) { q = ""; actions.ask(t) } }
    RoomPage("Zuri", "room_ask_page", scene, RoomTab.ZURI, nav, actions.back, windowShare = .3f, askLabel = "Ask ${state.scope}") {
        if (state.turns.isEmpty()) Lead("Zuri · ${state.scope}", "What do you need?", "Ask, or say what to change. Answers show where they came from, and changes can be undone.")
        else Lead("Zuri · ${state.scope}", state.turns.last { it.fromUser || it === state.turns.first() }.text)
        state.off?.let { RoomCard(Modifier.padding(top = 10.dp).testTag("room_ai_off"), tone = CardTone.ALERT) { Text(it, style = inter(14), color = room.ink) } }
        // The latest answer sits under its question; what came before is below, newest first.
        val asked = state.turns.indexOfLast { it.fromUser }
        if (asked >= 0) state.turns.drop(asked + 1).forEach { Answer(it, state.busy, actions) }
        if (state.working != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Quiet("${state.working}…", Modifier.weight(1f).testTag("room_ask_working"))
            RoomLink("Stop", actions.stop)
        }
        RoomField(q, { q = it }, if (state.turns.isEmpty()) "Ask or tell Zuri" else "Ask something else", Modifier.padding(top = 14.dp).testTag("room_ask_field"), maxLines = 5)
        Cta(Modifier.padding(top = 10.dp)) {
            RoomButton("Send", { send(q) }, Modifier.testTag("room_ask_go"), enabled = q.isNotBlank() && state.working == null)
            RoomButton(if (state.voice) "Stop talking" else "Talk", actions.voice, Modifier.testTag("room_ask_voice"), kind = Button.QUIET)
        }
        if (state.voice) Quiet(state.heard.ifBlank { "Listening…" })
        if (state.turns.isEmpty() && state.suggestions.isNotEmpty()) Section("Try") {
            // A suggestion that needs the person's own words goes in the box; the rest are asked at once.
            RowList(state.suggestions) { (label, prompt) -> LineRow(label, onClick = { if (label.endsWith("…")) q = prompt else send(prompt) }) }
        }
        val earlier = state.turns.take(asked.coerceAtLeast(0))
        if (earlier.isNotEmpty()) Section("Earlier", action = "Clear", onAction = actions.clear) {
            earlier.indices.filter { earlier[it].fromUser }.asReversed().forEach { i ->
                Text(earlier[i].text, style = outfit(15), color = room.ink, modifier = Modifier.padding(top = 10.dp))
                earlier.drop(i + 1).takeWhile { !it.fromUser }.forEach { Answer(it, state.busy, actions) }
            }
        }
    }
}

@Composable
private fun Answer(m: AssistantMessage, busy: Set<String>, actions: AskActions) {
    if (m.text.isNotBlank()) RoomCard(Modifier.padding(top = 10.dp).testTag("room_answer"), tone = if (m.error) CardTone.ALERT else CardTone.PLAIN) {
        Text(com.craftflowtechnologies.meetingmind.feature.assistant.markdown(m.text), style = inter(16), color = room.ink)
        m.notice?.let { Text(it, style = inter(13), color = room.soft, modifier = Modifier.padding(top = 8.dp)) }
        if (m.error && m.retryable) RoomLink("Try again", actions.retry)
        if (!m.error && !m.streaming) com.craftflowtechnologies.meetingmind.core.aireport.ReportAiAction(
            source = {
                com.craftflowtechnologies.meetingmind.core.aireport.AiReportSource(
                    com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.ASSISTANT, m.text, modelId = m.provider
                )
            },
            onHide = {}
        )
    }
    m.actions.forEach { a ->
        a.draft?.let { d ->
            RoomCard(Modifier.padding(top = 8.dp).testTag("room_draft"), padding = 14.dp) {
                Text(a.label, style = inter(12, FontWeight.SemiBold), color = room.soft)
                if (d.subject.isNotBlank()) Text(d.subject, style = outfit(15), color = room.ink, modifier = Modifier.padding(top = 4.dp))
                Text(d.body, style = inter(15), color = room.ink, modifier = Modifier.padding(top = 6.dp))
                Cta(Modifier.padding(top = 8.dp)) {
                    RoomButton("Send…", { actions.send(d) }, Modifier.testTag("room_draft_send"))
                    RoomButton("Copy", { actions.copy(d.body) }, kind = Button.QUIET)
                }
                Text("Nothing has been sent.", style = inter(13), color = room.soft)
            }
            return@forEach
        }
        RoomCard(Modifier.padding(top = 8.dp).testTag("room_action"), padding = 12.dp) {
            val state = when (a.state) {
                AssistantAction.State.PENDING -> "Waiting for your yes"
                AssistantAction.State.APPLIED -> "Done"
                AssistantAction.State.UNDONE -> "Undone"
                AssistantAction.State.DISCARDED -> "Left as it was"
            }
            Text(state, style = inter(12, FontWeight.SemiBold), color = if (a.state == AssistantAction.State.APPLIED) room.ok else room.soft)
            Text(a.label, style = outfit(15), color = room.ink)
            if (a.state == AssistantAction.State.PENDING) a.preview?.let { Text(it, style = inter(14), color = room.soft, modifier = Modifier.padding(top = 4.dp)) }
            when (a.state) {
                AssistantAction.State.PENDING -> Cta(Modifier.padding(top = 6.dp)) {
                    RoomButton("Yes, do it", { actions.confirm(a) }, Modifier.testTag("room_action_yes"), enabled = a.id !in busy)
                    RoomButton("No", { actions.keep(a) }, Modifier.testTag("room_action_no"), kind = Button.QUIET, enabled = a.id !in busy)
                }
                AssistantAction.State.APPLIED -> Row {
                    RoomLink("Undo", { if (a.id !in busy) actions.undo(a) }, Modifier.testTag("room_action_undo"))
                    a.openNoteId?.let { id -> RoomLink("Open the note", { actions.note(id) }) }
                }
                else -> Unit
            }
        }
    }
    if (m.sources.isNotEmpty()) Section("Where this came from") {
        RowList(m.sources) { s -> LineRow(s.title.ifBlank { "Untitled" }, s.kind.label, Modifier.testTag("room_source_row"), onClick = { actions.source(s) }) }
    }
}

// ------------------------------------------------------------------ open questions

/** An open question as the pages show it. */
data class QuestionLine(val id: String, val text: String, val sub: String)

@Composable
internal fun QuestionsPage(
    open: List<QuestionLine>, answered: List<QuestionLine>, act: (QuestionLine) -> Unit, source: (String) -> Unit, everything: () -> Unit, back: () -> Unit, nav: RoomNav
) {
    RoomPage("Questions", "room_questions", null, null, nav, back) {
        Lead(
            RoomRules.count(open.size, "open question"),
            if (open.isEmpty()) "Nothing is waiting for an answer." else "These still need an answer.",
            "Across all your projects. Tap one to answer it, give it to someone, or let it go."
        )
        if (open.isNotEmpty()) Section("Open") { RowList(open) { q -> LineRow(q.text, q.sub, Modifier.testTag("room_question"), onClick = { act(q) }) } }
        if (answered.isNotEmpty()) Section("Answered") { RowList(answered) { q -> LineRow(q.text, q.sub, done = true, onClick = { source(q.id) }) } }
        Cta(Modifier.padding(top = 16.dp)) { RoomButton("Risks and requirements", everything, Modifier.testTag("room_open_risks"), kind = Button.TEXT) }
    }
}

/** What can be done with one open question. The same sheet on a project's page and on the Questions page. */
@Composable
internal fun QuestionSheet(text: String, people: List<String>, answer: (String) -> Unit, give: (String) -> Unit, drop: () -> Unit, source: () -> Unit, onDismiss: () -> Unit) {
    var words by rememberSaveable { mutableStateOf("") }
    var giving by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    RoomTheme {
        RoomSheet(if (giving) "Who should answer?" else "Answer it", onDismiss) {
            Text(text, style = outfit(17), color = room.ink, modifier = Modifier.padding(bottom = 10.dp))
            if (giving) {
                RoomField(name, { name = it }, "Their name", Modifier.testTag("room_question_name"))
                RowList(people.filter { name.isBlank() || it.contains(name.trim(), true) }.take(6)) { p -> LineRow(p, onClick = { give(p) }) }
                Cta(Modifier.padding(top = 10.dp)) { RoomButton("Give it to them", { give(name.trim()) }, enabled = name.isNotBlank()) }
            } else {
                RoomField(words, { words = it }, "The answer", Modifier.testTag("room_question_answer"), maxLines = 4)
                Cta(Modifier.padding(top = 10.dp)) {
                    RoomButton("Save the answer", { answer(words.trim()) }, Modifier.testTag("room_question_save"), enabled = words.isNotBlank())
                    RoomButton("Someone else should", { giving = true }, Modifier.testTag("room_question_give"), kind = Button.QUIET)
                }
                Row {
                    RoomLink("It doesn't matter any more", drop, Modifier.testTag("room_question_drop"))
                    RoomLink("Where it came from", source)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ what Zuri did, everywhere

@Composable
internal fun DidPage(deeds: List<ZuriDeed>, projects: Map<String, String>, now: Long, loading: Boolean, undo: (ZuriDeed) -> Unit, open: (ZuriDeed) -> Unit, back: () -> Unit, nav: RoomNav) {
    RoomPage("What Zuri did", "room_did", null, null, nav, back) {
        val standing = deeds.count { !it.undone }
        Lead(
            "Last two weeks", if (loading) "Looking…" else if (standing == 0) "Nothing yet." else "Zuri did ${RoomRules.count(standing, "thing")}.",
            "Across all your projects. Anything here can be undone, even after the app was closed."
        )
        deeds.groupBy { RoomRules.format("EEEE d MMMM", it.at) }.forEach { (day, rows) ->
            Section(day) {
                RowList(rows) { d ->
                    LineRow(
                        d.what, listOfNotNull(d.projectId?.let { projects[it] }, d.source, if (d.undone) "Undone" else null).joinToString(" · ").ifBlank { null },
                        Modifier.testTag("room_deed"), done = d.undone, onClick = { open(d) },
                        trailing = { if (d.canUndo) RoomLink("Undo", { undo(d) }, Modifier.testTag("room_did_undo")) }
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ risks and requirements

data class RiskLine(val projectId: String, val project: String, val text: String, val requirement: Boolean, val done: Boolean)

/** What could go wrong and what has to be true, across every project that is not locked. */
@Composable
internal fun RisksPage(rows: List<RiskLine>, open: (String) -> Unit, back: () -> Unit, nav: RoomNav) {
    RoomPage("Risks and requirements", "room_risks", null, null, nav, back) {
        val risks = rows.filter { !it.requirement && !it.done }
        val needs = rows.filter { it.requirement && !it.done }
        Lead(RoomRules.count(risks.size, "open risk"), if (rows.isEmpty()) "Nothing is written down." else "What could go wrong, and what it must do.", "Tap one to open its project.")
        listOf("Risks" to risks, "Requirements" to needs, "Dealt with" to rows.filter { it.done }.take(20)).filter { it.second.isNotEmpty() }.forEach { (title, list) ->
            Section(title) { RowList(list) { r -> LineRow(r.text, r.project, Modifier.testTag("room_risk"), done = r.done, onClick = { open(r.projectId) }) } }
        }
    }
}
