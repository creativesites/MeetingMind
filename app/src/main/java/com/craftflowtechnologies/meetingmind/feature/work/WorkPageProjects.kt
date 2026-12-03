package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor as paletteColor
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveAvatar
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCardShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEmpty
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveKindPill
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSecondaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSegmented
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveRise
import com.craftflowtechnologies.meetingmind.feature.work.hub.ProjectCounts
import com.craftflowtechnologies.meetingmind.feature.work.hub.ProjectStatus
import com.craftflowtechnologies.meetingmind.feature.work.hub.ProjectStatusKind
import com.craftflowtechnologies.meetingmind.feature.work.hub.projectStatus
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** The three lists under Work › Projects. */
internal enum class ProjectsTab(val label: String) { PROJECTS("Projects"), PEOPLE("People"), ORGANISATIONS("Organisations") }

/** What a person owes you and what you owe them, counted from open tasks and commitments. */
internal data class PersonBalance(val theyOwe: Int = 0, val youOwe: Int = 0)

/**
 * Work › Projects: a toggle between Projects, People and Organisations. The Projects tab opens on a city, one tower per
 * project, and a card per project with its status and figures. People show what is owed either way, and a "Same
 * person?" card offers a likely duplicate, only when the ViewModel has one.
 */
@Composable
internal fun WorkProjectsPane(
    viewModel: WorkViewModel,
    projectWord: String,
    initialTab: ProjectsTab,
    now: Long,
    onOpenProject: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onNewProject: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val projects by viewModel.projects.collectAsState()
    val counts by remember(viewModel) { viewModel.work.observeProjectItemCounts() }.collectAsState(emptyList())
    val everyone by viewModel.everyone.collectAsState()
    val orgs by viewModel.organisations.collectAsState()
    val duplicates by viewModel.duplicates.collectAsState()
    val theyOwe by viewModel.theyOwe.collectAsState()
    val youOwe by viewModel.youOwe.collectAsState()
    val countsById = counts.associateBy { it.projectId }
    // Open items only: a finished task or a kept commitment is no longer owed.
    val owedToYou = remember(theyOwe) { theyOwe.filter { !it.done }.groupingBy { it.personId }.eachCount() }
    val youOweThem = remember(youOwe) { youOwe.filter { !it.done }.groupingBy { it.personId }.eachCount() }
    WorkProjectsContent(
        tab = tab,
        onTab = { tab = it },
        projectWord = projectWord,
        projects = projects,
        statusOf = { p ->
            val c = countsById[p.notebook.id]
            projectStatus(ProjectCounts(c?.pastDuePromises ?: 0, c?.openRisks ?: 0, c?.pendingDecisions ?: 0), p.lastActivity, now)
        },
        now = now,
        everyone = everyone,
        orgs = orgs,
        uncertain = { p -> duplicates.any { (a, b) -> a.id == p.id || b.id == p.id } },
        onConfirm = { p ->
            duplicates.firstOrNull { (a, b) -> a.id == p.id || b.id == p.id }?.let { (a, b) ->
                val (from, into) = if (a.name.length >= b.name.length) b to a else a to b
                viewModel.merge(from, into)
            }
        },
        onDifferent = { p ->
            duplicates.firstOrNull { (a, b) -> a.id == p.id || b.id == p.id }?.let { (a, b) -> viewModel.markDifferent(a, b) }
        },
        onOpenProject = onOpenProject,
        onOpenPerson = onOpenPerson,
        onNewProject = onNewProject,
        suggestion = duplicates.firstOrNull(),
        balanceOf = { p -> PersonBalance(theyOwe = owedToYou[p.id] ?: 0, youOwe = youOweThem[p.id] ?: 0) },
        modifier = modifier
    )
}

/**
 * The stateless Projects pane: the tab row, then the list the tab shows. Data and actions come in as
 * parameters, so a test can render it without a ViewModel.
 */
@Composable
internal fun WorkProjectsContent(
    tab: ProjectsTab,
    onTab: (ProjectsTab) -> Unit,
    projectWord: String,
    projects: List<ProjectCard>,
    statusOf: (ProjectCard) -> ProjectStatus,
    now: Long,
    everyone: List<WorkPerson>,
    orgs: List<WorkPerson>,
    uncertain: (WorkPerson) -> Boolean,
    onConfirm: (WorkPerson) -> Unit,
    onDifferent: (WorkPerson) -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onNewProject: () -> Unit,
    suggestion: Pair<WorkPerson, WorkPerson>? = null,
    balanceOf: (WorkPerson) -> PersonBalance = { PersonBalance() },
    modifier: Modifier = Modifier
) {
    val projectWordLower = projectWord.lowercase()
    // The tower tapped last picks its card; the first project is picked until a tower is tapped.
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = selectedId?.takeIf { id -> projects.any { it.notebook.id == id } } ?: projects.firstOrNull()?.notebook?.id

    LazyColumn(
        modifier.fillMaxSize().testTag("work_projects_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "tabs") {
            AliveSegmented(
                labels = ProjectsTab.entries.map { it.label },
                selected = tab.ordinal,
                onSelect = { onTab(ProjectsTab.entries[it]) }
            )
        }
        when (tab) {
            ProjectsTab.PROJECTS -> {
                if (projects.isEmpty()) item(key = "empty") {
                    AliveEmpty(
                        title = "Start a $projectWordLower",
                        line = "One place for its meetings, notes, people, tasks and decisions.",
                        state = CompanionState.IDLE,
                        action = "New $projectWordLower",
                        onAction = onNewProject
                    )
                } else {
                    item(key = "city") {
                        AliveProjectsCity(
                            towers = projects.map { p ->
                                AliveCityTower(
                                    id = p.notebook.id,
                                    label = p.notebook.name.substringBefore(' ').trimEnd(':', ','),
                                    color = projectColor(p),
                                    activity = aliveActivity(p.lastActivity, now),
                                    open = p.openTasks,
                                    attention = statusOf(p).kind == ProjectStatusKind.NEEDS_ATTENTION
                                )
                            },
                            selectedId = selected,
                            onSelect = { selectedId = it }
                        )
                    }
                    itemsIndexed(projects, key = { _, p -> p.notebook.id }) { i, p ->
                        ProjectCardRow(
                            p, statusOf(p), now,
                            selected = p.notebook.id == selected,
                            onOpen = { onOpenProject(p.notebook.id) },
                            modifier = Modifier.aliveRise(i)
                        )
                    }
                    item(key = "new") {
                        AliveSecondaryButton("New $projectWordLower", onNewProject, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
                    }
                }
            }
            ProjectsTab.PEOPLE -> {
                if (suggestion != null) item(key = "same-person") {
                    SameBlockCard(suggestion.first, suggestion.second, onMerge = { onConfirm(suggestion.first) }, onApart = { onDifferent(suggestion.first) })
                }
                if (everyone.isEmpty()) item(key = "people-empty") {
                    AliveEmpty(
                        title = "No people yet",
                        line = "People appear here on their own when you name a speaker or record from a calendar invite.",
                        state = CompanionState.IDLE
                    )
                } else item(key = "people") {
                    AliveCard(contentPadding = PaddingValues(0.dp)) {
                        everyone.forEachIndexed { i, p ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MM.colors.lineSoft))
                            ProjectsPersonRow(
                                person = p,
                                subtitle = orgs.firstOrNull { it.id == p.orgId }?.name,
                                balance = balanceOf(p),
                                uncertain = uncertain(p),
                                onOpen = { onOpenPerson(p.id) }
                            )
                        }
                    }
                }
            }
            ProjectsTab.ORGANISATIONS -> {
                if (orgs.isEmpty()) item(key = "orgs-empty") {
                    AliveEmpty(
                        title = "No organisations yet",
                        line = "An organisation appears when you name one on a person or a project.",
                        state = CompanionState.IDLE
                    )
                } else items(orgs.chunked(2), key = { row -> row.joinToString("|") { "o-" + it.id } }) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { o ->
                            OrgTile(
                                org = o,
                                people = everyone.count { it.orgId == o.id },
                                projects = projects.count { it.org == o.name },
                                onOpen = { onOpenPerson(o.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectCardRow(p: ProjectCard, status: ProjectStatus, now: Long, selected: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val color = projectColor(p)
    val last = p.lastActivity?.let { dayLabel(it, now) } ?: "None yet"
    val summary = listOfNotNull(p.notebook.name, p.org, status.label, status.reason, "${p.notes} notes", "${p.openTasks} open tasks", "last active $last").joinToString(", ")
    val attention = status.kind == ProjectStatusKind.NEEDS_ATTENTION
    AliveCard(
        modifier
            .semantics(mergeDescendants = true) { contentDescription = summary }
            .then(if (selected) Modifier.border(2.dp, color, AliveCardShape) else Modifier),
        onClick = onOpen,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 2.dp).size(width = 6.dp, height = 40.dp).clip(RoundedCornerShape(3.dp)).background(color))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(p.notebook.name, style = MM.type.heading, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                p.org?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            AliveKindPill(status.label, statusColor(status.kind))
        }
        Text(
            status.reason,
            style = MM.type.secondary,
            color = if (attention) MM.colors.danger else MM.colors.inkSecondary,
            modifier = Modifier.padding(top = 10.dp)
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ProjectFigure(p.notes.toString(), if (p.notes == 1) "note" else "notes")
            ProjectFigure(p.openTasks.toString(), if (p.openTasks == 1) "open task" else "open tasks")
            ProjectFigure(last, "last active")
        }
    }
}

@Composable
private fun statusColor(kind: ProjectStatusKind): Color = when (kind) {
    ProjectStatusKind.NEEDS_ATTENTION -> MM.colors.danger
    ProjectStatusKind.RISKS_OPEN -> MM.colors.warning
    ProjectStatusKind.DECISION_PENDING -> MM.colors.accent
    ProjectStatusKind.QUIET, ProjectStatusKind.ON_TRACK -> MM.colors.inkMuted
}

@Composable
private fun ProjectFigure(value: String, label: String) {
    Column {
        Text(value, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MM.type.caption, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The likely-duplicate card: two initials, the two names, and the two answers. Merges only on one tap. */
@Composable
private fun SameBlockCard(a: WorkPerson, b: WorkPerson, onMerge: () -> Unit, onApart: () -> Unit) {
    AliveCard(color = MM.colors.accentWash) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AliveAvatar(initials = a.initials, color = MM.colors.accent, size = 38.dp)
            Spacer(Modifier.width(4.dp))
            AliveAvatar(initials = b.initials, color = MM.colors.accent, size = 38.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Same person?", style = MM.type.bodyStrong, color = MM.colors.ink)
                Text(
                    "${a.name} and ${b.name} may be one person.",
                    style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AlivePrimaryButton("Same person", onMerge, Modifier.weight(1f))
            AliveSecondaryButton("Different people", onApart, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ProjectsPersonRow(person: WorkPerson, subtitle: String?, balance: PersonBalance, uncertain: Boolean, onOpen: () -> Unit) {
    val line = listOfNotNull(person.role, subtitle, person.lastSeenAt?.let { "Last ${dayLabel(it).lowercase()}" }).joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AliveAvatar(initials = person.initials, color = MM.colors.accent, size = 42.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(person.name, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line.isNotEmpty()) Text(line, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (uncertain) Text("Possible match", style = MM.type.caption, color = MM.colors.accent)
        }
        when {
            balance.theyOwe > 0 -> AliveKindPill("owes you ${balance.theyOwe}", MM.colors.warning)
            balance.youOwe > 0 -> AliveKindPill("you owe ${balance.youOwe}", MM.colors.accent)
            else -> AliveKindPill("all square", MM.colors.inkMuted)
        }
    }
}

@Composable
private fun OrgTile(org: WorkPerson, people: Int, projects: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    AliveCard(modifier, onClick = onOpen, contentPadding = PaddingValues(14.dp)) {
        AliveAvatar(initials = org.initials, color = paletteColor(org.id, MM.colors.isDark), size = 44.dp)
        Text(
            org.name, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp)
        )
        Text(
            "$people ${if (people == 1) "person" else "people"} · $projects ${if (projects == 1) "project" else "projects"}",
            style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}
