package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.craftflowtechnologies.meetingmind.core.billing.Billing
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvents
import com.craftflowtechnologies.meetingmind.core.learning.StudyFormat
import com.craftflowtechnologies.meetingmind.core.learning.plansAction
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.repository.LearningRepository
import com.craftflowtechnologies.meetingmind.core.ui.AppBottomNavigationBar
import com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination
import com.craftflowtechnologies.meetingmind.feature.importing.LocalYouTubeSheet
import com.craftflowtechnologies.meetingmind.feature.learn.StudyHomeViewModel
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeActions
import com.craftflowtechnologies.meetingmind.feature.learn.home.RepositoryLearningHomeSource
import com.craftflowtechnologies.meetingmind.feature.learn.home.startNewSession
import com.craftflowtechnologies.meetingmind.feature.learn.ui.ask.HomeAskSheet
import com.craftflowtechnologies.meetingmind.feature.learn.ui.home.StartWay
import com.craftflowtechnologies.meetingmind.feature.learning.CourseChoice
import com.craftflowtechnologies.meetingmind.feature.learning.LearnViewModel
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * The Learn home style, as the app's Home. The host owns the view models, the Ask and class-times
 * sheets and the Learning work behind each button; [MainHomeScreen] only draws and calls back.
 * Navigation goes through [actions] (the Learning routes) and [onNavigateBottomNav] (the bar).
 */
@Composable
fun LearnMainHomeHost(
    onNavigateBottomNav: ((BottomNavDestination) -> Unit)?,
    actions: LearningHomeActions,
    phoneAiGuide: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val activity = context as ComponentActivity
    val learn: LearnViewModel = viewModel(viewModelStoreOwner = activity)
    val study: StudyHomeViewModel = viewModel(
        key = "learn-main-home-study",
        factory = viewModelFactory { initializer { StudyHomeViewModel(app) } }
    )
    val repo = remember(app) { LearningRepository(app) }
    val calendar = remember(app) { CalendarEvents(app) }
    val timetable = remember(app) { ClassTimetableStore(app) }
    val vm: MainHomeViewModel = viewModel(
        key = "learn-main-home",
        factory = viewModelFactory {
            initializer {
                MainHomeViewModel(
                    study = study.state,
                    source = RepositoryLearningHomeSource(repo),
                    timetable = { timetable.read() },
                    calendarToday = { from, to -> calendar.between(from, to) },
                    calendarGranted = { calendar.hasPermission() },
                    warmUps = { inputs -> warmUpActivities(repo, inputs) }
                )
            }
        }
    )
    LaunchedEffect(Unit) { study.refresh() }

    val state by vm.state.collectAsState()
    val courses by learn.courses.collectAsState()
    val concepts by learn.allConcepts.collectAsState()
    val youTube = LocalYouTubeSheet.current
    val start = remember(learn, actions, youTube) { startNewSession(learn, actions, youTube) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var editingTimes by rememberSaveable { mutableStateOf(false) }
    val refs = courses.map { c ->
        CourseRef(
            id = c.notebook.id,
            code = c.properties.courseCode.takeIf { it.isNotBlank() } ?: StudyFormat.courseCode(c.notebook.name),
            name = c.notebook.name
        )
    }
    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }

    val callbacks = MainHomeCallbacks(
        onAsk = { learn.openAsk(null); asking = true },
        onOpenSettings = actions.onOpenSettings,
        onRecordThisClass = { courseId ->
            learn.prepareRecording(CourseChoice.Existing(courseId)) { actions.onRecordLecture() }
        },
        onRecord = { start(StartWay.RECORD, CourseChoice.None) },
        onVideoLink = { start(StartWay.VIDEO, CourseChoice.None) },
        onSlides = actions.onImportFile,
        // No camera flow exists in Learning yet, so Board opens the importer (photos included).
        onBoard = actions.onImportFile,
        onStartRound = actions.onStartRound,
        onOpenLesson = actions.onOpenLesson,
        onOpenNote = actions.onOpenNote,
        onOpenLecture = { lecture ->
            if (lecture.isLesson) actions.onOpenLesson(lecture.noteId) else actions.onOpenNote(lecture.noteId)
        },
        onOpenCourse = actions.onOpenCourse,
        onOpenLearning = { onNavigateBottomNav?.invoke(BottomNavDestination.LEARN) },
        onEditTimetable = { editingTimes = true },
        onBegin = { step -> step.noteId?.let(actions.onOpenLesson) ?: actions.onStartRound() },
        onJustFiveMinutes = actions.onStartRound
    )
    val firstDayCallbacks = FirstDayCallbacks(
        onAddCourse = { name ->
            val code = COURSE_CODE.find(name)?.value.orEmpty()
            learn.createCourse(name = name, courseCode = code)
        },
        onUseCalendar = { calendarPermission.launch(android.Manifest.permission.READ_CALENDAR) },
        onAddByHand = { editingTimes = true },
        onMakeLesson = { link ->
            learn.prepareCourseForLecture(CourseChoice.None) { courseId ->
                youTube.open(from = NotebookSpace.LEARNING, link = link.ifBlank { null }, courseId = courseId)
                actions.onOpenYouTube()
            }
        },
        onRecord = { start(StartWay.RECORD, CourseChoice.None) }
    )

    Scaffold(
        containerColor = MM.colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (onNavigateBottomNav != null) AppBottomNavigationBar(
                current = BottomNavDestination.HOME,
                onNavigate = { if (it != BottomNavDestination.HOME) onNavigateBottomNav(it) }
            )
        }
    ) { padding ->
        MainHomeScreen(
            state = state,
            callbacks = callbacks,
            modifier = Modifier.fillMaxSize().padding(padding).statusBarsPadding(),
            phoneAiGuide = phoneAiGuide,
            setup = {
                val first = state?.firstDay
                if (first != null) FirstDaySetup(
                    courses = refs,
                    calendarOn = first.calendarOn,
                    timetableCourses = first.timetableCourses,
                    callbacks = firstDayCallbacks
                )
            }
        )
    }

    if (asking) {
        HomeAskSheet(
            learn = learn,
            sessionId = null,
            hasCourse = false,
            concepts = concepts,
            onDismiss = { asking = false },
            onStartPractice = actions.onStartRound,
            onOpenLesson = actions.onOpenLesson,
            onSeePlans = plansAction(Billing.gateway.configured) { actions.onOpenPlans(PaywallTrigger.USAGE_EXHAUSTED) }
        )
    }
    if (editingTimes) {
        ClassTimesSheet(
            courses = refs,
            onSave = { courseId, slots ->
                timetable.addSlots(courseId, slots)
                vm.refresh()
            },
            onDismiss = { editingTimes = false }
        )
    }
}

/** A course code at the start of a typed name: "BIOC 201 Biochemistry" gives "BIOC 201". */
private val COURSE_CODE = Regex("^[A-Za-z]{2,6}\\s?\\d{2,4}[A-Za-z]?\\b")
