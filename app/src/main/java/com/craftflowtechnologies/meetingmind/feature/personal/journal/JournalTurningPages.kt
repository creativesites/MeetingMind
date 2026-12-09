package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

/** Where a swipe settles: a turn of more than this much of the page, or a flick, carries over. */
internal object PageTurn {
    const val CARRY = 0.35f
    const val FLICK = 1100f

    /** The leaf after a swipe of [turn] (positive: forward) at [velocity] px/s, kept inside 0 until [count]. */
    fun settle(leaf: Int, count: Int, turn: Float, velocity: Float): Int {
        val forward = turn > 0f
        val flick = if (forward) velocity < -FLICK else velocity > FLICK
        val carry = turn != 0f && (abs(turn) > CARRY || flick)
        val next = if (carry) leaf + if (forward) 1 else -1 else leaf
        return next.coerceIn(0, (count - 1).coerceAtLeast(0))
    }

    /** How far a drag of [dx] px turns the page, held at the first and last leaf. */
    fun drag(turn: Float, dx: Float, width: Float, leaf: Int, count: Int): Float {
        var t = turn - dx / width.coerceAtLeast(1f)
        if (leaf >= count - 1) t = t.coerceAtMost(0f)
        if (leaf <= 0) t = t.coerceAtLeast(0f)
        return t.coerceIn(-1f, 1f)
    }
}

/**
 * Pages that turn one at a time. Swipe left and the page lifts on the spine and turns over to show
 * the next; swipe right and the one before turns back. With motion reduced, a swipe changes the
 * page without the turn. The corners have buttons for the same, for TalkBack and for one hand.
 */
@Composable
internal fun TurningPages(
    count: Int, leaf: Int, animate: Boolean, c: JournalUi, onLeaf: (Int) -> Unit,
    modifier: Modifier = Modifier, page: @Composable (Int) -> Unit
) {
    val turn = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var width by remember { mutableFloatStateOf(1f) }
    val now by rememberUpdatedState(leaf)
    val pages by rememberUpdatedState(count)
    val leafOn = leaf.coerceIn(0, (count - 1).coerceAtLeast(0))

    fun settle(velocity: Float) {
        scope.launch {
            val t = turn.value
            val next = PageTurn.settle(now, pages, t, velocity)
            if (next != now) {
                if (animate) turn.animateTo(if (t > 0f) 1f else -1f, tween(((1f - abs(t)) * 380).toInt().coerceAtLeast(120), easing = FastOutSlowInEasing))
                onLeaf(next)
                turn.snapTo(0f)
            } else if (animate) turn.animateTo(0f, tween(220)) else turn.snapTo(0f)
        }
    }

    fun turnTo(forward: Boolean) {
        val next = (now + if (forward) 1 else -1).coerceIn(0, (pages - 1).coerceAtLeast(0))
        if (next == now) return
        scope.launch {
            if (animate) turn.animateTo(if (forward) 1f else -1f, tween(420, easing = FastOutSlowInEasing))
            onLeaf(next)
            turn.snapTo(0f)
        }
    }

    Box(
        modifier.fillMaxSize().onSizeChanged { width = it.width.toFloat() }
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = { settle(tracker.calculateVelocity().x) },
                    onDragCancel = { settle(0f) }
                ) { change, dx ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    val t = PageTurn.drag(turn.value, dx, width, now, pages)
                    scope.launch { turn.snapTo(t) }
                }
            }
            .testTag("journal_turning_pages")
    ) {
        val t = if (animate) turn.value else 0f
        // The page underneath first, then the leaf that turns over it. Keyed, so a page keeps its
        // scroll as it moves from turning to lying flat.
        val under = when { t > 0f -> leafOn + 1; t < 0f -> leafOn; else -> null }
        val over = when { t > 0f -> leafOn; t < 0f -> leafOn - 1; else -> leafOn }
        val rotation = if (t > 0f) -180f * t else if (t < 0f) -180f * (1f + t) else 0f
        listOfNotNull(under, over).filter { it in 0 until count.coerceAtLeast(1) }.forEach { i ->
            key(i) {
                val turning = i == over && t != 0f
                Box(
                    Modifier.fillMaxSize().zIndex(if (turning) 1f else 0f)
                        .graphicsLayer {
                            if (turning) {
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                rotationY = rotation
                                cameraDistance = 14f * density
                            }
                        }
                        .drawWithContent {
                            if (turning && abs(rotation) > 90f) {
                                // The back of the leaf: plain paper, shaded towards the spine.
                                drawRect(c.paper)
                                drawRect(Brush.horizontalGradient(listOf(JournalColors.PaperShade, Color.Transparent), 0f, size.width * 0.5f))
                            } else {
                                drawContent()
                                if (turning) drawRect(JournalColors.PaperShade.copy(alpha = (abs(rotation) / 90f) * 0.55f))
                                else if (t != 0f) {
                                    // The shadow of the turning leaf falling on the page beneath.
                                    val lift = 1f - abs(abs(rotation) - 90f) / 90f
                                    drawRect(JournalColors.PaperShade.copy(alpha = lift * 0.5f), size = Size(size.width * (1f - abs(t)), size.height))
                                }
                            }
                        }
                ) { page(i) }
            }
        }
        if (count > 1) {
            if (leafOn > 0) Corner(Alignment.BottomStart, false, c) { turnTo(false) }
            if (leafOn < count - 1) Corner(Alignment.BottomEnd, true, c) { turnTo(true) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Corner(align: Alignment, forward: Boolean, c: JournalUi, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.align(align).zIndex(2f).padding(4.dp).size(44.dp).testTag(if (forward) "journal_turn_next" else "journal_turn_back")
    ) {
        Icon(
            if (forward) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = if (forward) "Turn the page" else "Turn back a page", tint = c.paperInkSoft
        )
    }
}

/** One page of the journal as it lies in the open book: the day, the words, a picture and a flower. */
@Composable
internal fun LeafPage(e: JournalEntry, number: Int, of: Int, today: LocalDate, c: JournalUi, onOpen: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(c.paper).verticalScroll(rememberScrollState())
            .padding(start = 26.dp, end = 18.dp, top = 20.dp, bottom = 56.dp).testTag("journal_leaf_${e.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(InkBlot).background(JournalColors.moodInk(e.shownMood?.name, c.isDark)))
            Spacer(Modifier.size(8.dp))
            Text(e.date.format(DayLong), color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("p. $number", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp, modifier = Modifier.semantics { contentDescription = "Page $number of $of" })
        }
        Text(e.title.ifBlank { "A page" }, color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 29.sp)
        e.prompt?.let { Text(it, color = if (c.isDark) c.paperInkSoft else JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 20.sp, lineHeight = 22.sp) }
        if (e.writing) Text("Zuri is writing this page…", color = c.accent, fontFamily = InterFamily, fontSize = 14.sp)
        e.paragraphs.take(2).forEach { p ->
            Text(
                p, color = c.paperInk, fontFamily = if (e.hand) CaveatFamily else FrauncesFamily,
                fontSize = if (e.hand) 21.sp else 16.sp, lineHeight = if (e.hand) 24.sp else 25.sp, maxLines = 8, overflow = TextOverflow.Ellipsis
            )
        }
        val more = e.paragraphs.size > 2
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            e.pictures.firstOrNull()?.let { TapedPicture(it, -3f, onOpen) }
            e.bloom?.let { PressedBloom(it, small = true, modifier = Modifier.padding(top = 8.dp)) }
        }
        Spacer(Modifier.height(2.dp))
        JournalPill(if (more) "Read the whole page" else "Open this page", c.copy(ink = c.paperInk, line = c.paperRule), "journal_leaf_open", PillKind.QUIET, onClick = onOpen)
    }
}

