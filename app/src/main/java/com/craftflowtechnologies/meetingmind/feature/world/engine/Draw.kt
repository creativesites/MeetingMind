package com.craftflowtechnologies.meetingmind.feature.world.engine

/** A merged piece of scenery: one mesh with its colours baked in, and how it is lit. */
class Baked(
    val mesh: Mesh, val em: Float, val rim: Float, val gloss: Float, val alpha: Float,
    val noCast: Boolean, val noRecv: Boolean, val wind: Float
)

/**
 * The context scenes draw into. [D] records one shape; inside [bake] shapes are merged into a few
 * big meshes instead, so a garden of thousands of petals costs about as much as a handful of objects.
 */
open class Draw {
    var frame = Frame()
    /** Seconds since the world opened. */
    var t = 0f
    /** Reduced motion: nothing moves on its own. */
    var reduced = false
    val rnd = Rng()
    lateinit var env: Env
    /** How much baked shapes sway, per unit of height. */
    var swayAmount = 0f

    private var baker: Baker? = null
    private val prototypes = HashMap<String, List<Baked>>()

    /** The time, or 0 when things should hold still. */
    val tm: Float get() = if (reduced) 0f else t

    fun D(
        mesh: Mesh, model: Mat, color: V3,
        em: Float = 0f, rim: Float = .22f, gloss: Float = 0f, alpha: Float = -1f,
        noCast: Boolean = false, noRecv: Boolean = false, wind: Float = 0f
    ) {
        val b = baker
        if (b != null) b.add(mesh, model, color, em, rim, gloss, alpha, noCast, noRecv, wind)
        else frame.cmds.add(Cmd(mesh, model, color, em, rim, gloss, alpha, noCast, noRecv, wind))
    }

    fun D(
        mesh: Mesh, model: Mat, color: Int,
        em: Float = 0f, rim: Float = .22f, gloss: Float = 0f, alpha: Float = -1f,
        noCast: Boolean = false, noRecv: Boolean = false, wind: Float = 0f
    ) = D(mesh, model, rgb(color), em, rim, gloss, alpha, noCast, noRecv, wind)

    fun ball(
        p: Mat?, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, color: V3,
        em: Float = 0f, rim: Float = .22f, gloss: Float = 0f, noCast: Boolean = false
    ) = D(Shapes.sphere, M(p, x, y, z, sx = sx, sy = sy, sz = sz), color, em = em, rim = rim, gloss = gloss, noCast = noCast)

    fun ball(
        p: Mat?, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, color: Int,
        em: Float = 0f, rim: Float = .22f, gloss: Float = 0f, noCast: Boolean = false
    ) = ball(p, x, y, z, sx, sy, sz, rgb(color), em, rim, gloss, noCast)

    /** A tapered stick from [a] to [b]. */
    fun rod(p: Mat?, a: V3, b: V3, r: Float, color: Int, em: Float = 0f, rim: Float = .22f, gloss: Float = 0f) =
        rod(p, a, b, r, rgb(color), em, rim, gloss)

    fun rod(p: Mat?, a: V3, b: V3, r: Float, color: V3, em: Float = 0f, rim: Float = .22f, gloss: Float = 0f) {
        val d = b - a
        val l = d.length
        if (l == 0f) return
        val ry = kotlin.math.atan2(d.x, d.z)
        val rx = kotlin.math.acos(clamp(d.y / l, -1f, 1f))
        D(Shapes.cylinder, M(p, a.x, a.y, a.z, rx, ry, 0f, r, l, r), color, em = em, rim = rim, gloss = gloss)
    }

    /** A flat painted picture [w] by [h] world units. Not baked. */
    fun picture(model: Mat, key: String, w: Float, h: Float, em: Float = 0f, pxWidth: Int = 512, pxHeight: Int = -1, paint: Paint2D.() -> Unit) {
        if (baker != null) return
        val ph = if (pxHeight > 0) pxHeight else maxOf(64, (pxWidth * h / w).toInt())
        frame.signs.add(Sign(M(model, sx = w / 2, sy = h / 2, sz = 1f), key, pxWidth, ph, em, paint))
    }

    /** Runs [block] with its shapes merged, and returns the merged meshes. */
    fun bake(block: Draw.() -> Unit): List<Baked> {
        val previous = baker
        val b = Baker()
        baker = b
        try { block() } finally { baker = previous }
        return b.result()
    }

    /** [block] built once under [key] and stamped wherever it is wanted. */
    fun proto(key: String, block: Draw.() -> Unit): List<Baked> = prototypes.getOrPut(key) {
        val seed = rnd.seed
        val sway = swayAmount
        swayAmount = 0f
        rnd.seed = (key.hashCode().toLong() and 0x7fffffL) + 3
        bake(block).also { rnd.seed = seed; swayAmount = sway }
    }

    fun stamp(parts: List<Baked>, model: Mat, color: V3 = V3(1f, 1f, 1f)) {
        for (g in parts) D(g.mesh, model, color, g.em, g.rim, g.gloss, g.alpha, g.noCast, g.noRecv, g.wind)
    }

    fun swaying(amount: Float, block: () -> Unit) {
        val before = swayAmount
        swayAmount = amount
        block()
        swayAmount = before
    }

    /** A soft glow or a spark: kind 0 glow, 1 dot, 2 star. */
    fun glow(p: V3, color: Int, alpha: Float, size: Float, kind: Int = 0) = frame.point(p, rgb(color), alpha, size, kind)

    private inner class Baker {
        private inner class Part {
            val p = Floats(1024); val n = Floats(1024); val c = Floats(1024); val s = Floats(256); val x = Ints(1024)
        }

        private inner class Group(val em: Float, val rim: Float, val gloss: Float, val alpha: Float, val noCast: Boolean, val noRecv: Boolean, val wind: Float) {
            val parts = arrayListOf(Part())
        }

        private val groups = LinkedHashMap<List<Any>, Group>()

        fun add(mesh: Mesh, model: Mat, color: V3, em: Float, rim: Float, gloss: Float, alpha: Float, noCast: Boolean, noRecv: Boolean, wind: Float) {
            var source = mesh
            var cast = noCast
            if (mesh === Shapes.leaf || mesh === Shapes.petal) cast = true
            else if (mesh === Shapes.sphere) source = Shapes.bakedBall
            else if (mesh === Shapes.cylinder) source = Shapes.bakedRod
            else if (mesh === Shapes.blob) source = Shapes.bakedBlob
            val sway = if (swayAmount != 0f || wind != 0f) 1f else 0f
            val key = listOf<Any>(em, rim, gloss, cast, alpha, noRecv, sway)
            val g = groups.getOrPut(key) { Group(em, rim, gloss, alpha, cast, noRecv, sway) }
            val count = source.vertexCount
            var part = g.parts.last()
            if (part.p.size / 3 + count > 65000) { part = Part(); g.parts.add(part) }
            val base = part.p.size / 3
            val nm = normalMatrix(model)
            for (i in 0 until count) {
                val j = i * 3
                val x = source.positions[j]; val y = source.positions[j + 1]; val z = source.positions[j + 2]
                val a = source.normals[j]; val bb = source.normals[j + 1]; val d = source.normals[j + 2]
                val wy = model[1] * x + model[5] * y + model[9] * z + model[13]
                part.p.add(model[0] * x + model[4] * y + model[8] * z + model[12], wy, model[2] * x + model[6] * y + model[10] * z + model[14])
                val nx = nm[0] * a + nm[3] * bb + nm[6] * d
                val ny = nm[1] * a + nm[4] * bb + nm[7] * d
                val nz = nm[2] * a + nm[5] * bb + nm[8] * d
                var len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
                if (len == 0f) len = 1f
                part.n.add(nx / len, ny / len, nz / len)
                val own = source.colors
                if (own != null) part.c.add(color.x * own[j], color.y * own[j + 1], color.z * own[j + 2])
                else part.c.add(color.x, color.y, color.z)
                part.s.add(if (swayAmount != 0f) swayAmount * maxOf(0f, wy) else source.sway?.get(i) ?: 0f)
            }
            for (ix in source.indices) part.x.add(base + ix)
        }

        fun result(): List<Baked> = groups.values.flatMap { g ->
            g.parts.filter { it.p.size > 0 }.map {
                Baked(Mesh(it.p.array(), it.n.array(), it.x.array(), it.c.array(), it.s.array()), g.em, g.rim, g.gloss, g.alpha, g.noCast, g.noRecv, g.wind)
            }
        }
    }
}
