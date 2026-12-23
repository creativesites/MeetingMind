package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.canoe
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.fire
import com.craftflowtechnologies.meetingmind.feature.world.kit.hippo
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.kit.rock
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Flame
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.RitualsData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.Water
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import com.craftflowtechnologies.meetingmind.feature.world.scene.sway

/** An evening by the lake. Each routine hangs as a paper lantern, lit once it is done today. */
class RitualsScene(private val data: RitualsData) : PlaceScene(PlaceId.RITUALS) {
    override val start = -1.5f to 1.2f
    override val outfit = Outfit(hat = 0x3f6f8f)
    override val fixedTime = DayTime.DUSK
    override val greeting = "The lake is quiet. Stay a while."
    override val description = "A fire by a lake at dusk, " + if (data.routines.isEmpty()) "with no routines yet" else
        "with ${data.routines.count { it.doneToday }} of ${data.routines.size} routines done today"

    private val shown = data.routines.take(4)
    private val lanternX = floatArrayOf(-1.5f, -.5f, .5f, 1.5f)

    override val ground = run {
        val grassy = rgb(0x86a84a)
        val shore = rolling(.5f, 10f)
        Ground(
            height = { x, z -> if (z < -4f) maxOf(-.9f, (z + 4f) * .4f) else shore(x, z) },
            colour = earth(0xd6a96a, 0xe6c386) { c, _, z -> if (z > 1.8f) mix(c, grassy, ((z - 1.8f) * .5f).coerceIn(0f, .85f)) else c },
            grass = intArrayOf(0x86983c, 0xd9c46a),
            hills = intArrayOf(0x5f7a6a, 0x6d7590, 0x9a86a8),
            hillsAt = -34f,
            water = Water(-.12f, 0f, -19f, 30f, 15.5f)
        )
    }

    override fun build(s: Stage) = with(s) {
        for (k in 0 until 11) {
            val a = k / 11f * TAU
            rock(cos(a) * .52f, .3f + sin(a) * .52f, .13f, -.02f, 0xa9a49a)
        }
        for ((x, z, a) in listOf(Triple(-1.55f, .6f, 1.25f), Triple(1.55f, .6f, -1.25f), Triple(0f, -1.15f, 0f))) {
            D(Shapes.cylinder, M(null, x - cos(a) * .55f, .2f, z + sin(a) * .55f, 0f, a, -PI / 2, .2f, 1.1f, .2f), 0x8b6a4e)
            for (d in floatArrayOf(0f, 1.1f)) D(Shapes.disc, M(null, x - cos(a) * (.55f - d), .2f, z + sin(a) * (.55f - d), 0f, a, -PI / 2, .19f), 0xd9b88a)
        }
        for ((x, z, c) in listOf(Triple(-1.05f, 1.7f, 0xc2483c), Triple(1.15f, 1.75f, 0x4f7fb8), Triple(.1f, 2.15f, 0xf2bc55)))
            D(Shapes.puff, M(null, x, .1f, z, 0f, x, 0f, .34f, .11f, .3f), c, rim = .4f)
        D(Shapes.cone, M(null, -2.95f, 0f, -1.7f, 0f, .5f, 0f, 1.15f, 1.5f, 1.15f), 0xe0785f, rim = .4f)
        D(Shapes.cone, M(null, -2.62f, 0f, -1.1f, 0f, .5f, 0f, .42f, .95f, .3f), 0x3a2a3a)
        rod(null, v(-2.95f, 1.4f, -1.7f), v(-2.95f, 1.75f, -1.7f), .02f, 0x5a3a2a)
        swaying(.03f) {
            for (i in 0 until 46) {
                val x = (if (i % 2 != 0) -1 else 1) * rnd(2.2f, 6f); val z = rnd(-4.6f, -3.6f); val h = rnd(.4f, .85f)
                rod(null, v(x, -.3f, z), v(x + rnd(-.1f, .1f), h, z), .014f, 0x7a9a4a)
                if (i % 3 == 0) D(Shapes.dot, M(null, x, h, z, sx = .035f, sy = .1f, sz = .035f), 0x8a5434)
            }
        }
        for (x in floatArrayOf(-2.5f, 2.5f)) rod(null, v(x, 0f, -2.6f), v(x, 2.5f, -2.6f), .055f, 0x6e4a33)
        border(-3f, 2.6f, .7f, 1f, 18, listOf(Bloom.GOLD, Bloom.TULIP)); border(3f, 2.6f, .7f, 1f, 18, listOf(Bloom.DAISY, Bloom.GOLD))
        bush(-3.6f, .8f, .45f, intArrayOf(0x4a7a48, 0x5a8a4c)); bush(3.7f, .2f, .5f, intArrayOf(0x4a7a48, 0x5a8a4c))
        tree(Tree.PALM, -4.3f, -2.4f, 1.05f); tree(Tree.PALM, 4.2f, -2.9f, 1.2f); tree(Tree.BAOBAB, -6.8f, .2f, .8f); tree(Tree.PALM, 5.6f, -1.6f, .85f)
    }

    override fun draw(s: Stage) = with(s) {
        fire(0f, .3f)
        fun hang(u: Float) = 2.45f - sin(u * PI) * .45f
        for (i in 0..14) {
            val u = i / 14f; val x = -2.5f + 5f * u; val y = hang(u) + sway(i.toFloat()) * .6f
            if (i < 14) {
                val n = (i + 1) / 14f
                rod(null, v(x, y, -2.6f), v(-2.5f + 5f * n, hang(n) + sway(i + 1f) * .6f, -2.6f), .008f, 0x3a2a2a)
            }
            ball(null, x, y - .08f, -2.6f, .055f, .07f, .055f, intArrayOf(0xffd15c, 0xff8a6c, 0x8fd0ff, 0xb7a0ff)[i % 4], em = .95f, noCast = true)
        }
        // one paper lantern a routine, on its own cord
        shown.forEachIndexed { i, r ->
            val x = lanternX[i]; val u = (x + 2.5f) / 5f
            val top = hang(u) - .05f
            val y = top - .55f + sway(i * 2.3f)
            rod(null, v(x, top, -2.6f), v(x, y + .18f, -2.6f), .008f, 0x3a2a2a)
            D(Shapes.puff, M(null, x, y, -2.6f, sx = .2f, sy = .22f, sz = .2f), if (r.doneToday) 0xffd98a else 0x9a8a9a, em = if (r.doneToday) .95f else .15f)
            for (d in floatArrayOf(.19f, -.19f)) D(Shapes.cylinder, M(null, x, y + d - .02f, -2.6f, sx = .09f, sy = .04f, sz = .09f), 0x6e4a33)
            if (r.doneToday) glow(v(x, y, -2.6f), 0xffb347, .5f, .9f)
            val (a, b) = signLines(r.title, 11)
            board(null, x, y - .42f, -2.55f, .8f, .34f, listOfNotNull(Line(a, 80f), b.takeIf { it.isNotEmpty() }?.let { Line(it, 80f) }), bg = 0xfff4d8)
        }
        val d = M(null, 2.45f, 0f, 1f, sx = 1 + jump("drum") * .4f)
        D(DRUM, d, 0x8b4a2c, gloss = .3f)
        D(Shapes.disc, M(d, 0f, .83f, 0f, sx = .34f), 0xefe0c0)
        D(Shapes.ring, M(d, 0f, .8f, 0f, PI / 2, 0f, 0f, .35f, .35f, .5f), 0xf4ead8)
        person(null, 2.55f, -.5f, ry = -.8f, dress = 0xd9822f, band = 0x1f5f7f, hat = 0xd9b46a, wave = bounce("fisher") > 0)
        for ((x, z, i) in listOf(Triple(-4.5f, -10f, 0f), Triple(1.5f, -14f, 1f), Triple(6.5f, -11f, 2f), Triple(-1.5f, -22f, 3f))) {
            val y = -.05f + sin(tm * 1.2f + i * 2) * .05f
            val m = M(null, x, y, z, 0f, .15f * i, 0f)
            for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(m, 0f, .12f, side * .45f, sx = 1.1f, sy = .12f, sz = .16f), 0x3f4f66)
            D(Shapes.box, M(m, 0f, .3f, 0f, sx = .8f, sy = .04f, sz = .6f), 0x8a5a36)
            rod(m, v(-.5f, .3f, 0f), v(-.5f, 1.7f, 0f), .035f, 0x2c3848); rod(m, v(-.5f, 1.7f, 0f), v(.8f, 1.25f, 0f), .03f, 0x2c3848)
            ball(m, .8f, 1.18f, 0f, .1f, .12f, .1f, 0xffe9a0, em = 1f, noCast = true)
            D(Shapes.box, M(m, .3f, .6f, 0f, sx = .28f, sy = .26f, sz = .3f), 0xe9dcc3)
        }
        canoe(-3.2f, -.08f + sin(tm) * .02f, -4.7f, .3f, 0x8b4a2c)
        hippo(2.6f, -.3f + jump("hippo") * 1.1f + sin(tm * .7f) * .05f, -6f, -.35f)
        crest(-2.25f, -.55f, "RITUALS", place.line, 1.75f, .55f)
    }

    override fun flame(s: Stage) = Flame(v(0f, .8f, .3f), 0xff8a3c, .5f, 2.2f)

    override fun update(s: Stage, dt: Float) {
        if (s.rnd() < dt * 9f) s.emit(v(s.rnd(-.2f, .2f), .7f, .3f + s.rnd(-.2f, .2f)), v(s.rnd(-.15f, .15f), s.rnd(.5f, 1.1f), s.rnd(-.1f, .1f)), 0f, 1.6f, 0xffb45e, .07f, 1)
    }

    override fun hits(s: Stage): List<Hit> {
        val lanterns = shown.mapIndexed { i, r ->
            val u = (lanternX[i] + 2.5f) / 5f
            Hit(v(lanternX[i], 2.45f - sin(u * PI) * .45f - .75f, -2.6f), WorldTap(WorldTap.Kind.ROUTINE, r.id), 34f)
        }
        return lanterns + listOf(
            Hit(v(2.45f, .6f, 1f), id = "drum", says = listOf("Boom ba-boom!")),
            Hit(v(2.6f, .3f, -6f), id = "hippo", says = listOf("Hrmph.", "The hippo was relaxing first.")),
            Hit(v(2.55f, 1f, -.5f), id = "fisher", says = listOf("A good evening for it.", "Watch the lamps come on."))
        )
    }

    private companion object {
        val DRUM = Shapes.lathe(listOf(.02f to 0f, .24f to 0f, .2f to .3f, .34f to .6f, .36f to .82f, .02f to .82f), 22)
    }
}
