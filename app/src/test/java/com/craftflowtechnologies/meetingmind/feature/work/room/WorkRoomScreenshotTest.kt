package com.craftflowtechnologies.meetingmind.feature.work.room

import com.craftflowtechnologies.meetingmind.core.work.WorkAiStatus
import com.craftflowtechnologies.meetingmind.core.agent.ZuriDeed
import com.craftflowtechnologies.meetingmind.ai.assistant.SourceKind
import com.craftflowtechnologies.meetingmind.ai.assistant.AskSource
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantAction
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantMessage
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import com.craftflowtechnologies.meetingmind.core.database.ZuriMemoryEntity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.core.work.AgendaKind
import com.craftflowtechnologies.meetingmind.core.work.AgendaLine
import com.craftflowtechnologies.meetingmind.core.work.Brief
import com.craftflowtechnologies.meetingmind.core.work.BriefAudience
import com.craftflowtechnologies.meetingmind.core.work.BriefLine
import com.craftflowtechnologies.meetingmind.core.work.BriefSentence
import com.craftflowtechnologies.meetingmind.core.work.BriefStatus
import com.craftflowtechnologies.meetingmind.core.work.BriefTarget
import com.craftflowtechnologies.meetingmind.core.work.LastMeeting
import com.craftflowtechnologies.meetingmind.core.work.PrepPack
import com.craftflowtechnologies.meetingmind.core.work.ProjectAttention
import com.craftflowtechnologies.meetingmind.core.work.WeekTotals
import com.craftflowtechnologies.meetingmind.core.work.WeeklyReviewData
import com.craftflowtechnologies.meetingmind.core.timeline.WeekReview
import com.craftflowtechnologies.meetingmind.core.timeline.WorkWeek
import com.craftflowtechnologies.meetingmind.core.tasks.TaskKind
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.core.work.WorkSettings
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.core.work.picture.Cited
import com.craftflowtechnologies.meetingmind.core.work.picture.Fact
import com.craftflowtechnologies.meetingmind.core.work.picture.NoteKnowledge
import com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectNews
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPicture
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.RowKind
import com.craftflowtechnologies.meetingmind.core.work.picture.SourceNote
import com.craftflowtechnologies.meetingmind.core.work.picture.StepList
import com.craftflowtechnologies.meetingmind.feature.calendar.SchedulerState
import com.craftflowtechnologies.meetingmind.feature.work.WorkRecent
import com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInState
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Every page of Work in both views. The 3D scenes are drawn with OpenGL, which these tests have none of, so the 3D view
 * is shown here without its window. Each page must offer exactly the same things to do in both views: that is the rule
 * that keeps them one app (docs/planning/WORK_MASTER_PLAN_2026-12-24.md, section 3).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1500dp-xhdpi")
class WorkRoomScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun at(day: Int, hour: Int = 12) = LocalDateTime.of(2026, 10, day, hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val now = at(14, 13)
    private val nav = RoomNav({}, {}, late = true)

    private fun shoot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        WorkViews.setTold(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        var view by mutableStateOf(WorkView.PROFESSIONAL)
        rule.setContent { CompositionLocalProvider(LocalWorkView provides view) { key(view) { MMPreviewFrame(dark) { content() } } } }
        val offers = WorkView.entries.reversed().associateWith { v ->
            view = v
            rule.waitForIdle()
            val file = "src/test/screenshots/work/${if (v == WorkView.WORLD) "room" else "pro"}_${name}_${if (dark) "dark" else "light"}.png"
            rule.onRoot().captureRoboImage(filePath = file)
            offered()
        }
        val pro = offers.getValue(WorkView.PROFESSIONAL)
        val world = offers.getValue(WorkView.WORLD)
        assertTrue("$name offers something to do", pro.isNotEmpty())
        assertEquals("Only in Professional: ${pro - world}. Only in 3D: ${world - pro}", world, pro)
    }

    /** What the page on show lets a person do, in its own words, as many times as it offers it. Something to type in goes by its tag. */
    private fun offered(): List<String> =
        rule.onAllNodes(hasClickAction() or hasSetTextAction()).fetchSemanticsNodes().map { n ->
            val tag = n.config.getOrNull(SemanticsProperties.TestTag)
            if (n.config.contains(androidx.compose.ui.semantics.SemanticsActions.SetText)) tag ?: "a field"
            else n.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
                ?: n.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text ?: tag ?: "unnamed"
        }.sorted()

    private fun task(id: String, title: String, due: Long?, theirs: Boolean = false, done: Long? = null) =
        WorkTask(id, title, due, done, theirs, if (theirs) "Ann Phiri" else null, if (theirs) "ann" else null, null, null, null, TaskKind.entries.first())

    private val mine = listOf(
        task("t1", "Send the revised quote", at(12)), task("t2", "Book the venue", at(16)),
        task("t3", "Write up the handover", null), task("t4", "Share the plan", at(13), done = at(13))
    )
    private val theirs = listOf(task("o1", "Share the logo files", at(10), theirs = true), task("o2", "Confirm the budget", at(20), theirs = true))
    private val projects = listOf(
        RoomProject("p", "Atlas booking app", done = 3, total = 8, late = 1, notes = 6),
        RoomProject("q", "Website refresh", done = 2, total = 4, toDecide = 1, notes = 3),
        RoomProject("s", "Salary review", locked = true)
    )
    private val meeting = RoomMeeting("k", "Weekly check-in", at(14, 14), at(14, 15), listOf("Ann Phiri", "Tom Banda"))
    private val ann = WorkPerson("ann", name = "Ann Phiri", role = "Client lead")

    private fun home(state: HomeState) = @Composable { HomePage(state, HomeActions(), nav) }

    private val homeState = HomeState(
        now = now, projects = projects,
        needs = RoomRules.needs(projects.map { it to if (it.toDecide > 0) listOf("Launch date: 14 October or 21 October") else emptyList() }, mine, theirs, listOf(RoomWrapUp("m", "Kickoff", at(13))), now),
        next = meeting, meetings = 2, inbox = 3, people = 4, decisionsToConfirm = 1, late = true, finished = 3, streak = 2
    )

    @Test fun home() = shoot("home") { home(homeState)() }
    @Test fun homeDark() = shoot("home", dark = true) { home(homeState)() }
    @Test fun homeEmpty() = shoot("home_empty") { home(HomeState(now = now))() }
    @Test fun projects() = shoot("projects") { ProjectsPage(projects, false, {}, {}, {}, nav) }

    private fun projectState(): ProjectState {
        val news = ProjectNews("b", "Call with the client", listOf("Your notes now disagree on launch date: 14 October or 21 October", "New to do: Send the revised quote"), 2, 0)
        val notes = listOf(
            SourceNote("a", "Planning chat", 1, NoteKnowledge(
                summary = Cited("The booking flow is designed; payments are next.", "q"),
                facts = listOf(Fact("Launch date", "14 October", "q"), Fact("Budget", "K12,000", "q")),
                steps = listOf(StepList("Booking", listOf("Customer picks a time", "Pays the deposit", "Gets a message"), "q"))
            )),
            SourceNote("b", "Call with the client", 2, NoteKnowledge(facts = listOf(Fact("Launch date", "21 October", "q"))))
        )
        val rows = listOf(
            PictureRow("t1", RowKind.TASK, "Send the revised quote", done = false, dueAt = at(12), isTask = true),
            PictureRow("t2", RowKind.TASK, "Share the logo files", done = false, owner = "Ann", isTask = true),
            PictureRow("q1", RowKind.QUESTION, "Who pays for hosting?", done = false),
            PictureRow("d1", RowKind.DECISION, "Deposits are paid up front", done = false),
            PictureRow("r1", RowKind.RISK, "The payment provider takes two weeks to approve", done = false)
        )
        val project = NotebookEntity("p", "Atlas booking app", "WORK", null, null, 1, 1, null, 0, kind = "PROJECT")
        return ProjectState(project, emptyList(), rows, ProjectPicture.build(notes, rows, news = news), news, locked = false, unread = 0)
    }

    private fun pageState() = projectState().let { s -> ProjectPageState(loading = false, project = s, news = s.news, now = now) }

    @Test fun project() = shoot("project") { ProjectPage(pageState(), ProjectActions(), nav) }
    @Test fun projectDark() = shoot("project", dark = true) { ProjectPage(pageState(), ProjectActions(), nav) }
    @Test fun projectLocked() = shoot("project_locked") {
        ProjectPage(ProjectPageState(loading = false, project = projectState().copy(locked = true), now = now), ProjectActions(), nav)
    }
    @Test fun share() = shoot("share") { SharePage("Atlas booking app", 0x2E6BE6, shareParts(projectState()), emptySet(), {}, ShareActions()) }

    @Test fun library() = shoot("library") {
        LibraryPage(listOf(
            LibraryEntry("a", "p", "Atlas booking app", "Planning chat", "Note · today 09:00", "payments"),
            LibraryEntry("b", "p", "Atlas booking app", "Call with the client", "Meeting · yesterday 15:00", "launch"),
            LibraryEntry("c", null, "Not in a project", "Ideas for the offsite", "Note · Mon 11:00", "offsite")
        ), {}, {}, {}, nav)
    }

    @Test fun note() = shoot("note") {
        NotePage(
            "Meeting · yesterday 15:00 · 64 words", "Call with the client",
            passagesOf("Ann joined late. We went through the booking flow.\n\nWe agreed deposits are paid up front, half on booking.\n\nI will send the revised quote by Monday.",
                listOf("deposits are paid up front" to "Decision", "I will send the revised quote by Monday" to "Your promise")),
            false, {}, {}, {}, nav
        )
    }

    private val promises = PromisesState(now, mine, theirs, mapOf("t1" to "Atlas booking app"), listOf("u" to "Someone will circulate the minutes"))

    @Test fun promises() = shoot("promises") { PromisesPage(promises, PromisesActions(), nav) }
    @Test fun board() = shoot("board") { BoardPage(promises, PromisesActions(), nav) }
    @Test fun promise() = shoot("promise") {
        PromisePage(PromiseState(now, false, mine[0], "Ann Phiri", "ann", "Atlas booking app", "p", "I will send the revised quote by Monday.", "Call with the client"), PromiseActions(play = {}, note = {}), nav)
    }

    @Test fun meetings() = shoot("meetings") {
        MeetingsPage(MeetingsState(now, listOf(meeting, RoomMeeting("z", "Board review", at(16, 10), at(16, 11))),
            listOf(WorkRecent.Row("m", null, "Kickoff", WorkRecent.Kind.TO_REVIEW, "Yesterday · 42 min"), WorkRecent.Row("n", null, "Stand-up", WorkRecent.Kind.READY, "Mon · 12 min")), true), MeetingsActions(), nav)
    }

    private fun item(id: String, text: String) = ItemEntity(id, "COMMITMENT", "OPEN", text, createdAt = 1, updatedAt = 1)

    @Test fun prepare() = shoot("prepare") {
        PreparePage(
            PrepareState(now, "Weekly check-in", "today 14:00", listOf("ann" to "Ann Phiri", "tom" to "Tom Banda"),
                PrepPack("Weekly check-in", LastMeeting("m", "Kickoff", at(7), "Let’s settle the date next week.", 60_000, null), listOf(item("a", "Send the revised quote")), listOf(item("b", "Share the logo files")),
                    listOf(item("c", "Deposits are paid up front")), listOf(item("d", "Who pays for hosting?")), listOf(AgendaLine(AgendaKind.DECIDE, "Settle the launch date", "e"), AgendaLine(AgendaKind.OVERDUE, "The revised quote", "a"))),
                own = listOf("Ask about the offsite"), off = emptySet()),
            PrepareActions(), nav
        )
    }

    @Test fun add() = shoot("add") { AddPage(DropItInState(), AddActions(), nav) }
    @Test fun inbox() = shoot("inbox") {
        InboxPage(listOf(InboxRow("1", "Voice note after the site visit", "Audio · today 08:00 · Mentions Atlas", "File to Atlas booking app"), InboxRow("2", "Link to the venue", "Link · yesterday 17:00", null)), InboxRoomActions(), nav)
    }

    @Test fun people() = shoot("people") { PeoplePage(listOf(PersonLine(ann, 1, 2), PersonLine(WorkPerson("tom", name = "Tom Banda"), 0, 0)), emptyList(), {}, {}, {}, nav) }
    @Test fun person() = shoot("person") {
        PersonPage(PersonState(now, ann, mine.take(2), theirs, listOf(Triple("a", "Call with the client", "yesterday 15:00")), meeting), PersonActions(), nav)
    }

    @Test fun decisions() = shoot("decisions") {
        DecisionsPage(
            listOf(DecisionLine("1", "Move the launch to 21 October", "Call with the client · yesterday 15:00")),
            listOf(DecisionLine("2", "Deposits are paid up front", "Kickoff · 7 Oct, 10:00")),
            listOf(DecisionLine("3", "Deposits are paid on the day", "Kickoff · 1 Oct, 10:00")), {}, {}, {}, {}, {}, {}, nav
        )
    }

    @Test fun ask() = shoot("ask") {
        AskPage(
            AskRoomState(
                "My work",
                listOf(
                    AssistantMessage(true, "What is late?"),
                    AssistantMessage(false, "Nothing is late."),
                    AssistantMessage(true, "What did we agree about deposits? Move the quote to Friday."),
                    AssistantMessage(
                        false, "Deposits are paid up front, half on booking (\"Call with the client\"). The quote is now due on Friday.",
                        actions = listOf(
                            AssistantAction("a", "Updated “Send the quote”"),
                            AssistantAction("b", "Mark 1 task done?", preview = "• Book the room", needsConfirmation = true)
                        ),
                        sources = listOf(AskSource(1, SourceKind.RECORDING, "Call with the client", "", meetingId = "m"))
                    )
                )
            ), AskActions(), nav
        )
    }

    @Test fun askEmpty() = shoot("ask_empty") {
        AskPage(AskRoomState("The café", off = WorkAiStatus.NO_INTERNET.line, suggestions = listOf("Where are we?" to "x", "Add a task…" to "Add a task: ")), AskActions(), nav)
    }

    @Test fun questions() = shoot("questions") {
        QuestionsPage(
            listOf(QuestionLine("1", "Who holds the keys?", "The café · Asked Ann · yesterday 15:00"), QuestionLine("2", "Is the deposit refundable?", "The café")),
            listOf(QuestionLine("3", "Which colour for the sign?", "Answer: dark green")), {}, {}, {}, {}, nav
        )
    }

    @Test fun zuriDid() = shoot("zuri_did") {
        DidPage(
            listOf(
                ZuriDeed("1", now, "Added the task “Send the quote”", "Pasted notes", "TASK", "t", "p", null, undone = false, batchId = "b", canUndo = true),
                ZuriDeed("2", now, "Set a reminder for “Book the room”", null, "TASK", "u", "p", null, undone = true)
            ),
            mapOf("p" to "The café"), now, false, {}, {}, {}, nav
        )
    }

    @Test fun brief() = shoot("brief") {
        val line = { t: String -> BriefLine(t, "i") }
        BriefPage(
            Brief(BriefTarget.forProject("p"), "Atlas booking app", now, BriefStatus.ATTENTION, 3 to 8, listOf(BriefSentence("Payments are next, and the launch date is unsettled.", listOf("i"))),
                listOf(line("The launch date moved")), listOf(line("Deposits are paid up front")), listOf(line("Send the revised quote")), listOf(line("Share the logo files")),
                listOf(line("Provider approval takes two weeks")), listOf(line("Who pays for hosting?")), listOf(line("Venue booking due Friday")), listOf(line("Pick a launch date")),
                listOf(BriefSentence("Settle the date this week.", listOf("i"))), emptyList(), false),
            BriefAudience.entries.first(), false, BriefRoomActions()
        )
    }

    @Test fun week() = shoot("week") { WeekPage(null, emptyMap(), null, true, "Every Friday at 16:00 you get a nudge that the week is ready.", now, WeekActions(), nav) }
    @Test fun weekFilled() = shoot("week_filled") {
        val days = (12..16).map { at(it, 0) }
        val review = WeeklyReviewData(
            at(12, 0), at(16, 23), WeekReview(4, 6, 0, 0, 180, WorkWeek(4, 2, 5, 3, 1, 1)), emptyList(),
            listOf(item("a", "Share the plan")), listOf(item("b", "Send the revised quote")), listOf(item("c", "Book the venue")), listOf(item("d", "Share the logo files")),
            listOf(ProjectAttention("p", "Atlas booking app", 1, 1, 1)), listOf(item("q", "Who pays for hosting?")),
            WeekTotals(days, listOf(1, 0, 2, 1, 0), 4, 3, 2, days.first(), at(16, 23))
        )
        WeekPage(review, emptyMap(), null, true, "Every Friday at 16:00 you get a nudge that the week is ready.", now, WeekActions(), nav)
    }

    @Test fun schedule() = shoot("schedule") { SchedulePage(SchedulerState(canReadCalendar = false), ScheduleActions()) }
    @Test fun settings() = shoot("settings") { SettingsPage(WorkSettings(), listOf(DialLine("p", "Atlas booking app", "Propose")), SettingsActions(), nav) }

    @Test fun wrapUpLoading() = shoot("wrapup") {
        RoomWrapUp(
            com.craftflowtechnologies.meetingmind.feature.work.WrapUpPage(
                "Kickoff", 0, "Yesterday · 42 min", "Project", "Atlas booking app", null, emptyList(), emptyList(), 2, 0, false, false,
                listOf(com.craftflowtechnologies.meetingmind.core.work.Finding("d", "m", com.craftflowtechnologies.meetingmind.core.work.FindingKind.DECISION, "Deposits are paid up front")),
                emptyList(), emptyList(), emptyList(), emptyList(), emptySet(), emptyList(), emptyList(), emptySet(), 0, 1, null
            ),
            com.craftflowtechnologies.meetingmind.feature.work.WrapUpActions(
                onBack = {}, onPlay = {}, onOpenPerson = {}, onChooseProject = {}, onNameSpeakers = {}, onHintDismiss = {}, onEdit = {}, onDismissFinding = {},
                onConfirmChange = {}, onUndoChange = {}, onRejectChange = {}, onSettleMine = {}, onSettleTheirs = { _, _ -> }, onDismissSignal = {}, onAddSignal = {},
                onShowAll = {}, onAddTyped = { _, _ -> }, onShare = {}, onFollowUp = {}, onDone = {}, onReviewFollowUp = {}, onClose = {}
            ),
            SnackbarHostState(), nav
        )
    }

    // ---- on a wide screen: the places down the side, and room for tables

    @Test @Config(qualifiers = "w1180dp-h860dp-land-mdpi") fun homeWide() = shoot("home_wide") { home(homeState)() }
    @Test @Config(qualifiers = "w1180dp-h860dp-land-mdpi") fun projectsWide() = shoot("projects_wide") { ProjectsPage(projects, false, {}, {}, {}, nav) }
    @Test @Config(qualifiers = "w1180dp-h860dp-land-mdpi") fun projectWide() = shoot("project_wide") { ProjectPage(pageState(), ProjectActions(), nav) }
    @Test @Config(qualifiers = "w1180dp-h860dp-land-mdpi") fun boardWide() = shoot("board_wide") { BoardPage(promises, PromisesActions(), nav) }
    @Test fun promisesDark() = shoot("promises", dark = true) { PromisesPage(promises, PromisesActions(), nav) }

    @Test fun more() = shoot("more") {
        MorePage(listOf(MorePlace("inbox", "Inbox", "3 to sort"), MorePlace("meetings", "Meetings", "What is next"), MorePlace("people", "People", "Everyone in your work")), {}, {}, nav)
    }

    @Test fun memory() = shoot("memory") {
        MemoryPage(
            listOf(ZuriMemoryEntity("1", null, "Call me Tj in messages", now, now), ZuriMemoryEntity("2", "p", "Prices in kwacha", now, now)),
            mapOf("p" to "Atlas booking app"), { _, _ -> }, {}, {}, nav
        )
    }

    @Test fun risks() = shoot("risks") {
        RisksPage(listOf(RiskLine("p", "Atlas booking app", "The payment provider takes two weeks to approve", requirement = false, done = false),
            RiskLine("p", "Atlas booking app", "Customers can pay by phone", requirement = true, done = false), RiskLine("q", "Website refresh", "No photos yet", requirement = false, done = true)), {}, {}, nav)
    }

    @Test fun projectAbout() = shoot("project_about") {
        RoomTheme { androidx.compose.foundation.layout.Column {
            AboutView(projectState(), ProjectAbout("Phiri Foods", listOf(Triple("ann", "Ann Phiri", "Client lead")), start = "2026-10-01", end = "2026-11-30", details = listOf("Budget" to "K12,000")), AboutActions()) {}
        } }
    }

    @Test fun aDayIsKeptOnlyWhenItIsOne() {
        assertEquals("2026-10-01", ProjectAbout.day(" 2026-10-01 "))
        assertEquals("", ProjectAbout.day(""))
        assertEquals(null, ProjectAbout.day("next week"))
        assertEquals(listOf("Budget" to "K12,000", "Site" to "a: b"), ProjectAbout.details("Budget: K12,000\nnothing\n: x\nSite: a: b"))
    }
}
