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

/** A way in, as a wooden tag: [id] is what a tap says. */
data class Tag(val id: String, val title: String)

/** What the tags hang from. */
enum class TagStand { TREE, LINE }

/** A few ways in, hung where a person can see them all: from a study tree, or on a line by an easel. */
class TagScene(override val key: String, private val stand: TagStand, private val tags: List<Tag>, override val description: String) : WorldScene() {
    override val pose = Pose(ty = 1.5f, tz = -1.2f, dist = 10.4f, pitch = .26f)
    override val turn = .35f

    override val ground = Ground(
        height = rolling(.6f, 8f),
        colour = earth(0x8dbb52, 0xa6cb5f, path = { x, z -> if (z > -1f) 1f - kotlin.math.abs(x) * 1.6f else 0f }),
        grass = intArrayOf(0x6fa33e, 0xc7e27a),
        hills = intArrayOf(0x6f9f72, 0x7d93a8, 0xa99bc4)
    )

    /** Two columns, top to bottom, near enough to read on a phone. */
    private fun spot(i: Int): Pair<Float, Float> = (if (i % 2 == 0) -.72f else .72f) to 2.3f - (i / 2) * .66f

    override fun build(s: Stage) = with(s) {
        border(-2.9f, 1.8f, .7f, 1f, 18, listOf(Bloom.DAISY, Bloom.LAVENDER, Bloom.GOLD))
        border(2.9f, 1.8f, .7f, 1f, 18, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.BLUE))
        tree(Tree.BLOSSOM, -4.6f, -4f, 1.1f); tree(Tree.FRUIT, 4.6f, -3.6f, 1f)
        if (stand == TagStand.TREE) tree(Tree.OAK, 0f, -3.2f, 1.9f)
        else {
            for (side in floatArrayOf(-1.7f, 1.7f)) D(Shapes.cylinder, M(null, side, 0f, -1.4f, sx = .09f, sy = 2.9f, sz = .09f), 0x7a4e2c)
            // The easel behind the line.
            D(Shapes.box, M(null, 0f, .95f, -2.6f, -.12f, 0f, 0f, .65f, .5f, .04f), 0xfffaf0, em = .2f)
            for (side in floatArrayOf(-.55f, .55f)) D(Shapes.cylinder, M(null, side, 0f, -2.6f, sx = .05f, sy = 1.6f, sz = .05f), 0x6e4329)
        }
    }

    override fun draw(s: Stage) = with(s) {
        tags.forEachIndexed { i, t ->
            val (x, y) = spot(i)
            val sway = sin(tm * 1.3f + i * 1.7f) * .03f
            val hop = jump("tag${t.id}")
            rod(null, v(x, y + .16f, -1.4f), v(x + sway, y + .55f, -1.4f), .012f, 0x5a4632)
            board(null, x + sway, y + hop, -1.4f, 1.3f, .4f, listOf(Line(t.title, 82f)), bg = 0xfff4d8)
        }
        if (stand == TagStand.LINE) for (i in 0..16) {
            val x = -1.7f + i * .2125f
            D(Shapes.sphere, M(null, x, 2.9f - sin(PI * i / 16f) * .08f, -1.4f, sx = .03f, sy = .02f, sz = .02f), 0x5a4632)
        }
    }

    override fun hits(s: Stage) = tags.mapIndexed { i, t ->
        val (x, y) = spot(i)
        Hit(v(x, y, -1.4f), WorldTap(WorldTap.Kind.PAGE, t.id), 44f, id = "tag${t.id}")
    }
}
