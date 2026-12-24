package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.QuestionMark
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.EmptyWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.TownWorld

data class HomeState(
    val loading: Boolean = false,
    val now: Long = 0,
    val projects: List<RoomProject> = emptyList(),
    val needs: List<Need> = emptyList(),
    val next: RoomMeeting? = null,
    val meetings: Int = 0,
    val inbox: Int = 0,
    val people: Int = 0,
    val decisionsToConfirm: Int = 0,
    val late: Boolean = false,
    /** Finished in the last seven days, and how many days in a row something was finished. */
    val finished: Int = 0,
    val streak: Int = 0,
    /** What moved since the person last had Work open: project id, its name, and the first of it. */
    val since: List<Triple<String, String, String>> = emptyList()
)

class HomeActions(
    val project: (String) -> Unit = {},
    val projects: () -> Unit = {},
    val newProject: () -> Unit = {},
    val need: (Need) -> Unit = {},
    val prepare: (RoomMeeting) -> Unit = {},
    val record: () -> Unit = {},
    val meetings: () -> Unit = {},
    val tile: (String) -> Unit = {},
    val asList: () -> Unit = {},
    val write: () -> Unit = {},
    val add: () -> Unit = {},
    val settings: () -> Unit = {},
    val plan: () -> Unit = {},
    val newTask: () -> Unit = {},
    val done: (Need) -> Unit = {},
    val search: () -> Unit = {}
)

@Composable
internal fun HomePage(state: HomeState, actions: HomeActions, nav: RoomNav) {
    val empty = !state.loading && state.projects.isEmpty() && state.needs.isEmpty() && state.next == null
    var all by rememberSaveable { mutableStateOf(false) }
    val scene = remember(state.projects, state.next?.key, state.inbox, empty) {
        if (empty) EmptyWorld() else TownWorld(
            state.projects.map { houseOf(it) },
            next = state.next?.let { "${RoomRules.format("HH:mm", it.begin)} ${it.title}" },
            inbox = state.inbox
        )
    }
    RoomPage(
        title = "Work", tag = "room_home", scene = scene, tab = RoomTab.WORK, nav = nav, windowShare = .44f,
        onSceneTap = { id ->
            when {
                id.startsWith("project:") -> actions.project(id.substringAfter(':'))
                id == "next" -> state.next?.let(actions.prepare) ?: actions.meetings()
                id == "meetings" -> actions.meetings()
                id == "inbox" -> actions.tile("inbox")
                id == "add" -> actions.add()
            }
        },
        topCentre = if (empty) null else ({ ViewSwitch(actions.asList) }),
        topEnd = {
            RoundButton(Icons.Outlined.Search, "Search", actions.search, Modifier.testTag("room_search"))
            RoundButton(Icons.Outlined.Settings, "Work settings", actions.settings, Modifier.testTag("room_settings"))
            com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK, tint = room.ink)
        }
    ) {
        if (state.loading) {
            Quiet("Opening your work…")
            return@RoomPage
        }
        if (empty) {
            Lead("Your town", "It starts with one thing from your work.", "Paste something long, or record a meeting. A house appears when there is a project.")
            Cta {
                RoomButton("Paste something", actions.add)
                RoomButton("Record a meeting", actions.record, kind = Button.QUIET, icon = Icons.Outlined.Mic)
                RoomButton("Write a note", actions.write, kind = Button.TEXT)
                RoomButton("New project", actions.newProject, kind = Button.TEXT)
            }
            Section("Also here") { HomeTiles(state, actions) }
            return@RoomPage
        }

        state.next?.let { next ->
            RoomCard(Modifier.testTag("home_next"), tone = CardTone.HERO) {
                Text(RoomRules.nextWords(next, state.now).uppercase(), style = inter(12, FontWeight.SemiBold), color = room.accent)
                Text(next.title, style = outfit(19), color = room.ink, modifier = Modifier.padding(top = 4.dp))
                if (next.people.isNotEmpty()) Text(next.people.take(4).joinToString(", "), style = inter(13), color = room.soft)
                Spacer(Modifier.height(12.dp))
                Cta {
                    RoomButton("Prepare", { actions.prepare(next) })
                    RoomButton("Record", actions.record, kind = Button.QUIET, icon = Icons.Outlined.Mic)
                }
            }
        }

        val shown = if (all) state.needs else state.needs.take(3)
        Section(
            RoomRules.needsTitle(state.needs.size), Modifier.testTag("home_needs"),
            action = if (state.needs.size > 3) (if (all) "Show less" else "Show all") else null, onAction = { all = !all }
        ) {
            if (shown.isEmpty()) Quiet("Nothing is late, due today or waiting on you.")
            else RowList(shown) { need ->
                LineRow(
                    need.title, need.sub,
                    dot = when (need.kind) { Need.Kind.CLASH, Need.Kind.ASK -> room.warn; Need.Kind.WRAP_UP, Need.Kind.TODAY, Need.Kind.QUESTION -> room.accent; else -> room.bad },
                    late = need.kind == Need.Kind.LATE_MINE,
                    onTick = if (need.kind == Need.Kind.LATE_MINE || need.kind == Need.Kind.TODAY) ({ actions.done(need) }) else null,
                    onClick = { actions.need(need) },
                    modifier = Modifier.testTag("need_${need.kind.name.lowercase()}")
                )
            }
        }

        Cta(Modifier.padding(top = 10.dp)) {
            RoomButton("Add a task", actions.newTask, Modifier.testTag("home_new_task"), kind = Button.QUIET)
            RoomButton("Plan my day", actions.plan, Modifier.testTag("home_plan"), kind = Button.TEXT)
        }

        if (state.since.isNotEmpty()) Section("Since you were last here", Modifier.testTag("home_since")) {
            RowList(state.since.take(4)) { (id, name, what) -> LineRow(name, what, onClick = { actions.project(id) }) }
        }

        Section("Projects", action = if (state.projects.isNotEmpty()) "All" else "New", onAction = if (state.projects.isNotEmpty()) actions.projects else actions.newProject) {
            if (state.projects.isEmpty()) Quiet("No projects yet. Make one, or paste something and Zuri will suggest it.")
            else RowList(RoomRules.worstFirst(state.projects).take(5)) { p -> ProjectRow(p, actions.project) }
        }

        Section("Also here") { HomeTiles(state, actions) }
    }
}

@Composable
internal fun ProjectRow(p: RoomProject, open: (String) -> Unit) {
    val dark = com.craftflowtechnologies.meetingmind.ui.theme.MM.colors.isDark
    LineRow(
        p.name, RoomRules.projectSub(p),
        dot = projectColor(p.id, dark),
        onClick = { open(p.id) },
        modifier = Modifier.testTag("room_project"),
        trailing = {
            RoomRules.statusWord(p)?.let { (word, tone) ->
                if (p.locked) Icon(Icons.Outlined.Lock, "Locked", tint = room.soft, modifier = Modifier.size(18.dp)) else Pill(word, tone)
            }
        }
    )
}

@Composable
private fun HomeTiles(state: HomeState, actions: HomeActions) {
    Tiles(
        listOf(
            Tile("meetings", "Meetings", if (state.meetings > 0) "${state.meetings} coming up" else "Record or book one", Icons.Outlined.Groups),
            Tile("people", "People", if (state.people > 0) RoomRules.count(state.people, "person", "people") else "Who you work with", Icons.Outlined.People),
            Tile("inbox", "Inbox", if (state.inbox > 0) "${state.inbox} to sort" else "Nothing to sort", Icons.Outlined.Inbox),
            Tile("week", "This week", RoomRules.weekLine(state.finished, state.streak), Icons.Outlined.CalendarMonth),
            Tile("decisions", "Decisions", if (state.decisionsToConfirm > 0) "${state.decisionsToConfirm} to confirm" else "What was agreed", Icons.Outlined.Gavel),
            Tile("library", "Library", "Every note, kept whole", Icons.Outlined.AutoStories),
            Tile("questions", "Questions", "What still needs an answer", Icons.Outlined.QuestionMark),
            Tile("did", "What Zuri did", "With Undo", Icons.Outlined.History),
            Tile("ask", "Zuri", "Ask, or say what to change", Icons.Outlined.QuestionAnswer)
        ),
        actions.tile
    )
}

/** List or Town: the town is the picture of the list, and either is one tap from the other. */
@Composable
private fun ViewSwitch(toList: () -> Unit) {
    val c = room
    Row(Modifier.shadow(4.dp, CircleShape).clip(CircleShape).background(c.card).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf("List" to false, "Town" to true).forEach { (label, on) ->
            Box(
                Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (on) c.ink else Color.Transparent)
                    .clickable(role = Role.Tab) { if (!on) toList() }
                    .semantics { selected = on }.testTag("room_view_${label.lowercase()}")
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, style = inter(14, FontWeight.SemiBold), color = if (on) c.paper else c.ink) }
        }
    }
}
