package com.craftflowtechnologies.meetingmind.feature.world.scene

/** A finger holding something in the world, from the start of a drag until it lets go. */
interface Grab {
    fun move(s: Stage, x: Float, y: Float)
    fun up(s: Stage) {}
}

/** A wild flower the person watered into being. They hold no data and never wither. */
data class WildFlower(val x: Float, val z: Float, val kind: Int)

/** Wild flowers as one line of text, for keeping on the phone. */
fun wildToText(flowers: List<WildFlower>): String = flowers.joinToString(";") { "${it.x},${it.z},${it.kind}" }

fun wildFromText(text: String): List<WildFlower> = text.split(';').mapNotNull { part ->
    val f = part.split(',')
    val x = f.getOrNull(0)?.toFloatOrNull()
    val z = f.getOrNull(1)?.toFloatOrNull()
    val kind = f.getOrNull(2)?.toIntOrNull()
    if (x == null || z == null || kind == null) null else WildFlower(x, z, kind)
}.takeLast(MAX_WILD)

const val MAX_WILD = 34

/** Something tossed: it falls, and may bounce, until it comes to rest. */
class Toss(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float) {
    /** Moves on by [dt] seconds. True on the frame it touches [floor]. */
    fun step(dt: Float, floor: Float, bounce: Float = 0f): Boolean {
        vy -= GRAVITY * dt
        x += vx * dt; y += vy * dt; z += vz * dt
        if (y > floor) return false
        y = floor
        vy = if (vy < -1f) -vy * bounce else 0f
        vx *= .7f; vz *= .7f
        return true
    }

    companion object {
        const val GRAVITY = 9f

        /** The throw from ([x], [y], [z]) that comes down on ([toX], [toZ]) at [floor]. */
        fun at(x: Float, y: Float, z: Float, toX: Float, toZ: Float, floor: Float, up: Float = 4f): Toss {
            val time = (up + kotlin.math.sqrt(up * up + 2 * GRAVITY * (y - floor))) / GRAVITY
            return Toss(x, y, z, (toX - x) / time, up, (toZ - z) / time)
        }
    }
}

const val MAX_OWN_STARS = 9

/** The person's own stars as one line of text, for keeping on the phone. */
fun starsToText(stars: List<Pair<Float, Float>>): String = stars.joinToString(";") { "${it.first},${it.second}" }

fun starsFromText(text: String): List<Pair<Float, Float>> = text.split(';').mapNotNull { part ->
    val a = part.substringBefore(',').toFloatOrNull()
    val e = part.substringAfter(',', "").toFloatOrNull()
    if (a == null || e == null) null else a to e
}.takeLast(MAX_OWN_STARS)
