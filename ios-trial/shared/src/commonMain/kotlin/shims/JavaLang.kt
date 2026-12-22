package trial.shim

import kotlin.time.Clock

/** The two calls the app's files make on Java's `System`. The build imports this where they are used. */
object System {
    fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
    fun nanoTime(): Long = currentTimeMillis() * 1_000_000L
}

/** The calls the app's files make on Java's `Math`. */
object Math {
    fun floorMod(a: Int, b: Int): Int = a.mod(b)
    fun floorMod(a: Long, b: Long): Long = a.mod(b)
}

/** `"%.1f".format(x)`: fixed decimals for one number, the only pattern the reused files use. */
fun String.format(value: Double): String {
    val decimals = requireNotNull(Regex("%\\.(\\d)f").matchEntire(this)) { "Only %.Nf is supported, got $this" }.groupValues[1].toInt()
    var scale = 1L
    repeat(decimals) { scale *= 10 }
    val rounded = kotlin.math.round(kotlin.math.abs(value) * scale).toLong()
    val sign = if (value < 0 && rounded != 0L) "-" else ""
    val whole = "$sign${rounded / scale}"
    return if (decimals == 0) whole else "$whole.${(rounded % scale).toString().padStart(decimals, '0')}"
}
