package com.craftflowtechnologies.meetingmind.feature.world.kit

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Mat
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.identity
import com.craftflowtechnologies.meetingmind.feature.world.engine.lerp
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.tint
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** A matrix whose "up" points along [d]. */
fun aim(x: Float, y: Float, z: Float, d: V3, roll: Float = 0f, sx: Float = 1f, sy: Float = sx, sz: Float = sx): Mat =
    M(M(null, x, y, z, kotlin.math.acos(clamp(d.y, -1f, 1f)), kotlin.math.atan2(d.x, d.z), 0f), 0f, 0f, 0f, 0f, roll, 0f, sx, sy, sz)

private fun Draw.sphereDirection(up: Float = 0f): V3 {
    val y = rnd(-1f + up, 1f)
    val a = rnd(0f, TAU)
    val r = sqrt(maxOf(0f, 1 - y * y))
    return v(r * sin(a), y, r * cos(a))
}

/** A leafy mass: a few lumpy balls, then loose leaves over the surface. */
fun Draw.canopy(x: Float, y: Float, z: Float, r: Float, colours: IntArray, leaves: Int = 130, sy: Float = .8f, leafSize: Float = .085f) {
    val count = (leaves * .75f).toInt()
    val leaf = leafSize * 1.12f
    fun clump(cx: Float, cy: Float, cz: Float, sx: Float, syy: Float, sz: Float, c: V3) =
        D(Shapes.blob, M(null, cx, cy, cz, 0f, rnd(0f, TAU), 0f, sx, syy, sz), c, rim = .3f)
    fun pick() = colours[(rnd(0f, colours.size.toFloat()).toInt()) % colours.size]
    clump(x, y, z, r * .82f, r * .82f * sy, r * .82f, tint(colours[0], .82f))
    for (i in 0 until if (r < .3f) 3 else 6) {
        val d = sphereDirection(.6f); val rr = r * rnd(.42f, .6f)
        clump(x + d.x * r * .6f, y + d.y * r * .55f * sy, z + d.z * r * .6f, rr, rr * sy, rr, tint(pick(), rnd(.92f, 1.1f)))
    }
    for (i in 0 until count) {
        val d = sphereDirection(.45f); val k = rnd(.95f, 1.2f)
        D(Shapes.leaf, aim(x + d.x * r * k, y + d.y * r * k * sy, z + d.z * r * k, d, rnd(0f, TAU), leaf * rnd(.7f, 1.35f)), tint(pick(), rnd(1f, 1.28f)), rim = .3f)
    }
}

/* ---------- trees, built once each and then stamped ---------- */

enum class Tree { OAK, BLOSSOM, VIOLET, FRUIT, ACACIA, BAOBAB, PALM }

private fun Draw.trunk(a: V3, b: V3, r: Float, c: Int = 0x7a5238) = rod(null, a, b, r, c, rim = .2f)

private fun Draw.buildTree(kind: Tree) {
    when (kind) {
        Tree.OAK -> {
            trunk(v(0f, 0f, 0f), v(0f, 1.3f, 0f), .2f); trunk(v(0f, 1f, 0f), v(-.6f, 1.9f, .1f), .1f); trunk(v(0f, 1.05f, 0f), v(.65f, 1.85f, -.1f), .1f)
            for ((x, z) in listOf(.25f to .1f, -.22f to .15f, 0f to -.25f)) trunk(v(0f, .25f, 0f), v(x, 0f, z), .07f)
            swaying(.012f) {
                canopy(0f, 2.55f, 0f, 1f, intArrayOf(0x4f9a45, 0x5fae4c, 0x43863d), 190)
                canopy(-.85f, 2.05f, .1f, .62f, intArrayOf(0x4f9a45, 0x6ab852), 90)
                canopy(.85f, 2.15f, -.05f, .66f, intArrayOf(0x43863d, 0x5fae4c), 90)
            }
        }
        Tree.BLOSSOM -> {
            trunk(v(0f, 0f, 0f), v(.1f, 1.2f, 0f), .15f, 0x6b4436); trunk(v(.1f, 1f, 0f), v(-.55f, 1.9f, .1f), .08f, 0x6b4436); trunk(v(.1f, 1.1f, 0f), v(.7f, 1.95f, -.1f), .08f, 0x6b4436)
            swaying(.012f) {
                canopy(.1f, 2.45f, 0f, .8f, intArrayOf(0xf6a9c8, 0xffc4da, 0xee8db5), 200)
                canopy(-.65f, 2.05f, .1f, .55f, intArrayOf(0xf6a9c8, 0xffd5e5), 100)
                canopy(.8f, 2.1f, -.1f, .55f, intArrayOf(0xee8db5, 0xffc4da), 100)
            }
        }
        Tree.VIOLET -> {
            trunk(v(0f, 0f, 0f), v(0f, 1.3f, 0f), .15f, 0x5d4033); trunk(v(0f, 1.2f, 0f), v(-.6f, 2f, .1f), .085f, 0x5d4033); trunk(v(0f, 1.2f, 0f), v(.65f, 2.1f, -.1f), .085f, 0x5d4033)
            swaying(.012f) {
                canopy(0f, 2.7f, 0f, .85f, intArrayOf(0xa27ede, 0xbb96ee, 0x8a66cc), 190)
                canopy(-.75f, 2.25f, .1f, .6f, intArrayOf(0xa27ede, 0xc9aaf4), 100)
                canopy(.8f, 2.35f, -.1f, .62f, intArrayOf(0x8a66cc, 0xbb96ee), 100)
            }
        }
        Tree.FRUIT -> {
            trunk(v(0f, 0f, 0f), v(0f, 1.2f, 0f), .21f, 0x5d4033)
            swaying(.01f) {
                canopy(0f, 2f, 0f, 1f, intArrayOf(0x2f7a3f, 0x3c8c49, 0x276634), 180)
                canopy(-.75f, 1.65f, .2f, .62f, intArrayOf(0x2f7a3f, 0x4a9a52), 80)
                canopy(.75f, 1.7f, 0f, .65f, intArrayOf(0x276634, 0x3c8c49), 80)
            }
            for (i in 0 until 16) {
                val d = sphereDirection(.9f)
                D(Shapes.dot, M(null, d.x * 1.08f, 1.9f + d.y * .75f, abs(d.z) * 1.05f, sx = .085f, sy = .11f, sz = .085f), if (rnd() < .5f) 0xffa52e else 0xffc23e, gloss = .6f, em = .12f)
            }
        }
        Tree.ACACIA -> {
            trunk(v(0f, 0f, 0f), v(.1f, 1.2f, 0f), .14f); trunk(v(.1f, 1.2f, 0f), v(-.7f, 2.15f, .1f), .08f); trunk(v(.1f, 1.2f, 0f), v(.8f, 2.35f, -.1f), .08f)
            swaying(.008f) {
                canopy(-.8f, 2.3f, .1f, .8f, intArrayOf(0x6b9a3c, 0x80ac46), 110, .3f)
                canopy(.85f, 2.55f, -.1f, .95f, intArrayOf(0x5e8a36, 0x74a242), 140, .28f)
                canopy(.05f, 2.9f, .2f, .68f, intArrayOf(0x80ac46, 0x6b9a3c), 90, .3f)
            }
        }
        Tree.BAOBAB -> {
            D(Shapes.lathe(listOf(.02f to 0f, .85f to 0f, .6f to .4f, .66f to 1.4f, .55f to 2.3f, .28f to 2.9f, .02f to 3f), 18), identity(), 0xb0917c, rim = .3f)
            for (b in listOf(v(-1.15f, 3.3f, .2f), v(1.2f, 3.45f, -.1f), v(.2f, 3.95f, -.6f), v(-.4f, 3.7f, .7f), v(.65f, 3.3f, .8f))) {
                trunk(v(b.x * .2f, 2.5f, b.z * .2f), b, .13f, 0xb0917c)
                swaying(.006f) { canopy(b.x, b.y + .12f, b.z, .42f, intArrayOf(0x74a242, 0x88b64e), 55, .6f) }
            }
        }
        Tree.PALM -> {
            var p = v(0f, 0f, 0f)
            for (i in 1..6) {
                val q = v(i * i * .026f, i * .46f, 0f)
                trunk(p, q, .15f - i * .012f, 0x94704c)
                D(Shapes.ring, M(null, p.x, p.y + .05f, 0f, PI / 2, 0f, 0f, .17f - i * .012f, .17f - i * .012f, .5f), 0x7a5a3c)
                p = q
            }
            swaying(.02f) {
                for (i in 0 until 9) {
                    val a = i * TAU / 9
                    var q = p
                    for (k in 1..7) {
                        val u = k / 7f
                        val n = v(p.x + cos(a) * u * 1.7f, p.y + sin(u * PI * .75f) * .55f - u * u * .45f, p.z + sin(a) * u * 1.7f)
                        rod(null, q, n, .022f, 0x5d9a45)
                        for (s in floatArrayOf(-1f, 1f)) D(Shapes.leaf, M(null, n.x, n.y, n.z, s * .35f, -a + s * .85f, 0f, .09f * (1.3f - u), .02f, .3f * (1.25f - u * .7f)), if (k % 2 != 0) 0x58a84e else 0x6dba58, rim = .4f)
                        q = n
                    }
                }
            }
            for (a in floatArrayOf(0f, 2f, 4f)) D(Shapes.dot, M(null, p.x + cos(a) * .14f, p.y - .15f, sin(a) * .14f, sx = .12f, sy = .14f, sz = .12f), 0xb5772f)
        }
    }
}

fun Draw.tree(kind: Tree, x: Float, z: Float, s: Float = 1f, y: Float = 0f) =
    stamp(proto("tree-$kind") { buildTree(kind) }, M(null, x, y, z, 0f, x * 2.3f + z, 0f, s))

/* ---------- flowers and small things (bake these) ---------- */

private fun Draw.stem(x: Float, z: Float, h: Float, y: Float) {
    rod(null, v(x, y, z), v(x, y + h, z), .022f, 0x4f9140)
    for (i in 0 until 2) {
        val a = rnd(0f, TAU)
        D(Shapes.leaf, aim(x + cos(a) * .1f, y + h * rnd(.2f, .55f), z + sin(a) * .1f, v(cos(a) * .4f, 1f, sin(a) * .4f).normalized(), a + PI / 2, .07f, .07f, .15f), 0x62a84a, rim = .3f)
    }
}

fun Draw.tulip(x: Float, z: Float, h: Float, c: Int, y: Float = 0f) {
    stem(x, z, h, y)
    for (i in 0 until 5) {
        val a = i / 5f * TAU
        D(Shapes.petal, M(M(null, x, y + h - .02f, z, 0f, a, 0f), 0f, 0f, .03f, -1.28f, 0f, 0f, .17f, .17f, .19f), tint(c, if (i % 2 != 0) 1f else 1.1f), rim = .45f, em = .08f)
    }
    ball(null, x, y + h + .04f, z, .055f, .07f, .055f, tint(c, .85f))
}

fun Draw.daisy(x: Float, z: Float, h: Float, c: Int, y: Float = 0f) {
    stem(x, z, h, y)
    val d = v(rnd(-.2f, .2f), 1f, rnd(.25f, .7f)).normalized()
    val m = aim(x, y + h, z, d, rnd(0f, 1f))
    for (i in 0 until 10) D(Shapes.petal, M(m, 0f, 0f, 0f, 0f, i / 10f * TAU, 0f, .085f, .11f, .17f), c, rim = .3f, em = .12f)
    D(Shapes.dot, M(m, 0f, .025f, 0f, sx = .065f, sy = .04f, sz = .065f), 0xf2b32c, em = .2f)
}

fun Draw.lavender(x: Float, z: Float, h: Float, y: Float = 0f) {
    for (k in 0 until 3) {
        val a = rnd(0f, TAU); val tx = x + cos(a) * .09f; val tz = z + sin(a) * .09f; val th = h * rnd(.8f, 1.15f)
        rod(null, v(x, y, z), v(tx, y + th, tz), .012f, 0x6b8f4a)
        for (i in 0 until 7) D(Shapes.dot, M(null, tx + rnd(-.03f, .03f), y + th - i * .045f, tz + rnd(-.03f, .03f), sx = .038f - i * .001f, sy = .045f, sz = .038f), if (i % 2 != 0) 0x9a7ad8 else 0xb59ae8, em = .12f)
    }
}

fun Draw.sunflower(x: Float, z: Float, h: Float, y: Float = 0f) {
    stem(x, z, h, y)
    val m = aim(x, y + h, z, v(0f, .35f, 1f).normalized())
    for (i in 0 until 14) D(Shapes.petal, M(m, 0f, 0f, 0f, 0f, i / 14f * TAU, 0f, .1f, .12f, .27f), if (i % 2 != 0) 0xffc61e else 0xffd84a, em = .15f)
    D(Shapes.dot, M(m, 0f, .03f, 0f, sx = .12f, sy = .06f, sz = .12f), 0x7a4a22)
}

fun Draw.bush(x: Float, z: Float, s: Float, colours: IntArray = intArrayOf(0x4a9243, 0x5aa64c, 0x3d7c38), y: Float = 0f) =
    canopy(x, y + s * .62f, z, s, colours, (60 * minOf(1.4f, s * 2)).toInt(), .78f, .07f)

fun Draw.rose(x: Float, y: Float, z: Float, d: V3, c: Int) {
    val m = aim(x, y, z, d)
    for (i in 0 until 5) D(Shapes.petal, M(M(m, 0f, 0f, 0f, 0f, i / 5f * TAU, 0f), 0f, 0f, 0f, -.35f, 0f, 0f, .085f, .085f, .1f), c, rim = .4f, em = .1f)
    for (i in 0 until 4) D(Shapes.petal, M(M(m, 0f, .015f, 0f, 0f, i / 4f * TAU + .6f, 0f), 0f, 0f, 0f, -.95f, 0f, 0f, .05f, .05f, .065f), tint(c, 1.18f), em = .14f)
    D(Shapes.dot, M(m, 0f, .03f, 0f, sx = .028f), tint(c, .75f))
}

fun Draw.roses(x: Float, z: Float, s: Float, c: Int, y: Float = 0f) {
    bush(x, z, s, intArrayOf(0x3f8340, 0x4f9a46), y)
    for (i in 0 until 9) {
        val d = sphereDirection(.8f)
        rose(x + d.x * s * 1.05f, y + s * .62f + d.y * s * .85f, z + abs(d.z) * s * 1.05f, v(d.x, d.y + .3f, abs(d.z) + .3f).normalized(), c)
    }
}

fun Draw.rock(x: Float, z: Float, s: Float, y: Float = 0f, c: Int = 0xb9b3a6) =
    D(Shapes.pebble, M(null, x, y + s * .4f, z, 0f, rnd(0f, TAU), 0f, s, s * rnd(.55f, .75f), s * rnd(.7f, 1f)), tint(c, rnd(.9f, 1.08f)), rim = .3f)

fun Draw.mushroom(x: Float, z: Float, s: Float, y: Float = 0f) {
    rod(null, v(x, y, z), v(x, y + s * .9f, z), s * .25f, 0xf4ead8)
    D(Shapes.puff, M(null, x, y + s, z, sx = s * .7f, sy = s * .42f, sz = s * .7f), 0xe0533d, gloss = .6f)
    for (i in 0 until 5) {
        val a = i * 1.3f
        D(Shapes.dot, M(null, x + cos(a) * s * .4f, y + s * 1.3f, z + sin(a) * s * .4f, sx = s * .11f, sy = s * .06f, sz = s * .11f), 0xffffff, em = .3f)
    }
}

enum class Bloom { TULIP, DAISY, LAVENDER, BLUE, GOLD }

fun Draw.bloom(kind: Bloom, x: Float, z: Float, y: Float = 0f) {
    val h = rnd(.3f, .55f)
    when (kind) {
        Bloom.TULIP -> tulip(x, z, h, rnd.pick(listOf(0xff5d6c, 0xff8a3c, 0xf7568f, 0xffd23c)), y)
        Bloom.DAISY -> daisy(x, z, h * .85f, rnd.pick(listOf(0xffffff, 0xfff0f6, 0xffd9ec)), y)
        Bloom.LAVENDER -> lavender(x, z, h * 1.05f, y)
        Bloom.BLUE -> daisy(x, z, h * .75f, rnd.pick(listOf(0x8fb4ff, 0xb7a0ff)), y)
        Bloom.GOLD -> daisy(x, z, h * .7f, rnd.pick(listOf(0xffcf3a, 0xff9a5c)), y)
    }
}

/** A flower border inside an oval. */
fun Draw.border(cx: Float, cz: Float, rx: Float, rz: Float, n: Int, kinds: List<Bloom>, y: Float = 0f) {
    for (i in 0 until n) {
        val a = rnd(0f, TAU); val r = sqrt(rnd()); val x = cx + cos(a) * r * rx; val z = cz + sin(a) * r * rz
        swaying(.05f) { bloom(kinds[i % kinds.size], x, z, y) }
    }
    for (i in 0 until (n * .4f).toInt()) {
        val a = rnd(0f, TAU); val r = sqrt(rnd())
        canopy(cx + cos(a) * r * rx, y + .06f, cz + sin(a) * r * rz, rnd(.1f, .18f), intArrayOf(0x4f9440, 0x68ac4c), 10, .6f, .075f)
    }
}

fun Draw.fence(x0: Float, x1: Float, z: Float, c: Int = 0xf7f1e2, h: Float = .72f) {
    val n = Math.round(abs(x1 - x0) / .24f)
    for (i in 0..n) {
        val x = lerp(x0, x1, i.toFloat() / n)
        D(Shapes.box, M(null, x, h * .45f, z, sx = .055f, sy = h * .45f, sz = .03f), c, rim = .2f)
        D(Shapes.cone, M(null, x, h * .9f, z, sx = .075f, sy = .12f, sz = .05f), c)
    }
    for (y in floatArrayOf(h * .28f, h * .68f)) D(Shapes.box, M(null, (x0 + x1) / 2, y, z - .035f, sx = abs(x1 - x0) / 2, sy = .035f, sz = .02f), c)
}

fun Draw.hedge(x0: Float, x1: Float, z: Float, h: Float) {
    var x = x0
    while (x <= x1) {
        canopy(x, h * .55f, z + rnd(-.12f, .12f), h * .62f, intArrayOf(0x3f7f3a, 0x4d9444, 0x356b32), 45, .95f, .08f)
        x += h * .7f
    }
}

/** Stepping stones through [points] (x, z pairs). */
fun Draw.path(points: List<Pair<Float, Float>>, w: Float = .42f, c: Int = 0xd9cbb0) {
    for (i in 1 until points.size) {
        val (ax, az) = points[i - 1]; val (bx, bz) = points[i]
        val n = kotlin.math.ceil(hypot(bx - ax, bz - az) / .42f).toInt()
        for (k in 0 until n) {
            val t = k.toFloat() / n
            val x = lerp(ax, bx, t) + rnd(-.07f, .07f); val z = lerp(az, bz, t) + rnd(-.05f, .05f)
            D(Shapes.pebble, M(null, x, .012f, z, 0f, rnd(0f, TAU), 0f, w * rnd(.75f, 1f), .04f, rnd(.17f, .24f)), tint(c, rnd(.9f, 1.06f)), rim = .1f, noCast = true)
        }
    }
}

/* ---------- the far distance and living things ---------- */

/** Soft layered hills with little woods on them. */
fun Draw.hills(colours: IntArray, woods: IntArray = intArrayOf(0x5d9a58, 0x4c8a50), z0: Float = -19f) {
    fun row(z: Float, h: Float, col: Int, off: Float) {
        for (i in -3..3) {
            val x = i * 7.5f + off + rnd(-1.5f, 1.5f); val rx = rnd(5f, 7.5f); val ry = h * rnd(.75f, 1.25f)
            D(Shapes.puff, M(null, x, -.6f, z + rnd(-1f, 1f), sx = rx, sy = ry, sz = 3.2f), col, rim = .25f, noCast = true)
            for (k in 0 until 12) {
                val u = rnd(-.8f, .8f); val w = sqrt(1 - u * u)
                D(Shapes.dot, M(null, x + u * rx, -.6f + w * ry * .96f, z + rnd(.4f, 1.6f), sx = rnd(.2f, .42f), sy = rnd(.25f, .55f), sz = .3f), woods[(rnd(0f, woods.size.toFloat()).toInt()) % woods.size], rim = .4f, noCast = true)
            }
        }
    }
    row(z0, 2.6f, colours[0], 0f); row(z0 - 7, 4f, colours[1], 3.5f); row(z0 - 15, 5.6f, colours[2], -2f)
}

private fun Draw.cloudShape() = proto("cloud") {
    for (p in listOf(floatArrayOf(0f, 0f, 0f, 1f), floatArrayOf(1.15f, -.15f, 0f, .72f), floatArrayOf(-1.1f, -.2f, 0f, .68f), floatArrayOf(.45f, .5f, -.1f, .68f), floatArrayOf(-.5f, .3f, .2f, .55f), floatArrayOf(2f, -.35f, 0f, .42f)))
        D(Shapes.puff, M(null, p[0], p[1], p[2], sx = p[3], sy = p[3] * .72f, sz = p[3] * .7f), 0xffffff, em = .72f, rim = .6f, noCast = true, noRecv = true)
}

fun Draw.cloud(model: Mat, colour: V3 = v(1f, 1f, 1f)) = stamp(cloudShape(), model, colour)

fun Draw.clouds() {
    val colour = mix(v(1f, 1f, 1f), mix(env.hor, env.mid, .4f), .25f + env.night * .6f)
    for (i in 0 until 5) {
        val x = ((i * 9.7f + tm * .22f * (1 + i % 3 * .3f)) % 40 + 40) % 40 - 20
        cloud(M(null, x, 6.6f + (i * 37 % 5) * .9f, -24f - (i % 3) * 5, sx = .7f + (i % 3) * .25f), colour)
    }
}

fun Draw.birds() {
    if (env.night > .6f) return
    for (i in 0 until 4) {
        val s0 = tm * .55f + i * .6f
        val x = ((s0 * 1.6f + i * 1.3f) % 34) - 17; val y = 6.4f + sin(s0 + i) * .4f + i * .25f; val z = -16f - i
        val f = sin(tm * 7f + i * 2) * .5f
        for (s in floatArrayOf(-1f, 1f)) D(Shapes.leaf, M(null, x + s * .16f, y + abs(f) * .1f, z, 0f, 0f, s * f, .06f, .02f, .2f), 0x4a4458, rim = 0f, noCast = true)
    }
}

fun Draw.butterfly(cx: Float, cy: Float, cz: Float, i: Int, colour: Int) {
    val s0 = if (reduced) i.toFloat() else t * (.55f + i * .08f) + i * 2.1f
    val x = cx + sin(s0) * 1.1f + sin(s0 * 2.3f) * .3f; val y = cy + sin(s0 * 3.1f) * .22f; val z = cz + cos(s0 * .8f) * .8f
    val heading = kotlin.math.atan2(cos(s0), -sin(s0 * .8f) * .64f)
    val f = if (reduced) .5f else abs(sin(t * 11f + i))
    val b = M(null, x, y, z, 0f, heading, 0f)
    ball(b, 0f, 0f, 0f, .018f, .018f, .085f, 0x2a1f30, noCast = true)
    for (s in floatArrayOf(-1f, 1f)) {
        val wing = M(b, 0f, 0f, 0f, 0f, 0f, s * (f * 1.15f))
        D(Shapes.petal, M(wing, 0f, 0f, 0f, 0f, s * 1.25f, 0f, .14f, .05f, .17f), colour, em = .35f, rim = .3f, noCast = true)
        D(Shapes.petal, M(wing, 0f, 0f, 0f, 0f, s * 2.2f, 0f, .1f, .05f, .12f), tint(colour, .85f), em = .3f, noCast = true)
    }
}

/** Grass flecks, pebbles and tiny flowers scattered where [allowed]. */
fun Draw.meadow(height: (Float, Float) -> Float, colourAt: (Float, Float) -> V3, waterLevel: Float?, n: Int, fleck: IntArray, allowed: (Float, Float) -> Boolean) {
    var k = 0; var tries = 0
    while (k < n && tries++ < n * 5) {
        val x = rnd(-7f, 7f); val z = rnd(-8f, 7f); val y = height(x, z); val c = colourAt(x, z)
        if ((waterLevel != null && y < waterLevel + .05f) || c.y < c.x * .95f || !allowed(x, z)) continue
        k++
        if (k % 9 == 0) { rock(x, z, rnd(.05f, .11f), y - .02f); continue }
        val col = fleck[(rnd(0f, fleck.size.toFloat()).toInt()) % fleck.size]
        swaying(.04f) {
            for (i in 0 until 3) {
                val px = x + rnd(-.16f, .16f); val pz = z + rnd(-.16f, .16f); val ph = rnd(.07f, .16f)
                rod(null, v(px, y, pz), v(px, y + ph, pz), .008f, 0x5a9a3c)
                for (p in 0 until 5) D(Shapes.petal, M(null, px, y + ph, pz, 0f, p / 5f * TAU, 0f, .035f, .04f, .055f), col, em = .2f, noCast = true)
                D(Shapes.dot, M(null, px, y + ph + .01f, pz, sx = .018f), 0xf2a32c, noCast = true)
            }
        }
    }
}

