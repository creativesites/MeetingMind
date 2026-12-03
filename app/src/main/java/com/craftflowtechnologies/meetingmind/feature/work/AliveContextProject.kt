package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.ui.mm.citedAnnotatedString
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.work.Pulse
import com.craftflowtechnologies.meetingmind.core.work.TimelineEntry
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTileShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.BuildingFloor
import com.craftflowtechnologies.meetingmind.feature.work.alive.ProjectBuilding
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.hub.ProjectCounts
import com.craftflowtechnologies.meetingmind.feature.work.hub.ProjectStatus
import com.craftflowtechnologies.meetingmind.feature.work.hub.ProjectStatusKind
import com.craftflowtechnologies.meetingmind.feature.work.hub.projectStatus
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Work, alive: a project's page. The sky hero with its building (one floor per meeting), the Overview, the Timeline and
 * Notes & files. The page's state, overlays and the tab switch are ContextScreen.kt; these are its bodies.
 */

/** The project's status from counts: past-due promises, open risks, decisions to confirm. Never a guess. */
internal fun projectStatusFor(page: PageData): ProjectStatus {
    val now = page.now
    val counts = ProjectCounts(
        pastDuePromises = page.items.count { it.itemKind == ItemKind.COMMITMENT && ContextStatus.isPastDue(it.itemStatus, it.dueAt, now) },
        openRisks = page.state.risks.count { ContextStatus.isOpen(it.itemStatus) },
        pendingDecisions = page.items.count { it.itemKind == ItemKind.DECISION && it.itemStatus == ItemStatus.PROPOSED }
    )
    val last = (page.items.map { it.createdAt } + page.meetings.map { it.at } + page.state.timeline.map { it.at }).maxOrNull()
    return projectStatus(counts, last, now)
}

/** The dot colour of a status: attention red, risks amber, decisions violet, quiet grey, on track teal. */
internal fun projectStatusColor(kind: ProjectStatusKind): Color = when (kind) {
    ProjectStatusKind.NEEDS_ATTENTION -> WorkAliveColors.Beacon
    ProjectStatusKind.RISKS_OPEN -> WorkAliveColors.KindRisk
    ProjectStatusKind.DECISION_PENDING -> WorkAliveColors.KindDecision
    ProjectStatusKind.QUIET -> WorkAliveColors.KindQuestion
    ProjectStatusKind.ON_TRACK -> WorkAliveColors.KindChange
}

/** The building of a project: one floor per meeting, oldest at the bottom. Tapping a floor shows its date, title and open count. */
@Composable
internal fun AliveProjectBuilding(floors: List<BuildingFloor>, colorId: String, picked: String?, onPick: (String?) -> Unit) {
    ProjectBuilding(
        floors = floors,
        color = projectColor(colorId),
        selectedKey = picked,
        onFloor = { onPick(if (picked == it.key) null else it.key) }
    )
}

/**
 * The project hero: the warm sky, the identity and status on the left, the building on the right. The tooltip for a
 * tapped floor sits under the summary.
 */
@Composable
internal fun AliveProjectHero(
    topBar: @Composable () -> Unit,
    page: PageData?,
    name: String,
    orgName: String?,
    colorId: String,
    status: ProjectStatus?,
    summary: String?,
    detail: Pair<String, Boolean>?,
    onDetail: () -> Unit
) {
    val floors: List<BuildingFloor> = page?.let { p ->
        val recent = p.meetings.sortedBy { it.at }.takeLast(8)
        recent.mapIndexed { i, m ->
            BuildingFloor(
                key = m.id,
                label = Pulse.shortDate(m.at) + " · " + m.title,
                open = p.items.count { it.meetingId == m.id && ContextStatus.isOpen(it.itemStatus) },
                fresh = i == recent.lastIndex
            )
        }
    }.orEmpty()
    var picked by remember(floors) { mutableStateOf<String?>(null) }
    val chosen = floors.firstOrNull { it.key == picked }
    val building: (@Composable () -> Unit)? = if (floors.isEmpty()) null else {
        { AliveProjectBuilding(floors = floors, colorId = colorId, picked = picked, onPick = { picked = it }) }
    }
    val footer: (@Composable () -> Unit)? = if (chosen == null) null else {
        {
            Text(
                chosen.label + " · " + chosen.open + " open",
                color = WorkAliveColors.OnScene, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(AliveTileShape).background(WorkAliveColors.SceneShade).padding(horizontal = 10.dp, vertical = 6.dp).semantics { contentDescription = "Floor: " + chosen.label }
            )
        }
    }
    AliveSkyHero(
        topBar = topBar,
        eyebrow = listOfNotNull("Project", orgName).joinToString(" · "),
        title = name,
        pill = status?.let { it.label to projectStatusColor(it.kind) },
        summary = summary,
        detail = detail,
        onDetail = onDetail,
        building = building,
        footer = footer
    )
}

/** The Overview of a project: where it stands, then the blocks of what is owed and open, then the people. */
internal fun LazyListScope.aliveProjectOverview(page: PageData, actions: PageActions) {
    val mine = page.tasks.filter { !it.done && !it.waitingOn }
    val theirs = page.tasks.filter { !it.done && it.waitingOn }

    item(key = "ao-where") { AliveWhereItStands(page) }

    if (theirs.isNotEmpty()) item(key = "ao-waiting") {
        AliveBlock("Waiting on", WorkAliveColors.KindTheyOwe, theirs.size) {
            theirs.forEach { t ->
                val (due, overdue) = dueMeta(t.dueAt, !t.done)
                AliveTaskRow(
                    t,
                    meta = listOfNotNull(t.ownerName, due).joinToString(" · ").ifBlank { null },
                    metaOverdue = overdue,
                    tickColor = WorkAliveColors.KindTheyOwe,
                    onToggle = { actions.onToggle(t) },
                    onOpen = t.meetingId?.let { m -> { actions.onOpenMeeting(m, t.startMs) } },
                    action = { AliveRowAction("Nudge", onClick = { actions.onNudge(t) }) }
                )
            }
        }
    }

    item(key = "ao-you") {
        AliveBlock("You owe", MM.colors.accent, mine.size) {
            mine.forEach { t ->
                val (due, overdue) = dueMeta(t.dueAt, !t.done)
                AliveTaskRow(
                    t,
                    meta = due,
                    metaOverdue = overdue,
                    tickColor = MM.colors.accent,
                    onToggle = { actions.onToggle(t) },
                    onOpen = t.meetingId?.let { m -> { actions.onOpenMeeting(m, t.startMs) } }
                )
            }
            AliveAddTask(page.name, actions.onAddTask)
        }
    }

    // Decided lists the decisions in force; the one they replaced is named under it.
    val chains = page.state.history.filter { it.last().itemStatus == ItemStatus.ACTIVE }
    item(key = "ao-decided") {
        AliveBlock("Decided", WorkAliveColors.KindDecision, chains.size) {
            if (chains.isEmpty()) AliveNone("No decisions in force yet.")
            chains.take(12).forEach { chain ->
                val latest = chain.last()
                val replaced = chain.dropLast(1).asReversed().joinToString(", ") { "replaced ${it.text} (${Pulse.shortDate(it.createdAt)})" }
                AliveItemRow(
                    title = latest.text,
                    meta = listOfNotNull(Pulse.shortDate(latest.createdAt), replaced.ifBlank { null }).joinToString(" · "),
                    onClick = { actions.onOpenSource(SourceRef(itemId = latest.id, meetingId = latest.meetingId)) }
                )
            }
        }
    }

    val questions = page.items.filter { it.itemKind == ItemKind.QUESTION && ContextStatus.isOpen(it.itemStatus) }
    item(key = "ao-open") {
        AliveBlock("Still open", MM.colors.ink, questions.size) {
            if (questions.isEmpty()) AliveNone("Nothing open for now.")
            questions.take(12).forEach { q ->
                AliveItemRow(q.text, dayLabel(q.createdAt), onClick = { actions.onOpenSource(SourceRef(itemId = q.id, meetingId = q.meetingId)) })
            }
        }
    }

    val requirements = page.items.filter { it.itemKind == ItemKind.REQUIREMENT && ContextStatus.isOpen(it.itemStatus) }
    val risks = (page.state.risks + requirements).distinctBy { it.id }
    if (risks.isNotEmpty()) item(key = "ao-risks") {
        AliveBlock("Risks and requirements", WorkAliveColors.KindRisk, risks.size) {
            risks.take(12).forEach { r ->
                AliveItemRow(r.text, dayLabel(r.createdAt), onClick = { actions.onOpenSource(SourceRef(itemId = r.id, meetingId = r.meetingId)) })
            }
        }
    }

    val proposed = page.items.filter { it.itemKind == ItemKind.DECISION && it.itemStatus == ItemStatus.PROPOSED }
    if (proposed.isNotEmpty()) item(key = "ao-confirm") {
        AliveBlock("To confirm", WorkAliveColors.KindDecision, proposed.size) {
            proposed.take(8).forEach { d ->
                AliveItemRow(d.text, dayLabel(d.createdAt), onClick = { actions.onOpenSource(SourceRef(itemId = d.id, meetingId = d.meetingId)) })
            }
        }
    }

    item(key = "ao-people") {
        AliveBlock("People", MM.colors.inkMuted, page.state.members.size) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                page.state.members.forEach { (pid, pname, _) -> AliveFace(pname) { actions.onOpenContext(ContextType.PERSON, pid) } }
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, MM.colors.line, CircleShape)
                        .clickable(role = Role.Button, onClick = actions.onAddMember)
                        .semantics { contentDescription = "Add a person" },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Add, null, tint = MM.colors.inkMuted) }
            }
            if (page.state.members.isEmpty()) AliveNone("Nobody added yet.")
            page.state.members.forEach { (pid, pname, role) ->
                AliveTextRow(
                    title = pname,
                    detail = role.ifBlank { null },
                    onClick = { actions.onOpenContext(ContextType.PERSON, pid) },
                    trailing = { AliveRowAction("Remove", onClick = { actions.onRemoveMember(pid) }) }
                )
            }
        }
    }
}

/** The Timeline: a vertical rail with a coloured node for each kind, month labels, and a "This month" filter. */
internal fun LazyListScope.aliveProjectTimeline(page: PageData, actions: PageActions) {
    val all = page.state.timeline
    val entries = (if (page.monthOnly) all.filter { it.at >= monthStart(page.now) } else all).take(60)
    val byId = page.items.associateBy { it.id }
    item(key = "tl-head") {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AliveLabel("Timeline", modifier = Modifier.weight(1f), trailing = if (entries.isEmpty()) null else entries.size.toString())
            AliveChip("This month", onClick = actions.onToggleMonth, tone = if (page.monthOnly) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL)
        }
    }
    if (entries.isEmpty()) item(key = "tl-empty") {
        AliveNone(if (page.monthOnly) "Nothing this month." else "Meetings and changes will build a timeline here.")
    }
    itemsIndexed(entries, key = { i, e -> "tl-$i-${e.at}-${e.itemId}" }) { i, e ->
        val month = monthKey(e.at)
        val previous = entries.getOrNull(i - 1)?.let { monthKey(it.at) }
        val (kind, color) = timelineKind(e, byId, MM.colors.accent)
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp)) {
            if (month != previous) Text(
                monthTitle(e.at).uppercase(),
                color = MM.colors.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp,
                modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clickable {
                        val itemId = e.itemId
                        if (itemId != null) actions.onOpenSource(SourceRef(itemId = itemId, meetingId = e.meetingId))
                        else e.meetingId?.let { actions.onOpenMeeting(it, null) }
                    }
            ) {
                Box(Modifier.width(28.dp).fillMaxHeight()) {
                    Box(Modifier.align(Alignment.TopCenter).width(2.dp).fillMaxHeight().background(MM.colors.line))
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 16.dp)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(3.dp, MM.colors.background, CircleShape)
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 6.dp, bottom = 12.dp)
                        .clip(AliveTileShape)
                        .background(MM.colors.surfaceRaised)
                        .border(1.dp, MM.colors.lineSoft, AliveTileShape)
                        .padding(12.dp)
                ) {
                    Text(
                        kind + " · " + dayLabel(e.at),
                        color = aliveInk(color), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        e.text,
                        color = MM.colors.ink, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }
    }
}

/** Notes & files: the two ways to add to the project, then the notes filed here as tiles in two columns. */
internal fun LazyListScope.aliveProjectNotes(page: PageData, actions: PageActions) {
    item(key = "nf-actions") {
        AliveChipRow(Modifier.padding(top = 12.dp)) {
            AliveChip("Record", onClick = actions.onRecord, tone = AliveChipTone.RECORD, dot = WorkAliveColors.OnScene)
            AliveChip("Write a note", onClick = actions.onWriteNote)
        }
    }
    item(key = "nf-head") {
        AliveLabel("Notes and files", modifier = Modifier.padding(horizontal = 16.dp).padding(top = 14.dp), trailing = if (page.notes.isEmpty()) null else page.notes.size.toString())
    }
    if (page.notes.isEmpty()) item(key = "nf-empty") {
        AliveNone("Nothing filed here yet. Record or write from this page and it lands here.")
    }
    items(page.notes.chunked(2), key = { row -> row.first().id }) { row ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { n -> AliveNoteTile(n, Modifier.weight(1f)) { actions.onOpenNote(n.id) } }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** A note as a tile: its kind, its title, and when. */
@Composable
private fun AliveNoteTile(note: Note, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(AliveTileShape)
            .background(MM.colors.surfaceRaised)
            .border(1.dp, MM.colors.lineSoft, AliveTileShape)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        WorkTypeTile(note.workflow, note.title, size = 36.dp)
        Text(
            note.title.ifBlank { note.workflow.displayName },
            color = MM.colors.ink, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp)
        )
        Text(
            note.workflow.displayName + " · " + dayLabel(note.eventDate ?: note.createdAt),
            color = MM.colors.inkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}

/** Where it stands: the latest cited write-up when there is one, otherwise the counts in plain words. */
@Composable
private fun AliveWhereItStands(page: PageData) {
    val story = page.story?.months?.lastOrNull { !it.text.isNullOrBlank() }
    val h = page.state.header
    AliveCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp), contentPadding = PaddingValues(16.dp)) {
        AliveLabel("Where it stands")
        if (story != null) {
            Text(
                citedAnnotatedString(story.text.orEmpty(), MM.colors.accent),
                color = MM.colors.ink, fontSize = 14.5.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 8.dp).testTag("where_it_stands")
            )
            Text("Every sentence opens the moment it came from.", color = MM.colors.inkMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        } else {
            Text(
                "${h.open} open · ${h.decided} decided. Nothing has been written up yet.",
                color = MM.colors.inkSecondary, fontSize = 14.5.sp, lineHeight = 22.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/** The add-a-task field at the foot of "You owe": one line, done on the keyboard's Done. */
@Composable
private fun AliveAddTask(name: String, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    OutlinedTextField(
        text,
        { text = it },
        placeholder = { Text("Add a task for ${name.ifBlank { "this project" }}") },
        singleLine = true,
        shape = MM.radius.card,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            if (text.isNotBlank()) {
                onAdd(text)
                text = ""
            }
        })
    )
}

/** The kind of a timeline entry, and its colour: a decision, a promise, a question, a change, or a meeting. */
private fun timelineKind(e: TimelineEntry, byId: Map<String, ItemEntity>, accent: Color): Pair<String, Color> {
    val item = e.itemId?.let { byId[it] }
    return when {
        item != null -> when (item.itemKind) {
            ItemKind.DECISION -> "Decision" to WorkAliveColors.KindDecision
            ItemKind.COMMITMENT -> "Promise" to WorkAliveColors.KindTheyOwe
            ItemKind.QUESTION -> "Question" to WorkAliveColors.KindQuestion
            else -> "Change" to WorkAliveColors.KindChange
        }
        e.itemId == null && e.meetingId != null -> "Meeting" to accent
        else -> "Change" to WorkAliveColors.KindChange
    }
}

private fun monthKey(at: Long): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(at))

private fun monthTitle(at: Long): String = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(at))
