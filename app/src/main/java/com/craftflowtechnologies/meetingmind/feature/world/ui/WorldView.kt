package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.feature.world.android.WorldTextureView
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import kotlinx.coroutines.delay
import java.util.Calendar

/** The app turns the world on (MainActivity). Off elsewhere, so tests and previews see the classic screens. */
val LocalWorldEnabled = compositionLocalOf { false }

/** True on a page opened from a circle's island, so its cards take the island's brighter dress. */
val LocalIslandPage = compositionLocalOf { false }

/** Set once if this phone can't draw the world; the app then stays on its classic screens. */
object WorldSupport {
    var failed by mutableStateOf(false)
}

@Composable
fun worldAvailable(): Boolean = LocalWorldEnabled.current && !WorldSupport.failed

/** Lets the card move things in the world ("water", "up", "paddle"). */
class WorldHandle {
    internal var view: WorldTextureView? = null
    fun act(action: String) { view?.act(action) }
}

@Composable
fun rememberWorldHandle() = remember { WorldHandle() }

/** A whole-screen place takes every drag; a small scene in a page leaves vertical drags to the page. */
enum class WorldGestures { PLACE, IN_PAGE }

@Composable
private fun rememberPowerSaver(): Boolean {
    val context = LocalContext.current
    var saver by remember { mutableStateOf((context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                saver = (c.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return saver
}

/** Calendar, not java.time: every world asks this, and the app still installs on Android 7. */
private fun minuteNow(): Int = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }

/** The world's clock follows the phone's. */
@Composable
private fun rememberMinuteOfDay(): Int {
    val minute by produceState(minuteNow()) {
        while (true) {
            delay(30_000)
            value = minuteNow()
        }
    }
    return minute
}

/**
 * One live scene. [cardShare] is how much of the bottom a card covers, so the picture sits above it.
 * Scenes are values: pass a new one when the data changes.
 */
@Composable
fun WorldView(
    scene: WorldScene,
    modifier: Modifier = Modifier,
    cardShare: Float = 0f,
    gestures: WorldGestures = WorldGestures.PLACE,
    handle: WorldHandle? = null,
    /** A heavy day: it rains in the world. */
    rain: Boolean = false,
    onTap: (WorldTap) -> Unit = {}
) {
    val reduced = LocalCompanionReducedMotion.current ?: (MM.motion.reduced || rememberSystemAnimationScale() == 0f)
    val saver = rememberPowerSaver()
    val minute = rememberMinuteOfDay()
    val latestTap by rememberUpdatedState(onTap)
    val haptics = LocalHapticFeedback.current
    var view by remember { mutableStateOf<WorldTextureView?>(null) }

    LaunchedEffect(view, reduced, saver, cardShare, minute) { view?.configure(reduced, saver, cardShare, minute) }
    // After the settings, so the first picture is already framed for the card.
    LaunchedEffect(view, scene) { view?.show(scene) }
    LaunchedEffect(view, rain) { view?.act(if (rain) "weather:rain" else "weather:clear") }

    Box(
        modifier
            .semantics { contentDescription = scene.description }
            .onGloballyPositioned { c -> val b = c.boundsInWindow(); view?.setInView(b.width > 0f && b.height > 0f) }
    ) {
        AndroidView(
            factory = { context ->
                WorldTextureView(context).also {
                    it.onFailure = { WorldSupport.failed = true }
                    view = it
                    handle?.view = it
                }
            },
            update = {
                it.onTap = { tap -> latestTap(tap) }
                it.onLift = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
            },
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize()
                .pointerInput(gestures) {
                    detectTapGestures(
                        onPress = {
                            if (gestures == WorldGestures.PLACE) view?.press(it.x, it.y)
                            tryAwaitRelease()
                            view?.unpress()
                        },
                        onLongPress = {},
                        onTap = { view?.tap(it.x, it.y) }
                    )
                }
                .pointerInput(gestures) {
                    var moved = Offset.Zero
                    val end = { moved = Offset.Zero; view?.release(); Unit }
                    if (gestures == WorldGestures.PLACE) detectDragGestures(
                        onDragStart = { view?.grab(it.x, it.y) }, onDragEnd = end, onDragCancel = end
                    ) { change, amount ->
                        change.consume(); moved += amount; view?.drag(moved.x, moved.y)
                    } else detectHorizontalDragGestures(onDragEnd = end, onDragCancel = end) { change, amount ->
                        change.consume(); moved += Offset(amount, 0f); view?.drag(moved.x, 0f)
                    }
                }
                // Press and hold picks a thing up. Last, so it sees the finger before the page and the turning do.
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { view?.lift(it.x, it.y) }, onDragEnd = { view?.drop() }, onDragCancel = { view?.cancelCarry() }
                    ) { change, _ -> change.consume(); view?.carry(change.position.x, change.position.y) }
                }
        )
    }
    DisposableEffect(Unit) { onDispose { handle?.view = null } }
}
