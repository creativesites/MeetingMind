package com.craftflowtechnologies.meetingmind

import com.craftflowtechnologies.meetingmind.feature.learn.learnGraph
import androidx.compose.ui.unit.dp

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.navigationBarsPadding

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavHostController
import com.craftflowtechnologies.meetingmind.core.applock.AppLockViewModel
import com.craftflowtechnologies.meetingmind.feature.applock.AppLockGate
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.craftflowtechnologies.meetingmind.feature.work.room.roomPages
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackController
import com.craftflowtechnologies.meetingmind.core.common.Formatters
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.MeetingSource
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.ui.MiniPlayerBar
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.feature.importing.ImportScreen
import com.craftflowtechnologies.meetingmind.feature.importing.ImportViewModel
import com.craftflowtechnologies.meetingmind.feature.meetingdetail.MeetingDetailScreen
import com.craftflowtechnologies.meetingmind.feature.meetingdetail.MeetingDetailViewModel
import com.craftflowtechnologies.meetingmind.core.setup.SetupPart
import com.craftflowtechnologies.meetingmind.feature.phoneai.PhoneAiScreen
import com.craftflowtechnologies.meetingmind.feature.navigation.Routes
import com.craftflowtechnologies.meetingmind.feature.onboarding.OnboardingScreen
import com.craftflowtechnologies.meetingmind.feature.onboarding.OnboardingViewModel
import com.craftflowtechnologies.meetingmind.feature.processing.ProcessingScreen
import com.craftflowtechnologies.meetingmind.feature.processing.ProcessingViewModel
import com.craftflowtechnologies.meetingmind.feature.recording.RecordingScreen
import com.craftflowtechnologies.meetingmind.feature.recording.RecordingViewModel
import com.craftflowtechnologies.meetingmind.feature.search.SearchScreen
import com.craftflowtechnologies.meetingmind.feature.search.SearchViewModel
import com.craftflowtechnologies.meetingmind.feature.settings.SettingsScreen
import com.craftflowtechnologies.meetingmind.feature.settings.SettingsViewModel
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.craftflowtechnologies.meetingmind.ui.theme.isDark
import java.net.URLDecoder
import androidx.lifecycle.lifecycleScope

// FragmentActivity (a ComponentActivity) because BiometricPrompt needs one — see docs/APP_LOCK.md.
class MainActivity : FragmentActivity() {
    private val appLock: AppLockViewModel by viewModels()

    override fun attachBaseContext(newBase: android.content.Context) {
        val tag = com.craftflowtechnologies.meetingmind.core.i18n.AppLocaleManager.getActiveLocaleTag(newBase)
        super.attachBaseContext(com.craftflowtechnologies.meetingmind.core.i18n.AppLocaleManager.wrapContext(newBase, tag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.craftflowtechnologies.meetingmind.core.notify.DeepLinks.handle(intent)
        com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.handle(intent)
        // Something shared into the app: it becomes a Work Inbox item, and only on a fresh launch (not a rotation).
        if (savedInstanceState == null && com.craftflowtechnologies.meetingmind.core.work.ShareIn.isShare(intent)) {
            handleShare(intent)
        }
        // The database opens (and migrates) before anything reads it. If it can't, the recovery
        // screen offers the data back instead of the app crashing or wiping it (PRD_M0 §4.1).
        val database = androidx.compose.runtime.mutableStateOf<com.craftflowtechnologies.meetingmind.core.database.DatabaseGuard.OpenResult?>(null)
        fun openDatabase() {
            database.value = null
            lifecycleScope.launch {
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.craftflowtechnologies.meetingmind.core.database.DatabaseGuard.open(applicationContext)
                }
                database.value = result
                if (result is com.craftflowtechnologies.meetingmind.core.database.DatabaseGuard.OpenResult.Ok) startBackgroundSync()
            }
        }
        openDatabase()
        // Recents preview and screenshots are hidden while App Lock is on (or not yet known), and
        // while a locked journal is open on screen.
        com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLock.start(applicationContext)
        lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(
                appLock.ready, appLock.state, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLock.showing
            ) { ready, state, journal ->
                !ready || state != com.craftflowtechnologies.meetingmind.core.applock.AppLockState.Disabled || journal
            }.collect { applyScreenPrivacy(it) }
        }
        setContent {
            // Dark unless the person chose otherwise (Settings > Appearance).
            val themePrefs by remember { UserPreferencesManager(applicationContext).preferencesFlow }.collectAsState(initial = null)
            val themeMode = runCatching { com.craftflowtechnologies.meetingmind.ui.theme.ThemeMode.valueOf(themePrefs?.themeMode ?: "DARK") }.getOrDefault(com.craftflowtechnologies.meetingmind.ui.theme.ThemeMode.DARK)
            val dark = themeMode.isDark()
            androidx.compose.runtime.LaunchedEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (dark) androidx.activity.SystemBarStyle.dark(transparent) else androidx.activity.SystemBarStyle.light(transparent, transparent),
                    navigationBarStyle = if (dark) androidx.activity.SystemBarStyle.dark(transparent) else androidx.activity.SystemBarStyle.light(transparent, transparent)
                )
            }
            // themePrefs is null until DataStore emits; that is not the same as "follow system" (see shouldApplySavedLanguage).
            val prefsLoaded = themePrefs != null
            val savedLanguageTag = themePrefs?.appLanguage
            androidx.compose.runtime.LaunchedEffect(prefsLoaded, savedLanguageTag) {
                val activeTag = com.craftflowtechnologies.meetingmind.core.i18n.AppLocaleManager.getActiveLocaleTag(applicationContext)
                if (com.craftflowtechnologies.meetingmind.core.i18n.AppLocaleManager.shouldApplySavedLanguage(prefsLoaded, savedLanguageTag, activeTag)) {
                    com.craftflowtechnologies.meetingmind.core.i18n.AppLocaleManager.applyLocale(applicationContext, savedLanguageTag)
                }
            }
            MeetMindTheme(darkTheme = dark, appearance = themePrefs?.appearance ?: com.craftflowtechnologies.meetingmind.ui.theme.Appearance(homeStyle = com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.HORIZON)) {
                // Who the app is for — spaces, look, name, avatar — available to every screen.
                val identityContext = androidx.compose.ui.platform.LocalContext.current
                val identity by remember { UserPreferencesManager(identityContext).preferencesFlow }
                    .collectAsState(initial = null)
                val current = identity?.identity ?: com.craftflowtechnologies.meetingmind.core.identity.AppIdentity()
                val colors = com.craftflowtechnologies.meetingmind.ui.theme.LocalMMColors.current
                androidx.compose.runtime.CompositionLocalProvider(
                    com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity provides current,
                    // The identity look controls the character of the hero and typography. The
                    // chosen Appearance accent is the one colour that carries through actions.
                    com.craftflowtechnologies.meetingmind.core.identity.LocalAppLook provides com.craftflowtechnologies.meetingmind.core.identity.AppLook.of(current.look).copy(
                        accent = colors.accent,
                        accentSoft = colors.accentWash
                    )
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        // Held above the lock gate so locking never loses the back stack.
                        val navController = rememberNavController()
                        AppLockGate(appLock) {
                            when (val opened = database.value) {
                                null -> Unit
                                is com.craftflowtechnologies.meetingmind.core.database.DatabaseGuard.OpenResult.Failed ->
                                    com.craftflowtechnologies.meetingmind.feature.settings.DatabaseRecoveryScreen(opened.message, onRetry = { openDatabase() })
                                com.craftflowtechnologies.meetingmind.core.database.DatabaseGuard.OpenResult.Ok -> MeetMindApp(navController)
                            }
                        }
                    }
                }
            }
        }
    }

    /** Keeps the devotional's and reminders' timetables in step with their settings (survives updates). */
    private fun startBackgroundSync() {
        lifecycleScope.launch {
            runCatching {
                // Devotional and faith reminders run only while the Faith space is on.
                com.craftflowtechnologies.meetingmind.core.navigation.SpaceSchedules.sync(applicationContext)
                UserPreferencesManager(applicationContext).let { it.syncWorkRhythm(it.workSettings.first()) }
                com.craftflowtechnologies.meetingmind.core.widget.Widgets.refresh(applicationContext)
            }
            runCatching { com.craftflowtechnologies.meetingmind.core.backup.BackupScheduler.sync(applicationContext) }
            // Anything in the Trash longer than 30 days is deleted for good.
            runCatching {
                com.craftflowtechnologies.meetingmind.core.repository.NoteRepository(applicationContext, com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase.getInstance(applicationContext)).purgeTrash()
            }
            runCatching {
                com.craftflowtechnologies.meetingmind.core.circles2.Circles2.repository(applicationContext).syncPushOnStartup()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appLock.controller.onAppForegrounded()
        com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLock.controller.onAppForegrounded()
        // Back in the foreground: the store may know about a new, renewed or lapsed plan. Never on the main thread.
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.craftflowtechnologies.meetingmind.core.billing.Billing.gateway.refresh() }
            runCatching { com.craftflowtechnologies.meetingmind.core.circles2.Circles2.repository(applicationContext).syncPushOnStartup() }
        }
    }

    override fun onStop() {
        // Rotation stops and restarts the activity too; that is not "leaving the app".
        appLock.controller.onAppBackgrounded(isChangingConfigurations)
        com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLock.controller.onAppBackgrounded(isChangingConfigurations)
        super.onStop()
    }

    /**
     * Keeps private content out of the recents thumbnail. Android 13+ has a switch for exactly that
     * (screenshots stay allowed); earlier versions only have FLAG_SECURE, which also blocks
     * screenshots and screen recording — applied only while App Lock is on.
     */
    private fun applyScreenPrivacy(protect: Boolean) {
        if (Build.VERSION.SDK_INT >= 33) {
            setRecentsScreenshotEnabled(!protect)
        } else if (protect) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // A notification tapped while the app is already open.
        com.craftflowtechnologies.meetingmind.core.notify.DeepLinks.handle(intent)
        com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.handle(intent)
        if (com.craftflowtechnologies.meetingmind.core.work.ShareIn.isShare(intent)) {
            handleShare(intent)
        }
    }

    /**
     * Something shared into the app. A YouTube link opens "Notes from a YouTube video" straight
     * away, and is also filed in the Work Inbox when Work is on. Anything else goes to the Inbox.
     */
    private fun handleShare(intent: android.content.Intent) {
        // A database or content-resolver error while filing a share must not crash the app.
        val shareScope = kotlinx.coroutines.CoroutineScope(lifecycleScope.coroutineContext + kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
            android.util.Log.w("MainActivity", "Couldn't file the shared item", e)
        })
        val youTube = com.craftflowtechnologies.meetingmind.feature.importing.YouTubeLinks.sharedLink(intent)
        if (youTube == null) {
            // Shared text asks which project it goes to first; anything else goes straight to the Inbox.
            if (com.craftflowtechnologies.meetingmind.core.work.ShareIn.isTextOnly(intent)) {
                startActivity(com.craftflowtechnologies.meetingmind.feature.work.ShareToProjectActivity.intentFor(this, intent))
            } else {
                com.craftflowtechnologies.meetingmind.core.work.ShareIn.handleInBackground(applicationContext, intent, shareScope)
            }
            return
        }
        com.craftflowtechnologies.meetingmind.feature.importing.YouTubeLinkRequests.offer(youTube)
        lifecycleScope.launch {
            val spaces = runCatching {
                com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(applicationContext).preferencesFlow.first().identity.spaces
            }.getOrNull()
            if (spaces == null || com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK in spaces) {
                com.craftflowtechnologies.meetingmind.core.work.ShareIn.handleInBackground(applicationContext, intent, shareScope)
            }
        }
    }
}

/** The unfinished-recording check happens once per process, however often the UI is re-composed (rotation, unlocking). */
private object RecordingRecovery {
    @Volatile var checked = false
}

@Composable
fun MeetMindApp(navController: NavHostController = rememberNavController()) {
    // The fourth bottom-bar slot: Search, or Work when the person put Work there (§7.4).
    val context = androidx.compose.ui.platform.LocalContext.current
    val workSettings by remember { UserPreferencesManager(context).workSettings }.collectAsState(initial = com.craftflowtechnologies.meetingmind.core.work.WorkSettings())
    androidx.compose.runtime.CompositionLocalProvider(
        com.craftflowtechnologies.meetingmind.core.ui.LocalTabSlot provides workSettings.tabSlot,
        com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionVolume provides true
    ) {
        MeetMindAppBody(navController, workSettings.tabSlot)
    }
}

@Composable
private fun MeetMindAppBody(navController: NavHostController, tabSlot: com.craftflowtechnologies.meetingmind.core.work.TabSlot) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefsManager = remember { UserPreferencesManager(context) }
    val prefsState by prefsManager.preferencesFlow.collectAsState(initial = null)

    // No permission is requested here. The microphone is asked for in context (the recorder, or the
    // last onboarding step) and notifications on that same step, each after saying why.

    if (prefsState == null) return

    val startRoute = if (prefsState?.onboardingCompleted == true) Routes.HOME else Routes.ONBOARDING

    // Crash recovery (design spec §3.7): a journal left behind by a recording that never stopped
    // cleanly (a kill, a crash, a flat battery) is recovered automatically, once per process: the
    // audio is salvaged, a SAVED meeting row is made, and only then is the journal cleared. The
    // person is told after, so a dismissed prompt can never lose a recording.
    val recoveryScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (RecordingRecovery.checked) return@LaunchedEffect
        // A recording still going (the app was swiped away and reopened) is live, not lost.
        if (com.craftflowtechnologies.meetingmind.core.audio.MeetingRecordingService.capturing.value) return@LaunchedEffect
        RecordingRecovery.checked = true
        runCatching { com.craftflowtechnologies.meetingmind.core.audio.RecordingAutoRecovery.recoverPending(context) }
    }

    // Reopened while a recording kept going in the background: go back to the recorder, once.
    var reopenedRecorder by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(prefsState?.onboardingCompleted) {
        if (reopenedRecorder || prefsState?.onboardingCompleted != true) return@LaunchedEffect
        if (com.craftflowtechnologies.meetingmind.core.audio.MeetingRecordingService.capturing.value) {
            reopenedRecorder = true
            navController.navigate(Routes.RECORDING) { launchSingleTop = true }
        }
    }

    LaunchedEffect(Unit) { PlaybackController.ensureConnected(context) }
    // People is built from history, once, after the work schema arrives (PLAN_PROFESSIONAL.md §5.1).
    LaunchedEffect(Unit) { com.craftflowtechnologies.meetingmind.core.work.WorkStartup.run(context) }
    // A model downloaded after a recording was processed can now give it a real title. Bounded,
    // off the main thread, and a no-op until some engine is actually available — see the object.
    LaunchedEffect(Unit) { com.craftflowtechnologies.meetingmind.ai.pipeline.RecordingTitleBackfill.run(context) }
    val pendingCircleInvite by com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.pendingCode.collectAsState()
    LaunchedEffect(pendingCircleInvite) {
        if (pendingCircleInvite != null) {
            navController.navigate(Routes.FELLOWSHIP)
        }
    }
    // A tapped Circles notification: open that circle (the circle screen picks the tab and post), or the list.
    val pendingCircleTarget by com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.pendingTarget.collectAsState()
    LaunchedEffect(pendingCircleTarget) {
        val t = pendingCircleTarget ?: return@LaunchedEffect
        navController.navigate(Routes.FELLOWSHIP)
        if (t.circleId != null) navController.navigate(Routes.circleDetailRoute(t.circleId))
        if (t.circleId == null) com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.consumeTarget()
    }
    val playbackState by PlaybackController.state.collectAsState()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    // Suppress the mini-player on the detail screen for the exact recording that's playing —
    // that screen already shows full playback controls, so this would just be a duplicate.
    val isOnActiveRecordingDetail = playbackState.recordingId != null &&
        currentRoute == Routes.MEETING_DETAIL &&
        currentBackStackEntry?.arguments?.getString("meetingId") == playbackState.recordingId

    // Standard bottom-nav-style switch between the app's 4 primary destinations: reuses a saved
    // instance of the target (and saves the current one) via the app's single Home back-stack
    // entry, so repeatedly tapping tabs never piles up duplicate entries or re-navigate() is
    // treated as no-op churn — the usual popUpTo/launchSingleTop/restoreState pattern.
    var showCreateSheet by remember { mutableStateOf(false) }
    val noteRepository = remember { com.craftflowtechnologies.meetingmind.core.repository.NoteRepository(context, MeetMindDatabase.getInstance(context)) }
    val navigateToPrimary: (com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination) -> Unit = { destination ->
        if (destination == com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.NEW) {
            // New is an action, not one of the saved primary tabs: it opens the Create sheet
            // rather than switching destinations.
            showCreateSheet = true
        } else {
            val route = when (destination) {
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.HOME -> Routes.HOME
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.NOTES -> Routes.NOTES
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.SEARCH -> Routes.SEARCH
                // The bar's space places (core/navigation/BarConfig.kt).
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.WORK -> Routes.WORK
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.LEARN -> Routes.LEARN
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.FAITH -> Routes.FAITH
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.PERSONAL -> Routes.PERSONAL
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.TASKS -> Routes.TASKS
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.NONE -> Routes.HOME
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.SETTINGS -> Routes.SETTINGS
                com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.NEW -> Routes.HOME
            }
            navController.navigate(route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    // Where each place in the Faith valley leads: a screen the app already has.
    val openFaithDoor: (com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor, () -> Unit) -> Unit = { door, onHomePage ->
        when (door) {
            com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.HOME -> onHomePage()
            else -> navController.navigate(
                when (door) {
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.BIBLE -> Routes.BIBLE_HOME
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.DEVOTIONAL -> Routes.devotionalRoute()
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.PRAY -> Routes.prayRoute()
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.PRAYER_LIST -> Routes.PRAYER_LIST
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.PLANS -> Routes.PLANS
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.REMEMBRANCE -> Routes.TESTIMONIES
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.SERMON -> Routes.recordTypeRoute(RecordingType.SERMON)
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.SERMONS -> Routes.SERMONS
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.JOURNAL -> Routes.BIBLE_JOURNAL
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.SETTINGS -> Routes.settingsGroupRoute("faith")
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.STILL -> Routes.STILL
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.VERSE -> Routes.VERSE
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.STUDY -> Routes.FAITH_STUDY
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.MAKE -> Routes.FAITH_MAKE
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.WAYS -> Routes.PRAY_WAYS
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.GARDEN -> Routes.PRAYER_GARDEN
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.WRITE -> Routes.FAITH_WRITE
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.LOOK_BACK -> Routes.LOOK_BACK
                    com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor.REMINDERS -> Routes.PRAYER_REMINDERS
                    else -> Routes.FELLOWSHIP
                }
            )
        }
    }
    // Faith's places on its space bar. A place pops back to the Faith screen, so the back stack
    // does not grow when moving between Faith, Bible, Prayer and Plans.
    val openFaithPlace: (String) -> Unit = { key ->
        val route = when (key) {
            "bible" -> Routes.BIBLE_HOME
            "prayer" -> Routes.PRAYER_LIST
            "plans" -> Routes.PLANS
            else -> Routes.FAITH
        }
        navController.navigate(route) {
            popUpTo(Routes.FAITH)
            launchSingleTop = true
        }
    }
    // Home on a space bar leaves the space for the main home, the way the main bar's Home does.
    val goHome: () -> Unit = { navigateToPrimary(com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.HOME) }
    val openNewNote: (openMediaPicker: Boolean) -> Unit = { media ->
        recoveryScope.launch {
            val note = noteRepository.createNote(draft = true)
            navController.navigate(Routes.noteRoute(note.id, media))
        }
    }

    // Anything Android stopped mid-way (a force-stop, an app update) is picked up again.
    LaunchedEffect(Unit) {
        // Runs on every app open. A failure here must never stop the app from opening.
        runCatching {
            com.craftflowtechnologies.meetingmind.core.notify.AppNotifications.ensureChannels(context)
            com.craftflowtechnologies.meetingmind.ai.pipeline.ProcessingScheduler.resumeInterrupted(context)
        }.onFailure { android.util.Log.w("MainActivity", "Resuming interrupted processing failed: ${it.message}") }
    }

    val openProcessing: (String) -> Unit = { meetingId ->
        recoveryScope.launch {
            // A tap on a recording that is gone, or a route the NavHost refuses, must never take the
            // app down: the worst outcome is that nothing opens.
            runCatching {
                val meeting = MeetMindDatabase.getInstance(context).meetingDao().getMeetingById(meetingId) ?: return@runCatching
                navController.navigate(Routes.processingRoute(meetingId, meeting.audioFilePath.orEmpty(), meeting.durationMs)) {
                    launchSingleTop = true
                }
            }.onFailure { android.util.Log.w("MainActivity", "Could not open processing for $meetingId: ${it.message}") }
        }
    }

    // "Split it into pieces" from the share sheet: open Drop it in once per offer.
    val dropOpen by com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInHandoff.openRequest.collectAsState()
    LaunchedEffect(dropOpen) {
        if (dropOpen) {
            com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInHandoff.consumeOpen()
            navController.navigate(Routes.dropItIn()) { launchSingleTop = true }
        }
    }

    // Notification taps.
    val deepLink by com.craftflowtechnologies.meetingmind.core.notify.DeepLinks.pending.collectAsState()
    LaunchedEffect(deepLink, prefsState?.onboardingCompleted) {
        if (deepLink == null || prefsState?.onboardingCompleted != true) return@LaunchedEffect
        when (val link = com.craftflowtechnologies.meetingmind.core.notify.DeepLinks.consume()) {
            is com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Processing -> openProcessing(link.meetingId)
            // The activity is exported: a malformed id from another app's intent must not crash it.
            is com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Recording -> runCatching { navController.navigate(Routes.meetingDetailRoute(link.meetingId)) }
            // The recording's ongoing notification: back to the recorder, which shows the live recording.
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.LiveRecording -> navController.navigate(Routes.RECORDING) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Models -> navController.navigate(Routes.MODELS) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Bible -> navController.navigate(Routes.BIBLE_HOME) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Devotional -> navController.navigate(Routes.devotionalRoute()) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.PrayerList -> navController.navigate(Routes.PRAYER_LIST) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.ReadingPlans -> navController.navigate(Routes.PLANS) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Home -> Unit
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Tasks -> navController.navigate(Routes.TASKS) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Inbox -> navController.navigate(Routes.WORK_INBOX) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.WorkSpace -> navController.navigate(Routes.WORK) { launchSingleTop = true }
            is com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Capture -> navController.navigate(
                when (link.how) {
                    "voice", "file" -> Routes.WORK_INBOX_ADD.replace("{project}", "").replace("{start}", link.how)
                    "record" -> Routes.recordTypeRoute(com.craftflowtechnologies.meetingmind.core.model.RecordingType.MEETING)
                    else -> Routes.dropItIn()
                }
            ) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Learn -> navController.navigate(Routes.LEARN) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.PersonalSpace -> navController.navigate(Routes.PERSONAL) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Journal -> navController.navigate(Routes.PERSONAL_JOURNAL_HOME) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Seeds -> navController.navigate(Routes.PERSONAL_SEEDS) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Paywall -> navController.navigate(Routes.paywallRoute("SETTINGS")) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.WeeklyReview -> navController.navigate(Routes.WEEKLY_REVIEW) { launchSingleTop = true }
            com.craftflowtechnologies.meetingmind.core.notify.DeepLink.FridayWrap -> navController.navigate(Routes.FRIDAY_WRAP) { launchSingleTop = true }
            // The Friday sweep's notification: the wrap opens, and the project's review sheet comes up over it.
            is com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Sweep -> {
                com.craftflowtechnologies.meetingmind.ai.work.PendingSweep.projectId.value = link.projectId
                navController.navigate(Routes.FRIDAY_WRAP) { launchSingleTop = true }
            }
            // Prepare opens the sheet on Work, over the space that owns it; the sheet reads the event from the link.
            is com.craftflowtechnologies.meetingmind.core.notify.DeepLink.Prepare -> {
                com.craftflowtechnologies.meetingmind.core.work.PendingPrepare.event.value = com.craftflowtechnologies.meetingmind.core.work.PulseEvent(
                    link.eventKey, link.title, link.begin, link.end,
                    link.people.split(", ").filter { it.isNotBlank() }, link.emails.split(", ").filter { it.isNotBlank() }
                )
                navController.navigate(Routes.WORK) { launchSingleTop = true }
            }
            // "Starting now — record?": the recorder, with the workflow and title filled in.
            is com.craftflowtechnologies.meetingmind.core.notify.DeepLink.RecordEvent -> navController.navigate(
                Routes.recordTitledRoute(RecordingType.entries.firstOrNull { it.name == link.workflow } ?: RecordingType.MEETING, link.title)
            ) { launchSingleTop = true }
            null -> Unit
        }
    }

    // Search is always one tap from the top of Home, whatever the fourth slot holds.
    val openSearch: () -> Unit = {
        navController.navigate(Routes.SEARCH) { popUpTo(Routes.HOME) { saveState = true }; launchSingleTop = true; restoreState = true }
    }
    val activeProcessing = com.craftflowtechnologies.meetingmind.core.ui.rememberActiveProcessing()
    val routesWithNav = setOf(Routes.HOME, Routes.NOTES, Routes.SEARCH, Routes.SETTINGS)
    val onProcessingScreen = currentRoute == Routes.PROCESSING

    // The app menu (core/navigation/AppMenu.kt): every space and feature, from any screen.
    val appMenu = com.craftflowtechnologies.meetingmind.core.navigation.rememberAppMenuState()
    val youTubeSheet = com.craftflowtechnologies.meetingmind.feature.importing.rememberYouTubeSheetState()
    val journalNav = remember(navController) {
        com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalNav(
            onBack = { navController.popBackStack() },
            onSpeak = { q -> navController.navigate(Routes.journalSpeakRoute(q)) },
            onWrite = { q -> navController.navigate(Routes.journalRoute(q)) },
            onWritePage = { navController.navigate(Routes.journalRoute(write = true)) },
            onOpenPage = { id -> navController.navigate(Routes.journalPageRoute(id)) },
            onBook = { navController.navigate(Routes.PERSONAL_JOURNAL_BOOK) { launchSingleTop = true } },
            onAsk = { navController.navigate(Routes.PERSONAL_JOURNAL_ASK) { launchSingleTop = true } },
            onHelpers = { navController.navigate(Routes.PERSONAL_JOURNAL_HELPERS) { launchSingleTop = true } },
            onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
            onShelf = { navController.navigate(Routes.PERSONAL_JOURNAL_SHELF) { launchSingleTop = true } },
            onMemory = { navController.navigate(Routes.PERSONAL_JOURNAL_MEMORY) { launchSingleTop = true } },
            onSeal = { id -> navController.navigate(Routes.journalSealRoute(id)) },
            onVolume = { year, book -> navController.navigate(Routes.journalVolumeRoute(year, book)) }
        )
    }
    // Personal ("Your garden"): one set of destinations shared by the garden and its lists.
    val personalNav = remember(navController) {
        com.craftflowtechnologies.meetingmind.feature.personal.PersonalNav(
            onAnswerAloud = { question -> navController.navigate(Routes.lanternRoute(question)) },
            onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
            onOpenSeedJar = { navController.navigate(Routes.PERSONAL_SEEDS) { launchSingleTop = true } },
            onCaptureIdea = { navController.navigate(Routes.recordTypeRoute(RecordingType.IDEA)) },
            onOpenSky = { navController.navigate(Routes.PERSONAL_SKY) { launchSingleTop = true } },
            onOpenPractices = { navController.navigate(Routes.PERSONAL_PRACTICES) { launchSingleTop = true } },
            onBack = { navController.popBackStack() },
            onHome = {
                navController.navigate(Routes.HOME) {
                    popUpTo(Routes.HOME) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onOpenGarden = { navController.navigate(Routes.PERSONAL) { launchSingleTop = true } },
            // The Sanctuary's garden pages (rituals, journeys, living journal, keepsakes, privacy).
            onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
            onOpenJournal = { question -> navController.navigate(Routes.journalRoute(question)) },
            onOpenJournalHome = { navController.navigate(Routes.PERSONAL_JOURNAL_HOME) { launchSingleTop = true } },
            onPlace = { place ->
                val route = when (place) {
                    com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.GARDEN -> Routes.PERSONAL
                    com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.JOURNAL -> Routes.PERSONAL_JOURNAL_HOME
                    com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.PRACTICES -> Routes.PERSONAL_PRACTICES
                    com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.SKY -> Routes.PERSONAL_SKY
                    com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.SEEDS -> Routes.PERSONAL_SEEDS
                }
                // Places swap in place over the garden, so Back from any of them returns to it.
                navController.navigate(route) {
                    popUpTo(Routes.PERSONAL) { inclusive = route == Routes.PERSONAL }
                    launchSingleTop = true
                }
            }
        )
    }
    // Glow: one "Your AI time" sheet for the whole app; every orb opens it (design/ai-meter).
    val aiTimeSheet = com.craftflowtechnologies.meetingmind.feature.aitime.rememberAiTimeSheetState()
    androidx.compose.runtime.CompositionLocalProvider(
        com.craftflowtechnologies.meetingmind.feature.aitime.LocalAiTimeSheet provides aiTimeSheet,
        com.craftflowtechnologies.meetingmind.core.navigation.LocalAppMenu provides appMenu.controller,
        com.craftflowtechnologies.meetingmind.feature.importing.LocalYouTubeSheet provides youTubeSheet.controller,
        com.craftflowtechnologies.meetingmind.feature.youtube.LocalStudyVideo provides { meetingId ->
            recoveryScope.launch {
                MeetMindDatabase.getInstance(context).meetingDao().getMeetingById(meetingId)?.noteId
                    ?.let { navController.navigate(Routes.videoNoteRoute(it)) }
            }
        },
        com.craftflowtechnologies.meetingmind.feature.personal.LocalPersonalNav provides personalNav,
        com.craftflowtechnologies.meetingmind.feature.world.ui.LocalWorldEnabled provides true,
        com.craftflowtechnologies.meetingmind.feature.world.ui.LocalOpenWorldMap provides { navController.navigate(Routes.PERSONAL_WORLD) { launchSingleTop = true } },
        com.craftflowtechnologies.meetingmind.feature.world.ui.LocalLookUp provides {
            com.craftflowtechnologies.meetingmind.feature.world.ui.WorldMemory.lookUp = true
            navController.navigate(Routes.PERSONAL_SKY) { popUpTo(Routes.PERSONAL); launchSingleTop = true }
        },
        com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionOpenSettings provides { navController.navigate(com.craftflowtechnologies.meetingmind.feature.settings.companion.CompanionSettingsRoute) },
        com.craftflowtechnologies.meetingmind.core.ui.mm.LocalAiOpenSettings provides { navController.navigate(Routes.SETTINGS) }
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
    com.craftflowtechnologies.meetingmind.feature.aitime.AiTimeHost(
        state = aiTimeSheet,
        orb = { time, size -> com.craftflowtechnologies.meetingmind.core.ui.mm.glow.GlowOrb(time = time, size = size, working = false) },
        onSeePlans = { aiTimeSheet.dismiss(); navController.navigate(Routes.paywallRoute("USAGE_EXHAUSTED")) },
        onManage = { aiTimeSheet.dismiss(); navController.navigate(Routes.paywallRoute("PREMIUM_ACTION")) },
        onOwnKey = { aiTimeSheet.dismiss(); navController.navigate(Routes.SETTINGS) },
        closedTesting = com.craftflowtechnologies.meetingmind.core.billing.ClosedTesting.allAccess
    )
    /** Work as a list. It is the town's "List view", and Work itself for people who prefer it. */
    val workList: @androidx.compose.runtime.Composable () -> Unit = {
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            val today: com.craftflowtechnologies.meetingmind.feature.today.TodayViewModel = viewModel()
            val page: com.craftflowtechnologies.meetingmind.feature.work.WorkPageViewModel = viewModel(factory = com.craftflowtechnologies.meetingmind.feature.work.WorkPageViewModel.Factory)
            com.craftflowtechnologies.meetingmind.feature.work.WorkPageScreen(
                viewModel = vm, page = page, today = today,
                onNavigateBack = { navController.popBackStack() },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onRecordType = { navController.navigate(Routes.recordTypeRoute(it)) },
                onRecordEvent = { noteId, type, title, speakers -> navController.navigate(Routes.recordEventRoute(noteId, type, title, speakers)) },
                onOpenWrapUp = { id, compose -> navController.navigate(Routes.wrapUpRoute(id, compose)) },
                onOpenPerson = { navController.navigate(Routes.workPersonRoute(it)) },
                onOpenProject = { navController.navigate(Routes.projectPictureRoute(it)) },
                onOpenAll = { navController.navigate(Routes.workAllRoute(it.name)) },
                onOpenSettings = { navController.navigate(Routes.WORK_SETTINGS) },
                onOpenFridayWrap = { navController.navigate(Routes.FRIDAY_WRAP) },
                onSearch = openSearch,
                onOpenProcessing = openProcessing,
                onImport = { navController.navigate(Routes.IMPORT) },
                onOpenInbox = { navController.navigate(Routes.WORK_INBOX) },
                onOpenBrief = { navController.navigate(Routes.brief(it.kind, it.scope.cacheKey.second)) },
                onOpenWeeklyReview = { navController.navigate(Routes.WEEKLY_REVIEW) },
                onOpenCircle = { navController.navigate(Routes.circleDetailRoute(it)) },
                onOpenCircles = { navController.navigate(Routes.FELLOWSHIP) },
                onStartCircle = { navController.navigate(Routes.circleCreateRoute("work")) },
                onOpenScheduler = { navController.navigate(Routes.schedulerRoute()) },
                onOpenPaywall = { trigger, feature -> navController.navigate(Routes.paywallRoute(trigger.name, feature?.name)) },
                onHome = { navigateToPrimary(com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.HOME) },
                onOpenTaskPage = { navController.navigate(Routes.tasksOpenRoute(taskId = it)) },
                onOpenTaskList = { navController.navigate(Routes.tasksOpenRoute(listId = it)) },
                onOpenDropIt = { projectId -> navController.navigate(Routes.dropItIn(projectId)) }
            )
    }
    NavHost(
        navController = navController,
        startDestination = startRoute
    ) {
        // ONBOARDING
        composable(Routes.ONBOARDING) {
            val vm: OnboardingViewModel = viewModel()
            OnboardingScreen(
                viewModel = vm,
                onFinishOnboarding = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
                // "Record something now": Home underneath, the recorder on top, so Back lands on Home.
                onRecordNow = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                    navController.navigate(Routes.recordTypeRoute(RecordingType.MEETING)) { launchSingleTop = true }
                },
                // Picked "On this phone": Home underneath, the guided on-device setup on top, so Back lands on Home.
                onSetUpOnDevice = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                    navController.navigate(Routes.SETUP) { launchSingleTop = true }
                },
                // The end-of-onboarding offer's Pro button: the paywall opens over the destination the person chose.
                onOpenPaywall = { trigger -> navController.navigate(Routes.paywallRoute(trigger.name)) }
            )
        }

        // HOME
        composable(Routes.HOME) {
            // Home is the Today hub: the day, the calendar and the timeline (PLAN_V2 F1).
            val vm: com.craftflowtechnologies.meetingmind.feature.today.TodayViewModel = viewModel()
            // The local-AI guide: one slot, under the greeting of every home style.
            val phoneAiSlot: @Composable () -> Unit = {
                com.craftflowtechnologies.meetingmind.feature.phoneai.PhoneAiGuideHost(
                    onOpenPhoneAi = { navController.navigate(Routes.phoneAi(it)) },
                    onSeePlans = { navController.navigate(Routes.paywallRoute("USAGE_EXHAUSTED")) }
                )
            }
            // A vertical's home falls back to Today while its space is turned off (core/navigation).
            val homeStyle = com.craftflowtechnologies.meetingmind.ui.theme.LocalAppearance.current.homeStyle
                .effectiveFor(com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity.current.spaces)
            // The Circles card is on the Today and Work homes. Other homes never load circles, so no sign-in happens for them.
            val homeCirclesVm: com.craftflowtechnologies.meetingmind.feature.today.home.HomeCirclesViewModel? =
                if (homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.HORIZON ||
                    homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.TODAY ||
                    homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.EVERYDAY ||
                    homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.PROFESSIONAL ||
                    homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.PERSONAL) viewModel<com.craftflowtechnologies.meetingmind.feature.today.home.HomeCirclesViewModel>(
                    factory = com.craftflowtechnologies.meetingmind.feature.today.home.HomeCirclesViewModel.Factory(
                        com.craftflowtechnologies.meetingmind.core.circles2.Circles2.repository(context)
                    )
                ) else null
            val homeCirclesFlow = remember(homeCirclesVm) {
                homeCirclesVm?.state ?: kotlinx.coroutines.flow.flowOf(com.craftflowtechnologies.meetingmind.feature.today.home.HomeCircles.Empty)
            }
            val homeCircles by homeCirclesFlow.collectAsState(initial = com.craftflowtechnologies.meetingmind.feature.today.home.HomeCircles.Empty)
            // The Personal home: Today's frame with the day's question in the sky and the garden under it.
            val personalVm: com.craftflowtechnologies.meetingmind.feature.personal.PersonalViewModel? =
                if (homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.PERSONAL) viewModel() else null
            val personalState = personalVm?.state?.collectAsState()?.value
            var homePlanting by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            val personalHome = if (personalVm != null && personalState != null) com.craftflowtechnologies.meetingmind.feature.personal.PersonalHomeData(
                state = personalState,
                onAnswerAloud = { personalNav.onAnswerAloud(personalState.question) },
                onOpenGarden = { navController.navigate(Routes.PERSONAL) { launchSingleTop = true } },
                onOpenPractices = { navController.navigate(Routes.PERSONAL_PRACTICES) { launchSingleTop = true } },
                onPlantNew = { homePlanting = true },
                onTend = { id, done -> personalVm.tend(id, done) },
                onOpenSeedJar = personalNav.onOpenSeedJar,
                onOpenSky = personalNav.onOpenSky,
                onOpenNote = personalNav.onOpenNote
            ) else null
            if (homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.HORIZON) com.craftflowtechnologies.meetingmind.feature.today.horizon.HorizonHome(
                viewModel = vm,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenProcessing = openProcessing,
                onRecord = { navController.navigate(Routes.RECORDING) },
                onRecordType = { navController.navigate(Routes.recordTypeRoute(it)) },
                onRecordEvent = { noteId, type, title, speakers -> navController.navigate(Routes.recordEventRoute(noteId, type, title, speakers)) },
                onSearch = openSearch,
                onNavigateBottomNav = navigateToPrimary,
                onOpenDevotional = { navController.navigate(Routes.devotionalRoute()) },
                onOpenStories = { navController.navigate(Routes.storiesRoute(it?.name)) },
                onOpenFaith = { navController.navigate(Routes.FAITH) },
                onOpenWork = { navController.navigate(Routes.WORK) },
                onOpenStudy = { navController.navigate(Routes.LEARN) },
                onOpenLearn = { navController.navigate(Routes.LEARN) },
                onOpenPersonal = { navController.navigate(Routes.PERSONAL) },
                onOpenTasks = { navController.navigate(Routes.TASKS) },
                onOpenCircles = { navController.navigate(Routes.FELLOWSHIP) },
                homeCircles = homeCircles,
                onOpenCircle = { navController.navigate(Routes.circleDetailRoute(it)) },
                onStartCircle = { navController.navigate(Routes.circleCreateRoute()) },
                onRetryCircles = { homeCirclesVm?.retry() },
                onOpenPrayer = { navController.navigate(Routes.prayRoute()) },
                onOpenWord = { navController.navigate(Routes.devotionalRoute()) },
                onOpenTestimonies = { navController.navigate(Routes.TESTIMONIES) },
                onShare = { req ->
                    com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req
                    navController.navigate(Routes.SHARE)
                },
                onNewNote = { openNewNote(false) },
                onImport = { navController.navigate(Routes.IMPORT) },
                tourEnabled = true,
                phoneAiGuide = phoneAiSlot
            ) else if (homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.EVERYDAY) com.craftflowtechnologies.meetingmind.feature.today.EverydayHome(
                viewModel = vm,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenProcessing = openProcessing,
                onRecord = { navController.navigate(Routes.RECORDING) },
                onRecordEvent = { noteId, type, title, speakers -> navController.navigate(Routes.recordEventRoute(noteId, type, title, speakers)) },
                onSearch = openSearch,
                onOpenDevotional = { navController.navigate(Routes.devotionalRoute()) },
                onOpenTasks = { navController.navigate(Routes.TASKS) },
                onNavigateBottomNav = navigateToPrimary,
                homeCircles = homeCircles,
                onOpenCircles = { navController.navigate(Routes.FELLOWSHIP) },
                onOpenCircle = { navController.navigate(Routes.circleDetailRoute(it)) },
                onStartCircle = { navController.navigate(Routes.circleCreateRoute()) },
                onRetryCircles = { homeCirclesVm?.retry() },
                phoneAiGuide = phoneAiSlot
            ) else if (homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.PROFESSIONAL) com.craftflowtechnologies.meetingmind.feature.work.ProfessionalHome(
                today = vm,
                work = viewModel(viewModelStoreOwner = context as ComponentActivity),
                onOpenBrief = { navController.navigate(Routes.brief(com.craftflowtechnologies.meetingmind.core.work.BriefKind.WEEKLY)) },
                onOpenWeeklyReview = { navController.navigate(Routes.WEEKLY_REVIEW) },
                onRecord = { navController.navigate(Routes.RECORDING) },
                onRecordType = { navController.navigate(Routes.recordTypeRoute(it)) },
                onRecordEvent = { noteId, type, title, speakers -> navController.navigate(Routes.recordEventRoute(noteId, type, title, speakers)) },
                onNewNote = { openNewNote(false) },
                onImport = { navController.navigate(Routes.IMPORT) },
                onSearch = openSearch,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenProcessing = openProcessing,
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onOpenDevotional = { navController.navigate(Routes.devotionalRoute()) },
                onOpenStories = { navController.navigate(Routes.storiesRoute(it?.name)) },
                onOpenWork = { navController.navigate(Routes.WORK) },
                onOpenLearn = { navController.navigate(Routes.LEARN) },
                onOpenFaith = { navController.navigate(Routes.FAITH) },
                onOpenPrayer = { navController.navigate(Routes.prayRoute()) },
                onOpenWord = { navController.navigate(Routes.devotionalRoute()) },
                onOpenTestimonies = { navController.navigate(Routes.TESTIMONIES) },
                onOpenCircles = { navController.navigate(Routes.FELLOWSHIP) },
                homeCircles = homeCircles,
                onOpenCircle = { navController.navigate(Routes.circleDetailRoute(it)) },
                onStartCircle = { navController.navigate(Routes.circleCreateRoute("work")) },
                onRetryCircles = { homeCirclesVm?.retry() },
                onOpenAll = { navController.navigate(Routes.workAllRoute(it.name)) },
                onOpenWrapUp = { id, compose -> navController.navigate(Routes.wrapUpRoute(id, compose)) },
                onOpenProject = { navController.navigate(Routes.projectRoute(it)) },
                onOpenPerson = { navController.navigate(Routes.workPersonRoute(it)) },
                onCustomize = { navController.navigate(Routes.APPEARANCE) },
                onOpenContext = { t, id -> navController.navigate(Routes.context(t, id)) },
                onOpenInbox = { navController.navigate(Routes.WORK_INBOX) },
                onShare = { req ->
                    com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req
                    navController.navigate(Routes.SHARE)
                },
                onNavigateBottomNav = navigateToPrimary,
                phoneAiGuide = phoneAiSlot
            ) else if (homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.LEARNING) LearnHomeHost(
                navController = navController,
                onNavigateBottomNav = navigateToPrimary,
                phoneAiGuide = phoneAiSlot
            ) else if (homeStyle == com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.CALM) com.craftflowtechnologies.meetingmind.feature.today.home.CalmHome(
                today = vm,
                onRecord = { navController.navigate(Routes.RECORDING) },
                onNewNote = { openNewNote(false) },
                onImport = { navController.navigate(Routes.IMPORT) },
                onSearch = openSearch,
                onOpenInbox = { navController.navigate(Routes.WORK_INBOX) },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenProcessing = openProcessing,
                onOpenFaith = { navController.navigate(Routes.FAITH) },
                onOpenWork = { navController.navigate(Routes.WORK) },
                onOpenLearn = { navController.navigate(Routes.LEARN) },
                onOpenDevotional = { navController.navigate(Routes.devotionalRoute()) },
                onOpenPrayer = { navController.navigate(Routes.prayRoute()) },
                onOpenWord = { navController.navigate(Routes.devotionalRoute()) },
                onOpenTestimonies = { navController.navigate(Routes.TESTIMONIES) },
                onOpenCircles = { navController.navigate(Routes.FELLOWSHIP) },
                onOpenStories = { navController.navigate(Routes.storiesRoute(it?.name)) },
                onCustomize = { navController.navigate(Routes.APPEARANCE) },
                onNavigateBottomNav = navigateToPrimary,
                phoneAiGuide = phoneAiSlot
) else if (homeStyle != com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.TODAY && homeStyle != com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle.PERSONAL) com.craftflowtechnologies.meetingmind.feature.today.FocusHome(
                rich = false,
                onOpenStories = { navController.navigate(Routes.storiesRoute(it?.name)) },
                viewModel = vm,
                onRecord = { navController.navigate(Routes.RECORDING) },
                onNewNote = { openNewNote(false) },
                onSearch = openSearch,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenProcessing = openProcessing,
                onOpenDevotional = { navController.navigate(Routes.devotionalRoute()) },
                onOpenTasks = { navController.navigate(Routes.TASKS) },
                onCustomize = { navController.navigate(Routes.APPEARANCE) },
                onNavigateBottomNav = navigateToPrimary,
                phoneAiGuide = phoneAiSlot
            ) else com.craftflowtechnologies.meetingmind.feature.today.TodayScreen(
                viewModel = vm,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenProcessing = openProcessing,
                onRecord = { navController.navigate(Routes.RECORDING) },
                onRecordType = { navController.navigate(Routes.recordTypeRoute(it)) },
                onRecordEvent = { noteId, type, title, speakers -> navController.navigate(Routes.recordEventRoute(noteId, type, title, speakers)) },
                onSearch = openSearch,
                onNavigateBottomNav = navigateToPrimary,
                onOpenDevotional = { navController.navigate(Routes.devotionalRoute()) },
                onOpenStories = { navController.navigate(Routes.storiesRoute(it?.name)) },
                onOpenFaith = { navController.navigate(Routes.FAITH) },
                onOpenWork = { navController.navigate(Routes.WORK) },
                onOpenStudy = { navController.navigate(Routes.LEARN) },
                onOpenLearn = { navController.navigate(Routes.LEARN) },
                onOpenPersonal = { navController.navigate(Routes.PERSONAL) },
                onOpenTasks = { navController.navigate(Routes.TASKS) },
                onOpenCircles = { navController.navigate(Routes.FELLOWSHIP) },
                homeCircles = homeCircles,
                onOpenCircle = { navController.navigate(Routes.circleDetailRoute(it)) },
                onStartCircle = { navController.navigate(Routes.circleCreateRoute()) },
                onRetryCircles = { homeCirclesVm?.retry() },
                onOpenPrayer = { navController.navigate(Routes.prayRoute()) },
                onOpenWord = { navController.navigate(Routes.devotionalRoute()) },
                onOpenTestimonies = { navController.navigate(Routes.TESTIMONIES) },
                onShare = { req ->
                    com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req
                    navController.navigate(Routes.SHARE)
                },
                onNewNote = { openNewNote(false) },
                onImport = { navController.navigate(Routes.IMPORT) },
                tourEnabled = com.craftflowtechnologies.meetingmind.feature.today.HomeTourEnabled,
                personal = personalHome,
                phoneAiGuide = phoneAiSlot
            )
            if (homePlanting && personalVm != null) com.craftflowtechnologies.meetingmind.feature.personal.PlantSheet(
                initialTitle = "", onDismiss = { homePlanting = false }, onPlant = { personalVm.plant(it); homePlanting = false }
            )
        }

        composable(Routes.SETUP) {
            PhoneAiScreen(
                onBack = { navController.popBackStack() },
                onOpenInternetMode = { navController.navigate(Routes.settingsGroupRoute("ai")) },
                initialJob = null
            )
        }

        // RECORDING
        composable(
            route = Routes.RECORDING_PATTERN,
            arguments = listOf(
                navArgument("noteId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("type") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("title") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("speakers") { type = NavType.IntType; defaultValue = -1 }
            )
        ) { backStackEntry ->
            val vm: RecordingViewModel = viewModel()
            RecordingScreen(
                viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onRecordingComplete = { meetingId, audioPath, durationMs ->
                    val route = Routes.processingRoute(meetingId, audioPath, durationMs)
                    navController.navigate(route) {
                        popUpTo(Routes.RECORDING_PATTERN) { inclusive = true }
                    }
                },
                targetNoteId = backStackEntry.arguments?.getString("noteId"),
                initialType = backStackEntry.arguments?.getString("type")?.let { t -> RecordingType.entries.firstOrNull { it.name == t } },
                initialTitle = backStackEntry.arguments?.getString("title")?.takeIf { it.isNotBlank() },
                initialSpeakers = backStackEntry.arguments?.getInt("speakers")?.takeIf { it > 0 },
                setupNotice = {
                    val setupVm: com.craftflowtechnologies.meetingmind.feature.setup.SetupViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
                    val setup by setupVm.state.collectAsState()
                    setup?.takeIf { it.needsAttention }?.let { st ->
                        com.craftflowtechnologies.meetingmind.feature.setup.SetupBanner(st, onClick = { navController.navigate(Routes.SETUP) })
                    }
                }
            )
        }

        // LEARN: home, course, lesson, listen and practice live in feature/learn/LearnRoutes.kt (learnGraph).

        composable(
            route = Routes.LEARN_EXAM,
            arguments = listOf(
                navArgument("goalId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("courseId") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            com.craftflowtechnologies.meetingmind.feature.learn.exam.ExamPlanHost(
                goalId = entry.arguments?.getString("goalId"),
                courseId = entry.arguments?.getString("courseId"),
                nav = com.craftflowtechnologies.meetingmind.feature.learn.learnExamNavigation(navController)
            )
        }

        // PERSONAL — "Your garden": the day's question, practices as plants, and the places for every Sanctuary capability (GardenPlace).
        composable(Routes.PERSONAL) {
            // Inside Personal its own bar replaces the app's: Home leaves, the places move within.
            com.craftflowtechnologies.meetingmind.feature.personal.PersonalSpace(com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.GARDEN, personalNav) {
                com.craftflowtechnologies.meetingmind.feature.personal.PersonalHost(personalNav)
            }
        }
        composable(Routes.PERSONAL_SEEDS) {
            com.craftflowtechnologies.meetingmind.feature.personal.PersonalSpace(com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.SEEDS, personalNav) {
                com.craftflowtechnologies.meetingmind.feature.personal.seeds.SeedJarHost(
                    onBack = { navController.popBackStack() },
                    onOpenNote = { navController.navigate(Routes.seedRoute(it)) },
                    onCaptureIdea = { navController.navigate(Routes.PERSONAL_SEED_PLANT) },
                    onSayIdea = { navController.navigate(Routes.PERSONAL_SEED_SAY) }
                )
            }
        }
        composable(Routes.PERSONAL_SEED_PLANT) {
            com.craftflowtechnologies.meetingmind.feature.personal.seeds.PlantSeedHost(
                onBack = { navController.popBackStack() },
                onPlanted = { id -> navController.navigate(Routes.seedRoute(id)) { popUpTo(Routes.PERSONAL_SEED_PLANT) { inclusive = true } } }
            )
        }
        // "Say a seed": the same planting page, with the microphone already listening.
        composable(Routes.PERSONAL_SEED_SAY) {
            com.craftflowtechnologies.meetingmind.feature.personal.seeds.PlantSeedHost(
                onBack = { navController.popBackStack() },
                onPlanted = { id -> navController.navigate(Routes.seedRoute(id)) { popUpTo(Routes.PERSONAL_SEED_SAY) { inclusive = true } } },
                startVoice = true
            )
        }
        composable(route = Routes.PERSONAL_SEED, arguments = listOf(navArgument("noteId") { type = NavType.StringType })) { entry ->
            com.craftflowtechnologies.meetingmind.feature.personal.seeds.SeedCardHost(
                noteId = entry.arguments?.getString("noteId").orEmpty(),
                onBack = { navController.popBackStack() },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onGrow = { navController.navigate(Routes.PERSONAL) { launchSingleTop = true } }
            )
        }
        composable(Routes.PERSONAL_SKY) {
            com.craftflowtechnologies.meetingmind.feature.personal.PersonalSpace(com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.SKY, personalNav) {
                com.craftflowtechnologies.meetingmind.feature.personal.sky.SkyHost(
                    onBack = { navController.popBackStack() },
                    onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                    onUpgrade = { navController.navigate(Routes.paywallRoute("PREMIUM_ACTION")) },
                    onOpenSetup = { navController.navigate(Routes.SETUP) }
                )
            }
        }
        composable(Routes.PERSONAL_PRACTICES) {
            com.craftflowtechnologies.meetingmind.feature.personal.PersonalSpace(com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.PRACTICES, personalNav) {
                com.craftflowtechnologies.meetingmind.feature.personal.PracticesHost(personalNav)
            }
        }
        composable(
            route = Routes.PERSONAL_JOURNAL,
            arguments = listOf(
                navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("write") { type = NavType.BoolType; defaultValue = false }
            )
        ) { entry ->
            val question = entry.arguments?.getString("q")?.takeIf { it.isNotBlank() }
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalHost(
                    prompt = question,
                    startWriting = entry.arguments?.getBoolean("write") == true,
                    onClose = { navController.popBackStack() },
                    onTalk = { q ->
                        navController.navigate(Routes.lanternRoute(q)) { popUpTo(Routes.PERSONAL_JOURNAL) { inclusive = true } }
                    },
                    onOpenNote = { id ->
                        navController.navigate(Routes.noteRoute(id)) { popUpTo(Routes.PERSONAL_JOURNAL) { inclusive = true } }
                    },
                    onOpenPages = { navController.navigate(Routes.PERSONAL_JOURNAL_PAGES) { launchSingleTop = true } }
                )
            }
        }
        composable(Routes.PERSONAL_JOURNAL_PAGES) {
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalPagesHost(
                    onClose = { navController.popBackStack() },
                    onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                    onWrite = { navController.navigate(Routes.journalRoute()) { popUpTo(Routes.PERSONAL_JOURNAL_PAGES) { inclusive = true } } }
                )
            }
        }
        // The journal (feature/personal/journal): home sits in Personal's bar; the rest are full screens.
        composable(Routes.PERSONAL_JOURNAL_HOME) {
            com.craftflowtechnologies.meetingmind.feature.personal.PersonalSpace(com.craftflowtechnologies.meetingmind.feature.personal.PersonalPlace.JOURNAL, personalNav) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                    com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalHomeHost(viewModel(), journalNav)
                }
            }
        }
        composable(
            route = Routes.PERSONAL_JOURNAL_SPEAK,
            arguments = listOf(navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { entry ->
            val question = entry.arguments?.getString("q")?.takeIf { it.isNotBlank() }
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalSpeakHost(
                    prompt = question,
                    recorder = viewModel(),
                    journal = viewModel(),
                    onClose = { navController.popBackStack() },
                    onOpenPage = { id ->
                        navController.navigate(Routes.journalPageRoute(id)) { popUpTo(Routes.PERSONAL_JOURNAL_SPEAK) { inclusive = true } }
                    },
                    onOpenSetup = { navController.navigate(Routes.SETUP) }
                )
            }
        }
        composable(
            route = Routes.PERSONAL_JOURNAL_PAGE,
            arguments = listOf(navArgument("noteId") { type = NavType.StringType })
        ) { entry ->
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalPageHost(
                    noteId = entry.arguments?.getString("noteId").orEmpty(),
                    journal = viewModel(),
                    onBack = { navController.popBackStack() },
                    onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                    onSeal = journalNav.onSeal
                )
            }
        }
        composable(Routes.PERSONAL_JOURNAL_SHELF) {
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalShelfHost(viewModel(), journalNav)
            }
        }
        composable(Routes.PERSONAL_JOURNAL_MEMORY) {
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalMemoryHost(viewModel(), journalNav)
            }
        }
        composable(route = Routes.PERSONAL_JOURNAL_SEAL, arguments = listOf(navArgument("noteId") { type = NavType.StringType })) { entry ->
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalSealHost(entry.arguments?.getString("noteId").orEmpty(), viewModel(), journalNav)
            }
        }
        composable(
            route = Routes.PERSONAL_JOURNAL_VOLUME,
            arguments = listOf(
                navArgument("year") { type = NavType.IntType; defaultValue = -1 },
                navArgument("book") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVolumeHost(
                    year = entry.arguments?.getInt("year")?.takeIf { it > 0 },
                    book = entry.arguments?.getString("book")?.takeIf { it.isNotBlank() },
                    journal = viewModel(), nav = journalNav
                )
            }
        }
        composable(Routes.PERSONAL_JOURNAL_BOOK) {
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalBookHost(viewModel(), journalNav)
            }
        }
        composable(Routes.PERSONAL_JOURNAL_ASK) {
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalAskHost(viewModel(), journalNav)
            }
        }
        composable(Routes.PERSONAL_JOURNAL_HELPERS) {
            com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate(onBack = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalHelpersHost(viewModel(), journalNav)
            }
        }
        composable(
            route = Routes.LANTERN,
            arguments = listOf(navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { entry ->
            val question = entry.arguments?.getString("q")?.takeIf { it.isNotBlank() }
                ?: remember { com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenQuestions.forNow() }
            val vm: RecordingViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.personal.lantern.LanternHost(
                question = question,
                viewModel = vm,
                onClose = { navController.popBackStack() },
                onComplete = { meetingId, audioPath, durationMs ->
                    navController.navigate(Routes.processingRoute(meetingId, audioPath, durationMs)) {
                        popUpTo(Routes.LANTERN) { inclusive = true }
                    }
                },
                onWriteInstead = {
                    navController.navigate(Routes.journalRoute(question)) { popUpTo(Routes.LANTERN) { inclusive = true } }
                }
            )
        }

        // FAITH — one view model shared by the space and its two sub-pages, all behind the optional lock.
        composable(Routes.FAITH) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
            FaithSpaceScaffold(selected = "faith", onSelect = openFaithPlace, onHome = goHome) {
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.FaithTab(
                    world = { showPage ->
                        com.craftflowtechnologies.meetingmind.feature.world.ui.FaithWorldRoute(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onOpen = { door -> openFaithDoor(door, showPage) }
                        )
                    }
                ) { showWorld ->
                    com.craftflowtechnologies.meetingmind.feature.faith.FaithScreen(
                        viewModel = vm,
                        onNavigateBack = { navController.popBackStack() },
                        onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                        onRecordSermon = { navController.navigate(Routes.recordTypeRoute(RecordingType.SERMON)) },
                        onOpenJourney = { navController.navigate(Routes.FAITH_JOURNEY) },
                        onOpenScripture = { navController.navigate(Routes.FAITH_SCRIPTURE) },
                        onOpenBible = { navController.navigate(Routes.BIBLE_HOME) },
                        onReadPassage = { navController.navigate(Routes.bibleRoute(it.passageId())) },
                        onGuideToday = { r -> navController.navigate(Routes.bibleSessionRoute(r.passageId(), "today")) },
                        onOpenDevotional = { navController.navigate(Routes.devotionalRoute()) },
                        onShare = { req -> com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req; navController.navigate(Routes.SHARE) },
                        onPrayWithMe = { navController.navigate(Routes.prayRoute()) },
                        onOpenPlans = { navController.navigate(Routes.PLANS) },
                        onOpenPrayerList = { navController.navigate(Routes.PRAYER_LIST) },
                        onOpenTasks = { navController.navigate(Routes.TASKS) },
                        onOpenFellowship = { navController.navigate(Routes.FELLOWSHIP) },
                        onOpenTestimonies = { navController.navigate(Routes.TESTIMONIES) },
                        onOpenWorld = showWorld
                    )
                }
            }
            }
        }
        // Faith as a valley: each place opens a screen above, unchanged. Behind the Faith lock, as they are.
        composable(Routes.FAITH_WORLD) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.world.ui.FaithWorldRoute(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpen = { door ->
                        openFaithDoor(door) { navController.popBackStack() }
                    }
                )
            }
        }
        composable(Routes.VERSE) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel()
            val verse by vm.verseOfTheDay.collectAsState()
            com.craftflowtechnologies.meetingmind.feature.faith.VerseBoardScreen(
                verse, onRead = { navController.navigate(Routes.bibleRoute(it.passageId())) },
                onPray = { navController.navigate(Routes.prayRoute()) }, onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.FAITH_STUDY) {
            val bibleVm: com.craftflowtechnologies.meetingmind.feature.bible.BibleHomeViewModel = viewModel()
            val faithVm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel()
            val bible by bibleVm.state.collectAsState()
            val verse by faithVm.verseOfTheDay.collectAsState()
            // Where they are reading, else today's verse, else the vine and the branches.
            val passage = bible.place ?: verse?.reference ?: com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser.parse("John 15")!!
            com.craftflowtechnologies.meetingmind.feature.faith.StudyTreeScreen(
                passage.display(),
                onSession = { navController.navigate(Routes.bibleSessionRoute(passage.passageId(), it)) },
                onNeed = { need ->
                    val pick = com.craftflowtechnologies.meetingmind.core.biblestudy.NeedPassages.pick(need, java.time.LocalDate.now().toEpochDay())
                    navController.navigate(Routes.bibleSessionRoute(pick.reference.passageId(), "need", need = need.key))
                },
                onJournal = { navController.navigate(Routes.BIBLE_JOURNAL) }, onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.FAITH_MAKE) {
            val faithVm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel()
            val verse by faithVm.verseOfTheDay.collectAsState()
            com.craftflowtechnologies.meetingmind.feature.faith.MakeScreen(
                verse?.reference?.display(),
                onTestimony = { navController.navigate(Routes.TESTIMONIES) }, onRequest = { navController.navigate(Routes.PRAYER_LIST) },
                onJournal = { navController.navigate(Routes.BIBLE_JOURNAL) }, onBack = { navController.popBackStack() },
                onWrite = { navController.navigate(Routes.FAITH_WRITE) }
            )
        }
        composable(Routes.PRAY_WAYS) {
            val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                val scripture = remember { com.craftflowtechnologies.meetingmind.core.scripture.ScriptureService(appContext) }
                val (reminderSettings, setReminders) = com.craftflowtechnologies.meetingmind.feature.faith.rememberPrayerReminders()
                com.craftflowtechnologies.meetingmind.feature.faith.PrayWaysScreen(
                    com.craftflowtechnologies.meetingmind.core.prayer.PrayerGarden.inFilesDir(appContext.filesDir),
                    loadPassage = { (scripture.passage(it) as? com.craftflowtechnologies.meetingmind.core.scripture.PassageResult.Found)?.passage },
                    onRead = { navController.navigate(Routes.bibleRoute(it.passageId())) },
                    onGarden = { navController.navigate(Routes.PRAYER_GARDEN) }, onBack = { navController.popBackStack() },
                    reminders = reminderSettings, onReminders = setReminders
                )
            }
        }
        composable(Routes.PRAYER_GARDEN) {
            val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.PrayerGardenScreen(
                    com.craftflowtechnologies.meetingmind.core.prayer.PrayerGarden.inFilesDir(appContext.filesDir),
                    onWays = { navController.navigate(Routes.PRAY_WAYS) }, onTestimony = { navController.navigate(Routes.FAITH_WRITE) },
                    onBack = { navController.popBackStack() }, onLookBack = { navController.navigate(Routes.LOOK_BACK) }
                )
            }
        }
        composable(Routes.FAITH_WRITE) {
            val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                val notes = remember { com.craftflowtechnologies.meetingmind.core.repository.NoteRepository(appContext, com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase.getInstance(appContext)) }
                val faithVm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel()
                val faithNotes by faithVm.faithNotes.collectAsState()
                val create = com.craftflowtechnologies.meetingmind.feature.create.rememberCreateController()
                com.craftflowtechnologies.meetingmind.feature.create.CreateHost(create)
                com.craftflowtechnologies.meetingmind.feature.faith.WriteScreen(
                    blessings = faithNotes.count { it.workflow == com.craftflowtechnologies.meetingmind.core.model.RecordingType.GRATITUDE },
                    save = { kind, answers -> com.craftflowtechnologies.meetingmind.feature.faith.saveWritten(notes, kind, answers) },
                    onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                    onPrayerList = { navController.navigate(Routes.PRAYER_LIST) },
                    onWall = { navController.navigate(Routes.TESTIMONIES) },
                    onLookBack = { navController.navigate(Routes.LOOK_BACK) },
                    onCard = { create.open(com.craftflowtechnologies.meetingmind.core.create.CreateSeed(com.craftflowtechnologies.meetingmind.core.create.CreateSourceKind.SELECTED_TEXT, text = it.take(220))) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.PRAYER_REMINDERS) {
            val (settings, set) = com.craftflowtechnologies.meetingmind.feature.faith.rememberPrayerReminders()
            com.craftflowtechnologies.meetingmind.feature.faith.PrayerRemindersScreen(settings, set) { navController.popBackStack() }
        }
        composable(Routes.LOOK_BACK) {
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.LookBackRoute(
                    onNote = { navController.navigate(Routes.noteRoute(it)) },
                    onVerse = { navController.navigate(Routes.bibleRoute(it.passageId())) },
                    onGarden = { navController.navigate(Routes.PRAYER_GARDEN) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.STILL) {
            com.craftflowtechnologies.meetingmind.feature.faith.StillScreen(
                onRead = { navController.navigate(Routes.bibleRoute(it)) },
                onPray = { navController.navigate(Routes.prayRoute()) },
                onDone = { navController.popBackStack() }
            )
        }
        composable(Routes.SERMONS) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.sermons.SermonsViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.sermons.SermonsScreen(
                    viewModel = vm,
                    onRecord = { navController.navigate(Routes.recordTypeRoute(RecordingType.SERMON)) },
                    onOpen = { navController.navigate(Routes.sermonPageRoute(it)) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.SERMON_PAGE) { entry ->
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.sermons.SermonsViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.sermons.SermonPageScreen(
                    viewModel = vm,
                    noteId = entry.arguments?.getString("noteId").orEmpty(),
                    onReadNotes = { navController.navigate(Routes.noteRoute(it)) },
                    onListen = { meetingId, atMs -> navController.navigate(Routes.meetingDetailRoute(meetingId, atMs)) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.TESTIMONIES) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.TestimoniesFeedScreen(
                    viewModel = vm,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNote = { id -> navController.navigate(Routes.noteRoute(id)) },
                    onNewTestimony = { navController.navigate(Routes.recordTypeRoute(RecordingType.TESTIMONY)) },
                    onShare = { req ->
                        com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req
                        navController.navigate(Routes.SHARE)
                    }
                )
            }
        }
        // Circles v2 (docs/mvp/FAITH_V2.md): the Fellowship entry points open the new Circles list.
        composable(Routes.FELLOWSHIP) {
            val inviteCode by com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.pendingCode.collectAsState()
            com.craftflowtechnologies.meetingmind.feature.circles2.CirclesListScreen(
                onBack = { navController.popBackStack() },
                onOpenCircle = { circleId -> navController.navigate(Routes.circleDetailRoute(circleId)) },
                onCreate = { navController.navigate(Routes.circleCreateRoute()) },
                initialCode = inviteCode,
                onInitialCodeHandled = { com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.consume() },
                onCreateInSpace = { sp -> navController.navigate(Routes.circleCreateRoute(sp)) }
            )
        }
        composable(
            Routes.CIRCLE_CREATE,
            arguments = listOf(navArgument("space") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { entry ->
            val initialSpace = entry.arguments?.getString("space")
            com.craftflowtechnologies.meetingmind.feature.circles2.CreateCircleScreen(
                onBack = { navController.popBackStack() },
                onCreated = { circleId ->
                    navController.navigate(Routes.circleDetailRoute(circleId)) { popUpTo(Routes.CIRCLE_CREATE) { inclusive = true } }
                },
                initialSpace = initialSpace
            )
        }
        composable(
            Routes.CIRCLE_DETAIL,
            arguments = listOf(navArgument("circleId") { type = NavType.StringType })
        ) { entry ->
            com.craftflowtechnologies.meetingmind.feature.circles2.CircleHomeScreen(
                circleId = entry.arguments?.getString("circleId").orEmpty(),
                onBack = { navController.popBackStack() },
                onOpenChurchPlans = { navController.navigate(Routes.paywallRoute("CHURCH", "CHURCH")) { launchSingleTop = true } }
            )
        }
        composable(
            Routes.STORIES,
            arguments = listOf(navArgument("start") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { backStackEntry ->
            val vm: com.craftflowtechnologies.meetingmind.feature.stories.StoriesViewModel = viewModel()
            val start = backStackEntry.arguments?.getString("start")?.let { s -> com.craftflowtechnologies.meetingmind.feature.stories.StoryKind.entries.firstOrNull { it.name == s } }
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.stories.StoriesScreen(
                    viewModel = vm,
                    startAt = start,
                    onClose = { navController.popBackStack() },
                    onOpen = { o ->
                        navController.popBackStack()
                        when (o) {
                            com.craftflowtechnologies.meetingmind.feature.stories.StoryOpen.Devotional -> navController.navigate(Routes.devotionalRoute())
                            is com.craftflowtechnologies.meetingmind.feature.stories.StoryOpen.Note -> navController.navigate(Routes.noteRoute(o.id))
                            is com.craftflowtechnologies.meetingmind.feature.stories.StoryOpen.Recording -> navController.navigate(Routes.meetingDetailRoute(o.id))
                            is com.craftflowtechnologies.meetingmind.feature.stories.StoryOpen.Passage -> navController.navigate(Routes.bibleRoute(o.reference.passageId()))
                        }
                    },
                    onPray = { navController.popBackStack(); navController.navigate(Routes.devotionalRoute("prayer")) },
                    onShare = { story ->
                        val c = story.share ?: com.craftflowtechnologies.meetingmind.core.share.ShareCardContent(
                            eyebrow = story.eyebrow,
                            text = if (story.body.isNotBlank()) story.body else story.lines.joinToString("\n"),
                            reference = story.title,
                            attribution = story.footer,
                            quoted = story.quoted
                        )
                        com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = com.craftflowtechnologies.meetingmind.feature.share.ShareRequest(c, theme = story.title ?: story.body.take(160), background = story.background)
                        navController.navigate(Routes.SHARE)
                    }
                )
            }
        }
        composable(Routes.PRAY, arguments = listOf(navArgument("mode") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
            val vm: com.craftflowtechnologies.meetingmind.feature.prayer.PrayWithMeViewModel = viewModel()
            val mode = entry.arguments?.getString("mode")?.let { m -> com.craftflowtechnologies.meetingmind.core.prayer.PrayMode.entries.firstOrNull { it.name == m } }
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.prayer.PrayWithMeScreen(
                    viewModel = vm, startMode = mode,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onShortWays = { navController.navigate(Routes.PRAY_WAYS) },
                    onGarden = { navController.navigate(Routes.PRAYER_GARDEN) },
                    onReminders = { navController.navigate(Routes.PRAYER_REMINDERS) }
                )
            }
        }
        composable(Routes.PLANS) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.FaithExtrasViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
            FaithSpaceScaffold(selected = "plans", onSelect = openFaithPlace, onHome = goHome) {
            // A plan day opens as a guided session, not just text; finishing it ticks the day off.
            val readDay: (com.craftflowtechnologies.meetingmind.core.faith.ReadingPlan, Int) -> Unit = { plan, day ->
                navController.navigate(Routes.bibleSessionRoute(plan.days[day].first().passageId(), "plan", plan = plan.id, day = day))
            }
            com.craftflowtechnologies.meetingmind.feature.faith.PlanTrailScreen(vm, onBack = { navController.popBackStack() }, onReadDay = readDay) {
                com.craftflowtechnologies.meetingmind.feature.faith.ReadingPlansScreen(
                    vm, onNavigateBack = { navController.popBackStack() }, onRead = { navController.navigate(Routes.bibleRoute(it.passageId())) },
                    onReadDay = readDay
                )
            }
            }
        }
        composable(com.craftflowtechnologies.meetingmind.feature.settings.companion.CompanionSettingsRoute) {
            com.craftflowtechnologies.meetingmind.feature.settings.companion.CompanionSettingsScreen(onNavigateBack = { navController.popBackStack() })
        }
        composable(Routes.APPEARANCE) {
            val vm: com.craftflowtechnologies.meetingmind.feature.settings.AppearanceViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.settings.AppearanceScreen(vm, onNavigateBack = { navController.popBackStack() })
        }
        composable(Routes.LANGUAGE) {
            val vm: com.craftflowtechnologies.meetingmind.feature.settings.LanguageSelectionViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.settings.LanguageSelectionScreen(vm, onNavigateBack = { navController.popBackStack() })
        }
        composable(
            Routes.TASKS_OPEN,
            arguments = listOf(
                navArgument("task") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("list") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            val vm: com.craftflowtechnologies.meetingmind.feature.tasks.TasksViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.tasks.TasksScreen(
                vm, onNavigateBack = { navController.popBackStack() },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenRecording = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                initialTaskId = entry.arguments?.getString("task"),
                initialListId = entry.arguments?.getString("list")
            )
        }
        composable(Routes.TASKS_PLAN) {
            val vm: com.craftflowtechnologies.meetingmind.feature.tasks.TasksViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.tasks.TasksScreen(
                vm, onNavigateBack = { navController.popBackStack() },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenRecording = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                plan = true
            )
        }
        composable(Routes.TASKS) {
            val vm: com.craftflowtechnologies.meetingmind.feature.tasks.TasksViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.tasks.TasksScreen(
                vm, onNavigateBack = { navController.popBackStack() },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenRecording = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) }
            )
        }
        composable(Routes.PRAYER_LIST) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.FaithExtrasViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
            FaithSpaceScaffold(selected = "prayer", onSelect = openFaithPlace, onHome = goHome) {
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.PrayerListScreen(
                    vm,
                    onNavigateBack = { navController.popBackStack() },
                    onShareCard = { req ->
                        com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req
                        navController.navigate(Routes.SHARE)
                    }
                )
            }
            }
        }
        composable(Routes.SHARE) {
            val request = remember { com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending }
            if (request == null) LaunchedEffect(Unit) { navController.popBackStack() }
            else com.craftflowtechnologies.meetingmind.feature.share.ShareStudioScreen(request = request, onNavigateBack = { navController.popBackStack() })
        }
        composable(
            Routes.STUDY,
            arguments = listOf(
                navArgument("noteId") { type = NavType.StringType },
                navArgument("meeting") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("ref") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            val noteId = entry.arguments?.getString("noteId").orEmpty()
            val app = context.applicationContext as android.app.Application
            val editor: com.craftflowtechnologies.meetingmind.feature.notes.editor.NoteEditorViewModel = viewModel(
                key = "study-note-$noteId",
                factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                        com.craftflowtechnologies.meetingmind.feature.notes.editor.NoteEditorViewModel(app, noteId) as T
                }
            )
            val study: com.craftflowtechnologies.meetingmind.feature.study.StudyWorkspaceViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.study.StudyWorkspaceScreen(
                editor = editor, vm = study, noteId = noteId,
                meetingId = entry.arguments?.getString("meeting"),
                initialRef = entry.arguments?.getString("ref")?.let { com.craftflowtechnologies.meetingmind.core.scripture.PassageIds.parse(it) },
                onNavigateBack = { navController.popBackStack() },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenRecording = { m, ms -> navController.navigate(Routes.meetingDetailRoute(m, ms)) }
            )
        }
        composable(Routes.DEVOTIONAL_ARCHIVE) {
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.devotional.DevotionalArchiveScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpen = { navController.navigate(Routes.pastDevotionalRoute(it)) }
                )
            }
        }
        composable(Routes.DEVOTIONAL, arguments = listOf(
            navArgument("play") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("note") { type = NavType.StringType; nullable = true; defaultValue = null }
        )) { entry ->
            val vm: com.craftflowtechnologies.meetingmind.feature.devotional.DevotionalViewModel = viewModel()
            val past = entry.arguments?.getString("note")
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                val page: @Composable () -> Unit = {
    com.craftflowtechnologies.meetingmind.feature.devotional.DevotionalScreen(
                        viewModel = vm,
                        pastNoteId = past,
                        onArchive = { navController.navigate(Routes.DEVOTIONAL_ARCHIVE) },
                        onNavigateBack = { navController.popBackStack() },
                        onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                        onReadPassage = { navController.navigate(Routes.bibleRoute(it.passageId())) },
                        onShare = { req -> com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req; navController.navigate(Routes.SHARE) },
                        playOnOpen = entry.arguments?.getString("play"),
                        onLive = { mode -> navController.navigate(Routes.prayRoute(mode.name)) },
                        onCreateCircle = { navController.navigate(Routes.circleCreateRoute("faith")) }
                    )
                }
                val playOnOpen = entry.arguments?.getString("play")
                // Today's, opened plainly, is walked; an old one, or one asked to play, opens as the page.
                if (past != null || playOnOpen != null) page() else {
                    val state by vm.state.collectAsState()
                    com.craftflowtechnologies.meetingmind.feature.devotional.DevotionalWalk(
                        vm, state, onBack = { navController.popBackStack() },
                        onReadPassage = { navController.navigate(Routes.bibleRoute(it.passageId())) }, classic = page
                    )
                }
            }
        }
        composable(
            Routes.BIBLE,
            arguments = listOf(
                navArgument("ref") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("search") { type = NavType.BoolType; defaultValue = false }
            )
        ) { backStackEntry ->
            val vm: com.craftflowtechnologies.meetingmind.feature.bible.BibleViewModel = viewModel()
            val ref = backStackEntry.arguments?.getString("ref")?.let { com.craftflowtechnologies.meetingmind.core.scripture.PassageIds.parse(it) }
            com.craftflowtechnologies.meetingmind.feature.bible.BibleScreen(
                viewModel = vm,
                initialReference = ref,
                onNavigateBack = { navController.popBackStack() },
                // "Guide me" on a selection starts Walk me through it (SOAP or Verse by verse).
                onGuide = { r -> navController.navigate(Routes.bibleSessionRoute(r.passageId(), "walk")) },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onShareCard = { req -> com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req; navController.navigate(Routes.SHARE) },
                startInSearch = backStackEntry.arguments?.getBoolean("search") == true
            )
        }
        composable(Routes.BIBLE_HOME) {
            val vm: com.craftflowtechnologies.meetingmind.feature.bible.BibleHomeViewModel = viewModel()
            FaithSpaceScaffold(selected = "bible", onSelect = openFaithPlace, onHome = goHome) {
            com.craftflowtechnologies.meetingmind.feature.bible.BibleHomeScreen(
                vm,
                com.craftflowtechnologies.meetingmind.feature.bible.BibleHomeActions(
                    onBack = { navController.popBackStack() },
                    onSearch = { navController.navigate(Routes.bibleRoute(search = true)) },
                    onRead = { r -> navController.navigate(Routes.bibleRoute(r?.passageId())) },
                    onGuideToday = { r -> navController.navigate(Routes.bibleSessionRoute(r.passageId(), "today")) },
                    onNeed = { need ->
                        val pick = com.craftflowtechnologies.meetingmind.core.biblestudy.NeedPassages.pick(need, java.time.LocalDate.now().toEpochDay())
                        navController.navigate(Routes.bibleSessionRoute(pick.reference.passageId(), "need", need = need.key))
                    },
                    onWalkThrough = { r -> navController.navigate(Routes.bibleSessionRoute(r.passageId(), "walk")) },
                    onPlanDay = { p -> navController.navigate(Routes.bibleSessionRoute(p.reference.passageId(), "plan", plan = p.planId, day = p.dayIndex)) },
                    onAllPlans = { navController.navigate(Routes.PLANS) },
                    onJournal = { navController.navigate(Routes.BIBLE_JOURNAL) }
                )
            )
            }
        }
        composable(
            Routes.BIBLE_SESSION,
            arguments = listOf(
                navArgument("ref") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("kind") { type = NavType.StringType; defaultValue = "walk" },
                navArgument("need") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("plan") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("day") { type = NavType.IntType; defaultValue = -1 }
            )
        ) { entry ->
            val vm: com.craftflowtechnologies.meetingmind.feature.bible.GuidedSessionViewModel = viewModel()
            val passage = entry.arguments?.getString("ref")?.let { com.craftflowtechnologies.meetingmind.core.scripture.PassageIds.parse(it) }
            if (passage == null) { LaunchedEffect(Unit) { navController.popBackStack() } } else {
                val kindKey = entry.arguments?.getString("kind")
                val kind = com.craftflowtechnologies.meetingmind.core.biblestudy.SessionKind.byKey(kindKey) ?: com.craftflowtechnologies.meetingmind.core.biblestudy.SessionKind.SOAP
                LaunchedEffect(Unit) {
                    vm.start(
                        com.craftflowtechnologies.meetingmind.core.biblestudy.SessionRequest(
                            kind, passage, com.craftflowtechnologies.meetingmind.core.biblestudy.Need.byKey(entry.arguments?.getString("need")),
                            entry.arguments?.getString("plan"), entry.arguments?.getInt("day")?.takeIf { it >= 0 }
                        ),
                        walk = kindKey == "walk"
                    )
                }
                com.craftflowtechnologies.meetingmind.feature.bible.GuidedSessionScreen(
                    vm, onClose = { navController.popBackStack() },
                    onOpenReader = { r -> navController.navigate(Routes.bibleRoute(r.passageId())) },
                    onOpenNote = { navController.navigate(Routes.noteRoute(it)) }
                )
            }
        }
        composable(Routes.BIBLE_JOURNAL) {
            val vm: com.craftflowtechnologies.meetingmind.feature.bible.StudyJournalViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.bible.StudyJournalScreen(vm, onBack = { navController.popBackStack() }, onOpenNote = { navController.navigate(Routes.noteRoute(it)) })
        }
        composable(Routes.FAITH_JOURNEY) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.FaithJourneyScreen(vm, onNavigateBack = { navController.popBackStack() }, onOpenNote = { navController.navigate(Routes.noteRoute(it)) })
            }
        }
        composable(Routes.FAITH_SCRIPTURE) {
            val vm: com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
            com.craftflowtechnologies.meetingmind.feature.faith.FaithLockGate(onCancel = { navController.popBackStack() }) {
                com.craftflowtechnologies.meetingmind.feature.faith.FaithScriptureScreen(vm, onNavigateBack = { navController.popBackStack() }, onOpenNote = { navController.navigate(Routes.noteRoute(it)) })
            }
        }

        // NOTES
        composable(Routes.NOTES) {
            val app = context.applicationContext as android.app.Application
            val vm = remember { com.craftflowtechnologies.meetingmind.feature.notes.NotesViewModel(app, com.craftflowtechnologies.meetingmind.feature.notes.NotesScope.All) }
            com.craftflowtechnologies.meetingmind.feature.notes.NotesScreen(
                viewModel = vm,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenNotebook = { navController.navigate(Routes.notebookRoute(it)) },
                onOpenArchive = { navController.navigate(Routes.NOTES_ARCHIVE) },
                onOpenNoteIn = { id, view -> navController.navigate(Routes.noteRoute(id, view = view)) },
                onOpenRecording = { navController.navigate(Routes.meetingDetailRoute(it)) },
                onNavigateBack = null,
                onNavigateBottomNav = navigateToPrimary,
                onOpenFaith = { navController.navigate(Routes.FAITH) },
                onOpenWork = { navController.navigate(Routes.WORK) },
                onOpenTrash = { navController.navigate(Routes.NOTES_TRASH) },
                onRecord = { navController.navigate(Routes.RECORDING) },
                onOpenPaywall = { trigger, feature -> navController.navigate(Routes.paywallRoute(trigger.name, feature?.name)) }
            )
        }

        // STUDY (docs/mvp/STUDY_AUDIT.md)
        learnGraph(navController, onSearch = openSearch, onNavigateBottomNav = navigateToPrimary)

        // GARDEN PLACES: one page per Sanctuary capability (feature/personal/garden/GardenPlace.kt).
        composable(
            route = Routes.GARDEN_PLACE,
            arguments = listOf(navArgument("place") { type = NavType.StringType })
        ) { entry ->
            val place = com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace.fromRouteName(entry.arguments?.getString("place"))
            if (place == null) {
                // A link to a page that no longer exists (an old Rituals or Journeys shortcut) opens nothing.
                androidx.compose.runtime.LaunchedEffect(Unit) { navController.popBackStack() }
                return@composable
            }
            val pvm: com.craftflowtechnologies.meetingmind.feature.personal.SanctuaryViewModel = viewModel()
            val sanctuary by pvm.uiState.collectAsState()
            // A new day since last time: today's ticks start again, in the world as on the page.
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
                pvm.refreshTodayIfNeeded()
                onPauseOrDispose {}
            }
            com.craftflowtechnologies.meetingmind.feature.world.ui.SanctuaryWorld(
                place = place,
                ui = sanctuary,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onBack = { navController.popBackStack() },
                menu = { com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL) }
            ) { com.craftflowtechnologies.meetingmind.feature.personal.GardenPlaceScreen(
                place = place,
                viewModel = pvm,
                onRecordJournal = { navController.navigate(Routes.recordTypeRoute(RecordingType.JOURNAL)) },
                onRecordIdea = { navController.navigate(Routes.recordTypeRoute(RecordingType.IDEA)) },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenYouTube = { youTubeSheet.controller.open(com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL) },
                onOpenPlace = { navController.navigate(it.route) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
                onHome = { navigateToPrimary(com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.HOME) },
                onOpenPaywall = { trigger, feature -> navController.navigate(Routes.paywallRoute(trigger.name, feature?.name)) }
            ) }
        }
        // The whole of Personal from above: tap a place to go there.
        composable(Routes.PERSONAL_WORLD) {
            com.craftflowtechnologies.meetingmind.feature.world.ui.WorldMapScreen(
                onPlace = { place ->
                    val route = com.craftflowtechnologies.meetingmind.feature.world.ui.worldRoute(place)
                    navController.popBackStack()
                    navController.navigate(route) {
                        popUpTo(Routes.PERSONAL) { inclusive = route == Routes.PERSONAL }
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
        // WORK (docs/PLAN_PROFESSIONAL.md §6–7)
        composable(Routes.WORK) {
            // One Work, two looks: 3D and Professional are the same pages (feature/work/room/WorkViews).
            if (!com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) workList()
            else com.craftflowtechnologies.meetingmind.feature.work.room.RoomHome(
                navController,
                onRecord = { navController.navigate(Routes.recordTypeRoute(com.craftflowtechnologies.meetingmind.core.model.RecordingType.MEETING)) },
                onWrite = { navController.navigate(Routes.noteRoute(it)) },
                onSearch = openSearch
            )
        }
        roomPages(navController)
                composable(Routes.PROJECT_PICTURE, arguments = listOf(navArgument("projectId") { type = NavType.StringType })) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            if (com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) {
                com.craftflowtechnologies.meetingmind.feature.work.room.RoomProject(navController, projectId)
                return@composable
            }
            val app = context.applicationContext as android.app.Application
            val pictureVm: com.craftflowtechnologies.meetingmind.feature.work.town.ProjectPictureViewModel =
                viewModel(factory = com.craftflowtechnologies.meetingmind.feature.work.town.ProjectPictureViewModel.factory(app, projectId))
            com.craftflowtechnologies.meetingmind.feature.work.town.ProjectPictureScreen(
                viewModel = pictureVm,
                actions = com.craftflowtechnologies.meetingmind.feature.work.town.PictureActions(
                    back = { navController.popBackStack() },
                    openNote = { navController.navigate(Routes.noteRoute(it)) },
                    add = { navController.navigate(Routes.dropItIn(projectId)) },
                    everything = { navController.navigate(Routes.projectRoute(projectId)) }
                )
            )
        }
        composable(Routes.WORK_LIST) {
            if (!com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) workList()
            else LaunchedEffect(Unit) { navController.navigate(Routes.WORK) { popUpTo(Routes.WORK_LIST) { inclusive = true }; launchSingleTop = true } }
        }
        composable(Routes.WEEKLY_REVIEW) {
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            com.craftflowtechnologies.meetingmind.feature.work.WeeklyReviewScreen(
                viewModel = vm, onNavigateBack = { navController.popBackStack() },
                onOpenContext = { t, id -> navController.navigate(Routes.context(t, id)) },
                onOpenBrief = { navController.navigate(Routes.brief(it.kind, it.scope.cacheKey.second)) },
                onOpenPro = { navController.navigate(Routes.paywallRoute("WEEKLY_REVIEW")) { launchSingleTop = true } },
                onOpenFriday = { navController.navigate(Routes.FRIDAY_WRAP) },
                onOpenProject = { navController.navigate(Routes.projectPictureRoute(it)) }
            )
        }
        composable(Routes.FRIDAY_WRAP) {
            com.craftflowtechnologies.meetingmind.feature.work.FridayWrapScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenWeeklyReview = { navController.navigate(Routes.WEEKLY_REVIEW) },
                onOpenPaywall = { navController.navigate(Routes.paywallRoute("PREMIUM_ACTION")) }
            )
        }
        composable(Routes.WORK_INBOX_ADD, arguments = listOf(
            navArgument("project") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("start") { type = NavType.StringType; nullable = true; defaultValue = null }
        )) { entry ->
            com.craftflowtechnologies.meetingmind.feature.work.InboxScreen(
                viewModel = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController), onNavigateBack = { navController.popBackStack() },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onImportAudio = { path -> navController.navigate(Routes.importFileRoute(path)) },
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onOpenProcessing = openProcessing,
                onOpenDocument = { id, page -> navController.navigate(Routes.documentRoute(id, page)) },
                onOpenProject = { navController.navigate(Routes.projectPictureRoute(it)) },
                projectId = entry.arguments?.getString("project")?.ifBlank { null }, start = entry.arguments?.getString("start")
            )
        }
        composable(Routes.WORK_INBOX) {
            if (com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) {
                com.craftflowtechnologies.meetingmind.feature.work.room.RoomInbox(navController, onImportAudio = { path -> navController.navigate(Routes.importFileRoute(path)) }, onOpenProcessing = openProcessing)
                return@composable
            }
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            com.craftflowtechnologies.meetingmind.feature.work.InboxScreen(
                viewModel = vm, onNavigateBack = { navController.popBackStack() },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onImportAudio = { path -> navController.navigate(Routes.importFileRoute(path)) },
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onOpenProcessing = openProcessing,
                onOpenDocument = { id, page -> navController.navigate(Routes.documentRoute(id, page)) },
                onOpenProject = { navController.navigate(Routes.projectRoute(it)) }
            )
        }
        composable(
            Routes.DOCUMENT,
            arguments = listOf(
                navArgument("itemId") { type = NavType.StringType },
                navArgument("page") { type = NavType.IntType; defaultValue = 1 }
            )
        ) { entry ->
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            val itemId = entry.arguments?.getString("itemId").orEmpty()
            val item by androidx.compose.runtime.produceState<com.craftflowtechnologies.meetingmind.core.database.InboxItemEntity?>(null, itemId) { value = vm.inboxItem(itemId) }
            val path = item?.uri
            if (path != null) {
                com.craftflowtechnologies.meetingmind.feature.work.DocumentViewerScreen(
                    itemId = itemId,
                    title = item?.title ?: "Document",
                    filePath = path,
                    onBack = { navController.popBackStack() },
                    initialPage = entry.arguments?.getInt("page") ?: 1
                )
            }
        }
        composable(Routes.IMPORT_FILE, arguments = listOf(
            navArgument("path") { type = NavType.StringType },
            navArgument("type") { type = NavType.StringType; nullable = true; defaultValue = null }
        )) { entry ->
            val vm: ImportViewModel = viewModel()
            // Navigation has already decoded the path once; a literal "%" in a file name makes a second decode throw.
            val rawPath = entry.arguments?.getString("path").orEmpty()
            val path = runCatching { URLDecoder.decode(rawPath, "UTF-8") }.getOrDefault(rawPath)
            val presetType = entry.arguments?.getString("type")?.let { t ->
                runCatching { com.craftflowtechnologies.meetingmind.core.model.RecordingType.valueOf(t) }.getOrNull()
            }
            LaunchedEffect(path) {
                if (com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser.isYouTubeUrl(path)) {
                    vm.handleYouTubeUrl(path)
                    // Loading the link resets the kind, so the choice is applied once it has loaded. A kind
                    // chosen in the video flow means "go": the watching screen follows straight on.
                    if (presetType != null) {
                        val loaded = vm.importState.first { it.youtubeUrl != null || it.error != null }
                        vm.selectRecordingType(presetType)
                        val meetingId = loaded.meetingId
                        val url = loaded.youtubeUrl
                        if (meetingId != null && url != null) {
                            vm.applyYouTubeChoice(presetType)
                            navController.navigate(Routes.processingRoute(meetingId, url, loaded.durationMs)) {
                                popUpTo(Routes.IMPORT_FILE) { inclusive = true }
                            }
                        }
                    }
                } else {
                    vm.handleSelectedUri(android.net.Uri.fromFile(java.io.File(path)))
                }
            }
            ImportScreen(
                viewModel = vm, onNavigateBack = { navController.popBackStack() },
                onStartProcessing = { meetingId, audioPath, durationMs ->
                    navController.navigate(Routes.processingRoute(meetingId, audioPath, durationMs)) { popUpTo(Routes.IMPORT_FILE) { inclusive = true } }
                }
            )
        }
        composable(Routes.WORK_ALL, arguments = listOf(navArgument("tab") { type = NavType.StringType; defaultValue = "MINE" })) { entry ->
            if (com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) {
                com.craftflowtechnologies.meetingmind.feature.work.room.RoomWorkAll(navController, entry.arguments?.getString("tab").orEmpty())
                return@composable
            }
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            com.craftflowtechnologies.meetingmind.feature.work.WorkAllScreen(
                viewModel = vm,
                initial = runCatching { com.craftflowtechnologies.meetingmind.feature.work.WorkTab.valueOf(entry.arguments?.getString("tab").orEmpty()) }.getOrDefault(com.craftflowtechnologies.meetingmind.feature.work.WorkTab.MINE),
                onNavigateBack = { navController.popBackStack() },
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenPerson = { navController.navigate(Routes.workPersonRoute(it)) }
            )
        }
        composable(Routes.WORK_PERSON, arguments = listOf(navArgument("personId") { type = NavType.StringType })) { entry ->
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            // A person or an organisation: the context page picks up whichever it is.
            if (com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) {
                com.craftflowtechnologies.meetingmind.feature.work.room.RoomPerson(navController, entry.arguments?.getString("personId").orEmpty())
                return@composable
            }
            com.craftflowtechnologies.meetingmind.feature.work.PersonContextScreen(
                viewModel = vm, personId = entry.arguments?.getString("personId").orEmpty(),
                onNavigateBack = { navController.popBackStack() },
                onOpenContext = { t, id -> navController.navigate(Routes.context(t, id)) },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onOpenBrief = { navController.navigate(Routes.brief(it.kind, it.scope.cacheKey.second)) }
            )
        }
        composable(Routes.PROJECT, arguments = listOf(navArgument("projectId") { type = NavType.StringType })) { entry ->
            if (com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) {
                com.craftflowtechnologies.meetingmind.feature.work.room.RoomProject(navController, entry.arguments?.getString("projectId").orEmpty())
                return@composable
            }
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            com.craftflowtechnologies.meetingmind.feature.work.ContextScreen(
                type = com.craftflowtechnologies.meetingmind.core.work.ContextType.PROJECT, id = entry.arguments?.getString("projectId").orEmpty(), viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onOpenContext = { t, id -> navController.navigate(Routes.context(t, id)) },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onRecordInto = { noteId, type, title -> navController.navigate(Routes.recordEventRoute(noteId, type, title, null)) },
                onOpenBrief = { navController.navigate(Routes.brief(it.kind, it.scope.cacheKey.second)) },
                onOpenScheduler = { projectId -> navController.navigate(Routes.schedulerRoute(projectId)) },
                onOpenPaywall = { navController.navigate(Routes.paywallRoute(com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger.PREMIUM_ACTION.name)) },
                onMakePage = { pid -> navController.navigate(Routes.projectPageNewRoute(pid)) },
                onPaste = { pid -> navController.navigate(Routes.dropItIn(pid)) },
                onOpenPage = { pid, pageId -> navController.navigate(Routes.projectPageRoute(pid, pageId)) }
            )
        }
        composable(Routes.PROJECT_PAGE_NEW, arguments = listOf(navArgument("projectId") { type = NavType.StringType })) { entry ->
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            com.craftflowtechnologies.meetingmind.feature.work.pages.MakePageScreen(
                projectId = entry.arguments?.getString("projectId").orEmpty(), viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onOpenPage = { page -> navController.navigate(Routes.projectPageRoute(page.projectId, page.id)) { popUpTo(Routes.PROJECT_PAGE_NEW) { inclusive = true } } },
                onOpenPaywall = { navController.navigate(Routes.paywallRoute(com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger.PREMIUM_ACTION.name)) }
            )
        }
        composable(Routes.PROJECT_PAGE, arguments = listOf(navArgument("projectId") { type = NavType.StringType }, navArgument("pageId") { type = NavType.StringType })) { entry ->
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            com.craftflowtechnologies.meetingmind.feature.work.pages.ProjectPageScreen(
                projectId = entry.arguments?.getString("projectId").orEmpty(),
                pageId = entry.arguments?.getString("pageId").orEmpty(),
                viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onOpenPaywall = { navController.navigate(Routes.paywallRoute(com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger.PREMIUM_ACTION.name)) }
            )
        }
        composable(Routes.BRIEF, arguments = listOf(navArgument("kind") { type = NavType.StringType }, navArgument("id") { type = NavType.StringType })) { entry ->
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            val kind = runCatching { com.craftflowtechnologies.meetingmind.core.work.BriefKind.valueOf(entry.arguments?.getString("kind").orEmpty()) }.getOrDefault(com.craftflowtechnologies.meetingmind.core.work.BriefKind.WEEKLY)
            com.craftflowtechnologies.meetingmind.feature.work.BriefScreen(
                target = com.craftflowtechnologies.meetingmind.core.work.BriefTarget.of(kind, entry.arguments?.getString("id").orEmpty()), viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onOpenTarget = { t -> navController.navigate(Routes.brief(t.kind, t.scope.cacheKey.second)) { popUpTo(Routes.BRIEF) { inclusive = true } } }
            )
        }
        composable(Routes.CONTEXT, arguments = listOf(navArgument("type") { type = NavType.StringType }, navArgument("id") { type = NavType.StringType })) { entry ->
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            val type = runCatching { com.craftflowtechnologies.meetingmind.core.work.ContextType.valueOf(entry.arguments?.getString("type").orEmpty()) }
                .getOrDefault(com.craftflowtechnologies.meetingmind.core.work.ContextType.PERSON)
            if (com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) {
                val id = entry.arguments?.getString("id").orEmpty()
                if (type == com.craftflowtechnologies.meetingmind.core.work.ContextType.PROJECT) com.craftflowtechnologies.meetingmind.feature.work.room.RoomProject(navController, id) else com.craftflowtechnologies.meetingmind.feature.work.room.RoomPerson(navController, id)
                return@composable
            }
            com.craftflowtechnologies.meetingmind.feature.work.ContextScreen(
                type = type, id = entry.arguments?.getString("id").orEmpty(), viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onOpenContext = { t, id -> navController.navigate(Routes.context(t, id)) },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenMeeting = { id, at -> navController.navigate(Routes.meetingDetailRoute(id, at)) },
                onRecordInto = { noteId, t, title -> navController.navigate(Routes.recordEventRoute(noteId, t, title, null)) },
                onOpenBrief = { navController.navigate(Routes.brief(it.kind, it.scope.cacheKey.second)) }
            )
        }
        composable(Routes.WRAP_UP, arguments = listOf(
            navArgument("meetingId") { type = NavType.StringType },
            navArgument("compose") { type = NavType.BoolType; defaultValue = false }
        )) { entry ->
            val meetingId = entry.arguments?.getString("meetingId").orEmpty()
            val vm: com.craftflowtechnologies.meetingmind.feature.work.WrapUpViewModel = viewModel(factory = com.craftflowtechnologies.meetingmind.feature.work.WrapUpViewModel.Factory)
            com.craftflowtechnologies.meetingmind.feature.work.WrapUpScreen(
                viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onDone = { noteId ->
                    navController.navigate(noteId?.let { Routes.noteRoute(it) } ?: Routes.meetingDetailRoute(meetingId)) {
                        popUpTo(Routes.WRAP_UP) { inclusive = true }
                    }
                },
                onPlay = { at -> navController.navigate(Routes.meetingDetailRoute(meetingId, at)) },
                onOpenPerson = { navController.navigate(Routes.workPersonRoute(it)) },
                startComposing = entry.arguments?.getBoolean("compose") == true,
                onStartCircle = { navController.navigate(Routes.circleCreateRoute("work")) }
            )
        }
        composable(Routes.SCHEDULER, arguments = listOf(navArgument("project") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
            com.craftflowtechnologies.meetingmind.feature.calendar.SchedulerScreen(
                projectId = entry.arguments?.getString("project"),
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Routes.DROP_IT_IN, arguments = listOf(navArgument("project") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
            if (com.craftflowtechnologies.meetingmind.feature.work.room.workRooms()) {
                com.craftflowtechnologies.meetingmind.feature.work.room.RoomAdd(navController, entry.arguments?.getString("project"))
                return@composable
            }
            val app = context.applicationContext as android.app.Application
            val dropVm: com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInViewModel = viewModel(factory = com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInViewModel.Factory(app))
            com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInScreen(viewModel = dropVm, onNavigateBack = { navController.popBackStack() }, projectId = entry.arguments?.getString("project"))
        }
        composable(Routes.WORK_SETTINGS) {
            val vm = com.craftflowtechnologies.meetingmind.feature.work.workViewModel(navController)
            com.craftflowtechnologies.meetingmind.feature.work.WorkSettingsScreen(onOpenMemory = { navController.navigate(com.craftflowtechnologies.meetingmind.feature.work.room.RoomRoutes.MEMORY) }, viewModel = vm, onNavigateBack = { navController.popBackStack() }, onOpenPaywall = { navController.navigate(Routes.paywallRoute("PREMIUM_ACTION")) })
        }
        composable(Routes.DATA_BACKUP) {
            com.craftflowtechnologies.meetingmind.feature.settings.DataBackupScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenTrash = { navController.navigate(Routes.NOTES_TRASH) }
            )
        }
        composable(Routes.NOTES_TRASH) {
            val app = context.applicationContext as android.app.Application
            val vm = remember { com.craftflowtechnologies.meetingmind.feature.notes.NotesViewModel(app, com.craftflowtechnologies.meetingmind.feature.notes.NotesScope.Trash) }
            com.craftflowtechnologies.meetingmind.feature.notes.NotesScreen(
                viewModel = vm,
                onOpenNote = {},
                onOpenNotebook = {},
                onOpenArchive = {},
                onNavigateBack = { navController.popBackStack() },
                onNavigateBottomNav = navigateToPrimary
            )
        }
        composable(Routes.NOTEBOOK, arguments = listOf(navArgument("notebookId") { type = NavType.StringType })) { backStackEntry ->
            val notebookId = backStackEntry.arguments?.getString("notebookId").orEmpty()
            val app = context.applicationContext as android.app.Application
            val vm = remember(notebookId) { com.craftflowtechnologies.meetingmind.feature.notes.NotesViewModel(app, com.craftflowtechnologies.meetingmind.feature.notes.NotesScope.InNotebook(notebookId)) }
            com.craftflowtechnologies.meetingmind.feature.notes.NotesScreen(
                viewModel = vm,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenNotebook = { navController.navigate(Routes.notebookRoute(it)) },
                onOpenArchive = { navController.navigate(Routes.NOTES_ARCHIVE) },
                onOpenNoteIn = { id, view -> navController.navigate(Routes.noteRoute(id, view = view)) },
                onOpenRecording = { navController.navigate(Routes.meetingDetailRoute(it)) },
                onNavigateBack = { navController.popBackStack() },
                onNavigateBottomNav = navigateToPrimary,
                onOpenPaywall = { trigger, feature -> navController.navigate(Routes.paywallRoute(trigger.name, feature?.name)) }
            )
        }
        composable(Routes.NOTES_ARCHIVE) {
            val app = context.applicationContext as android.app.Application
            val vm = remember { com.craftflowtechnologies.meetingmind.feature.notes.NotesViewModel(app, com.craftflowtechnologies.meetingmind.feature.notes.NotesScope.Archived) }
            com.craftflowtechnologies.meetingmind.feature.notes.NotesScreen(
                viewModel = vm,
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onOpenNotebook = { navController.navigate(Routes.notebookRoute(it)) },
                onOpenArchive = {},
                onNavigateBack = { navController.popBackStack() },
                onNavigateBottomNav = navigateToPrimary,
                onOpenNoteIn = { id, view -> navController.navigate(Routes.noteRoute(id, view = view)) },
                onOpenRecording = { navController.navigate(Routes.meetingDetailRoute(it)) }
            )
        }
        composable(
            Routes.NOTE,
            arguments = listOf(
                navArgument("noteId") { type = NavType.StringType },
                navArgument("media") { type = NavType.BoolType; defaultValue = false },
                navArgument("view") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getString("noteId").orEmpty()
            val media = backStackEntry.arguments?.getBoolean("media") ?: false
            // The view the note opens on; null (no argument) keeps the saved choice.
            val initialView = backStackEntry.arguments?.getString("view")
                ?.let { arg -> com.craftflowtechnologies.meetingmind.core.notes.NoteOpenView.entries.firstOrNull { it.name == arg } }
            val app = context.applicationContext as android.app.Application
            val vm: com.craftflowtechnologies.meetingmind.feature.notes.editor.NoteEditorViewModel = viewModel(
                key = "note-$noteId",
                factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                        com.craftflowtechnologies.meetingmind.feature.notes.editor.NoteEditorViewModel(app, noteId) as T
                }
            )
            com.craftflowtechnologies.meetingmind.feature.notes.editor.NoteEditorScreen(
                viewModel = vm,
                onShareCard = { req -> com.craftflowtechnologies.meetingmind.feature.share.ShareRequests.pending = req; navController.navigate(Routes.SHARE) },
                onNavigateBack = { navController.popBackStack() },
                onOpenRecording = { meetingId, startAtMs -> navController.navigate(Routes.meetingDetailRoute(meetingId, startAtMs)) },
                onOpenNote = { navController.navigate(Routes.noteRoute(it)) },
                onRecordHere = { navController.navigate(Routes.recordIntoNoteRoute(it)) },
                onOpenTasks = { navController.navigate(Routes.TASKS) },
                startWithMediaPicker = media,
                initialView = initialView,
                onCreateCircle = { navController.navigate(Routes.circleCreateRoute("faith")) },
                onOpenStudyStudio = { id -> navController.navigate(Routes.learningSessionRoute(id)) },
                onOpenPaywall = { trigger, feature -> navController.navigate(Routes.paywallRoute(trigger.name, feature?.name)) },
                onOpenLesson = { navController.navigate(Routes.learningSessionRoute(it)) }
            )
        }

        // IMPORT
        composable(Routes.IMPORT) {
            val vm: ImportViewModel = viewModel()
            ImportScreen(
                viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onStartProcessing = { meetingId, audioPath, durationMs ->
                    val route = Routes.processingRoute(meetingId, audioPath, durationMs)
                    navController.navigate(route) {
                        popUpTo(Routes.IMPORT) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.VIDEO_NOTE, arguments = listOf(navArgument("noteId") { type = NavType.StringType })) { entry ->
            val noteId = entry.arguments?.getString("noteId").orEmpty()
            val vm: com.craftflowtechnologies.meetingmind.feature.youtube.VideoNoteViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.youtube.VideoNoteScreen(
                viewModel = vm,
                noteId = noteId,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.noteRoute(noteId)) }
            )
        }

        // PROCESSING
        composable(
            route = Routes.PROCESSING,
            arguments = listOf(
                navArgument("meetingId") { type = NavType.StringType },
                navArgument("audioPath") { type = NavType.StringType },
                navArgument("durationMs") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val meetingId = backStackEntry.arguments?.getString("meetingId") ?: ""
            val rawPath = backStackEntry.arguments?.getString("audioPath") ?: ""
            val audioPath = Routes.processingAudioPath(rawPath)
            val durationMs = backStackEntry.arguments?.getLong("durationMs") ?: 0L

            val vm: ProcessingViewModel = viewModel()
            ProcessingScreen(
                viewModel = vm,
                meetingId = meetingId,
                audioPath = audioPath,
                durationMs = durationMs,
                onNavigateBack = { navController.popBackStack() },
                onSeePlans = { navController.navigate(Routes.paywallRoute("PREMIUM_ACTION")) },
                onProcessingComplete = { finishedMeetingId ->
                    // A work recording with findings opens its Wrap-up (PLAN_PROFESSIONAL.md §4.3);
                    // a Sermon or Lecture/Lesson with a polished note opens straight into the note;
                    // anything else opens MeetingDetail as before.
                    recoveryScope.launch {
                        val db = MeetMindDatabase.getInstance(context)
                        val wrapUp = com.craftflowtechnologies.meetingmind.core.work.WorkRepository(db).wantsWrapUp(finishedMeetingId)
                        val videoNote = db.meetingDao().getMeetingById(finishedMeetingId)
                            ?.takeIf { com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser.isYouTubeUrl(it.audioFilePath) }
                            ?.noteId
                        val targetRoute = if (videoNote != null) {
                            Routes.videoNoteRoute(videoNote)
                        } else if (wrapUp) {
                            Routes.wrapUpRoute(finishedMeetingId)
                        } else {
                            val meeting = db.meetingDao().getMeetingById(finishedMeetingId)
                            val type = meeting?.recordingType?.let { runCatching { RecordingType.valueOf(it) }.getOrNull() }
                            val noteId = meeting?.noteId
                            val polishMode = runCatching {
                                UserPreferencesManager(context).preferencesFlow.first().notePolishMode
                            }.getOrDefault(com.craftflowtechnologies.meetingmind.core.model.NotePolishMode.DEEP)
                            val openPolishedNote = noteId != null &&
                                polishMode != com.craftflowtechnologies.meetingmind.core.model.NotePolishMode.OFF &&
                                (type == RecordingType.SERMON || type == RecordingType.LECTURE || type == RecordingType.RESEARCH ||
                                    type == RecordingType.MOTIVATION || type == RecordingType.LIFE_SKILLS ||
                                    meeting?.source == MeetingSource.YOUTUBE_VIDEO.name)
                            if (openPolishedNote) Routes.noteRoute(noteId!!) else Routes.meetingDetailRoute(finishedMeetingId)
                        }
                        navController.navigate(targetRoute) {
                            popUpTo(Routes.PROCESSING) { inclusive = true }
                        }
                    }
                },
                onNavigateToModels = { navController.navigate(Routes.phoneAi(com.craftflowtechnologies.meetingmind.core.setup.SetupPart.HEAR)) }
            )
        }

        // MEETING DETAIL
        composable(
            route = Routes.MEETING_DETAIL,
            arguments = listOf(
                navArgument("meetingId") { type = NavType.StringType },
                navArgument("startAtMs") { type = NavType.LongType; defaultValue = Routes.NO_START_AT_MS }
            )
        ) { backStackEntry ->
            val meetingId = backStackEntry.arguments?.getString("meetingId") ?: ""
            val startAtMs = backStackEntry.arguments?.getLong("startAtMs") ?: Routes.NO_START_AT_MS
            val app = context.applicationContext as android.app.Application
            val vm = remember(meetingId) { MeetingDetailViewModel(app, meetingId) }

            MeetingDetailScreen(
                viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToModels = { navController.navigate(Routes.phoneAi(com.craftflowtechnologies.meetingmind.core.setup.SetupPart.HEAR)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onTranscribe = { transcribeMeetingId, audioPath, durationMs ->
                    navController.navigate(Routes.processingRoute(transcribeMeetingId, audioPath, durationMs))
                },
                initialJumpToMs = startAtMs.takeIf { it != Routes.NO_START_AT_MS },
                onOpenNote = { noteId ->
                    // Came here from that note: go back to it rather than stacking a second copy.
                    if (navController.previousBackStackEntry?.arguments?.getString("noteId") == noteId) navController.popBackStack()
                    else navController.navigate(Routes.noteRoute(noteId))
                },
                onStudy = { noteId, mId -> navController.navigate(Routes.studyRoute(noteId, meetingId = mId)) },
                onCreateBrief = { mId -> navController.navigate(Routes.brief(com.craftflowtechnologies.meetingmind.core.work.BriefKind.MEETING, mId)) },
                onOpenPaywall = { trigger, feature -> navController.navigate(Routes.paywallRoute(trigger.name, feature?.name)) },
                onOpenLesson = { navController.navigate(Routes.learningSessionRoute(it)) }
            )
        }

        // SEARCH
        composable(Routes.SEARCH) {
            val vm: SearchViewModel = viewModel()
            SearchScreen(
                viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToMeeting = { meetingId, startAtMs ->
                    navController.navigate(Routes.meetingDetailRoute(meetingId, startAtMs))
                },
                onNavigateToNote = { navController.navigate(Routes.noteRoute(it)) },
                onNavigateBottomNav = navigateToPrimary,
                onOpenPassage = { navController.navigate(Routes.bibleRoute(it)) },
                onOpenTasks = { navController.navigate(Routes.TASKS) }
            )
        }

        // YOUR PHONE'S AI (plain Routes.MODELS navigation still lands here: the pattern's query is optional)
        composable(
            Routes.PHONE_AI,
            arguments = listOf(navArgument("job") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { entry ->
            val job = entry.arguments?.getString("job")?.let { name -> SetupPart.entries.firstOrNull { it.name == name } }
            PhoneAiScreen(
                onBack = { navController.popBackStack() },
                onOpenInternetMode = { navController.navigate(Routes.settingsGroupRoute("ai")) },
                initialJob = job
            )
        }

        // SETTINGS
        composable(
            Routes.PAYWALL,
            arguments = listOf(
                navArgument("trigger") { type = NavType.StringType; defaultValue = "SETTINGS" },
                navArgument("feature") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            com.craftflowtechnologies.meetingmind.feature.paywall.PaywallScreen(
                trigger = com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger.parse(entry.arguments?.getString("trigger")),
                feature = com.craftflowtechnologies.meetingmind.core.billing.PaywallFeature.parse(entry.arguments?.getString("feature")),
                onClose = { navController.popBackStack() }
            )
        }

        // Settings: the hub, or opened at one group from a vertical's menu (settings_group/faith).
        val settingsDestination: @Composable (String?) -> Unit = { startGroup ->
            val vm: SettingsViewModel = viewModel()
            SettingsScreen(
                viewModel = vm,
                startGroup = startGroup,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToModels = { navController.navigate(Routes.MODELS) },
                onNavigateBottomNav = navigateToPrimary,
                onOpenBible = { navController.navigate(Routes.bibleRoute()) },
                onOpenSetup = { navController.navigate(Routes.SETUP) },
                onOpenDataBackup = { navController.navigate(Routes.DATA_BACKUP) },
                onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                onOpenLanguage = { navController.navigate(Routes.LANGUAGE) },
                onOpenWork = { navController.navigate(Routes.WORK_SETTINGS) },
                onOpenIntegrations = { navController.navigate(Routes.INTEGRATIONS) },
                onOpenRecipes = { navController.navigate(Routes.RECIPES) },
                onOpenCompanion = { navController.navigate(com.craftflowtechnologies.meetingmind.feature.settings.companion.CompanionSettingsRoute) },
                onOpenSubscription = { navController.navigate(Routes.paywallRoute("SETTINGS")) { launchSingleTop = true } },
                onOpenOnboarding = {
                    recoveryScope.launch {
                        com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context).setOnboardingCompleted(false)
                        com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context).saveOnboardingProgress(
                            0,
                            com.craftflowtechnologies.meetingmind.feature.onboarding.OnboardingStep.WELCOME.name,
                            null,
                            emptySet(),
                            emptySet()
                        )
                        navController.navigate(Routes.ONBOARDING)
                    }
                },
                onReplayTour = {
                    recoveryScope.launch {
                        com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context).setTourCompleted(false)
                        navigateToPrimary(com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.HOME)
                    }
                }
            )
        }
        composable(Routes.SETTINGS) { settingsDestination(null) }
        composable(
            Routes.SETTINGS_GROUP,
            arguments = listOf(navArgument("group") { type = NavType.StringType })
        ) { entry -> settingsDestination(entry.arguments?.getString("group")) }

        // INTEGRATIONS (W13)
        composable(Routes.INTEGRATIONS) {
            val vm: com.craftflowtechnologies.meetingmind.feature.settings.IntegrationsViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.settings.IntegrationsScreen(
                viewModel = vm,
                onNavigateBack = { navController.popBackStack() },
                onNavigatePaywall = { navController.navigate(Routes.paywallRoute("PREMIUM_ACTION", "INTEGRATIONS")) { launchSingleTop = true } }
            )
        }

        // RECIPES & AUTOMATIONS (W15)
        composable(Routes.RECIPES) {
            val vm: com.craftflowtechnologies.meetingmind.feature.settings.RecipesViewModel = viewModel()
            com.craftflowtechnologies.meetingmind.feature.settings.RecipesScreen(
                viewModel = vm,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }

    // After a real recording's notes appear: one gentle, dismissible offer (never the sample, never more than weekly).
    com.craftflowtechnologies.meetingmind.feature.paywall.PostResultOfferHost(
        onResultScreen = currentRoute == Routes.MEETING_DETAIL,
        meetingId = if (currentRoute == Routes.MEETING_DETAIL) currentBackStackEntry?.arguments?.getString("meetingId") else null,
        onOpenPlans = { trigger -> navController.navigate(Routes.paywallRoute(trigger.name)) { launchSingleTop = true } }
    )

    // A later second look at the plans, on Home only, under every cap in PaywallPolicy.
    com.craftflowtechnologies.meetingmind.feature.paywall.SecondLookHost(
        onHome = currentRoute == Routes.HOME,
        onOpenPlans = { trigger -> navController.navigate(Routes.paywallRoute(trigger.name)) { launchSingleTop = true } }
    )

    // A once-a-period heads-up when the managed cloud allowance is nearly or fully used.
    com.craftflowtechnologies.meetingmind.feature.paywall.UsageAlertHost(
        onOpenPlans = { trigger -> navController.navigate(Routes.paywallRoute(trigger.name)) { launchSingleTop = true } },
        onSetUpPhone = { navController.navigate(Routes.phoneAi()) { launchSingleTop = true } }
    )

    // The minimised processing screen, on the main tabs and in the notes library.
    val showPill = activeProcessing != null && !onProcessingScreen &&
        (currentRoute in routesWithNav || currentRoute == Routes.NOTEBOOK || currentRoute == Routes.MODELS || currentRoute == Routes.PHONE_AI)
    com.craftflowtechnologies.meetingmind.core.ui.ProcessingPill(
        active = activeProcessing.takeIf { showPill },
        onOpen = openProcessing,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = (if (currentRoute in routesWithNav) 78.dp else 16.dp) + (if (playbackState.isActive) 72.dp else 0.dp))
    )

    if (showCreateSheet) {
        com.craftflowtechnologies.meetingmind.core.ui.CreateSheet(
            onPick = { action ->
                showCreateSheet = false
                when (action) {
                    com.craftflowtechnologies.meetingmind.core.ui.CreateAction.RECORD -> navController.navigate(Routes.RECORDING)
                    com.craftflowtechnologies.meetingmind.core.ui.CreateAction.NOTE -> openNewNote(false)
                    com.craftflowtechnologies.meetingmind.core.ui.CreateAction.MEDIA -> openNewNote(true)
                    com.craftflowtechnologies.meetingmind.core.ui.CreateAction.IMPORT -> navController.navigate(Routes.IMPORT)
                    com.craftflowtechnologies.meetingmind.core.ui.CreateAction.YOUTUBE -> youTubeSheet.controller.open()
                }
            },
            onDismiss = { showCreateSheet = false }
        )
    }

    if (playbackState.isActive && !isOnActiveRecordingDetail) {
        MiniPlayerBar(
            state = playbackState,
            onTogglePlayPause = { PlaybackController.togglePlayPause() },
            onStop = { PlaybackController.stop() },
            onOpen = {
                playbackState.recordingId?.let { id ->
                    when {
                        id.startsWith("devotional:") -> navController.navigate(Routes.devotionalRoute()) { launchSingleTop = true }
                        id.startsWith("preview") -> Unit
                        id.startsWith("read:") -> com.craftflowtechnologies.meetingmind.ai.voice.read.ReadingStore.noteIdOf(id)?.takeUnless { it.startsWith("passage:") }?.let { navController.navigate(Routes.noteRoute(it)) }
                        else -> navController.navigate(Routes.meetingDetailRoute(id))
                    }
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
            bottomOffset = if (currentRoute in routesWithNav) 72.dp else 0.dp
        )
    }

    suspend fun resolveProcessedTargetRoute(finishedMeetingId: String): String {
        val db = MeetMindDatabase.getInstance(context)
        val wrapUp = com.craftflowtechnologies.meetingmind.core.work.WorkRepository(db).wantsWrapUp(finishedMeetingId)
        if (wrapUp) return Routes.wrapUpRoute(finishedMeetingId)
        val meeting = db.meetingDao().getMeetingById(finishedMeetingId)
        val type = meeting?.recordingType?.let { runCatching { RecordingType.valueOf(it) }.getOrNull() }
        val noteId = meeting?.noteId
        val polishMode = runCatching {
            UserPreferencesManager(context).preferencesFlow.first().notePolishMode
        }.getOrDefault(com.craftflowtechnologies.meetingmind.core.model.NotePolishMode.DEEP)
        // Only open straight into the note when not going to Work WrapUp; otherwise detail/note fits the workflow.
        val openNoteDirectly = noteId != null &&
            polishMode != com.craftflowtechnologies.meetingmind.core.model.NotePolishMode.OFF &&
            (type == RecordingType.SERMON || type == RecordingType.LECTURE || type == RecordingType.RESEARCH ||
                type == RecordingType.MOTIVATION || type == RecordingType.LIFE_SKILLS ||
                meeting?.source == MeetingSource.YOUTUBE_VIDEO.name)
        return if (openNoteDirectly) Routes.noteRoute(noteId!!) else Routes.meetingDetailRoute(finishedMeetingId)
    }

    // "{title} is ready." with Open and a nod; notes that finish during a recording wait for the stop
    // (signature moments §3.2, §4). Not for the note the person is already watching or reading.
    com.craftflowtechnologies.meetingmind.feature.moments.NoteReadySnackbarHost(
        suppressed = { id ->
            val currentMeetingId = currentBackStackEntry?.arguments?.getString("meetingId")
            val currentNoteId = currentBackStackEntry?.arguments?.getString("noteId")
            prefsState?.onboardingCompleted != true ||
                (currentRoute in setOf(Routes.PROCESSING, Routes.MEETING_DETAIL, Routes.WRAP_UP) && currentMeetingId == id) ||
                (currentRoute == Routes.NOTE && currentNoteId == "note_$id")
        },
        onOpen = { id ->
            recoveryScope.launch {
                navController.navigate(resolveProcessedTargetRoute(id))
            }
        },
        onShowAll = { navController.navigate(Routes.NOTES) { popUpTo(Routes.HOME) { saveState = true }; launchSingleTop = true; restoreState = true } },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (currentRoute in routesWithNav) 72.dp else 0.dp)
    )

    com.craftflowtechnologies.meetingmind.core.navigation.AppMenuHost(
        state = appMenu,
        navigate = { route -> navController.navigate(route) { launchSingleTop = true } },
        onCreate = { showCreateSheet = true },
        onYouTube = { from -> youTubeSheet.controller.open(from) }
    )
    com.craftflowtechnologies.meetingmind.feature.importing.YouTubeSheetHost(
        state = youTubeSheet,
        navigate = { route -> navController.navigate(route) { launchSingleTop = true } }
    )

    // What automatic recovery found, told after the fact; never while a recording is running.
    val recoveryNotices by com.craftflowtechnologies.meetingmind.core.audio.RecordingAutoRecovery.notices.collectAsState()
    val capturingNow by com.craftflowtechnologies.meetingmind.core.audio.MeetingRecordingService.capturing.collectAsState()
    recoveryNotices.firstOrNull()?.takeIf { !capturingNow }?.let { notice ->
        val autoRecovery = com.craftflowtechnologies.meetingmind.core.audio.RecordingAutoRecovery
        val entry = notice.entry
        when (notice) {
            is com.craftflowtechnologies.meetingmind.core.audio.RecordingAutoRecovery.Outcome.Recovered -> AlertDialog(
                onDismissRequest = { autoRecovery.dismiss(notice) },
                title = { Text("We recovered a recording") },
                text = {
                    Text(
                        "\"${entry.title}\" (${Formatters.formatDurationHms(notice.durationMs)}) was interrupted, " +
                            "so we saved what was recorded. It's in your notes. Make its notes now, or later from the recording."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        autoRecovery.dismiss(notice)
                        navController.navigate(Routes.processingRoute(entry.meetingId, notice.audioPath, notice.durationMs))
                    }) { Text("Make notes") }
                },
                dismissButton = { TextButton(onClick = { autoRecovery.dismiss(notice) }) { Text("Later") } }
            )
            is com.craftflowtechnologies.meetingmind.core.audio.RecordingAutoRecovery.Outcome.NoAudio -> AlertDialog(
                onDismissRequest = { autoRecovery.dismiss(notice) },
                title = { Text("A recording was interrupted") },
                text = { Text("MeetingMind closed while recording \"${entry.title}\", before any audio could be saved.") },
                confirmButton = { TextButton(onClick = { autoRecovery.dismiss(notice) }) { Text("OK") } }
            )
            is com.craftflowtechnologies.meetingmind.core.audio.RecordingAutoRecovery.Outcome.NotYet -> AlertDialog(
                onDismissRequest = { autoRecovery.dismiss(notice) },
                title = { Text("We couldn't add your recording yet") },
                text = { Text("\"${entry.title}\" is safe on this phone. We'll add it to your notes the next time you open MeetingMind.") },
                confirmButton = { TextButton(onClick = { autoRecovery.dismiss(notice) }) { Text("OK") } }
            )
            is com.craftflowtechnologies.meetingmind.core.audio.RecordingAutoRecovery.Outcome.AlreadySaved -> LaunchedEffect(notice) { autoRecovery.dismiss(notice) }
        }
    }
    }
    }
}

/**
 * A top-level Faith screen (Faith, Bible, Prayer, Plans) with the space bar every space uses
 * ([com.craftflowtechnologies.meetingmind.core.ui.SpaceBar]). [selected] is the place this screen is.
 * A screen keeps its own back arrow, if it has one.
 */
@Composable
private fun FaithSpaceScaffold(
    selected: String,
    onSelect: (String) -> Unit,
    onHome: () -> Unit,
    content: @Composable () -> Unit
) {
    val items = listOf(
        com.craftflowtechnologies.meetingmind.core.ui.work.VerticalBarItem("faith", "Faith", com.craftflowtechnologies.meetingmind.core.navigation.iconFor(com.craftflowtechnologies.meetingmind.core.navigation.MenuIcon.FAITH)),
        com.craftflowtechnologies.meetingmind.core.ui.work.VerticalBarItem("bible", "Bible", com.craftflowtechnologies.meetingmind.core.navigation.iconFor(com.craftflowtechnologies.meetingmind.core.navigation.MenuIcon.BIBLE)),
        com.craftflowtechnologies.meetingmind.core.ui.work.VerticalBarItem("prayer", "Prayer", com.craftflowtechnologies.meetingmind.core.navigation.iconFor(com.craftflowtechnologies.meetingmind.core.navigation.MenuIcon.PRAYER_LIST)),
        com.craftflowtechnologies.meetingmind.core.ui.work.VerticalBarItem("plans", "Plans", com.craftflowtechnologies.meetingmind.core.navigation.iconFor(com.craftflowtechnologies.meetingmind.core.navigation.MenuIcon.PLANS))
    )
    androidx.compose.material3.Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            com.craftflowtechnologies.meetingmind.core.ui.SpaceBar(
                space = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH,
                items = items, selected = selected, onSelect = onSelect, onHome = onHome
            )
        }
    ) { bar ->
        Box(Modifier.padding(bottom = bar.calculateBottomPadding())) { content() }
    }
}

@Composable
private fun LearnHomeHost(
    navController: NavHostController,
    onNavigateBottomNav: ((com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination) -> Unit)? = null,
    onHome: (() -> Unit)? = null,
    phoneAiGuide: @Composable () -> Unit = {}
) {
    // The Learning home style: the Learn home (morning, study night, first day), with Home current.
    // The study island comes first; the Learn home is its list view.
    val actions = com.craftflowtechnologies.meetingmind.feature.learn.learningHomeActions(navController)
    com.craftflowtechnologies.meetingmind.feature.learn.world.LearningWorldHost(
        onNavigateBottomNav = onNavigateBottomNav,
        actions = actions,
        listView = {
            com.craftflowtechnologies.meetingmind.feature.learn.mainhome.LearnMainHomeHost(
                onNavigateBottomNav = onNavigateBottomNav,
                actions = actions,
                phoneAiGuide = phoneAiGuide
            )
        }
    )
}
