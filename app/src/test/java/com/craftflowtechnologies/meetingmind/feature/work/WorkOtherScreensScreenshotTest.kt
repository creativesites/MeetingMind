package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.tasks.TaskKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.database.InboxItemEntity
import com.craftflowtechnologies.meetingmind.core.model.NoteStatus
import com.craftflowtechnologies.meetingmind.core.work.ContextHeader
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.Filing
import com.craftflowtechnologies.meetingmind.core.work.FilingAction
import com.craftflowtechnologies.meetingmind.core.work.FilingTarget
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.TimelineEntry
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.core.work.WorkSettings
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.core.work.XRayEdge
import com.craftflowtechnologies.meetingmind.core.work.XRayEdgeType
import com.craftflowtechnologies.meetingmind.core.work.XRayCluster
import com.craftflowtechnologies.meetingmind.core.work.XRayGraph
import com.craftflowtechnologies.meetingmind.core.work.XRayNode
import com.craftflowtechnologies.meetingmind.core.work.XRayNodeType
import com.craftflowtechnologies.meetingmind.core.work.InboxStatus
import com.craftflowtechnologies.meetingmind.feature.work.inbox.InboxRules
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar

/**
 * The other Work screens (Inbox, a context page, X-Ray, Work settings) in light and dark, and at
 * font scale 1.3 for the three busiest. Screens that read a ViewModel are shot through their
 * stateless content, with sample data.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class WorkOtherScreensScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val hour = 3_600_000L
    private val day = 24 * hour
    private val startOfToday = Calendar.getInstance().apply { clear(); set(2025, Calendar.OCTOBER, 9) }.timeInMillis
    private val now = startOfToday + 11 * hour

    /** Renders [content] in a full-width frame; [large] adds font scale 1.3 on top of the density. */
    private fun shoot(name: String, dark: Boolean, large: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent {
            MMPreviewFrame(dark) {
                val d = LocalDensity.current
                CompositionLocalProvider(
                    LocalCompanionForceCanvas provides true,
                    LocalCompanionReducedMotion provides true,
                    LocalDensity provides (if (large) Density(d.density, 1.3f) else d)
                ) {
                    Box(Modifier.fillMaxSize().background(MM.colors.background)) { content() }
                }
            }
        }
        val suffix = if (large) "_x13" else ""
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/work/${name}${suffix}_${if (dark) "dark" else "light"}.png")
    }

    // ---------------------------------------------------------------- inbox

    private fun inboxItem(
        id: String, kind: String, title: String?, status: InboxStatus = InboxStatus.NEW, text: String? = null,
        uri: String? = null, source: String? = null, transcription: String = "NONE", filing: Filing? = null,
        minutesAgo: Long = 60, durationMs: Long? = null, pages: Int? = null
    ) = InboxItemEntity(
        id = id, kind = kind, uri = uri, text = text, title = title, status = status.name,
        proposedJson = filing?.toJson(), createdAt = now - minutesAgo * 60_000L, processedAt = null,
        source = source, mediaDurationMs = durationMs, transcriptionStatus = transcription,
        pageCount = pages, readStatus = if (pages != null) "DONE" else "NONE"
    )

    private val proposal = Filing(
        action = FilingAction.NOTE, target = FilingTarget.PROJECT, targetId = "p1", targetLabel = "Acme launch",
        title = "Acme SOW", summary = "Statement of work for phase one, with fees and a revised timeline."
    )

    private val inboxOpen = listOf(
        inboxItem("i1", "PDF", "Acme SOW.pdf", InboxStatus.PROPOSED, uri = "/data/sow.pdf", source = "Shared", filing = proposal, minutesAgo = 15, pages = 4),
        inboxItem("i2", "AUDIO", "PTT-20261114-WA0005", InboxStatus.NEW, uri = "/data/ptt.opus", source = "WhatsApp Voice Note", transcription = "PENDING", durationMs = 1_320_000L, minutesAgo = 90),
        inboxItem("i3", "TEXT", null, InboxStatus.NEW, text = "Priya says the quote needs an annual-billing discount before Friday.", source = "Quick Capture", minutesAgo = 240),
        inboxItem("i4", "AUDIO", "Sam call", InboxStatus.NEW, uri = "/data/call.m4a", transcription = "FAILED", durationMs = 2_400_000L, minutesAgo = 60 * 26)
    )
    private val inboxFiled = listOf(
        inboxItem("f1", "TEXT", "Pricing options", InboxStatus.FILED, text = "Three tiers.", minutesAgo = 60 * 24 * 2)
    )
    private val inboxLinked = mapOf(
        "i2" to com.craftflowtechnologies.meetingmind.feature.work.InboxLinkedMeeting(
            meetingId = "m2", noteId = null, title = "Weekly 1:1 with Priya", summaryText = null,
            transcriptPreview = null, status = "DONE", audioFilePath = null,
            durationMs = 1_980_000L, participantCount = 3
        )
    )

    @Composable
    private fun InboxCase(open: List<InboxItemEntity>, filed: List<InboxItemEntity>, filter: InboxFilter = InboxFilter.ALL) =
        InboxListContent(
            openItems = open, filedItems = filed, linkedMeetings = inboxLinked, activeFilter = filter,
            countFor = { f -> open.count { InboxRules.matches(f, it) } }, onFilter = {},
            companionSlot = null, onNavigateBack = {},
            onVoice = {}, onScan = {}, onPaste = {}, onFile = {},
            onOpenItem = {}, onFileItem = { _, _ -> }, onChange = {}, onDismiss = {},
            transcribeFor = { if (it.transcriptionStatus == "PENDING") ({}) else null }
        )

    @Test fun inbox_populated_light() = shoot("inbox_populated", false) { InboxCase(inboxOpen, inboxFiled) }
    @Test fun inbox_populated_dark() = shoot("inbox_populated", true) { InboxCase(inboxOpen, inboxFiled) }
    @Test fun inbox_populated_x13_light() = shoot("inbox_populated", false, large = true) { InboxCase(inboxOpen, inboxFiled) }
    @Test fun inbox_empty_light() = shoot("inbox_empty", false) { InboxCase(emptyList(), emptyList()) }
    @Test fun inbox_empty_dark() = shoot("inbox_empty", true) { InboxCase(emptyList(), emptyList()) }

    // ---------------------------------------------------------------- context page

    private val people = listOf(WorkPerson(id = "pr", name = "Priya Shah", role = "Head of Design", emails = listOf("priya@acme.example")))

    private fun item(id: String, kind: ItemKind, text: String, direction: Direction, status: ItemStatus, value: String? = null) =
        ItemEntity(id = id, kind = kind.name, status = status.name, text = text, value = value,
            direction = direction.name, counterpartyPersonId = if (direction == Direction.THEIRS) "pr" else null,
            projectId = "p1", meetingId = "m1", noteId = "n1", createdAt = now - hour, updatedAt = now - hour)

    private val projectItems = listOf(
        item("c1", ItemKind.COMMITMENT, "Send the revised quote to Acme", Direction.MINE, ItemStatus.OPEN),
        item("c2", ItemKind.COMMITMENT, "Sign-off on the migration plan", Direction.THEIRS, ItemStatus.OPEN),
        item("q1", ItemKind.QUESTION, "Who owns the billing cutover?", Direction.MINE, ItemStatus.OPEN),
        item("d1", ItemKind.DECISION, "Phase one ships without SSO", Direction.MINE, ItemStatus.ACTIVE)
    )

    // Due dates are read against the real clock, so they are set from it; the pinned clock only orders the timeline.
    private val real = System.currentTimeMillis()
    private val projectTasks = listOf(
        WorkTask("t1", "Send the revised quote to Acme", real - day, null, false, null, null, "m1", "n1", null, TaskKind.TASK),
        WorkTask("t2", "Confirm the Friday demo", real + day, null, false, null, null, "m1", "n1", null, TaskKind.TASK),
        WorkTask("t3", "Sign-off on the migration plan", real + 2 * day, null, true, null, "pr", null, null, null, TaskKind.TASK)
    )

    private val projectNotes = listOf(
        Note("n1", "Acme kickoff", RecordingType.MEETING, null, now - hour, now - hour, null, false, false, NoteStatus.OPEN, null, emptyMap(), plainText = "Scope agreed."),
        Note("n2", "Pricing options", RecordingType.MEETING, null, now - day, now - day, null, false, false, NoteStatus.OPEN, null, emptyMap(), plainText = "Three tiers.")
    )

    private fun contextPage(type: ContextType, id: String, name: String, tab: Int) = PageData(
        type = type, id = id, name = name,
        state = ContextState(
            header = ContextHeader(youOwe = 1, theyOwe = 1, open = 1, decided = 1, next = "Fri 13 Nov", nextAt = now + 2 * day, lastMeeting = null),
            history = emptyList(), risks = emptyList(),
            timeline = listOf(
                TimelineEntry(now - hour, "Kickoff recorded", meetingId = "m1"),
                TimelineEntry(now - day, "Quote sent", itemId = "c1"),
                TimelineEntry(now - 3 * day, "Scope change agreed", itemId = "d1")
            ),
            projectName = name
        ),
        now = now, monthOnly = false,
        items = projectItems, tasks = projectTasks, notes = projectNotes, meetings = emptyList(),
        projects = emptyList(), people = emptyList(), person = people.first(), story = null
    )

    private val noopActions = PageActions(
        onOpenMeeting = { _, _ -> }, onOpenNote = {}, onOpenContext = { _, _ -> }, onOpenSource = {},
        onToggle = {}, onEdit = {}, onNudge = {}, onAddTask = {}, onRecord = {}, onWriteNote = {},
        onAddMember = {}, onRemoveMember = {}, onToggleMonth = {}
    )

    @Composable
    private fun ProjectOverviewCase() = LazyColumn { projectOverviewItems(contextPage(ContextType.PROJECT, "p1", "Acme launch", 0), noopActions) }

    @Composable
    private fun PersonCase() = LazyColumn { personConversationsItems(contextPage(ContextType.PERSON, "pr", "Priya Shah", 0), noopActions) }

    @Test fun context_project_light() = shoot("context_project", false) { ProjectOverviewCase() }
    @Test fun context_project_dark() = shoot("context_project", true) { ProjectOverviewCase() }
    @Test fun context_project_x13_light() = shoot("context_project", false, large = true) { ProjectOverviewCase() }
    @Test fun context_person_light() = shoot("context_person", false) { PersonCase() }
    @Test fun context_person_dark() = shoot("context_person", true) { PersonCase() }

    // ---------------------------------------------------------------- x-ray

    private val xray = run {
        val project = XRayNode("p", "Acme launch", "Active", XRayNodeType.PROJECT, "Active")
        val priya = XRayNode("pr", "Priya Shah", "Head of Design", XRayNodeType.PERSON, null)
        val sam = XRayNode("sm", "Sam Ortiz", "Engineering", XRayNodeType.PERSON, null)
        val decision = XRayNode("d1", "Phase one ships without SSO", "Decided Oct 6", XRayNodeType.DECISION, "ACTIVE", citedId = "m1", citationQuote = "We ship without SSO.")
        val risk = XRayNode("r1", "Billing cutover date is unowned", null, XRayNodeType.RISK, "OPEN")
        val meeting = XRayNode("m1", "Acme kickoff", "Oct 6", XRayNodeType.MEETING, null)
        val task = XRayNode("t1", "Send the revised quote", "Overdue", XRayNodeType.TASK, "OPEN")
        val nodes = listOf(project, priya, sam, decision, risk, meeting, task)
        XRayGraph(
            projectId = "p", projectName = "Acme launch", nodes = nodes,
            edges = listOf(
                XRayEdge("pr", "d1", "decided", XRayEdgeType.DECIDED_IN),
                XRayEdge("sm", "r1", "identified", XRayEdgeType.IDENTIFIED_IN),
                XRayEdge("t1", "p", "belongs", XRayEdgeType.BELONGS_TO)
            ),
            clusters = listOf(
                XRayCluster(XRayNodeType.PERSON, "People", listOf(priya, sam)),
                XRayCluster(XRayNodeType.DECISION, "Decisions", listOf(decision)),
                XRayCluster(XRayNodeType.RISK, "Risks", listOf(risk)),
                XRayCluster(XRayNodeType.TASK, "Tasks", listOf(task))
            ),
            summary = "Two people, one decision and one open risk. The billing cutover has no owner.",
            citedQuotes = listOf("m1" to "We ship without SSO.")
        )
    }

    @Test fun xray_light() = shoot("xray", false) { LazyColumn { item { XRayView(graph = xray) } } }
    @Test fun xray_dark() = shoot("xray", true) { LazyColumn { item { XRayView(graph = xray) } } }

    // ---------------------------------------------------------------- work settings

    @Test fun settings_light() = shoot("work_settings", false) { WorkSettingsContent(WorkSettings(), onNavigateBack = {}, set = {}) }
    @Test fun settings_dark() = shoot("work_settings", true) { WorkSettingsContent(WorkSettings(), onNavigateBack = {}, set = {}) }
    @Test fun settings_x13_light() = shoot("work_settings", false, large = true) { WorkSettingsContent(WorkSettings(), onNavigateBack = {}, set = {}) }
}
