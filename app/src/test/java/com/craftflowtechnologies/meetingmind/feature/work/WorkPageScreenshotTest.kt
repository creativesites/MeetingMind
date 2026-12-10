package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.Cursor
import com.craftflowtechnologies.meetingmind.core.notes.PagedState
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.core.ui.mm.NoteTranscriptStatus
import com.craftflowtechnologies.meetingmind.core.ui.work.AttentionTone
import com.craftflowtechnologies.meetingmind.core.ui.work.RibbonBlock
import com.craftflowtechnologies.meetingmind.core.ui.work.VerticalBar
import com.craftflowtechnologies.meetingmind.core.ui.work.VerticalBarItem
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import java.util.Calendar
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteAction
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteBar
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteKind
import com.craftflowtechnologies.meetingmind.core.work.stats.Momentum
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealth
import com.craftflowtechnologies.meetingmind.core.work.stats.SkylineTower
import com.craftflowtechnologies.meetingmind.core.work.stats.Streak
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkByte
import com.craftflowtechnologies.meetingmind.feature.work.home.AgendaDay
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkCalendarPane
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkHomeStats

/** The Work panes in light and dark, populated, quiet and empty, so the look can be reviewed and guarded. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class WorkPageScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val hour = 3_600_000L
    private val day = 24 * hour
    private val startOfToday = Calendar.getInstance().apply { clear(); set(2025, Calendar.OCTOBER, 9) }.timeInMillis
    private val now = startOfToday + 11 * hour

    private fun shoot(name: String, dark: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            MMPreviewFrame(dark) {
                val base = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density, base.fontScale * fontScale),
                    
                    com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas provides true,
                    com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion provides true
                ) {
                    Column(Modifier.fillMaxSize().background(MM.colors.background)) {
                        Box(Modifier.weight(1f)) { content() }
                        // The screen's own bar: Today, Projects, Zuri, Promises, Notes.
                        WorkBottomBar(
                            segment = when (name.substringBefore('_')) {
                                "today" -> WorkSegment.PULSE
                                "calendar" -> WorkSegment.CALENDAR
                                else -> WorkSegment.NOTES
                            },
                            onSelect = {}, onHome = {}, onZuri = {}
                        )
                    }
                }
            }
        }
        val suffix = if (fontScale != 1f) "_font13" else ""
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/work/${name}${suffix}_${if (dark) "dark" else "light"}.png")
    }

    // ---------------------------------------------------------------- fixtures

    private fun note(
        id: String, title: String, preview: String, at: Long, rec: Boolean = false, tasks: Int = 0, transcript: NoteTranscriptStatus = NoteTranscriptStatus.None,
        pinned: Boolean = false, minutes: Int? = null, moments: List<Float> = emptyList(), decisions: Int = 0, promises: Int = 0
    ) = WorkNoteItem(
        id, title, preview, null, RecordingType.MEETING, at, pinned, false, rec, transcript, tasks, Cursor(at, id),
        durationMs = minutes?.let { it * 60_000L }, keyMoments = moments, decisions = decisions, promises = promises
    )

    private val notes = listOf(
        note("1", "Acme kickoff", "Agreed scope for phase one. Sam owns the migration plan and Priya sends the revised quote by Friday.", now - hour, rec = true, tasks = 3, transcript = NoteTranscriptStatus.Ready, pinned = true),
        note("2", "Weekly 1:1 with Priya", "Blockers: design handoff. Next: prototype review on Monday.", now - 2 * hour, rec = true, transcript = NoteTranscriptStatus.Processing, minutes = 46, moments = listOf(0.22f, 0.61f), decisions = 2, promises = 4),
        note("3", "Pricing options", "Three tiers, annual discount, and what to say to the Acme team about the legacy plan.", now - day - hour, tasks = 1),
        note("4", "Standup", "Shipped the export fix. Payments still flaky on Android 12.", now - 3 * day, rec = true, tasks = 2, transcript = NoteTranscriptStatus.Failed, minutes = 12),
        note("5", "Board prep", "Narrative, numbers, asks.", now - 9 * day),
        note("6", "Hiring plan", "Two engineers, one designer, in that order.", now - 40 * day)
    )

    private fun needRow(key: String, title: String, line: String, verb: String, tone: AttentionTone) =
        PulseNeed(key, "Needs you", title, line, verb, tone, Icons.Filled.Warning, {}, {})

    private fun task(id: String, title: String, line: String, overdue: Boolean = false) = WorkHomeTask(id, title, line, overdue, {}, {})

    private fun homeModel(now: WorkNow, needs: List<PulseNeed> = emptyList(), tasks: List<WorkHomeTask> = emptyList(), full: Boolean = true, toReview: Int = 0) = WorkHomeModel(
        now = now,
        toReviewCount = toReview,
        firstDay = !full,
        needs = needs,
        needsTotal = needs.size,
        tasks = tasks,
        tasksTotal = tasks.size,
        waitingLine = if (full) "Waiting on 2 people" else null,
        onAllTasks = {}, onWaiting = {},
        projectsTitle = "Projects",
        projects = if (full) listOf(WorkHomeLink("p1", "Acme launch", "Acme · 4 open tasks · Active Today") {}, WorkHomeLink("p2", "Hiring", "2 open tasks") {}) else emptyList(),
        onAllProjects = {},
        peopleTitle = "People",
        people = if (full) listOf(WorkHomeLink("a", "Priya", "owes you") {}, WorkHomeLink("b", "Sam", "you owe") {}, WorkHomeLink("c", "Alex", null) {}) else emptyList(),
        onAllPeople = {},
        onAsk = {},
        // The day as towers: a recorded stand-up, the review coming up (beacon) and board prep later.
        towers = if (full) listOf(
            com.craftflowtechnologies.meetingmind.feature.work.alive.SkyTower("s", 9 * 60, 9 * 60 + 30, "Stand-up", recorded = true),
            com.craftflowtechnologies.meetingmind.feature.work.alive.SkyTower("r", 11 * 60, 12 * 60, "Acme design review", recorded = false, next = true),
            com.craftflowtechnologies.meetingmind.feature.work.alive.SkyTower("b", 15 * 60, 16 * 60 + 30, "Board prep", recorded = false)
        ) else emptyList(),
        nowMin = 10 * 60 + 35
    )

    private val next = WorkNow.Next(
        whenLabel = "in 25 min",
        title = "Acme design review",
        withLine = "With Priya, Sam +1",
        blocks = listOf(
            RibbonBlock(LocalTime.of(9, 30), LocalTime.of(10, 0), "Standup", {}, past = true),
            RibbonBlock(LocalTime.of(11, 30), LocalTime.of(12, 0), "Acme design review", {})
        ),
        now = LocalTime.of(11, 0),
        thenLine = "Then: Board prep · 15:00",
        onRecord = {},
        onPrepare = {}
    )

    private val recentRows = listOf(
        WorkRecent.Row("m1", null, "Weekly sync with Priya", WorkRecent.Kind.WRITING, "Writing your notes · 42%"),
        WorkRecent.Row("m2", "n2", "Acme kickoff", WorkRecent.Kind.READY, "Today · 38 min"),
        WorkRecent.Row("m3", null, "Client call", WorkRecent.Kind.SAVED, "Notes not made yet · tap to make them")
    )

    @Composable private fun RecentCase() = WorkRecentSection(recentRows, onOpen = {}, onAll = {})

    private val needs = listOf(
        needRow("1", "Commercial follow-up · 38 min", "Recording is safe. Transcription stopped at 61%.", "Try again", AttentionTone.DANGER),
        needRow("2", "SSO change-request estimate", "Due today · promised to Sarah", "Done", AttentionTone.ACCENT),
        needRow("3", "Sarah Chen · production credentials", "Said Fri 13 Nov · 4 days past", "Nudge", AttentionTone.WARNING)
    )

    // ---------------------------------------------------------------- tests

    /** The skyline, streak, momentum and Bytes the populated home shows. */
    private val homeStats = WorkHomeStats(
        loaded = true,
        towers = listOf(
            SkylineTower("p1", "Atlas", 1f, 0.62f, ProjectHealth.ON_TRACK, "On track", false),
            SkylineTower("p2", "Acme", 0.74f, 0.34f, ProjectHealth.DRIFTING, "Drifting", true),
            SkylineTower("p3", "Billing v2", 0.6f, 0.82f, ProjectHealth.ALMOST_THERE, "Almost there", false),
            SkylineTower("p4", "Hiring", 0.4f, 0.22f, ProjectHealth.STARTING, "Starting", false)
        ),
        streak = Streak(12, LocalDate.of(2025, 10, 9)),
        momentum = Momentum(emptyList(), thisWeek = 14, lastWeek = 10, changePercent = 40),
        bytes = listOf(
            WorkByte("drift:p2", ByteKind.DRIFTING, "p2", "Acme", "DRIFTING", "4 tasks were settled, but they are still open.",
                "Nobody ticked them off, so Acme looks further behind than it is.",
                listOf(ByteBar("Open", 9), ByteBar("Settled", 4), ByteBar("Done", 3)), "Project status", "Review and close them",
                ByteAction.TIDY_PROJECT, now),
            WorkByte("decision:d1", ByteKind.DECISION, "p1", "Atlas", "NEW DECISION", "v1 endpoints stay alive for 90 days.",
                "It replaces the 30 days in the design review.", emptyList(), "Decision log", "See the decision",
                ByteAction.OPEN_DECISION, now),
            WorkByte("focus:tomorrow", ByteKind.FOCUS, null, "Calendar", "NO FOCUS TIME", "Tomorrow has no focus time.",
                "The longest free stretch is 40 min.", emptyList(), "Your calendar", "Find focus time", ByteAction.FIND_FOCUS, now)
        )
    )

    @Composable private fun HomeCase(m: WorkHomeModel, recent: Boolean = true) =
        WorkHomePane(m, rememberLazyListState(), hasRecent = recent) { RecentCase() }

    private val twoTasks = listOf(task("t1", "Send the revised quote to Acme", "Overdue · Yesterday · Acme kickoff", overdue = true), task("t2", "SSO change-request estimate", "Due 15:00"))
    private val soon = WorkNow.Next(
        whenLabel = "in 25 min", title = "Acme design review", withLine = "With Priya, Sam +1", blocks = emptyList(), now = LocalTime.of(10, 35),
        thenLine = "Then: Board prep · 15:00", onRecord = {}, onPrepare = {}, minutesToGo = 25
    )

    // The brief in its other states: the ring before a meeting, the project in hand between meetings, and after one.
    @Test fun brief_before_ring_light() = shoot("today_before", false) { HomeCase(homeModel(soon, needs, twoTasks)) }
    @Test fun brief_before_ring_dark() = shoot("today_before", true) { HomeCase(homeModel(soon, needs, twoTasks)) }
    @Test fun brief_between_light() = shoot("today_between", false) { HomeCase(homeModel(WorkNow.Free("2 meetings earlier today", {}, {}), needs, twoTasks)) }
    @Test fun brief_between_dark() = shoot("today_between", true) { HomeCase(homeModel(WorkNow.Free("2 meetings earlier today", {}, {}), needs, twoTasks)) }
    @Test fun brief_after_light() = shoot("today_after", false) { HomeCase(homeModel(WorkNow.Free("2 meetings earlier today", {}, {}), needs, twoTasks, toReview = 1)) }
    @Test fun brief_after_dark() = shoot("today_after", true) { HomeCase(homeModel(WorkNow.Free("2 meetings earlier today", {}, {}), needs, twoTasks, toReview = 1)) }
    @Composable private fun NotesCase(q: NotesQuery, s: PagedState<WorkNoteItem>) =
        NotesContent(q, s, now, emptyList(), emptySet(), rememberLazyListState(), NotesActions())

    @Test fun home_populated_light() = shoot("today_populated", false) { HomeCase(homeModel(next, needs, listOf(task("t1", "Send the revised quote to Acme", "Overdue · Yesterday · Acme kickoff", overdue = true), task("t2", "SSO change-request estimate", "Due 15:00")))) }
    @Test fun home_populated_dark() = shoot("today_populated", true) { HomeCase(homeModel(next, needs, listOf(task("t1", "Send the revised quote to Acme", "Overdue · Yesterday · Acme kickoff", overdue = true), task("t2", "SSO change-request estimate", "Due 15:00")))) }
    // 1.3x font: the Today home must not clip at the largest common setting.
    @Test fun home_populated_font13_light() = shoot("today_populated", false, 1.3f) { HomeCase(homeModel(next, needs, listOf(task("t1", "Send the revised quote to Acme", "Overdue · Yesterday · Acme kickoff", overdue = true), task("t2", "SSO change-request estimate", "Due 15:00")))) }
    @Test fun home_populated_font13_dark() = shoot("today_populated", true, 1.3f) { HomeCase(homeModel(next, needs, listOf(task("t1", "Send the revised quote to Acme", "Overdue · Yesterday · Acme kickoff", overdue = true), task("t2", "SSO change-request estimate", "Due 15:00")))) }
    // The whole home at once (a tall window), so every section the home can show is reviewed together.
    @Config(qualifiers = "w411dp-h2600dp-xxhdpi")
    @Test fun home_full_length_light() = shoot("today_full_length", false) { HomeCase(homeModel(next, needs, listOf(task("t1", "Send the revised quote to Acme", "Overdue · Yesterday · Acme kickoff", overdue = true), task("t2", "SSO change-request estimate", "Due 15:00")))) }
    @Test fun home_free_day_light() = shoot("today_free", false) { HomeCase(homeModel(WorkNow.Free("2 meetings earlier today", {}, {}), emptyList(), listOf(task("t1", "Send the revised quote to Acme", "Overdue · Yesterday · Acme kickoff", overdue = true), task("t2", "SSO change-request estimate", "Due 15:00")))) }
    @Test fun home_free_day_dark() = shoot("today_free", true) { HomeCase(homeModel(WorkNow.Free("2 meetings earlier today", {}, {}), emptyList(), listOf(task("t1", "Send the revised quote to Acme", "Overdue · Yesterday · Acme kickoff", overdue = true), task("t2", "SSO change-request estimate", "Due 15:00")))) }
    @Test fun home_first_day_light() = shoot("today_empty", false) { HomeCase(homeModel(WorkNow.Free(null, {}, {}), full = false), recent = false) }
    @Test fun home_first_day_dark() = shoot("today_empty", true) { HomeCase(homeModel(WorkNow.Free(null, {}, {}), full = false), recent = false) }
    @Test fun calendar_tab_light() = shoot("calendar_tab", false) {
        WorkCalendarPane(
            listOf(AgendaDay(LocalDate.of(2025, 10, 9), listOf(CalendarEvent(1, now + hour, now + 2 * hour, "Acme design review", "Room 4", false, "Work", null)))),
            granted = true, nowMs = now, onBook = {}
        )
    }

    @Test fun notes_populated_light() = shoot("notes_populated", false) { NotesCase(NotesQuery(), PagedState(notes, endReached = true)) }
    @Test fun notes_populated_dark() = shoot("notes_populated", true) { NotesCase(NotesQuery(), PagedState(notes, endReached = true)) }
    @Test fun notes_empty_light() = shoot("notes_empty", false) { NotesCase(NotesQuery(), PagedState(endReached = true)) }
    @Test fun notes_empty_dark() = shoot("notes_empty", true) { NotesCase(NotesQuery(), PagedState(endReached = true)) }
    @Test fun notes_loading_light() = shoot("notes_loading", false) { NotesCase(NotesQuery(), PagedState(isLoadingFirst = true)) }
    @Test fun notes_error_dark() = shoot("notes_error", true) { NotesCase(NotesQuery(), PagedState(notes, error = RuntimeException("offline"))) }
}
