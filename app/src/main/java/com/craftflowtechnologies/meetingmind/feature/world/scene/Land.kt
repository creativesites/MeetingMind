package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import kotlin.math.hypot

/** Two-tone earth with an optional sandy path ([path] gives 0..1) and last say ([extra]). */
fun earth(a: Int, b: Int, path: ((Float, Float) -> Float)? = null, extra: ((V3, Float, Float) -> V3)? = null): (Float, Float) -> V3 {
    val ca = rgb(a); val cb = rgb(b); val sand = rgb(0xc99a63)
    return { x, z ->
        val n = .5f + .5f * sin(x * 1.3f + sin(z * 1.1f) * 2) * cos(z * 1.6f + x * .3f)
        var c = mix(ca, cb, n)
        val f = sin(x * 4.1f + sin(z * 3.3f)) * sin(z * 4.7f + x * .9f)
        c *= (1 + f * .035f)
        if (path != null) c = mix(c, sand, clamp(path(x, z), 0f, 1f))
        extra?.invoke(c, x, z) ?: c
    }
}

/** Flat where the scene is, rolling up further out. */
fun rolling(amp: Float, flat: Float = 7f): (Float, Float) -> Float = { x, z ->
    val far = maxOf(0f, hypot(x * .8f, z * .7f) - flat)
    minOf(far * far * .012f * amp * (1 + .6f * sin(x * .3f) + .4f * sin(z * .4f + x * .2f)), 3.5f * amp)
}

/** A small sway for hanging things. */
fun Draw.sway(x: Float): Float = if (reduced) 0f else sin(t * 1.1f + x * 1.7f) * .035f
