package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Spring
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Companion3D
import kotlin.math.abs
import kotlin.math.hypot

class Particle(var p: V3, var velocity: V3, val gravity: Float, val life: Float, val colour: V3, val size: Float, val kind: Int) {
    var age = 0f
}

/** Something on its way across the island: a letter, a lantern, a flame, or a person walking over. */
class Flight(val kind: String, val from: V3, val to: V3, val since: Float, val time: Float, val lift: Float = 1.6f, val colour: Int = 0xffffff, val then: String = "")

class Bubble(val text: String, val at: V3, val until: Float, val since: Float)

/** Everything a scene can use while it draws and reacts: shapes, the companion, springs, sparks and words. */
class Stage : Draw() {
    val companion = Companion3D()
    val camera = Camera()
    val particles = ArrayList<Particle>()
    var bubble: Bubble? = null
    val flights = ArrayList<Flight>()

    /** The view in pixels, so scenes can turn a finger into a place in the world. */
    var viewWidth = 1f
    var viewHeight = 1f
    var density = 1f
    /** Tells the app what was done, as a tap does. */
    var report: (WorldTap) -> Unit = {}
    /** Things the person is playing with: kept while they stay in one place. */
    /** How hard it is raining, 0..1. */
    var wet = 0f

    private val toys = HashMap<String, Any>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> toy(key: String, make: () -> T): T = toys.getOrPut(key, make) as T
    fun <T : Any> findToy(key: String): T? { @Suppress("UNCHECKED_CAST") return toys[key] as T? }
    fun setToy(key: String, value: Any?) { if (value == null) toys.remove(key) else toys[key] = value }

    fun project(p: V3): Pair<Float, Float>? = camera.project(p, viewWidth, viewHeight)

    /** Whether the finger at [x], [y] is within [radius] dp of [p]. */
    fun near(p: V3, x: Float, y: Float, radius: Float): Boolean {
        val at = project(p) ?: return false
        return hypot(at.first - x, at.second - y) < radius * density
    }

    /** Where a finger points on the level [height]. */
    fun onPlane(x: Float, y: Float, height: Float = 0f): V3? {
        val dir = camera.ray(x, y, viewWidth, viewHeight)
        if (dir.y > -.02f) return null
        val k = (height - camera.eye.y) / dir.y
        return if (k > 0) camera.eye + dir * k else null
    }

    /** Where a finger points on the upright plane facing the camera through [p]. */
    fun onCard(x: Float, y: Float, p: V3): V3 {
        val dir = camera.ray(x, y, viewWidth, viewHeight)
        val n = v(camera.forward.x, 0f, camera.forward.z)
        val along = dir.x * n.x + dir.z * n.z
        if (abs(along) < 1e-4f) return p
        return camera.eye + dir * (((p.x - camera.eye.x) * n.x + (p.z - camera.eye.z) * n.z) / along)
    }
    private var rippleIndex = 0
    val ripples = FloatArray(16) { -99f }

    /** Springs by name, kept while the person stays in one place, so new data animates from old. */
    private val springs = HashMap<String, Spring>()
    private val struck = HashMap<String, Float>()

    fun spring(id: String, target: Float, from: Float = target, k: Float = 90f, d: Float = 8f): Float {
        val s = springs.getOrPut(id) { Spring(if (reduced) target else from, k, d).also { it.t = target } }
        s.t = target
        if (reduced) s.snap()
        return s.x
    }

    fun kick(id: String, velocity: Float) { if (!reduced) springs[id]?.let { it.v += velocity } }

    fun hit(id: String) { struck[id] = t }
    /** 1 just after [id] was touched, falling to 0. */
    fun bounce(id: String): Float = struck[id]?.let { if (reduced) 0f else maxOf(0f, 1 - (t - it) / 1.1f) } ?: 0f
    /** How high something hops after being touched. */
    fun jump(id: String): Float = bounce(id).let { abs(sin(it * PI * 2.5f)) * .35f * it }
    fun since(id: String): Float? = struck[id]?.let { t - it }

    fun puff(p: V3, n: Int, spread: Float, up: Float, gravity: Float = -3f, life: Float, colour: Int, size: Float, kind: Int = 0) {
        if (reduced) return
        repeat(n) {
            val velocity = v(rnd(-1f, 1f) * spread, rnd(.2f, 1f) * up, rnd(-1f, 1f) * spread)
            particles.add(Particle(p, velocity, gravity, life * rnd(.7f, 1.2f), rgb(colour), size * rnd(.6f, 1.3f), kind))
        }
    }

    fun emit(p: V3, velocity: V3, gravity: Float, life: Float, colour: Int, size: Float, kind: Int) {
        if (!reduced) particles.add(Particle(p, velocity, gravity, life, rgb(colour), size, kind))
    }

    fun burst(p: V3, colour: Int = 0xffe69a) {
        puff(p, 36, 1.7f, 2.4f, -1.5f, 1.1f, colour, .2f, 2)
        companion.squash.v += 6f
    }

    fun say(text: String, at: V3 = companion.above(), seconds: Float = 3f) {
        bubble = Bubble(text, at, t + seconds, t)
        if (!reduced) companion.talkFor = minOf(2.6f, text.length * .04f)
    }

    fun ripple(x: Float, z: Float) {
        val i = rippleIndex * 4
        ripples[i] = x; ripples[i + 1] = z; ripples[i + 2] = t; ripples[i + 3] = 0f
        rippleIndex = (rippleIndex + 1) % 4
    }

    fun step(dt: Float) {
        for (s in springs.values) s.step(dt)
        val it = particles.iterator()
        while (it.hasNext()) {
            val q = it.next()
            q.age += dt
            q.velocity = q.velocity.copy(y = q.velocity.y + q.gravity * dt)
            q.p = q.p + q.velocity * dt
            if (q.age >= q.life) it.remove()
        }
        bubble?.let { if (t > it.until) bubble = null }
    }

    /** Forgets the last place. */
    fun leave() {
        springs.clear(); struck.clear(); toys.clear(); particles.clear(); flights.clear(); bubble = null
        ripples.fill(-99f)
    }
}
