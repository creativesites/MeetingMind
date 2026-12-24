package com.craftflowtechnologies.meetingmind.feature.work.room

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
    val undo: () -> Unit = {}
)

@Composable
internal fun AddPage(state: DropItInState, actions: AddActions, nav: RoomNav) {
    val scene = remember(state.step, state.selected.size) { AddWorld(state.step == DropStep.READING, state.selected.size) }
    var moving by remember { mutableStateOf<Change?>(null) }
    val names = state.projects.associate { it.id to it.name }
    val words = state.text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    RoomPage(if (state.inHand != null) "Hand it to Zuri" else "Add", "room_add", scene, RoomTab.ADD, nav, actions.back, windowShare = .3f) {
        when (state.step) {
            DropStep.IDLE -> {
                Lead("Anything long is fine", "Paste a chat, an email thread or your notes.", DropCopy.lead(state.inHand?.name))
                state.notice?.let { Quiet(it) }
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
                Lead("Undone", "Everything from that paste is removed.", "Your projects are as they were.")
                Cta { RoomButton("Done", actions.back); RoomButton("Start again", actions.startOver, kind = Button.QUIET) }
            }
        }
    }
    moving?.let { change ->
        RoomSheet("Where does it go?", { moving = null }) {
            val choices = state.projects.map { it.id to it.name } + if (change !is Change.CreateItem) listOf<Pair<String?, String>>(null to "No project") else emptyList()
            RowList(choices) { (id, name) -> LineRow(name, onClick = { moving = null; actions.move(change.id, id) }) }
        }
    }
}

// ------------------------------------------------------------------ inbox

data class InboxRow(val id: String, val title: String, val sub: String, /** Zuri's guess, as a button: "File to Atlas". */ val guess: String? = null)

class InboxRoomActions(
    val back: () -> Unit = {},
    val file: (String) -> Unit = {},
    val elsewhere: (String) -> Unit = {},
    val dismiss: (String) -> Unit = {},
    val open: (String) -> Unit = {},
    val fileAll: () -> Unit = {},
    val add: () -> Unit = {},
    val full: () -> Unit = {}
)

@Composable
internal fun InboxPage(rows: List<InboxRow>, actions: InboxRoomActions, nav: RoomNav) {
    val scene = remember(rows.size) { InboxWorld(rows.size) }
    val guessed = rows.count { it.guess != null }
    RoomPage("Inbox", "room_inbox", scene, null, nav, actions.back, windowShare = .3f) {
        Lead(
            "${rows.size} to sort",
            if (rows.isEmpty()) "Nothing to sort." else "Zuri has a guess for each.",
            if (rows.isEmpty()) "Things you share into MeetingMind wait here." else "Nothing files itself."
        )
        Cta {
            if (guessed > 1) RoomButton("File all $guessed", actions.fileAll, Modifier.testTag("room_file_all"))
            RoomButton(if (rows.isEmpty()) "Add something" else "Add", actions.add, kind = if (guessed > 1) Button.QUIET else Button.PRIMARY)
        }
        rows.forEach { r ->
            RoomCard(Modifier.padding(top = 10.dp).testTag("room_inbox_item"), padding = 14.dp) {
                LineRow(r.title, r.sub, onClick = { actions.open(r.id) })
                Cta {
                    r.guess?.let { RoomButton(it, { actions.file(r.id) }) }
                    RoomButton(if (r.guess != null) "Elsewhere" else "File to…", { actions.elsewhere(r.id) }, kind = Button.QUIET)
                    RoomButton("Dismiss", { actions.dismiss(r.id) }, kind = Button.TEXT)
                }
            }
        }
        Cta(Modifier.padding(top = 16.dp)) { RoomButton("Voice notes, filed items and search", actions.full, kind = Button.TEXT) }
    }
}

// ------------------------------------------------------------------ people

data class PersonLine(val person: WorkPerson, val youOwe: Int, val owesYou: Int)

@Composable
internal fun PeoplePage(people: List<PersonLine>, organisations: List<WorkPerson>, open: (String) -> Unit, add: (String) -> Unit, back: () -> Unit, nav: RoomNav) {
    var adding by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val scene = remember(people) { PeopleWorld(people.take(4).map { personSpot(it.person.id, it.person.name, it.youOwe + it.owesYou) }) }
    RoomPage("People", "room_people", scene, null, nav, back, onSceneTap = { if (it.startsWith("person:")) open(it.substringAfter(':')) }) {
        Lead(RoomRules.count(people.size, "person", "people"), "Who you work with.", "What you owe them, and what they owe you.")
        Cta { RoomButton("Add a person", { adding = true }, Modifier.testTag("room_add_person")) }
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
        if (organisations.isNotEmpty()) Section("Organisations") {
            RowList(organisations) { o -> LineRow(o.name, face = o.name to faceColour(o.id), onClick = { open(o.id) }) }
        }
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
    val meeting: RoomMeeting? = null
)

class PersonActions(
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
        Cta(Modifier.padding(top = 16.dp)) { RoomButton("Contact details, history and more", actions.everything, kind = Button.TEXT) }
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
    open: (String) -> Unit,
    replace: (String) -> Unit,
    everything: () -> Unit,
    back: () -> Unit,
    nav: RoomNav
) {
    // "Not decided" keeps it out of the list for this visit and changes nothing about it.
    var set by remember { mutableStateOf(emptySet<String>()) }
    val waiting = proposed.filter { it.id !in set }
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
                    RoomButton("Not decided", { set = set + d.id }, kind = Button.QUIET)
                }
            }
        }
        Section("In force") {
            if (inForce.isEmpty()) Quiet("Nothing confirmed yet.")
            else RowList(inForce) { d -> LineRow(d.text, d.source, onClick = { open(d.id) }, trailing = { RoomLink("Replace", { replace(d.id) }) }) }
        }
        if (replaced.isNotEmpty()) Section("Replaced") { RowList(replaced) { d -> LineRow(d.text, d.source, done = true, onClick = { open(d.id) }) } }
        Cta(Modifier.padding(top = 16.dp)) { RoomButton("Questions, risks and requirements", everything, kind = Button.TEXT) }
    }
}

// ------------------------------------------------------------------ ask

data class AskRoomState(
    val scope: String = "My work",
    val question: String = "",
    val answer: String = "",
    val thinking: Boolean = false,
    val answered: Boolean = false,
    /** Label and target of each source the answer stands on. */
    val sources: List<String> = emptyList()
)

@Composable
internal fun AskPage(state: AskRoomState, ask: (String) -> Unit, open: (Int) -> Unit, back: () -> Unit, nav: RoomNav) {
    var q by rememberSaveable { mutableStateOf("") }
    val scene = remember(state.thinking) { AskWorld(state.thinking) }
    RoomPage("Ask", "room_ask_page", scene, null, nav, back, windowShare = .3f, askLabel = "Ask ${state.scope}") {
        if (state.question.isBlank()) Lead("Ask Zuri", "What do you want to know?", "Answers come only from your own work, with the moment they came from.")
        else Lead(if (state.scope == "My work") "Only from your recordings and notes" else "Only from ${state.scope}", state.question)
        RoomField(q, { q = it }, "Ask about your work", Modifier.testTag("room_ask_field"), maxLines = 3)
        Cta(Modifier.padding(top = 10.dp)) {
            RoomButton("Ask", { val text = q.trim(); if (text.isNotEmpty()) { q = ""; ask(text) } }, Modifier.testTag("room_ask_go"), enabled = q.isNotBlank() && !state.thinking)
        }
        if (state.thinking && state.answer.isBlank()) Quiet("Looking through your work…")
        if (state.answer.isNotBlank()) RoomCard(Modifier.padding(top = 14.dp).testTag("room_answer")) {
            Text(state.answer, style = inter(16), color = room.ink)
        }
        if (state.sources.isNotEmpty()) Section("Where this came from") {
            RowList(state.sources.mapIndexed { i, s -> i to s }) { (i, label) -> LineRow("${i + 1}. $label", onClick = { open(i) }) }
        }
        if (state.question.isBlank()) Section("Try") {
            RowList(listOf("What did we decide last week?", "What do I owe, and to whom?", "What is still not settled?")) { s -> LineRow(s, onClick = { ask(s) }) }
        }
    }
}
