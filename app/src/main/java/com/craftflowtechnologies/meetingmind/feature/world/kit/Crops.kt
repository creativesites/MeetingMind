package com.craftflowtechnologies.meetingmind.feature.world.kit

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import kotlin.math.abs

/** Growing things, built once and scaled as they grow. */
enum class Crop { CORN, SUNFLOWER, HERB, ROSE, LETTUCE, TOMATO, AUBERGINE, PEPPER }

private fun Draw.buildCrop(kind: Crop) {
    fun fruit(n: Int, step: Float, y: Float, rows: Float, sx: Float, sy: Float, colours: IntArray) {
        for (i in 0 until n) {
            val a = i * step
            D(Shapes.dot, M(null, cos(a) * .17f, y + (i % 3) * rows, abs(sin(a)) * .18f, sx = sx, sy = sy, sz = sx), colours[i % colours.size], gloss = .9f, rim = .5f)
        }
    }
    when (kind) {
        Crop.CORN -> {
            rod(null, v(0f, 0f, 0f), v(0f, 1.1f, 0f), .032f, 0x7fa94a)
            for (i in 0 until 5) {
                val y = .2f + i * .18f; val a = i * 2.4f
                D(Shapes.leaf, aim(cos(a) * .17f, y + .06f, sin(a) * .17f, v(cos(a) * .5f, 1f, sin(a) * .5f).normalized(), a + PI / 2, .08f, .08f, .27f), 0x8fc250, rim = .4f)
            }
            D(Shapes.dot, M(null, .07f, .6f, .03f, 0f, 0f, -.2f, .065f, .16f, .065f), 0xf7cd45, gloss = .4f)
            rod(null, v(0f, 1.1f, 0f), v(0f, 1.32f, 0f), .012f, 0xead9a0)
        }
        Crop.SUNFLOWER -> sunflower(0f, 0f, .85f)
        Crop.HERB -> canopy(0f, .2f, 0f, .22f, intArrayOf(0x4f9f4a, 0x6cb853, 0x3f8a45), 46, .85f, .075f)
        Crop.ROSE -> roses(0f, 0f, .27f, 0xff7fa8)
        Crop.LETTUCE -> {
            for (i in 0 until 9) {
                val a = i * 2.4f; val o = if (i < 6) 1f else .5f
                D(Shapes.petal, M(null, 0f, .02f + if (i > 5) .05f else 0f, 0f, -.35f - if (i > 5) .5f else 0f, a, 0f, .17f * o, .2f, .2f * o), if (i % 2 != 0) 0x86c955 else 0xa4dc68, rim = .4f)
            }
            D(Shapes.puff, M(null, 0f, .1f, 0f, sx = .08f, sy = .07f, sz = .08f), 0xc4e884)
        }
        Crop.TOMATO -> {
            canopy(0f, .24f, 0f, .2f, intArrayOf(0x3f8a3f, 0x52a047), 30, .9f, .07f)
            fruit(6, 1.9f, .18f, .1f, .065f, .065f, intArrayOf(0xef4634))
        }
        Crop.AUBERGINE -> {
            canopy(0f, .24f, 0f, .2f, intArrayOf(0x4f9450, 0x66a850), 30, .9f, .07f)
            fruit(4, 1.6f, .19f, .06f, .055f, .12f, intArrayOf(0x7d3f96))
        }
        Crop.PEPPER -> {
            canopy(0f, .24f, 0f, .2f, intArrayOf(0x3f8a45, 0x58a84c), 30, .9f, .07f)
            fruit(5, 2.2f, .17f, .08f, .055f, .08f, intArrayOf(0xff8f2e, 0xffd23c))
        }
    }
}

fun Draw.crop(kind: Crop, x: Float, y: Float, z: Float, s: Float, tint: V3 = V3(1f, 1f, 1f)) {
    if (s > .04f) stamp(proto("crop-$kind") { buildCrop(kind) }, M(null, x, y, z, 0f, x * 3 + z, 0f, s), tint)
}

fun Draw.lilyPad(x: Float, y: Float, z: Float, ry: Float, s: Float) =
    stamp(proto("lily") {
        D(Shapes.disc, M(null, 0f, 0f, 0f, sx = .22f), 0x4fa35c, noCast = true, rim = .1f)
        D(Shapes.disc, M(null, .2f, .004f, .14f, sx = .14f), 0x5fb468, noCast = true)
    }, M(null, x, y, z, 0f, ry, 0f, s))

fun Draw.lotus(x: Float, y: Float, z: Float, ry: Float, s: Float) =
    stamp(proto("lotus") {
        for (r in 0 until 2) for (i in 0 until 7)
            D(Shapes.petal, M(M(null, 0f, 0f, 0f, 0f, i / 7f * TAU + r * .45f, 0f), 0f, 0f, 0f, -.35f - r * .5f, 0f, 0f, .11f - r * .02f, .12f, .17f - r * .04f), if (r != 0) 0xffc9de else 0xff9cc2, em = .3f)
        D(Shapes.dot, M(null, 0f, .07f, 0f, sx = .05f), 0xffd54a, em = .4f)
    }, M(null, x, y, z, 0f, ry, 0f, s))

/** [food] draws a fish off its round towards a spot; [pull] from 0 to 1 is how much. */
fun Draw.koi(cx: Float, cz: Float, y: Float, i: Int, food: Pair<Float, Float>? = null, pull: Float = 0f) {
    val phase = (if (reduced) 0f else t * (.5f + i * .12f)) + i * 3.1f
    var x = cx + cos(phase) * (.55f - i * .08f); var z = cz + sin(phase) * (.42f - i * .05f)
    var heading = kotlin.math.atan2(-sin(phase), cos(phase) * .8f)
    if (food != null && pull > 0f) {
        val a = i * 1.9f + tm * 1.6f
        x += (food.first + cos(a) * .17f - x) * pull; z += (food.second + sin(a) * .17f - z) * pull
        if (pull > .5f) heading = kotlin.math.atan2(-cos(a), -sin(a))
    }
    val m = M(null, x, y, z, 0f, heading, 0f)
    val c = if (i % 2 != 0) 0xff7a2e else 0xfff3e6
    D(Shapes.dot, M(m, sx = .065f, sy = .025f, sz = .15f), c, em = .35f, noCast = true)
    D(Shapes.dot, M(m, 0f, .008f, .04f, sx = .045f, sy = .022f, sz = .05f), if (i % 2 != 0) 0xfff3e6 else 0xff7a2e, em = .35f, noCast = true)
    D(Shapes.leaf, M(m, 0f, 0f, -.18f, 0f, sin(tm * 9f + i) * .5f, 0f, .09f, .02f, .09f), c, em = .35f, noCast = true)
}

fun Draw.littleBird(x: Float, y: Float, z: Float, ry: Float, colour: Int) {
    val m = M(null, x, y + if (reduced) 0f else abs(sin(t * 4f + x)) * .03f, z, 0f, ry, 0f)
    ball(m, 0f, .09f, 0f, .085f, .085f, .11f, colour, rim = .5f)
    ball(m, 0f, .18f, .07f, .065f, .065f, .065f, colour, rim = .5f)
    D(Shapes.cone, M(m, 0f, .175f, .13f, PI / 2, 0f, 0f, .022f, .06f, .022f), 0xf2a33a)
    for (s in floatArrayOf(-1f, 1f)) ball(m, s * .035f, .2f, .125f, .012f, .014f, .01f, 0x17101a, rim = 0f)
    ball(m, 0f, .11f, -.13f, .03f, .02f, .09f, colour)
}
