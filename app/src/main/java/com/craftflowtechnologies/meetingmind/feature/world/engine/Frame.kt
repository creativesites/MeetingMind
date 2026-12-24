package com.craftflowtechnologies.meetingmind.feature.world.engine

/** One thing to draw. [alpha] below 0 means solid. */
class Cmd(
    val mesh: Mesh, val model: Mat, val color: V3,
    val em: Float, val rim: Float, val gloss: Float, val alpha: Float,
    val noCast: Boolean, val noRecv: Boolean, val wind: Float
)

/** A flat painted picture standing in the world. [key] caches the painting: change it when the picture changes. */
class Sign(val model: Mat, val key: String, val pxWidth: Int, val pxHeight: Int, val em: Float, val paint: Paint2D.() -> Unit)

class Pool(val x: Float, val y: Float, val z: Float, val rx: Float, val rz: Float)

/** Sky and light at one moment. */
class Env(
    var top: V3, var mid: V3, var hor: V3, var sunC: V3, var lit: V3, var sky: V3, var gnd: V3, var rim: V3,
    var night: Float, var dir: V3, var water: V3
) {
    fun copy() = Env(top, mid, hor, sunC, lit, sky, gnd, rim, night, dir, water)

    /** The same sky with the lamps turned down by [d] (0..1), so a lit screen has everyone's eyes. */
    fun dimmed(d: Float): Env {
        if (d <= 0f) return this
        val dark = v(0f, 0f, 0f)
        return Env(
            mix(top, dark, d * .38f), mix(mid, dark, d * .38f), mix(hor, dark, d * .2f), sunC,
            mix(lit, dark, d * .42f), mix(sky, dark, d * .42f), mix(gnd, dark, d * .42f), mix(rim, dark, d * .42f),
            maxOf(night, d * .6f), dir, mix(water, dark, d * .3f)
        )
    }

    /** Moves a share [k] of the way to [g]. */
    fun blend(g: Env, k: Float) {
        top = mix(top, g.top, k); mid = mix(mid, g.mid, k); hor = mix(hor, g.hor, k); sunC = mix(sunC, g.sunC, k)
        lit = mix(lit, g.lit, k); sky = mix(sky, g.sky, k); gnd = mix(gnd, g.gnd, k); rim = mix(rim, g.rim, k)
        night = lerp(night, g.night, k); dir = mix(dir, g.dir, k); water = mix(water, g.water, k)
    }
}

/** Everything the renderer needs for one picture. */
class Frame {
    val cmds = ArrayList<Cmd>(1024)
    val signs = ArrayList<Sign>()
    val pools = ArrayList<Pool>()
    /** position, alpha, kind, 0, colour, size: 10 floats a point, the mesh layout. */
    val points = Floats(1024)
    val ripples = FloatArray(16) { -99f }
    /** Where the companion's feet are, so grass parts round them; far below when there are none. */
    var foot = v(0f, -9f, 0f)

    lateinit var env: Env
    var viewProjection: Mat = identity()
    var eye = v(0f, 0f, 1f)
    var forward = v(0f, 0f, -1f)
    var right = v(1f, 0f, 0f)
    var up = v(0f, 1f, 0f)
    var fov = 1f
    var shift = 0f
    var time = 0f
    var sunSky = v(0f, .2f, -1f)
    var sunWater = v(0f, .24f, -1f)
    var moon = v(0f, .1f, -1f)
    var fogNear = 24f
    var fogFar = 58f
    var shadowCenter = v(0f, 0f, 0f)
    var shadowSize = 9.5f
    var lightAt = v(0f, -50f, 0f)
    var lightColor = v(0f, 0f, 0f)
    var glowAdditive = false
    var focus = .54f
    var tilt = .85f
    var finishing = true

    fun point(p: V3, color: V3, alpha: Float, size: Float, kind: Int) {
        val d = points
        d.add(p.x, p.y, p.z); d.add(alpha, kind.toFloat(), 0f); d.add(color.x, color.y, color.z); d.add(size)
    }
}
