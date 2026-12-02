package com.craftflowtechnologies.meetingmind.feature.today

import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.forTheme
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.craftflowtechnologies.meetingmind.core.ui.coachTarget
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.calendar.UpNext
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppLook
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.timeline.DeepTarget
import com.craftflowtechnologies.meetingmind.core.timeline.Greetings
import com.craftflowtechnologies.meetingmind.core.timeline.ItemKind
import com.craftflowtechnologies.meetingmind.core.timeline.Rhythms
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineDays
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineItem
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineLayer
import com.craftflowtechnologies.meetingmind.feature.today.home.BentoActions
import com.craftflowtechnologies.meetingmind.feature.today.home.BentoData
import com.craftflowtechnologies.meetingmind.feature.today.home.HomeBento
import com.craftflowtechnologies.meetingmind.feature.today.home.HomeCircles
import com.craftflowtechnologies.meetingmind.feature.today.home.HomeSections
import com.craftflowtechnologies.meetingmind.feature.today.home.StoryCardData
import com.craftflowtechnologies.meetingmind.feature.today.home.StoryCards
import com.craftflowtechnologies.meetingmind.feature.today.home.PlanLine
import java.util.Date

private val InkNavy: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = Ink
private val Slate: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = InkMuted
private val Hairline: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = Line

/**
 * Home as the Today hub (PLAN_V2 F1): the hero, "for you" cards, the week strip and the calendar
 * in five views. Every card opens what it stands for.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onOpenNote: (String) -> Unit,
    onOpenProcessing: (String) -> Unit,
    onRecord: () -> Unit,
    onRecordType: (RecordingType) -> Unit,
    onRecordEvent: (noteId: String, type: RecordingType, title: String, speakers: Int?) -> Unit,
    onSearch: () -> Unit,
    onNavigateBottomNav: (com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination) -> Unit,
    onOpenDevotional: () -> Unit = {},
    onOpenStories: (com.craftflowtechnologies.meetingmind.feature.stories.StoryKind?) -> Unit = {},
    onOpenFaith: () -> Unit = {},
    /** Opens Personal, the garden. */
    onOpenPersonal: () -> Unit = {},
    onOpenWork: () -> Unit = {},
    /** Opens Study; its tile shows only when the person uses the Learning space. */
    onOpenStudy: () -> Unit = {},
    onOpenLearn: () -> Unit = {},
    /** The Tasks card in "Your spaces". */
    onOpenTasks: () -> Unit = {},
    onOpenCircles: () -> Unit = {},
    /** What the Circles tile shows; the caller loads it (see HomeCirclesViewModel). */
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
    /** Offline setup; null hides the card (tests, or before it's known). */
    setup: com.craftflowtechnologies.meetingmind.core.setup.SetupState? = null,
    setupSnoozed: Boolean = false,
    onSetUp: () -> Unit = {},
    onOpenSetup: () -> Unit = {},
    onSnoozeSetup: () -> Unit = {},
    /** Runs the first-run tour when it hasn't been seen. */
    tourEnabled: Boolean = false,
    /** Set for the Personal home: the day's question in the hero and the garden under it. */
    personal: com.craftflowtechnologies.meetingmind.feature.personal.PersonalHomeData? = null
) {
    val create = com.craftflowtechnologies.meetingmind.feature.create.rememberCreateController()
    com.craftflowtechnologies.meetingmind.feature.create.CreateHost(create)
    val coachTargets = remember { com.craftflowtechnologies.meetingmind.core.ui.CoachTargets() }
    val tourDone by viewModel.tourCompleted.collectAsState()
    val heroMode by viewModel.homeHeroDisplayMode.collectAsState()
    val start by viewModel.gettingStarted.collectAsState()
    val storyKinds by viewModel.stories.collectAsState()
    val devotional by viewModel.devotional.collectAsState()
    val identity by viewModel.identity.collectAsState()
    val look = LocalAppLook.current
    val appearance = com.craftflowtechnologies.meetingmind.ui.theme.LocalAppearance.current
    val view by viewModel.view.collectAsState()
    val items by viewModel.items.collectAsState()
    val riverPage by viewModel.river.collectAsState()
    val selectedDay by viewModel.selectedDay.collectAsState()
    val activity by viewModel.activity.collectAsState()
    val memories by viewModel.memories.collectAsState()
    val upNext by viewModel.upNext.collectAsState()
    val rhythm by viewModel.rhythm.collectAsState()
    val weekReview by viewModel.weekReview.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val contextLine by viewModel.contextLine.collectAsState()
    val jobs by viewModel.activeJobs.collectAsState()
    val focus by viewModel.focus.collectAsState()
    val layers by viewModel.layers.collectAsState()
    val calendarOn by viewModel.calendarOn.collectAsState()
    val promptDismissed by viewModel.calendarPromptDismissed.collectAsState()
    val now by viewModel.now.collectAsState()
    val todayItems by viewModel.today.collectAsState()

    val listState = rememberLazyListState()
    // Timeline cards already animated in, so scrolling back past them doesn't replay it.
    val revealed = remember { HashSet<String>() }
    var quick by remember { mutableStateOf<TimelineItem?>(null) }
    var showInbox by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var showJump by remember { mutableStateOf(false) }

    // The avatar opens the app menu; the photo itself is changed in Settings › Account.
    val appMenu = com.craftflowtechnologies.meetingmind.core.navigation.LocalAppMenu.current
    val aiTime = com.craftflowtechnologies.meetingmind.core.ui.mm.glow.rememberAiTime()
    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) viewModel.setCalendarEnabled(true) }

    // Refresh each minute while Home is showing.
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); viewModel.tick() } }

    fun openEvent(e: CalendarEvent) = viewModel.noteForEvent(e) { id, _ -> onOpenNote(id) }
    fun recordEvent(e: CalendarEvent) = viewModel.noteForEvent(e) { id, type -> onRecordEvent(id, type, e.title, UpNext.speakerCount(e)) }
    fun open(item: TimelineItem) = when (val t = item.target) {
        is DeepTarget.Note -> onOpenNote(t.noteId)
        is DeepTarget.Recording -> onOpenProcessing(t.meetingId)
        is DeepTarget.Event -> openEvent(t.event)
    }

    val fmt = timeFormat()
    val tile = when (val u = upNext) {
        is UpNextTile.Event -> HeroTile(
            label = "Up next · " + UpNext.whenLabel(u.event, now, fmt),
            title = u.event.title,
            subtitle = u.prep?.let { p -> "Last time: ${p.lastTitle ?: "with " + p.sharedPeople.joinToString()}" }
                ?: listOfNotNull(u.event.otherPeople.takeIf { it.isNotEmpty() }?.let { if (it.size <= 2) it.joinToString() else "${it.first()} +${it.size - 1}" }, u.event.location).joinToString(" · ").ifBlank { "Tap to open or record" },
            icon = HeroTiles.eventIcon(), accent = u.event.color?.let { Color(it) } ?: look.accent,
            onClick = { if (u.prep?.lastNoteId != null && u.event.begin - now > 5 * 60_000) onOpenNote(u.prep.lastNoteId) else openEvent(u.event) }
        )
        is UpNextTile.Item -> HeroTile(
            label = "Today", title = u.item.title, subtitle = u.item.subtitle ?: timeLabel(u.item, fmt),
            icon = itemIcon(u.item), accent = Color(u.item.accent), onClick = { open(u.item) }
        )
        UpNextTile.Nothing -> if (identity.faithFirst) HeroTile(
            label = "Today's devotional", title = devotional?.devotional?.title ?: "Start today with God",
            subtitle = devotional?.devotional?.scripture?.firstOrNull()?.display() ?: "Scripture, a reflection and a prayer",
            icon = Icons.Filled.WbSunny, accent = Color(0xFFB7791F).forTheme(), onClick = onOpenDevotional
        ) else HeroTile(
            label = "Nothing scheduled", title = "Capture something",
            subtitle = "Tap to record", icon = HeroTiles.recordIcon(), accent = look.accent, onClick = onRecord
        )
    }
    val inboxCount = jobs.size + (if (rhythm != null) 1 else 0) + (if ((upNext as? UpNextTile.Event)?.prep != null) 1 else 0) + (if (memories.isNotEmpty()) 1 else 0)
    val switchTo = when (focus) { TodayFocus.ALL -> TodayFocus.FAITH; TodayFocus.FAITH -> TodayFocus.WORK; TodayFocus.WORK -> TodayFocus.ALL }
    val switchHome: (() -> Unit)? = if (viewModel.canSwitchFocus(identity)) ({ viewModel.setFocus(switchTo) }) else null

    // The Today home: the sections for the spaces this person chose, and the data its tiles read.
    val sections = HomeSections.of(identity, focus)
    val devOpened = devotional?.note?.metadata?.get(com.craftflowtechnologies.meetingmind.core.devotional.DevotionalNotes.META_OPENED) != null
    val bentoFmt = timeFormat()
    val bentoData = BentoData(
        weekCount = stats.weekCount,
        devotionalTitle = devotional?.devotional?.title ?: "A word for your day",
        devotionalSub = devotional?.devotional?.scripture?.firstOrNull()?.display() ?: "Scripture, a reflection and a prayer",
        devotionalNew = !devOpened,
        todayCount = todayItems.size,
        nextTitle = tile.title,
        nextWhen = tile.label,
        plan = todayItems.take(4).map { entry -> PlanLine(entry.title, timeLabel(entry, bentoFmt)) { open(entry) } }
    )
    val bentoActions = BentoActions(
        onFaith = onOpenFaith, onDevotional = onOpenDevotional, onPrayer = onOpenPrayer,
        onCreate = { create.open() }, onCircles = onOpenCircles, onWork = onOpenWork,
        onNextUp = tile.onClick, onJournal = onNewNote,
        onOpenCircle = onOpenCircle, onStartCircle = onStartCircle, onRetryCircles = onRetryCircles,
        onStudy = onOpenStudy.takeIf { com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.LEARNING in identity.spaces },
        onPersonal = onOpenPersonal
    )

    // The setup card nags until setup is done; "thinking only" can't be snoozed — it's a real problem.
    val showSetup = setup != null && (setup.needsAttention || setup.thinkingOnly || setup.downloading) && (!setupSnoozed || setup.thinkingOnly || setup.downloading)
    var tourReady by remember { mutableStateOf(false) }
    LaunchedEffect(tourEnabled, tourDone) {
        if (tourEnabled && tourDone == false) { listState.scrollToItem(0); kotlinx.coroutines.delay(900); tourReady = true }
    }

    com.craftflowtechnologies.meetingmind.core.ui.ProvideCoachTargets(coachTargets) {
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = SurfaceBase,
        bottomBar = {
            com.craftflowtechnologies.meetingmind.core.ui.AppBottomNavigationBar(
                current = com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.HOME,
                onNavigate = { if (it != com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.HOME) onNavigateBottomNav(it) }
            )
        }
    ) { padding ->
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(padding).testTag("today_list"), contentPadding = PaddingValues(bottom = 28.dp)) {
            item(key = "hero") {
                val devData = devotional?.devotional
                val scripture = devData?.scripture?.firstOrNull()
                HomeHeroHeader(
                    identity = identity,
                    greeting = remember(identity, now / 3_600_000) { Greetings.pick(identity) },
                    contextLine = contextLine,
                    streakLabel = stats.streakLabel,
                    weekLabel = stats.weekLabel,
                    inboxCount = inboxCount,
                    showSwitch = viewModel.canSwitchFocus(identity),
                    switchLabel = switchTo.label,
                    tile = tile,
                    // The floating "Up next" card is hidden on the Today home; the layout reads cleaner without it.
                    showTile = false,
                    listState = listState,
                    onAvatar = { appMenu.open(null, switchHome = switchHome) },
                    onSearch = onSearch,
                    onInbox = { showInbox = true },
                    onSwitch = { viewModel.setFocus(switchTo) },
                    displayMode = heroMode,
                    scriptureReference = scripture?.display(),
                    scriptureText = devData?.keyText ?: devData?.reflection?.firstOrNull(),
                    quoteText = devData?.insight?.text,
                    quoteAuthor = devData?.insight?.author,
                    onToggleMode = { viewModel.cycleHomeHeroMode() },
                    onOpenDevotional = onOpenDevotional,
                    aiTime = aiTime,
                    banner = personal?.let { p ->
                        {
                            com.craftflowtechnologies.meetingmind.feature.personal.PersonalHeroQuestion(
                                label = p.state.questionLabel, question = p.state.question, onAnswer = p.onAnswerAloud,
                                glass = SurfaceBase.copy(alpha = 0.16f), ink = com.craftflowtechnologies.meetingmind.ui.theme.OnSky, inkSoft = com.craftflowtechnologies.meetingmind.ui.theme.OnSky.copy(alpha = 0.8f)
                            )
                        }
                    }
                )
            }
            // "AI is working": a strip under the hero while cloud AI runs (AiActivity.job is set by the pipeline).
            item(key = "ai-working") {
                val job by com.craftflowtechnologies.meetingmind.core.usage.AiActivity.job.collectAsState()
                job?.let { active ->
                    com.craftflowtechnologies.meetingmind.core.ui.mm.glow.AiWorkingStrip(
                        job = active, time = aiTime, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            if (viewModel.canSwitchFocus(identity)) item(key = "focus") {
                com.craftflowtechnologies.meetingmind.feature.today.home.HomeModeSwitch(
                    home = ModeHome.TODAY, current = focus,
                    offered = HomeModes.offered(ModeHome.TODAY, identity.showsFaith),
                    onSelect = { viewModel.setFocus(it) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (personal != null) item(key = "personal") {
                com.craftflowtechnologies.meetingmind.feature.personal.PersonalHomeSection(personal, Modifier.padding(top = 16.dp))
            }

            // Your spaces: Work, Learning and Faith (whichever the person uses) and Tasks, one tap each,
            // right under the hero so every vertical is visible in the first seconds on Home.
            item(key = "spaces") {
                val (tasksDue, learnDue) = com.craftflowtechnologies.meetingmind.feature.today.home.rememberSpaceCounts()
                val personalLine = com.craftflowtechnologies.meetingmind.feature.today.home.rememberPersonalGlanceLine()
                com.craftflowtechnologies.meetingmind.feature.today.home.SpacesRow(
                    glance = com.craftflowtechnologies.meetingmind.feature.today.home.SpaceGlance(
                        nextTitle = todayItems.firstOrNull { it.start >= now }?.title,
                        todayCount = todayItems.size,
                        devotionalTitle = devotional?.devotional?.title,
                        learnDue = learnDue,
                        tasksDue = tasksDue,
                        personalLine = personalLine
                    ),
                    onOpen = { space ->
                        when (space) {
                            com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK -> onOpenWork()
                            com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.LEARNING -> onOpenLearn()
                            com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH -> onOpenFaith()
                            com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL -> onOpenPersonal()
                        }
                    },
                    onOpenTasks = onOpenTasks,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            // The companion's line: what it has to say right now (the hero already shows the companion).
            item(key = "companion_line") {
                com.craftflowtechnologies.meetingmind.feature.today.companion.HomeCompanionLine(
                    space = null, onRecord = onRecord, onOpenNote = onOpenNote, onOpenRecording = onOpenProcessing,
                    onSearch = onSearch, firstRun = false, showCompanion = false, showProcessing = false,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)
                )
            }
            // Notes from a YouTube video: always one tap from Today, and a copied link offers itself.
            item(key = "youtube") {
                Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
                    com.craftflowtechnologies.meetingmind.feature.importing.YouTubeClipboardBanner(Modifier.padding(bottom = 10.dp))
                    com.craftflowtechnologies.meetingmind.feature.importing.YouTubeHomeCard()
                }
            }

            if (appearance.shows(com.craftflowtechnologies.meetingmind.ui.theme.HomeSection.CAPTURE)) item(key = "capture") {
                QuickCapture(
                    onRecord = onRecord, onNote = onNewNote, onImport = onImport,
                    subtitle = if (identity.showsFaith) "Meeting, sermon, a thought" else "Meeting, class, a thought",
                    modifier = Modifier.padding(top = 20.dp)
                )
            }
            if (showSetup) item(key = "setup") {
                com.craftflowtechnologies.meetingmind.feature.setup.SetupCard(
                    setup!!, onSetUp = onSetUp, onDetails = onOpenSetup,
                    onLater = if (setup.thinkingOnly) null else onSnoozeSetup,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp).coachTarget("setup")
                )
            }
            start?.takeIf { it.visible && (it.isNew || it.done < 2) }?.let { st ->
                item(key = "start") {
                    GettingStartedCard(
                        st, onRecord = onRecord, onNote = onNewNote,
                        onCalendar = { calendarPermission.launch(android.Manifest.permission.READ_CALENDAR) },
                        onDevotional = onOpenDevotional, onDismiss = { viewModel.dismissGettingStarted() },
                        modifier = Modifier.padding(top = 20.dp)
                    )
                }
            }

            item(key = "bento") {
                HomeBento(sections, bentoData, bentoActions, modifier = Modifier.padding(top = 20.dp), circles = homeCircles, showGarden = personal == null)
            }

            // For you: rhythms, memories, the week, recordings in progress, the calendar invitation.
            val forYou = buildList<@Composable () -> Unit> {
                jobs.forEach { job -> add { ForYouCard(Icons.Filled.Sync, look.accent, "Processing · ${job.progressPercent}%", job.meetingTitle, job.currentStep) { onOpenProcessing(job.meetingId) } } }
                rhythm?.let { r -> add { ForYouCard(Icons.Filled.Mic, Color(0xFFE11D48).forTheme(), "Your rhythm", "Record ${r.type.displayName.lowercase()}?", Rhythms.describe(r)) { onRecordType(r.type) } } }
                memories.firstOrNull()?.let { m -> add { ForYouCard(Icons.Filled.History, Color(0xFF8B5CF6).forTheme(), "On this day", m.title, m.subtitle ?: "") { open(m) } } }
                weekReview?.let { w -> add {
                    ForYouCard(Icons.Filled.Insights, look.accent, "Your week",
                        listOfNotNull(w.recordings.takeIf { it > 0 }?.let { "$it recordings" }, w.notes.takeIf { it > 0 }?.let { "$it notes" }, w.faith.takeIf { it > 0 }?.let { "$it faith moments" }).joinToString(" · "),
                        listOfNotNull(w.minutesRecorded.takeIf { it > 0 }?.let { "$it minutes captured" }, w.answered.takeIf { it > 0 }?.let { "$it answered prayers 🙌" }).joinToString(" · ")
                    ) { viewModel.setView(CalendarView.WEEK) }
                } }
                if (calendarOn == false && !promptDismissed) add {
                    ForYouCard(Icons.Filled.Event, Color(0xFF4F46E5).forTheme(), "Your calendar", "See what's up next", "Show events from your phone's calendar. Read only.",
                        onDismiss = { viewModel.dismissCalendarPrompt() }) {
                        calendarPermission.launch(android.Manifest.permission.READ_CALENDAR)
                    }
                }
            }
            if (forYou.isNotEmpty() && appearance.shows(com.craftflowtechnologies.meetingmind.ui.theme.HomeSection.FOR_YOU)) item(key = "foryou") {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 20.dp)) {
                    items(forYou.size) { i -> forYou[i]() }
                }
            }

            // Stories from today: three shareable cards drawn from the devotional.
            val dev = devotional?.devotional
            if (dev != null && identity.showsFaith && appearance.shows(com.craftflowtechnologies.meetingmind.ui.theme.HomeSection.STORIES)) item(key = "stories") {
                // Only AI-written devotionals can be reported (bundled readings are written by people).
                val aiWritten = dev.origin == com.craftflowtechnologies.meetingmind.core.devotional.DevotionalOrigin.CLOUD_AI ||
                    dev.origin == com.craftflowtechnologies.meetingmind.core.devotional.DevotionalOrigin.DEVICE_AI
                fun report(vararg parts: String?) = if (!aiWritten) null else com.craftflowtechnologies.meetingmind.core.aireport.AiReportSource(
                    feature = com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.HOME_STORY,
                    text = parts.filterNotNull().filter { it.isNotBlank() }.joinToString("\n\n")
                )
                val cards = listOf(
                    StoryCardData(
                        reference = dev.scripture.firstOrNull()?.display() ?: "Today",
                        headline = dev.keyText ?: dev.title,
                        body = dev.reflection.firstOrNull().orEmpty(),
                        caption = dev.title,
                        onOpen = { onOpenStories(com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.DEVOTIONAL) },
                        report = report(dev.keyText ?: dev.title, dev.reflection.firstOrNull())
                    ),
                    StoryCardData(
                        reference = "Reflection",
                        headline = dev.liveItToday ?: "One thing to do today",
                        body = dev.reflection.getOrNull(1).orEmpty(),
                        caption = "Live it today",
                        onOpen = { onOpenStories(com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.WORD) },
                        report = report(dev.liveItToday, dev.reflection.getOrNull(1))
                    ),
                    StoryCardData(
                        reference = "Prayer",
                        headline = dev.prayer ?: "Lord, shape this day",
                        body = dev.question.orEmpty(),
                        caption = dev.insight?.author ?: "Prayer",
                        onOpen = { onOpenStories(com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.PRAYER) },
                        report = report(dev.prayer, dev.question)
                    )
                )
                StoryCards(cards, onShareAll = { onOpenStories(null) }, modifier = Modifier.padding(top = 20.dp))
            }

            // Calendar controls.
            if (appearance.shows(com.craftflowtechnologies.meetingmind.ui.theme.HomeSection.TIMELINE)) item(key = "controls") {
                Column(Modifier.padding(top = 24.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.shift(-1) }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Earlier", tint = InkNavy) }
                        Text(
                            java.text.SimpleDateFormat(if (view == CalendarView.DAY) "EEEE d MMMM" else "MMMM yyyy", java.util.Locale.getDefault()).format(Date(selectedDay)),
                            fontSize = 18.sp, fontWeight = FontWeight.SemiBold, fontFamily = OutfitFamily, color = InkNavy,
                            modifier = Modifier.weight(1f).clickable { showJump = true }.testTag("today_period")
                        )
                        if (TimelineDays.key(selectedDay) != TimelineDays.key(System.currentTimeMillis())) {
                            TextButton(onClick = { viewModel.goToday() }) { Text("Today", color = look.accent) }
                        }
                        IconButton(onClick = { viewModel.shift(1) }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Later", tint = InkNavy) }
                        IconButton(onClick = { showLayers = true }, modifier = Modifier.testTag("today_layers")) { Icon(Icons.Filled.Layers, contentDescription = "What shows", tint = InkNavy) }
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("view_chips")) {
                        items(CalendarView.entries) { v ->
                            val on = v == view
                            Surface(onClick = { viewModel.setView(v) }, shape = CircleShape, color = if (on) InkNavy else SurfaceBase, border = if (on) null else BorderStroke(1.dp, Hairline),
                                modifier = Modifier.testTag("view_${v.name.lowercase()}")) {
                                Text(v.label, color = if (on) OnInk else InkNavy, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                            }
                        }
                    }
                    if (view == CalendarView.AGENDA || view == CalendarView.DAY || view == CalendarView.WEEK) {
                        WeekStrip(selectedDay, activity, look.accent, onSelect = { viewModel.select(it) }, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp))
                    } else Spacer(Modifier.height(12.dp))
                }
            }

            if (appearance.shows(com.craftflowtechnologies.meetingmind.ui.theme.HomeSection.TIMELINE)) when (view) {
                CalendarView.AGENDA -> item(key = "agenda") {
                    AgendaView(items, selectedDay, ::open, { quick = it }, onPlan = { day -> viewModel.planNote(day, onOpenNote) })
                }
                CalendarView.DAY -> item(key = "day") { DayView(items, selectedDay, ::open, { quick = it }, onPlan = { day -> viewModel.planNote(day, onOpenNote) }) }
                CalendarView.WEEK -> item(key = "week") {
                    WeekView(items, TimelineDays.startOfWeek(selectedDay), onDay = { viewModel.select(it); viewModel.setView(CalendarView.DAY) }, onOpen = ::open)
                }
                CalendarView.MONTH -> {
                    item(key = "month") {
                        MonthView(items, TimelineDays.startOfWeek(TimelineDays.startOfMonth(selectedDay)), selectedDay, selectedDay) { viewModel.select(it) }
                    }
                    val dayItems = items.filter { it.dayKey == TimelineDays.key(selectedDay) }
                    item(key = "month-day") {
                        Text(java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.getDefault()).format(Date(selectedDay)),
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = InkNavy, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp))
                    }
                    if (dayItems.isEmpty()) item(key = "month-empty") { Text("Nothing on this day.", color = Slate, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp)) }
                    items(dayItems.distinctBy { it.id }, key = { "m-" + it.id }) { TimelineCard(it, ::open, { q -> quick = q }, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                }
                CalendarView.RIVER -> {
                    // Newest first, grouped by month, with big picture cards, a page at a time.
                    val river = TimelinePaging.riverItems(items, now)
                    val byMonth = TimelinePaging.visible(river, riverPage).withIndex()
                        .groupBy { java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.getDefault()).format(Date(it.value.start)) }
                    byMonth.forEach { (month, list) ->
                        stickyHeader(key = "h-$month") {
                            Text(month, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = OutfitFamily, color = InkNavy,
                                modifier = Modifier.fillMaxWidth().background(SurfaceBase.copy(alpha = 0.96f)).padding(horizontal = 16.dp, vertical = 8.dp))
                        }
                        items(list, key = { "r-" + it.value.id }) { (index, item) ->
                            val animateIn = remember(item.id) { index >= riverPage.revealFrom && revealed.add(item.id) }
                            TimelineCard(item, ::open, { quick = it },
                                Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem().revealIn(animateIn, index - riverPage.revealFrom),
                                height = if (item.coverPath != null) 190.dp else 132.dp, showDate = true)
                        }
                    }
                    if (riverPage.loading) items(2, key = { "river-skeleton-$it" }) { TimelineSkeleton(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem()) }
                    item(key = "river-more") {
                        TimelineFooter(
                            page = riverPage,
                            hasMore = TimelinePaging.hasMore(river.size, riverPage),
                            empty = river.isEmpty(),
                            onMore = { viewModel.loadMore() },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
    // Near the end of the Timeline, the next page loads by itself; the button stays as the fallback.
    if (view == CalendarView.RIVER) LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            listState.canScrollBackward && info.totalItemsCount > 0 && last >= info.totalItemsCount - 3
        }.distinctUntilChanged().collect { near -> if (near) viewModel.loadMore() }
    }
    if (tourReady && tourDone == false) {
        com.craftflowtechnologies.meetingmind.core.ui.CoachMarkOverlay(coachTargets, homeTourSteps(storyKinds.isNotEmpty(), showSetup)) {
            tourReady = false
            viewModel.finishTour()
        }
    }
    }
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
    if (showInbox) InboxSheet(
        jobs = jobs.map { it.meetingId to "${it.meetingTitle} · ${it.progressPercent}%" },
        prep = (upNext as? UpNextTile.Event)?.let { u -> u.prep?.let { p -> Triple(u.event.title, p, u.event) } },
        rhythm = rhythm, memories = memories,
        onJob = { showInbox = false; onOpenProcessing(it) },
        onNote = { showInbox = false; onOpenNote(it) },
        onRecordType = { showInbox = false; onRecordType(it) },
        onDismiss = { showInbox = false }
    )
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

@Composable
private fun ForYouCard(icon: ImageVector, tint: Color, label: String, title: String, subtitle: String, onDismiss: (() -> Unit)? = null, onClick: () -> Unit) {
    val look = LocalAppLook.current
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = SurfaceBase, border = BorderStroke(1.dp, Hairline), shadowElevation = 0.dp,
        modifier = Modifier.width(250.dp).height(118.dp).testTag("for_you_card")) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(look.accentSoft), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = look.accent, modifier = Modifier.size(15.dp))
                }
                Text(label, color = Slate, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp).weight(1f), maxLines = 1)
                if (onDismiss != null) Icon(
                    androidx.compose.material.icons.Icons.Filled.Close, contentDescription = "Not now", tint = Slate,
                    modifier = Modifier.size(18.dp).clip(CircleShape).clickable(onClick = onDismiss)
                )
            }
            Text(title, color = InkNavy, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = OutfitFamily, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
            Text(subtitle, color = Slate, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickActions(item: TimelineItem, onOpen: () -> Unit, onRecord: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding()) {
            Text(item.title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = InkNavy, maxLines = 2)
            item.subtitle?.let { Text(it, fontSize = 13.sp, color = Slate) }
            Spacer(Modifier.height(10.dp))
            ActionRow(Icons.Filled.OpenInNew, "Open", onOpen)
            if (item.kind == ItemKind.EVENT || item.noteId != null) ActionRow(Icons.Filled.Mic, if (item.kind == ItemKind.EVENT) "Record this" else "Record into this note", onRecord)
            if (item.kind == ItemKind.EVENT) ActionRow(Icons.Filled.EditNote, "Take notes", onOpen)
            ActionRow(Icons.Filled.Share, "Share") {
                val text = listOfNotNull(item.title, item.subtitle, java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(Date(item.start))).joinToString("\n")
                runCatching { context.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), "Share")) }
                onDismiss()
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 13.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = InkNavy, modifier = Modifier.size(20.dp))
        Text(label, fontSize = 16.sp, color = InkNavy, modifier = Modifier.padding(start = 14.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxSheet(
    jobs: List<Pair<String, String>>,
    prep: Triple<String, com.craftflowtechnologies.meetingmind.core.timeline.MeetingPrep.Prep, CalendarEvent>?,
    rhythm: Rhythms.Rhythm?,
    memories: List<TimelineItem>,
    onJob: (String) -> Unit,
    onNote: (String) -> Unit,
    onRecordType: (RecordingType) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding()) {
            Text("For you", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = InkNavy)
            if (jobs.isEmpty() && prep == null && rhythm == null && memories.isEmpty()) {
                Text("You're all caught up.", color = Slate, modifier = Modifier.padding(vertical = 16.dp))
            }
            jobs.forEach { (id, line) -> InboxRow(Icons.Filled.Sync, "Processing", line) { onJob(id) } }
            prep?.let { (title, p, _) ->
                InboxRow(Icons.Filled.Event, "Before $title", "Last time with ${p.sharedPeople.joinToString()}: ${p.lastTitle.orEmpty()}") { p.lastNoteId?.let(onNote) }
            }
            rhythm?.let { r -> InboxRow(Icons.Filled.Mic, "Your rhythm", Rhythms.describe(r)) { onRecordType(r.type) } }
            memories.forEach { m -> InboxRow(Icons.Filled.History, m.subtitle ?: "On this day", m.title) { m.noteId?.let(onNote) } }
        }
    }
}

@Composable
private fun InboxRow(icon: ImageVector, label: String, line: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = InkNavy, modifier = Modifier.size(20.dp))
        Column(Modifier.padding(start = 14.dp)) {
            Text(label, fontSize = 12.sp, color = Slate)
            Text(line, fontSize = 15.sp, color = InkNavy, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LayersSheet(
    layers: Set<TimelineLayer>,
    allowed: Set<TimelineLayer>,
    calendarOn: Boolean,
    onLayer: (TimelineLayer, Boolean) -> Unit,
    onCalendar: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding()) {
            Text("What shows on your calendar", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = InkNavy)
            Text("Spaces you don't use (Settings → Personalize) never appear.", fontSize = 13.sp, color = Slate, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            TimelineLayer.entries.filter { it in allowed }.forEach { layer ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(layerColor(layer)))
                    Text(layer.label, fontSize = 16.sp, color = InkNavy, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    Switch(checked = layer in layers, onCheckedChange = { onLayer(layer, it) }, modifier = Modifier.testTag("layer_${layer.name.lowercase()}"))
                }
            }
            HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 8.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Phone calendar events", fontSize = 16.sp, color = InkNavy)
                    Text("Read only, never leaves the phone", fontSize = 12.sp, color = Slate)
                }
                Switch(checked = calendarOn, onCheckedChange = onCalendar)
            }
        }
    }
}

/** Today's stories as rings, like the apps people already know. Watched ones dim. */
@Composable
internal fun StoryRings(kinds: List<com.craftflowtechnologies.meetingmind.feature.stories.StoryKind>, onOpen: (com.craftflowtechnologies.meetingmind.feature.stories.StoryKind?) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val seen = remember(kinds) { com.craftflowtechnologies.meetingmind.feature.stories.StoriesSeen.seen(context) }
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(top = 20.dp, bottom = 2.dp).coachTarget("stories").testTag("story_rings")
    ) {
        items(kinds.size) { i ->
            val kind = kinds[i]
            val watched = kind.name in seen
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onOpen(kind) }) {
                val look = LocalAppLook.current
                Box(
                    Modifier.size(64.dp).clip(CircleShape)
                        .border(if (watched) 1.dp else 2.dp, if (watched) Hairline else look.accent, CircleShape)
                        .padding(5.dp).clip(CircleShape).background(look.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(storyIcon(kind), contentDescription = null, tint = if (watched) Slate else look.accent, modifier = Modifier.size(24.dp))
                }
                Text(kind.ring, fontSize = 11.5.sp, color = if (watched) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 5.dp), maxLines = 1)
            }
        }
    }
}

private fun storyIcon(kind: com.craftflowtechnologies.meetingmind.feature.stories.StoryKind): ImageVector = when (kind) {
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.VERSE -> Icons.Filled.MenuBook
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.DEVOTIONAL -> Icons.Filled.WbSunny
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.PRAYER -> Icons.Filled.VolunteerActivism
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.WORD -> Icons.Filled.Star
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.QUOTE -> Icons.Filled.FormatQuote
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.DAY -> Icons.Filled.Event
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.READING -> Icons.Filled.MenuBook
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.PRAYING_FOR -> Icons.Filled.Favorite
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.MEMORY -> Icons.Filled.History
    com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.RECAP -> Icons.Filled.Mic
}
