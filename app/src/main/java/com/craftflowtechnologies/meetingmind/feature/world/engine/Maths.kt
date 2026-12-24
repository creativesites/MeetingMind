package com.craftflowtechnologies.meetingmind.feature.world.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

const val PI = kotlin.math.PI.toFloat()
const val TAU = PI * 2f

fun sin(x: Float): Float = kotlin.math.sin(x)
fun cos(x: Float): Float = kotlin.math.cos(x)
fun clamp(v: Float, lo: Float, hi: Float): Float = if (v < lo) lo else if (v > hi) hi else v
fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
fun ease(t: Float): Float = t * t * (3 - 2 * t)

/** A point or direction. */
data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = V3(x * k, y * k, z * k)
    infix fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length: Float get() = sqrt(x * x + y * y + z * z)
    fun normalized(): V3 = length.let { if (it == 0f) this else V3(x / it, y / it, z / it) }
}

fun v(x: Float, y: Float, z: Float) = V3(x, y, z)
fun mix(a: V3, b: V3, t: Float) = V3(lerp(a.x, b.x, t), lerp(a.y, b.y, t), lerp(a.z, b.z, t))

/** 0xRRGGBB to 0..1. */
fun rgb(c: Int) = V3((c shr 16 and 255) / 255f, (c shr 8 and 255) / 255f, (c and 255) / 255f)
fun tint(c: V3, k: Float) = V3(minOf(1f, c.x * k), minOf(1f, c.y * k), minOf(1f, c.z * k))
fun tint(c: Int, k: Float) = tint(rgb(c), k)

/** Column-major 4x4, as OpenGL reads it. */
typealias Mat = FloatArray

fun identity(): Mat = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)

fun mul(a: Mat, b: Mat): Mat {
    val o = FloatArray(16)
    for (c in 0 until 4) {
        val b0 = b[c * 4]; val b1 = b[c * 4 + 1]; val b2 = b[c * 4 + 2]; val b3 = b[c * 4 + 3]
        o[c * 4] = a[0] * b0 + a[4] * b1 + a[8] * b2 + a[12] * b3
        o[c * 4 + 1] = a[1] * b0 + a[5] * b1 + a[9] * b2 + a[13] * b3
        o[c * 4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3
        o[c * 4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3
    }
    return o
}

/** Translate, rotate (y, then x, then z) and scale, under [p] when given. */
fun M(
    p: Mat?, x: Float = 0f, y: Float = 0f, z: Float = 0f,
    rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
    sx: Float = 1f, sy: Float = sx, sz: Float = sx
): Mat {
    val cx = cos(rx); val xs = sin(rx); val cy = cos(ry); val ys = sin(ry); val cz = cos(rz); val zs = sin(rz)
    val m = floatArrayOf(
        (cy * cz + ys * xs * zs) * sx, cx * zs * sx, (-ys * cz + cy * xs * zs) * sx, 0f,
        (-cy * zs + ys * xs * cz) * sy, cx * cz * sy, (ys * zs + cy * xs * cz) * sy, 0f,
        ys * cx * sz, -xs * sz, cy * cx * sz, 0f,
        x, y, z, 1f
    )
    return if (p == null) m else mul(p, m)
}

fun at(x: Float, y: Float, z: Float, s: Float = 1f): Mat = M(null, x, y, z, sx = s)

/** The matrix for normals: the inverse transpose of [m]'s upper 3x3. */
fun normalMatrix(m: Mat): FloatArray {
    val a = m[0]; val b = m[1]; val c = m[2]; val d = m[4]; val e = m[5]; val f = m[6]; val g = m[8]; val h = m[9]; val i = m[10]
    val aa = e * i - f * h; val bb = f * g - d * i; val cc = d * h - e * g
    var det = a * aa + b * bb + c * cc
    if (det == 0f) det = 1f
    return floatArrayOf(
        aa / det, bb / det, cc / det,
        (c * h - b * i) / det, (a * i - c * g) / det, (b * g - a * h) / det,
        (b * f - c * e) / det, (c * d - a * f) / det, (a * e - b * d) / det
    )
}

fun apply(m: Mat, p: V3) = V3(
    m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12],
    m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13],
    m[2] * p.x + m[6] * p.y + m[10] * p.z + m[14]
)

fun perspective(fov: Float, aspect: Float, near: Float, far: Float): Mat {
    val t = 1f / tan(fov / 2f)
    return floatArrayOf(t / aspect, 0f, 0f, 0f, 0f, t, 0f, 0f, 0f, 0f, (far + near) / (near - far), -1f, 0f, 0f, 2f * far * near / (near - far), 0f)
}

fun orthographic(size: Float, near: Float, far: Float): Mat =
    floatArrayOf(1f / size, 0f, 0f, 0f, 0f, 1f / size, 0f, 0f, 0f, 0f, -2f / (far - near), 0f, 0f, 0f, -(far + near) / (far - near), 1f)

fun lookAt(eye: V3, center: V3): Mat {
    val z = (eye - center).normalized()
    val x = (V3(0f, 1f, 0f) cross z).normalized()
    val y = z cross x
    return floatArrayOf(x.x, y.x, z.x, 0f, x.y, y.y, z.y, 0f, x.z, y.z, z.z, 0f, -(x dot eye), -(y dot eye), -(z dot eye), 1f)
}

/** A damped spring. Everything that changes in the world moves on one, so it settles instead of snapping. */
class Spring(start: Float, private val k: Float = 60f, private val d: Float = 11f) {
    var x = start
    var v = 0f
    var t = start

    fun step(dt: Float): Float {
        // Small fixed steps keep a stiff spring stable when a frame is late.
        var left = minOf(dt, 0.25f)
        while (left > 0f) {
            val h = minOf(left, 1f / 60f)
            v += ((t - x) * k - v * d) * h
            x += v * h
            left -= h
        }
        return x
    }

    fun snap(value: Float = t) { x = value; t = value; v = 0f }

    val settled: Boolean get() = abs(t - x) < 0.002f && abs(v) < 0.01f
}

/** The world's own repeatable randomness: a place looks the same every visit. */
class Rng(seed: Int = 7) {
    var seed: Long = seed.toLong().coerceAtLeast(1)

    /** A number from [a] to [b]. */
    operator fun invoke(a: Float = 0f, b: Float = 1f): Float {
        seed = (seed * 16807) % 2147483647
        return a + (b - a) * (seed.toDouble() / 2147483647.0).toFloat()
    }

    fun <T> pick(list: List<T>): T = list[(invoke(0f, list.size.toFloat()).toInt()) % list.size]
}

fun hyp(x: Float, y: Float): Float = hypot(x, y)
