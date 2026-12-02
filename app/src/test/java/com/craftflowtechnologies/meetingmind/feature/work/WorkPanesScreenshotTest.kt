package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.craftflowtechnologies.meetingmind.core.model.Notebook
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.tasks.Task
import com.craftflowtechnologies.meetingmind.core.tasks.TaskList
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.work.KanbanBoardData
import com.craftflowtechnologies.meetingmind.core.work.KanbanCard
import com.craftflowtechnologies.meetingmind.core.work.PersonKind
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.feature.tasks.PaneChip
import com.craftflowtechnologies.meetingmind.feature.tasks.PaneView
import com.craftflowtechnologies.meetingmind.feature.tasks.TaskCtx
import com.craftflowtechnologies.meetingmind.feature.tasks.TaskScope
import com.craftflowtechnologies.meetingmind.feature.tasks.TaskViews
import com.craftflowtechnologies.meetingmind.feature.tasks.TasksPaneContent
import com.craftflowtechnologies.meetingmind.feature.work.hub.ProjectCounts
import com.craftflowtechnologies.meetingmind.feature.work.hub.projectStatus
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Work Tasks, Projects and Kanban panes, rendered from fixtures (no ViewModel), light, dark and at 1.3x font. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class WorkPanesScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val zone: ZoneId = ZoneId.of("UTC")
    private val today: LocalDate = LocalDate.of(2025, 10, 9)
    private fun atHour(day: LocalDate, hour: Int): Long = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private val now = atHour(today, 11)

    private fun shoot(name: String, dark: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            MMPreviewFrame(dark) {
                val base = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(base.density, base.fontScale * fontScale),
                    LocalCompanionForceCanvas provides true,
                    LocalCompanionReducedMotion provides true
                ) {
                    Box(Modifier.fillMaxSize().background(MM.colors.background)) { content() }
                }
            }
        }
        val suffix = if (fontScale != 1f) "_font13" else ""
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/work/${name}${suffix}_${if (dark) "dark" else "light"}.png")
    }

    // ---------------------------------------------------------------- tasks

    private val lists = listOf(
        TaskList("l1", "Acme launch", "WORK", "#4F46E5", isProject = true),
        TaskList("l2", "Hiring", "WORK", "#0F9D58", isProject = true)
    )
    private val tasks = listOf(
        Task(id = "t1", title = "Send the revised quote to Acme", dueAt = atHour(today.minusDays(1), 9), listId = "l1", priority = 1, personId = "p1", sourceItemId = "i1"),
        Task(id = "t2", title = "SSO change-request estimate", dueAt = atHour(today, 15), listId = "l1", priority = 2, personId = "p1", sourceItemId = "i2"),
        Task(id = "t3", title = "Book the design review room for Thursday afternoon with the whole team", dueAt = atHour(today, 10), listId = "l2", priority = 3),
        Task(id = "t4", title = "Shortlist three candidates", dueAt = atHour(today.plusDays(2), 9), listId = "l2", priority = 4),
        Task(id = "t5", title = "Follow up on the pricing question", listId = null, priority = 4),
        Task(id = "t6", title = "Shipped the export fix", dueAt = atHour(today, 8), listId = "l1", priority = 4, doneAt = atHour(today, 8))
    )
    private val ctx = TaskCtx(all = tasks, lists = lists, labels = emptyMap(), people = mapOf("p1" to "Priya Shah"), today = today, zone = zone)

    @Composable
    private fun TasksCase(rows: List<Task>, view: PaneView, chip: PaneChip) = TasksPaneContent(
        rows = rows, ctx = ctx, lists = lists, theirs = emptyList(), nowMs = now,
        view = view, onView = {}, chip = chip, onChip = {},
        onOpenTask = {}, onOpenList = {}, onNew = {}, onComplete = {}, onSchedule = {}, onMove = { _, _ -> }, onAdd = {},
        modifier = Modifier.fillMaxSize()
    )

    private val workRows = TaskViews.scoped(tasks, TaskScope.WORK, lists)

    @Test fun tasks_populated_light() = shoot("tasks_populated", false) { TasksCase(workRows, PaneView.BOARD, PaneChip.TODAY) }
    @Test fun tasks_populated_dark() = shoot("tasks_populated", true) { TasksCase(workRows, PaneView.BOARD, PaneChip.TODAY) }
    @Test fun tasks_list_light() = shoot("tasks_list", false) { TasksCase(workRows, PaneView.LIST, PaneChip.TODAY) }
    @Test fun tasks_list_dark() = shoot("tasks_list", true) { TasksCase(workRows, PaneView.LIST, PaneChip.TODAY) }
    @Test fun tasks_font13_light() = shoot("tasks_list", false, 1.3f) { TasksCase(workRows, PaneView.LIST, PaneChip.TODAY) }
    @Test fun tasks_font13_dark() = shoot("tasks_board", true, 1.3f) { TasksCase(workRows, PaneView.BOARD, PaneChip.TODAY) }
    @Test fun tasks_empty_light() = shoot("tasks_empty", false) { TasksCase(emptyList(), PaneView.LIST, PaneChip.TODAY) }
    @Test fun tasks_empty_dark() = shoot("tasks_empty", true) { TasksCase(emptyList(), PaneView.LIST, PaneChip.TODAY) }

    // ---------------------------------------------------------------- projects

    private fun notebook(id: String, name: String, color: String) = Notebook(
        id = id, name = name, space = NotebookSpace.WORK, colorHex = color, icon = null,
        createdAt = now, updatedAt = now, isProject = true
    )
    private val projects = listOf(
        ProjectCard(notebook("p1", "Acme launch", "#4F46E5"), notes = 6, openTasks = 4, org = "Acme", lastActivity = now - 3_600_000L),
        ProjectCard(notebook("p2", "Hiring", "#0F9D58"), notes = 2, openTasks = 2, org = null, lastActivity = now - 9 * 86_400_000L)
    )
    private val people = listOf(
        WorkPerson(id = "a", name = "Priya Shah", role = "Designer", orgId = "o1"),
        WorkPerson(id = "b", name = "Sam Ortiz", role = "Engineer", orgId = null)
    )
    private val orgs = listOf(WorkPerson(id = "o1", kind = PersonKind.ORG, name = "Acme"))

    @Composable
    private fun ProjectsCase(tab: ProjectsTab, list: List<ProjectCard>) = WorkProjectsContent(
        tab = tab, onTab = {}, projectWord = "Project", projects = list,
        statusOf = { p -> projectStatus(ProjectCounts(pastDuePromises = if (p.notebook.id == "p1") 1 else 0), p.lastActivity, now) },
        now = now, everyone = people, orgs = orgs, uncertain = { false },
        onConfirm = {}, onDifferent = {}, onOpenProject = {}, onOpenPerson = {}, onNewProject = {}
    )

    @Test fun projects_populated_light() = shoot("projects_populated", false) { ProjectsCase(ProjectsTab.PROJECTS, projects) }
    @Test fun projects_populated_dark() = shoot("projects_populated", true) { ProjectsCase(ProjectsTab.PROJECTS, projects) }
    @Test fun projects_font13_light() = shoot("projects_populated", false, 1.3f) { ProjectsCase(ProjectsTab.PROJECTS, projects) }
    @Test fun projects_empty_light() = shoot("projects_empty", false) { ProjectsCase(ProjectsTab.PROJECTS, emptyList()) }
    @Test fun projects_empty_dark() = shoot("projects_empty", true) { ProjectsCase(ProjectsTab.PROJECTS, emptyList()) }

    // ---------------------------------------------------------------- kanban

    private fun card(id: String, title: String, counterparty: String?, due: Long?, severity: String?) =
        KanbanCard(id = id, title = title, isTask = true, itemKind = null, status = "OPEN", counterpartyName = counterparty, dueAt = due, severity = severity)

    private val board = KanbanBoardData(
        toDo = listOf(
            card("k1", "Send the revised quote to Acme", "Priya Shah", atHour(today.minusDays(1), 9), "HIGH"),
            card("k2", "Confirm the launch date with Sam", "Sam Ortiz", atHour(today.plusDays(2), 9), null)
        ),
        inProgress = listOf(card("k3", "Draft the migration plan", null, null, null)),
        done = listOf(card("k4", "Export fix shipped", "Acme", null, null))
    )

    @Test fun kanban_light() = shoot("kanban", false) { KanbanBoard(board, onMoveCard = { _, _ -> }) }
    @Test fun kanban_dark() = shoot("kanban", true) { KanbanBoard(board, onMoveCard = { _, _ -> }) }
}
