package com.craftflowtechnologies.meetingmind.feature.world.scene.work

import com.craftflowtechnologies.meetingmind.feature.world.scene.Thing
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Mat
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.tint
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Flight
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import kotlin.math.abs
import kotlin.math.hypot

/** A four-sided roof, and a pointer for signposts. */
internal val PYRAMID = Shapes.lathe(listOf(0f to 0f, 1f to 0f, 1f to 0f, 0f to 1f), 4)

internal val POT = Shapes.lathe(listOf(.02f to 0f, .2f to 0f, .38f to .2f, .4f to .45f, .28f to .62f, .18f to .68f, .23f to .74f, .02f to .74f), 22)

/** A paved patch in the meadow: where the thing the page is about stands. */
internal fun paved(cx: Float, cz: Float, rx: Float, rz: Float, colour: Int): (V3, Float, Float) -> V3 {
    val stone = rgb(colour)
    return { c, x, z -> mix(c, stone, clamp((1.15f - hypot((x - cx) / rx, (z - cz) / rz)) * 3f, 0f, 1f)) }
}

internal fun meadowGround(extra: (V3, Float, Float) -> V3) = Ground(
    height = rolling(.6f, 6.5f),
    colour = earth(0x72ad46, 0xa7c95c, extra = extra),
    grass = intArrayOf(0x5e9a3a, 0xc6dd70),
    hills = intArrayOf(0x8fbf7e, 0x8cb3a0, 0xa3b9c4)
)

/**
 * One small world at the top of a Work page. The page says everything in words too; a tap here is
 * a second way to the same place, reported as `OPEN` with a `verb:id` the page understands.
 */
abstract class WorkScene(name: String) : WorldScene() {
    override val key: String = "work_$name"
    override val companionScale = .85f
    override val shadowSize = 8f

    /** [near] brings the camera in: the window at the top of a page is small, so its subject fills it. */
    protected fun pose(dist: Float, pitch: Float, ty: Float, tz: Float, near: Float = .72f) =
        Pose(tx = 0f, ty = ty, tz = tz, dist = dist * near, pitch = pitch)

    /** A window taller than it is wide stands further off, so nothing falls off its sides. */
    override fun poseFor(aspect: Float): Pose =
        if (aspect >= 1.2f) pose else Pose(pose.tx, pose.ty, pose.tz, pose.dist * (1.2f / maxOf(aspect, .6f)), pose.pitch, pose.yaw, pose.fov)

    /** A tap that asks the page to go somewhere. */
    protected fun open(x: Float, y: Float, z: Float, target: String, radius: Float = 46f) =
        Hit(v(x, y, z), WorldTap(WorldTap.Kind.OPEN, target), radius, id = target)

    protected fun Stage.tag(
        x: Float, y: Float, z: Float, w: Float, text: String, size: Float = 96f, h: Float = .28f, bg: Int = 0xfff6df
    ) = board(null, x, y, z, w, h, listOf(Line(text, size)), bg = bg, em = .3f)

    /** Trees behind, flowers in front: the same edge to every page's world. */
    protected fun Stage.around(z: Float = -4f, flowers: Boolean = true) {
        tree(Tree.OAK, -4.2f, z, 1.05f); tree(Tree.BLOSSOM, 4.2f, z - .4f, 1f)
        tree(Tree.VIOLET, -5.4f, z - 4f, 1.1f); tree(Tree.ACACIA, 5.6f, z - 3.5f, 1.15f); tree(Tree.FRUIT, 1.4f, z - 5f, .95f)
        if (flowers) {
            border(-3.1f, 2.6f, .9f, 1.1f, 26, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.LAVENDER, Bloom.BLUE))
            border(3.1f, 2.6f, .9f, 1.1f, 26, listOf(Bloom.GOLD, Bloom.DAISY, Bloom.TULIP, Bloom.LAVENDER))
        }
    }

    /** Something that needs the person, turning over a house or a parcel. */
    protected fun Stage.gem(x: Float, y: Float, z: Float, colour: Int = 0xe5484d) {
        val b = y + if (reduced) 0f else abs(sin(t * 3f + x)) * .12f
        D(PYRAMID, M(null, x, b + .16f, z, PI, tm, 0f, .12f, .22f, .12f), colour, em = .6f)
        D(PYRAMID, M(null, x, b + .16f, z, 0f, tm, 0f, .12f, .11f, .12f), colour, em = .6f)
    }

    protected fun Stage.lamp(x: Float, z: Float, h: Float = 1.4f) {
        rod(null, v(x, 0f, z), v(x, h, z), .045f, 0x3a3550)
        ball(null, x, h + .12f, z, .15f, .17f, .15f, 0xffe6a3, em = .4f + env.night * .6f)
        D(Shapes.cylinder, M(null, x, h + .26f, z, sx = .17f, sy = .05f, sz = .17f), 0x3a3550)
    }

    protected fun Stage.table(x: Float, y: Float, z: Float, sx: Float, sz: Float, colour: Int = 0xa9794c) {
        for (a in floatArrayOf(-1f, 1f)) for (b in floatArrayOf(-1f, 1f))
            D(Shapes.cylinder, M(null, x + a * (sx - .12f), 0f, z + b * (sz - .1f), sx = .07f, sy = y, sz = .07f), 0x6e4a33)
        D(Shapes.box, M(null, x, y + .05f, z, sx = sx, sy = .055f, sz = sz), colour, gloss = .25f)
    }

    /** What the page is asked when [thing] is put down on [zone]: `drop:zone:thing`. The page does it, or refuses. */
    override fun dropped(zone: String, thing: String): WorldTap? = WorldTap(WorldTap.Kind.OPEN, "drop:$zone:$thing")

    /** A parcel that can be picked up; tapping it opens the task. */
    protected fun carried(p: ParcelItem, x: Float, z: Float, size: Float, turn: Float, block: Boolean = false) =
        Thing(p.id, v(x, .2f, z), WorldTap(WorldTap.Kind.OPEN, "task:${p.id}")) { at, held ->
            val spin = if (held && !reduced) t * 1.4f else turn
            if (block) {
                val m = M(null, at.x, at.y - .04f, at.z, 0f, spin, 0f)
                D(Shapes.box, M(m, sx = .24f, sy = .15f, sz = .2f), p.colour, rim = .35f, em = if (held) .25f else 0f)
                D(Shapes.box, M(m, 0f, .02f, .202f, sx = .07f, sy = .05f, sz = .004f), 0xffeeb0, em = .5f)
            } else parcel(at.x, at.y - .2f, at.z, p.colour, size, spin)
            if (p.late && !held) gem(at.x, at.y + .36f, at.z)
        }

    /** True just after something was put down here by hand, so it isn't sent across a second time. */
    protected fun Stage.byHand(): Boolean = (since("drop") ?: 9f) < 3f

    /** A written page lying flat. */
    protected fun Stage.paper(x: Float, y: Float, z: Float, ry: Float, colour: Int = 0xfbf6ec, s: Float = 1f) {
        D(Shapes.box, M(null, x, y, z, 0f, ry, 0f, .2f * s, .008f, .27f * s), colour, em = .2f)
        for (i in 0 until 3) D(Shapes.box, M(null, x, y + .012f, z - .12f * s + i * .1f * s, 0f, ry, 0f, .13f * s, .002f, .012f), 0x9a94b8, em = .2f, noCast = true)
    }

    protected fun Stage.parcel(x: Float, y: Float, z: Float, colour: Int, s: Float = 1f, ry: Float = 0f) {
        D(Shapes.box, M(null, x, y + .17f * s, z, 0f, ry, 0f, .22f * s, .17f * s, .2f * s), colour, rim = .35f)
        D(Shapes.box, M(null, x, y + .17f * s, z, 0f, ry, 0f, .04f * s, .176f * s, .206f * s), 0xfbf6ec)
        D(Shapes.box, M(null, x, y + .17f * s, z, 0f, ry, 0f, .226f * s, .176f * s, .04f * s), 0xfbf6ec)
        ball(null, x, y + .37f * s, z, .06f * s, .04f * s, .06f * s, 0xfbf6ec)
    }

    protected fun Stage.envelope(x: Float, y: Float, z: Float, ry: Float, tilt: Float = 0f, s: Float = 1f) {
        val m: Mat = M(null, x, y, z, tilt, ry, 0f, s)
        D(Shapes.box, M(m, sx = .3f, sy = .2f, sz = .015f), 0xfbf6ec, em = .25f)
        rod(m, v(-.3f, .2f, .02f), v(0f, 0f, .02f), .012f, 0xc9a45a)
        rod(m, v(.3f, .2f, .02f), v(0f, 0f, .02f), .012f, 0xc9a45a)
        ball(m, 0f, 0f, .03f, .05f, .05f, .02f, 0xd9453b, em = .3f)
    }

    /** A project's house: [scale] 1 is a street house. Returns the height of its top. */
    protected fun Stage.house(x: Float, z: Float, p: HouseItem, scale: Float = 1f, scaffold: Boolean = false, lanterns: Boolean = true): Float {
        val m = M(null, x, 0f, z, sx = scale)
        val h = .36f
        // Six floors at most; a longer project's floors stand for more than one thing each.
        // A locked project is always the same two shut floors: the house says nothing about the work.
        val total = if (p.locked) 2 else minOf(p.total, FLOORS)
        val done = when {
            p.locked -> 2
            p.total <= FLOORS -> minOf(p.done, total)
            else -> (p.done * FLOORS + p.total / 2) / p.total
        }
        D(Shapes.box, M(m, 0f, .05f, 0f, sx = .84f, sy = .06f, sz = .72f), 0xa89c8e, rim = .1f)
        val grow = spring("house-${p.id}", done.toFloat(), done.toFloat(), 70f, 7f)
        for (f in 0 until kotlin.math.ceil(grow - .02f).toInt().coerceIn(0, FLOORS)) {
            val k = clamp(grow - f, .15f, 1f)
            val y = .11f + f * h + h * k / 2
            val w = .58f - f * .022f
            D(Shapes.box, M(m, 0f, y, 0f, sx = w, sy = h * k / 2 * .94f, sz = w * .74f), if (f % 2 != 0) tint(p.colour, 1.14f) else rgb(p.colour), rim = .25f)
            D(Shapes.box, M(m, 0f, y + h * k / 2, 0f, sx = w + .045f, sy = .02f, sz = w * .74f + .045f), 0xfbf1d8)
            for (wx in floatArrayOf(-.27f, 0f, .27f)) if (f != 0 || wx != 0f)
                D(Shapes.box, M(m, wx, y, w * .74f + .01f, sx = .075f, sy = .1f * k, sz = .008f), 0xfff3b0, em = if (p.locked) 0f else .3f + env.night * .7f, gloss = 1f)
        }
        val top = .11f + maxOf(done, 1) * h
        D(Shapes.box, M(m, 0f, .29f, .45f, sx = .11f, sy = .18f, sz = .008f), 0x6d4526)
        ball(m, .06f, .29f, .465f, .018f, .018f, .012f, 0xffd15c, em = .6f)
        if (scaffold && done < total) {
            val roof = .11f + total * h
            for (a in floatArrayOf(-.56f, .56f)) for (b in floatArrayOf(-.4f, .4f)) rod(m, v(a, top, b), v(a, roof, b), .018f, 0xc9a45a)
            for (f in done + 1..total) {
                val y = .11f + f * h
                for (b in floatArrayOf(-.4f, .4f)) rod(m, v(-.56f, y, b), v(.56f, y, b), .014f, 0xc9a45a)
                for (a in floatArrayOf(-.56f, .56f)) rod(m, v(a, y, -.4f), v(a, y, .4f), .014f, 0xc9a45a)
            }
        } else {
            D(PYRAMID, M(m, 0f, top, 0f, 0f, PI / 4, 0f, .74f, .46f, .58f), 0x8b4a3a, rim = .3f)
            rod(m, v(0f, top + .3f, 0f), v(0f, top + .95f, 0f), .018f, 0x70492c)
            val flag = if (p.locked) 0x9a94b8 else when (p.health) { Health.LATE -> 0xe5484d; Health.RISK -> 0xf2a33a; Health.GOOD -> 0x3f9a52 }
            D(Shapes.box, M(m, .21f, top + .82f, 0f, 0f, if (reduced) 0f else sin(t * 3f + x) * .25f, 0f, .2f, .12f, .008f), flag, em = .4f)
        }
        if (p.locked) {
            ball(m, 0f, top + .62f, .2f, .14f, .14f, .08f, 0xf2bc55, em = .5f)
            D(Shapes.ring, M(m, 0f, top + .72f, .2f, sx = .1f, sy = .12f, sz = .2f), 0xf2bc55, em = .5f)
        }
        val lit = minOf(p.news, 4)
        if (lit > 0 && lanterns && !p.locked) {
            val lz = .7f
            rod(m, v(-.66f, .95f, lz), v(.66f, .95f, lz), .012f, 0x70492c)
            for (e in floatArrayOf(-.66f, .66f)) rod(m, v(e, 0f, lz), v(e, 1f, lz), .018f, 0x70492c)
            for (k in 0 until lit) {
                val lx = -(lit - 1) * .14f + k * .28f
                val ly = .8f + if (reduced) 0f else sin(t * 2f + k + x) * .02f
                D(Shapes.box, M(m, lx, ly, lz, sx = .1f, sy = .13f, sz = .1f), 0xffd15c, em = 1f)
                D(Shapes.box, M(m, lx, ly + .15f, lz, sx = .125f, sy = .022f, sz = .125f), 0x7a4a20)
            }
        }
        return top * scale
    }

    /** Two arrows pointing different ways: the notes give two answers. */
    protected fun Stage.signpost(x: Float, z: Float, clash: ClashSign) {
        rod(null, v(x, 0f, z), v(x, 1.55f, z), .055f, 0x70492c)
        val arrows = listOf(Triple(-1f, clash.first, 1.4f), Triple(1f, clash.second, 1.05f))
        arrows.forEachIndexed { i, (side, words, y) ->
            if (clash.picked != null && clash.picked != i) return@forEachIndexed
            val colour = if (clash.picked != null) 0x3f9a52 else 0xf2a51f
            board(null, x + side * .42f, y, z + .02f, .8f, .28f, listOf(Line(words, 112f)), bg = if (clash.picked != null) 0xd9f2dd else 0xffe3a3, edge = colour, em = .5f)
            D(PYRAMID, M(null, x + side * .84f, y, z, 0f, 0f, -side * PI / 2, .15f, .16f, .04f), colour, em = .6f)
        }
    }

    protected fun Stage.fly(kind: String, from: V3, to: V3, colour: Int, time: Float = .9f, lift: Float = 1.4f) {
        if (!reduced) flights.add(Flight(kind, from, to, t, time, lift, colour))
    }

    override fun update(s: Stage, dt: Float) {
        val i = s.flights.iterator()
        val landed = ArrayList<Flight>()
        while (i.hasNext()) {
            val f = i.next()
            if (s.t >= f.since + f.time) { landed.add(f); i.remove() }
        }
        for (f in landed) s.burst(f.to, 0xffd45e)
    }

    /** Call last from [draw]: whatever is on its way across. */
    protected fun Stage.drawFlights() {
        for (f in flights) {
            val k = clamp((t - f.since) / f.time, 0f, 1f)
            val e = k * k * (3 - 2 * k)
            val x = f.from.x + (f.to.x - f.from.x) * e
            val y = f.from.y + (f.to.y - f.from.y) * e + sin(e * PI) * f.lift
            val z = f.from.z + (f.to.z - f.from.z) * e
            when (f.kind) {
                "paper" -> paper(x, y, z, e * TAU, f.colour, 1.1f)
                else -> parcel(x, y - .17f, z, f.colour, .9f, e * TAU)
            }
        }
    }

    internal companion object { const val FLOORS = 6 }
}
