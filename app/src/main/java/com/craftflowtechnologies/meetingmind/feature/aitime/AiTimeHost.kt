package com.craftflowtechnologies.meetingmind.feature.aitime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.AiTimeStore
import com.craftflowtechnologies.meetingmind.core.usage.AiUsageLedger
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood

/** Which AI-time sheet is open, if any. */
enum class AiTimeSheetKind { AI_TIME, OUT_OF_TIME }

/**
 * Opens the AI-time sheets. Keep one in the screen (see [rememberAiTimeSheetState]) and pass it to
 * [AiTimeHost] and to the header orb: a tap calls [orbTapped].
 */
@Stable
class AiTimeSheetState {
    var open: AiTimeSheetKind? by mutableStateOf(null)
        private set

    fun showAiTime() { open = AiTimeSheetKind.AI_TIME }

    fun showOutOfTime() { open = AiTimeSheetKind.OUT_OF_TIME }

    /** The orb was tapped: while resting it explains the refill; otherwise it shows the meters. */
    fun orbTapped(aiTime: AiTime) {
        open = if (aiTime.mood == GlowMood.RESTING) AiTimeSheetKind.OUT_OF_TIME else AiTimeSheetKind.AI_TIME
    }

    fun dismiss() { open = null }
}

@Composable
fun rememberAiTimeSheetState(): AiTimeSheetState = remember { AiTimeSheetState() }

/** The app's one "Your AI time" host, so any Glow orb can open it. Null outside the app (tests, previews). */
val LocalAiTimeSheet = androidx.compose.runtime.staticCompositionLocalOf<AiTimeSheetState?> { null }

/**
 * Hosts the two sheets and the once-per-period "time ran out" note. Draws nothing in place; put it
 * anywhere in the screen. [orb] draws Glow (the main session passes GlowOrb). It also starts the
 * usage ledger's recording, which is idempotent.
 */
@Composable
fun AiTimeHost(
    state: AiTimeSheetState,
    orb: @Composable (AiTime, Dp) -> Unit,
    onSeePlans: () -> Unit,
    onManage: () -> Unit,
    onOwnKey: () -> Unit,
    closedTesting: Boolean = false
) {
    val context = LocalContext.current
    val store = remember(context) { AiTimeStore(context) }
    val usage by UsageMeter.state.collectAsState()
    val entries by AiUsageLedger.entries.collectAsState()
    var prefs by remember(store) { mutableStateOf(store.prefs()) }
    val now = System.currentTimeMillis()
    val aiTime = AiTime.from(usage, closedTesting, now)

    LaunchedEffect(context) {
        AiUsageLedger.attach(context)
        AiUsageLedger.startRecording(this)
    }

    // Once per period, when the time runs out, say so. The orb opens the same note at any time.
    LaunchedEffect(aiTime.mood, aiTime.refillsAtMs) {
        if (aiTime.mood == GlowMood.RESTING && !store.outOfTimeShownFor(aiTime.refillsAtMs)) {
            store.markOutOfTimeShown(aiTime.refillsAtMs)
            state.showOutOfTime()
        }
    }

    when (state.open) {
        AiTimeSheetKind.AI_TIME -> AiTimeSheet(
            aiTime = aiTime,
            entries = entries,
            prefs = prefs,
            nowMs = now,
            orb = orb,
            onPrefsChange = { changed ->
                prefs = changed
                store.save(changed)
            },
            onSeePlans = { state.dismiss(); onSeePlans() },
            onManage = { state.dismiss(); onManage() },
            onDismiss = state::dismiss
        )
        AiTimeSheetKind.OUT_OF_TIME -> OutOfTimeSheet(
            aiTime = aiTime,
            nowMs = now,
            orb = orb,
            onSeePlans = { state.dismiss(); onSeePlans() },
            onOwnKey = { state.dismiss(); onOwnKey() },
            onDismiss = state::dismiss
        )
        null -> Unit
    }
}

/** The current AI time as the host sees it, for the header orb to read on tap. */
fun currentAiTime(closedTesting: Boolean, nowMs: Long): AiTime =
    AiTime.from(UsageMeter.state.value, closedTesting, nowMs)
