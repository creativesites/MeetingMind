package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Feeling
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.cow
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.fence
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlantItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.PracticesData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import kotlin.math.abs
import kotlin.math.hypot

/** Each practice grows in its own bed. */
class PracticesScene(private val data: PracticesData) : PlaceScene(PlaceId.PRACTICES) {
    override val start = 0f to 2.6f
    override val outfit = Outfit(hat = 0xe0bd6a)
    override val prop = Prop.CAN
    override val greeting = "Little by little. Hold a bed to tend it."
    override val description = "Your practice beds: " + when (data.practices.size) {
        0 -> "nothing planted yet"
        1 -> "one practice"
        else -> "${data.practices.size} practices"
    }

    private val shown: List<PlantItem> = run {
        val first = data.practices.take(4)
        val chosen = data.practices.firstOrNull { it.id == data.selectedId }
        if (chosen == null || chosen in first) first else first.take(3) + chosen
    }
    private val selected = shown.indexOfFirst { it.id == data.selectedId }.takeIf { it >= 0 }
    private val kinds = listOf(Crop.LETTUCE, Crop.TOMATO, Crop.AUBERGINE, Crop.PEPPER)

    override val ground = Ground(
        height = rolling(.9f, 9f),
        colour = earth(0x82ac48, 0xbfc65a, path = { x, z -> 1.2f - hypot(x * .46f, (z - .1f) * .66f) }),
        grass = intArrayOf(0x6d9a38, 0xdcd26a),
        hills = intArrayOf(0x9fc06a, 0x90ae8c, 0xa6b9c0),
        avoid = { x, z -> abs(x) < 2.2f && z > -2.1f && z < 1.4f }
    )

    override fun build(s: Stage) = with(s) {
        path(listOf(.5f to 5.6f, 0f to 3f, 0f to -.4f, .3f to -2.6f), .36f)
        for ((x, z) in plots) {
            D(Shapes.box, M(null, x, .13f, z, sx = .92f, sy = .14f, sz = .66f), 0xa9744a, gloss = .15f)
            D(Shapes.box, M(null, x, .27f, z, sx = .83f, sy = .03f, sz = .57f), 0x6b4026)
            for (a in floatArrayOf(-1f, 1f)) for (b in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, x + a * .92f, .18f, z + b * .66f, sx = .06f, sy = .21f, sz = .06f), 0x7a5230)
        }
        for (i in 0 until 6) {
            val a = i / 6f * TAU + .3f
            D(Shapes.cylinder, M(null, .4f + cos(a) * 1.08f, 0f, -4.4f + sin(a) * 1.08f, sx = .08f, sy = 1.68f, sz = .08f), 0x70492c)
        }
        D(Shapes.cone, M(null, .4f, 1.55f, -4.4f, sx = 1.65f, sy = 1.15f, sz = 1.65f), 0xc9a45a, rim = .4f)
        for ((y, r) in listOf(1.62f to 1.6f, 2f to 1.05f, 2.35f to .55f)) D(Shapes.ring, M(null, .4f, y, -4.4f, PI / 2, 0f, 0f, r, r, .5f), 0xa8853f)
        fence(-7f, -1.6f, -5.6f, 0xc9a06a); fence(2.4f, 7f, -5.6f, 0xc9a06a)
        for ((x, z, r) in listOf(Triple(-2.9f, 1.5f, .3f), Triple(-2.45f, 1.9f, -.4f), Triple(-2.7f, 1.7f, .1f))) {
            val lift = if (r == .1f) .4f else 0f
            D(Shapes.cylinder, M(null, x - .3f, .25f + lift, z, 0f, 0f, -PI / 2, .26f, .6f, .26f), 0xe3bd5c, rim = .5f)
            for (d in floatArrayOf(-.15f, .15f)) D(Shapes.ring, M(null, x + d, .25f + lift, z, 0f, PI / 2, 0f, .27f, .27f, .3f), 0xb98a3a)
        }
        border(-2.7f, 3.2f, .8f, .9f, 28, listOf(Bloom.DAISY, Bloom.GOLD, Bloom.BLUE)); border(2.8f, 2.7f, .8f, 1f, 34, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.LAVENDER))
        border(2.9f, -1.6f, .6f, .6f, 16, listOf(Bloom.DAISY, Bloom.GOLD)); bush(-3.6f, -.2f, .45f); bush(3.6f, .9f, .5f)
        tree(Tree.ACACIA, -5f, -6.5f, 1.6f); tree(Tree.OAK, 4.6f, -4.6f, 1.1f); tree(Tree.ACACIA, -9f, -14f, 2f); tree(Tree.BAOBAB, 9f, -16f, 1.4f)
    }

    private class Hold(val bed: Int, val id: String) { var done = 0f; var tended = false }
    private class Fly(val bed: Int, val since: Float)

    /** A finger held on a bed that hasn't been tended today. */
    override fun press(s: Stage, x: Float, y: Float): Boolean {
        for ((i, p) in shown.withIndex()) {
            val (bx, bz) = plots[i]
            if (p.tendedToday || p.bloomed || !s.near(v(bx, .45f, bz + .2f), x, y, 46f)) continue
            s.setToy("hold", Hold(i, p.id))
            s.companion.prop = Prop.CAN
            return true
        }
        return false
    }

    override fun unpress(s: Stage): Boolean {
        val tended = s.findToy<Hold>("hold")?.tended == true
        s.setToy("hold", null)
        return tended
    }

    override fun busy(s: Stage): Boolean = s.findToy<Hold>("hold") != null || s.findToy<Fly>("fly")?.let { s.t - it.since < .8f } == true

    override fun update(s: Stage, dt: Float) {
        val h = s.findToy<Hold>("hold") ?: return
        if (h.tended) return
        h.done += dt / HOLD_SECONDS
        val (x, z) = plots[h.bed]
        s.kick("bed-${h.id}", dt * 3f)
        s.emit(v(x + s.rnd(-.6f, .6f), 1.5f, z + s.rnd(-.4f, .4f)), v(0f, -.5f, 0f), -6f, .55f, 0x8fd3ff, .09f, 1)
        if (h.done >= 1f) {
            h.tended = true
            s.companion.feel(Feeling.PROUD, 4f)
            s.report(WorldTap(WorldTap.Kind.TEND, h.id))
        }
    }

    /** A vegetable for each day kept this week. It counts what was done and never what wasn't. */
    private fun Stage.basket() {
        val b = M(null, BASKET.x, 0f, BASKET.z)
        D(basketShape, b, 0xc9954f, rim = .3f)
        for (r in 0 until 5) D(Shapes.ring, M(b, 0f, .04f + r * .065f, 0f, PI / 2, 0f, 0f, .305f + r * .022f, .305f + r * .022f, .55f), if (r % 2 != 0) 0xa8743a else 0xdcae68, noCast = true)
        D(Shapes.arc, M(b, 0f, .3f, 0f, sx = .37f, sy = .4f, sz = .5f), 0xa8743a)
        val picked = shown.flatMapIndexed { i, p -> List(p.keptThisWeek) { i } }.takeLast(11)
        picked.forEachIndexed { n, kind ->
            val a = n * 2.4f; val r = if (n == 0) 0f else .17f
            vegetable(kind, M(b, cos(a) * r, .2f + n / 5 * .12f, sin(a) * r, .3f * sin(n * 3f), n.toFloat(), .3f * cos(n * 2f)))
        }
        findToy<Fly>("fly")?.let { f ->
            val k = (t - f.since) / .8f
            if (k < 1f) {
                val (x, z) = plots[f.bed]
                vegetable(f.bed, M(null, x + (BASKET.x - x) * k, .5f + sin(k * PI) * 1.7f, z + (BASKET.z - z) * k, k * 8, 0f, 0f, 1.7f, 1.7f, 1.7f))
            }
        }
    }

    private fun Stage.vegetable(kind: Int, m: com.craftflowtechnologies.meetingmind.feature.world.engine.Mat) = when (kind % 4) {
        0 -> ball(m, 0f, .07f, 0f, .11f, .09f, .11f, 0x95d05f, rim = .4f)
        1 -> ball(m, 0f, .08f, 0f, .1f, .085f, .1f, 0xef4634, gloss = .9f, rim = .5f)
        2 -> ball(m, 0f, .09f, 0f, .075f, .13f, .075f, 0x7d3f96, gloss = .9f, rim = .5f)
        else -> ball(m, 0f, .09f, 0f, .075f, .1f, .075f, 0xffd23c, gloss = .9f, rim = .5f)
    }

    override fun draw(s: Stage) = with(s) {
        basket()
        findToy<Hold>("hold")?.let { h ->
            val (x, z) = plots[h.bed]
            val lit = kotlin.math.ceil(h.done.coerceIn(0f, 1f) * 28).toInt()
            for (i in 0 until 28) {
                val a = i / 28f * TAU - PI / 2
                ball(null, x + cos(a) * 1.05f, 1.05f, z + sin(a) * .8f, .065f, .065f, .065f, if (i < lit) 0xffd15c else 0xfff7df, em = if (i < lit) 1f else .3f, noCast = true)
            }
        }
        plots.forEachIndexed { i, (x, z) ->
            val p = shown.getOrNull(i)
            if (selected == i) D(Shapes.ring, M(null, x, .34f, z, PI / 2, 0f, 0f, 1.15f, .9f, .3f), 0xffd15c, em = .8f, noCast = true)
            if (p != null) {
                val g = spring("bed-${p.id}", p.grown, from = .1f)
                val dry = if (p.resting) V3(.95f, .82f, .6f) else V3(1f, 1f, 1f)
                for (k in 0 until 6) crop(kinds[i], x - .55f + (k % 3) * .55f, .29f, z + if (k < 3) -.28f else .16f, g * .7f + .6f, dry)
                if (p.tendedToday) glow(v(x + .75f, .9f, z + .5f), 0xffe69a, .8f, .26f, 2)
            }
            val label = p?.title?.let { signLines(it, 22).first } ?: "Empty bed"
            board(null, x, .4f, z + .72f, 1.3f, .34f, listOf(Line(label, 74f)), rx = -.15f)
        }
        val p = M(null, 2.75f, 0f, -.35f)
        val h = if (bounce("pump") > 0) sin(t * 14f) * .3f else 0f
        D(Shapes.cylinder, M(p, sx = .7f, sy = .1f, sz = .7f), 0xb4b2ba)
        D(Shapes.cylinder, M(p, 0f, .1f, 0f, sx = .14f, sy = 1f, sz = .14f), 0x2f6f9f, gloss = .8f)
        ball(p, 0f, 1.12f, 0f, .18f, .16f, .18f, 0x2f6f9f, gloss = .8f)
        rod(p, v(0f, 1.02f, 0f), v(-.5f, .82f, .15f), .055f, 0x2f6f9f)
        rod(p, v(0f, 1.2f, 0f), v(.75f, 1.38f + h, 0f), .045f, 0x22202a)
        D(Shapes.cylinder, M(p, -.55f, .1f, .18f, sx = .22f, sy = .28f, sz = .22f), 0xe0655f, gloss = .5f)
        // the windmill
        val w = M(null, -3.2f, -.7f, -4.6f)
        for (a in floatArrayOf(-1f, 1f)) for (b in floatArrayOf(-1f, 1f)) rod(w, v(a * .55f, 0f, b * .55f), v(a * .12f, 3f, b * .12f), .045f, 0x8a6a4a)
        val hub = M(w, 0f, 3.05f, .2f, 0f, 0f, tm * 1.1f)
        for (i in 0 until 6) {
            val q = M(hub, 0f, 0f, 0f, 0f, 0f, i * PI / 3)
            D(Shapes.box, M(q, 0f, .52f, 0f, 0f, .35f, 0f, .14f, .4f, .015f), if (i % 2 != 0) 0xf4f0e6 else 0xe0655f, rim = .4f)
        }
        ball(hub, 0f, 0f, .05f, .12f, .12f, .1f, 0xd9a441, gloss = .8f)
        cow(-3.5f, -1.6f, .8f); cow(5.5f, -6f, -.9f)
        person(null, -.1f, -3.2f, dress = 0xe0655f, band = 0xf4ead8, wrap = 0x2f6f9f, wave = bounce("mama") > 0)
        butterfly(2.6f, 1f, 2.6f, 1, 0xffb13c); butterfly(-2.5f, 1.2f, 3f, 2, 0xc99bff)
        crest(-2.4f, -2.75f, "PRACTICES", place.line, 2f, .85f)
    }

    override fun shown(s: Stage, previous: WorldScene?) {
        val before = previous as? PracticesScene
        if (before == null) { if (selected != null) lookAtPlot(s, selected); return }
        if (before.data.selectedId != data.selectedId) lookAtPlot(s, selected)
        // A practice tended since last time gets its moment.
        shown.forEachIndexed { i, p ->
            if (p.tendedToday && before.data.practices.any { it.id == p.id && !it.tendedToday }) {
                val (x, z) = plots[i]
                s.burst(v(x, 1.1f, z))
                if (!s.reduced) s.setToy("fly", Fly(i, s.t))
                s.kick("bed-${p.id}", 3f)
            }
        }
    }

    override fun act(s: Stage, action: String) {
        if (action != "pump") return
        s.hit("pump")
        s.puff(v(2.35f, .8f, -.2f), 30, .6f, 1.4f, -4f, .8f, 0x8fd3ff, .13f, 1)
        s.say("Splash! Cold and sweet.", v(2.9f, 1.7f, -.4f))
    }

    override fun hits(s: Stage): List<Hit> {
        val beds = plots.mapIndexed { i, (x, z) ->
            val p = shown.getOrNull(i)
            Hit(v(x, .55f, z + .2f), if (p == null) WorldTap(WorldTap.Kind.NEW_PLANT) else WorldTap(WorldTap.Kind.PRACTICE, p.id), 56f)
        }
        return beds + listOf(
            Hit(v(2.75f, .8f, -.35f), id = "pump", says = listOf("Splash! Cold and sweet.")),
            Hit(v(-3.5f, 1f, -1.6f), id = "cow", says = listOf("Mooo.", "She approves of your patience.")),
            Hit(v(-.1f, 1f, -3.2f), id = "mama", says = listOf("Little by little.", "Thank you for coming."))
        )
    }

    private companion object {
        const val HOLD_SECONDS = 1.05f
        val BASKET = v(1.25f, 0f, 2.35f)
        val basketShape by lazy { Shapes.lathe(listOf(.02f to 0f, .3f to 0f, .4f to .32f, .36f to .32f, .28f to .06f, .02f to .06f), 20) }
    }
}
