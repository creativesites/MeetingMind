package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.PromiseWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.PromisesWorld
import com.craftflowtechnologies.meetingmind.ui.theme.WorkRoomColors
import androidx.compose.ui.graphics.toArgb

data class PromisesState(
    val now: Long = 0,
    val mine: List<WorkTask> = emptyList(),
    val theirs: List<WorkTask> = emptyList(),
    /** Task id to the name of the project it sits in. */
    val projects: Map<String, String> = emptyMap(),
    /** Promises nobody could place: id and words. */
    val unclear: List<Pair<String, String>> = emptyList()
)

class PromisesActions(
    val back: () -> Unit = {},
    val tick: (WorkTask) -> Unit = {},
    val open: (WorkTask) -> Unit = {},
    val nudge: (WorkTask) -> Unit = {},
    val newTask: () -> Unit = {},
    val board: () -> Unit = {},
    val settle: (String, Boolean?) -> Unit = { _, _ -> },
    val all: () -> Unit = {},
    /** Moves a card between To do and Doing. */
    val doing: (WorkTask, Boolean) -> Unit = { _, _ -> },
    /** Lists, sections, labels, steps and changing several at once. */
    val organise: () -> Unit = {},
    val plan: () -> Unit = {}
)

private fun parcels(tasks: List<WorkTask>, now: Long) = tasks.filter { !it.done }.sortedByDescending { RoomRules.isLate(it, now) }.map { parcelOf(it, now) }

@Composable
internal fun PromisesPage(state: PromisesState, actions: PromisesActions, nav: RoomNav) {
    var theirs by rememberSaveable { mutableStateOf(false) }
    val mineOpen = state.mine.count { !it.done }
    val theirsOpen = state.theirs.count { !it.done }
    val scene = remember(state.mine, state.theirs) { PromisesWorld(parcels(state.mine, state.now), parcels(state.theirs, state.now), mineOpen, theirsOpen) }
    val list = if (theirs) state.theirs else state.mine
    RoomPage(
        "Promises", "room_promises", scene, RoomTab.PROMISES, nav, actions.back,
        onSceneTap = { id -> (state.mine + state.theirs).firstOrNull { "promise:${it.id}" == id }?.let(actions.open) }
    ) {
        val late = state.mine.count { RoomRules.isLate(it, state.now) }
        Lead(
            "$mineOpen on you · $theirsOpen owed to you",
            when {
                late > 0 -> "$late of yours ${if (late == 1) "is" else "are"} late."
                mineOpen > 0 -> "Nothing of yours is late."
                else -> "You owe nobody anything."
            },
            "Parcels you owe wait on your side of the river.",
            if (late > 0) Tone.BAD else Tone.PLAIN
        )
        Cta {
            RoomButton("New task", actions.newTask, Modifier.testTag("room_new_task"))
            RoomButton("Board", actions.board, kind = Button.QUIET)
            RoomButton("Plan my day", actions.plan, Modifier.testTag("room_plan"), kind = Button.TEXT)
        }
        Chips(listOf(false to "You owe · $mineOpen", true to "Owed to you · $theirsOpen"), theirs, { theirs = it }, tag = "room_promise_side")
        if (list.isEmpty()) Quiet(if (theirs) "Nobody owes you anything that is written down." else "Nothing here yet.")
        RoomRules.promiseGroups(list, state.now).forEach { (group, rows) ->
            Section(group) {
                RowList(rows) { t ->
                    LineRow(
                        t.title,
                        listOfNotNull(if (theirs) t.ownerName ?: "Someone" else null, if (t.done) null else RoomRules.dueWords(t.dueAt, state.now), state.projects[t.id]).joinToString(" · ").ifBlank { null },
                        late = RoomRules.isLate(t, state.now), done = t.done,
                        onTick = { actions.tick(t) }, onClick = { actions.open(t) },
                        modifier = Modifier.testTag("room_promise"),
                        trailing = if (theirs && !t.done) ({ RoomLink("Nudge", { actions.nudge(t) }, Modifier.testTag("room_nudge")) }) else null
                    )
                }
            }
        }
        if (state.unclear.isNotEmpty()) Section("Whose is this?") {
            state.unclear.forEach { (id, text) ->
                RoomCard(Modifier.padding(bottom = 8.dp)) {
                    Text(text, style = inter(15), color = room.ink)
                    Row {
                        RoomLink("Mine", { actions.settle(id, true) })
                        RoomLink("Theirs", { actions.settle(id, false) })
                        RoomLink("Neither", { actions.settle(id, null) })
                    }
                }
            }
        }
        Cta(Modifier.padding(top = 18.dp)) {
            RoomButton("Every task, with filters", actions.all, kind = Button.TEXT)
            RoomButton("Lists, labels and several at once", actions.organise, Modifier.testTag("room_organise"), kind = Button.TEXT)
        }
    }
}

/** Three columns you swipe between: To do, soonest first, then what was started, then what is done. */
internal fun boardColumns(tasks: List<WorkTask>, now: Long): List<Pair<String, List<WorkTask>>> {
    val open = tasks.filter { !it.done }
    return listOf(
        "To do" to open.filter { !it.doing }.sortedWith(compareByDescending<WorkTask> { RoomRules.isLate(it, now) }.thenBy(nullsLast()) { it.dueAt }),
        "Doing" to open.filter { it.doing }.sortedByDescending { it.startedAt },
        "Done" to tasks.filter { it.done }.sortedByDescending { it.doneAt }.take(30)
    )
}

@Composable
internal fun BoardPage(state: PromisesState, actions: PromisesActions, nav: RoomNav, project: String? = null) {
    val columns = remember(state.mine, state.theirs) { boardColumns(state.mine + state.theirs, state.now) }
    RoomPage("Board", "room_board", tab = RoomTab.PROMISES, nav = nav, onBack = actions.back) {
        Lead(project ?: "Board", "What is moving.", "Swipe for the next column. Start a card to move it to Doing.")
        Cta(Modifier.padding(bottom = 10.dp)) { RoomButton("New task", actions.newTask, kind = Button.QUIET) }
        Row(Modifier.horizontalScroll(rememberScrollState()).testTag("room_columns"), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            columns.forEach { (title, rows) ->
                Column(Modifier.width(270.dp)) {
                    Text("$title · ${rows.size}", style = outfit(17), color = room.ink, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                    if (rows.isEmpty()) Quiet("Nothing here.")
                    rows.forEach { t ->
                        RoomCard(Modifier.padding(bottom = 8.dp), padding = 14.dp) {
                            Text(t.title, style = inter(15, FontWeight.Medium), color = room.ink)
                            Text(
                                listOfNotNull(if (t.waitingOn) t.ownerName ?: "Someone" else "You", RoomRules.dueWords(t.dueAt, state.now), state.projects[t.id]).joinToString(" · "),
                                style = inter(13), color = if (RoomRules.isLate(t, state.now)) room.bad else room.soft
                            )
                            Spacer(Modifier.height(6.dp))
                            Cta {
                                if (!t.done && !t.id.startsWith("item_")) RoomButton(if (t.doing) "Back to To do" else "Start", { actions.doing(t, !t.doing) }, Modifier.testTag("room_doing"), kind = if (t.doing) Button.TEXT else Button.QUIET)
                                RoomButton(if (t.done) "Not done" else "Done", { actions.tick(t) }, kind = Button.QUIET, icon = if (t.done) null else Icons.Outlined.Check)
                                RoomButton("Open", { actions.open(t) }, kind = Button.TEXT)
                            }
                        }
                    }
                }
            }
        }
    }
}

data class PromiseState(
    val now: Long = 0,
    val loading: Boolean = true,
    val task: WorkTask? = null,
    val person: String? = null,
    val personId: String? = null,
    val project: String? = null,
    val projectId: String? = null,
    val quote: String? = null,
    val source: String? = null
)

class PromiseActions(
    val back: () -> Unit = {},
    val tick: () -> Unit = {},
    val nudge: () -> Unit = {},
    val move: (Int) -> Unit = {},
    val doing: (Boolean) -> Unit = {},
    val play: (() -> Unit)? = null,
    val person: (String) -> Unit = {},
    val project: (String) -> Unit = {},
    val note: (() -> Unit)? = null,
    /** The full task page: any date and time, reminders, repeats, steps and notes. Null for a promise with no task. */
    val full: (() -> Unit)? = null
)

@Composable
internal fun PromisePage(state: PromiseState, actions: PromiseActions, nav: RoomNav) {
    val t = state.task
    if (t == null) {
        RoomPage("Promise", "room_promise_page", tab = RoomTab.PROMISES, nav = nav, onBack = actions.back) {
            Quiet(if (state.loading) "Opening…" else "This is not on your list any more.")
        }
        return
    }
    var moving by remember { mutableStateOf(false) }
    val late = RoomRules.isLate(t, state.now)
    val colour = WorkRoomColors.People[RoomRules.personColour(state.personId ?: t.id, WorkRoomColors.People.size)].toArgb() and 0xFFFFFF
    val scene = remember(t.id, t.done, late, state.person) { PromiseWorld(parcelOf(t, state.now), t.done, colour, state.person.orEmpty()) }
    val who = state.person ?: t.ownerName
    RoomPage("Promise", "room_promise_page", scene, RoomTab.PROMISES, nav, actions.back) {
        val kicker = when {
            t.done -> "Done"
            t.doing -> "Doing · ${RoomRules.dueWords(t.dueAt, state.now)}"
            t.waitingOn -> "${who ?: "Someone"} owes you · ${RoomRules.dueWords(t.dueAt, state.now)}"
            else -> "You owe" + (who?.let { " $it" } ?: "") + " · ${RoomRules.dueWords(t.dueAt, state.now)}"
        }
        Lead(kicker, t.title, tone = if (t.done) Tone.OK else if (late) Tone.BAD else Tone.PLAIN)
        Cta {
            RoomButton(if (t.done) "Not done after all" else "Done", actions.tick, Modifier.testTag("room_promise_done"), icon = if (t.done) null else Icons.Outlined.Check)
            if (!t.done) {
                if (t.waitingOn) RoomButton("Write a nudge", actions.nudge, kind = Button.QUIET)
                if (!t.waitingOn && actions.full != null) RoomButton(if (t.doing) "Back to To do" else "Start", { actions.doing(!t.doing) }, Modifier.testTag("room_promise_start"), kind = Button.QUIET)
                RoomButton("Move it", { moving = true }, Modifier.testTag("room_move"), kind = Button.QUIET)
            }
        }
        if (state.quote != null || state.source != null) Section("Where it was said") {
            RoomCard {
                if (state.quote != null) Quote(state.quote, state.source.orEmpty(), actions.play)
                else Text(state.source.orEmpty(), style = inter(14), color = room.soft)
                actions.note?.let { RoomLink("Open the note", it) }
            }
        }
        Section("Details") {
            RoomCard(padding = 4.dp) {
                LineRow("Due", RoomRules.dueWords(t.dueAt, state.now), Modifier.padding(horizontal = 8.dp), trailing = { if (!t.done) RoomLink("Change", { moving = true }) })
                if (who != null) LineRow(who, if (t.waitingOn) "Owes this" else "You owe them", Modifier.padding(horizontal = 8.dp), onClick = state.personId?.let { id -> { actions.person(id) } })
                if (state.project != null) LineRow(state.project, "Project", Modifier.padding(horizontal = 8.dp), onClick = state.projectId?.let { id -> { actions.project(id) } })
                actions.full?.let { LineRow("Reminder, repeat, steps and notes", "Open the full task", Modifier.padding(horizontal = 8.dp).testTag("room_full_task"), onClick = it) }
            }
        }
    }
    if (moving) RoomSheet("Move it to", { moving = false }) {
        RowList(listOf("Today" to 0, "Tomorrow" to 1, "In three days" to 3, "Next week" to 7, "In two weeks" to 14)) { (label, days) ->
            LineRow(label, RoomRules.format("EEE d MMM", state.now + days * 86_400_000L), onClick = { moving = false; actions.move(days) })
        }
        actions.full?.let { full -> LineRow("Another day or time", "Opens the task", Modifier.testTag("room_any_date"), onClick = { moving = false; full() }) }
    }
}
