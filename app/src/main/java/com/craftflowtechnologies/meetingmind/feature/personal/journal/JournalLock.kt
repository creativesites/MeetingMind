package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import com.craftflowtechnologies.meetingmind.core.applock.AppLockAvailability
import com.craftflowtechnologies.meetingmind.core.applock.AppLockChange
import com.craftflowtechnologies.meetingmind.core.applock.AppLockController
import com.craftflowtechnologies.meetingmind.core.applock.AppLockSettings
import com.craftflowtechnologies.meetingmind.core.applock.AppLockState
import com.craftflowtechnologies.meetingmind.core.applock.AuthPrompt
import com.craftflowtechnologies.meetingmind.core.applock.AuthResult
import com.craftflowtechnologies.meetingmind.core.applock.BiometricPromptAuthenticator
import com.craftflowtechnologies.meetingmind.core.applock.unlockWith
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.feature.applock.openSecuritySettings
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.combine
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The journal lock: the journal asks for the owner's fingerprint, face or phone PIN before it
 * opens. It uses the phone's own screen lock, so there is no second password to forget, and the
 * app never sees any biometric data.
 *
 * One unlock lasts the session ([AppLockController]'s rules): moving between journal pages and the
 * rest of the app never asks again. It locks again when the app has been away for five minutes, or
 * when the app starts fresh. Off by default; turning it on or off needs the owner too.
 */
object JournalLock {
    /** For the whole process, so every journal screen shares one unlock. */
    val controller = AppLockController(now = SystemClock::elapsedRealtime)

    private val started = AtomicBoolean(false)
    /** True once the app's screens have started the lock: background work (no screens) is never filtered. */
    private val startedState = MutableStateFlow(false)

    /**
     * Whether journal content must stay out of sight everywhere in the app right now: the lock is on and not
     * unlocked (and, until the preference has loaded, assume it might be: fail closed). False in a process
     * whose screens never started the lock, such as background work.
     */
    val hidesJournal: StateFlow<Boolean> = combine(startedState, controller.ready, controller.state) { on, ready, state ->
        on && (!ready || state.isContentHidden)
    }.stateIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.Eagerly, false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** How many journal screens are open with the lock on: their content stays out of the recents preview. */
    private val open = MutableStateFlow(0)
    val showing: StateFlow<Boolean> get() = showingState
    private val showingState = MutableStateFlow(false)

    /** Follows the saved preference for the rest of the process. Safe to call more than once. */
    fun start(context: Context) {
        if (!started.compareAndSet(false, true)) return
        startedState.value = true
        val prefs = UserPreferencesManager(context.applicationContext)
        scope.launch {
            prefs.preferencesFlow.map { it.journalLockEnabled }.distinctUntilChanged().collect { controller.onPreferenceLoaded(it) }
        }
    }

    /** Tests only: behave as if the app's screens had (or had not) started the lock. */
    @androidx.annotation.VisibleForTesting
    internal fun startedForTest(on: Boolean) { startedState.value = on }

    internal fun opened() { showingState.value = open.updateAndGet { it + 1 } > 0 }
    internal fun closed() { showingState.value = open.updateAndGet { (it - 1).coerceAtLeast(0) } > 0 }

    val unlockPrompt = AuthPrompt("Open your journal", "Use your fingerprint, face or phone PIN")

    /** Turning the lock on or off, both behind the owner's check. */
    fun settings(context: Context, authenticator: BiometricPromptAuthenticator): AppLockSettings {
        val prefs = UserPreferencesManager(context.applicationContext)
        return AppLockSettings(
            authenticator = authenticator,
            store = { prefs.setJournalLockEnabled(it) },
            controller = controller,
            enablePrompt = AuthPrompt("Lock your journal", "Confirm it's you to turn the journal lock on"),
            disablePrompt = AuthPrompt("Unlock your journal for good", "Confirm it's you to turn the journal lock off")
        )
    }

    /** The phone can no longer check its owner (its screen lock was removed): the lock comes off rather than lock them out. */
    fun turnOffWithoutCheck(context: Context) {
        controller.onPreferenceLoaded(false)
        scope.launch { UserPreferencesManager(context.applicationContext).setJournalLockEnabled(false) }
    }
}

/**
 * Every journal screen sits inside this. Locked, the journal itself is **not composed at all**, so
 * no page, sheet or dialog can show (and no journal data is loaded) until the owner unlocks.
 * [onBack] leaves the gate the way the person came.
 */
@Composable
fun JournalLockGate(onBack: () -> Unit, content: @Composable () -> Unit) {
    val ready by JournalLock.controller.ready.collectAsState()
    val state by JournalLock.controller.state.collectAsState()
    // Unlocked from the lock screen: the clasp turns and the strap slips off before the journal shows.
    var wasLocked by remember { mutableStateOf(false) }
    val motion = com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale() > 0f
    when {
        !ready -> Box(Modifier.fillMaxSize().background(JournalColors.ui(MM.colors.isDark).desk))
        state.isContentHidden -> {
            SideEffect { wasLocked = true }
            JournalLockScreen(onBack)
        }
        wasLocked && motion -> ClaspOpening(onDone = { wasLocked = false })
        else -> {
            if (state != AppLockState.Disabled) {
                DisposableEffect(Unit) { JournalLock.opened(); onDispose { JournalLock.closed() } }
            }
            content()
        }
    }
}

@Composable
private fun JournalLockScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val authenticator = remember(activity) { activity?.let { BiometricPromptAuthenticator(it) } }
    val keyguard = remember(context) { context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager }
    val controller = JournalLock.controller
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var availability by remember { mutableStateOf(authenticator?.availability() ?: AppLockAvailability.Unsupported) }
    var last by remember { mutableStateOf<AuthResult?>(null) }
    var asked by remember { mutableStateOf(false) }

    val pinLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) controller.onUnlockSucceeded() else controller.onUnlockFailed()
    }
    fun usePin() {
        @Suppress("DEPRECATION")
        val intent = keyguard?.createConfirmDeviceCredentialIntent("Open your journal", "Enter your phone's PIN, pattern or password")
        if (intent != null) { controller.beginUnlock(); pinLauncher.launch(intent) }
    }
    suspend fun attempt() {
        val a = authenticator ?: return
        availability = a.availability()
        last = controller.unlockWith(a, JournalLock.unlockPrompt)
    }

    // Ask once on arrival, once the screen is really showing; after that the buttons ask.
    LaunchedEffect(authenticator) {
        if (asked || authenticator == null) return@LaunchedEffect
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        asked = true
        attempt()
    }

    JournalLockContent(
        dark = MM.colors.isDark,
        availability = availability,
        last = last,
        onUnlock = { scope.launch { attempt() } },
        onUsePin = if (keyguard?.isDeviceSecure == true) ::usePin else null,
        onBack = onBack,
        onTurnOff = { JournalLock.turnOffWithoutCheck(context) },
        onOpenSecurity = { context.openSecuritySettings() }
    )
}

/** The clasp opening, once, after an unlock: about a second, then the journal. */
@Composable
private fun ClaspOpening(onDone: () -> Unit) {
    val open = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        open.animateTo(1f, androidx.compose.animation.core.tween(1000, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        onDone()
    }
    JournalLockContent(
        dark = MM.colors.isDark, availability = AppLockAvailability.Available, last = null,
        onUnlock = {}, onUsePin = null, onBack = {}, onTurnOff = {}, onOpenSecurity = {}, opening = open.value
    )
}

/** The gate as drawn: the journal shut with a clasp. Stateless, so it is screenshot-tested. */
@Composable
fun JournalLockContent(
    dark: Boolean,
    availability: AppLockAvailability,
    last: AuthResult?,
    onUnlock: () -> Unit,
    onUsePin: (() -> Unit)?,
    onBack: () -> Unit,
    onTurnOff: () -> Unit,
    onOpenSecurity: () -> Unit,
    /** 0 shut; toward 1 the clasp turns open and the strap slips off (the moment after an unlock). */
    opening: Float = 0f
) {
    val c = JournalColors.ui(dark)
    val desk = JournalColors.desk(dark)
    val noCredential = availability.hasNoOwnerCredential
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(desk.top, desk.bottom))).statusBarsPadding().navigationBarsPadding()
            .testTag("journal_lock"),
    ) {
        JournalTopBar("", c.copy(ink = desk.ink), onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            ClaspedBook(Modifier.size(150.dp, 190.dp), opening)
            Text(
                "Your journal is locked", color = desk.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 28.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 28.dp).semantics { heading() }
            )
            Text(
                if (noCredential) "This phone has no screen lock, so it can't check that it's you. Set one up in your phone's settings, or turn the journal lock off."
                else "Open it with your fingerprint, your face or your phone's PIN. It stays open while you use the app.",
                color = desk.inkSoft, fontFamily = InterFamily, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp)
            )
            notice(availability, last)?.let {
                Text(
                    it, color = c.accent, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite }.testTag("journal_lock_notice")
                )
            }
            Column(Modifier.padding(top = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!noCredential) {
                    JournalPill("Open my journal", c, "journal_lock_unlock", PillKind.GOLD, Icons.Filled.Fingerprint, onClick = onUnlock)
                    onUsePin?.let { JournalPill("Use my phone's PIN", c.copy(ink = desk.ink, line = desk.line), "journal_lock_pin", PillKind.QUIET, onClick = it) }
                } else {
                    JournalPill("Open phone settings", c, "journal_lock_settings", PillKind.GOLD, onClick = onOpenSecurity)
                    TextButton(onClick = onTurnOff, modifier = Modifier.heightIn(min = 48.dp).testTag("journal_lock_turn_off")) {
                        Text("Turn the journal lock off", color = desk.ink, fontFamily = InterFamily, fontSize = 15.sp)
                    }
                }
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("journal_lock_back")) {
                    Text("Not now", color = desk.inkSoft, fontFamily = InterFamily, fontSize = 15.sp)
                }
            }
        }
    }
}

private fun notice(availability: AppLockAvailability, last: AuthResult?): String? = when {
    availability.hasNoOwnerCredential -> null
    availability == AppLockAvailability.HardwareUnavailable -> "Fingerprint or face unlock isn't available right now. Use your phone's PIN, or try again in a moment."
    availability == AppLockAvailability.SecurityUpdateRequired -> "Android needs a security update before it can check it's you."
    last is AuthResult.LockedOut -> "Too many tries. Use your phone's PIN instead, or wait a moment."
    last is AuthResult.Error -> "That didn't work. Try again, or use your phone's PIN."
    else -> null
}

/** The journal shut: its leather cover, a strap across it and a gold clasp with a keyhole. */
@Composable
private fun ClaspedBook(modifier: Modifier, opening: Float = 0f) {
    val (coverTop, coverBottom) = JournalColors.cover(BookCover.entries.first().name)
    Canvas(modifier.testTag("journal_lock_book")) {
        val w = size.width; val h = size.height
        // Page edges, then the cover.
        drawRoundRect(JournalColors.PaperEdge, topLeft = Offset(w * 0.08f, h * 0.03f), size = Size(w * 0.9f, h * 0.95f), cornerRadius = CornerRadius(10f))
        drawRoundRect(Brush.verticalGradient(listOf(coverTop, coverBottom)), size = Size(w * 0.94f, h), cornerRadius = CornerRadius(14f))
        drawRect(JournalColors.Shadow, topLeft = Offset(w * 0.06f, 0f), size = Size(w * 0.025f, h))
        // The strap and the clasp. Opening: the keyhole turns a quarter (first 40%), then the strap
        // slides off to the right and fades.
        val turn = (opening / 0.4f).coerceIn(0f, 1f)
        val slip = ((opening - 0.4f) / 0.6f).coerceIn(0f, 1f)
        val strapTop = h * 0.44f
        val dx = w * 0.6f * slip * slip
        val fade = 1f - slip
        drawRoundRect(JournalColors.LeatherStrap.copy(alpha = fade), topLeft = Offset(w * 0.52f + dx, strapTop), size = Size(w * 0.48f, h * 0.14f), cornerRadius = CornerRadius(8f))
        val clasp = Offset(w * 0.8f + dx, strapTop + h * 0.07f)
        drawCircle(JournalColors.CoverGold.copy(alpha = fade), radius = w * 0.11f, center = clasp)
        drawCircle(JournalColors.ClaspDeep.copy(alpha = fade), radius = w * 0.11f, center = clasp, style = Stroke(width = 3f))
        rotate(90f * turn, pivot = clasp) {
            drawCircle(JournalColors.LeatherStrap.copy(alpha = fade), radius = w * 0.025f, center = clasp.copy(y = clasp.y - w * 0.015f))
            drawRect(JournalColors.LeatherStrap.copy(alpha = fade), topLeft = Offset(clasp.x - w * 0.011f, clasp.y - w * 0.01f), size = Size(w * 0.022f, w * 0.05f))
        }
    }
}

private fun Context.findActivity(): FragmentActivity? {
    var c: Context? = this
    while (c is android.content.ContextWrapper) {
        if (c is FragmentActivity) return c
        c = c.baseContext
    }
    return null
}

/** The journal lock's on/off switch, for Settings and Journal helpers. Moves only once the owner is checked. */
@Stable
class JournalLockSwitch internal constructor(private val context: Context, private val activity: FragmentActivity?, private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var problem by mutableStateOf<AppLockChange?>(null)

    fun set(wanted: Boolean) {
        val a = activity ?: return
        if (busy) return
        busy = true
        scope.launch {
            try {
                val change = JournalLock.settings(context, BiometricPromptAuthenticator(a)).setEnabled(wanted)
                // A cancelled prompt is a choice, not a problem: the switch stays put, quietly.
                val cancelled = change is AppLockChange.NotVerified && change.result is AuthResult.Cancelled
                if (change !is AppLockChange.Changed && !cancelled) problem = change
            } finally {
                busy = false
            }
        }
    }

    /** What went wrong turning it on or off, if anything. */
    @Composable
    fun Problem() {
        val shown = problem ?: return
        val unavailable = shown as? AppLockChange.Unavailable
        val text = when {
            unavailable?.reason == AppLockAvailability.NoneEnrolled || unavailable?.reason == AppLockAvailability.NoHardware ->
                "Set up a fingerprint, face or screen lock (PIN, pattern or password) in your phone's settings first, then turn the journal lock on."
            unavailable != null -> "This phone can't check it's you right now, so the journal lock wasn't turned on. Try again in a moment."
            (shown as? AppLockChange.NotVerified)?.result is AuthResult.LockedOut -> "Too many tries. Wait a moment and try again. The journal lock wasn't changed."
            else -> "We couldn't check it's you, so the journal lock wasn't changed."
        }
        val canOpen = unavailable?.reason == AppLockAvailability.NoneEnrolled || unavailable?.reason == AppLockAvailability.NoHardware
        AlertDialog(
            onDismissRequest = { problem = null },
            title = { Text(if (unavailable != null) "The journal lock can't be turned on yet" else "Journal lock") },
            text = { Text(text) },
            confirmButton = {
                if (canOpen) TextButton(onClick = { problem = null; context.openSecuritySettings() }) { Text("Open settings") }
                else TextButton(onClick = { problem = null }) { Text("OK") }
            },
            dismissButton = { if (canOpen) TextButton(onClick = { problem = null }) { Text("Not now") } }
        )
    }
}

@Composable
fun rememberJournalLockSwitch(): JournalLockSwitch {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context) { JournalLockSwitch(context, context.findActivity(), scope) }
}

/**
 * Something opened by id from outside the journal (a recording, a note, a study session) that may be journal
 * content. Call at the top of the screen and return when it says true: while the journal lock is locked, it
 * draws nothing until [kind] says what the item is, then the lock screen for journal content. With the lock off
 * or unlocked it draws nothing and returns false at once.
 */
@Composable
fun journalItemLocked(key: Any?, kind: suspend () -> String?, onBack: () -> Unit): Boolean {
    val hidden by JournalLock.hidesJournal.collectAsState()
    if (!hidden) return false
    var loaded by remember(key) { mutableStateOf(false) }
    var known by remember(key) { mutableStateOf<String?>(null) }
    LaunchedEffect(key) { known = runCatching { kind() }.getOrNull(); loaded = true }
    return when {
        !loaded -> { Box(Modifier.fillMaxSize().background(MM.colors.background)); true }
        JournalVisibility.isJournal(known) -> { JournalLockGate(onBack = onBack) {}; true }
        else -> false
    }
}
