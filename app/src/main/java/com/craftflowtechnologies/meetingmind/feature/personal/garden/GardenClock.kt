package com.craftflowtechnologies.meetingmind.feature.personal.garden

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.sin

/**
 * The garden's one clock, in seconds. Everything that moves in the garden reads it in the draw
 * phase, so a frame redraws without recomposing. It ticks at about 30 fps, only while the screen
 * is resumed, and holds at [still] when [animate] is off (reduced motion, tests).
 */
@Composable
fun rememberGardenTime(animate: Boolean, still: Float = GardenStill): State<Float> {
    val time = remember { mutableFloatStateOf(still) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(animate, lifecycle) {
        if (!animate) { time.floatValue = still; return@LaunchedEffect }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var start = -1L
            var last = 0L
            val offset = time.floatValue
            while (true) {
                withFrameNanos { now ->
                    if (start < 0L) start = now
                    // About 30 fps: slow ambient motion does not need more, and the battery thanks us.
                    if (now - last >= FrameNanos) {
                        last = now
                        time.floatValue = offset + (now - start) / 1_000_000_000f
                    }
                }
            }
        }
    }
    return time
}

/** The moment a still garden shows: mid-sway, the lights half lit. */
const val GardenStill = 2.1f

private const val FrameNanos = 33_000_000L

/**
 * One wind for the whole garden. A gust comes every [Period] seconds and travels left to right
 * over 1.5 s, so grass, plants and petals bend one after another, never in step.
 */
object Wind {
    const val Period = 7f

    /** The gust's strength, 0 to 1, at time [t] for a point [x] of the way across (0 left, 1 right). */
    fun gust(t: Float, x: Float): Float {
        val local = ((t - x.coerceIn(0f, 1f) * 1.5f) % Period + Period) % Period
        return when {
            local < 0.9f -> ease(local / 0.9f)
            local < 2.6f -> 1f - ease((local - 0.9f) / 1.7f)
            else -> 0f
        }
    }

    /** A slow wave between −1 and 1 with its own [period] and [phase] (0..1), for idle motion. */
    fun wave(t: Float, period: Float, phase: Float = 0f): Float = sin(2f * PI.toFloat() * (t / period + phase))

    /** Between [from] and [to], easing in and out, on a wave of [period] seconds. */
    fun swing(t: Float, period: Float, from: Float, to: Float, phase: Float = 0f): Float {
        val k = 0.5f + 0.5f * wave(t, period, phase)
        return from + (to - from) * k
    }

    private fun ease(k: Float): Float = k * k * (3f - 2f * k)
}
