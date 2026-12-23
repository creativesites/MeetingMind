package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.canoe
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.hippo
import com.craftflowtechnologies.meetingmind.feature.world.kit.hut
import com.craftflowtechnologies.meetingmind.feature.world.kit.lilyPad
import com.craftflowtechnologies.meetingmind.feature.world.kit.lotus
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.kit.postSign
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.JourneyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.Water
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import kotlin.math.abs
import kotlin.math.hypot

/** A river with a lamp for each stretch of the journey. The canoe rests at the last one reached. */
class JourneysScene(private val data: JourneyData) : PlaceScene(PlaceId.JOURNEYS) {
    override val outfit = Outfit(hat = 0xe0bd6a)
    override val greeting = "No hurry. The canoe waits for you."
    override val description =
        if (data.id == null) "A river with no journey started yet" else "${data.title}: day ${data.step} of ${data.total}, on a river"

    private val posts = List(7) { i -> v((if (i % 2 != 0) 1f else -1f) * 1.55f + if (i == 6) 0f else sin(i.toFloat()) * .3f, 0f, 2.4f - i * 1.35f) }
    private val postCount = minOf(7, maxOf(1, data.total))
    /** The day each post stands for. */
    private val days = List(postCount) { i -> kotlin.math.ceil((i + 1) * data.total.toFloat() / postCount).toInt() }
    private val reached = days.count { data.step >= it }

    private fun boatAt(): Pair<Float, Float> =
        if (reached == 0) 0f to 3.2f else posts[reached - 1].let { it.x * .45f to it.z + .55f }

    private fun heading(): Float {
        if (reached == 0) return 1.57f
        val (x, z) = boatAt()
        val from = if (reached == 1) 0f to 3.2f else posts[reached - 2].let { it.x * .45f to it.z + .55f }
        return kotlin.math.atan2(-(z - from.second), x - from.first)
    }

    override val ground = Ground(
        height = { x, z ->
            val l = 1 - minOf(1f, hypot((x + 5.2f) / 3f, (z + 4f) / 3.4f))
            val r = 1 - minOf(1f, hypot((x - 8f) / 5f, (z + 17f) / 5f))
            val f = maxOf(0f, -30f - z) * .25f + maxOf(0f, abs(x) - 13f) * .18f
            -1f + l * 1.7f + r * 2.6f + f
        },
        colour = earth(0x74ac46, 0xb4c65c),
        grass = intArrayOf(0x6d9f3a, 0xd3d66c),
        hills = intArrayOf(0x8fbb74, 0x8cae9a, 0xa6bac6),
        hillsAt = -34f,
        water = Water(0f, 0f, -6f, 34f, 22f)
    )

    override fun build(s: Stage) = with(s) {
        for (p in posts) D(Shapes.cylinder, M(null, p.x, -.4f, p.z, sx = .07f, sy = 1.15f, sz = .07f), 0x70492c)
        for (i in 0 until 9) D(Shapes.box, M(null, -.2f + i * .02f, .09f, 3.85f + i * .24f, sx = .72f, sy = .04f, sz = .105f), if (i % 2 != 0) 0xb07c4f else 0xa06f45)
        for (side in floatArrayOf(-.75f, .75f)) for (z in floatArrayOf(3.85f, 5f)) D(Shapes.cylinder, M(null, -.2f + side, -.4f, z, sx = .07f, sy = .85f, sz = .07f), 0x70492c)
        swaying(.03f) {
            for (i in 0 until 110) {
                val x = rnd(-7f, 7f); val z = rnd(-9f, 4f)
                if (abs(x) < 2.9f && z > -6f) continue
                val h = rnd(.3f, .75f)
                rod(null, v(x, -.3f, z), v(x + rnd(-.08f, .08f), h, z), .015f, 0x7fae46)
                if (i % 3 == 0) D(Shapes.dot, M(null, x, h, z, sx = .035f, sy = .1f, sz = .035f), 0x8a5434)
            }
        }
        for ((x, z, k) in listOf(Triple(-2.6f, 3.2f, 1f), Triple(2.7f, 2.9f, 1.1f), Triple(2.9f, -.4f, .85f), Triple(-2.9f, .2f, .9f), Triple(2.5f, 4.4f, .8f), Triple(-2.2f, 4.7f, .7f), Triple(3.2f, -4f, 1f), Triple(-2.3f, -7f, .9f))) {
            lilyPad(x, .02f, z, x, k); lilyPad(x + .35f, .025f, z + .25f, z, k * .7f); lotus(x, .04f, z, z, k)
        }
        tree(Tree.PALM, -5.4f, -4.2f, 1.1f); tree(Tree.FRUIT, -6.6f, -2.4f, .8f); hut(-4.6f, -5.2f, .75f)
        border(-4.3f, -2.6f, .8f, .6f, 22, listOf(Bloom.TULIP, Bloom.GOLD, Bloom.DAISY)); bush(-4f, -4.3f, .5f)
        hut(7f, -15.5f, 1.4f); hut(9.4f, -17f, 1.1f); tree(Tree.PALM, 5.6f, -15f, 1.5f); tree(Tree.OAK, 11f, -14f, 1.3f)
        rod(null, v(3.4f, -.4f, -9.4f), v(3.4f, 2.4f, -9.4f), .06f, 0x70492c)
        D(Shapes.box, M(null, 3.85f, 2.1f, -9.4f, sx = .45f, sy = .24f, sz = .02f), 0xe0503d, em = .25f)
    }

    override fun draw(s: Stage) = with(s) {
        posts.take(postCount).forEachIndexed { i, p ->
            val lit = i < reached
            ball(null, p.x, .86f, p.z, .13f, .13f, .13f, if (lit) 0xffd15c else 0xc9cbc2, em = if (lit) .9f else 0f, gloss = .5f)
            board(null, p.x, .5f, p.z + .09f, .4f, .34f, listOf(Line(days[i].toString(), 200f)), bg = if (lit) 0xffd15c else 0xf4ead8)
        }
        val (bx, bz) = boatAt()
        val x = spring("boat-x", bx, k = 6f, d = 4.6f); val z = spring("boat-z", bz, k = 6f, d = 4.6f)
        val y = sin(tm * 1.6f) * .035f
        val ry = spring("boat-turn", heading(), k = 20f, d = 8f)
        canoe(x, y - .04f, z, ry, 0xa0522d)
        // the companion rides in the bow and someone paddles from the stern
        companion.place(x + cos(ry) * .45f, y + .2f, z - sin(ry) * .45f)
        person(null, x - cos(ry) * .82f, z + sin(ry) * .82f, y = y + .15f, s = .72f, ry = .2f, dress = 0xc2483c, band = 0xf4ead8, hat = 0xc2483c, wave = bounce("paddler") > 0)
        // a sailing boat going by
        val n = M(null, -3f + sin(tm * .14f) * 3.5f, .05f + sin(tm) * .03f, -15f, 0f, .1f, sin(tm * .9f) * .02f)
        D(Shapes.sphere, M(n, 0f, .2f, 0f, sx = 1.8f, sy = .42f, sz = .55f), 0xc9654a, gloss = .4f)
        D(Shapes.box, M(n, 0f, .45f, 0f, sx = 1.3f, sy = .06f, sz = .4f), 0xe8d2a8)
        rod(n, v(.1f, .4f, 0f), v(.1f, 3f, 0f), .045f, 0x6e4a33)
        for (i in 0 until 7) {
            val k = i / 7f
            D(Shapes.box, M(n, .14f + (1 - k) * .5f, .85f + i * .29f, 0f, sx = (1 - k) * .5f + .03f, sy = .15f, sz = .015f), if (i % 2 != 0) 0xfff4dc else 0xf2a86a, em = .25f)
        }
        D(Shapes.box, M(n, .32f, 3.02f, 0f, 0f, 0f, sin(tm * 4f) * .1f, .2f, .09f, .01f), 0xe0503d, em = .3f)
        hippo(3.7f, -.32f + jump("hippo") * 1.1f, 1.7f, -.7f)
        butterfly(-3.6f, 1.4f, -2.8f, 1, 0xffb13c); butterfly(2.2f, 1f, 3f, 2, 0x8fb4ff)
        postSign(null, 3f, -9.6f, 2.6f, .8f, listOf(Line("THE FAR BANK", 110f), Line(if (data.id == null) "pick a journey" else "day ${data.total}", 60f)), y = -.3f, lift = .75f, bg = 0xfff4d8)
        crest(-1.85f, -3.6f, "JOURNEYS", place.line, 1.85f, 1.2f, -.4f)
    }

    override fun hits(s: Stage): List<Hit> = listOf(
        Hit(v(boatAt().first, .7f, boatAt().second), WorldTap(WorldTap.Kind.JOURNEY_STEP, data.id.orEmpty()), 60f)
    ) + posts.take(postCount).map { Hit(v(it.x, .7f, it.z), WorldTap(WorldTap.Kind.JOURNEY_STEP, data.id.orEmpty()), 34f) } +
        Hit(v(3.7f, .3f, 1.7f), id = "hippo", says = listOf("Blub.", "Stay on your side, friend."))
}
