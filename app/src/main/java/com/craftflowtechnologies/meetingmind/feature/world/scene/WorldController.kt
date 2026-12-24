package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.engine.Env
import com.craftflowtechnologies.meetingmind.feature.world.engine.Baked
import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.Floats
import com.craftflowtechnologies.meetingmind.feature.world.engine.Frame
import com.craftflowtechnologies.meetingmind.feature.world.engine.Ints
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Mesh
import com.craftflowtechnologies.meetingmind.feature.world.engine.Pool
import com.craftflowtechnologies.meetingmind.feature.world.engine.Rng
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.identity
import com.craftflowtechnologies.meetingmind.feature.world.engine.lerp
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.engine.wrap
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.Feeling
import com.craftflowtechnologies.meetingmind.feature.world.kit.Mood
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.clouds
import com.craftflowtechnologies.meetingmind.feature.world.kit.birds
import com.craftflowtechnologies.meetingmind.feature.world.kit.companion
import com.craftflowtechnologies.meetingmind.feature.world.kit.hills
import com.craftflowtechnologies.meetingmind.feature.world.kit.meadow
import com.craftflowtechnologies.meetingmind.feature.world.kit.skyDirection
import kotlin.math.hypot

/**
 * Runs one scene: time, camera, companion, sparks and touch, and turns it into a [Frame].
 * Platform-free, so the phone and the desktop preview drive it the same way. Not thread-safe:
 * call it on the thread that renders.
 */
class WorldController(reduced: Boolean = false) {
    val stage = Stage().also { it.reduced = reduced; it.env = DayTime.DAY.env() }
    var scene: WorldScene? = null
        private set

    var width = 1f
        private set
    var height = 1f
        private set
    private var density = 1f

    /** The share of the view's height that a card covers at the bottom. */
    var cardShare = 0f
    var minuteOfDay = 12 * 60
    var onTap: (WorldTap) -> Unit = {}
    /** Something was picked up: the phone can answer with a tick. */
    var onLift: () -> Unit = {}
    private val hand = Holding()
    private var timeOverride: DayTime? = null
    private var greetAt = 0f
    private var raining = false
    /** How much of the rain has set in, 0 to 1. */
    private var wet = 0f

    init { stage.report = { onTap(it) } }

    private class Static(val land: Mesh?, val grass: Mesh?, val scenery: List<Baked>)
    private val statics = LinkedHashMap<String, Static>(8, .75f, true)

    private val time: DayTime get() = timeOverride ?: scene?.fixedTime ?: DayTime.at(minuteOfDay)

    fun resize(w: Int, h: Int, density: Float) {
        width = maxOf(1, w).toFloat(); height = maxOf(1, h).toFloat(); this.density = density
        stage.viewWidth = width; stage.viewHeight = height; stage.density = density
        scene?.let { stage.camera.aim(it.poseFor(width / height)) }
    }

    fun show(next: WorldScene, arriving: Boolean = true) {
        val previous = scene
        scene = next
        val c = stage.companion
        c.outfit = next.outfit
        if (previous?.key == next.key) { next.shown(stage, previous); return }
        stage.leave()
        hand.clear()
        timeOverride = null
        stage.env = time.env().dimmed(next.dim)
        stage.camera.snap(next.poseFor(width / height))
        stage.camera.shift.snap(shiftTarget())
        if (arriving && !stage.reduced) stage.camera.arrive()
        val (x, y, z) = next.companionAt()
        c.place(x, y, z)
        c.mood = Mood.HAPPY
        c.prop = next.prop
        c.wave = if (stage.reduced) 0f else 2f
        greetAt = if (next.greeting != null) stage.t + .9f else 0f
        next.shown(stage, null)
    }

    private fun shiftTarget() = scene?.shift ?: clamp(cardShare * .78f, 0f, .32f)

    fun advance(dt: Float) {
        val s = scene ?: return
        stage.t += dt
        weather(s, dt)
        stage.env.blend(underCloud(time.env()).dimmed(s.dim), if (stage.reduced) 1f else 1f - kotlin.math.exp(-dt * 2.4f))
        stage.camera.shift.t = shiftTarget()
        stage.camera.update(dt, stage.t, stage.reduced, width / height)
        if (greetAt > 0f && stage.t > greetAt) {
            greetAt = 0f
            stage.companion.mood = Mood.OPEN
            s.greeting?.let { stage.say(it, seconds = 3.2f) }
        }
        stage.step(dt)
        s.update(stage, dt)
        val landed = stage.companion.update(dt, stage.rnd()) { x, z -> s.ground?.height?.invoke(x, z) ?: 0f }
        if (landed != null) stage.puff(landed + v(0f, .05f, 0f), 8, 1f, .8f, life = .5f, colour = 0xe9c89a, size = .18f)
        s.ground?.let { g ->
            val w = g.water
            if (w != null && !stage.reduced && stage.rnd() < dt * .7f) stage.ripple(stage.rnd(-5f, 5f), stage.rnd(-10f, 0f))
            if (g.pools.isNotEmpty() && !stage.reduced && stage.rnd() < dt * .5f) {
                val p = g.pools[0]
                stage.ripple(p.x + stage.rnd(-.7f, .7f), p.z + stage.rnd(-.6f, .6f))
            }
        }
    }

    private fun weather(s: WorldScene, dt: Float) {
        val target = if (raining && s.ground != null && !s.lookingUp) 1f else 0f
        wet = if (stage.reduced) target else wet + (target - wet) * minOf(1f, dt * 1.2f)
        val c = stage.companion
        if (target > 0f && !c.held) c.prop = Prop.UMBRELLA else if (target == 0f && c.prop == Prop.UMBRELLA) c.prop = s.prop
        if (wet < .4f || stage.reduced) return
        repeat(3) {
            if (stage.rnd() < dt * 26f) stage.emit(v(stage.rnd(-3.6f, 3.6f), stage.rnd(2.6f, 3.6f), stage.rnd(-2.5f, 3.6f)), v(-.25f, -4.2f, 0f), -2f, .7f, 0xbfe0ff, .055f, 1)
        }
        s.ground?.pools?.firstOrNull()?.let { p -> if (stage.rnd() < dt * 6f) stage.ripple(p.x + stage.rnd(-.8f, .8f), p.z + stage.rnd(-.7f, .7f)) }
    }

    /** The light under a rain cloud: a greyer sky and a softer sun. */
    private fun underCloud(e: Env): Env {
        if (wet < .01f) return e
        val cloud = mix(v(.46f, .52f, .6f), v(.1f, .11f, .2f), e.night)
        fun sky(c: V3) = mix(c, cloud, .6f * wet)
        fun dim(c: V3) = mix(c, v(0f, 0f, 0f), .38f * wet)
        return Env(sky(e.top), sky(e.mid), sky(e.hor), dim(e.sunC), dim(e.lit), e.sky, e.gnd, e.rim, e.night, e.dir, e.water)
    }

    /** True while something is still moving, so a still (reduced motion) view knows when it can stop. */
    val busy: Boolean
        get() = stage.particles.isNotEmpty() || stage.companion.hopping || stage.companion.falling ||
            stage.companion.held || stage.bubble != null || greetAt > 0f || (raining && !stage.reduced) || holding || toy != null || scene?.busy(stage) == true || hand.moving

    fun frame(): Frame {
        val f = Frame()
        stage.frame = f
        val s = scene
        f.env = stage.env.copy()
        if (s == null) return f
        f.finishing = s.finishing
        val camera = stage.camera
        camera.update(0f, stage.t, stage.reduced, width / height)
        f.viewProjection = camera.viewProjection
        f.eye = camera.eye; f.forward = camera.forward; f.right = camera.right; f.up = camera.up
        f.fov = camera.fov.x; f.shift = camera.shift.x; f.time = stage.t
        val dusk = time == DayTime.DUSK
        f.sunSky = skyDirection(if (dusk) -9f else 14f, if (dusk) 3f else 12f)
        f.sunWater = skyDirection(if (dusk) -9f else 14f, if (dusk) 5f else 14f)
        f.moon = if (camera.pitch.x < -.2f) skyDirection(15f, 72f) else skyDirection(8f, 5f)
        val fog = s.fog ?: (camera.dist.x + 10f to camera.dist.x + 44f)
        f.fogNear = fog.first; f.fogFar = fog.second
        f.shadowCenter = v(camera.tx.x, 0f, camera.tz.x - if (s.ground != null) 1.5f else 0f)
        f.shadowSize = s.shadowSize
        f.tilt = if (camera.pitch.x < -.2f) 0f else s.tilt
        f.focus = .54f + camera.shift.x * .5f

        val night = stage.env.night
        stage.frame = f
        val g = s.ground
        val built = statics.getOrPut(s.key) { buildStatic(s) }
        while (statics.size > 3) statics.remove(statics.keys.first())
        built.land?.let { stage.D(it, identity(), 0xffffff, rim = .03f, noCast = true) }
        built.grass?.let { stage.D(it, identity(), 0xffffff, wind = .05f, rim = 0f, noCast = true) }
        stage.stamp(built.scenery, identity())
        if (g != null) {
            stage.clouds(); stage.birds()
            g.water?.let { f.pools.add(it.pool()) }
            f.pools.addAll(g.pools)
            stage.ripples.copyInto(f.ripples)
        }
        // Scenes may use randomness while drawing; a fixed seed keeps it from shimmering.
        val seed = stage.rnd.seed
        stage.rnd.seed = 83
        s.draw(stage)
        for (thing in s.things(stage)) {
            val held = hand.thing?.id == thing.id
            thing.draw(stage, hand.place(thing, stage.t), held)
        }
        hand.thing?.let { h -> for (z in s.zones(stage, h.id)) stage.zone(z, z.id == hand.over?.id) }
        stage.rnd.seed = seed
        if (s.hasCompanion) {
            val c = stage.companion
            val base = M(null, c.x, c.y, c.z, 0f, c.yaw + if (c.hopping) 0f else camera.yaw.x, 0f, s.companionScale)
            stage.companion(c, base)
            if (g != null && !c.held && !c.falling) f.foot = v(c.x, c.y, c.z)
        }
        s.overlay(stage)
        bubble(stage)

        // glows
        s.flame(stage)?.let { flame ->
            val flicker = if (stage.reduced) 1f else 1 + .1f * sin(stage.t * 9) + .06f * sin(stage.t * 23)
            f.lightAt = flame.at
            val k = .25f + night
            f.lightColor = v(3f * flicker * k, 1.7f * flicker * k, .6f * k)
            stage.glow(flame.at, flame.glow, flame.glowAlpha + .35f * night, flame.size * flicker)
        }
        if (night > .05f && g != null) {
            for (i in 0 until 46) {
                val x = sin(i * 12.9f + stage.tm * .2f) * 5; val z = cos(i * 7.7f + stage.tm * .17f) * 4.5f - .5f
                val y = .4f + ((i * .37f) % 2.4f) + sin(stage.tm + i) * .2f
                stage.glow(v(x, y, z), 0xffd45e, night * (.3f + .3f * sin(stage.tm * 2 + i)), .28f)
                stage.glow(v(x, y, z), 0xfff4c0, night * .9f, .05f, 1)
            }
        }
        for (p in stage.particles) f.point(p.p, p.colour, minOf(1f, (1 - p.age / p.life) * 1.6f) * if (p.size > .35f) .22f else 1f, p.size, p.kind)
        f.glowAdditive = night > .4f
        return f
    }

    private fun buildStatic(s: WorldScene): Static {
        val g = s.ground
        val seed = stage.rnd.seed
        stage.rnd.seed = 29
        val scenery = stage.bake {
            if (g != null) {
                hills(g.hills, z0 = g.hillsAt)
                meadow(g.height, g.colour, g.water?.level, 170, FLECKS) { x, z -> !g.avoid(x, z) }
            }
            s.build(stage)
        }
        stage.rnd.seed = seed
        return if (g == null) Static(null, null, scenery) else Static(land(g), grass(g), scenery)
    }

    private fun land(g: Ground): Mesh {
        val n = 150; val w = 56f; val depth = 60f
        val p = Floats(70000); val nm = Floats(70000); val c = Floats(70000); val x = Ints(140000)
        for (j in 0..n) for (i in 0..n) {
            val px = (i.toFloat() / n - .5f) * w; val pz = j.toFloat() / n * depth - 44
            val e = .2f
            p.add(px, g.height(px, pz), pz)
            val normal = v(g.height(px - e, pz) - g.height(px + e, pz), 2 * e, g.height(px, pz - e) - g.height(px, pz + e)).normalized()
            nm.add(normal.x, normal.y, normal.z)
            val col = g.colour(px, pz)
            c.add(col.x, col.y, col.z)
        }
        for (j in 0 until n) for (i in 0 until n) {
            val a = j * (n + 1) + i; val b = a + n + 1
            x.add(a, b, a + 1); x.add(a + 1, b, b + 1)
        }
        return Mesh(p.array(), nm.array(), x.array(), c.array())
    }

    private fun grass(g: Ground): Mesh? {
        val p = Floats(80000); val n = Floats(80000); val c = Floats(80000); val s = Floats(26000); val x = Ints(26000)
        val c0 = rgb(g.grass[0]); val c1 = rgb(g.grass[1])
        val rnd = Rng(11)
        var k = 0; var tries = 0
        val level = g.water?.level
        while (k < 2100 && tries++ < 12000) {
            val px = rnd(-8f, 8f); val pz = rnd(-8f, 7f); val y = g.height(px, pz); val col = g.colour(px, pz)
            if ((level != null && y < level + .02f) || col.y < col.x * .96f || g.avoid(px, pz)) continue
            k++
            val tone = mix(c0, c1, rnd())
            for (blade in 0 until 4) {
                val q = p.size / 3
                val a = rnd(0f, 6.2831855f); val h = rnd(.08f, .27f); val bx = px + rnd(-.09f, .09f); val bz = pz + rnd(-.09f, .09f)
                val lx = cos(a) * .07f; val lz = sin(a) * .07f
                p.add(bx - .024f, y, bz); p.add(bx + .024f, y, bz); p.add(bx + lx, y + h, bz + lz)
                for (corner in 0 until 3) n.add(lx, 1f, lz)
                c.add(col.x, col.y, col.z); c.add(col.x, col.y, col.z); c.add(tone.x * 1.16f, tone.y * 1.16f, tone.z * 1.16f)
                s.add(0f); s.add(0f); s.add(1f)
                x.add(q, q + 1, q + 2)
            }
        }
        if (k == 0) return null
        return Mesh(p.array(), n.array(), x.array(), c.array(), s.array())
    }

    /** The speech bubble, as a card that faces the camera. */
    private fun bubble(s: Stage) {
        val b = s.bubble ?: return
        val camera = s.camera
        val pop = if (s.reduced) 1f else minOf(1f, (s.t - b.since) * 6f)
        val distance = (b.at - camera.eye).length
        // Keep the words about the same size on screen wherever they are said.
        val world = distance * kotlin.math.tan(camera.fov.x / 2) * 2
        val share = minOf(.2f, 44f * density / height)
        val h = minOf(world * share, world * width / height * .92f / 4.6f) * pop
        val w = h * 4.6f
        var at = b.at + camera.up * (h * .75f) - camera.forward * .4f
        // Words stay on the screen even when whoever says them stands near its edge.
        camera.project(at, width, height)?.let { (x, _) ->
            val half = w / world * height / 2
            val margin = 8f * density
            if (half * 2 < width - margin * 2) {
                val shift = clamp(x, half + margin, width - half - margin) - x
                at += camera.right * (shift / height * world)
            }
        }
        val facing = floatArrayOf(
            camera.right.x, camera.right.y, camera.right.z, 0f,
            camera.up.x, camera.up.y, camera.up.z, 0f,
            -camera.forward.x, -camera.forward.y, -camera.forward.z, 0f,
            at.x, at.y, at.z, 1f
        )
        s.picture(facing, "bubble|${b.text}", w, w / 4.6f, em = 1f, pxWidth = 736, pxHeight = 160) {
            roundRect(2f, 2f, width - 4f, height - 18f, 44f, argb(0xfffdf6))
            polygon(floatArrayOf(width / 2 - 14f, height - 20f, width / 2 + 14f, height - 20f, width / 2, height - 2f), argb(0xfffdf6))
            var size = 46f
            var lines = wrap(b.text, size, Face.SANS_BOLD, width - 52f, 2)
            if (lines.joinToString(" ") != b.text) { size = 38f; lines = wrap(b.text, size, Face.SANS_BOLD, width - 52f, 2) }
            val top = (height - 16f) / 2 - (lines.size - 1) * size * .6f + size * .34f
            lines.forEachIndexed { i, l -> text(l, width / 2, top + i * size * 1.2f, size, argb(0x2a1f0e), Face.SANS_BOLD) }
        }
    }

    /* ---------- touch ---------- */

    private var dragFrom: Pair<Float, Float>? = null
    private var dragged = 0f to 0f
    private var grabbedAt: Pair<Float, Float>? = null
    private var toy: Grab? = null
    private var toyAt = 0f to 0f
    private var holding = false
    private var held = false
    private var carriedX = 0f
    private var carriedAt = 0f
    private var sideways = 0f

    private fun onCompanion(x: Float, y: Float): Boolean {
        val s = scene ?: return false
        if (!s.hasCompanion) return false
        val c = stage.companion
        val at = stage.camera.project(v(c.x, c.y + .55f * s.companionScale, c.z), width, height) ?: return false
        return hypot(at.first - x, at.second - y) < 40f * density
    }

    /** The eyes follow the finger. */
    private fun watch(x: Float, y: Float) {
        val c = stage.companion
        val at = stage.camera.project(v(c.x, c.y + .6f, c.z), width, height) ?: return
        c.lookAt((x - at.first) / (120f * density), (at.second - y) / (120f * density))
    }

    /** A drag began at [x], [y]: on the companion it picks it up, elsewhere it looks around. */
    fun grab(x: Float, y: Float) {
        val c = stage.companion
        grabbedAt = if (onCompanion(x, y) && !c.hopping) x to y else null
        watch(x, y)
        if (grabbedAt != null) {
            c.lift()
            c.feel(Feeling.GASP, 1f)
            stage.say("Up! Up up up.", seconds = 1.4f)
            carriedX = x; carriedAt = stage.t; sideways = 0f
        } else {
            toy = scene?.grab(stage, x, y)
            toyAt = x to y
        }
    }

    /** A finger rests on the world, and may be holding something down. */
    fun press(x: Float, y: Float) {
        held = false
        holding = scene?.press(stage, x, y) == true
    }

    fun unpress() {
        if (!holding) return
        holding = false
        held = scene?.unpress(stage) == true
    }

    fun drag(dx: Float, dy: Float) {
        val s = scene ?: return
        val camera = stage.camera
        toy?.let { g ->
            g.move(stage, toyAt.first + dx, toyAt.second + dy)
            return
        }
        grabbedAt?.let { (sx, sy) ->
            val x = sx + dx; val y = sy + dy
            val c = stage.companion
            val at = stage.onCard(x, y, v(c.x, 1f, c.z))
            val elapsed = maxOf(.016f, stage.t - carriedAt)
            sideways = lerp(sideways, (x - carriedX) / density / elapsed * .006f, .4f)
            c.carry(clamp(at.x, -3.2f, 3.2f), clamp(at.y - .6f, 0f, 2.7f), c.z, (x - carriedX) / density * -.05f)
            carriedX = x; carriedAt = stage.t
            watch(x, y)
            return
        }
        if (dragFrom == null) dragFrom = camera.yaw.t to camera.pitch.t
        val (yaw, pitch) = dragFrom!!
        dragged = dx to dy
        if (s.swipes) return
        camera.yaw.t = clamp(yaw - dx / density * .004f, -s.turn, s.turn)
        if (s.lookingUp) camera.pitch.t = clamp(pitch - dy / density * .003f, -1.15f, -.4f)
    }

    fun release() {
        toy?.let { g ->
            toy = null
            g.up(stage)
            return
        }
        if (grabbedAt != null) {
            grabbedAt = null
            stage.companion.drop(if (stage.reduced) 0f else sideways)
            stage.companion.feel(Feeling.GIGGLE, 1.6f)
            if (stage.reduced) stage.companion.let { c -> c.place(c.x, scene?.ground?.height?.invoke(c.x, c.z) ?: 0f, c.z) }
            dragged = 0f to 0f
            return
        }
        val (dx, dy) = dragged
        dragFrom = null
        dragged = 0f to 0f
        val s = scene
        if (s != null && !s.swipes && !s.lookingUp && dy > LOOK_UP_DRAG * density && kotlin.math.abs(dx) < dy * .6f) {
            onTap(WorldTap(WorldTap.Kind.LOOK_UP))
            return
        }
        if (scene?.swipes == true && kotlin.math.abs(dx) > 50 * density && kotlin.math.abs(dx) > kotlin.math.abs(dy))
            onTap(WorldTap(if (dx < 0) WorldTap.Kind.OLDER else WorldTap.Kind.NEWER))
    }

    /** Picks up the thing under the finger. False when there is none. */
    fun lift(x: Float, y: Float): Boolean {
        val s = scene ?: return false
        val best = s.things(stage).mapNotNull { th ->
            val at = stage.camera.project(th.home, width, height) ?: return@mapNotNull null
            val d = hypot(at.first - x, at.second - y)
            // A finger is wider than a parcel: be a little more generous than for a tap.
            if (d < th.radius * 1.3f * density && s.zones(stage, th.id).isNotEmpty()) th to d else null
        }.minByOrNull { it.second }?.first ?: return false
        hand.thing = best
        hand.over = null
        carry(x, y)
        onLift()
        return true
    }

    /** Moves what is in the hand to under the finger, in front of where it came from. */
    fun carry(x: Float, y: Float) {
        val s = scene ?: return
        val thing = hand.thing ?: return
        val camera = stage.camera
        val dir = camera.ray(x, y, width, height)
        val away = maxOf(1.5f, (thing.home - camera.eye).let { it.x * camera.forward.x + it.y * camera.forward.y + it.z * camera.forward.z } * .86f)
        val along = maxOf(.2f, dir.x * camera.forward.x + dir.y * camera.forward.y + dir.z * camera.forward.z)
        // A little above the finger, so the hand doesn't hide it.
        hand.at = camera.eye + dir * (away / along) + camera.up * .18f
        hand.over = s.zones(stage, thing.id).mapNotNull { z ->
            val at = camera.project(z.at, width, height) ?: return@mapNotNull null
            val d = hypot(at.first - x, at.second - y)
            if (d < z.radius * density) z to d else null
        }.minByOrNull { it.second }?.first
    }

    /** Lets go: on a zone it does what the zone says; anywhere else the thing goes home and nothing changes. */
    fun drop() {
        val thing = hand.thing ?: return
        val zone = hand.over
        hand.thing = null
        hand.over = null
        val tap = zone?.let { scene?.dropped(it.id, thing.id) }
        if (zone == null || tap == null) { hand.rest(thing.id, hand.at, stage.t, 0f); return }
        // It lies there until the page draws what became of it, and comes back if nothing did.
        hand.rest(thing.id, zone.at, stage.t, 1.6f)
        stage.hit("drop")
        stage.burst(zone.at + v(0f, .3f, 0f), 0xffd45e)
        onTap(tap)
    }

    /** The touch was taken away (the page scrolled, a call came in): nothing is done. */
    fun cancelCarry() { hand.thing?.let { hand.rest(it.id, hand.at, stage.t, 0f) }; hand.thing = null; hand.over = null }

    fun tap(x: Float, y: Float) {
        val s = scene ?: return
        val camera = stage.camera
        fun near(p: V3, radius: Float): Boolean {
            val at = camera.project(p, width, height) ?: return false
            return hypot(at.first - x, at.second - y) < radius * density
        }
        // The end of a long hold is not also a tap.
        if (held) { held = false; return }
        val c = stage.companion
        watch(x, y)
        if (s.hasCompanion && near(v(c.x, c.y + .55f * s.companionScale, c.z), 38f)) {
            c.tickled()
            val (feeling, line) = POKES[pokes++ % POKES.size]
            c.feel(feeling)
            stage.puff(c.above(), 12, .9f, 1.6f, -1f, .9f, 0xff9ecb, .18f, 2)
            stage.say(line, seconds = 2f)
            return
        }
        if (s.tapped(stage, x, y)) return
        // The nearest thing under the finger wins.
        var best: Hit? = null
        var bestDistance = Float.MAX_VALUE
        for (h in s.hits(stage) + s.things(stage).map { Hit(it.home, it.tap, it.radius, it.id) }) {
            val at = camera.project(h.at, width, height) ?: continue
            val d = hypot(at.first - x, at.second - y)
            if (d < h.radius * density && d < bestDistance) { best = h; bestDistance = d }
        }
        best?.let { h ->
            if (h.id.isNotEmpty()) stage.hit(h.id)
            if (h.says.isNotEmpty()) {
                val n = sayCount.merge(h.id, 1, Int::plus)!! - 1
                stage.say(h.says[n % h.says.size], h.at + v(0f, 1f, 0f))
                stage.puff(h.at + v(0f, .6f, 0f), 10, .8f, 1.2f, -1f, .8f, 0xfff3b0, .16f, 2)
            }
            h.tap?.let(onTap)
            return
        }
        // Otherwise, where does the tap meet the ground or water?
        val g = s.ground ?: return
        val dir = camera.ray(x, y, width, height)
        val level = g.water?.level ?: -99f
        var d = 2f
        while (d < 60f) {
            val p = camera.eye + dir * d
            val h = g.height(p.x, p.z)
            if (p.y <= maxOf(h, level)) {
                if (h < level) {
                    stage.ripple(p.x, p.z)
                    stage.puff(v(p.x, level + .1f, p.z), 14, .5f, 1.2f, -4f, .6f, 0xbfe8ff, .11f, 1)
                    return
                }
                if (!s.hasCompanion || p.z < -2.2f || kotlin.math.abs(p.x) > 4f || p.z > 4.5f || g.avoid(p.x, p.z)) return
                c.prop = if (s.prop == Prop.BOOK) Prop.BOOK else Prop.NONE
                c.hopTo(p.x, h, p.z, stage.reduced)
                stage.puff(v(p.x, h + .08f, p.z), 10, .6f, .5f, 0f, .6f, 0xffe1a8, .16f)
                return
            }
            d += .08f
        }
    }

    private val sayCount = HashMap<String, Int>()
    private var pokes = 0

    fun act(action: String) {
        // "zuri:GASP:2.5": the companion's face and talking, driven by a conversation outside the scene.
        if (action.startsWith("zuri:")) {
            val parts = action.split(':')
            Feeling.entries.firstOrNull { it.name == parts.getOrNull(1) }?.let { stage.companion.feel(it, 6f) }
            stage.companion.talkFor = parts.getOrNull(2)?.toFloatOrNull() ?: 0f
            return
        }
        // "say:GASP:words": a remark as the person arrives, in place of the place's usual hello.
        if (action.startsWith("say:")) {
            val (_, name, line) = action.split(':', limit = 3)
            Feeling.entries.firstOrNull { it.name == name }?.let { stage.companion.feel(it, 4f) }
            greetAt = 0f
            stage.companion.mood = Mood.OPEN
            stage.say(line, seconds = 4.2f)
            return
        }
        if (action.startsWith("weather:")) {
            raining = action == "weather:rain"
            if (stage.reduced) scene?.let { weather(it, 0f); stage.env = underCloud(time.env()) }
            return
        }
        scene?.act(stage, action)
    }

    private companion object {
        /** How far down a finger goes, in dp, to mean "look up". */
        const val LOOK_UP_DRAG = 130f
        val FLECKS = intArrayOf(0xffffff, 0xffe15c, 0xffb3d1, 0xc9b0ff)
        val POKES = listOf(
            Feeling.GIGGLE to "That tickles!", Feeling.GIGGLE to "Again. No, don't. Again.",
            Feeling.GASP to "Rude! Do it again.", Feeling.SIDE to "I felt that."
        )
    }
}
