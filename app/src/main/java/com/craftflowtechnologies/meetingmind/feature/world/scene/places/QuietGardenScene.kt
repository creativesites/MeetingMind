package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.Env
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.lerp
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.scene.Flame
import com.craftflowtechnologies.meetingmind.feature.world.scene.GardenData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Grab
import com.craftflowtechnologies.meetingmind.feature.world.scene.Grade
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Look
import com.craftflowtechnologies.meetingmind.feature.world.scene.Mark
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlantItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WildFlower
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import com.craftflowtechnologies.meetingmind.feature.world.scene.wildToText
import kotlin.math.abs
import kotlin.math.hypot

/** Where a person can stand in the garden, and how the camera sees it from there. */
enum class GardenStop(val label: String, val pose: Pose, internal val x: Float, internal val z: Float) {
    GATE("Gate", Pose(0f, .7f, -.7f, 12.6f, .46f, 0f, .9f), 0f, 2.6f),
    BEDS("Beds", Pose(-1.45f, .35f, .55f, 6.6f, .7f, .2f, .86f), -.55f, .7f),
    WATER("Water", Pose(1.55f, .2f, 1.1f, 6.4f, .72f, -.16f, .86f), .45f, 1.1f),
    BENCH("Bench", Pose(1.6f, .55f, -1.25f, 6.0f, .36f, -.34f, .86f), 1.1f, -.7f)
}

/**
 * The garden, quietly: stone underfoot, three timber beds, still water, a bench, a lantern and a
 * small table. A person walks it by tapping the ground or a label; Zuri is a small warm light that
 * goes with them. Everything the storybook garden could do can still be done here.
 */
class QuietGardenScene(
    private val data: GardenData,
    private val answeredToday: Boolean = false,
    private val openAt: GardenStop = GardenStop.GATE
) : PlaceScene(PlaceId.GARDEN) {
    override val hasCompanion = false
    override val pose = openAt.pose

    private var narrow = 1f
    override fun poseFor(aspect: Float): Pose {
        narrow = clamp(.52f / aspect, 1f, 1.25f)
        return framed(openAt.pose)
    }
    private fun framed(p: Pose) = p.copy(dist = p.dist * narrow)
    override val fog = 15f to 44f
    override val tilt = .4f
    override val turn = .5f
    override val light = QUIET
    override val description = "Your garden: " + when (data.plants.size) {
        0 -> "nothing planted yet"
        1 -> "one practice growing"
        else -> "${data.plants.size} practices growing"
    }

    override val ground = Ground(
        height = rolling(.45f, 10f),
        colour = earth(0x6f7d55, 0x8b9168),
        grass = intArrayOf(0x66744c, 0xaaab80),
        hills = intArrayOf(0x6f8470, 0x7f9089, 0x97a2a4),
        avoid = { x, z -> abs(x) < 3.05f && z > -3.2f && z < 5.6f }
    )

    private val shown = data.plants.take(MAX_PLANTS)

    /** Where the [i]th plant stands: two to a bed, the nearest bed first. */
    private fun spot(i: Int): V3 = v(BED_X + if (i % 2 == 0) .36f else -.36f, SOIL, BEDS_Z[i / 2])

    /* ---------- walking ---------- */

    /** Where the person is heading: a stop, or a free spot on the ground. */
    private class Walk(var stop: GardenStop?, var x: Float, var z: Float) {
        /** Zuri's light, which drifts after them. */
        var lx = x
        var lz = z
    }

    /* ---------- the swing and the paper lantern ---------- */

    private class Swung { var angle = 0f; var speed = 0f }
    private class Flight(val since: Float)

    private fun swing(s: Stage) = s.toy("swing") { Swung() }
    private fun paper(s: Stage) = s.toy("paper") { Swung() }
    private fun seat(a: Float) = v(SWING_X, SWING_TOP - cos(a) * ROPE, SWING_Z + sin(a) * ROPE)
    private fun paperAt(a: Float) = v(PAPER_X + sin(a) * .3f, PAPER_TOP - cos(a) * .3f, PAPER_Z)

    /** A swipe sets a hanging thing going. */
    private inner class Push(private val thing: Swung, private var lastX: Float, private val strength: Float) : Grab {
        override fun move(s: Stage, x: Float, y: Float) {
            thing.speed = clamp(thing.speed + (x - lastX) / s.density * strength, -3.5f, 3.5f)
            lastX = x
        }
    }

    private fun swingOn(s: Stage, it: Swung, stiffness: Float, drag: Float, dt: Float) {
        it.speed += (-it.angle * stiffness - it.speed * drag) * dt
        it.angle = clamp(it.angle + it.speed * dt, -1f, 1f)
    }

    private fun moving(it: Swung?) = it != null && (abs(it.speed) > .02f || abs(it.angle) > .02f)

    private fun walk(s: Stage) = s.toy("walk") { Walk(openAt, openAt.x, openAt.z) }

    private fun goal(w: Walk): Pose = framed(
        w.stop?.pose ?: Pose(w.x * .9f, .5f, w.z - .9f, 7.6f, .52f, clamp(-w.x * .06f, -.2f, .2f), .9f)
    )

    private fun go(s: Stage, stop: GardenStop) {
        val w = walk(s)
        w.stop = stop; w.x = stop.x; w.z = stop.z
        s.camera.aim(framed(stop.pose))
    }

    override fun walkTo(s: Stage, x: Float, z: Float): Boolean {
        if (abs(x) > 3.4f || z < -3.3f || z > 5.4f) return true
        val near = when {
            abs(x - BED_X) < .95f && z > -1.45f && z < 2.55f -> GardenStop.BEDS
            abs(x - WATER_X) < 1.05f && abs(z - WATER_Z) < 1.65f -> GardenStop.WATER
            abs(x - 1.95f) < 1.1f && z < -1.35f -> GardenStop.BENCH
            else -> null
        }
        val w = walk(s)
        if (near != null) go(s, near) else {
            w.stop = null; w.x = x; w.z = z
            s.camera.aim(goal(w))
        }
        s.ripple(x, z)
        s.report(WorldTap(WorldTap.Kind.SPOT, near?.name ?: WANDERING))
        return true
    }

    override fun shown(s: Stage, previous: WorldScene?) {
        val w = walk(s)
        // A change of data must not move the person.
        s.camera.aim(goal(w))
        if (previous == null) { w.lx = w.x; w.lz = w.z }
    }

    override fun busy(s: Stage): Boolean {
        val w = s.findToy<Walk>("walk") ?: return false
        val goal = goal(w)
        return hypot(w.x - w.lx, w.z - w.lz) > .03f || abs(s.camera.tx.x - goal.tx) > .02f || abs(s.camera.dist.x - goal.dist) > .03f ||
            s.findToy<Fed>("fed")?.let { s.t - it.since < 5f } == true ||
            moving(s.findToy<Swung>("swing")) || moving(s.findToy<Swung>("paper")) ||
            s.findToy<Flight>("birds")?.let { s.t - it.since < 1.4f } == true
    }

    override fun update(s: Stage, dt: Float) {
        val w = walk(s)
        // The camera is re-aimed every step, since a resize would otherwise send it back to where the scene opened.
        val goal = goal(w)
        val c = s.camera
        c.tx.t = goal.tx; c.ty.t = goal.ty; c.tz.t = goal.tz; c.dist.t = goal.dist; c.pitch.t = goal.pitch; c.fov.t = goal.fov
        val k = if (s.reduced) 1f else 1f - kotlin.math.exp(-dt * 2.2f)
        w.lx = lerp(w.lx, w.x, k); w.lz = lerp(w.lz, w.z, k)
        swingOn(s, swing(s), 6.2f, .22f, dt)
        swingOn(s, paper(s), 14f, .9f, dt)
        // Rings where the rain meets the water.
        if (s.wet > .3f && !s.reduced && s.rnd() < dt * 9f) s.ripple(WATER_X + s.rnd(-.65f, .65f), WATER_Z + s.rnd(-1.2f, 1.2f))
    }

    /* ---------- water, feeding, tea ---------- */

    private class Fed(val x: Float, val z: Float, val since: Float)
    private class Pot(val since: Float)

    private fun wild(s: Stage) = s.toy("wild") { data.wild.toMutableList() }
    private fun pouring(s: Stage) = s.findToy<Boolean>("pouring") == true

    private fun inWater(x: Float, z: Float) = abs(x - WATER_X) < .76f && abs(z - WATER_Z) < 1.33f

    /** Something small comes up where the water lands, unless the spot is stone, water or taken. */
    private fun water(s: Stage, atX: Float, atZ: Float) {
        val x = clamp(atX, -2.9f, 2.9f); val z = clamp(atZ, -2.9f, 4.9f)
        if (inWater(x, z)) { s.ripple(x, z); return }
        if (abs(x - BED_X) < .9f && z > -1.4f && z < 2.5f) { shown.forEach { s.kick("plant-${it.id}", .9f) }; return }
        if (abs(x) < .55f || hypot(x - TABLE_X, z - TABLE_Z) < .6f) return
        val flowers = wild(s)
        if (flowers.any { hypot(it.x - x, it.z - z) < .34f }) return
        if (flowers.size >= MAX_WILD) flowers.removeAt(0)
        flowers.add(WildFlower(x, z, Math.floorMod((x * 37 + z * 91).toInt(), 6)))
        s.puff(v(x, .12f, z), 5, .4f, .8f, -2f, .5f, 0xcfd8c8, .07f, 1)
    }

    private inner class Pour : Grab {
        override fun move(s: Stage, x: Float, y: Float) {
            val p = s.onPlane(x, y) ?: return
            s.setToy("canAt", p)
            repeat(2) { s.emit(v(p.x - .34f + s.rnd(-.04f, .04f), 1.02f, p.z), v(s.rnd(-.2f, .05f), -.3f, s.rnd(-.08f, .08f)), -7f, .48f, 0xcfe0e6, .055f, 1) }
            water(s, p.x - .4f, p.z)
        }

        override fun up(s: Stage) {
            s.setToy("canAt", null)
            s.report(WorldTap(WorldTap.Kind.WILD, wildToText(wild(s))))
        }
    }

    override fun grab(s: Stage, x: Float, y: Float): Grab? = when {
        pouring(s) -> Pour().also { it.move(s, x, y) }
        s.near(seat(swing(s).angle), x, y, 40f) -> Push(swing(s), x, .03f)
        s.near(paperAt(paper(s).angle), x, y, 40f) -> Push(paper(s), x, .06f)
        else -> null
    }

    private fun touchToys(s: Stage, x: Float, y: Float): Boolean {
        val hung = when {
            s.near(seat(swing(s).angle), x, y, 40f) -> swing(s) to 1.5f
            s.near(paperAt(paper(s).angle), x, y, 40f) -> paper(s) to 2.2f
            else -> null
        }
        if (hung != null) {
            if (!s.reduced) hung.first.speed += hung.second
            return true
        }
        if (BIRDS.any { s.near(it, x, y, 30f) }) {
            s.setToy("birds", Flight(s.t))
            return true
        }
        return false
    }

    private fun feed(s: Stage, x: Float, z: Float) {
        s.setToy("fed", Fed(x, z, s.t))
        repeat(7) { s.emit(v(x + s.rnd(-.12f, .12f), .8f + s.rnd(0f, .25f), z + s.rnd(-.12f, .12f)), v(0f, -.4f, 0f), -5f, .55f, 0xbfa57a, .045f, 1) }
        s.ripple(x, z)
    }

    override fun tapped(s: Stage, x: Float, y: Float): Boolean {
        if (pouring(s)) {
            s.onPlane(x, y)?.let { water(s, it.x, it.z); s.report(WorldTap(WorldTap.Kind.WILD, wildToText(wild(s)))) }
            return true
        }
        if (touchToys(s, x, y)) return true
        val at = s.onPlane(x, y, WATER_TOP) ?: return false
        if (!inWater(at.x, at.z)) return false
        // The first tap walks over; once there, a tap on the water feeds the fish.
        if (walk(s).stop != GardenStop.WATER) return false
        feed(s, at.x, at.z)
        return true
    }

    override fun act(s: Stage, action: String) {
        when {
            action.startsWith("walk:") -> GardenStop.entries.firstOrNull { it.name == action.removePrefix("walk:") }?.let {
                go(s, it)
                s.report(WorldTap(WorldTap.Kind.SPOT, it.name))
            }
            action == "feed" -> feed(s, WATER_X - .1f, WATER_Z + .2f)
            action == "pour" -> { s.setToy("pouring", true); go(s, GardenStop.GATE) }
            action == "plant-one" -> {
                val n = wild(s).size
                water(s, (if (n % 2 == 0) -1f else 1f) * (.75f + (n / 2 % 4) * .42f), 3.1f + (n / 8 % 4) * .45f)
                s.report(WorldTap(WorldTap.Kind.WILD, wildToText(wild(s))))
            }
            action == "pour-done" -> {
                s.setToy("pouring", null); s.setToy("canAt", null)
                s.report(WorldTap(WorldTap.Kind.WILD, wildToText(wild(s))))
            }
            action == "tea-pour" -> s.setToy("pot", Pot(s.t))
            action == "water" -> {
                go(s, GardenStop.BEDS)
                shown.forEachIndexed { i, p ->
                    s.kick("plant-${p.id}", 2.2f)
                    s.burst(spot(i) + v(0f, .55f, 0f), 0xcfe0e6)
                }
            }
        }
    }

    /* ---------- taps and names ---------- */

    private fun lanternTop() = v(LANTERN_X, .8f, LANTERN_Z)

    override fun hits(s: Stage): List<Hit> {
        val plants = shown.mapIndexed { i, p -> Hit(spot(i) + v(0f, .25f, 0f), WorldTap(WorldTap.Kind.PLANT, p.id), 26f) }
        return plants + listOfNotNull(
            if (shown.isEmpty()) Hit(v(BED_X, SOIL, BEDS_Z[0]), WorldTap(WorldTap.Kind.NEW_PLANT), 54f) else null,
            Hit(lanternTop(), WorldTap(WorldTap.Kind.QUESTION), 34f),
            Hit(v(TABLE_X, .38f, TABLE_Z), WorldTap(WorldTap.Kind.TEA), 34f),
            if (data.paperWaiting) Hit(v(TABLE_X + .3f, .42f, TABLE_Z + .08f), WorldTap(WorldTap.Kind.PAPER), 26f) else null
        )
    }

    override fun marks(s: Stage): List<Mark> {
        if (pouring(s)) return emptyList()
        val stop = walk(s).stop
        val places = listOfNotNull(
            Mark("go:BEDS", "Beds", v(BED_X, .55f, BEDS_Z[1])),
            Mark("go:WATER", "Water", v(WATER_X, .25f, WATER_Z + .4f)),
            Mark("go:BENCH", "Bench", v(2.35f, .85f, -2.05f)),
            Mark("lantern", "Question", v(LANTERN_X, 1f, LANTERN_Z)),
            Mark("tea", if (data.paperWaiting) "This week’s paper" else "Tea", v(TABLE_X, .55f, TABLE_Z))
        )
        return when (stop) {
            GardenStop.GATE, null -> places
            // Up close, the beds name what grows in them.
            GardenStop.BEDS ->
                if (shown.isEmpty()) listOf(Mark("new", "Plant something", v(BED_X, SOIL + .1f, BEDS_Z[0])))
                else shown.mapIndexed { i, p -> Mark("plant:${p.id}", p.title.shortened(), spot(i) + v(0f, .42f, 0f)) }
            GardenStop.WATER -> emptyList()
            GardenStop.BENCH -> listOf(Mark("lantern", "Today’s question", v(LANTERN_X, 1f, LANTERN_Z)))
        }
    }

    private fun String.shortened() = if (length <= 20) this else take(19).trimEnd() + "…"

    override fun flame(s: Stage) =
        Flame(lanternTop(), 0xffc680, if (answeredToday) .14f else .04f, if (answeredToday) .7f else .5f, light = if (answeredToday) .4f else .22f)

    /* ---------- small life ---------- */

    /** Small warm bulbs strung across the far gateway; they wake as it gets dark. */
    private fun Stage.stringLights() {
        val a = v(-1.2f, 1.5f, -3.62f); val b = v(1.2f, 1.5f, -3.62f)
        var from = a
        for (i in 1..9) {
            val k = i / 9f
            val p = v(lerp(a.x, b.x, k), a.y - sin(k * PI) * .24f, a.z)
            rod(null, from, p, .004f, 0x2f2a26)
            if (i < 9) {
                D(Shapes.dot, M(null, p.x, p.y - .035f, p.z, sx = .022f, sy = .03f, sz = .022f), 0xf0cf94, em = .35f + .65f * env.night)
                if (env.night > .1f) glow(v(p.x, p.y - .035f, p.z), 0xffc47a, .22f, .3f * env.night, 0)
            }
            from = p
        }
    }

    private fun Stage.hangingThings() {
        // the rope swing
        val a = swing(this).angle + if (reduced) 0f else sin(t * 1.1f) * .05f
        val at = seat(a)
        for (d in floatArrayOf(-.2f, .2f)) rod(null, v(SWING_X + d, SWING_TOP, SWING_Z), v(at.x + d, at.y, at.z), .008f, 0x8f8168)
        D(Shapes.box, M(null, at.x, at.y, at.z, a, 0f, 0f, .27f, .025f, .1f), 0x86705a)
        // the paper lantern
        val p = paper(this).angle + if (reduced) 0f else sin(t * .9f) * .04f
        val l = paperAt(p)
        rod(null, v(PAPER_X, PAPER_TOP, PAPER_Z), v(l.x, l.y + .11f, l.z), .004f, 0x2f2a26)
        ball(null, l.x, l.y, l.z, .1f, .125f, .1f, 0xe9d9b4, em = .3f + .65f * env.night)
        for (end in floatArrayOf(-.12f, .12f)) D(Shapes.disc, M(null, l.x, l.y + end, l.z, sx = .05f), 0x3b3631)
        if (env.night > .1f) glow(l, 0xffc47a, .8f, .35f * env.night, 0)
        if (abs(paper(this).speed) > 1f && rnd() < .3f) emit(l, v(rnd(-.3f, .3f), .35f, rnd(-.2f, .2f)), -.4f, 1f, 0xffd9a0, .045f, 2)
    }

    /** Bees at the newest flowers the person grew (or the first bed), moths by day, two birds on the wall. */
    private fun Stage.creatures() {
        if (wet < .3f) {
            val grown = wild(this).takeLast(3)
            if (grown.isEmpty()) bee(BED_X, .85f, BEDS_Z[0], 0) else grown.forEachIndexed { i, f -> bee(f.x, .42f, f.z, i) }
            if (env.night < .6f) { moth(-1.9f, 1.1f, -.2f, 0); moth(2.4f, .9f, 2.4f, 1) }
        }
        val up = findToy<Flight>("birds")?.let { clamp((t - it.since) / 1.4f, 0f, 1f) } ?: 0f
        val lift = sin(up * PI)
        BIRDS.forEachIndexed { i, b ->
            val y = b.y + lift * (.7f + i * .2f)
            val m = M(null, b.x + lift * (i - .5f) * .7f, y, b.z, 0f, i * 2.4f + if (reduced) 0f else sin(t * .4f + i * 3) * .5f, 0f)
            ball(m, 0f, 0f, 0f, .07f, .065f, .1f, 0x4a4f55)
            ball(m, 0f, .065f, .075f, .045f, .045f, .045f, 0x3a3f45)
            D(Shapes.cone, M(m, 0f, .065f, .125f, PI / 2, 0f, 0f, .012f, .04f, .012f), 0xb59a6a)
            D(Shapes.box, M(m, 0f, .01f, -.12f, .25f, 0f, 0f, .025f, .008f, .06f), 0x3a3f45)
            val flap = if (lift > .05f) sin(t * 26f) * .8f else 0f
            for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(m, side * (.07f + lift * .05f), .01f, -.01f, 0f, 0f, side * flap, .012f + lift * .07f, .008f, .06f), 0x5a6068)
        }
    }

    private fun Stage.bee(cx: Float, cy: Float, cz: Float, i: Int) {
        val at = (if (reduced) 0f else t * (1f + i * .2f)) + i * 2.4f
        val m = M(null, cx + sin(at) * .24f, cy + sin(at * 2.7f) * .07f, cz + cos(at * .9f) * .2f, 0f, at + PI / 2, 0f)
        ball(m, 0f, 0f, 0f, .022f, .02f, .034f, 0xc59a45)
        D(Shapes.ring, M(m, 0f, 0f, 0f, sx = .023f, sy = .021f, sz = .3f), 0x2a241f, noCast = true)
        for (side in floatArrayOf(-1f, 1f)) ball(m, side * .026f, .022f + if (reduced) 0f else sin(t * 55f) * .004f, 0f, .028f, .005f, .016f, 0xe8e6dc, em = .4f)
    }

    private fun Stage.moth(cx: Float, cy: Float, cz: Float, i: Int) {
        val at = (if (reduced) 0f else t * (.45f + i * .1f)) + i * 3f
        val m = M(null, cx + sin(at) * .6f, cy + sin(at * 2.2f) * .16f, cz + cos(at * .8f) * .45f, 0f, at, 0f)
        val flap = if (reduced) .5f else sin(t * 9f + i) * .9f
        for (side in floatArrayOf(-1f, 1f)) {
            val wing = M(m, 0f, 0f, 0f, 0f, 0f, side * flap)
            D(Shapes.disc, M(wing, side * .035f, 0f, 0f, sx = .038f, sz = .028f), 0xd9d6c8, em = .25f, noCast = true)
        }
    }

    /* ---------- the place ---------- */

    private fun Draw.slab(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, c: Int, ry: Float = 0f, gloss: Float = 0f) =
        D(Shapes.box, M(null, x, y, z, 0f, ry, 0f, w / 2, h / 2, d / 2), c, gloss = gloss, rim = .12f)

    /** A clump of grass or reeds, [n] blades fanning out, with seed heads when [heads]. */
    private fun Draw.tuft(x: Float, z: Float, h: Float, spread: Float, c: Int, n: Int = 46, y: Float = 0f, heads: Boolean = true) = swaying(.02f) {
        for (i in 0 until n) {
            val a = rnd(0f, TAU); val r = rnd(0f, spread)
            val foot = v(x + cos(a) * r * .4f, y, z + sin(a) * r * .4f)
            val top = v(x + cos(a) * r * 1.3f, y + h * rnd(.6f, 1.15f), z + sin(a) * r * 1.3f)
            rod(null, foot, top, .007f, c)
            if (heads && i % 6 == 0) D(Shapes.dot, M(null, top.x, top.y, top.z, sx = .016f, sy = .062f, sz = .016f), 0xc7b58c)
        }
    }

    private fun Draw.slimTree(x: Float, z: Float, h: Float, leaf: Int) {
        for (k in 0 until 3) {
            val top = v(x + (k - 1) * .42f, h - k * .12f, z + rnd(-.25f, .25f))
            rod(null, v(x + (k - 1) * .07f, 0f, z), top, .035f, 0x6d6259)
            canopy(top.x, top.y, top.z, .5f, intArrayOf(leaf, leaf, 0x7d8a66), 120, .68f, .06f)
        }
    }

    private fun Draw.cypress(x: Float, z: Float, h: Float) {
        for (i in 0 until 7) canopy(x, .25f + i * h / 8f, z, .34f * (1f - i / 9f), intArrayOf(0x3f5443, 0x4a5f4a), 40, 1.3f, .055f)
    }

    private fun Draw.stones(points: List<Pair<Float, Float>>) {
        for (i in 1 until points.size) {
            val (ax, az) = points[i - 1]; val (bx, bz) = points[i]
            val n = maxOf(1, (hypot(bx - ax, bz - az) / .56f).toInt())
            for (k in 0 until n) {
                val t = k.toFloat() / n
                slab(lerp(ax, bx, t) + rnd(-.035f, .035f), .03f, lerp(az, bz, t), .78f, .06f, .44f, 0xaaa89d, rnd(-.045f, .045f))
            }
        }
    }

    override fun build(s: Stage): Unit = with(s) {
        // the gravel court, edged in darker stone
        slab(0f, .002f, 1.2f, 6.1f, .012f, 8.8f, 0x7f7d70)
        slab(0f, .006f, 1.2f, 5.92f, .012f, 8.62f, 0x9d9b8c)
        stones(listOf(0f to 6f, 0f to 3f, -.12f to 1.2f, 0f to -1.6f, 0f to -4.4f))

        // three raised beds in dark timber
        for (z in BEDS_Z) {
            slab(BED_X, .17f, z, 1.55f, .34f, .92f, 0x4b3f35)
            for (k in 0 until 2) slab(BED_X, .1f + k * .14f, z + .462f, 1.56f, .012f, .012f, 0x2f2720)
            slab(BED_X, .355f, z, 1.64f, .035f, 1.0f, 0x76675a)
            slab(BED_X, .372f, z, 1.42f, .022f, .78f, 0x46392d)
        }

        // still water in a stone basin
        slab(WATER_X, .09f, WATER_Z, 1.75f, .18f, 2.9f, 0x8d8b81)
        for (side in floatArrayOf(-1f, 1f)) {
            slab(WATER_X + side * .84f, .2f, WATER_Z, .14f, .05f, 2.94f, 0x9b998e)
            slab(WATER_X, .2f, WATER_Z + side * 1.41f, 1.56f, .05f, .14f, 0x9b998e)
        }
        slab(WATER_X, WATER_TOP - .006f, WATER_Z, 1.54f, .012f, 2.68f, 0x2f403f, gloss = 1f)

        // raked gravel and three stones
        for (i in 1..7) D(Shapes.torus(1f, .012f, TAU, 44), M(null, 1.75f, .016f, 3.55f, PI / 2f, 0f, 0f, i * .15f, i * .15f, .25f), 0x87856f, noCast = true)
        for ((x, z, k) in listOf(Triple(1.75f, 3.55f, .22f), Triple(2.05f, 3.34f, .12f), Triple(1.56f, 3.8f, .09f)))
            D(Shapes.pebble, M(null, x, k * .6f, z, 0f, rnd(0f, TAU), 0f, k, k * .9f, k), 0x5d5f58)

        // the bench, facing the water, with a closed book on it
        for (x in floatArrayOf(1.2f, 2.7f)) { slab(x, .22f, -1.85f, .08f, .44f, .5f, 0x3b3631); slab(x, .66f, -2.08f, .06f, .5f, .06f, 0x3b3631) }
        for (i in 0 until 4) slab(1.95f, .46f, -2.03f + i * .125f, 1.75f, .045f, .1f, 0x86705a)
        for (y in floatArrayOf(.68f, .82f)) slab(1.95f, y, -2.09f, 1.75f, .09f, .04f, 0x86705a)
        slab(1.55f, .5f, -1.82f, .24f, .035f, .32f, 0x5d4a44, .28f)
        slab(1.55f, .522f, -1.82f, .22f, .012f, .3f, 0xd8d2c0, .28f)

        // the stone lantern's foot and cap; its light is drawn each frame
        slab(LANTERN_X, .08f, LANTERN_Z, .34f, .16f, .34f, 0x86847a); slab(LANTERN_X, .38f, LANTERN_Z, .11f, .5f, .11f, 0x86847a)
        slab(LANTERN_X, .64f, LANTERN_Z, .3f, .06f, .3f, 0x77756c); slab(LANTERN_X, .93f, LANTERN_Z, .46f, .08f, .46f, 0x77756c)
        slab(LANTERN_X, 1f, LANTERN_Z, .26f, .06f, .26f, 0x6b6961)
        for (dx in floatArrayOf(-.11f, .11f)) for (dz in floatArrayOf(-.11f, .11f)) slab(LANTERN_X + dx, .78f, LANTERN_Z + dz, .04f, .22f, .04f, 0x86847a)

        // the low table and two cushions
        slab(TABLE_X, .14f, TABLE_Z, .14f, .28f, .14f, 0x5f5d55)
        D(Shapes.disc, M(null, TABLE_X, .3f, TABLE_Z, sx = .44f), 0x8d8b81)
        D(Shapes.cylinder, M(null, TABLE_X, .255f, TABLE_Z, sx = .44f, sy = .045f, sz = .44f), 0x77756c)
        for ((x, z) in listOf(TABLE_X - .72f to TABLE_Z - .1f, TABLE_X + .08f to TABLE_Z + .66f))
            D(Shapes.cylinder, M(null, x, .01f, z, sx = .25f, sy = .07f, sz = .25f), 0x6b6356)

        // the swing's frame
        for (d in floatArrayOf(-.42f, .42f)) rod(null, v(SWING_X + d * 1.25f, 0f, SWING_Z), v(SWING_X + d, SWING_TOP, SWING_Z), .032f, 0x4b3f35)
        rod(null, v(SWING_X - .48f, SWING_TOP, SWING_Z), v(SWING_X + .48f, SWING_TOP, SWING_Z), .035f, 0x4b3f35)
        // posts for the small lights, and the one the paper lantern hangs from
        for (x in floatArrayOf(-1.2f, 1.2f)) rod(null, v(x, 0f, -3.62f), v(x, 1.52f, -3.62f), .03f, 0x3b3631)
        rod(null, v(PAPER_X - .28f, 0f, PAPER_Z), v(PAPER_X - .28f, PAPER_TOP + .06f, PAPER_Z), .024f, 0x3b3631)
        rod(null, v(PAPER_X - .28f, PAPER_TOP + .06f, PAPER_Z), v(PAPER_X, PAPER_TOP, PAPER_Z), .016f, 0x3b3631)

        // a low stone wall, open where the path goes through
        for ((i, x) in floatArrayOf(-6f, -5.1f, -4.2f, -3.3f, -2.4f, -1.5f, 1.5f, 2.4f, 3.3f, 4.2f, 5.1f, 6f).withIndex()) {
            slab(x, .22f, -3.7f, .86f, .44f, .22f, if (i % 2 == 0) 0x8b897f else 0x94928a, rnd(-.02f, .02f))
            slab(x, .46f, -3.7f, .9f, .05f, .27f, 0x9f9d93)
        }

        // planting
        slimTree(3.05f, -2.45f, 2.4f, 0x8b9274); slimTree(-3.15f, -1.9f, 2.1f, 0x6f8062)
        slimTree(-2.3f, -8f, 2.8f, 0x66765c); slimTree(2.6f, -7.4f, 2.5f, 0x7d8a6c)
        for ((x, z) in listOf(
            -3.3f to 3.3f, -2.9f to 4.3f, -3.25f to .2f, -2.9f to -3f, 3.3f to 1.9f, 3.25f to .6f, 3.4f to -.8f,
            1.2f to -3.1f, -1.2f to -3.2f, 3.2f to 4.9f, -3.3f to 1.6f, 3.4f to 3.4f, -.95f to -3.05f
        )) tuft(x, z, rnd(.45f, .75f), .3f, 0x87906a, 70)
        for ((x, z) in listOf(-4.3f to -1f, -4.6f to 1.4f, 4.4f to -1.4f, 4.7f to 1f, -5.2f to -4.6f, 5.1f to -4.8f, -2.2f to -5f, .4f to -10f))
            cypress(x, z, rnd(1.6f, 2.5f))
    }

    override fun draw(s: Stage): Unit = with(s) {
        lantern()
        shown.forEachIndexed { i, plant -> plant(plant, spot(i)) }
        wild(this).forEach { sprig(it) }
        teaThings()
        // lily pads, and three fish under them
        for ((dx, dz, r) in listOf(Triple(-.42f, -.7f, .14f), Triple(.35f, -.2f, .11f), Triple(.45f, .75f, .15f), Triple(-.2f, 1f, .09f)))
            D(Shapes.disc, M(null, WATER_X + dx + if (reduced) 0f else sin(t * .25f + dz) * .02f, WATER_TOP + .012f, WATER_Z + dz, sx = r), 0x5f7150, noCast = true)
        fish()
        stringLights()
        hangingThings()
        creatures()
        zuriLight()
        if (wet > .05f && !reduced) rainfall()
        findToy<V3>("canAt")?.let { p ->
            val can = M(null, p.x, .98f, p.z, 0f, 0f, -.75f)
            D(Shapes.cylinder, M(can, 0f, -.17f, 0f, sx = .15f, sy = .26f, sz = .15f), 0x6f7a78, gloss = .8f, rim = .4f)
            rod(can, v(.1f, -.04f, 0f), v(.38f, .18f, 0f), .028f, 0x6f7a78, gloss = .6f)
            D(Shapes.ring, M(can, -.11f, .02f, 0f, sx = .1f, sy = .13f, sz = .2f), 0x596260)
        }
    }

    private fun Stage.lantern() {
        val on = if (answeredToday) 1f else .45f + env.night * .35f
        D(Shapes.box, M(null, LANTERN_X, .78f, LANTERN_Z, sx = .09f, sy = .11f, sz = .09f), 0xf0cf94, em = on)
    }

    private fun Stage.plant(plant: PlantItem, at: V3) {
        val grown = spring("plant-${plant.id}", plant.grown, from = .1f)
        val k = .72f + clamp(grown, 0f, 1.5f) * .5f
        val kind = Math.floorMod(plant.id.hashCode(), 3)
        val sway = if (reduced) 0f else sin(t * .8f + at.x * 5 + at.z * 3) * .012f
        // Each shape is built once and then stamped, so six plants cost a handful of draws.
        stamp(shape(kind, plant.resting), M(null, at.x, at.y, at.z, 0f, at.z * 2f, sway, k, k, k))
        // Bloomed: it carries small pale flowers for good.
        if (plant.bloomed) stamp(blooms(), M(null, at.x, at.y, at.z, 0f, at.x, sway, k, k, k))
        if (plant.tendedToday) {
            val bob = if (reduced) 0f else sin(t * 1.6f + at.x * 7) * .025f
            val p = v(at.x, at.y + .5f * k + .16f + bob, at.z)
            glow(p, 0xffd9a0, .6f, .24f, 0)
            glow(p, 0xfff1d8, .95f, .06f, 1)
        }
    }

    /** One of three plants (grass, shrub, sage), green or gone to straw while it rests. */
    private fun Stage.shape(kind: Int, resting: Boolean) = proto("quiet-plant-$kind-$resting") {
        val seed = rnd.seed
        rnd.seed = 41L + kind
        fun tone(c: Int) = if (resting) 0xa39a78 else c
        when (kind) {
            0 -> tuft(0f, 0f, .52f, .24f, tone(0x93a06e), 64)
            1 -> for (i in 0 until 3) canopy((i - 1) * .14f, .14f + if (i == 1) .08f else 0f, rnd(-.08f, .08f), .2f, intArrayOf(tone(0x7b8c60), tone(0x93a373)), 60, .85f, .05f)
            else -> {
                canopy(0f, .09f, 0f, .2f, intArrayOf(tone(0x768868), tone(0x869678)), 50, .6f, .045f)
                tuft(0f, 0f, .42f, .2f, tone(0x74856a), 22, heads = false)
                for (i in 0 until 14) D(Shapes.dot, M(null, rnd(-.2f, .2f), rnd(.3f, .46f), rnd(-.16f, .16f), sx = .022f, sy = .04f, sz = .022f), tone(0xb3a3c6))
            }
        }
        rnd.seed = seed
    }

    private fun Stage.blooms() = proto("quiet-blooms") {
        val seed = rnd.seed
        rnd.seed = 97L
        for (i in 0 until 14) D(Shapes.dot, M(null, rnd(-.24f, .24f), rnd(.26f, .52f), rnd(-.2f, .2f), sx = .028f), 0xefeadb, em = .25f)
        rnd.seed = seed
    }

    /** What pouring water leaves behind: small quiet flowers. */
    private fun Stage.sprig(f: WildFlower) {
        val size = spring("wild-${f.x}-${f.z}", 1f, from = 0f)
        if (size <= .03f) return
        val colour = intArrayOf(0xefeadb, 0xd9d2c0, 0xb7a9c4, 0xefeadb, 0xc9bfa0, 0xa9b4be)[f.kind % 6]
        for (i in 0 until 3) {
            val a = f.x * 9f + i * 2.1f
            val top = v(f.x + cos(a) * .07f * size, (.13f + i * .035f) * size, f.z + sin(a) * .07f * size)
            rod(null, v(f.x, 0f, f.z), top, .006f, 0x66744c)
            D(Shapes.dot, M(null, top.x, top.y, top.z, sx = .032f * size), colour, em = .15f)
        }
    }

    private fun Stage.teaThings() {
        val b = M(null, TABLE_X, .3f, TABLE_Z)
        val pour = findToy<Pot>("pot")?.let { clamp(1f - abs(t - it.since - .7f) / .7f, 0f, 1f) } ?: 0f
        val pot = M(b, -.08f, .005f + pour * .16f, -.08f, 0f, -.5f, -pour * .7f, .7f, .7f, .7f)
        D(POT, pot, 0x35383a, gloss = .7f, rim = .45f)
        ball(pot, 0f, .29f, 0f, .035f, .035f, .035f, 0x8a6a45, gloss = .6f)
        rod(pot, v(-.2f, .12f, 0f), v(-.37f, .26f, 0f), .032f, 0x35383a, gloss = .6f)
        D(Shapes.ring, M(pot, .25f, .16f, 0f, sx = .09f, sy = .1f, sz = .24f), 0x35383a, gloss = .6f)
        for ((x, z) in listOf(.19f to -.04f, .02f to .2f)) {
            D(Shapes.cylinder, M(b, x, .005f, z, sx = .06f, sy = .075f, sz = .06f), 0xd8d2c0, gloss = .5f, rim = .3f)
            D(Shapes.disc, M(b, x, .082f, z, sx = .05f), 0x6b4a2f, noCast = true)
        }
        if (!reduced && rnd() < .06f) emit(v(TABLE_X - .22f, .55f, TABLE_Z - .06f), v(.01f, .2f, 0f), 0f, 1.1f, 0xe8e6dc, .08f, 0)
        if (data.paperWaiting) {
            val roll = M(b, .26f, .06f, .12f, 0f, .35f, PI / 2)
            D(Shapes.cylinder, M(roll, 0f, -.19f, 0f, sx = .055f, sy = .38f, sz = .055f), 0xf1ead8, rim = .3f)
            D(Shapes.ring, M(roll, 0f, 0f, 0f, PI / 2, 0f, 0f, .06f, .06f, .6f), 0x8a5a45)
            glow(v(TABLE_X + .3f, .45f, TABLE_Z + .1f), 0xffd9a0, .4f, .22f, 2)
        }
    }

    private fun Stage.fish() {
        val fed = findToy<Fed>("fed")
        val pull = fed?.let { clamp((t - it.since - .3f) / 1.1f, 0f, 1f) * clamp(5f - (t - it.since), 0f, 1f) } ?: 0f
        for (i in 0 until 3) {
            val phase = (if (reduced) 0f else t * (.32f + i * .08f)) + i * 2.1f
            var x = WATER_X + cos(phase) * (.5f - i * .09f)
            var z = WATER_Z + sin(phase) * (1.0f - i * .18f)
            var heading = kotlin.math.atan2(-sin(phase) * .5f, cos(phase))
            if (fed != null && pull > 0f) {
                val fx = fed.x + cos(i * 2.1f) * .18f; val fz = fed.z + sin(i * 2.1f) * .18f
                heading = lerp(heading, kotlin.math.atan2(fed.x - x, fed.z - z), pull)
                x = lerp(x, fx, pull); z = lerp(z, fz, pull)
            }
            val m = M(null, x, WATER_TOP + .01f, z, 0f, heading, 0f)
            val c = if (i == 1) 0xb98a5a else 0xa8a596
            ball(m, 0f, 0f, 0f, .045f, .006f, .13f, c, noCast = true)
            val wag = if (reduced) 0f else sin(t * 5f + i) * .25f
            ball(M(m, 0f, 0f, -.14f, 0f, wag, 0f), 0f, 0f, -.03f, .035f, .005f, .045f, c, noCast = true)
        }
    }

    /** Thin streaks falling through the whole garden. */
    private fun Stage.rainfall() {
        val n = (170 * wet).toInt()
        for (i in 0 until n) {
            val x = ((i * 0.618034f) % 1f) * 9f - 4.5f
            val z = ((i * 0.754877f) % 1f) * 10f - 4f
            val y = 3.4f - ((t * 4.6f + i * .377f) % 3.4f)
            rod(null, v(x, y, z), v(x + .035f, y + .26f, z), .0045f, 0xc9d6dc, em = .55f)
        }
    }

    /** Zuri: a small warm light that waits beside wherever the person is standing. */
    private fun Stage.zuriLight() {
        val w = walk(this)
        val bob = if (reduced) 0f else sin(t * 1.3f) * .05f
        val side = when (w.stop) {
            GardenStop.BEDS -> -.2f
            GardenStop.BENCH -> 1.15f
            else -> -.55f
        }
        val p = v(clamp(w.lx + side, -2.8f, 2.8f), .78f + bob, w.lz)
        ball(null, p.x, p.y, p.z, .075f, .075f, .075f, 0xffd9a0, em = 1f, noCast = true)
        val breath = if (reduced) 1f else 1f + sin(t * 2.1f) * .08f
        glow(p, 0xffb968, .62f, .62f * breath, 0)
        glow(p, 0xffe3bd, .95f, .2f, 1)
        // On a heavy day Zuri holds an umbrella.
        if (wet > .3f) {
            rod(null, v(p.x + .03f, p.y - .06f, p.z), v(p.x + .03f, p.y + .24f, p.z), .006f, 0x2a2d2f)
            D(Shapes.cone, M(null, p.x + .03f, p.y + .2f, p.z, sx = .23f, sy = .1f, sz = .23f), 0x3c4a50, gloss = .5f, rim = .4f)
        }
    }

    companion object {
        const val MAX_PLANTS = 6
        /** What a walk to open ground reports, being none of the [GardenStop]s. */
        const val WANDERING = "WANDERING"
        private const val MAX_WILD = 40
        private const val BED_X = -1.75f
        private const val SOIL = .39f
        private val BEDS_Z = floatArrayOf(1.95f, .55f, -.85f)
        private const val WATER_X = 1.85f
        private const val WATER_Z = .75f
        private const val WATER_TOP = .192f
        private const val LANTERN_X = .85f
        private const val LANTERN_Z = -1.05f
        private const val TABLE_X = -1.25f
        private const val TABLE_Z = 3.55f
        private const val SWING_X = -2.35f
        private const val SWING_Z = -2.45f
        private const val SWING_TOP = 1.5f
        private const val ROPE = 1.05f
        private const val PAPER_X = 1f
        private const val PAPER_Z = 3.2f
        private const val PAPER_TOP = 1.3f
        private val BIRDS = listOf(v(-1.75f, .56f, -3.7f), v(2.6f, .56f, -3.7f))
        private val POT = Shapes.lathe(listOf(.02f to 0f, .17f to 0f, .25f to .08f, .25f to .17f, .17f to .26f, .08f to .29f, .02f to .29f), 20)

        private fun sky(
            top: Int, mid: Int, hor: Int, sun: Int, lit: Int, fill: Int, ground: Int, rim: Int, night: Float, dir: V3, water: Int
        ) = Env(rgb(top), rgb(mid), rgb(hor), rgb(sun), rgb(lit), rgb(fill), rgb(ground), rgb(rim), night, dir, rgb(water))

        /** Overcast by day, a warm grey at dusk, deep slate at night. */
        val QUIET = Look(
            env = {
                when (it) {
                    DayTime.DAY -> sky(0x78838a, 0x99a3a3, 0xb9bcb3, 0xcabfa8, 0x9a8f7c, 0x7f8a90, 0x4a483f, 0xb4b2a6, 0f, v(.55f, .62f, .42f), 0x3d4c4b)
                    DayTime.DUSK -> sky(0x39404e, 0x6c6872, 0xa68f80, 0xd9a273, 0xa07c62, 0x646a7a, 0x39332f, 0xb59784, .25f, v(-.55f, .4f, .6f), 0x2f3a42)
                    DayTime.NIGHT -> sky(0x0b1016, 0x18212b, 0x35404a, 0x000000, 0x5f6b79, 0x444f5c, 0x1c1f23, 0x8496a8, 1f, v(.35f, .7f, .55f), 0x101a22)
                }
            },
            grade = Grade(saturation = .72f, exposure = .9f, contrast = 1.1f, pivot = .42f, vignette = .5f)
        )
    }
}
