package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.craftflowtechnologies.meetingmind.core.ui.work.RibbonBlock
import com.craftflowtechnologies.meetingmind.core.work.WeekTotals
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.feature.work.alive.SkyTower
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveRise
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.time.DayOfWeek
import java.time.Instant
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkByte
import com.craftflowtechnologies.meetingmind.feature.work.home.BookMeetingLink
import com.craftflowtechnologies.meetingmind.feature.work.home.DropItInBar
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkBytesSection
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkByteViewer
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkHomeStats
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkSkylineHeader
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkStatChips
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import java.time.LocalTime
import java.time.ZoneId

/**
 * The Work page's Today pane, drawn as the skyline home. Top to bottom:
 *  1. The sky: the day's meetings as towers, the top row (search, Inbox, menus), a greeting and Zuri's line.
 *  2. The moment card, chosen from real state: Up next, Live, to check after meetings, Friday afternoon, or the start.
 *  3. Promises: what you owe, and what is owed to you, each row with its tick, and Nudge for the late ones.
 *  4. Needs you: the ranked needs as cards that can be swiped away for this session. The verb still does the action.
 *  5. The Inbox tray, when anything waits to be filed.
 *  6. Projects, People, Recent recordings, and the Ask card.
 * An empty part draws nothing. MM tokens only.
 */
internal class WorkHomeModel(
    val now: WorkNow,
    val needs: List<PulseNeed>,
    val needsTotal: Int,
    /** You owe: due today or overdue, most urgent first. */
    val tasks: List<WorkHomeTask>,
    val tasksTotal: Int,
    /** "Waiting on 3 people" or null when nobody owes anything. */
    val waitingLine: String?,
    val onAllTasks: () -> Unit,
    val onWaiting: () -> Unit,
    val projectsTitle: String,
    val projects: List<WorkHomeLink>,
    val onAllProjects: () -> Unit,
    val peopleTitle: String,
    val people: List<WorkHomeLink>,
    val onAllPeople: () -> Unit,
    val onAsk: () -> Unit,
    /** Today's meetings as towers on the sky, and the minute of the day now. */
    val towers: List<SkyTower> = emptyList(),
    val nowMin: Int = 0,
    /** Owed to you: tasks other people owe, late ones first. */
    val owed: List<WorkHomeTask> = emptyList(),
    val owedTotal: Int = 0,
    /** The work week in figures (meetings, promises kept, decisions), for the Friday card; null until read. */
    val week: WeekTotals? = null,
    val inboxCount: Int = 0,
    val onInbox: () -> Unit = {},
    /** Recordings whose tasks and decisions nobody has checked, and the Wrap-up of the first of them. */
    val toReviewCount: Int = 0,
    val onReview: () -> Unit = {},
    val fridayAfternoon: Boolean = false,
    val onWeeklyReview: () -> Unit = {},
    /** Nothing yet at all: no meetings, recordings, tasks or projects. */
    val firstDay: Boolean = false,
    /** The date for the top row, e.g. "Thu 3 Dec". */
    val dateLabel: String = ""
)

/** The Now card: the next meeting today, or nothing left on the calendar. */
internal sealed interface WorkNow {
    class Next(
        /** "In 20 min", "Now", "At 14:00". */
        val whenLabel: String,
        val title: String,
        /** "With Sarah, Tom" or the place; null when neither is known. */
        val withLine: String?,
        val blocks: List<RibbonBlock>,
        val now: LocalTime?,
        /** "Then: Design review · 15:00", the meeting after this one, or null. */
        val thenLine: String?,
        val onRecord: () -> Unit,
        val onPrepare: () -> Unit,
        /** It is happening now. */
        val live: Boolean = false,
        /** Minutes until it starts, for the time ring; null once it is live. */
        val minutesToGo: Int? = null,
        /** The project this meeting belongs to, matched by name from its title; null when none matches. */
        val projectName: String? = null
    ) : WorkNow

    /** Nothing more on the calendar today. [doneLine] says what the day held ("2 meetings earlier today"). */
    class Free(val doneLine: String?, val onRecord: () -> Unit, val onWrite: () -> Unit) : WorkNow
}

/** One task row: its check completes it; the row opens it. [onNudge] is set for a late promise someone owes you. */
internal class WorkHomeTask(
    val id: String,
    val title: String,
    val line: String,
    val overdue: Boolean,
    val onToggle: () -> Unit,
    val onOpen: () -> Unit,
    val onNudge: (() -> Unit)? = null
)

/** A project or a person on the home: a name, one line, and where it opens. */
internal class WorkHomeLink(val id: String, val name: String, val line: String?, val onOpen: () -> Unit)

/** Which card the Today page's moment shows. */
internal enum class HomeMoment { LIVE, UP_NEXT, REVIEW, FRIDAY, START, FREE }

/** The two sides of Promises. */
internal enum class PromiseSide { YOU_OWE, OWED_TO_YOU }

/** The rules behind the home, as plain functions so they are unit-tested on the JVM. */
internal object WorkHomeRules {
    /** Most task rows the home lists before "All". */
    const val TASKS_SHOWN = 4
    const val PROJECTS_SHOWN = 4
    const val PEOPLE_SHOWN = 8
    const val NEEDS_SHOWN = 4

    /** The Needs-you key of the Inbox need. The Inbox tray draws it, so the needs list leaves it out. */
    const val INBOX_NEED_KEY = "inbox"

    /** The tasks the home lists: overdue first, then due today, earliest first. Tasks with no date, or due later, wait in Tasks. */
    fun todayTasks(mine: List<WorkTask>, now: Long, endOfToday: Long): List<WorkTask> =
        mine.asSequence()
            .filter { !it.done && it.dueAt != null && it.dueAt < endOfToday }
            .sortedWith(compareBy<WorkTask>({ !it.isOverdue(now) }, { it.dueAt }))
            .toList()

    /** "Waiting on Sarah", "Waiting on 3 people", or null. Counts people, not tasks; a task with no owner counts once. */
    fun waitingLine(waiting: List<WorkTask>): String? {
        if (waiting.isEmpty()) return null
        val names = waiting.map { it.ownerName?.trim()?.takeIf { n -> n.isNotEmpty() } ?: "\u0000${it.id}" }.distinct()
        val one = names.singleOrNull()
        return if (one != null && !one.startsWith("\u0000")) "Waiting on $one" else "Waiting on ${names.size} " + if (names.size == 1) "person" else "people"
    }

    /** What the Free card says about the day so far, or null before the first meeting. */
    fun doneLine(meetingsEnded: Int): String? = when {
        meetingsEnded <= 0 -> null
        meetingsEnded == 1 -> "1 meeting earlier today"
        else -> "$meetingsEnded meetings earlier today"
    }

    /**
     * The moment the Today card shows, from real state, in this order: a meeting live now; the next meeting; meetings
     * with recordings to check; Friday afternoon; a first day with nothing in it; otherwise a free day.
     */
    fun momentOf(now: WorkNow, toReviewCount: Int, fridayAfternoon: Boolean, firstDay: Boolean): HomeMoment = when {
        now is WorkNow.Next && now.live -> HomeMoment.LIVE
        now is WorkNow.Next -> HomeMoment.UP_NEXT
        toReviewCount > 0 -> HomeMoment.REVIEW
        fridayAfternoon -> HomeMoment.FRIDAY
        firstDay -> HomeMoment.START
        else -> HomeMoment.FREE
    }

    /** Friday from noon on, in the zone given. */
    fun isFridayAfternoon(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val t = Instant.ofEpochMilli(nowMs).atZone(zone)
        return t.dayOfWeek == DayOfWeek.FRIDAY && t.hour >= 12
    }

    /** The greeting over the sky, by the minute of the day. A first day is a welcome. */
    fun greeting(minuteOfDay: Int, firstDay: Boolean): String = when {
        firstDay -> "Welcome to Work."
        minuteOfDay < 12 * 60 -> "Good morning."
        minuteOfDay < 18 * 60 -> "Good afternoon."
        else -> "Good evening."
    }

    /** Zuri's line for the moment. It names only what the data holds. */
    fun zuriLine(moment: HomeMoment, now: WorkNow, toReviewCount: Int): String = when (moment) {
        HomeMoment.LIVE -> (now as? WorkNow.Next)?.let { "${it.title} has started. Shall I take notes as we go?" } ?: ""
        HomeMoment.UP_NEXT -> (now as? WorkNow.Next)?.let { "Next up is ${it.title}, ${it.whenLabel.lowercase()}." } ?: ""
        HomeMoment.REVIEW -> if (toReviewCount == 1) "One meeting is ready to check. Wrap it up when you have a minute."
            else "$toReviewCount meetings are ready to check. Wrap them up when you have a minute."
        HomeMoment.FRIDAY -> "Your week is ready to review."
        HomeMoment.START -> "Record one conversation and this city starts to build."
        HomeMoment.FREE -> (now as? WorkNow.Free)?.doneLine?.let { "$it. Nothing else is on the calendar." } ?: "Nothing else is on the calendar today."
    }

    /** A tower's time as "9:30–10:15", for the tooltip. */
    fun towerTime(startMin: Int, endMin: Int): String = "${clock(startMin)}–${clock(endMin)}"

    private fun clock(m: Int): String = "%d:%02d".format(m / 60, m % 60)
}

/** What the home's skyline, Bytes, meeting card and drop bar do. The screen supplies them; the defaults do nothing. */
internal class WorkHomeActions(
    val onOpenTower: (String) -> Unit = {},
    val onByte: (WorkByte) -> Unit = {},
    val onBookMeeting: () -> Unit = {},
    val onDropItIn: () -> Unit = {}
)

@Composable
internal fun WorkHomePane(
    model: WorkHomeModel,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    /** Whether there is anything recent; false leaves the section out, so no empty gap is left. */
    hasRecent: Boolean = false,
    /** The top row drawn on the sky: search, Inbox and the menus. */
    topBar: @Composable () -> Unit = {},
    /** The project skyline, streak, momentum and Bytes. Empty until the home's figures load. */
    stats: WorkHomeStats = WorkHomeStats(),
    actions: WorkHomeActions = WorkHomeActions(),
    /** The Recent section, drawn by the shared card. */
    recent: @Composable () -> Unit = {}
) {
    val moment = WorkHomeRules.momentOf(model.now, model.toReviewCount, model.fridayAfternoon, model.firstDay)
    // Needs swiped away stay away for this session only; nothing is saved.
    var dismissed by remember { mutableStateOf(emptySet<String>()) }
    var side by remember { mutableStateOf(PromiseSide.YOU_OWE) }
    val needs = model.needs.filter { it.key != WorkHomeRules.INBOX_NEED_KEY && it.key !in dismissed }
    // Bytes stand in for the Needs-you list; "See all" brings the list back. With no Bytes it shows as before.
    var needsOpen by rememberSaveable { mutableStateOf(false) }
    var viewing by rememberSaveable { mutableIntStateOf(-1) }
    val showNeeds = needs.isNotEmpty() && (stats.bytes.isEmpty() || needsOpen)
    val gutter = Modifier.fillMaxWidth().padding(horizontal = MM.space.l)

    LazyColumn(
        modifier.fillMaxSize().testTag("work_home_list"), state = listState,
        contentPadding = PaddingValues(bottom = MM.space.xxl),
        verticalArrangement = Arrangement.spacedBy(MM.space.l)
    ) {
        item(key = "sky") {
            AliveTodaySky(
                towers = model.towers, nowMin = model.nowMin,
                greeting = WorkHomeRules.greeting(model.nowMin, model.firstDay),
                zuriLine = WorkHomeRules.zuriLine(moment, model.now, model.toReviewCount),
                topBar = topBar
            )
        }
        item(key = "moment") {
            Column(gutter.aliveRise(0)) {
                AliveTodayMoment(
                    moment = moment, now = model.now,
                    toReviewCount = model.toReviewCount, onReview = model.onReview,
                    week = model.week,
                    onWeeklyReview = model.onWeeklyReview
                )
                BookMeetingLink(actions.onBookMeeting, Modifier.padding(top = MM.space.xs))
            }
        }
        item(key = "promises") {
            Column(gutter.aliveRise(1)) {
                PromisesCard(
                    side = side, onSide = { side = it },
                    owe = model.tasks, oweTotal = model.tasksTotal, onAllTasks = model.onAllTasks,
                    owed = model.owed, owedTotal = model.owedTotal, waitingLine = model.waitingLine, onWaiting = model.onWaiting
                )
            }
        }
        if (stats.bytes.isNotEmpty()) item(key = "bytes") {
            Column(gutter.aliveRise(1)) {
                WorkBytesSection(
                    stats.bytes, onOpen = { viewing = it },
                    actionLabel = if (needsOpen) "Hide" else "See all",
                    onAction = { needsOpen = !needsOpen }
                )
            }
        }
        if (showNeeds) item(key = "needs") {
            Column(gutter.aliveRise(2)) {
                NeedsSection(needs = needs, total = model.needsTotal, onDismiss = { key -> dismissed = dismissed + key })
            }
        }
        if (stats.towers.isNotEmpty()) item(key = "skyline") {
            Column(gutter.aliveRise(1)) { WorkSkylineHeader(stats.towers, actions.onOpenTower) }
        }
        if (stats.loaded) item(key = "chips") {
            Column(gutter.aliveRise(1)) { WorkStatChips(stats.streak, stats.momentum) }
        }
        if (model.inboxCount > 0) item(key = "inbox") {
            Column(gutter.aliveRise(3)) { InboxTray(count = model.inboxCount, onOpen = model.onInbox) }
        }
        if (model.projects.isNotEmpty()) item(key = "projects") {
            ProjectsStrip(title = model.projectsTitle, projects = model.projects, onAll = model.onAllProjects)
        }
        if (model.people.isNotEmpty()) item(key = "people") {
            PeopleStrip(title = model.peopleTitle, people = model.people, onAll = model.onAllPeople)
        }
        if (hasRecent) item(key = "recent") {
            Column(gutter.aliveRise(4)) { recent() }
        }
        item(key = "drop") {
            Column(gutter.aliveRise(5)) { DropItInBar(actions.onDropItIn) }
        }
        item(key = "ask") {
            Column(gutter.aliveRise(5)) { AskCard(onAsk = model.onAsk) }
        }
    }
    if (viewing >= 0 && stats.bytes.isNotEmpty()) {
        WorkByteViewer(
            bytes = stats.bytes, startIndex = viewing,
            onAction = { byte -> viewing = -1; actions.onByte(byte) },
            onClose = { viewing = -1 }
        )
    }
}
