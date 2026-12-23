package com.craftflowtechnologies.meetingmind.feature.world.kit

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Mat
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import kotlin.math.abs

/**
 * Something that can stand up out of a page, found in its words. [build] draws at a matrix whose
 * origin is the foot of the object, +y up, about one unit tall. [flat] lies on the ground, [sky]
 * belongs overhead. (The words are English for now; a page in another language gets the trees and
 * flowers.)
 */
class Motif(
    val id: String, val name: String, pattern: String,
    val flat: Boolean = false, val sky: Boolean = false, val weather: Weather? = null,
    val build: Draw.(Mat) -> Unit
) {
    val words = Regex(pattern, RegexOption.IGNORE_CASE)
}

enum class Weather { RAIN, SNOW }

class FoundMotif(val motif: Motif, val at: Int, val line: String)

private fun Draw.post(m: Mat, x: Float, z: Float, h: Float, r: Float, c: Int) = D(Shapes.cylinder, M(m, x, 0f, z, sx = r, sy = h, sz = r), c)
private fun Draw.flat(m: Mat, x: Float, y: Float, z: Float, sx: Float, sz: Float, c: Int, em: Float = 0f, gloss: Float = 0f) =
    D(Shapes.disc, M(m, x, y, z, sx = sx, sy = 1f, sz = sz), c, em = em, gloss = gloss, noCast = true)

private fun Draw.pine(m: Mat, x: Float, z: Float, s: Float, snow: Boolean) {
    post(m, x, z, .18f * s, .05f * s, 0x70492c)
    for (i in 0 until 3) {
        D(Shapes.cone, M(m, x, (.14f + i * .24f) * s, z, sx = (.32f - i * .07f) * s, sy = .4f * s, sz = (.32f - i * .07f) * s), 0x3d7a56, rim = .4f)
        if (snow) D(Shapes.cone, M(m, x, (.34f + i * .24f) * s, z, sx = (.19f - i * .045f) * s, sy = .21f * s, sz = (.19f - i * .045f) * s), 0xf4f9ff, em = .3f)
    }
}

private fun Draw.steam(m: Mat, x: Float, y: Float) {
    for (i in 0 until 4) {
        val k = (tm * .45f + i * .25f) % 1f
        D(Shapes.dot, M(m, x + sin(tm * 1.6f + i * 2) * .08f, y + k * .6f, 0f, sx = .05f + k * .07f), 0xffffff, em = .9f, noCast = true)
    }
}

private fun Draw.heart(m: Mat, x: Float, y: Float) {
    val h = M(m, x, y + sin(tm * 2.4f) * .04f, 0f, sx = .09f)
    for (s in floatArrayOf(-1f, 1f)) D(Shapes.sphere, M(h, s * .6f, .4f, 0f, sx = .75f, sy = .75f, sz = .55f), 0xef5d6c, em = .45f)
    D(Shapes.cone, M(h, 0f, .2f, 0f, PI, 0f, 0f, 1.25f, 1.3f, .55f), 0xef5d6c, em = .45f)
}

val MOTIFS: List<Motif> = listOf(
    Motif("water", "The water", """\b(river|water|lake|sea|swim\w*|beach|stream|ocean|falls)\b""", flat = true) { m ->
        flat(m, 0f, .012f, 0f, 1.05f, .5f, 0x4fb3da, em = .3f, gloss = 1f)
        for (i in 0 until 3) {
            val k = (tm * .3f + i / 3f) % 1f
            D(Shapes.ring, M(m, -.5f + i * .45f, .02f, sin(i * 4f) * .12f, PI / 2, 0f, 0f, .06f + k * .2f, .06f + k * .2f, .15f), 0xdff6ff, em = .8f, noCast = true)
        }
        for (i in 0 until 9) {
            val a = i / 8f * PI - PI / 2
            D(Shapes.box, M(m, .25f + sin(a) * .04f, .08f + cos(a) * .24f, sin(a) * .55f, a * -.6f, 0f, 0f, .2f, .025f, .065f), 0xb9814f)
        }
        for (i in 0 until 7) {
            val x = -.87f + i * .07f; val z = -.3f + sin(i.toFloat()) * .1f; val top = .3f + (i % 3) * .08f
            rod(m, v(-.85f + i * .06f, 0f, z), v(x, top, z), .009f, 0x5f9a4a)
            if (i % 2 != 0) D(Shapes.dot, M(m, x, top, z, sx = .02f, sy = .07f, sz = .02f), 0x8a5434)
        }
    },
    Motif("path", "The walk", """\b(walk\w*|long way|road|path|stroll\w*|run|ran)\b""") { m ->
        for (i in 0 until 8) D(Shapes.pebble, M(m, -.5f + i * .14f, .015f, .35f - i * .11f + sin(i * 1.7f) * .07f, 0f, i.toFloat(), 0f, .1f, .03f, .085f), 0xe6d3ac, noCast = true)
        post(m, .42f, -.35f, .95f, .03f, 0x4a4038)
        D(Shapes.cone, M(m, .42f, 1.05f, -.35f, sx = .13f, sy = .11f, sz = .13f), 0x4a4038)
        D(Shapes.sphere, M(m, .42f, .99f, -.35f, sx = .08f, sy = .1f, sz = .08f), 0xffe39a, em = 1f)
        pine(m, -.55f, -.4f, .75f, false)
    },
    Motif("home", "Home", """\b(home|house|flat|room|kitchen|porch)\b""") { m ->
        stamp(proto("motif-hut") { hut(0f, 0f, 1f) }, M(m, sx = .4f))
        D(Shapes.dot, M(m, .14f, .3f, .4f, sx = .07f, sy = .09f, sz = .02f), 0xffd76a, em = 1f)
    },
    Motif("tea", "Something warm", """\b(tea|coffee|mug|cup|breakfast|soup)\b""") { m ->
        D(Shapes.cylinder, M(m, 0f, .02f, 0f, sx = .34f, sy = .5f, sz = .34f), 0xe56b5d, gloss = .7f, rim = .4f)
        D(Shapes.disc, M(m, 0f, .53f, 0f, sx = .29f), 0x7a4a2a)
        D(Shapes.ring, M(m, .38f, .3f, 0f, sx = .15f, sy = .15f, sz = .9f), 0xe56b5d, gloss = .7f)
        flat(m, 0f, .012f, 0f, .55f, .45f, 0xf4efe2)
        steam(m, -.07f, .62f); steam(m, .1f, .66f)
    },
    Motif("book", "The book", """\b(book|read\w*|library|study\w*|learn\w*|pages?)\b""") { m ->
        listOf(0x3f6f8f to 0f, 0xc2604a to .35f, 0x5a8f5a to -.25f, 0xd9a441 to .15f).forEachIndexed { i, (c, r) ->
            D(Shapes.box, M(m, 0f, .07f + i * .13f, 0f, 0f, r, 0f, .36f, .065f, .27f), c, gloss = .4f)
            D(Shapes.box, M(m, .01f, .07f + i * .13f, 0f, 0f, r, 0f, .365f, .04f, .275f), 0xfbf6ec)
        }
    },
    Motif("night", "The evening", """\b(night|evening|late|sleep\w*|bed|tonight|dream\w*)\b""", sky = true) { m ->
        post(m, 0f, 0f, 1.25f, .012f, 0xb9a98a)
        D(Shapes.sphere, M(m, 0f, 1.42f, 0f, sx = .25f, sy = .25f, sz = .1f), 0xffedb0, em = 1f)
        D(Shapes.sphere, M(m, .12f, 1.5f, .06f, sx = .21f, sy = .21f, sz = .09f), 0x6f74b8, em = .55f)
        for ((x, y) in listOf(-.5f to 1.05f, .48f to .95f, -.32f to 1.65f, .55f to 1.55f)) {
            rod(m, v(x, 0f, 0f), v(x, y, 0f), .005f, 0xcbbd9c)
            D(Shapes.pebble, M(m, x, y, 0f, tm + x, tm * .7f, 0f, .07f), 0xfff2b8, em = 1f)
        }
    },
    Motif("sun", "The light", """\b(sun\w*|gold\w*|light|morning|warm\w*|bright)\b""", sky = true) { m ->
        post(m, 0f, 0f, 1.2f, .014f, 0xc9a86a)
        val h = M(m, 0f, 1.45f, 0f, 0f, 0f, tm * .25f)
        D(Shapes.sphere, M(m, 0f, 1.45f, 0f, sx = .25f, sy = .25f, sz = .12f), 0xffc93f, em = .9f)
        for (i in 0 until 10) {
            val a = i / 10f * TAU
            D(Shapes.cone, M(h, cos(a) * .3f, sin(a) * .3f, 0f, 0f, 0f, a - PI / 2, .05f, .17f, .04f), 0xffb02e, em = .8f)
        }
    },
    Motif("cold", "The cold", """\b(cold|snow\w*|winter|frost\w*|ice)\b""", weather = Weather.SNOW) { m ->
        pine(m, -.28f, 0f, 1.25f, true); pine(m, .3f, .14f, .85f, true)
        flat(m, 0f, .012f, 0f, .75f, .45f, 0xf1f7ff, em = .25f)
    },
    Motif("rain", "The rain", """\b(rain\w*|storm\w*|wet|cloud\w*)\b""", sky = true, weather = Weather.RAIN) { m ->
        post(m, 0f, 0f, 1.1f, .01f, 0x9aa6b8)
        for (p in listOf(floatArrayOf(-.26f, 1.28f, .2f), floatArrayOf(0f, 1.38f, .27f), floatArrayOf(.27f, 1.28f, .19f), floatArrayOf(.05f, 1.2f, .2f)))
            D(Shapes.puff, M(m, p[0], p[1], 0f, sx = p[2]), 0xc6d2e4, rim = .5f)
        for (i in 0 until 7) {
            val k = (tm * 1.1f + i * .37f) % 1f
            D(Shapes.dot, M(m, -.3f + i * .1f, 1.08f - k, 0f, sx = .022f, sy = .055f, sz = .022f), 0x6fb4e8, em = .6f, noCast = true)
        }
    },
    Motif("market", "The market", """\b(market|shop\w*|tomato\w*|groceries|bought|stall)\b""") { m ->
        for (x in floatArrayOf(-.55f, .55f)) for (z in floatArrayOf(-.25f, .2f)) post(m, x, z, .95f, .025f, 0x70492c)
        for (i in 0 until 6) D(Shapes.box, M(m, -.5f + i * .2f, 1f, -.02f, .22f, 0f, 0f, .1f, .025f, .34f), if (i % 2 != 0) 0xf7f1e2 else 0xe0574c)
        D(Shapes.box, M(m, 0f, .34f, .02f, sx = .62f, sy = .05f, sz = .28f), 0xa9744a)
        for (i in 0 until 14) ball(m, -.48f + (i % 7) * .16f, .45f, -.08f + (i / 7) * .2f, .075f, .075f, .075f, if (i % 7 < 3) 0xe8453a else if (i % 7 < 5) 0xffb13c else 0x7fbf52, gloss = .6f)
        for (x in floatArrayOf(-.35f, .35f)) D(Shapes.box, M(m, x, .15f, .02f, sx = .2f, sy = .15f, sz = .2f), 0xc9a06a)
    },
    Motif("work", "The work", """\b(work\w*|meetings?|inbox|email\w*|deadline|office|yes to|calls?\b(?! (mum|mom|dad)))""") { m ->
        D(Shapes.box, M(m, 0f, .44f, 0f, sx = .62f, sy = .035f, sz = .3f), 0xa9744a)
        for (x in floatArrayOf(-.54f, .54f)) for (z in floatArrayOf(-.22f, .22f)) post(m, x, z, .42f, .025f, 0x70492c)
        D(Shapes.box, M(m, -.15f, .74f, -.08f, -.08f, 0f, 0f, .27f, .18f, .018f), 0x35455a, gloss = .8f)
        D(Shapes.box, M(m, -.15f, .74f, -.06f, -.08f, 0f, 0f, .23f, .14f, .006f), 0x9fd6ff, em = .8f)
        post(m, -.15f, -.09f, .6f, .025f, 0x35455a)
        for (i in 0 until 7) D(Shapes.box, M(m, .34f, .49f + i * .035f, 0f, 0f, i * .4f, 0f, .16f, .014f, .2f), 0xfbf6ec)
        for (i in 0 until 3) {
            val a = tm * .8f + i * 2.1f
            D(Shapes.box, M(m, cos(a) * .5f, 1.1f + sin(tm * 1.7f + i) * .14f, sin(a) * .25f, .4f, a, .2f, .09f, .006f, .12f), 0xfbf6ec, em = .4f)
        }
    },
    Motif("money", "The rent", """\b(rent|money|pay\w*|bills?|budget)\b""") { m ->
        D(Shapes.cylinder, M(m, 0f, .02f, 0f, sx = .26f, sy = .5f, sz = .26f), 0xbfe2f0, gloss = 1f, em = .2f, alpha = .6f)
        for (i in 0 until 9) D(Shapes.cylinder, M(m, sin(i * 3f) * .08f, .05f + i * .035f, cos(i * 5f) * .08f, sx = .13f, sy = .025f, sz = .13f), 0xf2c14a, gloss = 1f, em = .15f)
        D(Shapes.ring, M(m, 0f, .55f, 0f, PI / 2, 0f, 0f, .25f, .25f, .6f), 0x8a6a3f)
        D(Shapes.cylinder, M(m, .45f, .02f + abs(sin(tm * 2f)) * .12f, .1f, PI / 2, .4f, 0f, .11f, .04f, .11f), 0xf2c14a, gloss = 1f, em = .2f)
    },
    Motif("phone", "The phone", """\b(phone|screen|scroll\w*)\b""") { m ->
        val p = M(m, 0f, .02f, 0f, -.25f, .3f, 0f)
        D(Shapes.box, M(p, 0f, .42f, 0f, sx = .22f, sy = .42f, sz = .035f), 0x28303f, gloss = .8f)
        D(Shapes.box, M(p, 0f, .42f, .037f, sx = .19f, sy = .36f, sz = .006f), 0x6f7f9a, em = .25f)
        D(Shapes.dot, M(p, 0f, .42f, .05f, sx = .07f, sy = .07f, sz = .01f), 0xc9d2e4, em = .5f)
    },
    Motif("people", "Company", """\b(mum|mom|dad|gran|granny|grandma|grandpa|friends?|family|kids?|son|daughter|niece|nephew|partner|we|together)\b""") { m ->
        person(m, -.24f, 0f, ry = .3f, dress = 0x2f8f6b, band = 0xffd15c, wrap = 0xe0655f, s = .72f)
        person(m, .26f, .05f, ry = -.3f, dress = 0x4f7fd8, band = 0xf4ead8, hat = 0xd9b46a, s = .66f)
        heart(m, .02f, 1.18f)
    },
    Motif("trees", "The trees", """\b(trees?|park|forest|outside|garden|woods)\b""") { m ->
        stamp(proto("motif-oak") { tree(Tree.OAK, 0f, 0f) }, M(m, -.22f, 0f, 0f, sx = .34f))
        stamp(proto("motif-blossom") { tree(Tree.BLOSSOM, 0f, 0f) }, M(m, .38f, 0f, .12f, 0f, 1f, 0f, .24f))
    },
    Motif("flowers", "Something glad", """\b(flowers?|bloom\w*|spring|grateful|glad|happy|lovely|good one)\b""") { m ->
        stamp(proto("motif-posy") { border(0f, 0f, .7f, .4f, 26, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.GOLD, Bloom.LAVENDER, Bloom.BLUE)) }, M(m, sx = .78f))
    },
    Motif("bike", "The bike", """\b(bike|bicycle|cycl\w*)\b""") { m ->
        val p = M(m, 0f, 0f, 0f, 0f, .25f, 0f)
        for (x in floatArrayOf(-.38f, .38f)) {
            D(Shapes.ring, M(p, x, .28f, 0f, 0f, 0f, tm, .28f, .28f, .55f), 0x35455a)
            for (i in 0 until 4) {
                val a = i * PI / 4 + tm
                rod(p, v(x - cos(a) * .27f, .28f - sin(a) * .27f, 0f), v(x + cos(a) * .27f, .28f + sin(a) * .27f, 0f), .006f, 0xaab4c4)
            }
        }
        for ((a, b) in listOf(
            v(-.38f, .28f, 0f) to v(-.05f, .3f, 0f), v(-.05f, .3f, 0f) to v(-.18f, .6f, 0f), v(-.18f, .6f, 0f) to v(.24f, .62f, 0f),
            v(-.05f, .3f, 0f) to v(.24f, .62f, 0f), v(.38f, .28f, 0f) to v(.22f, .72f, 0f), v(-.38f, .28f, 0f) to v(-.18f, .6f, 0f)
        )) rod(p, a, b, .022f, 0xe0574c)
        D(Shapes.box, M(p, -.19f, .64f, 0f, sx = .09f, sy = .025f, sz = .04f), 0x3a2a1a)
        rod(p, v(.22f, .72f, -.14f), v(.22f, .72f, .14f), .018f, 0x35455a)
    },
    Motif("bus", "The journey", """\b(bus|drive|drove|car|trip|travel\w*|train|ride)\b""") { m ->
        stamp(proto("motif-bus") { minibus(0f, 0f, 0f, 0f, null) }, M(m, 0f, 0f, 0f, 0f, .2f, 0f, .42f))
    },
    Motif("pet", "A friend with four legs", """\b(dog|puppy|cat|kitten)\b""") { m ->
        stamp(proto("motif-pet") { dog(-.35f, 0f, .4f, true); cat(.4f, 0f, .1f, -.3f) }, M(m, sx = .8f))
    },
    Motif("cake", "Something sweet", """\b(cake|bak\w*|birthday|cinnamon|cook\w*|bread)\b""") { m ->
        D(Shapes.cylinder, M(m, 0f, .02f, 0f, sx = .42f, sy = .24f, sz = .42f), 0xd99a62)
        D(Shapes.cylinder, M(m, 0f, .26f, 0f, sx = .43f, sy = .07f, sz = .43f), 0xffd9e4, gloss = .5f)
        D(Shapes.cylinder, M(m, 0f, .33f, 0f, sx = .28f, sy = .18f, sz = .28f), 0xd99a62)
        D(Shapes.cylinder, M(m, 0f, .51f, 0f, sx = .29f, sy = .06f, sz = .29f), 0xffd9e4, gloss = .5f)
        post(m, 0f, 0f, .78f, .018f, 0x6fb4e8)
        D(Shapes.cone, M(m, 0f, .78f, 0f, sx = .045f, sy = .13f + .02f * sin(tm * 11f), sz = .045f), 0xffb02e, em = 1f)
    },
    Motif("music", "The music", """\b(music|song|radio|sing\w*|danc\w*)\b""") { m ->
        D(Shapes.box, M(m, 0f, .3f, 0f, sx = .45f, sy = .28f, sz = .18f), 0xb9774a, gloss = .4f)
        D(Shapes.disc, M(m, -.17f, .3f, .19f, PI / 2, 0f, 0f, .16f), 0x3a2a1a)
        D(Shapes.box, M(m, .23f, .4f, .19f, sx = .15f, sy = .07f, sz = .01f), 0xffe7ab, em = .7f)
        rod(m, v(.3f, .56f, 0f), v(.55f, 1.05f, 0f), .01f, 0x8a8f99)
        for (i in 0 until 3) {
            val k = (tm * .35f + i / 3f) % 1f
            val p = M(m, -.3f + i * .28f + sin(tm * 2f + i) * .08f, .7f + k * .6f, 0f)
            ball(p, 0f, 0f, 0f, .055f, .042f, .042f, 0x4a4fa8, em = .5f)
            rod(p, v(.05f, 0f, 0f), v(.05f, .2f, 0f), .009f, 0x4a4fa8)
        }
    },
    Motif("hills", "The hills", """\b(hills?|mountains?|climb\w*|hike\w*)\b""") { m ->
        for (p in listOf(floatArrayOf(-.3f, .95f, .5f), floatArrayOf(.3f, .7f, .42f), floatArrayOf(.02f, .5f, .34f))) {
            val x = p[0]; val h = p[1]; val r = p[2]
            D(Shapes.cone, M(m, x, 0f, x * x - .1f, sx = r, sy = h, sz = r * .7f), 0x7fa06a, rim = .4f)
            D(Shapes.cone, M(m, x, h * .68f, x * x - .1f, sx = r * .33f, sy = h * .33f, sz = r * .25f), 0xf4f9ff, em = .25f)
        }
    },
    Motif("fire", "The fire", """\b(fire|candle|camp\w*)\b""") { m ->
        stamp(proto("motif-fire") { fire(0f, 0f) }, M(m, sx = .6f))
        D(Shapes.cone, M(m, 0f, .08f, 0f, 0f, tm, 0f, .14f, .45f + .06f * sin(tm * 13f), .14f), 0xffae3a, em = 1f)
    }
)

private val SENTENCE = Regex("""[^.!?\n]+[.!?]*""")

/** The motifs in a piece of writing, in the order they come up, each with the sentence that called it. */
fun motifsIn(text: String, max: Int = 5): List<FoundMotif> {
    val sentences = SENTENCE.findAll(text).map { it.value.trim() }.toList()
    val found = MOTIFS.mapNotNull { m ->
        val at = m.words.find(text) ?: return@mapNotNull null
        FoundMotif(m, at.range.first, sentences.firstOrNull { m.words.containsMatchIn(it) }.orEmpty())
    }.sortedBy { it.at }
    var standing = 0
    return found.filter { it.motif.flat || standing++ < max }
}

fun motif(id: String): Motif = MOTIFS.first { it.id == id }
