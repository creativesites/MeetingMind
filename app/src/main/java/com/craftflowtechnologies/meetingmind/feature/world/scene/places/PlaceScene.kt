package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene

/** One of the nine places of Personal. */
abstract class PlaceScene(val place: PlaceId) : WorldScene() {
    override val key: String get() = place.name.lowercase()

    /** Where the four plots or beds lie. */
    protected val plots = listOf(-1.15f to -1.35f, 1.15f to -1.35f, -1.15f to .6f, 1.15f to .6f)

    /** Moves the camera towards plot [i] and brings the companion beside it, or back out when [i] is null. */
    protected fun lookAtPlot(s: Stage, i: Int?) {
        if (i == null) { s.camera.aim(pose); return }
        val (x, z) = plots[i]
        s.camera.closer(x * .5f, z * .6f + .3f, 10.8f)
        val cx = x + if (x < 0) 1.15f else -1.15f
        s.companion.hopTo(cx, ground?.height?.invoke(cx, z + .85f) ?: 0f, z + .85f, s.reduced)
    }

    companion object {
        internal val ARC_FLAT = Shapes.torus(1f, .03f, PI, 44)
        internal val BOW = Shapes.torus(1f, .016f, PI, 80)
    }
}

/** Splits a title over two short sign lines. */
internal fun signLines(title: String, perLine: Int = 14): Pair<String, String> {
    val words = title.trim().split(Regex("\\s+"))
    var first = ""
    var i = 0
    while (i < words.size && (first.isEmpty() || first.length + words[i].length + 1 <= perLine)) {
        first = if (first.isEmpty()) words[i] else "$first ${words[i]}"
        i++
    }
    var second = words.drop(i).joinToString(" ")
    if (first.length > perLine + 2) first = first.take(perLine) + "…"
    if (second.length > perLine + 2) second = second.take(perLine).trimEnd() + "…"
    return first to second
}

