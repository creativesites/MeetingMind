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
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling

/** The kinds of station a devotional walk has, each with its own thing beside the path. */
enum class WalkStop(val title: String) { SCRIPTURE("Scripture"), REFLECTION("Reflection"), TODAY("Today"), PRAYER("Prayer"), WORD("A word") }

/**
 * A devotional as a short walk. The station being read is nearest; those still ahead wait up the
 * path. The words themselves are on the card, never painted into the world.
 */
class WalkScene(private val stops: List<WalkStop>, private val at: Int) : WorldScene() {
    override val key = "faith_walk"
    override val pose = Pose(ty = 1f, tz = -1.4f, dist = 10.2f, pitch = .36f)
    override val turn = .4f
    override val description = "A path with a station for each part of today's devotional, at " +
        (stops.getOrNull(at)?.title ?: "the start")

    override val ground = Ground(
        height = rolling(.6f, 8f),
        colour = earth(0x8dbb52, 0xa6cb5f, path = { x, z -> 1f - kotlin.math.abs(x - .5f * sin(z * .8f)) * 1.3f }),
        grass = intArrayOf(0x6fa33e, 0xc7e27a),
        hills = intArrayOf(0x6f9f72, 0x7d93a8, 0xa99bc4)
    )

    override fun build(s: Stage) = with(s) {
        tree(Tree.BLOSSOM, -4.4f, -4f, 1.15f); tree(Tree.OAK, 4.5f, -4.6f, 1.1f); tree(Tree.VIOLET, 4.6f, -.6f, .8f); tree(Tree.FRUIT, -4.4f, -.2f, .8f)
        border(-3f, 1.8f, .7f, 1f, 18, listOf(Bloom.DAISY, Bloom.LAVENDER, Bloom.GOLD))
        border(3f, 1.8f, .7f, 1f, 18, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.BLUE))
    }

    /** Station [i] counted from where the person is: here, then alternately up the path. */
    private fun spot(ahead: Int): Pair<Float, Float> =
        if (ahead == 0) .0f to -.9f else (if (ahead % 2 == 0) -1.5f else 1.5f) to -.9f - ahead * 1.25f

    override fun draw(s: Stage) = with(s) {
        for (i in at until stops.size) {
            val (x, z) = spot(i - at)
            station(stops[i], x, z, jump("stop$i"))
            board(null, x, 1.75f, z, .9f, .26f, listOf(Line(stops[i].title, 80f)), bg = if (i == at) 0xffd15c else 0xfff4d8)
        }
        val (x, z) = spot(0)
        glow(v(x, .2f, z + .3f), 0xffe08a, .4f, 1.6f)
    }

    private fun Stage.station(stop: WalkStop, x: Float, z: Float, hop: Float) {
        when (stop) {
            WalkStop.SCRIPTURE -> { // an open book on a stand
                D(Shapes.cylinder, M(null, x, 0f, z, sx = .1f, sy = .8f, sz = .1f), 0x7a4e2c)
                for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, x + side * .24f, .9f + hop, z, -.5f, 0f, side * .16f, .23f, .03f, .3f), 0xfffaf0, em = .3f)
            }
            WalkStop.REFLECTION -> { // a bench
                D(Shapes.box, M(null, x, .42f + hop, z, sx = .7f, sy = .05f, sz = .2f), 0x8a5a36)
                D(Shapes.box, M(null, x, .72f + hop, z - .2f, sx = .7f, sy = .18f, sz = .04f), 0x7a4c2e)
                for (leg in floatArrayOf(-.6f, .6f)) D(Shapes.box, M(null, x + leg, .2f, z, sx = .05f, sy = .2f, sz = .16f), 0x6e4329)
            }
            WalkStop.TODAY -> { // a signpost pointing on
                D(Shapes.cylinder, M(null, x, 0f, z, sx = .07f, sy = 1.25f, sz = .07f), 0x7a4e2c)
                D(Shapes.box, M(null, x + .22f, 1.08f + hop, z, sx = .34f, sy = .13f, sz = .04f), 0xc98a4a)
                D(Shapes.box, M(null, x - .18f, .76f + hop, z, sx = .28f, sy = .11f, sz = .04f), 0xa86f3a)
            }
            WalkStop.PRAYER -> for (k in 0 until 5) { // a ring of candles
                val a = PI * 2f * k / 5f
                val cx = x + cos(a) * .42f; val cz = z + sin(a) * .28f
                D(Shapes.cylinder, M(null, cx, 0f, cz, sx = .06f, sy = .34f, sz = .06f), 0xfff6e2)
                D(Shapes.cone, M(null, cx, .34f + hop, cz, sx = .045f, sy = .13f + sin(tm * 8f + k) * .015f, sz = .045f), 0xffc66a, em = 1f)
                glow(v(cx, .44f, cz), 0xffcf6a, .4f, .4f)
            }
            WalkStop.WORD -> { // a standing stone
                D(Shapes.puff, M(null, x, .5f + hop, z, sx = .42f, sy = .62f, sz = .26f), 0xb9b4c4)
                D(Shapes.sphere, M(null, x, .72f + hop, z + .25f, sx = .08f, sy = .08f, sz = .03f), 0xffe08a, em = .9f)
            }
        }
    }

    override fun hits(s: Stage) = (at until stops.size).map { i ->
        val (x, z) = spot(i - at)
        Hit(v(x, .7f, z), WorldTap(WorldTap.Kind.PAGE, i.toString()), 56f, id = "stop$i")
    }
}
