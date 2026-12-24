package com.craftflowtechnologies.meetingmind.feature.work.room

import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ParcelItem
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
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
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
    val since: List<Triple<String, String, String>> = emptyList(),
    /** Why Zuri can't help just now, in words. */
    val off: String? = null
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
    val write: () -> Unit = {},
    val add: () -> Unit = {},
    val plan: () -> Unit = {},
    val newTask: () -> Unit = {},
    val done: (Need) -> Unit = {},
    val search: () -> Unit = {}
)

@Composable
internal fun HomePage(state: HomeState, actions: HomeActions, nav: RoomNav) {
    val empty = !state.loading && state.projects.isEmpty() && state.needs.isEmpty() && state.next == null
    val context = androidx.compose.ui.platform.LocalContext.current
    var told by remember { mutableStateOf(WorkViews.told(context)) }
    val scene = remember(state.projects, state.needs, state.next?.key, state.inbox, empty) {
        if (empty) EmptyWorld() else TownWorld(
            state.projects.map { houseOf(it) },
            next = state.next?.let { "${RoomRules.format("HH:mm", it.begin)} ${it.title}" },
            inbox = state.inbox,
            due = state.needs.filter { it.kind == Need.Kind.LATE_MINE || it.kind == Need.Kind.TODAY }.take(3).map { ParcelItem(it.id, worldColour(it.id), it.kind == Need.Kind.LATE_MINE) },
            hint = !WorkViews.held(context)
        )
    }
    RoomPage(
        title = "Today", tag = "room_home", scene = scene, tab = RoomTab.TODAY, nav = nav, windowShare = .44f,
        onSceneTap = { id ->
            when {
                id.startsWith("project:") -> actions.project(id.substringAfter(':'))
                id == "next" -> state.next?.let(actions.prepare) ?: actions.meetings()
                id == "meetings" -> actions.meetings()
                id == "inbox" -> actions.tile("inbox")
                id == "add" -> actions.add()
                id.startsWith("task:") -> state.needs.firstOrNull { "task:${it.id}" == id }?.let(actions.need)
                id.startsWith("drop:done:") -> state.needs.firstOrNull { "drop:done:${it.id}" == id }?.let(actions.done)
            }
        },
        topCentre = { ViewSwitch() },
        topEnd = {
            RoundButton(Icons.Outlined.Search, "Search", actions.search, Modifier.testTag("room_search"))
            com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK, tint = room.ink)
        }
    ) {
        if (state.loading) {
            Quiet("Opening your work…")
            return@RoomPage
        }
        if (empty) {
            Lead("Your work", "Put anything in. Zuri sorts it into projects and tasks.", "Paste something long, or record a meeting. What you add is kept word for word.")
            Cta {
                RoomButton("Paste something", actions.add)
                RoomButton("Record a meeting", actions.record, kind = Button.QUIET, icon = Icons.Outlined.Mic)
                RoomButton("Write a note", actions.write, kind = Button.TEXT)
                RoomButton("New project", actions.newProject, kind = Button.TEXT)
            }
            Section("Also here") { HomeTiles(state, actions) }
            return@RoomPage
        }

        state.off?.let { RoomCard(Modifier.padding(bottom = 12.dp).testTag("home_ai_off"), tone = CardTone.ALERT) { Text(it, style = inter(14), color = room.ink) } }
        if (!room.pro && !told) RoomCard(Modifier.padding(bottom = 12.dp).testTag("home_two_views")) {
            Text("Prefer a plain view? Switch any time at the top.", style = inter(15), color = room.ink)
            RoomLink("Got it", { told = true; WorkViews.setTold(context) })
        }
        Halves({ TodayWork(state, actions) }) { TodayPlaces(state, actions) }
    }
}

/** What needs the person: the next meeting, then the list, then what moved. */
@Composable
private fun TodayWork(state: HomeState, actions: HomeActions) {
    var all by rememberSaveable { mutableStateOf(false) }
    val few = 6
    state.next?.let { next ->
        RoomCard(Modifier.testTag("home_next"), tone = CardTone.HERO) {
            Text(RoomRules.nextWords(next, state.now).let { if (room.pro) it else it.uppercase() }, style = inter(12, FontWeight.SemiBold), color = room.accent)
            Text(next.title, style = outfit(19), color = room.ink, modifier = Modifier.padding(top = 4.dp))
            if (next.people.isNotEmpty()) Text(next.people.take(4).joinToString(", "), style = inter(13), color = room.soft)
            Spacer(Modifier.height(12.dp))
            Cta {
                RoomButton("Prepare", { actions.prepare(next) })
                RoomButton("Record", actions.record, kind = Button.QUIET, icon = Icons.Outlined.Mic)
            }
        }
    }

    val shown = if (all) state.needs else state.needs.take(few)
    Section(
        RoomRules.needsTitle(state.needs.size), Modifier.testTag("home_needs"),
        action = if (state.needs.size > few) (if (all) "Show less" else "Show all") else null, onAction = { all = !all }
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
}

@Composable
private fun TodayPlaces(state: HomeState, actions: HomeActions) {
    Section("Projects", action = if (state.projects.isNotEmpty()) "All" else "New", onAction = if (state.projects.isNotEmpty()) actions.projects else actions.newProject) {
        if (state.projects.isEmpty()) Quiet("No projects yet. Make one, or paste something and Zuri will suggest it.")
        else RowList(RoomRules.worstFirst(state.projects).take(5)) { p -> ProjectRow(p, actions.project) }
    }
    Section("Also here") { HomeTiles(state, actions) }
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
            Tile("library", "Notes", "Every note, kept whole", Icons.Outlined.AutoStories),
            Tile("more", "More", RoomRules.moreLine(state.inbox, state.decisionsToConfirm), Icons.Outlined.MoreHoriz)
        ),
        actions.tile
    )
}
