package com.craftflowtechnologies.meetingmind.feature.world.kit

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Mat
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.Spring
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.lerp
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v

enum class Mood { OPEN, HAPPY, UP, SLEEP }

/** What the companion carries in this place. */
enum class Prop { NONE, CAN, BOOK, LANTERN }

/** What the companion wears: a hat in a colour, or nothing. */
data class Outfit(val hat: Int? = null, val coat: Boolean = false)

/** The companion in the world: where it is, how it feels, and how it moves. */
class Companion3D {
    var x = 0f
    var y = 0f
    var z = 1.5f
    var yaw = 0f
    var face = 0f
    var mood = Mood.OPEN
    var prop = Prop.NONE
    var outfit = Outfit()
    var blink = 2f
    var wave = 0f
    val squash = Spring(1f, 180f, 11f)
    val sprout = Spring(0f, 70f, 4f)

    private class Hop(val from: V3, val to: V3, var t: Float, val d: Float, val then: (() -> Unit)?)
    private var hop: Hop? = null
    val hopping: Boolean get() = hop != null

    /** The point above its head, for a speech bubble. */
    fun above() = v(x, y + 1.45f, z)

    fun place(px: Float, py: Float, pz: Float) { x = px; y = py; z = pz; hop = null; face = 0f; yaw = 0f }

    fun hopTo(tx: Float, ty: Float, tz: Float, reduced: Boolean, then: (() -> Unit)? = null) {
        if (reduced) { place(tx, ty, tz); then?.invoke(); return }
        val d = clamp(kotlin.math.hypot(tx - x, tz - z) * .16f, .34f, .9f)
        hop = Hop(v(x, y, z), v(tx, ty, tz), -.08f, d, then)
        face = kotlin.math.atan2(tx - x, tz - z)
        squash.v -= 4f
    }

    fun tickled() { squash.v += 7f; sprout.v += 6f; wave = 1.6f }

    /** Returns where it landed, when it lands. */
    fun update(dt: Float, random: Float): V3? {
        squash.step(dt); sprout.step(dt)
        var landed: V3? = null
        hop?.let { h ->
            h.t += dt
            if (h.t > 0) {
                val k = minOf(1f, h.t / h.d)
                x = lerp(h.from.x, h.to.x, k); z = lerp(h.from.z, h.to.z, k)
                y = lerp(h.from.y, h.to.y, k) + sin(k * PI) * .7f
                if (k >= 1f) {
                    hop = null; face = 0f; squash.v -= 6f; sprout.v += 4.5f
                    landed = v(x, y, z)
                    h.then?.invoke()
                }
            }
        }
        blink -= dt
        if (blink < 0) blink = 2f + random * 3f
        wave = maxOf(0f, wave - dt)
        var d = (face - yaw) % TAU
        if (d > PI) d -= TAU
        if (d < -PI) d += TAU
        yaw += d * minOf(1f, dt * 9f)
        return landed
    }
}

/** Draws the companion standing on [base]. */
fun Draw.companion(c: Companion3D, base: Mat) {
    val night = c.mood == Mood.SLEEP
    val breathe = sin(tm * (if (night) 1.4f else 2.6f)) * .018f
    val sq = clamp(c.squash.x, .6f, 1.45f)
    val wide = 1f / kotlin.math.sqrt(sq)
    val root = M(base, sx = wide, sy = sq + breathe, sz = wide)
    val body = M(root, 0f, .56f, 0f)
    val skin = 0x8f91f4
    for (s in floatArrayOf(-1f, 1f)) D(Shapes.sphere, M(base, s * .19f, .07f + (if (c.hopping) .06f else 0f), .06f, sx = .13f, sy = .085f, sz = .18f), 0x6f6fd6, rim = .5f)
    ball(body, 0f, 0f, 0f, .5f, .52f, .48f, skin, rim = .75f, gloss = .55f)
    val blink = if (c.blink < .13f) .12f else 1f
    for (s in floatArrayOf(-1f, 1f)) {
        val ex = s * .17f; val ey = .07f; val ez = .445f
        when (c.mood) {
            Mood.HAPPY -> D(Shapes.arc, M(body, ex, ey, ez + .02f, -.08f, s * .34f, 0f, .075f, .075f, .05f), 0x17142e, rim = 0f)
            Mood.SLEEP -> D(Shapes.arc, M(body, ex, ey, ez + .02f, -.08f, s * .34f, PI, .07f, .05f, .05f), 0x17142e, rim = 0f)
            else -> {
                val up = if (c.mood == Mood.UP) .05f else 0f
                ball(body, ex, ey + up, ez, .068f, .094f * blink, .05f, 0x17142e, rim = 0f, gloss = 1f)
                if (blink > .5f) {
                    ball(body, ex + .022f, ey + .035f + up, ez + .045f, .023f, .026f, .012f, 0xffffff, em = 1f, noCast = true)
                    ball(body, ex - .022f, ey - .03f + up, ez + .048f, .01f, .01f, .008f, 0xffffff, em = 1f, noCast = true)
                }
            }
        }
        D(Shapes.sphere, M(body, s * .3f, -.07f, .375f, 0f, s * .66f, 0f, .085f, .05f, .02f), 0xee8fc4, em = .35f, noCast = true)
        val waving = if (s > 0 && c.wave > 0) sin(tm * 14f) * .12f + .34f else 0f
        val hy = -.14f + waving + (if (c.hopping) .16f else 0f) + sin(tm * 2.6f + s) * .012f
        ball(body, s * (.5f + (if (waving != 0f) .05f else 0f)), hy, .1f, .11f, .1f, .11f, skin, rim = .75f, gloss = .55f)
    }
    if (c.mood == Mood.SLEEP) ball(body, 0f, -.09f, .475f, .035f, .04f, .02f, 0x17142e)
    else D(Shapes.arc, M(body, 0f, -.065f, .478f, .14f, 0f, PI, .06f, .045f, .04f), 0x17142e, rim = 0f)
    // the sprout on a spring
    val sp = c.sprout.x
    val stem = M(body, 0f, .5f, 0f, sp * .6f, 0f, sp + sin(tm * 1.9f) * .05f)
    rod(stem, v(0f, -.02f, 0f), v(0f, .24f, 0f), .028f, 0x4e9a68)
    for (s in floatArrayOf(-1f, 1f)) {
        val lm = M(stem, 0f, .23f, 0f, 0f, 0f, s * (.5f + sp * s * .8f))
        D(Shapes.sphere, M(lm, s * .14f, 0f, 0f, sx = .15f, sy = .04f, sz = .085f), 0x8ddc9d, rim = .5f, gloss = .3f)
    }
    when (c.prop) {
        Prop.LANTERN -> {
            val l = M(body, .66f, -.12f, .14f, 0f, 0f, sin(tm * 2f) * .12f)
            D(Shapes.ring, M(l, 0f, .03f, 0f, sx = .07f, sy = .07f, sz = .1f), 0xc7792e)
            ball(l, 0f, -.14f, 0f, .11f, .14f, .11f, 0xffe6a3, em = .95f)
            D(Shapes.cylinder, M(l, 0f, -.03f, 0f, sx = .085f, sy = .04f, sz = .085f), 0xc7792e)
            D(Shapes.cylinder, M(l, 0f, -.3f, 0f, sx = .075f, sy = .04f, sz = .075f), 0xc7792e)
        }
        Prop.CAN -> {
            val can = M(body, .68f, -.08f, .2f, 0f, -.2f, -.55f + sin(tm * 5f) * .06f)
            D(Shapes.cylinder, M(can, 0f, -.17f, 0f, sx = .17f, sy = .28f, sz = .17f), 0x7fc4ea, gloss = .8f, rim = .5f)
            rod(can, v(.12f, -.04f, 0f), v(.42f, .2f, 0f), .035f, 0x7fc4ea, gloss = .6f)
            ball(can, .43f, .21f, 0f, .065f, .04f, .065f, 0xa9dcf5)
            D(Shapes.ring, M(can, -.12f, .02f, 0f, sx = .12f, sy = .14f, sz = .2f), 0x5fa9d4)
        }
        Prop.BOOK -> {
            val b = M(body, 0f, -.2f, .56f, -.55f, 0f, 0f)
            for (s in floatArrayOf(-1f, 1f)) D(Shapes.box, M(b, s * .15f, 0f, 0f, 0f, s * -.22f, 0f, .15f, .19f, .015f), 0xfbf6ec, em = .15f)
            D(Shapes.box, M(b, 0f, 0f, -.04f, sx = .31f, sy = .2f, sz = .012f), 0x8b4a5a)
        }
        Prop.NONE -> Unit
    }
    // what it wears here
    val dressed = M(M(base, sx = wide, sy = sq, sz = wide), 0f, .56f, 0f)
    if (c.outfit.coat) {
        D(dressShape, M(dressed, 0f, -.5f, 0f, sx = 1.38f, sy = .52f, sz = 1.3f), 0xffd12e, rim = .6f, gloss = .6f)
        ball(dressed, 0f, .2f, -.13f, .55f, .46f, .46f, 0xffd12e, rim = .6f, gloss = .6f)
    } else c.outfit.hat?.let { hat ->
        val m = M(dressed, -.06f, .45f, -.02f, 0f, 0f, .14f)
        D(Shapes.cylinder, M(m, sx = .45f, sy = .05f, sz = .45f), hat, rim = .4f)
        ball(m, 0f, .05f, 0f, .3f, .19f, .3f, hat, rim = .4f, gloss = .1f)
    }
}
