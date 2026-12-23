package com.craftflowtechnologies.meetingmind.feature.world.engine

/** The app's faces, for words painted into the world. */
enum class Face { SANS, SANS_BOLD, DISPLAY, SERIF, HAND }

enum class Align { LEFT, CENTER, RIGHT }

/** A flat surface to paint a sign, a page or a picture on. Colours are 0xAARRGGBB. */
interface Paint2D {
    val width: Float
    val height: Float
    fun rect(x: Float, y: Float, w: Float, h: Float, color: Int)
    fun roundRect(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int)
    fun strokeRect(x: Float, y: Float, w: Float, h: Float, color: Int, line: Float)
    fun circle(cx: Float, cy: Float, r: Float, color: Int)
    fun strokeCircle(cx: Float, cy: Float, r: Float, color: Int, line: Float)
    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Int)
    /** A filled shape through [points] (x, y pairs). */
    fun polygon(points: FloatArray, color: Int)
    /** An open line through [points] (x, y pairs), round at the ends. */
    fun line(points: FloatArray, color: Int, width: Float)
    /** A top-to-bottom gradient through [colors], evenly spaced. */
    fun gradient(x: Float, y: Float, w: Float, h: Float, colors: IntArray)
    fun text(text: String, x: Float, y: Float, size: Float, color: Int, face: Face = Face.DISPLAY, align: Align = Align.CENTER)
    fun measure(text: String, size: Float, face: Face = Face.DISPLAY): Float
    /** Draws the picture at [path] filling the box, cropped to fit. False when it can't be read. */
    fun image(path: String, x: Float, y: Float, w: Float, h: Float): Boolean
}

/** What a platform provides besides GL. */
interface Platform {
    /** Paints on a new [width] x [height] surface and returns straight-alpha RGBA bytes, top row first. */
    fun rasterize(width: Int, height: Int, paint: Paint2D.() -> Unit): ByteArray
}

fun argb(rgb: Int, alpha: Float = 1f): Int = ((alpha * 255).toInt().coerceIn(0, 255) shl 24) or (rgb and 0xFFFFFF)

/** Breaks [text] into at most [maxLines] lines no wider than [width], with an ellipsis when cut. */
fun Paint2D.wrap(text: String, size: Float, face: Face, width: Float, maxLines: Int): List<String> {
    if (maxLines <= 0) return emptyList()
    val out = ArrayList<String>()
    var line = ""
    val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    var used = 0
    for (word in words) {
        val next = if (line.isEmpty()) word else "$line $word"
        if (line.isNotEmpty() && measure(next, size, face) > width) {
            out.add(line); line = word
            if (out.size == maxLines) break
        } else line = next
        used++
    }
    if (out.size < maxLines && line.isNotEmpty()) out.add(line)
    else if (out.size == maxLines && used < words.size) out[maxLines - 1] = out[maxLines - 1].trimEnd('.', ',') + "…"
    return out
}
