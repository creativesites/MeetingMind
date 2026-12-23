package com.craftflowtechnologies.meetingmind.feature.world.kit

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Mat
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Paint2D
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import kotlin.math.abs

/* ---------- painted words ---------- */

/** A line on a sign: the words, their size in the sign's pixels, and a colour (0xRRGGBB). */
data class Line(val text: String, val size: Float, val color: Int? = null, val face: Face = Face.DISPLAY)

/** Lines centred on the surface, shrunk to fit. */
fun Paint2D.words(lines: List<Line>, ink: Int) {
    if (lines.isEmpty()) return
    val need = lines.sumOf { (it.size * 1.18f).toDouble() }.toFloat()
    val k = minOf(1f, (height - 20f) / need)
    var y = (height - need * k) / 2f
    for (l in lines) {
        val size = l.size * k
        var fit = size
        val w = measure(l.text, fit, l.face)
        if (w > width - 44f) fit = fit * (width - 44f) / w
        text(l.text, width / 2f, y + size * .59f + fit * .35f, fit, argb(l.color ?: ink), l.face)
        y += size * 1.18f
    }
}

/** A painted board: a wooden or tin plank with words on it. */
fun Draw.board(
    p: Mat?, x: Float, y: Float, z: Float, w: Float, h: Float, lines: List<Line>,
    bg: Int = 0xf7ecd2, ink: Int = 0x3a2a1a, edge: Int = 0x7a5230, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f, em: Float = 0f
) {
    val m = M(p, x, y, z, rx, ry, rz)
    D(Shapes.box, M(m, 0f, 0f, -.035f, sx = w / 2 + .04f, sy = h / 2 + .04f, sz = .03f), edge)
    picture(M(m, 0f, 0f, .004f), "board|$bg|$ink|$w|$h|$lines", w, h, em = em) {
        rect(0f, 0f, width, height, argb(bg))
        strokeRect(5f, 5f, width - 10f, height - 10f, argb(edge), 10f)
        words(lines, ink)
    }
}

/** A board on one or two posts. */
fun Draw.postSign(
    p: Mat?, x: Float, z: Float, w: Float, h: Float, lines: List<Line>,
    y: Float = 0f, lift: Float = .75f, bg: Int = 0xf7ecd2, ink: Int = 0x3a2a1a, edge: Int = 0x7a5230
) {
    for (s in if (w > 1.1f) floatArrayOf(-1f, 1f) else floatArrayOf(0f)) D(Shapes.cylinder, M(p, x + s * w * .34f, y, z - .06f, sx = .05f, sy = lift, sz = .05f), 0x70492c)
    board(p, x, y + lift + h / 2 - .05f, z, w, h, lines, bg = bg, ink = ink, edge = edge)
}

/** A place's name board, with leaves and flowers along the top. */
fun Draw.crest(x: Float, z: Float, title: String, line: String, w: Float = 2.2f, lift: Float = .8f, y0: Float = 0f) {
    val y = y0 + lift
    for (s in floatArrayOf(-1f, 1f)) {
        rod(null, v(x + s * w * .4f, y0, z - .08f), v(x + s * w * .4f, y + .75f, z - .08f), .065f, 0x7a5230)
        ball(null, x + s * w * .4f, y + .8f, z - .08f, .09f, .09f, .09f, 0xd9a441, gloss = .8f)
    }
    D(Shapes.box, M(null, x, y + .33f, z - .05f, sx = w / 2 + .06f, sy = .46f, sz = .04f), 0x6d4526)
    picture(M(null, x, y + .33f, z), "crest|$title|$line|$w", w, .82f, pxWidth = 640) {
        gradient(0f, 0f, width, height, intArrayOf(argb(0xb57a45), argb(0x95602f)))
        for (i in 1 until 7) {
            val pts = FloatArray(((width / 32).toInt() + 2) * 2)
            var k = 0
            var px = 0f
            while (k < pts.size) { pts[k++] = px; pts[k++] = i * height / 7 + sin(px * .02f + i * 2) * 4; px += 32f }
            line(pts, argb(0x46280f, .28f), 2f)
        }
        strokeRect(12f, 12f, width - 24f, height - 24f, argb(0xf7e2b0), 5f)
        words(listOf(Line(title, 116f, 0xfff8e4), Line(line, 58f, 0xffefc4)), 0xffffff)
    }
    for (i in 0 until 9) {
        val px = x - w * .48f + i * w * .12f
        D(Shapes.leaf, M(null, px, y + .78f + sin(i * 2f) * .03f, z - .02f, 1.2f, i * 1.7f, 0f, .08f, .05f, .13f), if (i % 2 != 0) 0x5aa64c else 0x77bd58)
        if (i % 3 == 1) {
            val colour = intArrayOf(0xff8fb3, 0xffd23c, 0xff6f61)[(i / 3) % 3]
            for (p in 0 until 5) D(Shapes.petal, M(M(null, px, y + .8f, z + .03f, PI / 2, 0f, 0f), 0f, 0f, 0f, 0f, p / 5f * TAU, 0f, .05f, .05f, .085f), colour, em = .25f)
            ball(null, px, y + .8f, z + .06f, .028f, .028f, .02f, 0xfff2a8, em = .4f)
        }
    }
}

/* ---------- people ---------- */

val dressShape = Shapes.lathe(listOf(.02f to 0f, .4f to 0f, .34f to .28f, .22f to .66f, .17f to .8f, .02f to .84f), 20)

fun Draw.person(
    p: Mat?, x: Float, z: Float, y: Float = 0f, ry: Float = 0f, s: Float = 1f,
    dress: Int = 0xe0655f, band: Int = 0xffd15c, wrap: Int = 0x2f8f6b, hat: Int? = null, skin: Int = 0x8a5636,
    wave: Boolean = false, hop: Float = 0f
) {
    val bob = abs(sin(tm * 2.2f + x)) * .025f + hop
    val m = M(p, x, y + bob, z, 0f, ry, 0f, s)
    D(dressShape, m, dress, rim = .3f)
    for ((h, r) in listOf(.14f to .385f, .36f to .32f)) D(Shapes.ring, M(m, 0f, h, 0f, PI / 2, 0f, 0f, r, r, .45f), band, rim = .2f)
    ball(m, 0f, 1.07f, 0f, .25f, .26f, .24f, skin, rim = .3f)
    for (side in floatArrayOf(-1f, 1f)) {
        ball(m, side * .085f, 1.1f, .225f, .032f, .042f, .02f, 0x1b1020, rim = 0f, gloss = 1f)
        ball(m, side * .15f, 1.02f, .2f, .05f, .032f, .02f, 0xb5655a, rim = 0f)
        val hx = side * .42f
        val hy = if (wave && side > 0) 1.15f + sin(tm * 8f) * .1f else .55f + sin(tm * 2f + side) * .03f
        rod(m, v(side * .17f, .72f, 0f), v(hx, hy, .06f), .055f, skin)
        ball(m, hx, hy, .06f, .07f, .07f, .07f, skin)
    }
    D(Shapes.arc, M(m, 0f, 1.005f, .232f, 0f, 0f, PI, .06f, .045f, .05f), 0x4a1f20, rim = 0f)
    if (hat != null) {
        D(Shapes.cylinder, M(m, 0f, 1.25f, 0f, sx = .38f, sy = .04f, sz = .38f), hat)
        ball(m, 0f, 1.29f, 0f, .22f, .14f, .22f, hat)
    } else {
        ball(m, 0f, 1.25f, -.03f, .27f, .16f, .26f, wrap, rim = .4f)
        ball(m, .12f, 1.38f, 0f, .1f, .08f, .09f, wrap, rim = .4f)
    }
}

/* ---------- animals ---------- */

fun Draw.chicken(x: Float, z: Float, ry: Float, peck: Boolean, colour: Int) {
    val m = M(null, x, 0f, z, 0f, ry, 0f)
    val h = if (peck) abs(sin(tm * 5f + x * 7f)) * .12f else 0f
    for (s in floatArrayOf(-1f, 1f)) rod(m, v(s * .06f, 0f, 0f), v(s * .06f, .16f, 0f), .018f, 0xe8a33a)
    ball(m, 0f, .28f, 0f, .15f, .14f, .2f, colour, rim = .5f)
    ball(m, 0f, .36f, -.2f, .06f, .11f, .09f, colour)
    ball(m, 0f, .46f - h, .16f + h * .6f, .085f, .09f, .085f, colour, rim = .5f)
    ball(m, 0f, .56f - h, .16f + h * .6f, .025f, .045f, .06f, 0xd9453b)
    D(Shapes.cone, M(m, 0f, .45f - h, .23f + h * .6f, PI / 2, 0f, 0f, .035f, .09f, .035f), 0xf2a33a)
    for (s in floatArrayOf(-1f, 1f)) ball(m, s * .06f, .48f - h, .21f + h * .6f, .014f, .016f, .012f, 0x17101a, rim = 0f)
}

fun Draw.dog(x: Float, z: Float, ry: Float, awake: Boolean) {
    val m = M(null, x, if (awake) .12f else 0f, z, 0f, ry, 0f)
    val c = 0xc98a4b
    if (awake) for ((a, b) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) rod(m, v(a * .12f, -.12f, b * .2f), v(a * .11f, .18f, b * .18f), .045f, c)
    ball(m, 0f, .22f, 0f, .2f, if (awake) .2f else .17f, .34f, c, rim = .4f)
    val hy = if (awake) .52f else .2f
    ball(m, 0f, hy, .36f, .17f, .16f, .17f, c, rim = .4f)
    ball(m, 0f, hy - .05f, .52f, .08f, .07f, .09f, 0xf0d7b5)
    ball(m, 0f, hy - .02f, .6f, .035f, .03f, .025f, 0x21140f)
    for (s in floatArrayOf(-1f, 1f)) {
        ball(m, s * .15f, hy + .08f, .32f, .06f, .13f, .04f, 0x8a5530)
        if (awake) ball(m, s * .065f, hy + .04f, .51f, .022f, .028f, .015f, 0x17101a, rim = 0f)
        else rod(m, v(s * .04f, hy + .04f, .52f), v(s * .1f, hy + .04f, .5f), .008f, 0x17101a)
    }
    rod(m, v(0f, .3f, -.32f), v(sin(tm * if (awake) 13f else 2f) * .14f, .55f, -.5f), .035f, c)
}

fun Draw.cat(x: Float, y: Float, z: Float, ry: Float) {
    val m = M(null, x, y, z, 0f, ry, 0f)
    val c = 0x6b6470
    ball(m, 0f, .17f, 0f, .15f, .15f, .24f, c, rim = .4f)
    ball(m, 0f, .34f, .18f, .12f, .11f, .11f, c, rim = .4f)
    for (s in floatArrayOf(-1f, 1f)) {
        D(Shapes.cone, M(m, s * .07f, .42f, .18f, 0f, 0f, s * -.3f, .04f, .09f, .04f), c)
        ball(m, s * .045f, .35f, .285f, .018f, .022f, .012f, 0xb8e35a, em = .6f)
    }
    ball(m, 0f, .31f, .29f, .018f, .014f, .012f, 0xe58c9a)
    rod(m, v(0f, .16f, -.22f), v(sin(tm * 1.8f) * .18f, .42f, -.34f), .028f, c)
}

/* ---------- places people build ---------- */

fun Draw.hut(x: Float, z: Float, s: Float, door: Int = 0x4a2f20) {
    val m = M(null, x, 0f, z, 0f, -x * .18f, 0f, s)
    D(Shapes.cylinder, M(m, sx = .95f, sy = 1.3f, sz = .95f), 0xc58a5c, rim = .2f)
    D(Shapes.cone, M(m, 0f, 1.02f, 0f, sx = 1.3f, sy = 1.15f, sz = 1.3f), 0xc9a45a, rim = .4f)
    for ((y, r) in listOf(1.08f to 1.27f, 1.45f to .86f, 1.82f to .43f)) D(Shapes.ring, M(m, 0f, y, 0f, PI / 2, 0f, 0f, r, r, .5f), 0xa8853f)
    D(Shapes.box, M(m, 0f, .45f, .9f, sx = .24f, sy = .45f, sz = .05f), door)
    D(Shapes.disc, M(m, .5f, .75f, .77f, PI / 2, .57f, 0f, .13f), 0x3a2418)
}

fun Draw.fire(x: Float, z: Float) {
    for (k in 0 until 9) {
        val a = k / 9f * TAU
        D(Shapes.low, M(null, x + cos(a) * .5f, .07f, z + sin(a) * .5f, 0f, a, 0f, .15f, .11f, .12f), 0x9a9c95)
    }
    for (k in 0 until 3) D(Shapes.cylinder, M(null, x, .1f, z, PI / 2 - .25f, k * 2.1f, 0f, .08f, .6f, .08f), 0x5d4033)
    for (k in 0 until 3) {
        val f = 1 + sin(tm * 9f + k * 2) * .16f
        D(
            Shapes.cone,
            M(null, x + (k - 1) * .12f, .1f, z + if (k == 1) .05f else -.05f, 0f, 0f, sin(tm * 7f + k) * .12f, .19f - (if (k != 1) .05f else 0f), (.75f - (if (k != 1) .25f else 0f)) * f, .19f - (if (k != 1) .05f else 0f)),
            intArrayOf(0xff8a3c, 0xffc23e, 0xff6a3c)[k], em = 1f, noCast = true
        )
    }
}

fun Draw.minibus(x: Float, y: Float, z: Float, ry: Float, slogan: String?) {
    val m = M(null, x, y + abs(sin(tm * 9f)) * .015f, z, 0f, ry, 0f)
    val c = 0x4f9fd8
    D(Shapes.box, M(m, 0f, .68f, 0f, sx = 1.15f, sy = .4f, sz = .55f), c, gloss = .7f, rim = .4f)
    D(Shapes.box, M(m, -.1f, 1.24f, 0f, sx = 1f, sy = .22f, sz = .53f), c, gloss = .7f)
    ball(m, .92f, 1.02f, 0f, .28f, .4f, .52f, c, gloss = .7f)
    D(Shapes.box, M(m, 0f, .62f, 0f, sx = 1.16f, sy = .07f, sz = .56f), 0xf7f4ea)
    for (i in 0 until 4) D(Shapes.box, M(m, -.82f + i * .48f, 1.23f, .535f, sx = .19f, sy = .15f, sz = .01f), 0xcdeeff, gloss = 1f, em = .2f)
    D(Shapes.box, M(m, 1.14f, 1.05f, 0f, 0f, 0f, .55f, .02f, .2f, .45f), 0xcdeeff, gloss = 1f, em = .2f)
    for (s in floatArrayOf(-1f, 1f)) ball(m, 1.16f, .68f, s * .34f, .06f, .08f, .1f, 0xffe9a0, em = .9f)
    for (a in floatArrayOf(-.72f, .72f)) for (s in floatArrayOf(-1f, 1f)) {
        D(Shapes.sphere, M(m, a, .28f, s * .55f, sx = .27f, sy = .27f, sz = .12f), 0x22202a)
        D(Shapes.sphere, M(m, a, .28f, s * .64f, sx = .12f, sy = .12f, sz = .05f), 0xd9d9e0, gloss = 1f)
    }
    D(Shapes.box, M(m, -.3f, 1.5f, 0f, sx = .5f, sy = .03f, sz = .4f), 0x70492c)
    for ((col, a, h) in listOf(Triple(0xe0655f, -.6f, .16f), Triple(0xf2c94c, -.2f, .2f), Triple(0x8a5a36, .1f, .13f)))
        D(Shapes.box, M(m, a, 1.53f + h, 0f, 0f, a, 0f, .19f, h, .25f), col, rim = .4f)
    if (slogan != null) board(m, -.1f, .87f, .562f, 1.5f, .2f, listOf(Line(slogan, 76f)), bg = 0xf7f4ea, ink = 0x1d3f8f, edge = 0xf7f4ea)
}

fun Draw.canoe(x: Float, y: Float, z: Float, ry: Float, colour: Int) {
    val m = M(null, x, y, z, 0f, ry, 0f)
    D(Shapes.sphere, M(m, 0f, .1f, 0f, sx = 1.35f, sy = .24f, sz = .36f), colour, gloss = .3f, rim = .4f)
    D(Shapes.sphere, M(m, 0f, .24f, 0f, sx = 1.12f, sy = .1f, sz = .27f), 0x3f2a1c, rim = 0f)
    for (s in floatArrayOf(-1f, 1f)) ball(m, s * 1.28f, .22f, 0f, .16f, .1f, .08f, colour)
}

fun Draw.goat(x: Float, z: Float, ry: Float, colour: Int, y: Float = 0f) {
    val m = M(null, x, y, z, 0f, ry, 0f)
    val n = sin(tm * 1.7f + x) * .05f
    for ((a, b) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) rod(m, v(a * .15f, 0f, b * .26f), v(a * .13f, .34f, b * .24f), .04f, 0x6b5848)
    ball(m, 0f, .48f, 0f, .23f, .22f, .38f, colour, rim = .4f)
    ball(m, 0f, .7f + n, .4f, .14f, .15f, .17f, colour, rim = .4f)
    ball(m, 0f, .65f + n, .55f, .08f, .08f, .08f, 0xd8c3ab)
    for (s in floatArrayOf(-1f, 1f)) {
        rod(m, v(s * .06f, .82f + n, .38f), v(s * .13f, .98f + n, .28f), .025f, 0xcbb892)
        ball(m, s * .17f, .75f + n, .36f, .1f, .035f, .05f, colour)
        ball(m, s * .07f, .74f + n, .53f, .02f, .024f, .015f, 0x17101a, rim = 0f)
    }
    rod(m, v(0f, .55f, -.36f), v(0f, .72f, -.46f), .03f, colour)
}

fun Draw.cow(x: Float, z: Float, ry: Float) {
    val m = M(null, x, 0f, z, 0f, ry, 0f)
    val n = sin(tm * 1.2f) * .06f
    for ((a, b) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) rod(m, v(a * .28f, 0f, b * .46f), v(a * .26f, .55f, b * .42f), .085f, 0x8a4b2c)
    ball(m, 0f, .8f, 0f, .45f, .42f, .7f, 0xa85c34, rim = .4f)
    ball(m, .25f, .95f, -.1f, .24f, .2f, .26f, 0xf2e6d4)
    ball(m, 0f, 1.25f, .3f, .18f, .2f, .2f, 0xa85c34)
    ball(m, 0f, 1.05f + n, .75f, .24f, .24f, .27f, 0xa85c34, rim = .4f)
    ball(m, 0f, .95f + n, .96f, .17f, .13f, .13f, 0xe9b9a0)
    for (s in floatArrayOf(-1f, 1f)) {
        rod(m, v(s * .12f, 1.24f + n, .72f), v(s * .42f, 1.46f + n, .7f), .035f, 0xefe6cf)
        ball(m, s * .27f, 1.12f + n, .68f, .13f, .06f, .07f, 0x8a4b2c)
        ball(m, s * .11f, 1.12f + n, .99f, .03f, .035f, .02f, 0x17101a, rim = 0f)
    }
    val tail = sin(tm * 2f) * .18f
    rod(m, v(0f, 1f, -.66f), v(tail, .35f, -.86f), .025f, 0x8a4b2c)
    ball(m, tail, .33f, -.86f, .06f, .09f, .06f, 0x3a2418)
}

/** [lift] 0..1 raises the trunk to spray. */
fun Draw.elephant(x: Float, y: Float, z: Float, ry: Float, lift: Float) {
    val m = M(null, x, y, z, 0f, ry, 0f)
    val c = 0x8d8b96
    for ((a, b) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) D(Shapes.cylinder, M(m, a * .42f, 0f, b * .55f, sx = .24f, sy = .9f, sz = .24f), c, rim = .35f)
    ball(m, 0f, 1.25f, 0f, .72f, .68f, .98f, c, rim = .35f)
    ball(m, 0f, 1.55f, .95f, .46f, .48f, .44f, c, rim = .35f)
    for (s in floatArrayOf(-1f, 1f)) {
        D(Shapes.sphere, M(m, s * .55f, 1.58f, .82f, 0f, s * (.5f + sin(tm * 2.2f) * .22f), 0f, .34f, .46f, .06f), 0x9d98a6, rim = .35f)
        ball(m, s * .19f, 1.7f, 1.34f, .045f, .055f, .035f, 0x17101a, rim = 0f, gloss = 1f)
        rod(m, v(s * .2f, 1.32f, 1.28f), v(s * .27f, 1.02f, 1.62f), .055f, 0xf4ecd8)
    }
    var p = v(0f, 1.45f, 1.34f)
    for (i in 1..6) {
        val k = i / 6f
        val q = v(sin(tm * 1.6f) * .08f * k, 1.45f - k * 1.05f + lift * k * k * 2.1f, 1.34f + sin(k * PI * .6f) * .42f + lift * k * .25f)
        val r = .17f - k * .09f
        rod(m, p, q, r, c, rim = .35f)
        ball(m, q.x, q.y, q.z, r, r, r, c, rim = .35f)
        p = q
    }
    rod(m, v(0f, 1.5f, -.95f), v(sin(tm * 2f) * .1f, .8f, -1.1f), .035f, c)
}

fun Draw.hippo(x: Float, y: Float, z: Float, ry: Float) {
    val m = M(null, x, y, z, 0f, ry, 0f)
    val c = 0x8a7688
    fun part(px: Float, py: Float, pz: Float, sx: Float, sy: Float, sz: Float, colour: Int = c) = ball(m, px, py, pz, sx, sy, sz, colour, rim = .5f, gloss = .4f)
    part(0f, .05f, -.6f, .5f, .3f, .6f); part(0f, .18f, 0f, .36f, .3f, .34f); part(0f, .08f, .34f, .34f, .2f, .3f, 0xa58a98)
    for (s in floatArrayOf(-1f, 1f)) {
        ball(m, s * .24f, .47f, -.08f, .07f, .11f, .05f, c)
        ball(m, s * .18f, .4f, .14f, .085f, .085f, .08f, c)
        ball(m, s * .18f, .41f, .215f, .038f, .045f, .025f, 0x17101a, rim = 0f, gloss = 1f)
        ball(m, s * .14f, .24f, .6f, .045f, .04f, .035f, 0x4b3a4a)
    }
}
