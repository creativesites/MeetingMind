package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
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
import com.craftflowtechnologies.meetingmind.feature.world.kit.cat
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.daisy
import com.craftflowtechnologies.meetingmind.feature.world.kit.dog
import com.craftflowtechnologies.meetingmind.feature.world.kit.hut
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.rock
import com.craftflowtechnologies.meetingmind.feature.world.kit.rose
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.PrivacyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import kotlin.math.abs

/** Your own yard: the gate shuts when the Personal lock is on, and the dog wakes to guard it. */
class PrivacyScene(private val data: PrivacyData) : PlaceScene(PlaceId.PRIVACY) {
    override val start = 1.5f to 1.6f
    override val outfit = Outfit(hat = 0xffd12e)
    override val greeting = "Your own yard. Lock it if you like."
    override val description = if (data.lockOn) "A yard with its gate locked" else "A yard with its gate open"

    override val ground = Ground(
        height = rolling(.8f, 9f),
        colour = earth(0x77ab46, 0xaec25a, path = { x, z -> if (z > -1.6f) 1.15f - abs(x) * .55f else 0f }),
        grass = intArrayOf(0x639a38, 0xc8d266),
        hills = intArrayOf(0x90bd72, 0x8cae94, 0xa4b8c2)
    )

    override fun build(s: Stage) = with(s) {
        path(listOf(.4f to 5.6f, 0f to 3f, 0f to -1.2f, 0f to -3f), .4f, 0xe0d4bc)
        for (side in floatArrayOf(-1f, 1f)) {
            D(Shapes.box, M(null, side * 3.2f, .8f, -1.2f, sx = 1.65f, sy = .8f, sz = .14f), 0xf0e2c6)
            D(Shapes.box, M(null, side * 3.2f, 1.65f, -1.2f, sx = 1.7f, sy = .07f, sz = .2f), 0xc0604a)
            D(Shapes.box, M(null, side * 1.5f, .95f, -1.2f, sx = .2f, sy = .95f, sz = .22f), 0xd3c0a0)
            for (i in 0 until 13) canopy(side * (1.95f + i * .24f), 1.66f + rnd(-.06f, .1f), -1.06f, rnd(.14f, .24f), intArrayOf(0x3f8a40, 0x57a449), 18, .75f, .075f)
            for (i in 0 until 8) rose(side * (2f + i * .38f), 1.62f + rnd(-.2f, .18f), -.86f, v(rnd(-.3f, .3f), .3f, 1f).normalized(), rnd.pick(listOf(0xff5f86, 0xffb3c8, 0xffffff)))
        }
        rock(-1f, 0f, .11f); rock(.95f, .9f, .11f)
        hut(-3.3f, -4.6f, .75f)
        // the house
        D(Shapes.box, M(null, .1f, .75f, -4.6f, sx = 1.3f, sy = .75f, sz = .8f), 0xfbe3bd)
        for (side in floatArrayOf(-1f, 1f)) {
            D(Shapes.box, M(null, .1f, 1.78f, -4.6f + side * .47f, side * .5f, 0f, 0f, 1.5f, .05f, .57f), 0x5a86b0, gloss = .6f)
            for (i in -6..6) D(Shapes.box, M(null, .1f + i * .23f, 1.83f, -4.6f + side * .47f, side * .5f, 0f, 0f, .02f, .04f, .57f), 0x4a729c)
        }
        D(Shapes.box, M(null, .1f, .5f, -3.79f, sx = .24f, sy = .5f, sz = .02f), 0xc0604a)
        for (side in floatArrayOf(-1f, 1f)) {
            D(Shapes.box, M(null, .1f + side * .75f, .85f, -3.79f, sx = .27f, sy = .23f, sz = .02f), 0xbfe6ff, gloss = 1f, em = .25f)
            D(Shapes.box, M(null, .1f + side * .75f, .55f, -3.74f, sx = .32f, sy = .05f, sz = .07f), 0x8a5a36)
            for (i in 0 until 4) daisy(.1f + side * .75f - .21f + i * .14f, -3.74f, .12f, 0xff7f9a, .58f)
        }
        border(-2.6f, .1f, .95f, .8f, 34, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.LAVENDER, Bloom.BLUE)); border(2.85f, -.2f, .8f, .7f, 28, listOf(Bloom.DAISY, Bloom.GOLD, Bloom.TULIP))
        border(-2.6f, 2.8f, .8f, 1f, 28, listOf(Bloom.LAVENDER, Bloom.DAISY)); border(2.7f, 3f, .8f, .9f, 26, listOf(Bloom.GOLD, Bloom.BLUE, Bloom.DAISY))
        bush(-3.6f, 1.4f, .55f); bush(3.6f, 1.6f, .5f)
        tree(Tree.FRUIT, 2.9f, -4.4f, 1.15f); tree(Tree.BLOSSOM, -6f, -3f, .95f); tree(Tree.OAK, 6f, -6f, 1.1f); tree(Tree.ACACIA, -7f, -9f, 1.5f)
        // the post box
        rod(null, v(1.95f, 0f, .55f), v(1.95f, .75f, .55f), .04f, 0x70492c)
        D(Shapes.box, M(null, 1.95f, .9f, .55f, 0f, -.3f, 0f, .24f, .15f, .17f), 0xe0503d, gloss = .6f)
        D(Shapes.cylinder, M(null, 1.71f, 1.05f, .62f, 0f, -.3f, -PI / 2, .17f, .48f, .17f), 0xe0503d, gloss = .6f)
    }

    override fun draw(s: Stage) = with(s) {
        val k = spring("gate", if (data.lockOn) 1f else 0f, k = 60f, d = 10f)
        for (side in floatArrayOf(-1f, 1f)) {
            ball(null, side * 1.5f, 2.05f, -1.2f, .17f, .17f, .17f, 0xffe9a0, em = .3f + env.night * .7f)
            val d = M(null, side * 1.3f, 0f, -1.2f, 0f, side * (1 - k) * 1.6f, 0f)
            for (i in 0 until 6) {
                D(Shapes.cylinder, M(d, -side * (.1f + i * .22f), .1f, 0f, sx = .04f, sy = 1.5f, sz = .04f), 0x35455a, gloss = .8f)
                D(Shapes.cone, M(d, -side * (.1f + i * .22f), 1.58f, 0f, sx = .07f, sy = .17f, sz = .07f), 0xd9a441, gloss = 1f)
            }
            for (y in floatArrayOf(.35f, 1.3f)) D(Shapes.box, M(d, -side * .65f, y, 0f, sx = .66f, sy = .05f, sz = .05f), 0x35455a, gloss = .8f)
        }
        val locked = data.lockOn
        board(null, 0f, 1.02f, -1.08f, 1.15f, .4f, listOf(Line(if (locked) "LOCKED" else "WELCOME", 110f, 0xffffff)), bg = if (locked) 0xb8433a else 0x1f7a4c, edge = 0xf4f0e6)
        if (locked && k > .85f) {
            ball(null, 0f, .66f, -1.05f, .14f, .13f, .08f, 0xf5c86b, gloss = 1f, em = .3f)
            D(Shapes.arc, M(null, 0f, .77f, -1.05f, sx = .09f, sy = .11f, sz = .1f), 0xd8a441, gloss = 1f)
        }
        board(null, 2.55f, .95f, -1.02f, 1.3f, .52f, listOf(Line("KNOCK FIRST", 80f), Line("private garden", 46f)), bg = 0xfff4d8)
        cat(-2.3f, 1.72f, -1.1f, .5f)
        dog(2.45f, .4f, -.6f, k > .5f)
        if (k > .8f) D(Shapes.sphere, M(null, 0f, 0f, -2.8f, sx = 4.8f, sy = 3.6f, sz = 3.6f), 0x9fc7ff, alpha = .04f, rim = .7f, noRecv = true)
        butterfly(-2.4f, 1.2f, .6f, 0, 0xffb13c); butterfly(2.4f, 1.1f, 2.8f, 3, 0x8fb4ff)
        crest(0f, -2.4f, "PRIVACY", place.line, 1.9f, 1.55f)
    }

    override fun shown(s: Stage, previous: WorldScene?) {
        val before = previous as? PrivacyScene ?: return
        if (before.data.lockOn != data.lockOn) s.say(if (data.lockOn) "Woof! Nobody gets in." else "Come in, come in.", v(2.3f, 1.2f, .4f))
    }

    override fun hits(s: Stage): List<Hit> = listOf(
        Hit(v(0f, 1f, -1.2f), WorldTap(WorldTap.Kind.GATE), 56f),
        Hit(v(2.45f, .4f, .4f), id = "dog", says = listOf("Woof! I’m on guard.", "…five more minutes.")),
        Hit(v(-2.3f, 1.95f, -1.1f), id = "cat", says = listOf("Purr. I saw nothing."))
    )
}
