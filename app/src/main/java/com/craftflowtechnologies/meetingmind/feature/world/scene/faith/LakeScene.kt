package com.craftflowtechnologies.meetingmind.feature.world.scene.faith

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.Water
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling

/** A flower in the garden: gold once the prayer it stands for was answered. */
data class Flower(val id: String, val answered: Boolean)

/**
 * A ruined chapel at the edge of a lake: no roof, only an arch, with the water and a hill with a cross
 * beyond. [dawn] is how far the morning has come, 0 to 1. A flower stands for each prayer prayed;
 * [lights] float out on the water, one for each thanks.
 */
class LakeScene(private val dawn: Float, private val flowers: List<Flower> = emptyList(), private val lights: Int = 0) : WorldScene() {
    override val key = "faith_lake"
    override val pose = Pose(ty = 1.2f, tz = -1.4f, dist = 10.4f, pitch = .24f)
    override val turn = .35f
    override val fixedTime = if (dawn < .3f) DayTime.NIGHT else if (dawn < .75f) DayTime.DUSK else null
    override val description = "A ruined chapel by a lake, " + (if (dawn < .3f) "before sunrise" else "as the sun comes up") +
        if (flowers.isEmpty()) "" else ", with ${flowers.size} flowers for prayers prayed"

    override val ground = Ground(
        height = rolling(.5f, 8f),
        colour = earth(0x7f9a52, 0x98b360, path = { x, z -> if (z > -.6f) 1f - kotlin.math.abs(x) * 1.6f else 0f }),
        grass = intArrayOf(0x5f8a3c, 0xb4d476),
        hills = intArrayOf(0x4f7a6a, 0x66729a, 0x9a8bb8),
        water = Water(.02f, 0f, -5.4f, 6f, 2.6f),
        avoid = { x, z -> kotlin.math.hypot(x / 6f, (z + 5.4f) / 2.6f) < 1f }
    )

    override fun build(s: Stage) = with(s) {
        // The arch and what is left of the walls.
        for (side in floatArrayOf(-1f, 1f)) {
            D(Shapes.cylinder, M(null, side * 1.35f, 0f, -2.4f, sx = .2f, sy = 2.2f, sz = .2f), 0xd8ccb6)
            D(Shapes.box, M(null, side * 2.3f, .45f, -2.4f, sx = .7f, sy = .45f, sz = .16f), 0xc7bca6)
            D(Shapes.box, M(null, side * 2.75f, 1.05f, -2.4f, sx = .26f, sy = .16f, sz = .15f), 0xbdb29c)
        }
        for (k in 0..12) {
            val a = PI * k / 12f
            D(Shapes.low, M(null, cos(a) * 1.35f, 2.2f + sin(a) * .75f, -2.4f, 0f, 0f, a, .2f, .18f, .2f), 0xd8ccb6)
        }
        // The far hill and its cross.
        D(Shapes.puff, M(null, .5f, -.3f, -9.5f, sx = 2.4f, sy = 1.2f, sz = 1.2f), 0x4f7a5a, rim = .3f)
        D(Shapes.box, M(null, .5f, 1.3f, -9.2f, sx = .05f, sy = .45f, sz = .05f), 0x5a4632)
        D(Shapes.box, M(null, .5f, 1.45f, -9.2f, sx = .24f, sy = .05f, sz = .05f), 0x5a4632)
        tree(Tree.VIOLET, -4.8f, -2.6f, .9f); tree(Tree.OAK, 4.8f, -2.4f, .9f)
        border(-2.9f, 2.2f, .7f, 1f, 16, listOf(Bloom.LAVENDER, Bloom.DAISY, Bloom.BLUE))
        border(2.9f, 2.2f, .7f, 1f, 16, listOf(Bloom.LAVENDER, Bloom.BLUE, Bloom.DAISY))
    }

    override fun draw(s: Stage) = with(s) {
        val up = spring("dawn", dawn, from = 0f, k = 1.2f, d = 2.2f)
        val sun = v(-.6f, .1f + up * 2.6f, -11.5f)
        D(Shapes.sphere, M(null, sun.x, sun.y, sun.z, sx = .75f, sy = .75f, sz = .75f), if (up < .5f) 0xff9a5a else 0xfff0b8, em = 1f, noCast = true, noRecv = true)
        glow(v(sun.x, sun.y, sun.z + .5f), 0xffd08a, .25f + .35f * up, 3f + 2f * up)
        // The lamp, always lit, a little to the side so nobody stands in front of it.
        D(Shapes.cylinder, M(null, .85f, 0f, -.7f, sx = .14f, sy = .42f, sz = .14f), 0xc9a24e, gloss = .7f)
        D(Shapes.cone, M(null, .85f, .42f, -.7f, sx = .08f, sy = .22f + sin(tm * 8f) * .02f, sz = .08f), 0xffc66a, em = 1f, noCast = true)
        glow(v(.85f, .55f, -.7f), 0xffcf6a, .55f, 1.3f)
        for (i in 0 until lights) {
            val x = (i - (lights - 1) / 2f) * .75f + sin(tm * .5f + i) * .12f
            val z = -3.4f - i * .35f
            D(Shapes.puff, M(null, x, .12f + sin(tm * 1.3f + i) * .03f, z, sx = .1f, sy = .08f, sz = .1f), 0xffc66a, em = 1f, noCast = true)
            glow(v(x, .2f, z), 0xffcf6a, .65f, .55f)
        }
        flowers.take(SHOWN).forEachIndexed { i, f ->
            val (x, z) = bed(i)
            val h = .26f + jump("flower${f.id}")
            rod(null, v(x, 0f, z), v(x, h, z), .014f, 0x4d7a3c)
            val petal = if (f.answered) 0xffc93c else PETALS[i % PETALS.size]
            for (p in 0 until 5) {
                val a = p / 5f * PI * 2f
                D(Shapes.sphere, M(null, x + cos(a) * .075f, h, z + sin(a) * .075f, 0f, -a, 0f, .07f, .025f, .045f), petal, em = if (f.answered) .7f else .2f)
            }
            D(Shapes.sphere, M(null, x, h + .02f, z, sx = .04f, sy = .035f, sz = .04f), 0xfff3c0, em = .8f)
            if (f.answered) glow(v(x, h, z), 0xffd98a, .45f, .4f)
        }
    }

    /** Rows either side of the path, nearest first. */
    private fun bed(i: Int): Pair<Float, Float> {
        val side = if (i % 2 == 0) -1f else 1f
        val k = i / 2
        return side * (.75f + (k % 4) * .34f) to .9f - (k / 4) * .42f
    }

    override fun hits(s: Stage) = flowers.take(SHOWN).mapIndexed { i, f ->
        val (x, z) = bed(i)
        Hit(v(x, .3f, z), WorldTap(WorldTap.Kind.PAGE, f.id), 26f, id = "flower${f.id}")
    }

    companion object {
        const val SHOWN = 24
        private val PETALS = intArrayOf(0xffffff, 0xff8fb3, 0x8fb4ff, 0xc9a2ff, 0xffd86a)
    }
}

/** The oak with a writing table under it. A blessing hangs in the branches for each one counted. */
class OakScene(private val blessings: Int, private val writing: String = "Write it down") : WorldScene() {
    override val key = "faith_oak"
    override val pose = Pose(ty = 1.7f, tz = -1.4f, dist = 10.4f, pitch = .2f)
    override val turn = .35f
    override val description = "An oak with a writing table under it" + if (blessings > 0) " and $blessings blessings hung in its branches" else ""

    override val ground = Ground(
        height = rolling(.5f, 8f),
        colour = earth(0xa8a84e, 0xc4bc60, path = { x, z -> if (z > -1f) 1f - kotlin.math.abs(x - .4f) * 1.6f else 0f }),
        grass = intArrayOf(0x7a9a3f, 0xe0cf74),
        hills = intArrayOf(0xb4a068, 0xc0a08c, 0xc8b0b4)
    )

    override fun build(s: Stage) = with(s) {
        tree(Tree.OAK, -1.2f, -3.4f, 1.9f); tree(Tree.FRUIT, 5f, -4f, 1.1f); tree(Tree.VIOLET, -5.2f, -2f, .8f)
        D(Shapes.box, M(null, 0f, .62f, -1.2f, sx = 1.2f, sy = .05f, sz = .42f), 0xa9744a)
        for (side in floatArrayOf(-1.05f, 1.05f)) D(Shapes.cylinder, M(null, side, 0f, -1.2f, sx = .08f, sy = .62f, sz = .08f), 0x7a4e30)
        border(-3f, 2f, .8f, 1f, 22, listOf(Bloom.GOLD, Bloom.TULIP, Bloom.DAISY))
        border(3.1f, 2f, .8f, 1f, 22, listOf(Bloom.GOLD, Bloom.LAVENDER, Bloom.DAISY))
    }

    override fun draw(s: Stage) = with(s) {
        D(Shapes.box, M(null, 0f, 1.28f + jump("page"), -1.3f, -.18f, 0f, 0f, .85f, .58f, .025f), 0xfffaf0, em = .35f)
        board(null, 0f, 1.3f, -1.22f, 1.5f, .34f, listOf(Line(writing.take(22), 70f)), bg = 0xfffaf0, rx = -.18f)
        for (i in 0 until minOf(blessings, 14)) {
            val x = -2.3f + (i * .73f) % 4.6f
            val y = 3.1f + (i * .37f) % .8f
            val sway = sin(tm * 1.2f + i) * .05f
            rod(null, v(x, y + .7f, -1.9f), v(x + sway, y + .14f, -1.9f), .01f, 0x6b5a4a)
            D(Shapes.puff, M(null, x + sway, y, -1.9f, sx = .11f, sy = .15f, sz = .11f), BLESSING[i % BLESSING.size], em = .85f, noCast = true)
            glow(v(x + sway, y, -1.9f), BLESSING[i % BLESSING.size], .45f, .5f)
        }
    }

    override fun hits(s: Stage) = listOf(Hit(v(0f, 1.3f, -1.25f), WorldTap(WorldTap.Kind.PAGE, "page"), 60f, id = "page"))

    private companion object { val BLESSING = intArrayOf(0xffd23c, 0xff8fb3, 0x8fb4ff, 0xffffff) }
}
