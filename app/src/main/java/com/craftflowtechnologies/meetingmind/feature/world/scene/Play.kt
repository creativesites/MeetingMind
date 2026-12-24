package com.craftflowtechnologies.meetingmind.feature.world.scene

/** A finger holding something in the world, from the start of a drag until it lets go. */
interface Grab {
    fun move(s: Stage, x: Float, y: Float)
    fun up(s: Stage) {}
}

/** A wild flower the person watered into being. They hold no data and never wither. */
data class WildFlower(val x: Float, val z: Float, val kind: Int)

/** Wild flowers as one line of text, for keeping on the phone. */
fun wildToText(flowers: List<WildFlower>): String = flowers.joinToString(";") { "${it.x},${it.z},${it.kind}" }

fun wildFromText(text: String): List<WildFlower> = text.split(';').mapNotNull { part ->
    val f = part.split(',')
    val x = f.getOrNull(0)?.toFloatOrNull()
    val z = f.getOrNull(1)?.toFloatOrNull()
    val kind = f.getOrNull(2)?.toIntOrNull()
    if (x == null || z == null || kind == null) null else WildFlower(x, z, kind)
}.takeLast(MAX_WILD)

const val MAX_WILD = 34
