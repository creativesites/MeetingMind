package com.craftflowtechnologies.meetingmind.feature.world.scene.faith

import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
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
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.board

/** One day on the road. [index] is the plan day, from 0; [reading] is what that day reads. */
data class TrailDay(val index: Int, val reading: String, val done: Boolean, val next: Boolean)

/** The days of a plan the road shows at once: a couple behind the next unread, the rest ahead. */
fun trailWindow(length: Int, next: Int?, shown: Int = TrailScene.SHOWN): IntRange {
    val first = ((next ?: length) - 2).coerceAtMost(length - shown).coerceAtLeast(0)
    return first until minOf(length, first + shown)
}

/**
 * A reading plan as a road: a lantern for each day, lit once read, with the next one to read marked
 * and a pair of gate posts where each week ends. A day not read is only a lantern not lit yet, never a miss.
 */
class TrailScene(private val days: List<TrailDay>, private val plan: String) : WorldScene() {
    override val key = "faith_trail"
    override val pose = Pose(ty = 1.1f, tz = -2.2f, dist = 11f, pitch = .46f)
    override val turn = .4f
    override val hasCompanion = false
    override val description = "A road with a lantern for each day of $plan, " + days.count { it.done } + " of those shown lit"

    override val ground = Ground(
        height = rolling(.6f, 8f),
        colour = earth(0x8dbb52, 0xa6cb5f, path = { x, z -> 1f - kotlin.math.abs(x - roadX(z)) * 1.3f }),
        grass = intArrayOf(0x6fa33e, 0xc7e27a),
        hills = intArrayOf(0x6f9f72, 0x7d93a8, 0xa99bc4)
    )

    private fun roadX(z: Float) = .85f * sin(z * .72f)

    /** Where day [i] of the shown ones stands: nearest first, on alternate sides of the road. */
    private fun spot(i: Int): Pair<Float, Float> {
        val z = 1.3f - i * .92f
        return roadX(z) + (if (i % 2 == 0) -.72f else .72f) to z
    }

    override fun build(s: Stage) = with(s) {
        tree(Tree.OAK, -4.6f, -4f, 1.1f); tree(Tree.BLOSSOM, 4.3f, -5f, 1.15f); tree(Tree.FRUIT, 3.9f, -.8f, .8f); tree(Tree.VIOLET, -4f, -.4f, .8f)
        border(-3f, 1.8f, .7f, 1f, 18, listOf(Bloom.DAISY, Bloom.LAVENDER, Bloom.GOLD))
        border(3f, 1.8f, .7f, 1f, 18, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.BLUE))
    }

    override fun draw(s: Stage) = with(s) {
        days.forEachIndexed { i, d ->
            val (x, z) = spot(i)
            val hop = jump("day${d.index}")
            rod(null, v(x, 0f, z), v(x, .62f, z), .035f, 0x6e4a2a)
            D(Shapes.puff, M(null, x, .78f + hop, z, sx = .15f, sy = .18f, sz = .15f), if (d.done) 0xffd98a else 0x9a93a8, em = if (d.done) .95f else .12f)
            D(Shapes.cone, M(null, x, .94f + hop, z, sx = .17f, sy = .11f, sz = .17f), 0x5a4632)
            if (d.done) glow(v(x, .78f, z), 0xffb347, .5f, .6f)
            board(null, x, 1.24f + hop, z, .62f, .24f, listOf(Line("Day ${d.index + 1}", 82f)), bg = if (d.next) 0xffd15c else 0xfff4d8)
            if (d.next) {
                D(Shapes.sphere, M(null, x, 1.62f + sin(tm * 2.2f) * .07f, z, sx = .09f, sy = .09f, sz = .09f), 0xffe08a, em = 1f)
                glow(v(x, .5f, z), 0xffe08a, .55f, 1.1f)
            }
            if ((d.index + 1) % 7 == 0) weekGate(z - .46f)
        }
    }

    /** Where a week ends: two stone posts with a gold cap, low enough to hide nothing behind them. */
    private fun Stage.weekGate(z: Float) {
        val cx = roadX(z)
        for (side in floatArrayOf(-1f, 1f)) {
            D(Shapes.cylinder, M(null, cx + side * 1.35f, 0f, z, sx = .12f, sy = .7f, sz = .12f), 0xd8ccb6)
            D(Shapes.sphere, M(null, cx + side * 1.35f, .8f, z, sx = .12f, sy = .12f, sz = .12f), 0xd9b46a, gloss = .6f)
        }
    }

    override fun hits(s: Stage) = days.mapIndexed { i, d ->
        val (x, z) = spot(i)
        Hit(v(x, .9f, z), WorldTap(WorldTap.Kind.DAY, d.index.toString()), 40f, id = "day${d.index}")
    }

    companion object { const val SHOWN = 9 }
}
