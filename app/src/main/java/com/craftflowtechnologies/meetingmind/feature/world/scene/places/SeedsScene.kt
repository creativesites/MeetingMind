package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.kit.Feeling
import com.craftflowtechnologies.meetingmind.feature.world.kit.sunflower
import com.craftflowtechnologies.meetingmind.feature.world.scene.Grab
import com.craftflowtechnologies.meetingmind.feature.world.scene.Toss
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.chicken
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.fence
import com.craftflowtechnologies.meetingmind.feature.world.kit.goat
import com.craftflowtechnologies.meetingmind.feature.world.kit.hut
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.SeedItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.SeedsData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import com.craftflowtechnologies.meetingmind.feature.world.scene.sway
import kotlin.math.abs

/** The seed field: each idea has a plot, and grows as it is watered. */
class SeedsScene(private val data: SeedsData) : PlaceScene(PlaceId.SEEDS) {
    override val start = 0f to 2.5f
    override val outfit = Outfit(hat = 0xe0bd6a)
    override val prop = Prop.CAN
    override val greeting = "Plant an idea and see what comes up."
    override val description = "Your seed field: " + when (data.seeds.size) {
        0 -> "nothing planted yet"
        1 -> "one idea growing"
        else -> "${data.seeds.size} ideas growing"
    }

    /** Four plots: the newest ideas, and the chosen one if it is older. */
    private val shown: List<SeedItem> = run {
        val first = data.seeds.take(4)
        val chosen = data.seeds.firstOrNull { it.id == data.selectedId }
        if (chosen == null || chosen in first) first else first.take(3) + chosen
    }
    private val selected = shown.indexOfFirst { it.id == data.selectedId }.takeIf { it >= 0 }
    private val kinds = listOf(Crop.CORN, Crop.HERB, Crop.SUNFLOWER, Crop.CORN)

    override val ground = run {
        val field = rgb(0x8fb84e)
        Ground(
            height = rolling(1.2f, 8f),
            colour = earth(0xc98a4f, 0xdca764) { c, x, z -> if (z < -2.4f || abs(x) > 3f) mix(c, field, .88f) else c },
            grass = intArrayOf(0x7f9a3c, 0xd9d06a),
            hills = intArrayOf(0xa8bd66, 0x97ac88, 0xaab8bd),
            avoid = { x, z -> abs(x) < 2.2f && z > -2.1f && z < 1.4f }
        )
    }

    private fun growth(seed: SeedItem) = minOf(1.5f, .3f + seed.waters * .2f)

    override fun build(s: Stage) = with(s) {
        path(listOf(.5f to 5.6f, 0f to 3.2f, 0f to 1.6f, 0f to -2.2f), .36f, 0xe6c896)
        for ((x, z) in plots) {
            for (side in floatArrayOf(-1f, 1f)) {
                D(Shapes.box, M(null, x + side * .93f, .12f, z, sx = .05f, sy = .13f, sz = .68f), 0x8a5a36)
                D(Shapes.box, M(null, x, .12f, z + side * .68f, sx = .95f, sy = .13f, sz = .05f), 0x8a5a36)
            }
            for (i in -1..1) D(Shapes.pebble, M(null, x + i * .55f, .15f, z, 0f, i.toFloat(), 0f, .27f, .07f, .55f), 0x6b4026, rim = .1f)
        }
        // a granary
        for (a in floatArrayOf(-.55f, .55f)) for (b in floatArrayOf(-.55f, .55f)) D(Shapes.cylinder, M(null, 3.3f + a, 0f, -2.9f + b, sx = .09f, sy = .8f, sz = .09f), 0x70492c)
        D(Shapes.cylinder, M(null, 3.3f, .75f, -2.9f, sx = .85f, sy = 1f, sz = .85f), 0xb98a55)
        for (y in floatArrayOf(.95f, 1.3f, 1.6f)) D(Shapes.ring, M(null, 3.3f, y, -2.9f, PI / 2, 0f, 0f, .85f - (y - .9f) * .2f, .85f - (y - .9f) * .2f, .4f), 0x8a6a3f)
        D(Shapes.cone, M(null, 3.3f, 1.68f, -2.9f, sx = 1.15f, sy = .95f, sz = 1.15f), 0xc9a45a, rim = .4f)
        hut(-3.1f, -3.7f, 1.1f); hut(-.8f, -6.6f, .95f, 0x2f5f7f); fence(-7f, -4.6f, -2.6f, 0xc9a06a); fence(4.6f, 7f, -2.6f, 0xc9a06a)
        val corn = proto("crop-field-corn") { crop(Crop.CORN, 0f, 0f, 0f, 1f) }
        for (i in 0 until 70) stamp(corn, M(null, 1.6f + (i % 14) * .52f + rnd(-.1f, .1f), 0f, -6.4f - (i / 14) * .75f, 0f, rnd(0f, 6f), 0f, rnd(1f, 1.35f)))
        // pumpkins and sacks
        for ((x, z, r) in listOf(Triple(-2.75f, .9f, .3f), Triple(-3.1f, 1.4f, .2f), Triple(-2.55f, 1.55f, .16f), Triple(2.85f, -.6f, .22f))) {
            for (i in 0 until 7) {
                val a = i / 7f * TAU
                D(Shapes.puff, M(null, x + cos(a) * r * .45f, r * .8f, z + sin(a) * r * .45f, 0f, -a, 0f, r * .65f, r * .8f, r * .65f), 0xf08a2a, gloss = .4f, rim = .4f)
            }
            rod(null, v(x, r * 1.5f, z), v(x + .05f, r * 1.95f, z), r * .14f, 0x5f8a3a)
        }
        for ((x, z) in listOf(2.75f to 1.35f, 3.1f to .95f)) {
            D(Shapes.puff, M(null, x, .28f, z, 0f, x, 0f, .27f, .32f, .24f), 0xd9c39a, rim = .4f)
            D(Shapes.puff, M(null, x, .6f, z, 0f, x, 0f, .13f, .08f, .12f), 0xc4a878)
            D(Shapes.ring, M(null, x, .55f, z, PI / 2, 0f, 0f, .13f, .13f, .6f), 0x8a6a3f)
        }
        border(-2.7f, 3.1f, .85f, 1f, 30, listOf(Bloom.GOLD, Bloom.DAISY, Bloom.TULIP)); border(2.7f, 3f, .85f, 1f, 30, listOf(Bloom.DAISY, Bloom.LAVENDER, Bloom.GOLD))
        border(-1.9f, -2.8f, .8f, .4f, 20, listOf(Bloom.GOLD, Bloom.DAISY)); border(1.5f, -2.9f, .7f, .4f, 16, listOf(Bloom.TULIP, Bloom.GOLD))
        bush(-3.5f, -1f, .5f); bush(3.5f, 2f, .45f); tree(Tree.FRUIT, -5.6f, -5f, 1.2f); tree(Tree.BAOBAB, -8f, -12f, 1.4f); tree(Tree.ACACIA, 8.5f, -13f, 1.9f)
    }

    private class Seeds { var pull: Pair<Float, Float>? = null; val flying = ArrayList<Toss>(); val wild = ArrayList<Pair<Float, Float>>() }

    private fun toys(s: Stage) = s.toy("seeds") { Seeds() }

    override fun grab(s: Stage, x: Float, y: Float): Grab? {
        if (!s.near(JAR + v(0f, .3f, 0f), x, y, 48f)) return null
        return object : Grab {
            val from = x to y
            override fun move(s: Stage, x: Float, y: Float) {
                toys(s).pull = ((x - from.first) / s.density).coerceIn(-90f, 90f) to ((y - from.second) / s.density).coerceIn(-20f, 130f)
            }

            override fun up(s: Stage) {
                val (dx, dy) = toys(s).pull ?: return
                toys(s).pull = null
                // Pulled back and let go: it flies the other way.
                if (dy > 12f) toss(s, Toss(JAR.x, .7f, JAR.z, -dx * .028f, 2.5f + dy * .022f, -dy * .036f))
            }
        }
    }

    private fun toss(s: Stage, seed: Toss) {
        toys(s).flying.add(seed)
        s.companion.feel(Feeling.WONDER, 2f)
    }

    private fun landed(s: Stage, x: Float, z: Float) {
        val plot = plots.indexOfFirst { (px, pz) -> abs(x - px) < .95f && abs(z - pz) < .7f }
        val seed = shown.getOrNull(plot)
        s.burst(v(x, .35f, z), 0xc8f08a)
        if (seed != null) {
            s.kick("seed-${seed.id}", 4f)
            s.companion.feel(Feeling.PROUD, 2.6f)
            s.say("That one woke up “${seed.title.take(24)}”.", seconds = 2.8f)
        } else if (plot >= 0) {
            s.say("An empty plot. Tap it to plant something real.", seconds = 2.8f)
        } else {
            val wild = toys(s).wild
            if (wild.size >= 12) wild.removeAt(0)
            wild.add(clamp(x, -3.4f, 3.4f) to clamp(z, -3f, 3.4f))
            s.say(if (wild.size % 2 == 1) "A sunflower. Unplanned. Love that." else "Another one!", seconds = 2.2f)
        }
    }

    override fun busy(s: Stage): Boolean = s.findToy<Seeds>("seeds")?.flying?.isNotEmpty() == true

    override fun update(s: Stage, dt: Float) {
        val flying = s.findToy<Seeds>("seeds")?.flying ?: return
        val done = flying.filter { it.step(dt, .2f) }
        flying.removeAll(done)
        done.forEach { landed(s, it.x, it.z) }
    }

    private fun Stage.jar() {
        val pull = findToy<Seeds>("seeds")?.pull
        val m = M(null, JAR.x, 0f, JAR.z)
        D(Shapes.cylinder, M(m, sx = .2f, sy = .34f, sz = .2f), 0xbfe6ff, alpha = .55f, gloss = 1f)
        D(Shapes.cylinder, M(m, 0f, .34f, 0f, sx = .22f, sy = .06f, sz = .22f), 0xb5563a, gloss = .4f)
        for (i in 0 until 9) ball(m, cos(i * 2.4f) * .1f, .07f + i / 4 * .09f, sin(i * 2.4f) * .1f, .05f, .065f, .05f, 0xe0ab46, rim = .4f)
        val cup = if (pull == null) v(0f, .55f, 0f) else v(pull.first * .007f, .55f - pull.second * .002f, pull.second * .007f)
        rod(m, v(-.16f, .4f, 0f), cup, .012f, 0x6b4026); rod(m, v(.16f, .4f, 0f), cup, .012f, 0x6b4026)
        ball(m, cup.x, cup.y, cup.z, .07f, .08f, .07f, 0xffd15c, em = .35f)
        if (pull != null && pull.second > 12f) {
            // where it will come down
            var path = Toss(JAR.x, .7f, JAR.z, -pull.first * .028f, 2.5f + pull.second * .022f, -pull.second * .036f)
            for (i in 1..30) { if (path.step(.05f, .2f)) break; if (i % 3 == 0) ball(null, path.x, path.y, path.z, .035f, .035f, .035f, 0xfff7df, em = .9f, noCast = true) }
        }
        findToy<Seeds>("seeds")?.let { t ->
            t.flying.forEach { ball(null, it.x, it.y, it.z, .08f, .1f, .08f, 0xffd15c, em = .4f) }
            t.wild.forEachIndexed { i, (x, z) -> sunflower(x, z, spring("wild-sun-$x-$z", .55f, from = .05f), .02f) }
        }
    }

    override fun draw(s: Stage) = with(s) {
        jar()
        plots.forEachIndexed { i, (x, z) ->
            val seed = shown.getOrNull(i)
            if (selected == i) D(Shapes.ring, M(null, x, .29f, z, PI / 2, 0f, 0f, 1.15f, .9f, .3f), 0xffd15c, em = .8f, noCast = true)
            if (seed != null) {
                val g = spring("seed-${seed.id}", growth(seed), from = .1f)
                for (k in 0 until 6) crop(kinds[i], x - .55f + (k % 3) * .55f, .2f, z + if (k < 3) -.3f else .1f, g * if (kinds[i] == Crop.HERB) 1.5f else 1f)
            }
            val (a, b) = if (seed != null) signLines(seed.title) else "Empty plot" to "plant here"
            board(null, x, .45f, z + .76f, 1.15f, .5f, listOfNotNull(Line(a, 88f), b.takeIf { it.isNotEmpty() }?.let { Line(it, 88f) }), rx = -.15f)
        }
        // a scarecrow with a soft hat
        val m = M(null, -2.55f, 0f, -1.7f, 0f, .25f, sway(3f) * 1.5f)
        rod(m, v(0f, 0f, 0f), v(0f, 1.35f, 0f), .05f, 0x8a6a3f); rod(m, v(-.55f, 1.05f, 0f), v(.55f, 1.05f, 0f), .04f, 0x8a6a3f)
        D(Shapes.box, M(m, 0f, .9f, 0f, sx = .24f, sy = .3f, sz = .12f), 0x4f7fb8, rim = .4f)
        for (a in floatArrayOf(-1f, 1f)) ball(m, a * .56f, 1.05f, 0f, .09f, .07f, .07f, 0xe8cf7a)
        ball(m, 0f, 1.45f, 0f, .19f, .19f, .18f, 0xe8d29a)
        for (a in floatArrayOf(-1f, 1f)) ball(m, a * .07f, 1.48f, .17f, .026f, .026f, .015f, 0x2a1c10)
        D(Shapes.arc, M(m, 0f, 1.4f, .18f, 0f, 0f, PI, .06f, .04f, .04f), 0x2a1c10)
        D(Shapes.cylinder, M(m, 0f, 1.6f, 0f, 0f, 0f, .1f, .32f, .04f, .32f), 0xb5563a)
        D(Shapes.cone, M(m, 0f, 1.62f, 0f, 0f, 0f, .1f, .19f, .27f, .19f), 0xb5563a)
        person(null, 2.6f, .2f, ry = -.75f, dress = 0x2f8f6b, band = 0xffd15c, hat = 0xe0bd6a, wave = bounce("farmer") > 0, hop = jump("farmer"))
        goat(-3f, 2.2f, 1.4f, 0x8a6a52, jump("goat") * .5f); chicken(2.3f, 2.6f, -1f, true, 0xf4ead8); chicken(-2f, 3.3f, 1.2f, true, 0xa0522d)
        butterfly(-2.2f, 1.2f, 2.6f, 0, 0xff8fc4); butterfly(2.4f, 1.3f, 2.4f, 2, 0xfff06a)
        crest(0f, -2.6f, "SEEDS", place.line, 2f, 1.05f)
    }

    override fun shown(s: Stage, previous: WorldScene?) {
        val before = (previous as? SeedsScene)?.data?.selectedId
        if (previous == null && selected == null) return
        if (previous == null || before != data.selectedId) lookAtPlot(s, selected)
    }

    override fun act(s: Stage, action: String) {
        if (action == "toss") {
            val n = s.toy("tosses") { IntArray(1) }
            val i = selected ?: (n[0]++ % maxOf(1, shown.size))
            val (x, z) = plots[i]
            toss(s, Toss.at(JAR.x, .7f, JAR.z, x, z, .2f))
            return
        }
        val i = selected ?: return
        if (action != "water") return
        val (x, z) = plots[i]
        s.companion.prop = Prop.CAN
        s.burst(v(x, 1.2f, z), 0x8fd3ff)
        s.kick("seed-${shown[i].id}", 3f)
    }

    override fun hits(s: Stage): List<Hit> {
        val beds = plots.mapIndexed { i, (x, z) ->
            val seed = shown.getOrNull(i)
            Hit(v(x, .5f, z + .2f), if (seed == null) WorldTap(WorldTap.Kind.NEW_SEED) else WorldTap(WorldTap.Kind.SEED, seed.id), 56f)
        }
        return beds + listOf(
            Hit(v(2.6f, 1f, .2f), id = "farmer", says = listOf("The rains will like this.", "Water it a little, often.")),
            Hit(v(-3f, .6f, 2.2f), id = "goat", says = listOf("Meee! Not the maize!", "Meee.")),
            Hit(v(-2.55f, 1.3f, -1.7f), id = "crow", says = listOf("I have seen no birds. Honest."))
        )
    }

    private companion object {
        val JAR = v(1.3f, 0f, 2.35f)
    }
}
