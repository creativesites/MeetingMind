package com.craftflowtechnologies.meetingmind.feature.world.scene.circles

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.canoe
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.kit.cloud
import com.craftflowtechnologies.meetingmind.feature.world.kit.clouds
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap

/** Your circles from above: an island each. A tap goes there. The list below holds them all. */
class SeaScene(private val data: SeaData) : WorldScene() {
    override val key = "circles-sea"
    override val pose: Pose get() = spots().getOrNull(data.selected)
        ?.let { (x, z) -> Pose(tx = x * .7f, ty = .5f, tz = z * .7f, dist = 12.5f, pitch = .85f) }
        ?: Pose(tz = .2f, dist = 17.5f, pitch = 1.02f)
    override val shift: Float? get() = if (data.window) .72f else null
    override val turn = .5f
    override val fog = 70f to 110f
    override val tilt = .5f
    override val shadowSize = 7f
    override val hasCompanion = false
    private val isles = data.circles.take(MAX_ISLES)
    override val description = if (data.circles.isEmpty()) "An open sea, waiting for your first circle."
    else "Your circles as islands: " + data.circles.joinToString { it.name + if (it.unread > 0) " (${it.unread} new)" else "" }

    private fun spots(): List<Pair<Float, Float>> = if (isles.size == 1) listOf(0f to 0f) else SPOTS.take(isles.size)

    override fun build(s: Stage) = with(s) {
        D(Shapes.disc, M(null, 0f, -.05f, 0f, sx = 60f, sy = 1f, sz = 60f), 0x4fb0d4, rim = 0f, gloss = .7f, em = .08f, noCast = true)
        for (i in 0 until 90) D(Shapes.disc, M(null, rnd(-7f, 7f), -.04f + i * .0001f, rnd(-9f, 9f), sx = rnd(.12f, .5f), sy = 1f, sz = .025f), 0xbfeaf6, em = .4f, noCast = true)
    }

    override fun shown(s: Stage, previous: WorldScene?) {
        if (previous != null) s.camera.aim(pose)
    }

    override fun draw(s: Stage) = with(s) {
        spots().getOrNull(data.selected)?.let { (x, z) ->
            D(Shapes.ring, M(null, x, .02f, z, PI / 2, 0f, 0f, 1.45f, 1.45f, .5f), 0xffd15c, em = 1f, noCast = true)
        }
        spots().forEachIndexed { i, (x, z) -> isle(x, z, isles[i].kind, spring("isle-${isles[i].id}", 1f, from = .2f), s.jump("isle-${isles[i].id}")) }
        if (isles.isEmpty()) isle(0f, 0f, CircleKind.GENERAL, 1f, 0f)
        clouds()
        val a = if (reduced) .6f else t * .09f
        canoe(cos(a) * 3.6f, .02f, sin(a) * 4.8f, -a + PI / 2, 0xc0533d)
        cloud(M(null, -4.6f + if (reduced) 0f else sin(t * .2f) * .3f, 1.2f, 4.6f, sx = .55f))
    }

    private fun Draw.isle(x: Float, z: Float, kind: CircleKind, grown: Float, hop: Float) {
        val base = M(null, x, hop, z, 0f, 0f, 0f, grown)
        D(Shapes.disc, M(base, 0f, .06f, 0f, sx = 1.22f), 0xefdca4, rim = 0f)
        D(ISLE, M(base, 0f, .3f, 0f, sx = 1.02f, sy = .55f, sz = 1.02f), 0xc08a5c, rim = .3f)
        D(Shapes.disc, M(base, 0f, .305f, 0f, sx = 1.02f), if (kind == CircleKind.FAITH) 0x9cbf55 else 0x86bd55, rim = .05f)
        fun leafy(px: Float, pz: Float, r: Float, c: IntArray) {
            D(Shapes.cylinder, M(base, px, .3f, pz, sx = .06f, sy = .4f, sz = .06f), 0x70492c)
            canopy(x + px * grown, hop + (.3f + .5f) * grown, z + pz * grown, r * grown, c, 26, .85f, .08f)
        }
        when (kind) {
            CircleKind.FAITH -> {
                D(Shapes.box, M(base, .2f, .55f, -.15f, sx = .3f, sy = .26f, sz = .24f), 0xfbe3bd)
                D(Shapes.cone, M(base, .2f, .8f, -.15f, 0f, PI / 4, 0f, .48f, .34f, .42f), 0xc0604a)
                D(Shapes.box, M(base, .2f, 1.22f, -.15f, sx = .02f, sy = .12f, sz = .02f), 0xf2bc55)
                D(Shapes.cone, M(base, -.4f, .3f, .3f, sx = .12f, sy = .34f, sz = .12f), 0xff9a3c, em = 1f)
                leafy(-.45f, -.4f, .34f, intArrayOf(0x3d823f, 0x5ca94c))
            }
            CircleKind.LEARNING -> {
                for ((i, c) in intArrayOf(0xc0604a, 0x5a86b0, 0xf2c94c).withIndex()) D(Shapes.box, M(base, .3f, .36f + i * .13f, .15f, 0f, i * .4f, 0f, .3f, .065f, .22f), c)
                leafy(-.35f, -.25f, .45f, intArrayOf(0x6a58c4, 0x8f7fe0))
                leafy(.35f, -.5f, .28f, intArrayOf(0x4a9446, 0x5ca94c))
            }
            CircleKind.WORK -> {
                D(Shapes.cylinder, M(base, .25f, .3f, -.2f, sx = .17f, sy = .85f, sz = .17f), 0xf7f4ea)
                D(Shapes.cylinder, M(base, .25f, .62f, -.2f, sx = .18f, sy = .17f, sz = .18f), 0xd9534a)
                D(Shapes.cylinder, M(base, .25f, 1.15f, -.2f, sx = .13f, sy = .16f, sz = .13f), 0xffe9a0, em = .9f)
                D(Shapes.cone, M(base, .25f, 1.31f, -.2f, sx = .19f, sy = .18f, sz = .19f), 0x2f5573)
                D(Shapes.box, M(base, -.3f, .38f, .25f, 0f, .3f, 0f, .3f, .08f, .22f), 0x2f5573)
            }
            CircleKind.GENERAL -> {
                D(Shapes.box, M(base, .2f, .52f, -.1f, sx = .34f, sy = .23f, sz = .26f), 0xf6d9a6)
                D(Shapes.cone, M(base, .2f, .74f, -.1f, 0f, PI / 4, 0f, .53f, .33f, .45f), 0xd9704e)
                leafy(-.45f, -.2f, .36f, intArrayOf(0xe48fb0, 0xf3b6cc))
            }
        }
        for (k in 0 until 9) {
            val a = k / 9f * TAU + 1f
            D(Shapes.pebble, M(base, cos(a) * .82f, .33f, sin(a) * .82f, 0f, a, 0f, .07f), FLECKS[k % FLECKS.size], em = .3f)
        }
    }

    /** The names, as little cards facing the camera. */
    override fun overlay(s: Stage) {
        val camera = s.camera
        spots().forEachIndexed { i, (x, z) ->
            val item = isles[i]
            val at = v(x, .45f, z + 1.05f) - camera.forward * 1.6f
            val distance = (at - camera.eye).length
            val h = distance * kotlin.math.tan(camera.fov.x / 2) * 2 * .03f
            val facing = floatArrayOf(
                camera.right.x, camera.right.y, camera.right.z, 0f,
                camera.up.x, camera.up.y, camera.up.z, 0f,
                -camera.forward.x, -camera.forward.y, -camera.forward.z, 0f,
                at.x, at.y, at.z, 1f
            )
            val name = if (item.name.length > 18) item.name.take(17).trimEnd() + "…" else item.name
            val label = if (item.unread > 0) "$name · ${if (item.unread > 99) "99+" else item.unread}" else name
            val fresh = item.unread > 0
            s.picture(facing, "isle|$label|$fresh", h * 6f, h, em = 1f, pxWidth = 384, pxHeight = 64) {
                val wide = minOf(width - 4f, measure(label, 30f, Face.SANS_BOLD) + 40f)
                roundRect((width - wide) / 2, 6f, wide, 54f, 27f, argb(if (fresh) 0xe0a93a else 0x28461e, if (fresh) 1f else .35f))
                roundRect((width - wide) / 2, 2f, wide, 52f, 26f, argb(if (fresh) 0xffd15c else 0xfffdf6))
                text(label, width / 2, 38f, minOf(30f, 30f * (wide - 20f) / maxOf(1f, measure(label, 30f, Face.SANS_BOLD))), argb(0x2a1f0e), Face.SANS_BOLD)
            }
        }
    }

    override fun hits(s: Stage): List<Hit> = spots().flatMapIndexed { i, (x, z) ->
        val tap = WorldTap(WorldTap.Kind.CIRCLE, isles[i].id)
        listOf(Hit(v(x, .6f, z), tap, 46f, "isle-${isles[i].id}"), Hit(v(x, .45f, z + 1.05f), tap, 36f))
    }

    companion object {
        const val MAX_ISLES = 6
        private val SPOTS = listOf(-1.45f to -1.5f, 1.5f to -.9f, -1.5f to 1.1f, 1.45f to 1.7f, 1.35f to -3.6f, -1.55f to -4f)
        private val FLECKS = intArrayOf(0xffd23c, 0xff8fb3, 0xffffff)
        private val ISLE = Shapes.lathe(listOf(.02f to -1f, .55f to -.8f, .86f to -.45f, .97f to -.15f, 1f to 0f), 30)
    }
}
