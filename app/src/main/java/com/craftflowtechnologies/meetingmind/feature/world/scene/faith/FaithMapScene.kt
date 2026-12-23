package com.craftflowtechnologies.meetingmind.feature.world.scene.faith

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.clouds
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap

/** Faith from above: the eight places round a little island. A tap goes there. */
class FaithMapScene(private val here: FaithPlace) : WorldScene() {
    override val key = "faith_map"
    override val pose = Pose(tz = .2f, dist = 17.5f, pitch = 1.02f)
    override val turn = .5f
    override val fog = 70f to 110f
    override val tilt = .5f
    override val shadowSize = 7f
    override val hasCompanion = false
    override val description = "The island of Faith: " + FaithPlace.entries.joinToString { it.title }

    private val spots = listOf(0f to 3.4f, -2f to 2f, 2f to 2f, 0f to .2f, -2.3f to -.9f, 2.3f to -.9f, -1.3f to -3f, 1.3f to -3f)

    override fun build(s: Stage) = with(s) {
        D(Shapes.disc, M(null, 0f, .45f, 0f, sx = 4.2f, sy = 1f, sz = 5.2f), 0x8dbf55, rim = .05f)
        D(Shapes.disc, M(null, 0f, .3f, 0f, sx = 4.55f, sy = 1f, sz = 5.6f), 0xefdca4, rim = 0f)
        D(Shapes.puff, M(null, 0f, -.6f, 0f, sx = 4f, sy = 1.1f, sz = 5f), 0xc08a5c, rim = .35f)
        D(Shapes.disc, M(null, 0f, -.9f, 0f, sx = 24f), 0x5fc0e0, rim = 0f, noCast = true)
        for ((x, z) in spots) D(Shapes.disc, M(null, x, .46f, z, sx = .85f), 0xe3c48e, rim = 0f)
        for (i in 0 until 14) {
            val a = i / 14f * TAU
            tree(if (i % 3 == 0) Tree.BLOSSOM else Tree.OAK, cos(a) * 3.6f, sin(a) * 4.5f, .3f, .45f)
        }
    }

    override fun draw(s: Stage) = with(s) {
        clouds()
        FaithPlace.entries.forEachIndexed { i, p ->
            val (x, z) = spots[i]
            val y = .46f + jump(p.name)
            when (p) {
                FaithPlace.FAITH -> for (side in floatArrayOf(-.3f, .3f)) D(Shapes.cylinder, M(null, x + side, y, z, sx = .08f, sy = .7f, sz = .08f), 0xd8ccb6)
                FaithPlace.BIBLE -> for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, x + side * .27f, y + .3f, z, .4f, 0f, side * -.15f, .27f, .05f, .32f), 0xfff6e2)
                FaithPlace.DEVOTIONAL -> D(Shapes.box, M(null, x, y + .3f, z, sx = .42f, sy = .05f, sz = .24f), 0x9a6a44)
                FaithPlace.PRAYER -> { D(Shapes.cone, M(null, x, y, z, sx = .22f, sy = .6f, sz = .22f), 0xff9a3c, em = 1f); glow(v(x, y + .4f, z), 0xffb347, .5f, 1f) }
                FaithPlace.PLANS -> for (k in 0 until 4) D(Shapes.puff, M(null, x - .45f + k * .3f, y + .05f, z + sin(k * 2f) * .2f, sx = .12f, sy = .05f, sz = .1f), 0xc9c2b4)
                FaithPlace.REMEMBRANCE -> for (k in -1..1) D(Shapes.puff, M(null, x + k * .3f, y + .25f, z, sx = .12f, sy = .3f, sz = .1f), 0xb9b3a6)
                FaithPlace.SERMON -> {
                    D(Shapes.box, M(null, x, y + .25f, z, sx = .32f, sy = .25f, sz = .24f), 0xf2e6cc)
                    D(Shapes.cone, M(null, x, y + .5f, z, sx = .46f, sy = .34f, sz = .38f), 0xa8503c)
                }
                FaithPlace.CIRCLES -> for (k in 0 until 5) D(Shapes.puff, M(null, x + cos(k / 5f * TAU) * .34f, y + .14f, z + sin(k / 5f * TAU) * .34f, sx = .11f, sy = .15f, sz = .11f), intArrayOf(0xc0413b, 0x2f8f6b, 0x3b6fb6, 0xd98a2b, 0x7b4f9a)[k])
            }
            board(null, x, y + .98f, z + .2f, 1.3f, .34f, listOf(Line(p.title, 96f)), bg = if (p == here) 0xffd15c else 0xfff4d8, rx = -.7f)
        }
    }

    override fun hits(s: Stage) = FaithPlace.entries.mapIndexed { i, p ->
        val (x, z) = spots[i]
        Hit(v(x, .9f, z), WorldTap(WorldTap.Kind.FAITH_PLACE, p.name), 44f, id = p.name)
    }
}
