package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.scene.GladeData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Grab
import com.craftflowtechnologies.meetingmind.feature.world.kit.Feeling
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import kotlin.math.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.goat
import com.craftflowtechnologies.meetingmind.feature.world.kit.mushroom
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.kit.roses
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.words
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import com.craftflowtechnologies.meetingmind.feature.world.scene.sway
import kotlin.math.abs
import kotlin.math.hypot

/** The big tree, with the journal waiting on the table. It shows nothing of what is written. */
class JournalGladeScene(private val data: GladeData = GladeData()) : PlaceScene(PlaceId.JOURNAL) {
    override val start = -1.5f to 1.4f
    override val prop = Prop.BOOK
    override val greeting = "Sit in the shade. Write a little."
    override val description = "A table with your journal under a big tree"

    override val ground = Ground(
        height = rolling(.7f, 9f),
        colour = earth(0x7cad46, 0xb3c65c, path = { x, z -> 1.5f - hypot(x * .7f, z - .6f) * .6f }),
        grass = intArrayOf(0x669a3a, 0xd0d56c),
        hills = intArrayOf(0x93bd74, 0x8eb197, 0xa6bac2),
        avoid = { x, z -> abs(x) < 1.9f && z > -1f && z < 1.6f }
    )

    override fun build(s: Stage) = with(s) {
        path(listOf(.4f to 5.6f, -.1f to 3.5f, 0f to 1.9f))
        fun trunk(a: com.craftflowtechnologies.meetingmind.feature.world.engine.V3, b: com.craftflowtechnologies.meetingmind.feature.world.engine.V3, r: Float) = rod(null, a, b, r, 0x7a5238, rim = .2f)
        for ((a, b, h) in listOf(Triple(-.45f, 0f, 2.6f), Triple(.4f, .15f, 2.8f), Triple(0f, -.35f, 3f), Triple(.1f, .3f, 2.3f))) {
            trunk(v(.2f + a * 1.5f, 0f, -3.3f + b * 1.5f), v(.2f + a * .5f, 1.2f, -3.3f + b * .5f), .34f)
            trunk(v(.2f + a * .5f, 1.2f, -3.3f + b * .5f), v(.2f + a * 2.4f, h + .7f, -3.3f + b * 2f), .22f)
        }
        swaying(.008f) {
            for (c in listOf(floatArrayOf(0f, 4.7f, 0f, 1.9f), floatArrayOf(-2.2f, 3.9f, .3f, 1.3f), floatArrayOf(2.3f, 4f, 0f, 1.4f), floatArrayOf(-1f, 5.5f, -.3f, 1.2f), floatArrayOf(1.25f, 5.4f, .2f, 1.15f), floatArrayOf(-3.1f, 3.4f, -.2f, .85f), floatArrayOf(3.3f, 3.4f, .2f, .85f)))
                canopy(.2f + c[0], c[1], -3.3f + c[2], c[3], intArrayOf(0x4a9446, 0x5ca94c, 0x3d823f, 0x6db556), Math.round(110 * c[3]), .66f, .11f)
        }
        D(Shapes.box, M(null, 0f, .015f, .4f, sx = 1.75f, sy = .015f, sz = 1.15f), 0xc2483c, noCast = true)
        for (i in -2..2) D(Shapes.box, M(null, i * .62f, .035f, .4f, sx = .08f, sy = .005f, sz = 1.15f), if (i % 2 != 0) 0xffd15c else 0x2f8f6b, noCast = true)
        for (x in floatArrayOf(-.75f, .75f)) for (z in floatArrayOf(-.35f, .35f)) D(Shapes.cylinder, M(null, x, 0f, .2f + z, sx = .07f, sy = .72f, sz = .07f), 0x6e4a33)
        D(Shapes.box, M(null, 0f, .76f, .2f, sx = 1.05f, sy = .06f, sz = .62f), 0xa9794c, gloss = .2f)
        for ((x, z, c) in listOf(Triple(-1.35f, .9f, 0xe0655f), Triple(1.35f, 1f, 0x4f8fd8), Triple(-1.2f, -.25f, 0xf2bc55)))
            D(Shapes.puff, M(null, x, .12f, z, 0f, x, 0f, .34f, .11f, .3f), c, rim = .4f)
        // a stump with books waiting
        D(Shapes.cylinder, M(null, -2.35f, 0f, .8f, sx = .45f, sy = .42f, sz = .45f), 0x8b6a4e)
        D(Shapes.disc, M(null, -2.35f, .34f, .8f, sx = .37f), 0xd9b88a)
        listOf(0x3f6f8f to 0f, 0x7b3a50 to .3f, 0x4f8a5a to -.2f).forEachIndexed { i, (c, r) ->
            D(Shapes.box, M(null, -2.35f, .4f + i * .09f, .8f, 0f, r, 0f, .24f, .04f, .17f), c, gloss = .3f)
            D(Shapes.box, M(null, -2.35f, .4f + i * .09f, .8f, 0f, r, 0f, .245f, .022f, .175f), 0xfbf6ec)
        }
        border(-1.35f, -2.3f, .8f, .5f, 22, listOf(Bloom.DAISY, Bloom.BLUE, Bloom.LAVENDER)); border(1.55f, -2.35f, .8f, .5f, 22, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.GOLD))
        border(-2.75f, 2.6f, .8f, 1.1f, 34, listOf(Bloom.LAVENDER, Bloom.DAISY, Bloom.BLUE, Bloom.TULIP)); border(2.8f, 2.3f, .8f, 1.2f, 34, listOf(Bloom.DAISY, Bloom.GOLD, Bloom.TULIP))
        bush(-3.5f, -1.2f, .55f); bush(3.5f, -1f, .6f); roses(3.3f, 1.1f, .36f, 0xff8a6c); mushroom(1.15f, -2f, .16f); mushroom(1.45f, -1.85f, .1f)
        tree(Tree.FRUIT, -5.2f, -4.5f, 1.1f); tree(Tree.ACACIA, 5.3f, -5.5f, 1.3f); tree(Tree.OAK, -6f, -9f, 1.2f); tree(Tree.BLOSSOM, 4.4f, -8.5f, 1.1f)
    }

    override fun draw(s: Stage) = with(s) {
        // One lantern for each recent page, in the colour of its mood; plain ones before there are any.
        val count = if (data.moods.isEmpty()) 5 else data.moods.size
        for (i in 0 until count) {
            val x = -2f + i * 4f / maxOf(4, count - 1); val y = 2.5f + (i % 2) * .3f
            val d = sway(i.toFloat()) * 3 + bounce("tree") * sin(t * 9f + i) * .18f
            rod(null, v(x, 3.8f, -2.6f), v(x + d, y, -2.6f), .008f, 0x3a2a1a)
            val mood = data.moods.getOrNull(i)
            val colour = if (mood != null) MOODS[mood.coerceIn(0, 3)] else intArrayOf(0xffd98a, 0xffb3a0, 0xffe9a0)[i % 3]
            D(Shapes.puff, M(null, x + d, y - .16f, -2.6f, sx = .14f, sy = .17f, sz = .14f), colour, em = .85f)
        }
        findToy<Leaf>("leaf")?.let { leaf ->
            val k = clamp((t - leaf.since) / 1.4f, 0f, 1f)
            val x = .9f + sin(k * 9f) * .45f * (1 - k); val y = 3.2f - k * 2.3f
            D(Shapes.leaf, M(null, x, y, -.4f + k * 1.3f, sin(k * 11f) * .8f, k * 5f, 0f, .3f, .06f, .3f), 0xf2bc55, em = .5f)
        }
        val m = M(null, 0f, .9f, .25f, .5f, 0f, 0f)
        D(Shapes.box, M(m, 0f, .06f, 0f, sx = .5f, sy = .09f, sz = .64f), 0x7b3a50, gloss = .4f)
        picture(M(m, 0f, .155f, 0f, -PI / 2, 0f, 0f), "cover-closed", .82f, 1.05f, pxWidth = 400, pxHeight = 512) {
            strokeRect(20f, 20f, width - 40f, height - 40f, argb(0xf5c86b), 10f)
            words(listOf(Line("MY", 90f), Line("JOURNAL", 90f)), 0xf5c86b)
        }
        person(null, 2.35f, .5f, ry = -.7f, dress = 0x2f6f9f, band = 0xf4ead8, hat = 0xd9b46a, wave = bounce("gran") > 0, hop = jump("gran"))
        goat(-3f, -.5f, 1.1f, 0xe8ddc8)
        butterfly(-1.6f, 1.5f, -1.6f, 1, 0xffb13c); butterfly(2f, 1.2f, 2.2f, 2, 0x8fb4ff); butterfly(-2.4f, 1f, 2.4f, 3, 0xff8fc4)
        crest(-2.15f, -1.35f, "JOURNAL", place.line, 1.85f, .75f)
    }

    private class Leaf(val since: Float)

    private fun atTree(s: Stage, x: Float, y: Float) = s.near(v(.2f, 1.5f, -3.1f), x, y, 60f) || s.near(v(.2f, 4.6f, -3.3f), x, y, 90f)

    /** Shake the big tree and an old line of your own comes down. */
    override fun grab(s: Stage, x: Float, y: Float): Grab? {
        if (!atTree(s, x, y)) return null
        return object : Grab {
            var lastX = x
            var moved = 0f
            var dropped = false
            override fun move(s: Stage, x: Float, y: Float) {
                moved += abs(x - lastX) / s.density; lastX = x
                s.kick("tree", .5f)
                if (!dropped && moved > 90f) { dropped = true; shake(s) }
            }
        }
    }

    private fun shake(s: Stage) {
        s.kick("tree", 5f)
        val n = s.toy("leaves") { IntArray(1) }
        if (data.lines.isEmpty()) {
            s.say("No leaves of yours yet. Write one.", seconds = 2.6f)
            return
        }
        val line = data.lines[(n[0]++ * 7 + 3) % data.lines.size]
        s.setToy("leaf", Leaf(s.t))
        s.companion.feel(Feeling.SOFT, 4f)
        s.say("“${line.text}” You wrote that, ${line.dateLabel}.", seconds = 6f)
    }

    override fun busy(s: Stage): Boolean = s.findToy<Leaf>("leaf")?.let { s.t - it.since < 1.6f } == true

    override fun act(s: Stage, action: String) {
        if (action == "shake") shake(s)
    }

    override fun hits(s: Stage): List<Hit> = listOf(
        Hit(v(0f, 1.1f, .3f), WorldTap(WorldTap.Kind.BOOK), 70f),
        Hit(v(2.35f, 1f, .5f), id = "gran", says = listOf("Sit. Write something.", "This tree has heard many stories.")),
        Hit(v(-3f, .6f, -.5f), id = "goat", says = listOf("Meee!", "It wants to eat your page."))
    )

    private companion object {
        /** Heavy, tired, okay, light. */
        val MOODS = intArrayOf(0x8aa4e8, 0xc3a6e0, 0x9fe3c2, 0xffd15c)
    }
}
