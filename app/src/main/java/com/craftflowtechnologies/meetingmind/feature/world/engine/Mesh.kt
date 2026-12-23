package com.craftflowtechnologies.meetingmind.feature.world.engine

import kotlin.math.roundToInt

/**
 * Triangles on the CPU: positions, normals and, for baked meshes, a colour and a sway weight per
 * vertex. The renderer uploads each mesh once, when it is first drawn. At most 65,535 vertices.
 */
class Mesh(
    val positions: FloatArray,
    val normals: FloatArray,
    val indices: IntArray,
    val colors: FloatArray? = null,
    val sway: FloatArray? = null
) {
    val vertexCount: Int get() = positions.size / 3

    fun interleaved(): FloatArray {
        val n = vertexCount
        val d = FloatArray(n * 10)
        for (i in 0 until n) {
            val o = i * 10; val j = i * 3
            d[o] = positions[j]; d[o + 1] = positions[j + 1]; d[o + 2] = positions[j + 2]
            d[o + 3] = normals[j]; d[o + 4] = normals[j + 1]; d[o + 5] = normals[j + 2]
            d[o + 6] = colors?.get(j) ?: 1f; d[o + 7] = colors?.get(j + 1) ?: 1f; d[o + 8] = colors?.get(j + 2) ?: 1f
            d[o + 9] = sway?.get(i) ?: 0f
        }
        return d
    }
}

/** A growing list of floats without boxing. */
class Floats(initial: Int = 256) {
    var data = FloatArray(initial)
    var size = 0
    fun add(v: Float) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }
    fun add(a: Float, b: Float, c: Float) { add(a); add(b); add(c) }
    fun array(): FloatArray = data.copyOf(size)
}

class Ints(initial: Int = 256) {
    var data = IntArray(initial)
    var size = 0
    fun add(v: Int) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }
    fun add(a: Int, b: Int, c: Int) { add(a); add(b); add(c) }
    fun array(): IntArray = data.copyOf(size)
}

/** The shapes everything is built from. */
object Shapes {
    /** A profile of (radius, height) points turned around the y axis. */
    fun lathe(profile: List<Pair<Float, Float>>, segments: Int, arc: Float = TAU): Mesh {
        val p = Floats(); val n = Floats(); val x = Ints()
        val k = profile.size
        for (i in 0 until k) {
            val a = profile[maxOf(i - 1, 0)]; val b = profile[minOf(i + 1, k - 1)]
            val tr = b.first - a.first; val th = b.second - a.second
            for (j in 0..segments) {
                val ang = j.toFloat() / segments * arc
                val c = cos(ang); val s = sin(ang); val r = profile[i].first
                p.add(r * s, profile[i].second, r * c)
                val nr = V3(th * s, -tr, th * c).normalized()
                n.add(nr.x, nr.y, nr.z)
            }
        }
        for (i in 0 until k - 1) for (j in 0 until segments) {
            val a = i * (segments + 1) + j; val b = a + segments + 1
            x.add(a, a + 1, b); x.add(b, a + 1, b + 1)
        }
        return Mesh(p.array(), n.array(), x.array())
    }

    private fun arcProfile(n: Int) = List(n + 1) { i -> val a = -PI / 2 + i.toFloat() / n * PI; cos(a) to sin(a) }

    fun torus(radius: Float, tube: Float, arc: Float, segments: Int = 20): Mesh {
        val p = Floats(); val n = Floats(); val x = Ints()
        for (i in 0..segments) {
            val a = i.toFloat() / segments * arc
            for (j in 0..8) {
                val b = j / 8f * TAU
                val nx = cos(a) * cos(b); val ny = sin(a) * cos(b); val nz = sin(b)
                p.add(cos(a) * radius + nx * tube, sin(a) * radius + ny * tube, nz * tube)
                n.add(nx, ny, nz)
            }
        }
        for (i in 0 until segments) for (j in 0 until 8) {
            val a = i * 9 + j; val b = a + 9
            x.add(a, b, a + 1); x.add(a + 1, b, b + 1)
        }
        return Mesh(p.array(), n.array(), x.array())
    }

    /** Smooth normals, shared between vertices at the same place. */
    private fun normalsFor(p: FloatArray, x: IntArray): FloatArray {
        fun key(i: Int) = Triple((p[i * 3] * 500).roundToInt(), (p[i * 3 + 1] * 500).roundToInt(), (p[i * 3 + 2] * 500).roundToInt())
        val sum = HashMap<Triple<Int, Int, Int>, V3>()
        fun at(i: Int) = V3(p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
        for (t in x.indices step 3) {
            val a = at(x[t])
            val normal = (at(x[t + 1]) - a) cross (at(x[t + 2]) - a)
            for (j in 0..2) { val k = key(x[t + j]); sum[k] = (sum[k] ?: V3(0f, 0f, 0f)) + normal }
        }
        val out = FloatArray(p.size)
        for (i in 0 until p.size / 3) {
            val nr = (sum[key(i)] ?: V3(0f, 1f, 0f)).normalized()
            out[i * 3] = nr.x; out[i * 3 + 1] = nr.y; out[i * 3 + 2] = nr.z
        }
        return out
    }

    /** A lumpy ball: reads as a bush or a clump of leaves instead of a smooth marble. */
    fun lumpy(rows: Int, segments: Int, amount: Float): Mesh {
        val p = Floats(); val x = Ints()
        for (i in 0..rows) {
            val a = -PI / 2 + i.toFloat() / rows * PI
            for (j in 0..segments) {
                val b = j.toFloat() / segments * TAU
                val vx = cos(a) * sin(b); val vy = sin(a); val vz = cos(a) * cos(b)
                val r = 1 + amount * sin(vx * 5 + 1) * sin(vy * 6 + 2) * sin(vz * 5 + .5f) * 2 + amount * .6f * sin(vx * 11 + vy * 7) * sin(vz * 10 - vy * 3)
                p.add(vx * r, vy * r, vz * r)
            }
        }
        for (i in 0 until rows) for (j in 0 until segments) {
            val a = i * (segments + 1) + j; val b = a + segments + 1
            x.add(a, a + 1, b); x.add(b, a + 1, b + 1)
        }
        val pos = p.array(); val idx = x.array()
        return Mesh(pos, normalsFor(pos, idx), idx)
    }

    val sphere = lathe(arcProfile(16), 24)
    val low = lathe(arcProfile(8), 10)
    val cylinder = lathe(listOf(0f to 0f, 1f to 0f, 1f to 0f, .8f to 1f, .8f to 1f, 0f to 1f), 14)
    val cone = lathe(listOf(0f to 0f, 1f to 0f, 0f to 1f), 10)
    val arc = torus(1f, .24f, PI, 14)
    val ring = torus(1f, .09f, TAU, 28)

    val box: Mesh = run {
        val p = Floats(); val n = Floats(); val x = Ints()
        val corners = arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
        for (a in 0 until 3) for (s in floatArrayOf(-1f, 1f)) {
            val b = (a + 1) % 3; val c = (a + 2) % 3; val o = p.size / 3
            for ((u, w) in corners) {
                val q = FloatArray(3); val m = FloatArray(3)
                q[a] = s; q[b] = u; q[c] = w; m[a] = s
                p.add(q[0], q[1], q[2]); n.add(m[0], m[1], m[2])
            }
            x.add(o, o + 1, o + 2); x.add(o, o + 2, o + 3)
        }
        Mesh(p.array(), n.array(), x.array())
    }

    val disc: Mesh = run {
        val p = Floats(); val n = Floats(); val x = Ints()
        p.add(0f, 0f, 0f); n.add(0f, 1f, 0f)
        for (i in 0..40) {
            val a = i / 40f * TAU
            p.add(cos(a), 0f, sin(a)); n.add(0f, 1f, 0f)
            if (i > 0) x.add(0, i + 1, i)
        }
        Mesh(p.array(), n.array(), x.array())
    }

    /** A flat quad from -1 to 1 facing +z, for pictures, the sky and the finishing pass. */
    val quad = Mesh(
        floatArrayOf(-1f, -1f, 0f, 1f, -1f, 0f, 1f, 1f, 0f, -1f, 1f, 0f),
        floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f),
        intArrayOf(0, 1, 2, 0, 2, 3)
    )

    val blob = lumpy(12, 18, .11f)
    val pebble = lumpy(6, 8, .12f)
    val puff = lumpy(10, 14, .05f)
    val dot = lumpy(3, 5, 0f)

    /** Cheaper stand-ins used inside baked scenery. */
    val bakedBall = lumpy(6, 10, 0f)
    val bakedRod = lathe(listOf(0f to 0f, 1f to 0f, 1f to 0f, .8f to 1f, .8f to 1f, 0f to 1f), 6)
    val bakedBlob = lumpy(7, 11, .12f)

    val leaf = Mesh(
        floatArrayOf(0f, 0f, -1f, .55f, 0f, 0f, 0f, 0f, 1f, -.55f, 0f, 0f),
        floatArrayOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f),
        intArrayOf(0, 2, 1, 0, 3, 2)
    )

    val petal: Mesh = run {
        val p = floatArrayOf(0f, 0f, 0f, .34f, .03f, .3f, .46f, .09f, .68f, .27f, .15f, .94f, 0f, .17f, 1f, -.27f, .15f, .94f, -.46f, .09f, .68f, -.34f, .03f, .3f)
        val x = Ints()
        for (i in 1 until 7) x.add(0, i + 1, i)
        val idx = x.array()
        Mesh(p, normalsFor(p, idx), idx)
    }
}
