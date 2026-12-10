package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.ui.theme.HorizonColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

// ---------------------------------------------------------------------------------------------
// The cards under the Horizon sky: the next event, the close-of-day card, "Needs you" deck, the
// space portals, the "Recently captured" fan and the memory/week pair. Stateless except for the
// motion and the dismissed "Needs you" keys. Callers pad 16 dp horizontally, except the portals and
// the shelf, which pad their own content.
// ---------------------------------------------------------------------------------------------

/** The page's one side margin: the hero's words, every section label and every card start on this line. */
internal val HorizonMargin = 20.dp

/**
 * How a section opens (design/home-first-light): a small label and a hairline, the way a magazine does it, with an
 * optional count beside the label and a quiet action at the end. "NEEDS YOU  3 ............ All tasks".
 */
@Composable
fun HorizonSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = MM.colors
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.uppercase(), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, color = colors.inkMuted,
                modifier = Modifier.semantics { heading(); contentDescription = title }
            )
            if (count != null) {
                Text("$count", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.inkFaint, modifier = Modifier.padding(start = 8.dp))
            }
            Spacer(Modifier.weight(1f))
            if (actionLabel != null && onAction != null) {
                Box(
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onAction)
                        .padding(start = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(actionLabel, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

/** The card that rises out of the horizon: the next event, counted down, with its primary action. */
@Composable
fun HorizonUpNextCard(model: HorizonUpNext, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(model.progress) {
        sweep.animateTo(model.progress.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing))
    }
    val shape = RoundedCornerShape(28.dp)
    val line = MM.colors.line
    val secondary = model.secondaryLabel
    val onSecondary = model.onSecondary
    Box(
        modifier
            .fillMaxWidth()
            .testTag("horizon_upnext")
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 24f * density
            }
            .shadow(6.dp, shape, clip = false)
            .clip(shape)
            .background(MM.colors.surface)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(model.color.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width, 0f),
                        radius = size.width * 0.6f
                    )
                )
            }
            .border(1.dp, line, shape)
            .clickable(onClick = model.onClick)
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CountdownRing(sweep = sweep.value, color = model.color, number = model.countNumber, unit = model.countUnit)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        model.eyebrow.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.08.em,
                        color = model.color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        model.title,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp,
                        color = MM.colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    model.meta?.let {
                        Text(it, fontSize = 13.sp, color = MM.colors.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            model.memory?.let { memory ->
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MM.colors.surfaceSunk)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = model.color, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(memory, fontSize = 13.sp, color = MM.colors.inkSecondary)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                HorizonPill(
                    label = model.primaryLabel,
                    icon = Icons.Rounded.PlayArrow,
                    contentColor = HorizonColors.Light,
                    container = model.color,
                    outline = null,
                    onClick = model.onPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (secondary != null && onSecondary != null) {
                    HorizonPill(
                        label = secondary,
                        icon = null,
                        contentColor = MM.colors.ink,
                        container = null,
                        outline = line,
                        onClick = onSecondary
                    )
                }
            }
        }
    }
}

/** After dark: today in a few lines, then tomorrow, on the night card (fixed colours in both themes). */
@Composable
fun HorizonCloseDayCard(model: HorizonCloseDay, modifier: Modifier = Modifier) {
    val glow = MM.colors.accent.copy(alpha = 0.35f)
    val shape = RoundedCornerShape(28.dp)
    val secondary = model.secondaryLabel
    val onSecondary = model.onSecondary
    Box(
        modifier
            .fillMaxWidth()
            .testTag("horizon_closeday")
            .clip(shape)
            .background(Brush.verticalGradient(listOf(HorizonColors.NightCard, HorizonColors.NightCardDeep)))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = Offset(size.width, 0f),
                        radius = size.width * 0.6f
                    )
                )
            }
            .padding(20.dp)
    ) {
        Column {
            Text(
                model.eyebrow.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.08.em,
                color = HorizonColors.NightInkSoft
            )
            Spacer(Modifier.height(6.dp))
            Text(
                model.title,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                color = HorizonColors.NightInk
            )
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                model.lines.forEach { DayLine(it) }
            }
            Spacer(Modifier.height(18.dp))
            // Two pills side by side only when both labels fit whole; on a phone (or with large text) they
            // stack, so "Plan tomorrow" is never cut to "Plan tomo…".
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                val sideBySide = secondary == null || maxWidth >= CloseDaySideBySide * fontScale.coerceAtLeast(1f)
                val primary: @Composable (Modifier) -> Unit = { m ->
                    HorizonPill(
                        label = model.primaryLabel,
                        icon = Icons.Rounded.DarkMode,
                        contentColor = HorizonColors.NightCard,
                        container = HorizonColors.NightInk,
                        outline = null,
                        onClick = model.onPrimary,
                        modifier = m.testTag("horizon_closeday_primary")
                    )
                }
                val second: @Composable (Modifier) -> Unit = { m ->
                    if (secondary != null && onSecondary != null) HorizonPill(
                        label = secondary,
                        icon = null,
                        contentColor = HorizonColors.NightInk,
                        container = null,
                        outline = HorizonColors.NightInk.copy(alpha = 0.3f),
                        onClick = onSecondary,
                        modifier = m.testTag("horizon_closeday_secondary")
                    )
                }
                if (sideBySide) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    primary(Modifier.weight(1f))
                    if (secondary != null) second(Modifier.weight(1f))
                } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    primary(Modifier.fillMaxWidth())
                    second(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** The card's inner width at which "Plan tomorrow" and "See the day" both fit whole side by side. */
private val CloseDaySideBySide = 360.dp

/**
 * "Needs you": a deck of up to three cards. Later, the action, or a horizontal swipe past 35% flies the top
 * card away; the dismissed keys are kept (saveable), and "Show them again" brings them back.
 */
@Composable
fun HorizonNeedsDeck(needs: List<HorizonNeed>, modifier: Modifier = Modifier, onAll: (() -> Unit)? = null) {
    if (needs.isEmpty()) return
    val dismissed = rememberSaveable(
        saver = listSaver<SnapshotStateList<String>, String>(
            save = { it.toList() },
            restore = { saved -> mutableStateListOf<String>().apply { addAll(saved) } }
        )
    ) { mutableStateListOf<String>() }
    val visible = needs.filter { it.key !in dismissed }
    Column(modifier.fillMaxWidth().testTag("horizon_needs")) {
        HorizonSectionHeader(
            title = "Needs you",
            count = visible.size,
            actionLabel = if (onAll != null) "All tasks" else null,
            onAction = onAll
        )
        Spacer(Modifier.height(14.dp))
        if (visible.isEmpty()) {
            ClearedBox(onShowAgain = { dismissed.clear() })
        } else {
            NeedDeck(visible = visible, onDismiss = { key -> if (key !in dismissed) dismissed.add(key) })
        }
    }
}

/** The space doors: a row of painted scenes, each lifting when pressed. */
@Composable
fun HorizonPortals(portals: List<HorizonPortal>, modifier: Modifier = Modifier) {
    if (portals.isEmpty()) return
    Column(modifier.fillMaxWidth().testTag("horizon_portals")) {
        HorizonSectionHeader("Your spaces", Modifier.padding(horizontal = HorizonMargin))
        LazyRow(
            contentPadding = PaddingValues(start = HorizonMargin, end = HorizonMargin, top = 14.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(portals) { portal -> PortalCard(portal) }
        }
    }
}

/** "Recently captured": the first three notes fanned like cards on a table. */
@Composable
fun HorizonShelf(notes: List<HorizonNote>, modifier: Modifier = Modifier, onAll: (() -> Unit)? = null) {
    if (notes.isEmpty()) return
    Column(modifier.fillMaxWidth().testTag("horizon_shelf")) {
        HorizonSectionHeader(
            title = "Pick up where you left off",
            modifier = Modifier.padding(horizontal = HorizonMargin),
            actionLabel = if (onAll != null) "All notes" else null,
            onAction = onAll
        )
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().height(226.dp)) {
            val w = maxWidth - HorizonMargin * 2
            val fan = listOf(
                FanSlot(x = HorizonMargin, y = 14.dp, rotation = -7f),
                FanSlot(x = HorizonMargin + (w - 160.dp) / 2f, y = 0.dp, rotation = 0f),
                FanSlot(x = HorizonMargin + (w - 160.dp), y = 16.dp, rotation = 7f)
            )
            // The middle card is drawn last, so it sits on top of the fan.
            for (i in listOf(0, 2, 1)) {
                val note = notes.getOrNull(i) ?: continue
                key(note.key) { NoteCard(note = note, slot = fan[i]) }
            }
        }
    }
}

/** "A year ago today" and "Your week", side by side. Either may be missing. */
@Composable
fun HorizonMemoryAndWeek(memory: HorizonMemory?, week: HorizonWeek?, modifier: Modifier = Modifier) {
    if (memory == null && week == null) return
    Row(
        modifier.fillMaxWidth().testTag("horizon_week"),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (memory != null) MemoryCard(memory = memory, modifier = Modifier.weight(1f))
        if (week != null) WeekCard(week = week, modifier = Modifier.weight(1f))
    }
}

// ---------------------------------------------------------------------------------------------
// Shared parts
// ---------------------------------------------------------------------------------------------

/** A pill button. [height] is 48 dp unless a card is tight (40 dp). */
@Composable
private fun HorizonPill(
    label: String,
    icon: ImageVector?,
    contentColor: Color,
    container: Color?,
    outline: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp
) {
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier
            .height(height)
            .clip(shape)
            .then(if (container != null) Modifier.background(container) else Modifier)
            .then(if (outline != null) Modifier.border(1.dp, outline, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            label,
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DayLine(line: HorizonDayLine) {
    Row(verticalAlignment = Alignment.Top) {
        Canvas(Modifier.padding(top = 4.dp).size(16.dp)) {
            // A glowing 8 dp dot: a soft halo, then the core.
            drawCircle(color = line.color.copy(alpha = 0.3f), radius = 8.dp.toPx())
            drawCircle(color = line.color, radius = 4.dp.toPx())
        }
        Spacer(Modifier.width(10.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = HorizonColors.NightInkSoft)) { append("${line.where} · ") }
                append(line.text)
            },
            fontSize = 14.sp,
            color = HorizonColors.NightInk
        )
    }
}

@Composable
private fun CountdownRing(sweep: Float, color: Color, number: String, unit: String) {
    val track = MM.colors.track
    val ink = MM.colors.ink
    val muted = MM.colors.inkMuted
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2f
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arc,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Short counts only ("78", "3h", "6:30"); longer ones step down so they stay inside the ring.
            Text(
                number, fontFamily = OutfitFamily, fontWeight = FontWeight.Bold,
                fontSize = if (number.length <= 3) 17.sp else 14.sp, color = ink, maxLines = 1, softWrap = false
            )
            if (unit.isNotEmpty()) Text(unit, fontSize = 9.5.sp, color = muted, maxLines = 1, softWrap = false)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Needs you
// ---------------------------------------------------------------------------------------------

@Composable
private fun NeedDeck(visible: List<HorizonNeed>, onDismiss: (String) -> Unit) {
    val shown = visible.take(3)
    Box(Modifier.fillMaxWidth().height(184.dp)) {
        shown.forEachIndexed { depth, need ->
            key(need.key) {
                NeedCard(
                    need = need,
                    depth = depth,
                    onDismiss = onDismiss,
                    modifier = Modifier.align(Alignment.TopCenter).zIndex((3 - depth).toFloat())
                )
            }
        }
    }
}

@Composable
private fun NeedCard(
    need: HorizonNeed,
    depth: Int,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val isTop = depth == 0
    val shape = RoundedCornerShape(24.dp)
    val line = MM.colors.line

    fun settle() {
        scope.launch {
            dragX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    fun fly(direction: Float) {
        scope.launch {
            dragX.animateTo(direction * widthPx.coerceAtLeast(1f) * 1.15f, tween(380))
            onDismiss(need.key)
        }
    }

    val cardGesture = if (isTop) {
        Modifier
            .pointerInput(need.key) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val x = dragX.value
                        if (abs(x) > widthPx * 0.35f) {
                            fly(if (x < 0f) -1f else 1f)
                        } else {
                            settle()
                        }
                    },
                    onDragCancel = { settle() },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        scope.launch { dragX.snapTo(dragX.value + amount) }
                    }
                )
            }
            .clickable(onClick = need.onClick)
    } else {
        Modifier
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(160.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .graphicsLayer {
                if (isTop) {
                    val w = if (widthPx > 0f) widthPx else 1f
                    translationX = dragX.value
                    rotationZ = (dragX.value / w).coerceIn(-1.15f, 1.15f) * (14f / 1.15f)
                } else {
                    translationY = 12f * depth * density
                    scaleX = 1f - 0.05f * depth
                    scaleY = 1f - 0.05f * depth
                    alpha = 1f - 0.18f * depth
                }
            }
            .clip(shape)
            .background(MM.colors.surface)
            .border(1.dp, line, shape)
            .then(cardGesture)
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                NeedIcon(kind = need.kind, color = need.color)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        need.eyebrow.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.08.em,
                        color = need.color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        need.title,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MM.colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    need.sub?.let {
                        Text(it, fontSize = 13.sp, color = MM.colors.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            val progress = need.progress
            if (need.kind == HorizonNeedKind.PROCESSING && progress != null) {
                Spacer(Modifier.height(10.dp))
                ShimmerBar(progress = progress, color = need.color, track = MM.colors.track)
            }
            Spacer(Modifier.weight(1f))
            if (isTop) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizonPill(
                        label = need.actionLabel,
                        icon = null,
                        contentColor = HorizonColors.Light,
                        container = need.color,
                        outline = null,
                        onClick = {
                            need.onAction()
                            fly(1f)
                        },
                        modifier = Modifier.weight(1f),
                        height = 40.dp
                    )
                    HorizonPill(
                        label = "Later",
                        icon = null,
                        contentColor = MM.colors.ink,
                        container = MM.colors.surfaceSunk,
                        outline = null,
                        onClick = { fly(1f) },
                        modifier = Modifier.weight(1f),
                        height = 40.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun NeedIcon(kind: HorizonNeedKind, color: Color) {
    val icon = when (kind) {
        HorizonNeedKind.TASK -> Icons.Outlined.CheckCircle
        HorizonNeedKind.PROCESSING -> Icons.Rounded.GraphicEq
        HorizonNeedKind.READING -> Icons.Rounded.MenuBook
    }
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    }
}

/** A processing bar: the filled part moves with a shimmer highlight. */
@Composable
private fun ShimmerBar(progress: Float, color: Color, track: Color) {
    val transition = rememberInfiniteTransition(label = "need_shimmer")
    val phase by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(animation = tween(1600, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "need_shimmer_phase"
    )
    val bar = RoundedCornerShape(3.dp)
    Box(Modifier.fillMaxWidth().height(6.dp).clip(bar).background(track)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().clip(bar).background(color)) {
            Canvas(Modifier.fillMaxSize()) {
                val x = phase * size.width
                val reach = size.width * 0.3f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, HorizonColors.Light.copy(alpha = 0.55f), Color.Transparent),
                        start = Offset(x - reach, 0f),
                        end = Offset(x + reach, 0f)
                    )
                )
            }
        }
    }
}

@Composable
private fun ClearedBox(onShowAgain: () -> Unit) {
    val dash = MM.colors.line
    Box(
        Modifier
            .fillMaxWidth()
            .height(160.dp)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawRoundRect(
                    color = dash,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("All clear.", fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = MM.colors.ink)
            TextButton(
                onClick = onShowAgain,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = MM.colors.accent)
            ) {
                Text("Show them again", fontSize = 15.sp)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Portals
// ---------------------------------------------------------------------------------------------

@Composable
private fun PortalCard(portal: HorizonPortal) {
    val density = LocalDensity.current.density
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "portal_lift"
    )
    val (light, deep) = portalGradient(portal.space)
    val shape = RoundedCornerShape(26.dp)
    val description = portal.line?.let { "${portal.title}: $it" } ?: portal.title
    Box(
        Modifier
            .size(width = 158.dp, height = 206.dp)
            .graphicsLayer {
                rotationY = -8f * lift
                translationY = -6f * lift * density
                cameraDistance = 12f * density
            }
            .shadow(
                10.dp,
                shape,
                clip = false,
                ambientColor = deep.copy(alpha = 0.4f),
                spotColor = deep.copy(alpha = 0.5f)
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(light, deep)))
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = portal.onClick)
    ) {
        Canvas(Modifier.fillMaxSize()) { drawPortalScene(portal.space) }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, HorizonColors.PortalScrim)))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column {
                Text(
                    portal.title,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = HorizonColors.PortalInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                portal.line?.let {
                    Text(
                        it,
                        fontSize = 12.sp,
                        color = HorizonColors.PortalInk.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun portalGradient(space: NotebookSpace?): Pair<Color, Color> = when (space) {
    NotebookSpace.WORK -> HorizonColors.Work to HorizonColors.WorkDeep
    NotebookSpace.LEARNING -> HorizonColors.Learning to HorizonColors.LearningDeep
    NotebookSpace.FAITH -> HorizonColors.Faith to HorizonColors.FaithDeep
    NotebookSpace.PERSONAL -> HorizonColors.Personal to HorizonColors.PersonalDeep
    null -> HorizonColors.Tasks to HorizonColors.TasksDeep
}

private fun DrawScope.drawPortalScene(space: NotebookSpace?) {
    val w = size.width
    val h = size.height
    when (space) {
        NotebookSpace.WORK -> drawWorkScene(w, h)
        NotebookSpace.LEARNING -> drawLearningScene(w, h)
        NotebookSpace.FAITH -> drawFaithScene(w, h)
        NotebookSpace.PERSONAL -> drawPersonalScene(w, h)
        null -> drawTasksScene(w, h)
    }
}

/** Work: a skyline of four buildings with a grid of lit windows. */
private fun DrawScope.drawWorkScene(w: Float, h: Float) {
    val ground = h * 0.9f
    val win = 2.dp.toPx()
    // x fraction, width fraction, height fraction
    val buildings = listOf(
        Triple(0.08f, 0.20f, 0.46f),
        Triple(0.31f, 0.22f, 0.66f),
        Triple(0.56f, 0.18f, 0.54f),
        Triple(0.77f, 0.18f, 0.36f)
    )
    buildings.forEachIndexed { i, (x, bw, bh) ->
        val top = ground - h * bh
        val color = if (i % 2 == 0) HorizonColors.WorkBuilding else HorizonColors.WorkBuildingDeep
        drawRect(color, topLeft = Offset(w * x, top), size = Size(w * bw, ground - top))
        for (row in 0 until 4) {
            for (col in 0 until 2) {
                val cx = w * x + w * bw * (0.25f + 0.45f * col)
                val cy = top + h * (0.07f + 0.12f * row)
                if (cy < ground - h * 0.06f) drawCircle(HorizonColors.WorkWindow.copy(alpha = 0.9f), radius = win, center = Offset(cx, cy))
            }
        }
    }
}

/** Learning: a shelf of six book spines, one with a ribbon bookmark. */
private fun DrawScope.drawLearningScene(w: Float, h: Float) {
    val shelfY = h * 0.70f
    val spines = listOf(
        HorizonColors.SpineGold,
        HorizonColors.SpinePaper,
        HorizonColors.SpineCoral,
        HorizonColors.SpineMint,
        HorizonColors.SpineSea,
        HorizonColors.SpinePaper
    )
    val heights = listOf(0.44f, 0.38f, 0.50f, 0.40f, 0.46f, 0.36f)
    val bookW = w * 0.11f
    val gap = w * 0.02f
    val startX = (w - (6 * bookW + 5 * gap)) / 2f
    spines.forEachIndexed { i, color ->
        val x = startX + i * (bookW + gap)
        val bh = h * heights[i]
        drawRoundRect(
            color,
            topLeft = Offset(x, shelfY - bh),
            size = Size(bookW, bh),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
    // The ribbon hangs from the top of the third spine.
    val ribbonX = startX + 2 * (bookW + gap) + bookW * 0.3f
    drawRect(
        HorizonColors.Ribbon,
        topLeft = Offset(ribbonX, shelfY - h * heights[2]),
        size = Size(bookW * 0.22f, h * 0.14f)
    )
    drawRect(HorizonColors.LearningShelf, topLeft = Offset(w * 0.06f, shelfY), size = Size(w * 0.88f, h * 0.05f))
}

/** Faith: an arched window with a soft glow, two light rays and cross bars. */
private fun DrawScope.drawFaithScene(w: Float, h: Float) {
    val cx = w / 2f
    val left = w * 0.27f
    val right = w * 0.73f
    val radius = (right - left) / 2f
    val archTop = h * 0.22f
    val bottom = h * 0.80f
    val springY = archTop + radius
    val glowCenter = Offset(cx, springY)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(HorizonColors.FaithWindow.copy(alpha = 0.55f), Color.Transparent),
            center = glowCenter,
            radius = w * 0.6f
        ),
        radius = w * 0.6f,
        center = glowCenter
    )
    val half = 4.dp.toPx()
    val rays = listOf(
        Path().apply {
            moveTo(cx - half, springY)
            lineTo(cx + half, springY)
            lineTo(w * 0.42f, h)
            lineTo(w * 0.12f, h)
            close()
        },
        Path().apply {
            moveTo(cx - half, springY)
            lineTo(cx + half, springY)
            lineTo(w * 0.88f, h)
            lineTo(w * 0.58f, h)
            close()
        }
    )
    rays.forEach { drawPath(it, HorizonColors.FaithRay) }
    val window = Path().apply {
        moveTo(left, bottom)
        lineTo(left, springY)
        arcTo(Rect(left, archTop, right, archTop + 2f * radius), 180f, 180f, false)
        lineTo(right, bottom)
        close()
    }
    drawPath(window, HorizonColors.FaithWindow)
    drawPath(window, HorizonColors.FaithFrame, style = Stroke(width = 4.dp.toPx()))
    drawRect(
        HorizonColors.FaithFrame,
        topLeft = Offset(cx - 1.5f.dp.toPx(), archTop),
        size = Size(3.dp.toPx(), bottom - archTop)
    )
    drawRect(
        HorizonColors.FaithFrame,
        topLeft = Offset(left, springY - 1.5f.dp.toPx()),
        size = Size(right - left, 3.dp.toPx())
    )
}

/** Personal: a hill, a stem with two leaves and a ribbon-coloured bud, under a glowing sun. */
private fun DrawScope.drawPersonalScene(w: Float, h: Float) {
    val sun = Offset(w * 0.72f, h * 0.26f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(HorizonColors.Sunny.copy(alpha = 0.5f), Color.Transparent),
            center = sun,
            radius = w * 0.3f
        ),
        radius = w * 0.3f,
        center = sun
    )
    drawCircle(HorizonColors.Sunny, radius = w * 0.12f, center = sun)
    drawOval(HorizonColors.PersonalHill, topLeft = Offset(-w * 0.35f, h * 0.72f), size = Size(w * 1.7f, h * 0.6f))
    val stemX = w * 0.5f
    drawRect(
        HorizonColors.Stem,
        topLeft = Offset(stemX - 1.5f.dp.toPx(), h * 0.46f),
        size = Size(3.dp.toPx(), h * 0.32f)
    )
    drawLeaf(stemX, h * 0.60f, w * 0.22f, HorizonColors.Leaf, toRight = true)
    drawLeaf(stemX, h * 0.68f, w * 0.18f, HorizonColors.LeafDeep, toRight = false)
    drawCircle(HorizonColors.Ribbon, radius = 5.dp.toPx(), center = Offset(stemX, h * 0.44f))
}

private fun DrawScope.drawLeaf(x: Float, y: Float, length: Float, color: Color, toRight: Boolean) {
    val dir = if (toRight) 1f else -1f
    val leaf = Path().apply {
        moveTo(x, y)
        quadraticBezierTo(x + dir * length * 0.5f, y - length * 0.5f, x + dir * length, y)
        quadraticBezierTo(x + dir * length * 0.5f, y + length * 0.4f, x, y)
        close()
    }
    drawPath(leaf, color)
}

/** Tasks: three stacked white cards, each with a check mark. */
private fun DrawScope.drawTasksScene(w: Float, h: Float) {
    val cardW = w * 0.58f
    val cardH = h * 0.16f
    val left = (w - cardW) / 2f
    val corner = CornerRadius(10.dp.toPx())
    val tops = listOf(0.20f, 0.38f, 0.56f)
    val alphas = listOf(0.5f, 0.75f, 1f)
    tops.forEachIndexed { i, fraction ->
        val top = h * fraction
        val a = alphas[i]
        drawRoundRect(HorizonColors.Light.copy(alpha = a), topLeft = Offset(left, top), size = Size(cardW, cardH), cornerRadius = corner)
        val check = Path().apply {
            moveTo(left + cardW * 0.14f, top + cardH * 0.5f)
            lineTo(left + cardW * 0.22f, top + cardH * 0.66f)
            lineTo(left + cardW * 0.34f, top + cardH * 0.34f)
        }
        drawPath(check, HorizonColors.TasksDeep.copy(alpha = a), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        drawRoundRect(
            HorizonColors.TasksDeep.copy(alpha = 0.35f * a),
            topLeft = Offset(left + cardW * 0.42f, top + cardH * 0.42f),
            size = Size(cardW * 0.42f, cardH * 0.16f),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Recently captured
// ---------------------------------------------------------------------------------------------

private class FanSlot(val x: Dp, val y: Dp, val rotation: Float)

@Composable
private fun NoteCard(note: HorizonNote, slot: FanSlot) {
    val density = LocalDensity.current.density
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "shelf_lift"
    )
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .offset(x = slot.x, y = slot.y)
            .width(160.dp)
            .height(196.dp)
            .graphicsLayer {
                // Pressed: lift 14 dp, straighten, scale 1.04.
                translationY = -14f * lift * density
                rotationZ = slot.rotation * (1f - lift)
                scaleX = 1f + 0.04f * lift
                scaleY = 1f + 0.04f * lift
            }
            .shadow(6.dp, shape, clip = false)
            .clip(shape)
            .background(MM.colors.surface)
            .border(1.dp, MM.colors.line, shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = note.onClick)
    ) {
        Box(Modifier.fillMaxWidth().height(6.dp).background(note.color))
        Column(Modifier.weight(1f).fillMaxWidth().padding(14.dp)) {
            Text(
                note.kind.uppercase(),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.06.em,
                color = note.color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                note.title,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 19.sp,
                color = MM.colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            note.line?.let {
                Text(it, fontSize = 12.sp, color = MM.colors.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (note.audio) {
                Spacer(Modifier.height(10.dp))
                Waveform(seed = note.key, color = note.color)
            }
            Spacer(Modifier.weight(1f))
            Text(
                note.meta,
                fontSize = 11.5.sp,
                color = MM.colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 26 bars, heights fixed by the note's key, so a recording always looks the same. */
@Composable
private fun Waveform(seed: String, color: Color) {
    val heights = remember(seed) {
        val random = Random(seed.hashCode())
        FloatArray(26) { 0.25f + 0.75f * random.nextFloat() }
    }
    Canvas(Modifier.fillMaxWidth().height(22.dp)) {
        val bar = 3.dp.toPx()
        val gap = (size.width - bar * 26) / 25f
        heights.forEachIndexed { i, fraction ->
            val barH = size.height * fraction
            drawRect(
                color.copy(alpha = 0.55f),
                topLeft = Offset(i * (bar + gap), (size.height - barH) / 2f),
                size = Size(bar, barH)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Memory and week
// ---------------------------------------------------------------------------------------------

@Composable
private fun MemoryCard(memory: HorizonMemory, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    val labelColor = if (MM.colors.isDark) HorizonColors.Personal else HorizonColors.PersonalDeep
    Column(
        modifier
            .clip(shape)
            .background(MM.colors.surface)
            .border(1.dp, MM.colors.line, shape)
            .clickable(onClick = memory.onClick)
            .padding(14.dp)
    ) {
        Text(
            memory.label.uppercase(),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.06.em,
            color = labelColor
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Polaroid() }
        Spacer(Modifier.height(12.dp))
        Text(
            memory.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MM.colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A tilted white print with a sunny-to-tasks picture and four small silhouettes. */
@Composable
private fun Polaroid() {
    val frame = RoundedCornerShape(4.dp)
    Column(
        Modifier
            .width(118.dp)
            .rotate(-4f)
            .shadow(8.dp, frame)
            .background(HorizonColors.Light, frame)
            .padding(7.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(82.dp)
                .background(Brush.linearGradient(listOf(HorizonColors.Sunny, HorizonColors.Personal, HorizonColors.Tasks)))
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val silhouette = HorizonColors.PersonalHill.copy(alpha = 0.4f)
                listOf(0.2f, 0.4f, 0.6f, 0.8f).forEach { fx ->
                    val cx = size.width * fx
                    drawCircle(silhouette, radius = 4.dp.toPx(), center = Offset(cx, size.height * 0.46f))
                    drawRoundRect(
                        silhouette,
                        topLeft = Offset(cx - 8.dp.toPx(), size.height * 0.56f),
                        size = Size(16.dp.toPx(), size.height * 0.4f),
                        cornerRadius = CornerRadius(8.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekCard(week: HorizonWeek, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    val track = MM.colors.track
    Column(
        modifier
            .clip(shape)
            .background(MM.colors.surface)
            .border(1.dp, MM.colors.line, shape)
            .clickable(onClick = week.onClick)
            .padding(14.dp)
    ) {
        Text("Your week", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.06.em, color = MM.colors.accent)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(104.dp)) {
                val stroke = 8.dp.toPx()
                val center = Offset(size.width / 2f, size.height / 2f)
                val radii = listOf(46.dp.toPx(), 34.dp.toPx(), 22.dp.toPx())
                week.rings.take(3).forEachIndexed { i, (value, ringColor) ->
                    val r = radii[i]
                    val topLeft = Offset(center.x - r, center.y - r)
                    val arcSize = Size(r * 2f, r * 2f)
                    drawArc(
                        color = track,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * value.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(week.line, fontSize = 12.sp, color = MM.colors.inkMuted)
    }
}
