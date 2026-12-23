package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.lerp
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.kit.cloud
import com.craftflowtechnologies.meetingmind.feature.world.kit.clouds
import com.craftflowtechnologies.meetingmind.feature.world.kit.crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.rock
import com.craftflowtechnologies.meetingmind.feature.world.kit.rose
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.KeepsakesScene
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** The island of Personal: every place at a glance. A tap goes there. */
class MapScene(private val data: MapData) : WorldScene() {
    override val key = "map"
    override val pose = Pose(tz = .2f, dist = 19.6f, pitch = 1.02f)
    override val turn = .5f
    override val fog = 70f to 110f
    override val tilt = .5f
    override val shadowSize = 7f
    override val fixedTime: DayTime? = null
    override val hasCompanion = false
    override val description = "The island of your places: " + PlaceId.entries.joinToString { it.title }

    override fun build(s: Stage) = with(s) {
        val grass = 0x8dbf55
        val sand = 0xefdca4
        val water = 0x5fc0e0
        D(Shapes.disc, M(null, 0f, .45f, 0f, sx = 4.4f, sy = 1f, sz = 5.6f), grass, rim = .05f)
        D(ISLE, M(null, 0f, .45f, 0f, sx = 4.4f, sy = 2.6f, sz = 5.6f), 0xc08a5c, rim = .35f)
        D(Shapes.disc, M(null, 0f, .3f, 0f, sx = 4.68f, sy = 1f, sz = 5.9f), sand, rim = 0f)
        for (i in 0 until 34) {
            val a = i / 34f * TAU; val k = rnd(.9f, 1.06f)
            val x = cos(a) * 4.3f * k; val z = sin(a) * 5.45f * k; val r = rnd(.3f, .62f)
            D(Shapes.disc, M(null, x, .447f, z, sx = r), grass, rim = .05f)
            D(Shapes.disc, M(null, x, .301f + i * .0001f, z, sx = r + .24f), sand, rim = 0f)
            D(ISLE, M(null, x, .447f, z, 0f, i.toFloat(), 0f, r, rnd(.7f, 1.5f), r), 0xb57f54, rim = .35f)
            if (i % 3 == 0) rock(x * 1.13f, z * 1.12f, rnd(.1f, .22f), -1.3f, 0xa89c8e)
        }
        val patches = intArrayOf(0x9cc95e, 0x80b34c, 0xa9cf66)
        for (i in 0 until 46) {
            val a = rnd(0f, TAU); val r = sqrt(rnd())
            D(Shapes.disc, M(null, cos(a) * r * 3.6f, .452f + i * .0001f, sin(a) * r * 4.7f, sx = rnd(.3f, .8f), sy = 1f, sz = rnd(.25f, .6f)), patches[(rnd() * 3).toInt().coerceIn(0, 2)], rim = 0f, noCast = true)
        }
        for (i in 1 until RIVER.size) {
            val (ax, az) = RIVER[i - 1]; val (bx, bz) = RIVER[i]
            for (k in 0 until 6) {
                val u = k / 6f
                D(Shapes.disc, M(null, lerp(ax, bx, u), .462f + i * .001f + k * .0001f, lerp(az, bz, u), sx = .2f + i * .012f), water, em = .35f, gloss = 1f, noCast = true)
            }
        }
        D(Shapes.disc, M(null, .1f, .475f, 4.35f, sx = 1.05f, sy = 1f, sz = .62f), water, em = .35f, gloss = 1f, noCast = true)
        val places = PlaceId.entries
        for (i in places.indices) {
            val (ax, az) = SPOT.getValue(places[i]); val (bx, bz) = SPOT.getValue(places[(i + 1) % places.size])
            val n = maxOf(2, (hypot(bx - ax, bz - az) / .2f).toInt())
            for (k in 1 until n)
                D(Shapes.pebble, M(null, lerp(ax, bx, k.toFloat() / n) + sin(k.toFloat()) * .04f, .47f, lerp(az, bz, k.toFloat() / n) + cos(k * 2f) * .04f, 0f, k.toFloat(), 0f, .075f, .02f, .065f), 0xf1dfb4, em = .2f, noCast = true)
        }
        val greens = arrayOf(intArrayOf(0x4a9446, 0x5ca94c), intArrayOf(0x3d823f, 0x4a9446), intArrayOf(0x6db556, 0x86c45c))
        val petals = intArrayOf(0xffd23c, 0xff8fb3, 0xffffff)
        for (i in 0 until 260) {
            val a = rnd(0f, TAU); val r = sqrt(rnd()); val x = cos(a) * r * 4.1f; val z = sin(a) * r * 5.2f
            if (SPOT.values.any { hypot(x - it.first, z - it.second) < .75f } || RIVER.any { hypot(x - it.first, z - it.second) < .45f }) continue
            if (i % 4 == 0) D(Shapes.pebble, M(null, x, .47f, z, 0f, i.toFloat(), 0f, .07f), petals[(rnd() * 3).toInt().coerceIn(0, 2)], em = .3f)
            else {
                rod(null, v(x, .45f, z), v(x, .6f, z), .025f, 0x70492c)
                canopy(x, .72f, z, rnd(.13f, .24f), greens[(rnd() * 3).toInt().coerceIn(0, 2)], 14, .95f, .05f)
            }
        }
        landmarks()
    }

    /** A small thing at each spot, so a place is known before its name is read. */
    private fun Draw.landmarks() {
        fun at(id: PlaceId, draw: (Float, Float) -> Unit) { val (x, z) = SPOT.getValue(id); draw(x, z) }
        at(PlaceId.GARDEN) { x, z ->
            D(Shapes.arc, M(null, x, .75f, z - .25f, sx = .42f, sy = .5f, sz = .42f), 0xf7f1e2)
            for (i in 0 until 9) { val a = i / 8f * PI; rose(x + cos(a) * .42f, .75f + sin(a) * .5f, z - .2f, v(0f, .5f, 1f).normalized(), if (i % 2 != 0) 0xff5f86 else 0xffb3c8) }
            val flowers = intArrayOf(0xffd23c, 0xff5d6c, 0xb99aff, 0xffffff)
            for (i in 0 until 16) { val a = i / 16f * TAU; ball(null, x + cos(a) * .6f, .5f, z + sin(a) * .45f, .07f, .07f, .07f, flowers[i % 4], em = .25f) }
            D(Shapes.disc, M(null, x + .15f, .49f, z + .15f, sx = .24f), 0x5fc0e0, em = .35f)
        }
        at(PlaceId.JOURNAL) { x, z ->
            rod(null, v(x, .45f, z), v(x, 1.15f, z), .12f, 0x7a5238)
            canopy(x, 1.45f, z, .6f, intArrayOf(0x3d823f, 0x5ca94c), 90, .7f, .07f)
            D(Shapes.box, M(null, x + .1f, .56f, z + .5f, 0f, .3f, 0f, .2f, .05f, .15f), 0x8a3f5a)
        }
        at(PlaceId.SEEDS) { x, z ->
            D(Shapes.cylinder, M(null, x + .25f, .45f, z - .2f, sx = .28f, sy = .45f, sz = .28f), 0xb98a55)
            D(Shapes.cone, M(null, x + .25f, .82f, z - .2f, sx = .42f, sy = .4f, sz = .42f), 0xc9a45a)
            for (i in 0 until 8) crop(Crop.SUNFLOWER, x - .5f + (i % 4) * .22f, .45f, z + .2f + if (i > 3) .22f else 0f, .42f)
        }
        at(PlaceId.PRACTICES) { x, z ->
            val crops = intArrayOf(0x86c955, 0xef4634, 0xffd23c)
            for (a in floatArrayOf(-.3f, .3f)) for (b in floatArrayOf(-.22f, .22f)) {
                D(Shapes.box, M(null, x + a, .5f, z + b, sx = .24f, sy = .06f, sz = .16f), 0xa9744a)
                floatArrayOf(-.12f, .02f, .14f).forEachIndexed { i, c -> ball(null, x + a + c, .6f, z + b, .065f, .065f, .065f, crops[i]) }
            }
        }
        at(PlaceId.RITUALS) { x, z ->
            for (i in 0 until 6) { val a = i / 6f * TAU; D(Shapes.pebble, M(null, x + cos(a) * .2f, .49f, z - .1f + sin(a) * .2f, sx = .08f), 0xa9a49a) }
            D(Shapes.cone, M(null, x, .47f, z - .1f, sx = .14f, sy = .42f, sz = .14f), 0xff9a3c, em = 1f)
            D(Shapes.cone, M(null, x - .6f, .45f, z - .2f, 0f, .4f, 0f, .34f, .5f, .34f), 0xe0785f)
        }
        at(PlaceId.JOURNEYS) { x, z ->
            D(Shapes.sphere, M(null, x + .1f, .55f, z + .15f, 0f, .5f, 0f, .52f, .11f, .17f), 0xa0522d)
            rod(null, v(x + .1f, .6f, z + .15f), v(x + .1f, 1.25f, z + .15f), .025f, 0x70492c)
            D(Shapes.box, M(null, x + .28f, .98f, z + .15f, sx = .17f, sy = .2f, sz = .012f), 0xfff4dc, em = .3f)
        }
        at(PlaceId.SKY) { x, z ->
            D(Shapes.pebble, M(null, x, .75f, z - .35f, 0f, .3f, 0f, .85f, .75f, .55f), 0x8d8490)
            D(Shapes.pebble, M(null, x + .6f, .6f, z - .3f, 0f, 1.3f, 0f, .45f, .45f, .4f), 0x9d949e)
            D(Shapes.box, M(null, x, .85f, z + .19f, -.12f, 0f, 0f, .14f, .42f, .03f), 0xe9f7ff, em = .9f)
            D(Shapes.dot, M(null, x - .25f, 1.75f, z - .2f, sx = .11f), 0xffe9ae, em = 1f)
            D(Shapes.cylinder, M(null, x + .55f, .95f, z - .2f, -.8f, .4f, 0f, .07f, .45f, .07f), 0xf2bc55, gloss = 1f)
        }
        at(PlaceId.KEEPSAKES) { x, z ->
            D(Shapes.pebble, M(null, x - .25f, .72f, z - .15f, 0f, .4f, 0f, .4f, .36f, .3f), 0xbda694)
            D(KeepsakesScene.POT, M(null, x + .15f, .45f, z + .15f, sx = .45f), 0xb5562f)
            D(KeepsakesScene.POT, M(null, x + .45f, .45f, z + .15f, sx = .45f), 0xc9744f)
        }
        at(PlaceId.PRIVACY) { x, z ->
            D(Shapes.box, M(null, x, .68f, z - .2f, sx = .32f, sy = .23f, sz = .24f), 0xfbe3bd)
            D(Shapes.cone, M(null, x, .9f, z - .2f, 0f, PI / 4, 0f, .5f, .34f, .44f), 0x5a86b0)
            D(Shapes.box, M(null, x, .58f, z + .045f, sx = .07f, sy = .13f, sz = .01f), 0xc0604a)
            for (i in -4..4) if (abs(i) > 1) D(Shapes.box, M(null, x + i * .13f, .56f, z + .3f, sx = .035f, sy = .11f, sz = .02f), 0xf7f1e2)
        }
    }

    override fun draw(s: Stage) = with(s) {
        clouds()
        listOf(floatArrayOf(-5.6f, .6f, -4f, .7f), floatArrayOf(5.8f, .2f, 1.5f, .8f), floatArrayOf(-5.2f, -.3f, 5.4f, .6f), floatArrayOf(4.6f, 1f, -6f, .55f)).forEach { (x, y, z, size) ->
            cloud(M(null, x + sin(t * .2f + z) * .25f, y, z, sx = size))
        }
        butterfly(0f, 1.4f, 1f, 1, 0xffb13c); butterfly(-2.4f, 1.7f, -.3f, 3, 0x8fb4ff)
        // "You are here"
        val (x, z) = SPOT.getValue(data.here)
        val y = 1.95f + if (reduced) 0f else abs(sin(t * 3)) * .14f
        D(Shapes.cone, M(null, x, y + .4f, z, PI, 0f, 0f, .17f, .32f, .17f), 0xe0452f, em = .4f)
        ball(null, x, y + .53f, z, .2f, .2f, .2f, 0xe0452f, gloss = .6f, em = .4f)
    }

    /** The names, as little cards facing the camera. */
    override fun overlay(s: Stage) {
        val camera = s.camera
        for (place in PlaceId.entries) {
            val (x, z) = SPOT.getValue(place)
            val at = v(x, .45f, z + .62f) - camera.forward * 1.6f
            val distance = (at - camera.eye).length
            val world = distance * kotlin.math.tan(camera.fov.x / 2) * 2
            val h = world * .03f
            val here = place == data.here
            val w = h * 4f
            val facing = floatArrayOf(
                camera.right.x, camera.right.y, camera.right.z, 0f,
                camera.up.x, camera.up.y, camera.up.z, 0f,
                -camera.forward.x, -camera.forward.y, -camera.forward.z, 0f,
                at.x, at.y, at.z, 1f
            )
            s.picture(facing, "label|${place.name}|$here", w, h, em = 1f, pxWidth = 256, pxHeight = 64) {
                val wide = measure(place.title, 32f, Face.SANS_BOLD) + 44f
                roundRect((width - wide) / 2, 6f, wide, 54f, 27f, argb(if (here) 0xe0a93a else 0x28461e, if (here) 1f else .35f))
                roundRect((width - wide) / 2, 2f, wide, 52f, 26f, argb(if (here) 0xffd15c else 0xfffdf6))
                text(place.title, width / 2, 39f, 32f, argb(0x2a1f0e), Face.SANS_BOLD)
            }
        }
    }

    override fun hits(s: Stage): List<Hit> = PlaceId.entries.flatMap { place ->
        val (x, z) = SPOT.getValue(place)
        val tap = WorldTap(WorldTap.Kind.PLACE, place.name)
        listOf(Hit(v(x, .8f, z), tap, 40f), Hit(v(x, .45f, z + .62f), tap, 36f))
    }

    companion object {
        /** Where each place stands on the island. */
        val SPOT = mapOf(
            PlaceId.GARDEN to (0f to .9f), PlaceId.JOURNAL to (-2.45f to -.35f), PlaceId.SEEDS to (2.55f to -.2f),
            PlaceId.PRACTICES to (2.25f to 2.75f), PlaceId.RITUALS to (-.05f to 3.95f), PlaceId.JOURNEYS to (-2.5f to 2.35f),
            PlaceId.SKY to (-1.6f to -3.15f), PlaceId.KEEPSAKES to (2f to -2.75f), PlaceId.PRIVACY to (.25f to -1.6f)
        )
        private val ISLE = Shapes.lathe(listOf(.02f to -1f, .34f to -.8f, .55f to -.5f, .86f to -.3f, .97f to -.1f, 1f to 0f), 44)
        private val RIVER = listOf(-1.6f to -2.5f, -1.1f to -1.5f, -1.35f to -.3f, -.95f to .7f, -1.6f to 1.7f, -2.5f to 2.6f, -3.7f to 3f)
    }
}
