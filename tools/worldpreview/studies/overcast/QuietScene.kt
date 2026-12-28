package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.engine.*
import com.craftflowtechnologies.meetingmind.feature.world.kit.*
import com.craftflowtechnologies.meetingmind.feature.world.scene.*

/** Design study only. */
class QuietScene(override val pose: Pose, private val far: Pair<Float, Float>? = null) : WorldScene() {
    override val key = "quiet"
    override val description = "quiet garden"
    override val hasCompanion = false
    override val fog get() = far ?: (15f to 40f)
    override val tilt = .55f
    override val shadowSize get() = if (far == null) 9.5f else 17f
    override val ground = Ground(
        height = rolling(.45f, 10f), colour = earth(0x6f7d55, 0x8b9168),
        grass = intArrayOf(0x66744c, 0xaaab80), hills = intArrayOf(0x6f8470, 0x7f9089, 0x97a2a4),
        avoid = { x, z -> (kotlin.math.abs(x) < 3.1f && z > -3.2f && z < 6.2f) || kotlin.math.hypot(x + 6.5f, z + 8f) < 2.6f || kotlin.math.hypot(x - 6.5f, z + 8.5f) < 2.6f }
    )

    private fun Draw.slab(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, c: Int, ry: Float = 0f, g: Float = 0f) =
        D(Shapes.box, M(null, x, y, z, 0f, ry, 0f, w / 2, h / 2, d / 2), c, gloss = g, rim = .12f)

    private fun Draw.tuft(x: Float, z: Float, h: Float, spread: Float, c: Int, n: Int = 46, y: Float = 0f) = swaying(.02f) {
        for (i in 0 until n) {
            val a = rnd(0f, TAU); val r = rnd(0f, spread); val px = x + kotlin.math.cos(a) * r * .4f; val pz = z + kotlin.math.sin(a) * r * .4f
            val top = v(x + kotlin.math.cos(a) * r * 1.3f, y + h * rnd(.6f, 1.15f), z + kotlin.math.sin(a) * r * 1.3f)
            rod(null, v(px, y, pz), top, .007f, c)
            if (i % 5 == 0) D(Shapes.dot, M(null, top.x, top.y, top.z, sx = .018f, sy = .07f, sz = .018f), 0xc7b58c)
        }
    }

    private fun Draw.slimTree(x: Float, z: Float, h: Float, leaf: Int) {
        for (k in 0 until 3) {
            val top = v(x + (k - 1) * .42f, h - k * .12f, z + rnd(-.25f, .25f))
            rod(null, v(x + (k - 1) * .07f, 0f, z), top, .035f, 0x6d6259)
            canopy(top.x, top.y, top.z, .48f, intArrayOf(leaf, leaf, 0x7d8a66), 120, .7f, .06f)
        }
    }

    private fun Draw.cypress(x: Float, z: Float, h: Float) {
        for (i in 0 until 7) canopy(x, .25f + i * h / 8f, z, .34f * (1f - i / 9f), intArrayOf(0x3f5443, 0x4a5f4a), 40, 1.3f, .055f)
    }

    private fun Draw.slabs(points: List<Pair<Float, Float>>) {
        for (i in 1 until points.size) {
            val (ax, az) = points[i - 1]; val (bx, bz) = points[i]
            val n = kotlin.math.max(1, (kotlin.math.hypot(bx - ax, bz - az) / .52f).toInt())
            for (k in 0 until n) {
                val t = k.toFloat() / n
                slab(lerp(ax, bx, t) + rnd(-.04f, .04f), .03f, lerp(az, bz, t), .74f, .06f, .42f, 0xaaa89d, rnd(-.05f, .05f))
            }
        }
    }

    override fun build(s: Stage) = with(s) {
        // gravel court and raked stones
        slab(0f, .004f, 1.2f, 6f, .012f, 8.6f, 0x9d9b8c)
        for (i in 1..7) D(Shapes.torus(1f, .012f, TAU, 40), M(null, 1.75f, .016f, 3.5f, PI / 2f, 0f, 0f, i * .16f, i * .16f, .25f), 0x8a8879, noCast = true)
        for ((x, z, k) in listOf(Triple(1.75f, 3.5f, .22f), Triple(2.05f, 3.3f, .12f), Triple(1.55f, 3.75f, .09f))) D(Shapes.pebble, M(null, x, k * .6f, z, 0f, rnd(0f, TAU), 0f, k, k * .9f, k), 0x5d5f58)
        slabs(listOf(0f to 6f, 0f to 3f, -.15f to 1.2f, 0f to -1.6f, 0f to -4.4f))
        slabs(listOf(-.4f to -4.4f, -3f to -5.6f, -5.6f to -7.4f)); slabs(listOf(.4f to -4.4f, 3f to -5.8f, 5.6f to -7.8f))
        // three raised beds in dark timber
        val beds = listOf(1.95f to 0x74835a, .55f to 0x8a9468, -.85f to 0x667a55)
        for ((i, b) in beds.withIndex()) {
            val z = b.first
            slab(-1.75f, .17f, z, 1.55f, .34f, .9f, 0x4b3f35)
            slab(-1.75f, .355f, z, 1.62f, .035f, .97f, 0x76675a)
            slab(-1.75f, .37f, z, 1.42f, .02f, .78f, 0x2f2720)
            when (i) {
                0 -> for (k in 0 until 3) { tuft(-2.2f + k * .45f, z, .34f, .16f, b.second, 34, .36f) }
                1 -> { for (k in 0 until 4) canopy(-2.25f + k * .34f, .52f, z + rnd(-.15f, .15f), .2f, intArrayOf(b.second, 0x76855c), 70, .75f, .05f)
                    for (k in 0 until 26) D(Shapes.dot, M(null, -1.75f + rnd(-.6f, .6f), rnd(.62f, .74f), z + rnd(-.25f, .25f), sx = .025f), 0xe9e4d4) }
                else -> { tuft(-2f, z, .55f, .22f, b.second, 60, .36f); tuft(-1.4f, z, .3f, .2f, 0x8c9270, 40, .36f) }
            }
        }
        // still water in a stone basin
        slab(1.85f, .09f, .75f, 1.75f, .18f, 2.9f, 0x8d8b81)
        slab(1.85f, .186f, .75f, 1.52f, .012f, 2.66f, 0x324442, g = 1f)
        for (i in 0 until 6) D(Shapes.disc, M(null, 1.85f + rnd(-.55f, .55f), .197f, .75f + rnd(-1.1f, 1.1f), sx = rnd(.07f, .13f)), 0x5f7150, noCast = true)
        // bench, facing the water
        for (x in floatArrayOf(1.2f, 2.7f)) { slab(x, .22f, -1.85f, .08f, .44f, .5f, 0x3b3631); slab(x, .66f, -2.08f, .06f, .5f, .06f, 0x3b3631) }
        for (i in 0 until 4) slab(1.95f, .46f, -2.03f + i * .125f, 1.75f, .045f, .1f, 0x9a7a58)
        for (y in floatArrayOf(.68f, .82f)) slab(1.95f, y, -2.09f, 1.75f, .09f, .04f, 0x9a7a58)
        slab(1.55f, .5f, -1.82f, .24f, .035f, .32f, 0xd8d2c0, .3f)
        // stone lantern
        slab(.85f, .08f, -1.05f, .34f, .16f, .34f, 0x86847a); slab(.85f, .38f, -1.05f, .11f, .5f, .11f, 0x86847a)
        slab(.85f, .72f, -1.05f, .28f, .2f, .28f, 0xf1ddb0); slab(.85f, .86f, -1.05f, .46f, .08f, .46f, 0x77756c)
        // planting and enclosure
        slimTree(3.05f, -2.45f, 2.35f, 0x8b9274); slimTree(-3.15f, -1.9f, 2.05f, 0x6f8062)
        for ((x, z) in listOf(-3.3f to 3.3f, -2.9f to 4.2f, -3.2f to .2f, -2.9f to -3f, 3.3f to 1.9f, 3.2f to .6f, 3.4f to -.8f, 1.2f to -3.1f, -1.2f to -3.2f, 3.2f to 4.9f, -1.9f to 3.4f)) tuft(x, z, rnd(.45f, .75f), .3f, 0x87906a, 70)
        for (x in floatArrayOf(-6f, -5.1f, -4.2f, -3.3f, -2.4f, -1.5f, 1.5f, 2.4f, 3.3f, 4.2f, 5.1f, 6f)) slab(x, .22f, -3.7f, .86f, .44f, .22f, if (x.toInt() % 2 == 0) 0x8b897f else 0x94928a, rnd(-.02f, .02f))
        for ((x, z) in listOf(-4.3f to -1f, -4.6f to 1.4f, 4.4f to -1.4f, 4.7f to 1f, -5.2f to -4.6f, 5.1f to -4.8f, -2.2f to -5f)) cypress(x, z, rnd(1.6f, 2.4f))
        slimTree(-1.6f, -11f, 2.8f, 0x66765c); slimTree(2.2f, -10.5f, 2.5f, 0x7d8a6c); cypress(.4f, -12f, 3f); cypress(9f, -5f, 2.6f); cypress(-9f, -4.5f, 2.6f)
        // the writing house
        slab(-4.7f, .12f, -8f, 3.2f, .24f, 2.6f, 0x7d6a55)
        for (x in floatArrayOf(-6.1f, -3.3f)) for (z in floatArrayOf(-9.1f, -6.9f)) slab(x, 1f, z, .1f, 1.6f, .1f, 0x3b3631)
        slab(-4.7f, 1.86f, -8f, 3.6f, .12f, 3f, 0x3f4442); slab(-4.7f, .72f, -8.4f, 1.1f, .08f, .6f, 0x9a7a58); slab(-4.7f, .5f, -8.4f, .08f, .5f, .5f, 0x3b3631)
        // the sky deck
        D(Shapes.disc, M(null, 4.8f, .14f, -8.5f, sx = 1.9f), 0x6c6a62)
        D(Shapes.torus(1.9f, .07f, TAU, 40), M(null, 4.8f, .16f, -8.5f), 0x9a988d)
        rod(null, v(4.8f, .1f, -8.5f), v(4.8f, .9f, -8.5f), .05f, 0x3b3631); rod(null, v(4.5f, .82f, -8.3f), v(5.2f, 1.25f, -8.8f), .09f, 0xc9bfa6)
    }

    override fun draw(s: Stage) {}
}
