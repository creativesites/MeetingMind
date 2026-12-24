package com.craftflowtechnologies.meetingmind.feature.world.scene.faith

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap

/** One window of the church: a sermon. [panes] are its service from first to last, as colour and share. */
data class ChurchWindow(val id: String, val title: String, val seed: Int, val panes: List<Pair<Int, Float>> = emptyList())

/**
 * Inside the church: a nave, pews, the table with its candles, and a stained-glass window for each
 * of the latest sermons. The glass above is coloured from the sermon; the band along its foot is the
 * service as it went. A tap on a window opens that sermon.
 */
class ChurchScene(private val windows: List<ChurchWindow>) : WorldScene() {
    override val key = "faith_church"
    override val pose = Pose(ty = 1.7f, tz = -1.6f, dist = 10.6f, pitch = .17f)
    override val turn = .35f
    override val fog = 40f to 70f
    override val tilt = .4f
    override val hasCompanion = false
    override val fixedTime: DayTime? = null
    override val description = if (windows.isEmpty()) "Inside a quiet church with plain windows"
        else "Inside a church with a window for each of ${windows.size} sermons"

    private val glass = intArrayOf(0x5b54a0, 0x3b6fb6, 0x2f8f6b, 0xd9a52b, 0xc0413b, 0x7b4f9a, 0x49a6b8, 0xd96a3b)

    /** Windows alternate left and right, nearest first, and step inward so none hides the one behind. */
    private fun spot(i: Int): Triple<Float, Float, Float> {
        val side = if (i % 2 == 0) -1f else 1f
        val row = i / 2
        return Triple(side * (1.88f - row * .3f), 1.75f + row * .2f, -1.3f - row * 1.35f)
    }

    override fun build(s: Stage) = with(s) {
        D(Shapes.box, M(null, 0f, -.1f, -1.5f, sx = 4.2f, sy = .1f, sz = 6f), 0xb8a58c, rim = .05f)
        D(Shapes.box, M(null, 0f, .01f, -1.2f, sx = .55f, sy = .01f, sz = 4.6f), 0x9a3b3b, rim = 0f)
        for (side in floatArrayOf(-1f, 1f)) {
            D(Shapes.box, M(null, side * 2.75f, 3.2f, -1.8f, sx = .14f, sy = 3.3f, sz = 5.6f), 0xd8d2c4, rim = .1f)
            for (k in 0 until 5) D(Shapes.cylinder, M(null, side * 2.55f, 0f, .2f - k * 1.45f, sx = .11f, sy = 5.2f, sz = .12f), 0xcfc4ae)
            for (k in 0 until 5) {
                val z = 1.1f - k * .95f
                D(Shapes.box, M(null, side * 1.25f, .42f, z, sx = .75f, sy = .05f, sz = .2f), 0x8a5a36)
                D(Shapes.box, M(null, side * 1.25f, .7f, z + .2f, sx = .75f, sy = .24f, sz = .04f), 0x7a4c2e)
                for (leg in floatArrayOf(-.68f, .68f)) D(Shapes.box, M(null, side * 1.25f + leg, .2f, z, sx = .04f, sy = .22f, sz = .16f), 0x6e4329)
            }
        }
        D(Shapes.box, M(null, 0f, 3.3f, -7.2f, sx = 2.9f, sy = 3.4f, sz = .15f), 0xddd6c8, rim = .1f)
        // Arches and a blue roof, so the church is a room and not a yard.
        for (k in 0 until 5) {
            val z = .2f - k * 1.45f
            for (n in 0..12) {
                val a = PI * n / 12f
                D(Shapes.box, M(null, cos(a) * 2.55f, 5.2f + sin(a) * 1.15f, z, 0f, 0f, a + PI / 2f, .36f, .09f, .1f), 0xcfc4ae)
            }
        }
        for (n in 0..10) {
            val a = PI * n / 10f
            D(Shapes.box, M(null, cos(a) * 2.75f, 5.3f + sin(a) * 1.3f, -2.6f, 0f, 0f, a + PI / 2f, .47f, .05f, 4.9f), 0x2c3a6e, rim = .05f)
        }
        D(Shapes.box, M(null, 0f, 6.9f, -7.3f, sx = 2.9f, sy = .9f, sz = .12f), 0x2c3a6e, rim = .05f)
        D(Shapes.box, M(null, 0f, .18f, -5.9f, sx = 2.2f, sy = .2f, sz = 1.1f), 0xa89478)
        D(Shapes.box, M(null, 0f, .78f, -6.1f, sx = .8f, sy = .4f, sz = .34f), 0xf2ead8)
        D(Shapes.box, M(null, 0f, .8f, -5.74f, sx = .18f, sy = .36f, sz = .02f), 0x9a3b3b)
        D(Shapes.box, M(null, 0f, 1.6f, -6.2f, sx = .035f, sy = .4f, sz = .035f), 0xd9a52b, em = .3f)
        D(Shapes.box, M(null, 0f, 1.75f, -6.2f, sx = .22f, sy = .035f, sz = .035f), 0xd9a52b, em = .3f)
    }

    override fun draw(s: Stage) = with(s) {
        for (x in floatArrayOf(-.62f, -.4f, .4f, .62f)) {
            D(Shapes.cylinder, M(null, x, 1.18f, -6f, sx = .035f, sy = .34f, sz = .035f), 0xfff6e2)
            D(Shapes.cone, M(null, x, 1.52f, -6f, sx = .03f, sy = .09f + sin(tm * 9f + x * 7f) * .012f, sz = .03f), 0xffc66a, em = 1f)
            glow(v(x, 1.58f, -6f), 0xffcf6a, .4f, .45f)
        }
        // The round window: twelve petals of glass above the table.
        for (i in 0 until 12) {
            val a = i / 12f * TAU
            D(Shapes.sphere, M(null, cos(a) * .55f, 3f + sin(a) * .55f, -7f, 0f, 0f, a, .26f, .11f, .05f), glass[i % glass.size], em = .75f)
        }
        D(Shapes.sphere, M(null, 0f, 3f, -7f, sx = .2f, sy = .2f, sz = .06f), 0xffe9a8, em = .9f)
        glow(v(0f, 3f, -6.9f), 0xffe0a0, .25f, 2.2f)
        for (i in 0 until maxOf(windows.size, SHOWN_PLAIN).coerceAtMost(SHOWN)) window(i, windows.getOrNull(i))
    }

    private fun Stage.window(i: Int, w: ChurchWindow?) {
        val (x, y, z) = spot(i)
        val face = if (x < 0) .5f else -.5f
        val m = M(null, x, y + jump("window$i"), z, 0f, face, 0f, .78f, .78f, .78f)
        D(Shapes.box, M(m, 0f, 0f, -.03f, sx = .56f, sy = .98f, sz = .03f), 0x3a2f28)
        for (col in 0 until 3) for (row in 0 until 4) {
            val colour = if (w == null) (if ((col + row) % 2 == 0) 0x9fb4c4 else 0xb6c6d0) else glass[(w.seed + col * 2 + row * 3 + col * row).mod(glass.size)]
            D(Shapes.box, M(m, (col - 1) * .34f, -.32f + row * .36f, .02f, sx = .15f, sy = .16f, sz = .015f), colour, em = if (w == null) .25f else .65f)
        }
        D(Shapes.cylinder, M(m, 0f, .96f, 0f, PI / 2f, 0f, 0f, .56f, .03f, .42f), 0x3a2f28)
        D(Shapes.sphere, M(m, 0f, 1.04f, .03f, sx = .2f, sy = .2f, sz = .02f), if (w == null) 0xb6c6d0 else glass[w.seed.mod(glass.size)], em = .7f)
        // The service along the foot, first part on the left.
        var at = -.5f
        w?.panes?.forEach { (colour, share) ->
            val width = share.coerceIn(0f, 1f)
            if (width > .005f) D(Shapes.box, M(m, at + width / 2f, -.72f, .025f, sx = width / 2f, sy = .08f, sz = .015f), colour, em = .7f)
            at += width
        }
        if (w != null) {
            // Only the nearest four are named: farther titles would hide behind the windows in front.
            if (i < 4) board(null, x, y - .92f, z + .12f, .86f, .2f, listOf(Line(if (w.title.length > 16) w.title.take(15).trimEnd() + "…" else w.title, 72f)), bg = 0xfff4d8, ry = face)
            glow(v(x, y, z + .1f), glass[w.seed.mod(glass.size)], .22f, 1.1f)
        }
    }

    override fun hits(s: Stage) = windows.take(SHOWN).mapIndexed { i, w ->
        val (x, y, z) = spot(i)
        Hit(v(x, y, z), WorldTap(WorldTap.Kind.WINDOW, w.id), 40f, id = "window$i")
    }

    companion object {
        /** The most sermons with a window in the world; the list holds them all. */
        const val SHOWN = 8
        private const val SHOWN_PLAIN = 6
    }
}
