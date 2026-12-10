package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import com.craftflowtechnologies.meetingmind.core.ui.work.AttentionTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Work Today's one object, the brief: which state it is in, what it says, and which lines it carries. */
class WorkBriefRulesTest {
    private var recorded = 0
    private var prepared = 0
    private var reviewed = 0
    private val pasted = mutableListOf<String?>()
    private val opened = mutableListOf<String>()

    private fun next(minutes: Int?, live: Boolean = false) = WorkNow.Next(
        whenLabel = if (live) "Now" else "In ${minutes ?: 0} min", title = "Acme design review", withLine = "With Priya",
        blocks = emptyList(), now = null, thenLine = null,
        onRecord = { recorded++ }, onPrepare = { prepared++ }, live = live, minutesToGo = minutes
    )

    private val free = WorkNow.Free("2 meetings earlier today", { recorded++ }, {})

    private fun task(id: String, title: String, overdue: Boolean = false) =
        WorkHomeTask(id, title, if (overdue) "Overdue · Yesterday" else "Due today", overdue, {}, { opened += id })

    private fun need(key: String, kind: String, title: String) =
        PulseNeed(key = key, kind = kind, title = title, line = "From the Acme kickoff", verb = "Review", tone = AttentionTone.ACCENT, icon = Icons.Filled.Warning, onVerb = {}, onOpen = { opened += key })

    private fun model(
        now: WorkNow,
        tasks: List<WorkHomeTask> = emptyList(),
        owed: List<WorkHomeTask> = emptyList(),
        needs: List<PulseNeed> = emptyList(),
        projects: List<WorkHomeLink> = emptyList(),
        toReview: Int = 0,
        firstDay: Boolean = false
    ) = WorkHomeModel(
        now = now, needs = needs, needsTotal = needs.size, tasks = tasks, tasksTotal = tasks.size, waitingLine = null,
        onAllTasks = {}, onWaiting = {}, projectsTitle = "Projects", projects = projects, onAllProjects = {},
        peopleTitle = "People", people = emptyList(), onAllPeople = {}, onAsk = {},
        owed = owed, toReviewCount = toReview, onReview = { reviewed++ }, firstDay = firstDay,
        onPaste = { pasted += it }
    )

    private val atlas = WorkHomeLink("atlas", "Atlas", "3 open tasks") { opened += "atlas" }

    @Test fun aLiveMeetingComesBeforeEverything() {
        assertEquals(BriefState.LIVE, WorkBriefRules.stateOf(next(null, live = true), toReviewCount = 2, firstDay = false, hasProject = true))
    }

    @Test fun aMeetingWithinThreeHoursIsBeforeAndFurtherOffIsNot() {
        assertEquals(BriefState.BEFORE, WorkBriefRules.stateOf(next(20), 0, false, true))
        assertEquals(BriefState.BEFORE, WorkBriefRules.stateOf(next(WorkBriefRules.BEFORE_WINDOW_MIN), 3, false, true))
        assertEquals(BriefState.BETWEEN, WorkBriefRules.stateOf(next(WorkBriefRules.BEFORE_WINDOW_MIN + 1), 0, false, true))
        assertEquals(BriefState.AFTER, WorkBriefRules.stateOf(next(400), 1, false, true))
    }

    @Test fun withNoMeetingCloseTheStateFollowsWhatIsThere() {
        assertEquals(BriefState.AFTER, WorkBriefRules.stateOf(free, 1, false, true))
        assertEquals(BriefState.BETWEEN, WorkBriefRules.stateOf(free, 0, false, true))
        assertEquals(BriefState.CLEAR, WorkBriefRules.stateOf(free, 0, false, false))
        assertEquals(BriefState.FIRST_DAY, WorkBriefRules.stateOf(free, 0, true, false))
    }

    @Test fun linesPutLateFirstThenDecisionsThenTodayThenLateFromOthers() {
        val lines = WorkBriefRules.lines(
            owe = listOf(task("t2", "Estimate"), task("t1", "Send the quote", overdue = true)),
            owed = listOf(task("w1", "Signed contract", overdue = true), task("w2", "Logo files")),
            needs = listOf(need("d1", "Decision needed", "Annual pricing only?"), need("r1", "To review", "Acme kickoff"))
        )
        assertEquals(listOf("o-t1", "d-d1", "o-t2", "w-w1"), lines.map { it.key })
        assertEquals(listOf("You owe", "Decide", "You owe", "Chase"), lines.map { it.kind })
        assertEquals(listOf(true, false, false, true), lines.map { it.late })
        lines[1].onOpen()
        assertEquals(listOf("d1"), opened)
    }

    @Test fun beforeAMeetingTheFolderIsStampedOnlyWhenItHoldsSomething() {
        val full = WorkBriefRules.build(model(next(20), tasks = listOf(task("t1", "Send the quote", overdue = true), task("t2", "Estimate")), projects = listOf(atlas)))
        assertEquals(BriefState.BEFORE, full.state)
        assertEquals("Acme design review", full.title)
        assertEquals("Before · in 20 min", full.tab)
        assertTrue(full.ready)
        assertEquals("Acme design review is in 20 min. Two things to walk in with.", full.sentence)
        assertEquals(20, full.minutesToGo)
        full.primary.onClick(); assertEquals(1, prepared)
        full.secondary!!.onClick(); assertEquals(1, recorded)

        val empty = WorkBriefRules.build(model(next(20)))
        assertFalse(empty.ready)
        assertTrue(empty.lines.isEmpty())
        assertEquals("Acme design review is in 20 min. Nothing is owed or waiting, so you can walk in clear.", empty.sentence)
    }

    @Test fun theFolderShowsThreeLinesAndCountsTheRest() {
        val brief = WorkBriefRules.build(model(next(20), tasks = (1..5).map { task("t$it", "Task $it") }))
        assertEquals(3, brief.lines.size)
        assertEquals(2, brief.more)
        assertEquals("Acme design review is in 20 min. Five things to walk in with.", brief.sentence)
    }

    @Test fun betweenMeetingsTheFolderIsTheProjectInHand() {
        val brief = WorkBriefRules.build(model(free, projects = listOf(atlas, WorkHomeLink("b", "Hiring", null) {})))
        assertEquals(BriefState.BETWEEN, brief.state)
        assertEquals("Atlas", brief.title)
        assertEquals("Between meetings", brief.tab)
        assertEquals("Atlas is the project in hand. Nothing is pressing. Hand me what you have been working on and I will file it.", brief.sentence)
        assertEquals("Open Atlas", brief.primary.label)
        brief.primary.onClick(); assertEquals(listOf("atlas"), opened)
        assertEquals("Hand Zuri something", brief.secondary!!.label)
        brief.secondary!!.onClick(); assertEquals(listOf<String?>("atlas"), pasted)
        assertFalse(brief.ready)
        assertNull(brief.minutesToGo)
    }

    @Test fun betweenMeetingsALaterMeetingIsNamedButDoesNotTakeTheFolder() {
        val brief = WorkBriefRules.build(model(next(300), tasks = listOf(task("t1", "Send the quote", overdue = true)), projects = listOf(atlas)))
        assertEquals(BriefState.BETWEEN, brief.state)
        assertEquals("Atlas is the project in hand. Acme design review is in 300 min. One thing needs you.", brief.sentence)
    }

    @Test fun afterAMeetingTheOneButtonWrapsItUp() {
        val brief = WorkBriefRules.build(model(free, tasks = listOf(task("t1", "Send the quote")), projects = listOf(atlas), toReview = 2))
        assertEquals(BriefState.AFTER, brief.state)
        assertEquals("2 meetings to wrap up", brief.title)
        assertEquals("Two meetings are recorded and ready to wrap up. Nothing is filed until you confirm it.", brief.sentence)
        assertTrue(brief.lines.isEmpty())
        assertNull(brief.secondary)
        brief.primary.onClick(); assertEquals(1, reviewed)
    }

    @Test fun aFirstDayHasNoFiguresAndTwoHonestWaysIn() {
        val brief = WorkBriefRules.build(model(WorkNow.Free(null, { recorded++ }, {}), firstDay = true))
        assertEquals(BriefState.FIRST_DAY, brief.state)
        assertTrue(brief.lines.isEmpty())
        assertFalse(brief.sentence.any { it.isDigit() })
        assertEquals("Record a conversation", brief.primary.label)
        brief.primary.onClick(); assertEquals(1, recorded)
        assertEquals("Paste something", brief.secondary!!.label)
        brief.secondary!!.onClick(); assertEquals(listOf<String?>(null), pasted)
    }

    @Test fun aClearDaySaysWhatTheDayHeld() {
        val brief = WorkBriefRules.build(model(free))
        assertEquals(BriefState.CLEAR, brief.state)
        assertEquals("2 meetings earlier today. Nothing else is on the calendar.", brief.sentence)
    }

    @Test fun theBarHasFourPlacesAndPromisesHoldsTasksAndDecisions() {
        assertEquals(listOf("pulse", "projects", "tasks", "notes"), WorkBar.PLACES.map { it.barKey })
        assertEquals(listOf("Today", "Projects", "Promises", "Notes"), WorkBar.PLACES.map { WorkBar.label(it) })
        assertEquals("tasks", WorkBar.selectedKey(WorkSegment.TASKS))
        assertEquals("tasks", WorkBar.selectedKey(WorkSegment.DECISIONS))
        assertEquals("pulse", WorkBar.selectedKey(WorkSegment.PULSE))
        assertNull(WorkBar.selectedKey(WorkSegment.CALENDAR))
    }
}
