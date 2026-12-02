package com.craftflowtechnologies.meetingmind.feature.personal.garden

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.StrokeCap
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import kotlin.math.PI
import kotlin.math.sin

/**
 * How a plant looks. Kept apart from the practice data so the drawing can be previewed and tested
 * on its own: [leaves] 0 to 4, then a bud or a bloom on top.
 */
@Immutable
data class PlantLook(
    val leaves: Int,
    val bud: Boolean = false,
    val bloom: Boolean = false,
    /** Not tended for a while: drier, drooping leaves. A plant never dies. */
    val resting: Boolean = false,
    /** Tended today: a soft glow around the top. */
    val glowing: Boolean = false
) {
    val isSeed: Boolean get() = leaves == 0 && !bud && !bloom

    /**
     * How tall the drawing is on the design board, from the root to the highest leaf or petal, so a
     * plant's box can hug it and its label sits just above it.
     */
    val boardHeight: Float get() {
        if (isSeed) return 34f
        val n = leaves.coerceIn(0, 4)
        val stemTop = PLANT_H - (30f + n * 18f) - if (bud || bloom) 12f else 0f
        val flowerTop = stemTop - if (bloom) 20f else if (bud) 14f else 0f
        val leafTop = if (n == 0) PLANT_H else PLANT_H - 25f - (n - 1) * 18f - 27f * (1f - 0.08f * (n - 1))
        return PLANT_H - minOf(flowerTop, leafTop) + 6f
    }
}

/** The plant's design board height, shared with [PlantLook.boardHeight]. */
internal const val PLANT_H = 160f

/** The plant's design board. */
private const val W = 96f
private const val H = PLANT_H

private val LEAF_COLOURS = listOf(GardenColors.Leaf1, GardenColors.Leaf2, GardenColors.Leaf3, GardenColors.Leaf4)

/**
 * A plant in the garden, rooted at the bottom centre of its box. In the garden it lives on the
 * garden's [time]: it sways on its own slow rhythm, bends when the gust reaches [windX] (0 left,
 * 1 right), its leaves flutter and a bloom breathes and lets a petal fall. Give each plant a
 * different [swayOffset] so they don't move in step. With [animate] off it holds still.
 *
 * [bounce] is how far through the happy bounce after tending (seconds, 0 to 1.25, or below 0 for
 * none) and [grow] how far the newest leaf has unfurled (0 to about 1.1 with the spring's overshoot).
 */
@Composable
fun Plant(
    look: PlantLook,
    animate: Boolean,
    modifier: Modifier = Modifier,
    swayOffset: Int = 0,
    time: State<Float>? = null,
    windX: Float = 0.5f,
    petals: Float = 1f,
    dew: Float = 0f,
    bounce: () -> Float = NoBounce,
    grow: () -> Float = FullGrown
) {
    val clock = if (animate) time ?: rememberGardenTime(true) else null
    val motion = remember { PlantMotion() }
    Canvas(modifier) {
        val t = clock?.value ?: GardenStill
        val live = clock != null
        val sway = if (live) {
            val own = Wind.swing(t, 5.4f + swayOffset * 0.37f, -1.6f, 2f, swayOffset * 0.23f)
            val a = own + 4f * Wind.gust(t, windX)
            if (look.resting) a * 0.4f else a
        } else 0f
        val b = bounce()
        val (squashX, squashY) = if (b >= 0f && b < BounceSeconds) {
            val k = b / BounceSeconds
            val wobble = sin(k * PI.toFloat() * 3f) * (1f - k)
            (1f - 0.05f * wobble) to (1f + 0.1f * wobble)
        } else 1f to 1f
        motion.t = t
        motion.live = live
        motion.grow = grow()
        motion.petals = if (live) petals else 0f
        motion.dew = dew
        val root = Offset(size.width / 2f, size.height)
        withTransform({
            rotate(sway, pivot = root)
            scale(squashX, squashY, pivot = root)
        }) { drawPlant(look, motion) }
    }
}

/** No bounce playing. */
val NoBounce: () -> Float = { -1f }
/** Every leaf fully open. */
val FullGrown: () -> Float = { 1f }

/** The happy bounce after tending, seconds. */
const val BounceSeconds = 1.25f

/** What moves inside a plant this frame; one per plant, refilled each frame. */
class PlantMotion {
    var t: Float = GardenStill
    var live: Boolean = false
    var grow: Float = 1f
    var petals: Float = 0f
    var dew: Float = 0f
}

/**
 * Draws [look] scaled into the canvas, keeping the design's proportions and the root at the bottom.
 * The box may be shorter than the whole board: a box [PlantLook.boardHeight] tall holds the plant.
 * With [motion] the leaves flutter, a bloom breathes and drops petals, and dew glints at dawn.
 */
fun DrawScope.drawPlant(look: PlantLook, motion: PlantMotion? = null) {
    val s = minOf(size.width / W, size.height / look.boardHeight)
    val left = (size.width - W * s) / 2f
    val top = size.height - H * s
    val t = motion?.t ?: GardenStill
    val live = motion?.live == true
    withTransform({ translate(left, top); scale(s, s, pivot = Offset.Zero) }) {
        if (look.isSeed) {
            drawSeed()
            return@withTransform
        }
        val stemTop = H - (30f + look.leaves * 18f) - if (look.bud || look.bloom) 12f else 0f
        if (look.glowing) {
            val c = Offset(W / 2f, stemTop + 10f)
            val pulse = if (live) 0.85f + 0.15f * Wind.wave(t, 3.2f) else 1f
            drawCircle(Brush.radialGradient(listOf(GardenColors.Gold.copy(alpha = 0.45f * pulse), Color.Transparent), center = c, radius = 46f), radius = 46f, center = c)
        }
        val stem = Path().apply {
            moveTo(W / 2f, H)
            cubicTo(W / 2f, H - 30f, W / 2f + 2f, stemTop + 40f, W / 2f, stemTop)
        }
        drawPath(stem, if (look.resting) GardenColors.StemResting else GardenColors.Stem, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        val n = look.leaves.coerceIn(0, 4)
        for (i in 0 until n) {
            val side = if (i % 2 == 0) -1f else 1f
            val attach = Offset(W / 2f, H - 25f - i * 18f)
            val colour = if (look.resting) GardenColors.LeafResting else LEAF_COLOURS[i]
            // Left leaves flutter every 2.7 s, right ones every 3.1 s; resting leaves barely move.
            val flutter = when {
                !live -> 0f
                side < 0f -> Wind.swing(t, 2.7f, 3f, -8f, i * 0.17f)
                else -> Wind.swing(t, 3.1f, -3f, 8f, i * 0.19f)
            } * if (look.resting) 0.3f else 0.6f
            val unfurl = if (i == n - 1) (motion?.grow ?: 1f) else 1f
            withTransform({
                rotate(flutter, pivot = attach)
                scale(unfurl, unfurl, pivot = attach)
            }) {
                drawLeaf(attach, side, scale = 1f - 0.08f * i, droop = if (look.resting) 12f else 0f, colour = colour)
            }
            if (i == 0 && motion != null && motion.dew > 0f) drawDew(attach, side, motion.dew, t)
        }
        if (look.bloom) {
            val c = Offset(W / 2f, stemTop)
            if (live) {
                val k = 0.5f + 0.5f * Wind.wave(t, 4.8f)
                drawCircle(Brush.radialGradient(listOf(GardenColors.Gold.copy(alpha = 0.22f + 0.18f * k), Color.Transparent), center = c, radius = 34f), radius = 34f, center = c)
                withTransform({
                    rotate(6f * Wind.wave(t, 4.8f, 0.25f), pivot = c)
                    scale(1f + 0.06f * k, 1f + 0.06f * k, pivot = c)
                }) { drawBloom(c) }
                if (motion != null && motion.petals > 0f) drawFallingPetals(c, t, motion.petals)
            } else drawBloom(c)
        } else if (look.bud) drawBud(Offset(W / 2f, stemTop), look.resting)
    }
}

/** A petal let go every 11 s, drifting down past the leaves. */
private fun DrawScope.drawFallingPetals(from: Offset, t: Float, strength: Float) {
    for (i in 0 until 2) {
        val k = ((t / 11f + i * 0.5f) % 1f + 1f) % 1f
        if (k > 0.7f) continue
        val p = k / 0.7f
        val x = from.x + 6f + 22f * sin(p * 5f + i) + i * 6f
        val y = from.y + p * (H - from.y - 6f)
        val a = strength * (1f - p) * minOf(1f, p * 6f)
        rotate(degrees = 140f * p + i * 60f, pivot = Offset(x, y)) {
            drawOval(GardenColors.GoldSoft.copy(alpha = a), topLeft = Offset(x - 3f, y - 5f), size = Size(6f, 10f))
        }
    }
}

/** Morning dew on the first leaf: a bead near the tip that glints. */
private fun DrawScope.drawDew(a: Offset, side: Float, strength: Float, t: Float) {
    val c = Offset(a.x + 24f * side, a.y - 18f)
    val glint = 0.5f + 0.5f * Wind.wave(t, 2.4f)
    drawCircle(GardenColors.Dew.copy(alpha = 0.55f * strength), radius = 2.4f, center = c)
    drawCircle(GardenColors.Dew.copy(alpha = strength * glint), radius = 1f, center = Offset(c.x - 0.7f, c.y - 0.7f))
    val r = 4.5f * glint
    drawLine(GardenColors.Dew.copy(alpha = 0.7f * strength * glint), Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 0.6f)
    drawLine(GardenColors.Dew.copy(alpha = 0.7f * strength * glint), Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 0.6f)
}

private fun DrawScope.drawLeaf(a: Offset, side: Float, scale: Float, droop: Float, colour: Color) {
    fun p(dx: Float, dy: Float) = Offset(a.x + dx * side * scale, a.y + dy * scale)
    val tipDrop = droop
    val leaf = Path().apply {
        moveTo(a.x, a.y)
        val c1 = p(18f, 0f); val c2 = p(30f, -11f + tipDrop); val tip = p(32f, -27f + tipDrop)
        cubicTo(c1.x, c1.y, c2.x, c2.y, tip.x, tip.y)
        val c3 = p(15f, -27f + tipDrop); val c4 = p(3f, -17f)
        cubicTo(c3.x, c3.y, c4.x, c4.y, a.x, a.y)
        close()
    }
    drawPath(leaf, colour)
}

private fun DrawScope.drawBud(c: Offset, resting: Boolean) {
    drawOval(if (resting) GardenColors.GoldDeep.copy(alpha = 0.7f) else GardenColors.Gold, topLeft = Offset(c.x - 9f, c.y - 13f), size = Size(18f, 26f))
    val sepal = Path().apply {
        moveTo(c.x - 9f, c.y + 4f)
        cubicTo(c.x - 6f, c.y + 12f, c.x + 6f, c.y + 12f, c.x + 9f, c.y + 4f)
        close()
    }
    drawPath(sepal, if (resting) GardenColors.LeafResting else GardenColors.Leaf2)
}

private fun DrawScope.drawBloom(c: Offset) {
    val petals = listOf(GardenColors.Gold, GardenColors.GoldSoft, GardenColors.GoldDeep)
    petals.forEachIndexed { i, colour ->
        rotate(degrees = i * 60f, pivot = c) {
            drawOval(colour, topLeft = Offset(c.x - 9f, c.y - 18f), size = Size(18f, 36f))
        }
    }
    drawCircle(GardenColors.BloomCore, radius = 7f, center = c)
}

private fun DrawScope.drawSeed() {
    drawOval(GardenColors.Mound, topLeft = Offset(W / 2f - 30f, H - 16f), size = Size(60f, 22f))
    drawOval(GardenColors.Seed, topLeft = Offset(W / 2f - 8f, H - 20f), size = Size(16f, 11f))
    val shoot = Path().apply {
        moveTo(W / 2f + 2f, H - 18f)
        cubicTo(W / 2f + 3f, H - 26f, W / 2f + 8f, H - 30f, W / 2f + 12f, H - 30f)
    }
    drawPath(shoot, GardenColors.Stem, style = Stroke(width = 2f, cap = StrokeCap.Round))
}
