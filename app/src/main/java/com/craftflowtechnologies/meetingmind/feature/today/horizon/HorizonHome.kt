package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.calendar.UpNext
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayKind
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayWhen
import com.craftflowtechnologies.meetingmind.core.identity.Avatar
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppLook
import com.craftflowtechnologies.meetingmind.core.identity.LookAndFeel
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.timeline.DeepTarget
import com.craftflowtechnologies.meetingmind.core.timeline.Greetings
import com.craftflowtechnologies.meetingmind.core.timeline.ItemKind
import com.craftflowtechnologies.meetingmind.core.timeline.SkyPhase
import com.craftflowtechnologies.meetingmind.core.timeline.TimeOfDaySky
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineDays
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineItem
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineLayer
import com.craftflowtechnologies.meetingmind.core.ui.AppBottomNavigationBar
import com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination
import com.craftflowtechnologies.meetingmind.core.ui.EntryPoints
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.displayName
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionVisible
import com.craftflowtechnologies.meetingmind.feature.companionplay.CompanionPlayViewModel
import com.craftflowtechnologies.meetingmind.feature.companionplay.CompanionStage
import com.craftflowtechnologies.meetingmind.feature.importing.LocalYouTubeSheet
import com.craftflowtechnologies.meetingmind.feature.tasks.TasksViewModel
import com.craftflowtechnologies.meetingmind.feature.tasks.describeDue
import com.craftflowtechnologies.meetingmind.feature.today.CalendarSection
import com.craftflowtechnologies.meetingmind.feature.today.CalendarView
import com.craftflowtechnologies.meetingmind.feature.today.LayersSheet
import com.craftflowtechnologies.meetingmind.feature.today.QuickActions
import com.craftflowtechnologies.meetingmind.feature.today.StoryRings
import com.craftflowtechnologies.meetingmind.feature.today.TodayViewModel
import com.craftflowtechnologies.meetingmind.feature.today.UpNextTile
import com.craftflowtechnologies.meetingmind.feature.today.calendarSection
import com.craftflowtechnologies.meetingmind.feature.today.companion.HomeCompanionViewModel
import com.craftflowtechnologies.meetingmind.feature.today.companion.HomeNudges
import com.craftflowtechnologies.meetingmind.feature.today.companion.NudgeAction
import com.craftflowtechnologies.meetingmind.feature.today.companion.NudgeKind
import com.craftflowtechnologies.meetingmind.feature.today.devotionalStoryCards
import com.craftflowtechnologies.meetingmind.feature.today.home.CirclesCard
import com.craftflowtechnologies.meetingmind.feature.today.home.FaithSection
import com.craftflowtechnologies.meetingmind.feature.today.home.HomeCircles
import com.craftflowtechnologies.meetingmind.feature.today.home.StoryCards
import com.craftflowtechnologies.meetingmind.feature.today.home.faithBentoData
import com.craftflowtechnologies.meetingmind.feature.today.home.rememberPersonalGlanceLine
import com.craftflowtechnologies.meetingmind.feature.today.home.rememberSpaceCounts
import com.craftflowtechnologies.meetingmind.feature.today.timeFormat
import com.craftflowtechnologies.meetingmind.feature.today.timeLabel
import com.craftflowtechnologies.meetingmind.feature.work.noteTimeLabel
import com.craftflowtechnologies.meetingmind.feature.work.previewOf
import com.craftflowtechnologies.meetingmind.ui.theme.FirstLightColors
import com.craftflowtechnologies.meetingmind.ui.theme.HomeSection
import com.craftflowtechnologies.meetingmind.ui.theme.HorizonColors
import com.craftflowtechnologies.meetingmind.ui.theme.LocalAppearance
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------------------------
// The Horizon home, the default home (founder, 2026-12-02; design: canvas "MeetingMind: Today
// home, reimagined"; the hero and the order below it: design/home-first-light).
//
// The page opens on the First Light hero: the sky for this hour and theme, one headline, the one
// sentence that matters now and the action it needs, with the companion inside the light. Someone
// new gets what the app is for, three reasons and the other ways to begin. Everyone else gets Up
// next (or, after dark, Close the day), today's thread, Needs you, a line from their own notes with
// the companion's plays, their recent notes, the space portals, Stories, the Faith tiles, Circles,
// the week, and the calendar in five views. One orb captures; the companion's stage is one tap away.
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HorizonHome(
    viewModel: TodayViewModel,
    onOpenNote: (String) -> Unit,
    onOpenProcessing: (String) -> Unit,
    onRecord: () -> Unit,
    onRecordType: (RecordingType) -> Unit,
    onRecordEvent: (noteId: String, type: RecordingType, title: String, speakers: Int?) -> Unit,
    onSearch: () -> Unit,
    onNavigateBottomNav: (BottomNavDestination) -> Unit,
    onOpenDevotional: () -> Unit = {},
    onOpenStories: (com.craftflowtechnologies.meetingmind.feature.stories.StoryKind?) -> Unit = {},
    onOpenFaith: () -> Unit = {},
    onOpenPersonal: () -> Unit = {},
    onOpenWork: () -> Unit = {},
    onOpenStudy: () -> Unit = {},
    onOpenLearn: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onOpenCircles: () -> Unit = {},
    homeCircles: HomeCircles = HomeCircles.Loading,
    onOpenCircle: (String) -> Unit = {},
    onStartCircle: () -> Unit = {},
    onRetryCircles: () -> Unit = {},
    onOpenPrayer: () -> Unit = {},
    onOpenWord: () -> Unit = {},
    onOpenTestimonies: () -> Unit = {},
    onShare: (com.craftflowtechnologies.meetingmind.feature.share.ShareRequest) -> Unit = {},
    onNewNote: () -> Unit = {},
    onImport: () -> Unit = {},
    tourEnabled: Boolean = false,
    /** The local-AI home guide, the same slot every home style shows (feature/phoneai). */
    phoneAiGuide: @Composable () -> Unit = {}
) {
    val identity by viewModel.identity.collectAsState()
    val devotional by viewModel.devotional.collectAsState()
    val storyKinds by viewModel.stories.collectAsState()
    val view by viewModel.view.collectAsState()
    val items by viewModel.items.collectAsState()
    val riverPage by viewModel.river.collectAsState()
    val selectedDay by viewModel.selectedDay.collectAsState()
    val activity by viewModel.activity.collectAsState()
    val memories by viewModel.memories.collectAsState()
    val upNext by viewModel.upNext.collectAsState()
    val weekReview by viewModel.weekReview.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val contextLine by viewModel.contextLine.collectAsState()
    val jobs by viewModel.activeJobs.collectAsState()
    val layers by viewModel.layers.collectAsState()
    val calendarOn by viewModel.calendarOn.collectAsState()
    val now by viewModel.now.collectAsState()
    val entitlements by com.craftflowtechnologies.meetingmind.core.billing.Billing.gateway.entitlements.collectAsState()
    val todayItems by viewModel.today.collectAsState()
    val recentNotes by viewModel.recentNotes.collectAsState()
    val tasksVm: TasksViewModel = viewModel()
    val tasks by tasksVm.tasks.collectAsState()
    val (tasksDue, learnDue) = rememberSpaceCounts()
    val personalLine = rememberPersonalGlanceLine()
    val appearance = LocalAppearance.current
    val look = LocalAppLook.current
    val colors = MM.colors
    val youTube = LocalYouTubeSheet.current
    val appMenu = com.craftflowtechnologies.meetingmind.core.navigation.LocalAppMenu.current
    val scope = rememberCoroutineScope()
    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) viewModel.setCalendarEnabled(true) }

    // What the companion has to say right now: the same nudges as every home's companion line.
    val companionShown = rememberCompanionVisible(CompanionPage.HOME)
    val companionVm: HomeCompanionViewModel = viewModel()
    LaunchedEffect(Unit) { companionVm.refresh() }
    val facts by companionVm.facts.collectAsState()
    val companionSettings by rememberCompanionSettings()
    val companionName = companionSettings.form?.let { companionSettings.displayName(it) }
    var nudgeVersion by remember { mutableIntStateOf(0) }
    val nudge = remember(facts, companionName, nudgeVersion) {
        val f = facts
        if (f == null || companionName == null) null
        else HomeNudges.pick(f.copy(companionName = companionName, space = null, firstRun = true, canSearch = true, canOpenRecording = true), companionVm::seen)
    }
    LaunchedEffect(nudge?.key) { nudge?.let(companionVm::shown) }

    // Refresh each minute while Home is showing.
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); viewModel.tick() } }

    val listState = rememberLazyListState()
    val revealed = remember { HashSet<String>() }
    var quick by remember { mutableStateOf<TimelineItem?>(null) }
    var showLayers by remember { mutableStateOf(false) }
    var showJump by remember { mutableStateOf(false) }
    // The list index of the calendar's first item, recorded while the list is built, so "See the day" can scroll to it.
    val calendarIndex = remember { intArrayOf(-1) }
    fun showCalendar(v: CalendarView) {
        viewModel.setView(v)
        val i = calendarIndex[0]
        if (i >= 0) scope.launch { listState.animateScrollToItem(i) }
    }

    fun openEvent(e: CalendarEvent) = viewModel.noteForEvent(e) { id, _ -> onOpenNote(id) }
    fun recordEvent(e: CalendarEvent) = viewModel.noteForEvent(e) { id, type -> onRecordEvent(id, type, e.title, UpNext.speakerCount(e)) }
    fun open(item: TimelineItem) = when (val t = item.target) {
        is DeepTarget.Note -> onOpenNote(t.noteId)
        is DeepTarget.Recording -> onOpenProcessing(t.meetingId)
        is DeepTarget.Event -> openEvent(t.event)
    }

    val fmt = timeFormat()
    val clock = remember(now / 60_000) { Calendar.getInstance().apply { timeInMillis = now } }
    val hour = clock.get(Calendar.HOUR_OF_DAY)
    val minute = clock.get(Calendar.MINUTE)
    val phase = remember(hour, minute) { TimeOfDaySky.at(hour, minute).phase }
    val showsFaith = identity.showsFaith

    // Today's captures (not events) that have happened: the night's stars and the "close the day" lines.
    val captured = remember(todayItems, now / 60_000) { todayItems.filter { it.kind != ItemKind.EVENT && it.start <= now }.takeLast(6) }

    val isNew = facts?.isNew == true
    val dateLine = SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(now)) + " · " + fmt.format(Date(now))
    val recordLabel = EntryPoints.everydayRecord.label

    // The companion's stage, and today's line from the person's own notes.
    val playVm: CompanionPlayViewModel = viewModel()
    val spark by playVm.spark.collectAsState()
    var stage by remember { mutableStateOf<StageRequest?>(null) }
    val stageForm = companionSettings.form.takeIf { companionShown }

    // Today's events and captures, as stops on the day's thread.
    val stops = todayItems.filter { !it.allDay }.take(8).map { item ->
        HorizonStop(item.id, fmt.format(Date(item.start)), item.title, Color(item.accent), past = item.start <= now) { open(item) }
    }

    val upNextCard: HorizonUpNext? = when (val u = upNext) {
        is UpNextTile.Event -> {
            val e = u.event
            val minutes = ((e.begin - now) / 60_000).toInt()
            val (num, unit) = HorizonText.countdown(minutes)
            val color = e.color?.let { Color(it) } ?: HorizonColors.Work
            HorizonUpNext(
                eyebrow = "Up next · " + UpNext.whenLabel(e, now, fmt),
                title = e.title,
                meta = listOfNotNull(
                    fmt.format(Date(e.begin)) + "–" + fmt.format(Date(e.end)),
                    e.location?.takeIf { it.isNotBlank() },
                    e.otherPeople.takeIf { it.isNotEmpty() }?.let { if (it.size <= 2) it.joinToString() else "${it.first()} +${it.size - 1}" }
                ).joinToString(" · "),
                memory = u.prep?.let { p -> "Last time: ${p.lastTitle ?: "with " + p.sharedPeople.joinToString()}" },
                countNumber = num, countUnit = unit, progress = HorizonText.ringProgress(minutes), color = color,
                primaryLabel = EntryPoints.everydayRecord.label, onPrimary = { recordEvent(e) },
                secondaryLabel = EntryPoints.everydayPrepare.label,
                onSecondary = { if (u.prep?.lastNoteId != null && e.begin - now > 5 * 60_000) onOpenNote(u.prep.lastNoteId) else openEvent(e) },
                onClick = { openEvent(e) }
            )
        }
        is UpNextTile.Item -> {
            // As the design: a short count in the ring ("78 / min"), never a clock time squeezed into it.
            val minutes = ((u.item.start - now) / 60_000).toInt()
            val (num, unit) = if (minutes > 0) HorizonText.countdown(minutes) else HorizonText.clockParts(fmt.format(Date(u.item.start)))
            HorizonUpNext(
                eyebrow = if (minutes > 0) "Up next · " + fmt.format(Date(u.item.start)) else "Today · " + fmt.format(Date(u.item.start)),
                title = u.item.title, meta = u.item.subtitle, memory = null,
                countNumber = num, countUnit = unit, progress = if (minutes > 0) HorizonText.ringProgress(minutes) else 1f,
                color = Color(u.item.accent),
                primaryLabel = EntryPoints.everydayOpen.label, onPrimary = { open(u.item) }, onClick = { open(u.item) }
            )
        }
        UpNextTile.Nothing -> if (showsFaith) devotional?.devotional?.let { d ->
            HorizonUpNext(
                eyebrow = "Today's devotional", title = d.title, meta = d.scripture.firstOrNull()?.display(), memory = null,
                countNumber = "", countUnit = "", progress = 1f, color = HorizonColors.Faith,
                primaryLabel = "Read it", onPrimary = onOpenDevotional, onClick = onOpenDevotional
            )
        } else null
    }

    // After dark, with something captured today, the day closes instead of counting down.
    val closeDay: HorizonCloseDay? = if (phase == SkyPhase.NIGHT && captured.isNotEmpty()) HorizonCloseDay(
        eyebrow = "Today, in a few lines",
        title = HorizonText.lightsTitle(captured.size),
        lines = captured.takeLast(3).map { item ->
            HorizonDayLine(item.layer.label, HorizonText.short(item.summary ?: item.subtitle ?: item.title, 90), HorizonText.nightColor(item.layer))
        },
        primaryLabel = "Plan tomorrow",
        onPrimary = { viewModel.planNote(TimelineDays.addDays(TimelineDays.startOfDay(now), 1), onOpenNote) },
        secondaryLabel = "See the day",
        onSecondary = { viewModel.goToday(); showCalendar(CalendarView.DAY) }
    ) else null

    // What the hero could say, most pressing first. It says the first; the rest have their own places below.
    val lines = buildList {
        fun nudgeLine(n: com.craftflowtechnologies.meetingmind.feature.today.companion.HomeNudge) = HorizonLine(
            n.key, n.text, n.actionLabel,
            n.action?.let { a ->
                {
                    when (a) {
                        NudgeAction.Record -> onRecord()
                        NudgeAction.YouTube -> youTube.open()
                        NudgeAction.Search -> onSearch()
                        is NudgeAction.OpenNote -> onOpenNote(a.noteId)
                        is NudgeAction.OpenRecording -> onOpenProcessing(a.meetingId)
                    }
                    if (n.kind != NudgeKind.PROCESSING) { companionVm.done(n); nudgeVersion++ }
                }
            },
            records = n.action == NudgeAction.Record
        )
        val event = (upNext as? UpNextTile.Event)
        nudge?.takeIf { it.kind == NudgeKind.NOTE_READY }?.let { add(nudgeLine(it)) }
        event?.let { u ->
            val minutes = ((u.event.begin - now) / 60_000).toInt()
            if (minutes in -10..15) add(HorizonLine(
                "soon:${u.event.key}", HorizonText.soonLine(HorizonText.short(u.event.title, 40), minutes),
                recordLabel, { recordEvent(u.event) }, records = true
            ))
        }
        nudge?.takeIf { it.kind == NudgeKind.PROCESSING || it.kind == NudgeKind.WELCOME_BACK }?.let { add(nudgeLine(it)) }
        event?.let { u ->
            val p = u.prep
            if (p?.lastNoteId != null) add(HorizonLine(
                "prep:${u.event.key}",
                "${HorizonText.short(u.event.title, 40)} is ${UpNext.whenLabel(u.event, now, fmt).lowercase(Locale.getDefault())}. Last time: ${p.lastTitle ?: "with " + p.sharedPeople.joinToString()}.",
                EntryPoints.everydayPrepare.label,
                onCta = { onOpenNote(p.lastNoteId) }
            ))
        }
        nudge?.takeIf { it.kind == NudgeKind.TIP }?.let { add(nudgeLine(it)) }
        if (closeDay != null) add(HorizonLine("kept", HorizonText.keptLine(captured.size), closeDay.secondaryLabel, closeDay.onSecondary))
        val due = tasks.count { t -> !t.done && t.dueAt?.let { it <= TimelineDays.addDays(TimelineDays.startOfDay(now), 1) } == true }
        if (due > 0) add(HorizonLine("tasks", HorizonText.dueLine(due), "See tasks", onOpenTasks))
        if (showsFaith) devotional?.devotional?.let { d -> add(HorizonLine("devotional", "Today's reading is “${d.title}”.", "Read it", onOpenDevotional)) }
        if (isEmpty()) add(HorizonLine("quiet", HorizonText.QUIET_LINE))
    }

    val companionState = when {
        jobs.isNotEmpty() -> CompanionState.THINKING
        hour >= 22 || hour < 5 -> CompanionState.SLEEPY
        isNew -> CompanionState.CURIOUS
        else -> CompanionState.IDLE
    }
    // Until the facts are read, the hero says nothing it might have to take back a moment later.
    val lead = lines.firstOrNull().takeIf { facts != null }
    val hero = if (isNew) HorizonHeroModel(
        hour = hour, minute = minute, eyebrow = dateLine,
        headline = HorizonText.FIRST_HEADLINE, lead = HorizonText.FIRST_LEAD, leadIsVoice = false,
        primaryLabel = recordLabel, primaryRecords = true, onPrimary = onRecord,
        companionLabel = companionName?.takeIf { stageForm != null }?.let { "Meet $it" },
        onCompanion = { stage = StageRequest(null) }, companionState = companionState
    ) else HorizonHeroModel(
        hour = hour, minute = minute, eyebrow = dateLine,
        headline = HorizonText.headline(hour, identity.firstName), lead = lead?.text, leadIsVoice = true,
        primaryLabel = lead?.cta ?: recordLabel, primaryRecords = lead?.cta == null || lead.records,
        onPrimary = lead?.onCta ?: onRecord,
        companionLabel = companionName?.takeIf { stageForm != null }?.let { "Talk to $it" },
        onCompanion = { stage = StageRequest(null) }, companionState = companionState
    )

    // Someone new: what makes the app different, and the other ways to begin.
    val reasons = HorizonText.reasons(companionName.takeIf { stageForm != null })
    val starts = listOf(
        HorizonStart("note", "Write a note", "Start with your own words.", onNewNote),
        HorizonStart("import", "Bring in a recording", "Audio you already have, turned into notes.", onImport)
    )

    // A real line from a real note, with the plays it can start. Only where the companion is shown.
    val sparkModel = spark?.takeIf { stageForm != null && !isNew }?.let { sp ->
        HorizonSpark(
            quote = sp.quote,
            source = HorizonText.short(sp.source.title, 36) + " · " + PlayWhen.chip(sp.source.at, now),
            onOpen = { onOpenNote(sp.source.noteId) },
            plays = listOf(
                "Surprise me" to { stage = StageRequest(PlayKind.SURPRISE) },
                "Quiz me" to { stage = StageRequest(PlayKind.QUIZ) },
                "Challenge me" to { stage = StageRequest(PlayKind.CHALLENGE) }
            )
        )
    }
    LaunchedEffect(recentNotes.firstOrNull()?.id, recentNotes.size) { playVm.refreshNotes() }

    val zone = ZoneId.systemDefault()
    val localToday = LocalDate.now()
    val needs = buildList {
        jobs.forEach { j ->
            add(HorizonNeed(
                key = "job-${j.id}", kind = HorizonNeedKind.PROCESSING, eyebrow = "Writing notes · ${j.progressPercent}%",
                title = j.meetingTitle.ifBlank { "Recording" }, sub = j.currentStep, color = colors.accent,
                progress = j.progressPercent / 100f, actionLabel = "Open", onAction = { onOpenProcessing(j.meetingId) },
                onClick = { onOpenProcessing(j.meetingId) }
            ))
        }
        tasks.filter { t -> !t.done && t.dueAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() <= localToday } == true }
            .sortedBy { it.dueAt }
            .forEach { t ->
                add(HorizonNeed(
                    key = "task-${t.id}", kind = HorizonNeedKind.TASK, eyebrow = t.dueAt?.let { describeDue(it) } ?: "Task",
                    title = t.title, sub = t.notes.takeIf { it.isNotBlank() }?.let { HorizonText.short(it, 100) },
                    color = HorizonText.spaceColor(t.space), actionLabel = "Done", onAction = { tasksVm.toggle(t) }, onClick = onOpenTasks
                ))
            }
        if (showsFaith) devotional?.let { dd ->
            val opened = dd.note.metadata[com.craftflowtechnologies.meetingmind.core.devotional.DevotionalNotes.META_OPENED] != null
            if (!opened) add(HorizonNeed(
                key = "devotional", kind = HorizonNeedKind.READING, eyebrow = "Today's reading",
                title = dd.devotional.title, sub = dd.devotional.scripture.firstOrNull()?.display(), color = HorizonColors.Faith,
                actionLabel = "Read", onAction = onOpenDevotional, onClick = onOpenDevotional
            ))
        }
    }

    val portals = buildList {
        val spaces = identity.spaces
        if (NotebookSpace.WORK in spaces) add(HorizonPortal(NotebookSpace.WORK, "Work",
            todayItems.firstOrNull { it.kind == ItemKind.EVENT && it.start >= now }?.let { "${fmt.format(Date(it.start))} · ${it.title}" } ?: "Meetings, people and projects", onOpenWork))
        if (NotebookSpace.LEARNING in spaces) add(HorizonPortal(NotebookSpace.LEARNING, "Learning",
            if (learnDue > 0) "$learnDue to review" else "Courses and lectures", onOpenLearn))
        if (NotebookSpace.FAITH in spaces) add(HorizonPortal(NotebookSpace.FAITH, "Faith",
            devotional?.devotional?.title ?: "Today's reading", onOpenFaith))
        if (NotebookSpace.PERSONAL in spaces) add(HorizonPortal(NotebookSpace.PERSONAL, "Personal",
            personalLine ?: "Your garden", onOpenPersonal))
        add(HorizonPortal(null, "Tasks", if (tasksDue > 0) "$tasksDue due today" else "All caught up", onOpenTasks))
    }

    val shelf = recentNotes.take(3).map { n ->
        val space = Workflows.space(n.workflow)
        HorizonNote(
            key = n.id, kind = space.displayName + " · " + n.workflow.displayName,
            title = n.title.ifBlank { n.workflow.displayName },
            line = previewOf(n.plainText, 90).ifBlank { null },
            meta = noteTimeLabel(n.eventDate ?: n.updatedAt, now),
            color = HorizonText.spaceColor(space.name),
            audio = n.metadata.keys.any { it.contains("meeting", ignoreCase = true) || it.contains("duration", ignoreCase = true) },
            onClick = { onOpenNote(n.id) }
        )
    }

    val memory = memories.firstOrNull()?.let { m -> HorizonMemory(m.subtitle ?: "On this day", m.title) { open(m) } }
    val week = weekReview?.takeIf { !it.isEmpty }?.let { w ->
        HorizonWeek(
            rings = listOf(
                (w.recordings / 5f).coerceIn(0f, 1f) to colors.accent,
                (w.notes / 10f).coerceIn(0f, 1f) to HorizonColors.Learning,
                (w.minutesRecorded / 240f).coerceIn(0f, 1f) to HorizonColors.Faith
            ),
            line = listOfNotNull(
                w.minutesRecorded.takeIf { it > 0 }?.let { HorizonText.minutes(it) + " captured" },
                w.recordings.takeIf { it > 0 }?.let { "$it recordings" },
                w.notes.takeIf { it > 0 }?.let { "$it notes" },
                w.answered.takeIf { it > 0 }?.let { "$it answered prayers" }
            ).joinToString(" · "),
            onClick = { showCalendar(CalendarView.WEEK) }
        )
    }

    val capture = HorizonCapture(onRecord = onRecord, onNote = onNewNote, onImport = onImport, onVideo = { youTube.open() })

    val density = LocalDensity.current
    val skyGonePx = with(density) { 300.dp.toPx() }
    val headerVisible by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            // A short fade (about 24 dp of scroll): a long one left the header half see-through over the text.
            else ((listState.firstVisibleItemScrollOffset - skyGonePx) / (skyGonePx * 0.08f)).coerceIn(0f, 1f)
        }
    }

    Box(Modifier.fillMaxSize().testTag("horizon_home")) {
        Scaffold(
            containerColor = colors.background,
            bottomBar = {
                // The orb is this home's capture button, so the bar leaves out its New action.
                AppBottomNavigationBar(
                    current = BottomNavDestination.HOME,
                    onNavigate = { if (it != BottomNavDestination.HOME) onNavigateBottomNav(it) },
                    showNewAction = false
                )
            }
        ) { padding ->
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()).testTag("horizon_list"),
                contentPadding = PaddingValues(bottom = 112.dp)
            ) {
                var index = 0
                item(key = "hero") {
                    // Edge to edge: the sky's own top colour runs up behind the status bar.
                    val skyTop = FirstLightColors.sky(phase, colors.isDark).top
                    Box(Modifier.fillMaxWidth().background(skyTop)) { HorizonHero(
                        modifier = Modifier.statusBarsPadding(),
                        model = hero,
                        scrollOffset = { if (listState.firstVisibleItemIndex > 0) Int.MAX_VALUE / 4 else listState.firstVisibleItemScrollOffset },
                        onSearch = onSearch,
                        // The full app menu, not a letter avatar (founder, 2026-12-03).
                        menu = { com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = null, tint = colors.ink) },
                        glow = { com.craftflowtechnologies.meetingmind.feature.aitime.GlowHeaderButton() }
                    ) }
                }; index++

                // Someone new: three reasons and the other ways to begin, before anything else asks for attention.
                if (isNew) {
                    item(key = "first_steps") { HorizonFirstSteps(reasons, starts, Modifier.padding(top = 4.dp, bottom = 8.dp)) }; index++
                }

                // The card under the ridge: the next event, or after dark, the day in a few lines.
                if (closeDay != null || upNextCard != null) {
                    item(key = "horizon_card") {
                        Box(Modifier.fillMaxWidth().padding(horizontal = HorizonMargin).padding(top = 4.dp)) {
                            if (closeDay != null) HorizonCloseDayCard(closeDay) else upNextCard?.let { HorizonUpNextCard(it) }
                        }
                    }; index++
                }

                // Today as one thread of times: what the lanterns on the old sky were.
                if (stops.isNotEmpty()) {
                    item(key = "thread") { HorizonDayThread(stops, Modifier.padding(top = 20.dp)) }; index++
                }

                // A free trial in its last two days, or a payment to fix: shown under the sky, above the rest of Home.
                item(key = "billing") {
                    HorizonBillingCard(entitlements, now, companionSettings.form, Modifier.padding(horizontal = HorizonMargin).padding(top = 12.dp))
                }; index++

                // Your phone's AI: the guide shows only when there is something to say (it draws nothing otherwise).
                item(key = "phone_ai") {
                    Box(Modifier.fillMaxWidth().padding(start = HorizonMargin, end = HorizonMargin, top = 4.dp)) { phoneAiGuide() }
                }; index++

                if (needs.isNotEmpty()) {
                    item(key = "needs") {
                        HorizonNeedsDeck(needs, Modifier.padding(horizontal = HorizonMargin).padding(top = 16.dp), onAll = onOpenTasks)
                    }; index++
                }

                // A line from the person's own notes, and the companion's plays.
                if (sparkModel != null) {
                    item(key = "spark") { HorizonSparkSection(sparkModel, Modifier.padding(top = 24.dp)) }; index++
                }

                if (shelf.isNotEmpty()) {
                    item(key = "shelf") { HorizonShelf(shelf, Modifier.padding(top = 24.dp), onAll = { onNavigateBottomNav(BottomNavDestination.NOTES) }) }; index++
                }

                item(key = "portals") { HorizonPortals(portals, Modifier.padding(top = 24.dp)) }; index++
                // Notes from a YouTube video, as on every home (founder, 2026-12-03).
                item(key = "youtube") {
                    androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = HorizonMargin).padding(top = 12.dp)) {
                        com.craftflowtechnologies.meetingmind.feature.importing.YouTubeClipboardBanner(Modifier.padding(bottom = 10.dp))
                        com.craftflowtechnologies.meetingmind.feature.importing.YouTubeHomeCard()
                    }
                }; index++

                // Stories: today's rings, and the three cards drawn from the devotional.
                val dev = devotional?.devotional
                if (appearance.shows(HomeSection.STORIES) && (storyKinds.isNotEmpty() || (dev != null && showsFaith))) {
                    item(key = "stories") {
                        Column(Modifier.padding(top = 24.dp)) {
                            HorizonSectionHeader("Stories", Modifier.padding(horizontal = HorizonMargin).padding(bottom = 12.dp))
                            if (storyKinds.isNotEmpty()) StoryRings(storyKinds, onOpenStories)
                            if (dev != null && showsFaith) StoryCards(devotionalStoryCards(dev, onOpenStories), onShareAll = { onOpenStories(null) }, modifier = Modifier.padding(top = 16.dp))
                        }
                    }; index++
                }

                // Faith: the streak, the devotional and prayer tiles, as on Today.
                if (showsFaith) {
                    item(key = "faith") {
                        Column(Modifier.padding(horizontal = HorizonMargin).padding(top = 24.dp)) {
                            HorizonSectionHeader("Faith", Modifier.padding(bottom = 14.dp), actionLabel = "Open", onAction = onOpenFaith)
                            FaithSection(faithBentoData(stats.weekCount, devotional), onOpenFaith, onOpenDevotional, onOpenPrayer, index = 0)
                        }
                    }; index++
                }

                item(key = "circles") {
                    Column(Modifier.padding(horizontal = HorizonMargin).padding(top = 24.dp)) {
                        CirclesCard(
                            circles = homeCircles, onOpenCircles = onOpenCircles, onOpenCircle = onOpenCircle,
                            onStartCircle = onStartCircle, onRetry = onRetryCircles
                        )
                    }
                }; index++

                if (memory != null || week != null) {
                    item(key = "week") { HorizonMemoryAndWeek(memory, week, Modifier.padding(horizontal = HorizonMargin).padding(top = 20.dp)) }; index++
                }

                // The map of your days: the calendar in five views, shared with Today.
                if (appearance.shows(HomeSection.TIMELINE)) {
                    item(key = "calendar_title") {
                        HorizonSectionHeader(
                            "Your calendar", Modifier.padding(horizontal = HorizonMargin).padding(top = 28.dp),
                            actionLabel = if (calendarOn == false) "Connect" else null,
                            onAction = if (calendarOn == false) ({ calendarPermission.launch(android.Manifest.permission.READ_CALENDAR) }) else null
                        )
                    }; index++
                    calendarIndex[0] = index
                    calendarSection(CalendarSection(
                        view = view, items = items, selectedDay = selectedDay, activity = activity, riverPage = riverPage, now = now,
                        revealed = revealed, accent = look.accent, topPadding = 4.dp,
                        onShift = { viewModel.shift(it) }, onToday = { viewModel.goToday() }, onJump = { showJump = true }, onLayers = { showLayers = true },
                        onView = { viewModel.setView(it) }, onSelect = { viewModel.select(it) }, onOpen = ::open, onQuick = { quick = it },
                        onPlan = { day -> viewModel.planNote(day, onOpenNote) }, onMore = { viewModel.loadMore() }
                    ))
                } else calendarIndex[0] = -1
            }
        }

        HorizonCompactHeader(
            title = "Today",
            subtitle = dateLine,
            visible = { headerVisible },
            onSearch = onSearch,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        HorizonCaptureLayer(capture, bottomPadding = 96.dp)
    }

    // Near the end of the Timeline, the next page loads by itself; its button stays as the fallback.
    if (view == CalendarView.RIVER) LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            listState.canScrollBackward && info.totalItemsCount > 0 && last >= info.totalItemsCount - 3
        }.collect { near -> if (near) viewModel.loadMore() }
    }

    // The companion's stage, over Home. Closing it keeps the conversation.
    stage?.let { request ->
        val form = stageForm
        if (form == null || companionName == null) stage = null
        else CompanionStage(
            form = form, companionName = companionName, userName = identity.firstName, startWith = request.startWith,
            onOpenNote = onOpenNote, onRecord = onRecord, onDismiss = { stage = null }, viewModel = playVm
        )
    }

    quick?.let { item ->
        QuickActions(
            item = item,
            onOpen = { quick = null; open(item) },
            onRecord = {
                quick = null
                when (val t = item.target) {
                    is DeepTarget.Event -> recordEvent(t.event)
                    else -> item.noteId?.let { id -> onRecordEvent(id, item.workflow ?: RecordingType.GENERAL, item.title, null) }
                }
            },
            onDismiss = { quick = null }
        )
    }
    if (showLayers) LayersSheet(
        layers = layers, allowed = TimelineLayer.defaultsFor(identity), calendarOn = calendarOn == true,
        onLayer = { l, on -> viewModel.setLayer(l, on) },
        onCalendar = { on -> if (on) calendarPermission.launch(android.Manifest.permission.READ_CALENDAR) else viewModel.setCalendarEnabled(false) },
        onDismiss = { showLayers = false }
    )
    if (showJump) {
        val state = rememberDatePickerState(initialSelectedDateMillis = selectedDay)
        DatePickerDialog(
            onDismissRequest = { showJump = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { viewModel.select(it) }; showJump = false }) { Text("Go") } },
            dismissButton = { TextButton(onClick = { showJump = false }) { Text("Cancel") } }
        ) { DatePicker(state) }
    }
}

/** The stage was asked for: from the hero ([startWith] null) or from one of the plays under "From your notes". */
private data class StageRequest(val startWith: PlayKind?)

/** The Horizon home's words and small sums, kept pure so they are tested. */
internal object HorizonText {
    /** For someone new: what the app is for, in five words. */
    const val FIRST_HEADLINE = "Be here.\nI'll remember."
    const val FIRST_LEAD = "Record a meeting, a sermon or a lecture. MeetingMind writes the notes, and they stay on your phone."
    const val QUIET_LINE = "Nothing pressing. I'm here when something is worth keeping."

    /** The hero's greeting for the actual hour: it never says morning at night. */
    fun headline(hour: Int, name: String?): String {
        val n = name?.trim()?.takeIf { it.isNotEmpty() }
        return when (hour) {
            in 5..11 -> if (n != null) "Good morning, $n." else "Good morning."
            in 12..16 -> if (n != null) "Good afternoon, $n." else "Good afternoon."
            in 17..21 -> if (n != null) "Good evening, $n." else "Good evening."
            else -> if (n != null) "Still up, $n?" else "Still up?"
        }
    }

    /** An event about to start, or just started: the hero offers to record it. */
    fun soonLine(title: String, minutes: Int): String = when {
        minutes <= 0 -> "“$title” has started."
        minutes == 1 -> "“$title” starts in a minute."
        else -> "“$title” starts in $minutes minutes."
    }

    /** After dark, with something captured today. */
    fun keptLine(count: Int): String = when (count) {
        1 -> "One thing kept today."
        in 2..10 -> listOf("Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")[count - 2] + " things kept today."
        else -> "$count things kept today."
    }

    /** What makes the app different, for someone new. The third names the companion when one is shown. */
    fun reasons(companionName: String?): List<HorizonReason> = listOf(
        HorizonReason("Yours alone", "Your notes are kept on this phone. You decide what leaves it."),
        HorizonReason("Already written", "A summary and the points worth keeping, written for you after each recording."),
        if (companionName != null) HorizonReason("$companionName has read it", "$companionName knows your notes, and will talk them over, quiz you or push back.")
        else HorizonReason("Ask anything", "Ask a question across everything you have kept.")
    )

    /** The ring's number and unit for an event [minutes] away: "Now", "78 min", "3h 6 min". */
    /** "6:30 am" -> ("6:30", "am"); "18:30" -> ("18:30", ""): the ring's number and its small unit line. */
    fun clockParts(time: String): Pair<String, String> {
        val t = time.trim()
        val i = t.lastIndexOf(' ')
        return if (i > 0) t.substring(0, i).trim() to t.substring(i + 1).trim().lowercase() else t to ""
    }

    fun countdown(minutes: Int): Pair<String, String> = when {
        minutes <= 0 -> "Now" to ""
        minutes < 60 -> "$minutes" to "min"
        minutes < 24 * 60 -> "${minutes / 60}h" to (if (minutes % 60 == 0) "" else "${minutes % 60} min")
        else -> "${minutes / (24 * 60)}d" to ""
    }

    /** The ring fills over the last three hours before an event. */
    fun ringProgress(minutes: Int): Float = (1f - minutes / 180f).coerceIn(0.04f, 1f)

    fun dueLine(count: Int): String = if (count == 1) "One thing is due today. It's waiting in Needs you." else "$count things are due today. They're waiting in Needs you."

    fun lightsTitle(count: Int): String = if (count == 1) "One light in your sky tonight." else "$count lights in your sky tonight."

    fun minutes(total: Int): String = if (total < 60) "$total min" else "${total / 60} h" + (if (total % 60 > 0) " ${total % 60} m" else "")

    fun short(text: String, max: Int): String = text.trim().let { if (it.length <= max) it else it.take(max - 1).trimEnd() + "…" }

    /** A task's or note's space, by name (WORK, LEARNING, FAITH, PERSONAL), as the portal colour. */
    fun spaceColor(space: String?): Color = when (space) {
        NotebookSpace.WORK.name -> HorizonColors.Work
        NotebookSpace.LEARNING.name -> HorizonColors.Learning
        NotebookSpace.FAITH.name -> HorizonColors.Faith
        NotebookSpace.PERSONAL.name -> HorizonColors.Personal
        else -> HorizonColors.Tasks
    }

    fun nightColor(layer: TimelineLayer): Color = when (layer.name) {
        "WORK", "MEETINGS" -> HorizonColors.NightCaptureWork
        "LEARNING", "LECTURES", "STUDY" -> HorizonColors.NightCaptureLearning
        "FAITH", "SERMONS", "DEVOTIONAL", "PRAYER" -> HorizonColors.NightCaptureFaith
        else -> HorizonColors.NightCapturePersonal
    }
}
