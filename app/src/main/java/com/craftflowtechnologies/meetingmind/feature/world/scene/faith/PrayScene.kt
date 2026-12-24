package com.craftflowtechnologies.meetingmind.feature.world.scene.faith

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.fire
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.Water
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Pray with me as a place: a clearing at night with the companion's light over it. Prayer requests are
 * lanterns the person brings to the light, today's devotional lies open, and each style of praying has its
 * own ground. The ring of light moves with whoever is speaking; at the end the lanterns rise.
 */
class PrayScene(private val data: PrayData, private val levels: PrayLevels = PrayLevels()) : WorldScene() {
    override val key = "pray_${data.place.name.lowercase()}"
    override val pose = Pose(ty = .9f, tz = -.1f, dist = 9.6f, pitch = .42f)
    override val turn = .5f
    override val start = 0f to 1.5f
    override val companionScale = .8f
    override val tilt = .6f
    override val fixedTime = if (data.place == PrayPlace.PSALMS || data.place == PrayPlace.LITURGICAL) DayTime.DUSK else DayTime.NIGHT
    override val description = "A clearing where you pray. " + if (data.lanterns.isEmpty()) "No prayer requests yet." else
        "${data.lanterns.count { it.brought }} of ${data.lanterns.size} prayer requests brought to the light."

    private val shown = data.lanterns.take(4)
    private var level = 0f
    private var yours = 0f

    override val ground = run {
        val still = data.place == PrayPlace.QUIET
        val brook = data.place == PrayPlace.PSALMS
        Ground(
            height = rolling(.6f, 7f),
            colour = earth(0x8f7a5a, 0xa58e6a, ) { c, x, z ->
                val grass = rgb(0x55743f)
                val t = ((hypot(x / 2.4f, (z - .1f) / 2.1f) - .8f) * 1.6f).coerceIn(0f, 1f)
                com.craftflowtechnologies.meetingmind.feature.world.engine.mix(c, grass, t)
            },
            grass = intArrayOf(0x4d7a3c, 0x7fa85a),
            hills = intArrayOf(0x35506a, 0x45466f, 0x6a5a86),
            water = if (still) Water(.02f, 0f, -.5f, 1.25f, .9f) else if (brook) Water(.02f, 1.45f, -1.55f, .7f, .7f) else null,
            avoid = { x, z -> hypot(x / 2.4f, (z - .1f) / 2.1f) < 1f }
        )
    }

    private fun home(i: Int) = LANTERN_HOMES[i % LANTERN_HOMES.size]

    override fun build(s: Stage) = with(s) {
        tree(Tree.OAK, -5.4f, -6.5f, 1.15f); tree(Tree.VIOLET, 3.6f, -5.4f, 1f); tree(Tree.BLOSSOM, -3.6f, -4.2f, .8f); tree(Tree.OAK, 6f, -2.4f, .9f)
        border(-2.9f, 2.3f, .7f, 1f, 18, listOf(Bloom.LAVENDER, Bloom.BLUE, Bloom.DAISY))
        border(2.9f, 2.3f, .7f, 1f, 18, listOf(Bloom.LAVENDER, Bloom.DAISY, Bloom.BLUE))
        when (data.place) {
            PrayPlace.PSALMS -> {
                tree(Tree.FRUIT, -1.7f, -2.3f, 1f)
                for (k in 0 until 14) {
                    val a = k / 14f * TAU
                    D(Shapes.low, M(null, 1.45f + cos(a) * .74f, .05f, -1.55f + sin(a) * .74f, 0f, a, 0f, .15f, .1f, .12f), 0xc9bda8)
                }
            }
            PrayPlace.QUIET -> for (k in 0 until 20) {
                val a = k / 20f * TAU
                D(Shapes.low, M(null, cos(a) * 1.33f, .05f, -.5f + sin(a) * .98f, 0f, a, 0f, .16f, .1f, .13f), 0x8f93a8)
            }
            PrayPlace.LITURGICAL -> {
                for (side in floatArrayOf(-1f, 1f)) D(Shapes.cylinder, M(null, side * 1.25f, 0f, -1.6f, sx = .16f, sy = 2f, sz = .16f), 0xd8ccb6)
                for (k in 0..12) {
                    val a = PI * k / 12f
                    D(Shapes.low, M(null, cos(a) * 1.25f, 2f + sin(a) * .75f, -1.6f, 0f, 0f, a, .17f, .15f, .17f), 0xd8ccb6)
                }
                D(Shapes.box, M(null, 0f, 2.98f, -1.6f, sx = .035f, sy = .24f, sz = .035f), 0xd9b46a, gloss = .6f)
                D(Shapes.box, M(null, 0f, 3.04f, -1.6f, sx = .14f, sy = .035f, sz = .035f), 0xd9b46a, gloss = .6f)
                D(Shapes.box, M(null, 0f, .28f, -.5f, sx = .42f, sy = .28f, sz = .24f), 0x8b6a4e)
                D(Shapes.box, M(null, 0f, .58f, -.5f, sx = .5f, sy = .025f, sz = .3f), 0xfff9e8)
            }
            else -> Unit
        }
        // Beyond the clearing: the lake, and a hill with a cross, for the morning to come up behind.
        D(Shapes.box, M(null, 0f, .02f, -5.6f, sx = 7f, sy = .02f, sz = 1.7f), 0x3f5f9a, em = .12f, gloss = .8f)
        D(Shapes.puff, M(null, .6f, -.3f, -9.4f, sx = 2.4f, sy = 1.2f, sz = 1.2f), 0x35506a, rim = .3f)
        D(Shapes.box, M(null, .6f, 1.3f, -9.1f, sx = .05f, sy = .45f, sz = .05f), 0x5a4632)
        D(Shapes.box, M(null, .6f, 1.45f, -9.1f, sx = .24f, sy = .05f, sz = .05f), 0x5a4632)
        // Where the devotional and the heart's page rest.
        for (x in floatArrayOf(-1.7f, 1.7f)) D(Shapes.cylinder, M(null, x, 0f, -.15f, sx = .2f, sy = .5f, sz = .2f), 0x8b6a4e)
    }

    override fun draw(s: Stage) = with(s) {
        val light = data.light
        level = levels.companion.coerceIn(0f, 1f).let { level + (it - level) * .35f }
        yours = levels.you.coerceIn(0f, 1f).let { yours + (it - yours) * .35f }
        val loud = if (light == PrayLight.SPEAKING) level else if (light == PrayLight.LISTENING) yours else 0f

        when (data.place) {
            PrayPlace.FIRE -> fire(0f, -.5f)
            PrayPlace.ACTS -> {
                fire(0f, -.5f)
                listOf("ADORE", "CONFESS", "THANK", "ASK").forEachIndexed { i, word ->
                    val (x, z) = STONES[i]
                    val y = jump("stone$i")
                    D(Shapes.puff, M(null, x, .5f + y, z, 0f, i.toFloat(), 0f, .3f, .7f, .2f), 0xb9ad9c, em = bounce("stone$i") * .7f, rim = .6f)
                    board(null, x, 1.38f + y, z + .1f, .7f, .24f, listOf(Line(word, 110f)), bg = 0xfff6df)
                }
            }
            PrayPlace.LITURGICAL -> for (side in floatArrayOf(-1f, 1f)) for (k in 0 until 3) {
                val x = side * (.58f + k * .4f); val z = -.85f + k * .24f; val h = .52f - k * .08f
                D(Shapes.cylinder, M(null, x, 0f, z, sx = .055f, sy = h, sz = .055f), 0xfff3d8)
                D(Shapes.cone, M(null, x, h, z, sx = .045f, sy = .13f * (1 + sin(tm * 9f + k + side) * .2f), sz = .045f), 0xffc23e, em = 1f, noCast = true)
                glow(v(x, h + .08f, z), 0xffb347, .5f, .4f)
            }
            else -> Unit
        }

        val morning = spring("dawn", data.dawn, from = 0f, k = 1.2f, d = 2.2f)
        if (morning > .03f) {
            val sun = v(-1.2f, -.4f + morning * 2.4f, -11f)
            D(Shapes.sphere, M(null, sun.x, sun.y, sun.z, sx = .7f, sy = .7f, sz = .7f), if (morning < .6f) 0xff9a5a else 0xfff0b8, em = 1f, noCast = true, noRecv = true)
            glow(v(sun.x, sun.y, sun.z + .5f), 0xffd08a, .2f + .35f * morning, 2.5f + 2f * morning)
        }

        // The companion's light: a glowing core with the voice as a ring around it.
        val at = orb(s)
        val r = (if (data.turns == PrayTurns.LISTEN) .2f else .26f) * (1f + loud * .25f + sin(tm * 1.9f) * .025f)
        D(Shapes.puff, M(null, at.x, at.y, at.z, 0f, tm * .3f, 0f, r), light.core, em = .85f, rim = 1f, noCast = true, noRecv = true)
        for (i in 0 until BARS) {
            val a = i / BARS.toFloat() * TAU
            val wobble = .5f + .5f * sin(a * 5 + tm * 6f) * sin(a * 3 - tm * 4f)
            val len = .025f + loud * .18f * wobble
            val out = r + .13f + len
            D(Shapes.box, M(null, at.x + cos(a) * out, at.y + sin(a) * out, at.z, 0f, 0f, a - PI / 2f, .009f, len, .009f), light.ring, em = 1f, noCast = true, noRecv = true)
        }
        glow(at, light.core, .3f + loud * .3f, 1.5f + loud * .9f)
        glow(at, 0xfff8e0, .5f, .22f)

        // A lantern for each request; the brought ones gather at the light and rise at the end.
        shown.forEachIndexed { i, l -> lamp(s, i, l.title, l.brought, home(i), RING[i % RING.size]) }
        if (data.heart.isNotBlank()) lamp(s, shown.size, "What’s on your heart", true, 0f to 1.1f, RING[4])

        data.devotional?.let { on ->
            for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, -1.7f + side * .17f, .56f, -.15f, .3f, .4f, side * -.08f, .17f, .02f, .21f), 0xfff9e8, em = if (on) .8f else .15f)
            board(null, -1.7f, 1f, -.15f, .84f, .24f, listOf(Line("DEVOTIONAL", 92f)), bg = if (on) 0xffd15c else 0xfff6df)
            if (on) glow(v(-1.7f, .62f, -.15f), 0xffd98a, .55f, .7f)
        }
        D(Shapes.box, M(null, 1.7f, .56f, -.15f, .3f, -.4f, 0f, .2f, .012f, .26f), 0xfff9e8, em = if (data.heart.isNotBlank()) .8f else .2f)
        board(null, 1.7f, 1f, -.15f, .72f, .24f, listOf(Line("MY HEART", 92f)), bg = if (data.heart.isNotBlank()) 0xffd15c else 0xfff6df)

        // Take turns: a small flame goes to whoever's turn it is.
        if (data.turns == PrayTurns.TAKE_TURNS) {
            val k = spring("turn", if (light == PrayLight.LISTENING) 1f else 0f, from = 0f, k = 12f, d = 6f).coerceIn(0f, 1f)
            val c = companion
            val p = v(at.x + .55f + (c.x + .4f - at.x - .55f) * k, at.y + (.75f - at.y) * k + sin(k * PI) * .45f, at.z + (c.z - at.z) * k)
            D(Shapes.cone, M(null, p.x, p.y, p.z, sx = .07f, sy = .18f, sz = .07f), 0xffc23e, em = 1f, noCast = true)
            glow(p, 0xffcf6a, .6f, .4f)
        }
        // Fireflies that slow down when the room goes quiet.
        for (i in 0 until 30) {
            val a = i * 2.399f; val reach = 2f + ((i * .61f) % 2.2f)
            val p = v(cos(a + tm * .05f) * reach, .35f + ((i * .29f) % 1.9f) + sin(tm * .7f + i) * .18f, sin(a + tm * .04f) * reach * .7f - .6f)
            glow(p, 0xffd45e, .3f + .25f * sin(tm * 2f + i), .09f)
        }
    }

    private fun lamp(s: Stage, i: Int, title: String, brought: Boolean, from: Pair<Float, Float>, to: Pair<Float, Float>) = with(s) {
        val x = spring("lx$i", if (brought) to.first else from.first, k = 30f, d = 9f)
        val z = spring("lz$i", if (brought) to.second else from.second, k = 30f, d = 9f)
        val ended = data.light == PrayLight.ENDED && brought
        val up = if (ended) spring("up$i", 1f, from = 0f, k = 1.4f + i * .1f, d = 3f) else 0f
        val y = .34f + up * (3.2f + i * .25f) + jump("lamp$i")
        if (up < .05f) rod(null, v(x, 0f, z), v(x, y, z), .022f, 0x5a4632)
        D(Shapes.cylinder, M(null, x, y, z, sx = .1f, sy = .22f, sz = .1f), if (brought) 0xffc66a else 0x8a7a8a, em = if (brought) .95f else .1f)
        for (dy in floatArrayOf(-.02f, .22f)) D(Shapes.cylinder, M(null, x, y + dy, z, sx = .12f, sy = .035f, sz = .12f), 0x6e4a33)
        if (brought) glow(v(x, y + .12f, z), 0xffcf6a, .5f, .45f)
        if (up < .05f) {
            val text = if (title.length > 16) title.take(15).trimEnd() + "…" else title
            board(null, x, .14f, z + .2f, .82f, .2f, listOf(Line(text, 80f)), bg = if (brought) 0xffd15c else 0xe9e2f5)
        }
    }

    private fun orb(s: Stage): V3 {
        val base = if (data.turns == PrayTurns.LISTEN) 1.1f else 1.45f
        val x = if (data.turns == PrayTurns.FOR_ME && data.light != PrayLight.READY) -.4f else 0f
        return v(x, base + sin(s.tm * 1.3f) * .05f + if (data.place == PrayPlace.LITURGICAL) .15f else 0f, -.5f)
    }

    override fun flame(s: Stage) = null

    override fun update(s: Stage, dt: Float) {
        // Praying over you: light falls gently on the companion's friend.
        if (data.turns == PrayTurns.FOR_ME && data.light == PrayLight.SPEAKING && s.rnd() < dt * 14f) {
            val c = s.companion
            s.emit(v(c.x + s.rnd(-.3f, .3f), 1.9f, c.z + s.rnd(-.2f, .2f)), v(0f, s.rnd(-.5f, -.2f), 0f), 0f, 2.2f, 0xffe6a8, .07f, 2)
        }
        if (yours > .2f && s.rnd() < dt * 6f) s.ripple(s.companion.x, s.companion.z)
    }

    override fun hits(s: Stage): List<Hit> {
        val out = ArrayList<Hit>()
        out.add(Hit(orb(s), WorldTap(WorldTap.Kind.ORB), 60f, id = "orb"))
        shown.forEachIndexed { i, l ->
            val (x, z) = if (l.brought) RING[i % RING.size] else home(i)
            out.add(Hit(v(x, .45f, z), WorldTap(WorldTap.Kind.LANTERN, l.id), 34f, id = "lamp$i"))
        }
        if (data.devotional != null) out.add(Hit(v(-1.7f, .75f, -.15f), WorldTap(WorldTap.Kind.BOOK), 40f, id = "book"))
        out.add(Hit(v(1.7f, .75f, -.15f), WorldTap(WorldTap.Kind.PAGE), 40f, id = "heart"))
        if (data.place == PrayPlace.ACTS) STONES.forEachIndexed { i, (x, z) -> out.add(Hit(v(x, .8f, z), WorldTap(WorldTap.Kind.STONE, i.toString()), 34f, id = "stone$i")) }
        return out
    }

    private companion object {
        const val BARS = 40
        val LANTERN_HOMES = listOf(-1.4f to .75f, 1.4f to .75f, -.85f to 1.65f, .85f to 1.65f)
        val RING = listOf(-.95f to -.2f, .95f to -.2f, -.7f to .45f, .7f to .45f, 0f to .65f)
        val STONES = listOf(-1.75f to -.9f, -.8f to -1.9f, .8f to -1.9f, 1.75f to -.9f)
    }
}
