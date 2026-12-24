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
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.lerp
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v

enum class Mood { OPEN, HAPPY, UP, SLEEP }

/** What the companion carries in this place. */
enum class Prop { NONE, CAN, BOOK, LANTERN, UMBRELLA }

/** A look that passes over the face for a moment, on top of its [Mood]. */
enum class Feeling { GASP, GIGGLE, SIDE, SOFT, PROUD, WONDER, HUSH }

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

    var feeling: Feeling? = null
        private set
    private var feelingFor = 0f
    /** Where the eyes look, -1 to 1 across and up. */
    var lookX = 0f
        private set
    var lookY = 0f
        private set
    private var toX = 0f
    private var toY = 0f
    private var lookFor = 0f
    /** Seconds of talking left; the mouth moves while there are some. */
    var talkFor = 0f
    /** How far the mouth is open, 0 to 1. */
    var talk = 0f
        private set
    /** Picked up by the person. */
    var held = false
        private set
    private var fall: Fall? = null
    val falling: Boolean get() = fall != null
    /** Sways sideways while carried. */
    val lean = Spring(0f, 80f, 6f)
    /** Holding a cup, and how far into a sip (seconds left). */
    var cup = false
    var sip = 0f
    private var time = 0f

    private class Fall(var up: Float, var sideways: Float)

    fun feel(f: Feeling, seconds: Float = 2f) {
        feeling = f; feelingFor = seconds
        squash.v += if (f == Feeling.GASP) 6f else if (f == Feeling.SOFT) -2f else 3f
        if (f == Feeling.GASP) sprout.v += 5f
    }

    fun lookAt(x: Float, y: Float, seconds: Float = 2.4f) { toX = clamp(x, -1f, 1f); toY = clamp(y, -1f, 1f); lookFor = seconds }

    fun lift() { held = true; fall = null; hop = null; face = 0f; lean.t = 0f }

    fun carry(px: Float, py: Float, pz: Float, swing: Float) {
        if (!held) return
        x = px; y = py; z = pz; lean.t = clamp(swing, -.5f, .5f)
    }

    /** Let go: falls, with the sideways speed it was moving at. */
    fun drop(sideways: Float = 0f) {
        if (!held) return
        held = false; lean.t = 0f
        fall = Fall(0f, clamp(sideways, -4f, 4f))
    }

    private class Hop(val from: V3, val to: V3, var t: Float, val d: Float, val then: (() -> Unit)?)
    private var hop: Hop? = null
    val hopping: Boolean get() = hop != null

    /** The point above its head, for a speech bubble. */
    fun above() = v(x, y + 1.45f, z)

    fun place(px: Float, py: Float, pz: Float) {
        x = px; y = py; z = pz; hop = null; face = 0f; yaw = 0f
        held = false; fall = null; lean.t = 0f; lean.snap()
    }

    fun hopTo(tx: Float, ty: Float, tz: Float, reduced: Boolean, then: (() -> Unit)? = null) {
        if (reduced) { place(tx, ty, tz); then?.invoke(); return }
        val d = clamp(kotlin.math.hypot(tx - x, tz - z) * .16f, .34f, .9f)
        hop = Hop(v(x, y, z), v(tx, ty, tz), -.08f, d, then)
        face = kotlin.math.atan2(tx - x, tz - z)
        squash.v -= 4f
    }

    fun tickled() { squash.v += 7f; sprout.v += 6f; wave = 1.6f }

    /** Returns where it landed, when it lands. [ground] is the height of the land at x, z. */
    fun update(dt: Float, random: Float, ground: (Float, Float) -> Float = { _, _ -> y }): V3? {
        squash.step(dt); sprout.step(dt); lean.step(dt)
        time += dt
        var landed: V3? = null
        fall?.let { f ->
            f.up -= 13f * dt
            y += f.up * dt
            x = clamp(x + f.sideways * dt, -3.4f, 3.4f)
            val floor = ground(x, z)
            if (y <= floor) {
                y = floor
                if (f.up < -3.4f) { squash.v -= 9f; f.up *= -.32f; f.sideways *= .5f; landed = v(x, y, z) }
                else { fall = null; squash.v -= 5f }
            }
        }
        if (feelingFor > 0f) { feelingFor -= dt; if (feelingFor <= 0f) feeling = null }
        if (lookFor > 0f) { lookFor -= dt; if (lookFor <= 0f) { toX = 0f; toY = 0f } }
        val ease = minOf(1f, dt * 12f)
        lookX += (toX - lookX) * ease; lookY += (toY - lookY) * ease
        talkFor = maxOf(0f, talkFor - dt)
        talk = if (talkFor > 0f) .35f + .65f * kotlin.math.abs(sin(time * 11f) * sin(time * 4.3f + 1f)) else 0f
        sip = maxOf(0f, sip - dt)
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

private const val SKIN = 0x8f91f4
private const val INK = 0x17142e
private const val MOUTH = 0x3a1430

private val cupShape by lazy { Shapes.lathe(listOf(.02f to 0f, .09f to 0f, .13f to .05f, .15f to .16f, .13f to .16f, .11f to .06f, .02f to .04f), 16) }
private val domeShape by lazy { Shapes.lathe(listOf(.6f to .02f, .66f to 0f, .61f to .13f, .47f to .235f, .25f to .305f, .02f to .33f), 24) }

/** A china cup standing on [m], full of tea. */
fun Draw.teacup(m: Mat, colour: Int = 0xfff6ea, full: Boolean = true) {
    D(cupShape, m, colour, gloss = .7f, rim = .5f)
    if (full) D(Shapes.disc, M(m, 0f, .13f, 0f, sx = .13f, sy = .13f, sz = .13f), 0xb8672c, gloss = 1f, noCast = true)
    D(Shapes.ring, M(m, .17f, .09f, 0f, sx = .05f, sy = .055f, sz = .2f), colour, gloss = .6f)
    D(Shapes.ring, M(m, 0f, .115f, 0f, PI / 2, 0f, 0f, .143f, .143f, .25f), 0xf08fb0)
}

/** Draws the companion standing on [base]. */
fun Draw.companion(c: Companion3D, base: Mat) {
    val night = c.mood == Mood.SLEEP
    val f = if (night) null else c.feeling
    val still = tm == 0f
    val breathe = sin(tm * (if (night) 1.4f else 2.6f)) * .018f
    val giggle = if (f == Feeling.GIGGLE && !still) kotlin.math.abs(sin(t * 13f)) * .045f else 0f
    val sq = clamp(c.squash.x + giggle, .6f, 1.45f)
    val wide = 1f / kotlin.math.sqrt(sq)
    val root = M(base, 0f, giggle * .6f, 0f, 0f, 0f, c.lean.x, wide, sq + breathe, wide)
    val body = M(root, 0f, .56f, 0f)
    val dangle = if (c.held) .12f else 0f
    for (s in floatArrayOf(-1f, 1f)) D(
        Shapes.sphere,
        M(base, s * .19f, .07f + (if (c.hopping) .06f else 0f) - dangle, .06f, if (c.held) sin(tm * 9f + s) * .5f else 0f, 0f, 0f, .13f, .085f, .18f),
        0x6f6fd6, rim = .5f
    )
    ball(body, 0f, 0f, 0f, .5f, .52f, .48f, SKIN, rim = .75f, gloss = .55f)
    ball(body, 0f, -.17f, .1f, .36f, .31f, .392f, 0xa9abfb, rim = .3f, gloss = .3f, noCast = true)
    val shut = f == Feeling.GIGGLE || f == Feeling.PROUD || (f == null && c.mood == Mood.HAPPY && c.talk == 0f)
    val big = if (f == Feeling.GASP || c.held) 1.28f else if (f == Feeling.SOFT) 1.08f else 1f
    val blink = if (c.blink < .13f && f != Feeling.GASP) .12f else 1f
    val lx = c.lookX * .038f + if (f == Feeling.SIDE) .05f else 0f
    val ly = c.lookY * .028f
    for (s in floatArrayOf(-1f, 1f)) {
        val ex = s * .17f; val ey = .07f; val ez = .445f
        if (night) D(Shapes.arc, M(body, ex, ey, ez + .02f, -.08f, s * .34f, PI, .07f, .05f, .05f), INK, rim = 0f)
        else if (shut) D(Shapes.arc, M(body, ex, ey, ez + .02f, -.08f, s * .34f, 0f, .075f, .075f, .05f), INK, rim = 0f)
        else {
            val up = (if (c.mood == Mood.UP || f == Feeling.WONDER) .05f else 0f) + ly
            val x = ex + lx
            ball(body, x, ey + up, ez, .068f * big, .094f * blink * big, .05f, INK, rim = 0f, gloss = 1f)
            if (blink > .5f) {
                ball(body, x + .022f, ey + .035f + up, ez + .045f, .023f * big, .026f * big, .012f, 0xffffff, em = 1f, noCast = true)
                ball(body, x - .022f, ey - .03f + up, ez + .048f, .011f, .011f, .008f, 0xffffff, em = 1f, noCast = true)
            }
            if (f == Feeling.SIDE) ball(body, x, ey + .078f, ez + .004f, .088f, .062f, .062f, 0x8486ec, rim = .3f, noCast = true)
        }
        // eyebrows carry most of the gossip
        if (f != null) {
            val h = when (f) { Feeling.GASP -> .255f; Feeling.SIDE -> if (s > 0) .225f else .175f; Feeling.SOFT -> .205f; Feeling.WONDER -> .24f; else -> .2f }
            val tilt = when (f) { Feeling.SIDE -> if (s > 0) -.32f else .1f; Feeling.SOFT -> s * .42f; Feeling.HUSH -> -s * .25f; else -> 0f }
            D(Shapes.sphere, M(body, ex + lx * .5f, h, .437f - h * .1f, -.45f, s * .34f, tilt, .058f, .0135f, .018f), 0x4b4cae, rim = 0f, noCast = true)
        }
        D(Shapes.sphere, M(body, s * .3f, -.07f, .375f, 0f, s * .66f, 0f, .085f, .05f, .02f), if (f == Feeling.GIGGLE || f == Feeling.PROUD) 0xff83bd else 0xee8fc4, em = .4f, noCast = true)
        // hands
        val waving = if (s > 0 && c.wave > 0) sin(tm * 14f) * .12f + .34f else 0f
        var hx = s * (.5f + if (waving != 0f) .05f else 0f)
        var hy = -.14f + waving + (if (c.hopping) .16f else 0f) + sin(tm * 2.6f + s) * .012f
        var hz = .1f
        if (c.held) { hy = .27f + sin(tm * 11f + s) * .04f; hx = s * .47f }
        else when {
            f == Feeling.GASP -> { hx = s * .3f; hy = -.17f; hz = .42f }
            f == Feeling.HUSH && s > 0 -> { hx = .1f; hy = -.09f; hz = .52f }
            f == Feeling.SOFT -> { hx = s * .13f; hy = -.2f; hz = .46f }
            f == Feeling.PROUD -> { hx = s * .46f; hy = -.2f; hz = .22f }
            f == Feeling.WONDER && s > 0 -> { hx = .24f; hy = -.13f; hz = .44f }
        }
        if (s < 0 && c.cup && !c.held && f != Feeling.GASP && f != Feeling.SOFT) {
            val k = if (c.sip > 0f) sin(clamp(c.sip / .9f, 0f, 1f) * PI) else 0f
            hx = -.33f + k * .2f; hy = -.12f - k * .06f; hz = .42f + k * .06f
            teacup(M(body, hx + .02f, hy + .03f, hz + .1f, if (c.sip > 0f) -.4f else 0f, -.5f, 0f, .95f, .95f, .95f))
        }
        ball(body, hx, hy, hz, .11f, .1f, .11f, SKIN, rim = .75f, gloss = .55f)
    }
    // mouth: a closed smile, or open and moving while it talks
    val tk = c.talk
    when {
        night -> ball(body, 0f, -.09f, .475f, .035f, .04f, .02f, INK)
        f == Feeling.GASP && tk < .05f -> ball(body, 0f, -.095f, .468f, .042f, .058f, .03f, MOUTH, rim = 0f)
        tk > .05f -> {
            val h = .018f + .05f * tk
            ball(body, 0f, -.085f - h * .4f, .466f, .055f + .02f * (1 - tk), h, .032f, MOUTH, rim = 0f)
            ball(body, 0f, -.098f - h * .85f, .474f, .034f, h * .4f, .028f, 0xff7f9f, rim = 0f, noCast = true)
        }
        f == Feeling.SIDE -> D(Shapes.arc, M(body, .035f, -.075f, .476f, .14f, .1f, PI + .35f, .05f, .03f, .04f), INK, rim = 0f)
        f == Feeling.GIGGLE || f == Feeling.PROUD -> {
            ball(body, 0f, -.092f, .464f, .072f, .05f, .03f, MOUTH, rim = 0f)
            ball(body, 0f, -.115f, .474f, .042f, .022f, .026f, 0xff7f9f, rim = 0f, noCast = true)
        }
        else -> D(Shapes.arc, M(body, 0f, -.065f, .478f, .14f, 0f, PI, if (f == Feeling.SOFT) .042f else .06f, if (f == Feeling.SOFT) .026f else .045f, .04f), INK, rim = 0f)
    }
    // the sprout on a spring
    val sp = c.sprout.x
    val droop = if (f == Feeling.SOFT) .5f else if (f == Feeling.GASP) -.25f else 0f
    val stem = M(body, 0f, .5f, 0f, sp * .6f, 0f, sp + sin(tm * 1.9f) * .05f)
    rod(stem, v(0f, -.02f, 0f), v(0f, .24f, 0f), .028f, 0x4e9a68)
    for (s in floatArrayOf(-1f, 1f)) {
        val lm = M(stem, 0f, .23f, 0f, 0f, 0f, s * (.5f + sp * s * .8f - droop))
        D(Shapes.sphere, M(lm, s * .14f, 0f, 0f, sx = .15f, sy = .04f, sz = .085f), 0x8ddc9d, rim = .5f, gloss = .3f)
    }
    when (if (c.held) Prop.NONE else c.prop) {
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
        Prop.UMBRELLA -> {
            val u = M(body, .52f, -.1f, .12f, 0f, 0f, -.12f)
            rod(u, v(0f, -.1f, 0f), v(0f, 1.18f, 0f), .02f, 0x7a5230)
            val canopy = M(u, -.2f, .98f, 0f)
            D(domeShape, canopy, 0xff8fa9, rim = .5f, gloss = .5f)
            for (i in 0 until 8) {
                val a = i / 8f * TAU
                ball(canopy, cos(a) * .66f, 0f, sin(a) * .66f, .03f, .03f, .03f, 0xfff3e0)
            }
            ball(u, -.2f, 1.34f, 0f, .05f, .05f, .05f, 0xd9a441, gloss = .8f)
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
