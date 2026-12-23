package com.craftflowtechnologies.meetingmind.feature.learn.world

import android.app.Application
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.billing.Billing
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.learning.plansAction
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton
import com.craftflowtechnologies.meetingmind.core.navigation.BarSlot
import com.craftflowtechnologies.meetingmind.core.ui.AppBottomNavigationBar
import com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.rememberBarSlots
import com.craftflowtechnologies.meetingmind.feature.importing.LocalYouTubeSheet
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeActions
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeHost
import com.craftflowtechnologies.meetingmind.feature.learn.home.startNewSession
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.PendingConcept
import com.craftflowtechnologies.meetingmind.feature.learn.ui.ask.HomeAskSheet
import com.craftflowtechnologies.meetingmind.feature.learn.ui.home.NewSessionSheet
import com.craftflowtechnologies.meetingmind.feature.learn.ui.home.StartWay
import com.craftflowtechnologies.meetingmind.feature.learning.CourseChoice
import com.craftflowtechnologies.meetingmind.feature.learning.LearnViewModel
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** Whether someone is using a screen reader: they get the list, which TalkBack can read. */
private fun screenReaderOn(context: Context): Boolean =
    (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true

/**
 * Learning as a playable island (design/learning-world/). The list (the Learning home) is one tap away,
 * and is what shows when a screen reader is on or the 3D view cannot run on this phone.
 */
@Composable
fun LearningWorldHost(
    onNavigateBottomNav: ((BottomNavDestination) -> Unit)?,
    actions: LearningHomeActions,
    asHome: Boolean = true,
    /** The list the island can be swapped for: the Learning tab's list unless the caller has its own home. */
    listView: @Composable () -> Unit = { LearningHomeHost(onNavigateBottomNav = onNavigateBottomNav, actions = actions, asHome = asHome) }
) {
    val context = LocalContext.current
    val vm: WorldViewModel = viewModel()
    var list by rememberSaveable { mutableStateOf(vm.prefs.preferList || screenReaderOn(context)) }
    var broken by rememberSaveable { mutableStateOf(false) }

    if (list || broken) {
        Box(Modifier.fillMaxSize()) {
            listView()
            if (!broken) {
                SecondaryButton(
                    "Island view",
                    onClick = { vm.prefs.preferList = false; list = false },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = MM.space.l, bottom = 96.dpValue)
                )
            }
        }
        return
    }
    WorldScreen(
        vm = vm,
        onNavigateBottomNav = onNavigateBottomNav,
        actions = actions,
        asHome = asHome,
        onList = { vm.prefs.preferList = true; list = true },
        onBroken = { broken = true }
    )
}

private val Int.dpValue get() = androidx.compose.ui.unit.Dp(toFloat())

@Composable
private fun WorldScreen(
    vm: WorldViewModel,
    onNavigateBottomNav: ((BottomNavDestination) -> Unit)?,
    actions: LearningHomeActions,
    asHome: Boolean,
    onList: () -> Unit,
    onBroken: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val app = context.applicationContext as Application
    val learn: LearnViewModel = viewModel(viewModelStoreOwner = activity)
    val state by vm.state.collectAsState()
    val courses by learn.courses.collectAsState()
    val concepts by learn.allConcepts.collectAsState()
    val youTube = LocalYouTubeSheet.current
    val slots = rememberBarSlots()
    var asking by rememberSaveable { mutableStateOf(false) }
    var newSession by rememberSaveable { mutableStateOf(false) }
    var away by remember { mutableStateOf(false) }
    val start = remember(learn, actions, youTube) { startNewSession(learn, actions, youTube) }
    val dark = MM.colors.isDark
    val calm = remember { Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    var view by remember { mutableStateOf<LearningWorldView?>(null) }
    val current = when {
        asHome -> BottomNavDestination.HOME
        BarSlot.LEARN in slots -> BottomNavDestination.LEARN
        else -> BottomNavDestination.NONE
    }

    fun openNote(noteId: String) {
        if (noteId in vm.state.value.index.lessons) actions.onOpenLesson(noteId) else actions.onOpenNote(noteId)
    }

    fun openIdea(conceptId: String) {
        val index = vm.state.value.index
        val idea = index.ideas[conceptId] ?: return
        val noteId = index.noteBySession[idea.sessionId] ?: return
        PendingConcept.set(noteId, conceptId)
        actions.onOpenLesson(noteId)
    }

    fun explain(conceptId: String) {
        val idea = vm.state.value.index.ideas[conceptId] ?: return
        vm.prefs.explainedAt = System.currentTimeMillis()
        actions.onExplainAloud(idea.sessionId, conceptId)
    }

    fun onWorld(action: String, arg: String) {
        val input = vm.state.value.input
        when (action) {
            "lesson" -> openNote(arg)
            "idea" -> openIdea(arg)
            "teach" -> explain(arg)
            "round" -> actions.onStartRound()
            "course" -> if (arg == WorldModel.LOOSE_ID) actions.onStartRound() else actions.onPractiseCourse(arg)
            "courseOpen" -> if (arg != WorldModel.LOOSE_ID) actions.onOpenCourse(arg)
            "exam" -> if (arg.isNotBlank() && arg != WorldModel.LOOSE_ID) actions.onOpenExamPlan(arg) else newSession = true
            "step" -> when (arg) {
                "read" -> vm.state.value.index.currentNoteId?.let(::openNote)
                "round" -> actions.onStartRound()
                "teach" -> input?.let { WorldModel.teachList(it.ideas).firstOrNull() }?.let { explain(it.id) }
            }
            "record" -> start(StartWay.RECORD, CourseChoice.None)
            "add" -> newSession = true
            "ask" -> { learn.openAsk(null); asking = true }
            "search" -> actions.onSearch()
            "budget" -> arg.toIntOrNull()?.let(vm::setBudget)
            "place" -> vm.prefs.place = arg
            "away" -> { away = arg == "1"; if (!away) vm.prefs.place = "map" }
            "list" -> onList()
            "failed" -> { android.util.Log.w("LearningWorld", "Island view unavailable: $arg"); onBroken() }
        }
    }

    BackHandler(enabled = away) { view?.back() }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { vm.refresh(); view?.setPaused(false) }
                Lifecycle.Event.ON_PAUSE -> view?.setPaused(true)
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { vm.refresh() }
    // A sheet over the island stops it drawing.
    LaunchedEffect(asking, newSession) { view?.setPaused(asking || newSession) }

    Scaffold(
        containerColor = MM.colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (onNavigateBottomNav != null) AppBottomNavigationBar(
                current = current,
                onNavigate = { if (it != current) onNavigateBottomNav(it) }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).statusBarsPadding().testTag("learning_world")) {
            AndroidView(
                factory = { ctx ->
                    runCatching { LearningWorldView(ctx, vm.prefs.place) { a, x -> onWorld(a, x) }.also { view = it } as android.view.View }
                        .getOrElse { error ->
                            android.util.Log.w("LearningWorld", "No WebView", error)
                            android.view.View(ctx).also { it.post { onBroken() } }
                        }
                },
                update = { v ->
                    val input = state.input
                    if (v is LearningWorldView && input != null) {
                        v.show(WorldModel.snapshot(input.copy(calm = calm, dark = dark)).toString())
                    }
                },
                onRelease = { v -> (v as? android.webkit.WebView)?.destroy(); view = null },
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 12.dpValue, end = 10.dpValue)
                    .size(44.dpValue).background(MM.colors.surfaceRaised, MM.radius.pill),
                contentAlignment = Alignment.Center
            ) {
                AppMenuButton(focus = NotebookSpace.LEARNING, tint = MM.colors.ink)
            }
        }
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
    if (newSession) {
        NewSessionSheet(
            courses = courses,
            presetCourseId = null,
            onDismiss = { newSession = false },
            onStart = { way, choice -> newSession = false; start(way, choice) }
        )
    }
}
