package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.kit.Feeling
import com.craftflowtechnologies.meetingmind.feature.world.scene.Grab
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Paint2D
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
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
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.mushroom
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.kit.roses
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.CapsuleItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.KeepsakesData
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import kotlin.math.abs
import kotlin.math.hypot

/** Clay pots that hold what was sealed until its day. Nothing sealed is ever shown. */
class KeepsakesScene(private val data: KeepsakesData) : PlaceScene(PlaceId.KEEPSAKES) {
    override val start = -1.7f to 1.4f
    override val outfit = Outfit(hat = 0x8a6a3f)
    override val greeting = "Some things are worth waiting for."
    override val description = "Clay pots under painted rocks: " + when (val n = data.capsules.size) {
        0 -> "nothing sealed yet"
        else -> "$n sealed, ${data.capsules.count { it.ready }} ready to open"
    }

    /** Ready pots first, so what can be opened is always on show. */
    private val shown: List<CapsuleItem> = data.capsules.sortedByDescending { it.ready }.take(3)
    private val pots = listOf(.05f to 1.55f, -1.2f to .45f, 1.3f to .55f)

    override val ground = Ground(
        height = rolling(1f, 8f),
        colour = earth(0x6ea646, 0xb0bd58, path = { x, z -> 1.25f - hypot(x * .52f, z - .4f) * .47f }),
        grass = intArrayOf(0x5a9238, 0xcccc62),
        hills = intArrayOf(0x86b46c, 0x86a690, 0xa2b4c0),
        avoid = { x, z -> hypot(x * .5f, z - .7f) < 1.2f }
    )

    override fun build(s: Stage) = with(s) {
        fun stone(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, a: Float) =
            D(Shapes.pebble, M(null, x, y, z, 0f, a, 0f, sx, sy, sz), 0xbda694, rim = .3f)
        stone(-1.1f, .9f, -3.4f, 1.9f, 1.5f, 1.1f, .1f); stone(1.6f, .65f, -3.6f, 1.4f, 1.1f, .9f, .2f); stone(.2f, 2.55f, -3.8f, 1.05f, .75f, .8f, .2f)
        stone(-3.4f, .4f, -2.4f, .8f, .6f, .7f, 2f); stone(3.6f, .5f, -2.6f, .9f, .75f, .8f, .8f)
        for (i in 0 until 8) canopy(rnd(-2.6f, 2.6f), rnd(.1f, .3f), -2.7f + rnd(-.5f, .2f), rnd(.25f, .4f), intArrayOf(0x4a9243, 0x62a84a), 30, .7f, .08f)
        canopy(.2f, 3.3f, -3.9f, .5f, intArrayOf(0x4a9243, 0x62a84a), 50, .6f, .09f)
        D(Shapes.box, M(null, -6f, 2.4f, -19f, sx = 3.2f, sy = 2.4f, sz = .8f), 0x7d6a60)
        D(Shapes.disc, M(null, -6f, .06f, -17f, sx = 2.6f, sy = 1f, sz = 1.4f), 0x5fb4d0, gloss = 1f, noCast = true, em = .2f)
        // a chest
        val c = M(null, -2.7f, 0f, .6f, 0f, .5f, 0f)
        D(Shapes.box, M(c, 0f, .22f, 0f, sx = .42f, sy = .22f, sz = .28f), 0x8a5a36, gloss = .3f)
        D(Shapes.cylinder, M(c, -.42f, .44f, 0f, 0f, 0f, -PI / 2, .27f, .84f, .27f), 0x9d6a42, gloss = .4f)
        for (x in floatArrayOf(-.27f, .27f)) D(Shapes.box, M(c, x, .3f, .285f, sx = .04f, sy = .3f, sz = .015f), 0xe0ab46, gloss = 1f)
        D(Shapes.dot, M(c, 0f, .42f, .3f, sx = .07f, sy = .09f, sz = .04f), 0xffd86a, gloss = 1f)
        path(listOf(.5f to 5.6f, 0f to 3f, 0f to 2f), .34f)
        border(-2.9f, 2.7f, .8f, 1.1f, 32, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.GOLD)); border(2.8f, 2.6f, .8f, 1.1f, 32, listOf(Bloom.LAVENDER, Bloom.DAISY, Bloom.BLUE))
        roses(3.35f, -.9f, .42f, 0xff6f61); bush(-3.6f, -.9f, .5f); mushroom(2.4f, 1.7f, .13f)
        tree(Tree.ACACIA, 4.8f, -6f, 1.5f); tree(Tree.OAK, -5.2f, -6.5f, 1.3f); tree(Tree.BAOBAB, 7.5f, -13f, 1.3f); tree(Tree.FRUIT, -7f, -4f, 1f)
    }

    /** Old paintings on the rocks. */
    private fun painting(variant: Int): Paint2D.() -> Unit = {
        val ink = argb(0x96301e, .92f)
        val w = width; val h = height
        if (variant == 0) {
            for (r in floatArrayOf(20f, 44f, 68f)) strokeCircle(w * .24f, h * .46f, r, ink, 11f)
            ellipse(w * .68f, h * .4f, 70f, 34f, ink)
            for (d in floatArrayOf(-48f, -18f, 20f, 50f)) line(floatArrayOf(w * .68f + d, h * .46f, w * .68f + d * 1.1f, h * .68f), ink, 11f)
            line(floatArrayOf(w * .8f, h * .34f, w * .87f, h * .24f, w * .88f, h * .12f), ink, 11f)
            for (i in 0 until 7) circle(w * .46f + i * 34, h * .86f, 8f, ink)
        } else {
            for (i in 0 until 5) line(floatArrayOf(40f + i * 42, 50f, 20f + i * 42, 150f), ink, 11f)
            strokeCircle(w * .72f, h * .62f, 46f, ink, 11f)
            for (i in 0 until 8) {
                val a = i * PI / 4
                line(floatArrayOf(w * .72f + cos(a) * 58, h * .62f + sin(a) * 58, w * .72f + cos(a) * 82, h * .62f + sin(a) * 82), ink, 11f)
            }
        }
    }

    private class Pot(val i: Int) { var moved = 0f; var wax = 0f; var opened = false }

    private fun Stage.potAt(x: Float, y: Float): Int = pots.indices.firstOrNull { near(v(pots[it].first, .45f, pots[it].second), x, y, 46f) } ?: -1

    /** Shake a pot to hear it; rub a ready one and the wax gives way. Neither says what's inside. */
    override fun grab(s: Stage, x: Float, y: Float): Grab? {
        val i = s.potAt(x, y)
        val capsule = shown.getOrNull(i) ?: return null
        val pot = Pot(i)
        s.setToy("pot", pot)
        return object : Grab {
            var lastX = x
            var lastY = y
            override fun move(s: Stage, x: Float, y: Float) {
                val d = hypot(x - lastX, y - lastY) / s.density
                lastX = x; lastY = y
                pot.moved += d
                s.kick("pot-$i", d * .05f)
                if (!capsule.ready) return
                pot.wax = minOf(1f, pot.wax + d / WAX_DP)
                if (s.rnd() < d * .1f) s.emit(v(pots[i].first + s.rnd(-.25f, .25f), .75f, pots[i].second + .3f), v(0f, .7f, 0f), -1f, .7f, 0xffd86a, .09f, 2)
                if (pot.wax >= 1f && !pot.opened) {
                    pot.opened = true
                    s.burst(v(pots[i].first, 1f, pots[i].second))
                    s.companion.feel(Feeling.GASP, 2.5f)
                    s.report(WorldTap(WorldTap.Kind.CAPSULE, capsule.id))
                }
            }

            override fun up(s: Stage) {
                s.setToy("pot", null)
                if (pot.moved > 40f && !pot.opened) shake(s, i)
            }
        }
    }

    private fun shake(s: Stage, i: Int) {
        val capsule = shown.getOrNull(i) ?: return
        s.kick("pot-$i", 5f)
        s.companion.feel(Feeling.SIDE, 2.4f)
        s.say(if (capsule.ready) "It’s ready. Rub the wax, or just tap it." else "Something rattles. No peeking, I checked.", seconds = 2.8f)
    }

    override fun draw(s: Stage) = with(s) {
        findToy<Pot>("pot")?.takeIf { it.wax > 0f }?.let { p ->
            val (x, z) = pots[p.i]
            val lit = kotlin.math.ceil(p.wax * 24).toInt()
            for (n in 0 until 24) {
                val a = n / 24f * TAU - PI / 2
                ball(null, x + cos(a) * .55f, .5f + sin(a) * .55f, z + .46f, .035f, .035f, .035f, if (n < lit) 0xffd15c else 0xfff7df, em = if (n < lit) 1f else .25f, noCast = true)
            }
        }
        picture(M(null, -1.1f, 1.15f, -2.21f, -.12f, 0f, 0f), "art1", 1.9f, 1.25f, pxWidth = 512, pxHeight = 336, paint = painting(0))
        picture(M(null, 1.55f, .85f, -2.62f, -.12f, .06f, 0f), "art2", 1.3f, .95f, pxWidth = 384, pxHeight = 280, paint = painting(1))
        for (i in 0 until 28) {
            val x = -7.6f + (i % 7) * .5f; val y = 4.7f - ((tm * 2.6f + i * 1.37f) % 4.6f)
            D(Shapes.box, M(null, x + (i % 3) * .1f, y, -18.1f, sx = .09f, sy = .42f, sz = .03f), 0xe6f6ff, em = .75f, noCast = true)
        }
        pots.forEachIndexed { i, (x, z) ->
            val capsule = shown.getOrNull(i)
            val m = M(null, x, 0f, z, 0f, 0f, sin(t * 34f) * .16f * bounce("pot-$i").coerceIn(0f, 1f))
            D(POT, m, intArrayOf(0xb5562f, 0xc9744f, 0x9a4a34)[i], gloss = .35f, rim = .4f)
            D(Shapes.ring, M(m, 0f, .45f, 0f, PI / 2, 0f, 0f, .34f, .34f, .5f), 0xf4ead8)
            D(Shapes.sphere, M(m, 0f, .73f, 0f, sx = .2f, sy = .07f, sz = .2f), 0x8a3f28, gloss = .5f)
            val label = capsule?.label?.let { signLines(it, 14).first } ?: "Empty"
            board(m, 0f, .27f, .4f, .7f, .24f, listOf(Line(label, 96f)), bg = 0xfff4d8)
            if (capsule?.ready == true) {
                val y = 1.25f + if (reduced) 0f else abs(sin(t * 3f)) * .12f
                D(Shapes.cone, M(null, x, y, z, PI, 0f, 0f, .13f, .24f, .13f), 0xffd15c, em = .8f)
                glow(v(x, 1f, z), 0xffe08a, .55f, .8f)
            }
        }
        person(null, 2.55f, .1f, ry = -.6f, dress = 0xc2483c, band = 0x2f8f6b, wrap = 0xffd15c, wave = bounce("guide") > 0, hop = jump("guide"))
        butterfly(-2.4f, 1.2f, 2.4f, 3, 0xff8fc4); butterfly(2.4f, 1.4f, 2.2f, 1, 0xffb13c)
        crest(-2.15f, -1f, "KEEPSAKES", place.line, 1.95f, .7f)
    }

    override fun act(s: Stage, action: String) {
        if (action != "shake" || shown.isEmpty()) return
        shake(s, s.toy("shakes") { IntArray(1) }.let { it[0]++ % shown.size })
    }

    override fun hits(s: Stage): List<Hit> {
        val jars = pots.mapIndexed { i, (x, z) ->
            Hit(v(x, .5f, z), WorldTap(WorldTap.Kind.CAPSULE, shown.getOrNull(i)?.id.orEmpty()), 44f)
        }
        return jars + listOf(
            Hit(v(2.55f, 1f, .1f), id = "guide", says = listOf("These paintings have waited a very long time.", "Your pots can wait a while too.")),
            Hit(v(-1.1f, 1.2f, -2.2f), id = "art", says = listOf("Someone kept this here, long ago."))
        )
    }

    companion object {
        private const val WAX_DP = 520f
        internal val POT = Shapes.lathe(listOf(.02f to 0f, .2f to 0f, .38f to .2f, .4f to .45f, .28f to .62f, .18f to .68f, .23f to .74f, .02f to .74f), 22)
    }
}
