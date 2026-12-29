package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.engine.Mat
import com.craftflowtechnologies.meetingmind.feature.world.engine.Spring
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.identity
import com.craftflowtechnologies.meetingmind.feature.world.engine.lookAt
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.mul
import com.craftflowtechnologies.meetingmind.feature.world.engine.perspective
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v

/** Where a place is looked at from. */
data class Pose(
    val tx: Float = 0f, val ty: Float = .85f, val tz: Float = -.2f,
    val dist: Float = 13.2f, val pitch: Float = .42f, val yaw: Float = 0f, val fov: Float = .96f
)

/** An orbiting camera on springs. Negative pitch looks up. */
class Camera {
    val tx = Spring(0f, 18f, 8f)
    val ty = Spring(1f, 18f, 8f)
    val tz = Spring(0f, 18f, 8f)
    val dist = Spring(15f, 14f, 7f)
    val pitch = Spring(.32f, 14f, 7f)
    val yaw = Spring(0f, 30f, 10f)
    val fov = Spring(.96f, 26f, 9f)
    /** Moves the picture up, so a card over the bottom doesn't cover the scene. */
    val shift = Spring(0f, 30f, 10f)

    /** How much the view breathes from side to side. */
    var sway = 1f

    var eye = v(0f, 4f, 12f)
        private set
    var forward = v(0f, 0f, -1f)
        private set
    var right = v(1f, 0f, 0f)
        private set
    var up = v(0f, 1f, 0f)
        private set
    var viewProjection: Mat = identity()
        private set

    private val all = listOf(tx, ty, tz, dist, pitch, yaw, fov, shift)

    fun aim(p: Pose) { tx.t = p.tx; ty.t = p.ty; tz.t = p.tz; dist.t = p.dist; pitch.t = p.pitch; yaw.t = p.yaw; fov.t = p.fov }

    fun snap(p: Pose) { aim(p); for (s in all) if (s !== shift) s.snap() }

    /** Starts further out, higher and to one side, then settles in. */
    fun arrive() { dist.x = dist.t * 1.7f; pitch.x = pitch.t + .13f; yaw.x = yaw.t - .6f }

    fun closer(x: Float, z: Float, d: Float = 10.5f) { tx.t = x; tz.t = z; dist.t = d; ty.t = .9f }

    fun update(dt: Float, time: Float, reduced: Boolean, aspect: Float) {
        if (dt > 0f) for (s in all) if (reduced) s.snap() else s.step(dt)
        val y = yaw.x + if (reduced) 0f else sin(time * .22f) * .03f * sway
        val p = pitch.x; val d = dist.x
        val target = v(tx.x, ty.x, tz.x)
        val k = clamp((.15f - p) / .8f, 0f, 1f)
        val orbit = v(target.x + sin(y) * cos(.33f) * d, target.y + sin(.33f) * d, target.z + cos(y) * cos(.33f) * d)
        val high = maxOf(p, .03f)
        eye = mix(v(target.x + sin(y) * cos(high) * d, target.y + sin(high) * d, target.z + cos(y) * cos(high) * d), orbit, k)
        forward = v(-sin(y) * cos(p), -sin(p), -cos(y) * cos(p))
        right = (forward cross v(0f, 1f, 0f)).normalized()
        up = right cross forward
        val projection = perspective(fov.x, aspect, .3f, 240f)
        projection[9] = -shift.x
        viewProjection = mul(projection, lookAt(eye, eye + forward * d))
    }

    /** Where [p] lands on a [width] x [height] view, or null when behind the camera. */
    fun project(p: V3, width: Float, height: Float): Pair<Float, Float>? {
        val m = viewProjection
        val w = m[3] * p.x + m[7] * p.y + m[11] * p.z + m[15]
        if (w <= 0f) return null
        return ((m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12]) / w * .5f * width + width / 2) to
            (height / 2 - (m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13]) / w * .5f * height)
    }

    /** The direction from the eye through a point on the view. */
    fun ray(x: Float, y: Float, width: Float, height: Float): V3 {
        val th = kotlin.math.tan(fov.x / 2)
        val nx = (x / width * 2 - 1) * th * width / height
        val ny = (1 - y / height * 2 - shift.x) * th
        return (forward + right * nx + up * ny).normalized()
    }
}
