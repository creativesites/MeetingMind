package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.scene.Grab
import com.craftflowtechnologies.meetingmind.feature.world.scene.MAX_OWN_STARS
import com.craftflowtechnologies.meetingmind.feature.world.scene.starsToText
import com.craftflowtechnologies.meetingmind.feature.world.engine.Align
import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Mat
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.elephant
import com.craftflowtechnologies.meetingmind.feature.world.kit.rock
import com.craftflowtechnologies.meetingmind.feature.world.kit.skyDirection
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.SkyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.Water
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.hypot

/** A constellation's place in the sky: stars as (azimuth, elevation), and which are joined. */
private class Figure(val colour: Int, val stars: List<Pair<Float, Float>>, val lines: List<Pair<Int, Int>>)

private val figures = listOf(
    Figure(0xf5c86b, listOf(-14f to 58f, -6f to 64f, 2f to 59f, -1f to 52f, 9f to 53f, 14f to 60f), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 3 to 4, 4 to 5)),
    Figure(0x9fc7ff, listOf(1f to 43f, 10f to 47f, 14f to 38f, 7f to 34f, 17f to 30f, 20f to 44f), listOf(0 to 1, 1 to 2, 2 to 3, 2 to 4, 1 to 5)),
    Figure(0x9fe3c2, listOf(-15f to 34f, -7f to 37f, -2f to 29f, -11f to 27f, -19f to 25f, -4f to 21f), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 3 to 4, 2 to 5)),
    Figure(0xf2a0c4, listOf(-21f to 45f, -13f to 46f, -18f to 52f, -24f to 56f, -9f to 43f), listOf(0 to 1, 0 to 2, 2 to 3, 1 to 4))
)

/**
 * The falls. Looking up, night comes and the themes that keep returning show as constellations,
 * one star for each time (up to six).
 */
class SkyScene(private val data: SkyData, override var lookingUp: Boolean = false) : PlaceScene(PlaceId.SKY) {
    override val start = -1.4f to 1.5f
    override val outfit = Outfit(coat = true)
    override val greeting = "Stand here and look up."
    override val fixedTime get() = if (lookingUp) DayTime.NIGHT else null
    override val shift get() = if (lookingUp) .08f else null
    // The figures are far off: fog would swallow them.
    override val fog get() = if (lookingUp) 200f to 400f else null
    override val description =
        if (lookingUp) "The night sky: " + data.themes.joinToString { "${it.name}, ${it.count} times" }.ifEmpty { "no constellations yet" }
        else "A waterfall under the sky"

    private var shownAt = 0f
    private val themes = data.themes.take(figures.size)

    override val ground = run {
        val cliff = rgb(0x5a4c42)
        val flat = rolling(.3f, 11f)
        Ground(
            height = { x, z -> if (z < -5f) maxOf(-5f, (z + 5f) * 2.2f) else flat(x, z) },
            colour = earth(0x54a046, 0x8fbc52, path = { x, z -> .95f - abs(x + .4f - sin(z * .8f) * .6f) * 1.6f }) { c, _, z -> if (z < -4.4f) cliff else c },
            grass = intArrayOf(0x3f9038, 0xaed060),
            hills = intArrayOf(0x6f9a66, 0x7c9a8e, 0x9aaebc),
            hillsAt = -24f,
            water = Water(-3.6f, 0f, -9f, 30f, 4.4f)
        )
    }

    override fun build(s: Stage) = with(s) {
        D(Shapes.box, M(null, 0f, -1.2f, -14f, sx = 30f, sy = 4.2f, sz = 1f), 0x5a4c42)
        for (i in -12..12) canopy(i * 1.3f, 3.15f + rnd(-.1f, .25f), -13.9f, .8f, intArrayOf(0x3f7a40, 0x52914a, 0x356b38), 26, .62f, .14f)
        for (x in floatArrayOf(-3.4f, 2.6f)) {
            D(Shapes.box, M(null, x, -.3f, -12.9f, sx = .22f, sy = 3.3f, sz = .06f), 0x66564a)
            canopy(x, 3.15f, -12.9f, .45f, intArrayOf(0x52914a, 0x3f7a40), 30, .7f, .12f)
        }
        val b = M(null, 5.4f, .55f, -9f)
        D(Shapes.box, M(b, sx = 3.6f, sy = .08f, sz = .35f), 0x5a6478)
        D(ARC_FLAT, M(b, 0f, -2.5f, 0f, sx = 3f, sy = 2.45f, sz = 3f), 0x5a6478)
        for (i in -4..4) {
            val x = i * .6f
            rod(b, v(x, -2.5f + 2.45f * kotlin.math.sqrt(maxOf(0f, 1 - x * x / 9)), 0f), v(x, 0f, 0f), .035f, 0x5a6478)
        }
        for (i in -6..6) rod(b, v(i * .55f, .08f, .3f), v(i * .55f, .42f, .3f), .02f, 0xc9cbd2)
        rod(b, v(-3.6f, .42f, .3f), v(3.6f, .42f, .3f), .025f, 0xc9cbd2)
        for (i in -12..12) {
            val x = i * .55f
            if (abs(x) < 6f) {
                D(Shapes.cylinder, M(null, x, 0f, -4.2f, sx = .05f, sy = .55f, sz = .05f), 0x70492c)
                rod(null, v(x, .45f, -4.2f), v(x + .55f, .45f, -4.2f), .028f, 0x8a5a36)
            }
        }
        for (i in 0 until 18) {
            val x = (if (i % 2 != 0) -1 else 1) * rnd(1.7f, 6f)
            rock(x, rnd(-4.6f, -4f), rnd(.16f, .34f), -.05f, 0x8f8a80)
        }
        // stargazing deck
        D(Shapes.cylinder, M(null, -2.75f, 0f, .2f, sx = .95f, sy = .14f, sz = .95f), 0xa9744a)
        D(Shapes.disc, M(null, -2.75f, .12f, .2f, sx = .78f), 0xc08a58, noCast = true)
        for (a in floatArrayOf(0f, 2.1f, 4.2f)) rod(null, v(-2.85f + cos(a) * .3f, .12f, .05f + sin(a) * .3f), v(-2.85f, .85f, .05f), .025f, 0x4a3a2a)
        D(Shapes.cylinder, M(null, -2.62f, .72f, .18f, -.9f, -.55f, 0f, .11f, .8f, .11f), 0xf2bc55, gloss = 1f, rim = .6f)
        border(2.9f, 2.6f, .8f, 1.1f, 30, listOf(Bloom.DAISY, Bloom.BLUE, Bloom.LAVENDER)); border(-2.9f, 2.8f, .8f, 1f, 26, listOf(Bloom.BLUE, Bloom.DAISY))
        bush(3.6f, .4f, .5f); bush(-3.7f, -2f, .6f)
        tree(Tree.BAOBAB, -4f, -2.6f, 1.05f); tree(Tree.PALM, 4.3f, -2.8f, .9f); tree(Tree.PALM, -6f, -1f, 1.1f)
    }

    /** A shooting star now and then: where it starts, where it goes, and how far along it is. */
    private fun shooting(s: Stage): Triple<Pair<Float, Float>, Pair<Float, Float>, Float>? {
        if (s.reduced) return null
        val since = s.t - shownAt - 4f
        if (since < 0f) return null
        val n = (since / EVERY).toInt()
        val part = (since - n * EVERY) / LASTS
        if (part > 1f || s.findToy<Int>("caught") == n) return null
        val az = -22f + fixed(n) * 30f; val el = 52f + fixed(n + 3) * 12f
        return Triple(az to el, az + 24f to el - 16f, part)
    }

    private fun caught(s: Stage, at: Pair<Float, Float>) {
        s.setToy("caught", ((s.t - shownAt - 4f) / EVERY).toInt())
        s.burst(s.starAt(at), 0xfff2c4)
        s.say("Caught it! Make a wish. Then tell me.", s.starAt(at.first to at.second - 6f), 3f)
    }

    private fun drawingStars(s: Stage) = s.findToy<MutableList<Pair<Float, Float>>>("own")

    private fun place(s: Stage, star: Pair<Float, Float>) {
        val stars = drawingStars(s) ?: return
        if (stars.lastOrNull()?.let { hypot(it.first - star.first, it.second - star.second) < 4f } == true) return
        if (stars.size >= MAX_OWN_STARS) return
        stars.add(star)
        s.burst(s.starAt(star), 0xffd15c)
    }

    private fun starUnder(s: Stage, x: Float, y: Float): Pair<Float, Float> {
        val d = s.camera.ray(x, y, s.viewWidth, s.viewHeight)
        return atan2(d.x, -d.z) * 180 / PI to asin(clamp(d.y, -1f, 1f)) * 180 / PI
    }

    override fun grab(s: Stage, x: Float, y: Float): Grab? {
        if (!lookingUp || drawingStars(s) == null) return null
        return object : Grab {
            override fun move(s: Stage, x: Float, y: Float) = place(s, starUnder(s, x, y))
            override fun up(s: Stage) = keep(s)
        }.also { place(s, starUnder(s, x, y)) }
    }

    override fun tapped(s: Stage, x: Float, y: Float): Boolean {
        if (!lookingUp) return false
        if (drawingStars(s) != null) { place(s, starUnder(s, x, y)); keep(s); return true }
        val (from, to, part) = shooting(s) ?: return false
        val at = from.first + (to.first - from.first) * part to from.second + (to.second - from.second) * part
        if (!s.near(s.starAt(at), x, y, 56f)) return false
        caught(s, at)
        return true
    }

    private fun keep(s: Stage) {
        drawingStars(s)?.let { s.report(WorldTap(WorldTap.Kind.OWN_STARS, starsToText(it))) }
    }

    override fun busy(s: Stage): Boolean = lookingUp && !s.reduced

    private fun fixed(i: Int): Float { val x = kotlin.math.sin(i * 127.1f + 311.7f) * 43758.547f; return x - kotlin.math.floor(x) }

    override fun draw(s: Stage) = with(s) {
        // the falls
        for (i in 0 until 52) {
            val x = -7.2f + i * .28f
            if (abs(x - 2.6f) < .4f || abs(x + 3.4f) < .25f) continue
            D(Shapes.box, M(null, x, -.3f, -12.98f + fixed(i) * .04f, sx = .15f, sy = 3.25f + fixed(i + 9) * .15f, sz = .02f), intArrayOf(0xcfeaf6, 0xe3f5fc, 0xbfe0f0)[i % 3], em = .75f, noCast = true)
        }
        for (i in 0 until 150) {
            val x = -7.2f + fixed(i) * 14.4f
            if (abs(x - 2.6f) < .5f || abs(x + 3.4f) < .35f) continue
            val y = 2.6f - ((tm * 3.6f + fixed(i + 7) * 7f) % 5.8f)
            D(Shapes.dot, M(null, x, y, -12.85f, sx = .05f, sy = .42f, sz = .03f), 0xffffff, em = .95f, noCast = true, rim = 0f)
        }
        for (i in 0 until 34) D(Shapes.pebble, M(null, -7f + i * .42f, 3f + sin(tm * 3f + i) * .05f, -12.9f, 0f, i.toFloat(), 0f, .3f, .14f, .2f), 0xf4fcff, em = .8f, noCast = true)
        for (i in 0 until 20) {
            val x = -7f + i * .74f; val r = .5f + sin(tm * 1.4f + i) * .08f
            D(Shapes.sphere, M(null, x, -2.9f + sin(tm + i * 2) * .15f, -12.2f, sx = r, sy = r * .7f, sz = r * .6f), 0xeef6ff, alpha = .16f, noRecv = true)
        }
        intArrayOf(0xff5a5a, 0xff9a3c, 0xffe14a, 0x5fd06a, 0x4fb4f5, 0x8a6ae0).forEachIndexed { i, c ->
            val colour = if (env.night > .6f) mix(rgb(c), v(.9f, .92f, 1f), .75f) else rgb(c)
            D(BOW, M(null, -1.2f, .2f, -11f, sx = 4.7f - i * .13f), colour, alpha = if (env.night > .6f) .3f else .42f, em = 1f, noRecv = true, rim = 0f)
        }
        val spray = since("spray")?.let { if (it < 1.8f) maxOf(0f, sin(clamp(it / 1.8f, 0f, 1f) * PI)) else 0f } ?: 0f
        elephant(2.35f, 0f, -1.7f, -.55f, spray)
        butterfly(2.8f, 1f, 2.6f, 2, 0x8fb4ff); butterfly(-3f, 1.4f, 2.4f, 0, 0xfff06a)
        crest(-1.2f, -1.1f, "SKY", place.line, 2f, .65f)
    }

    private fun Stage.starAt(star: Pair<Float, Float>): V3 = camera.eye + skyDirection(star.first, star.second) * 60f

    override fun overlay(s: Stage) {
        if (!lookingUp) return
        with(s) {
            val since = if (reduced) 9f else t - shownAt
            val fade = clamp((since - .6f) / .8f, 0f, 1f)
            if (fade <= 0f) return
            themes.forEachIndexed { index, theme ->
                val figure = figures[index]
                val count = theme.count.coerceIn(1, figure.stars.size)
                val chosen = data.selected < 0 || data.selected == index
                val alpha = fade * if (chosen) 1f else .25f
                val drawn = if (reduced) 9f else (since - 1f - index * .5f) * 2.2f
                figure.lines.filter { it.first < count && it.second < count }.forEachIndexed { n, (a, b) ->
                    val part = clamp(drawn - n, 0f, 1f)
                    if (part > 0f) {
                        val from = starAt(figure.stars[a]); val to = starAt(figure.stars[b])
                        D(Shapes.cylinder, along(from, from + (to - from) * part, .06f), figure.colour, em = .85f, rim = 0f, alpha = alpha * .65f, noCast = true, noRecv = true)
                    }
                }
                for (i in 0 until count) {
                    val p = starAt(figure.stars[i])
                    val twinkle = if (reduced) 0f else sin(t * 2f + i * 2 + index) * .25f
                    glow(p, figure.colour, alpha * .8f, 3f + twinkle, 2)
                    glow(p, 0xffffff, alpha, 1f, 1)
                }
                // the theme's name under its figure
                val low = (0 until count).minBy { figure.stars[it].second }
                label(starAt(figure.stars[low].first to figure.stars[low].second - 3.2f), theme.name, figure.colour, alpha)
            }
            val own = findToy<MutableList<Pair<Float, Float>>>("own") ?: data.own
            for (i in 1 until own.size) {
                val from = starAt(own[i - 1]); val to = starAt(own[i])
                D(Shapes.cylinder, along(from, to, .06f), 0xfff2c4, em = .85f, rim = 0f, alpha = fade * .6f, noCast = true, noRecv = true)
            }
            own.forEach { val p = starAt(it); glow(p, 0xffd15c, fade, 3.4f, 2); glow(p, 0xffffff, fade, 1.1f, 1) }
            shooting(s)?.let { (from, to, part) ->
                for (i in 0 until 9) {
                    val k = part - i * .035f
                    if (k in 0f..1f) glow(starAt(from.first + (to.first - from.first) * k to from.second + (to.second - from.second) * k), 0xffffff, fade * (1f - i / 9f), 2.2f - i * .2f, 1)
                }
            }
            if (data.answeredToday) {
                val p = starAt(20f to 56f)
                glow(p, 0xffffff, fade, 4.4f + if (reduced) 0f else sin(t * 4f), 2)
                label(starAt(20f to 59.5f), "Today", 0xffffff, fade)
            }
        }
    }

    /** A thin rod from [a] to [b] that keeps its place far away. */
    private fun along(a: V3, b: V3, r: Float): Mat {
        val d = b - a
        val l = d.length.coerceAtLeast(1e-4f)
        return M(null, a.x, a.y, a.z, kotlin.math.acos(clamp(d.y / l, -1f, 1f)), kotlin.math.atan2(d.x, d.z), 0f, r, l, r)
    }

    private fun Stage.label(at: V3, text: String, colour: Int, alpha: Float) {
        if (alpha < .5f) return
        val c = camera
        val m = floatArrayOf(c.right.x, c.right.y, c.right.z, 0f, c.up.x, c.up.y, c.up.z, 0f, -c.forward.x, -c.forward.y, -c.forward.z, 0f, at.x, at.y, at.z, 1f)
        picture(m, "star|$text|$colour", 16f, 3f, em = 1f, pxWidth = 512, pxHeight = 96) {
            val name = if (text.length > 24) text.take(23) + "…" else text
            this.text(name, width / 2, 62f, 46f, argb(colour), Face.SANS_BOLD, Align.CENTER)
        }
    }

    override fun shown(s: Stage, previous: WorldScene?) {
        val before = previous as? SkyScene
        if (before == null) { if (lookingUp) up(s) else s.camera.aim(pose); return }
        if (before.lookingUp != lookingUp) { if (lookingUp) up(s) else s.camera.aim(pose) }
        else {
            shownAt = before.shownAt
            if (lookingUp && before.data.selected != data.selected) aimAtTheme(s)
        }
    }

    private fun up(s: Stage) {
        shownAt = s.t
        s.bubble = null
        aimAtTheme(s)
    }

    private fun aimAtTheme(s: Stage) {
        val camera = s.camera
        camera.ty.t = 1.15f
        val figure = figures.getOrNull(data.selected)?.takeIf { data.selected < themes.size }
        if (figure == null) { camera.pitch.t = -.68f; camera.fov.t = 1.24f; camera.yaw.t = 0f; return }
        val az = figure.stars.map { it.first }.average().toFloat(); val el = figure.stars.map { it.second }.average().toFloat()
        camera.yaw.t = -az * PI / 180; camera.pitch.t = -(el - 8) * PI / 180; camera.fov.t = .9f
    }

    override fun update(s: Stage, dt: Float) {
        // spray from the foot of the falls, and from the elephant's trunk
        if (s.rnd() < dt * 26f) s.emit(v(s.rnd(-7f, 7f), -2.6f, -12f + s.rnd(-.5f, .8f)), v(s.rnd(-.1f, .3f), s.rnd(.8f, 1.8f), s.rnd(0f, .5f)), -.15f, 3.4f, 0xf2fbff, s.rnd(.4f, .9f), 0)
        val since = s.since("spray") ?: return
        if (since < 1.8f && since > .4f && s.rnd() < dt * 60f) s.emit(v(1.6f, 2.5f, -.6f), v(s.rnd(-1.6f, -.4f), s.rnd(1f, 2.4f), s.rnd(.3f, 1.4f)), -4.5f, .9f, 0x8fd3ff, .14f, 1)
    }

    override fun act(s: Stage, action: String) {
        if (!lookingUp && action != "spray") return
        when (action) {
            "draw" -> {
                s.setToy("own", ArrayList<Pair<Float, Float>>())
                s.say("Drag across the sky. It’s yours to name.", s.starAt(0f to 30f), 3f)
            }
            // For anyone who can't drag: stars go up along a gentle curve.
            "star" -> {
                val n = drawingStars(s)?.size ?: return
                place(s, -20f + n * 5.5f to 46f + sin(n * 1.3f) * 9f)
                keep(s)
            }
            "draw-done" -> { keep(s); s.setToy("own", null) }
            "catch" -> {
                val (from, to, part) = shooting(s) ?: return
                caught(s, from.first + (to.first - from.first) * part to from.second + (to.second - from.second) * part)
            }
        }
        if (action == "spray") { s.hit("spray"); s.say("Pffffshhh!", v(2.35f, 2.7f, -1.2f)) }
    }

    override fun hits(s: Stage): List<Hit> {
        if (lookingUp) return themes.indices.flatMap { index ->
            val figure = figures[index]
            figure.stars.take(themes[index].count.coerceIn(1, figure.stars.size)).map { Hit(s.starAt(it), WorldTap(WorldTap.Kind.STAR, index.toString()), 34f) }
        }
        return listOf(
            Hit(v(2.35f, 1.4f, -.9f), id = "spray", says = listOf("Pffffshhh!", "Now you look like the falls too.")),
            Hit(v(0f, .8f, -12f), id = "falls", says = listOf("Hear that roar?")),
            Hit(v(-2.7f, .9f, .2f), WorldTap(WorldTap.Kind.STAR, "up"), 44f)
        )
    }

    private companion object {
        const val EVERY = 9f
        const val LASTS = 2.2f
    }
}
