package com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.feature.learn.StudyBlock
import com.craftflowtechnologies.meetingmind.feature.learn.formatLectureTime
import com.craftflowtechnologies.meetingmind.ui.theme.LearningReadingFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlin.math.roundToInt

/*
 * The blocks a study section carries, drawn by type (StudyBlocks.kt). Each one is a plain card on the MM tokens, so
 * it reads the same in light and dark. Anything tappable has a 48 dp target and a name for TalkBack.
 */

/** One block of a section, by type. A block that came from the lecture offers "Lecture m:ss" when it has a time. */
@Composable
internal fun StudyBlockView(block: StudyBlock, onPlayFrom: (Long) -> Unit) {
    when (block) {
        is StudyBlock.Chart -> ChartBlockView(block, onPlayFrom)
        is StudyBlock.Formula -> FormulaBlockView(block)
        is StudyBlock.Table -> TableBlockView(block)
        is StudyBlock.Timeline -> TimelineBlockView(block, onPlayFrom)
        is StudyBlock.Cards -> CardsBlockView(block)
        is StudyBlock.Views -> ViewsBlockView(block)
        is StudyBlock.WorkedExample -> WorkedExampleBlockView(block)
        is StudyBlock.Code -> CodeBlockView(block)
    }
    if (block !is StudyBlock.Timeline) {
        block.sourceMs?.let { ms -> LectureTimeButton(ms, onPlayFrom) }
    }
}

@Composable
internal fun LectureTimeButton(ms: Long, onPlayFrom: (Long) -> Unit) {
    val time = formatLectureTime(ms)
    SecondaryButton(
        text = "Lecture $time",
        onClick = { onPlayFrom(ms) },
        modifier = Modifier.semantics { contentDescription = "Play the lecture from $time" },
        leadingIcon = Icons.Rounded.PlayArrow
    )
}

/** Numbers as a learner reads them: "2", "0.5", never "2.00". */
internal fun formatValue(v: Float): String {
    val rounded = (v * 100).roundToInt() / 100f
    return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
}

/** The white-ish card every block sits in. */
@Composable
private fun BlockCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MM.radius.card)
            .background(MM.colors.surface, MM.radius.card)
            .border(MMSize.hairline, MM.colors.line, MM.radius.card)
            .padding(MM.space.m),
        verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) { content() }
}

// ---------------------------------------------------------------------------------- chart

/** A line chart from the lecture: axes, labels, guide lines and (when explorable) a point to move along the curve. */
@Composable
internal fun ChartBlockView(chart: StudyBlock.Chart, onPlayFrom: (Long) -> Unit) {
    val c = MM.colors
    val measurer = rememberTextMeasurer()
    val labelStyle = MM.type.caption.copy(color = c.inkSecondary)
    val guideStyle = MM.type.caption.copy(color = c.inkSecondary, fontWeight = FontWeight.SemiBold)
    val seriesColors = listOf(c.accent, c.gold, c.speaker3)
    val allPoints = chart.series.flatMap { it.points }
    val guideX = chart.guides.mapNotNull { it.x }
    val guideY = chart.guides.mapNotNull { it.y }
    val xMin = (allPoints.map { it.x } + guideX + listOf(0f)).minOrNull() ?: 0f
    val xMaxRaw = (allPoints.map { it.x } + guideX).maxOrNull() ?: 1f
    val xMax = if (xMaxRaw <= xMin) xMin + 1f else xMaxRaw
    val yMin = (allPoints.map { it.y } + listOf(0f)).minOrNull() ?: 0f
    val yMaxRaw = (allPoints.map { it.y } + guideY).maxOrNull() ?: 1f
    val yMax = if (yMaxRaw <= yMin) yMin + 1f else yMaxRaw
    val first = chart.series.firstOrNull()?.points?.sortedBy { it.x }.orEmpty()
    var position by rememberSaveable(chart.title) { mutableStateOf(0.5f) }
    val pointIndex = if (first.isEmpty()) 0 else (position * (first.size - 1)).roundToInt().coerceIn(0, first.size - 1)
    val marked = first.getOrNull(pointIndex)

    BlockCard {
        Text(chart.title, style = MM.type.bodyStrong, color = c.ink)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .semantics {
                    contentDescription = "${chart.title}. ${chart.yLabel} against ${chart.xLabel}."
                }
        ) {
            val left = 16f
            val right = size.width - 8f
            val top = 24f
            val bottom = size.height - 36f
            fun unwrapped(text: String, style: TextStyle = guideStyle.copy(color = c.goldInk)) =
                measurer.measure(AnnotatedString(text), style = style, softWrap = false)
            fun px(x: Float) = left + (x - xMin) / (xMax - xMin) * (right - left)
            fun py(y: Float) = bottom - (y - yMin) / (yMax - yMin) * (bottom - top)
            val axis = c.inkMuted
            drawLine(axis, Offset(left, top), Offset(left, bottom), strokeWidth = 1.5f)
            drawLine(axis, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.5f)
            val dashed = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            chart.guides.forEach { guide ->
                guide.x?.let { gx ->
                    drawLine(c.gold, Offset(px(gx), top), Offset(px(gx), bottom), strokeWidth = 1.2f, pathEffect = dashed)
                    drawText(unwrapped(guide.label), topLeft = Offset(px(gx) + 4f, top - 2f))
                }
                guide.y?.let { gy ->
                    drawLine(c.gold, Offset(left, py(gy)), Offset(right, py(gy)), strokeWidth = 1.2f, pathEffect = dashed)
                    drawText(unwrapped(guide.label), topLeft = Offset(right - 72f, py(gy) - 18f))
                }
            }
            chart.series.forEachIndexed { i, series ->
                val color = seriesColors[i % seriesColors.size]
                val sorted = series.points.sortedBy { it.x }
                val path = androidx.compose.ui.graphics.Path()
                sorted.forEachIndexed { j, p ->
                    if (j == 0) path.moveTo(px(p.x), py(p.y)) else path.lineTo(px(p.x), py(p.y))
                }
                val style = if (series.dashed) Stroke(width = 3f, cap = StrokeCap.Round, pathEffect = dashed)
                else Stroke(width = 3f, cap = StrokeCap.Round)
                drawPath(path, color, style = style)
            }
            marked?.let { p ->
                drawLine(c.accent.copy(alpha = 0.5f), Offset(px(p.x), py(p.y)), Offset(px(p.x), bottom), strokeWidth = 1f)
                drawCircle(c.surface, radius = 7f, center = Offset(px(p.x), py(p.y)))
                drawCircle(c.accent, radius = 7f, center = Offset(px(p.x), py(p.y)), style = Stroke(width = 3f))
            }
            drawText(unwrapped(chart.xLabel, labelStyle), topLeft = Offset(right - 120f, bottom + 8f))
            drawText(unwrapped(chart.yLabel, labelStyle), topLeft = Offset(left + 4f, top - 22f))
        }
        if (chart.explorable && marked != null) {
            Text("Move the point along the curve", style = MM.type.secondary, color = c.inkSecondary)
            Slider(
                value = position,
                onValueChange = { position = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MMSize.minTouch)
                    .semantics { contentDescription = "Move the point along the curve" }
            )
            Text(
                "${chart.xLabel} = ${formatValue(marked.x)}   ${chart.yLabel} = ${formatValue(marked.y)}",
                style = MM.type.secondary.copy(fontFamily = FontFamily.Monospace),
                color = c.accent
            )
        }
    }
}

// ---------------------------------------------------------------------------------- formula

/** A formula, plainly written, with "Each symbol" opening what every letter means. */
@Composable
internal fun FormulaBlockView(formula: StudyBlock.Formula) {
    val c = MM.colors
    var open by rememberSaveable(formula.expression) { mutableStateOf(false) }
    BlockCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Text(
                formula.expression,
                style = MM.type.title.copy(fontFamily = LearningReadingFamily),
                color = c.ink,
                modifier = Modifier.weight(1f)
            )
            if (formula.symbols.isNotEmpty()) {
                SecondaryButton(
                    text = if (open) "Hide symbols" else "Each symbol",
                    onClick = { open = !open }
                )
            }
        }
        if (open) {
            formula.symbols.forEach { symbol ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
                    Text(
                        symbol.symbol,
                        style = MM.type.bodyStrong.copy(fontFamily = FontFamily.Monospace),
                        color = c.accent,
                        modifier = Modifier.width(72.dp)
                    )
                    Text(symbol.meaning, style = MM.type.body, color = c.ink, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------- table

/** A comparison table: column heads across the top, a row head down the side. */
@Composable
internal fun TableBlockView(table: StudyBlock.Table) {
    val c = MM.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MM.radius.card)
            .border(MMSize.hairline, c.line, MM.radius.card)
            .background(c.surface, MM.radius.card)
    ) {
        table.caption?.let {
            Text(it, style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.padding(MM.space.m))
        }
        Row(Modifier.fillMaxWidth().background(c.track).padding(vertical = MM.space.s, horizontal = MM.space.m)) {
            Spacer(Modifier.weight(1f))
            table.columns.forEach { column ->
                Text(column, style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1.2f))
            }
        }
        table.rows.forEach { row ->
            Box(Modifier.fillMaxWidth().height(MMSize.hairline).background(c.line))
            Row(Modifier.fillMaxWidth().padding(vertical = MM.space.s, horizontal = MM.space.m)) {
                Text(row.header, style = MM.type.bodyStrong, color = c.inkSecondary, modifier = Modifier.weight(1f))
                row.cells.forEach { cell ->
                    Text(cell, style = MM.type.body, color = c.ink, modifier = Modifier.weight(1.2f))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------- timeline

/** Dated events in a row, one shown at a time. Tapping a date shows what was decided then. */
@Composable
internal fun TimelineBlockView(timeline: StudyBlock.Timeline, onPlayFrom: (Long) -> Unit) {
    val c = MM.colors
    val events = timeline.events
    if (events.isEmpty()) return
    var selected by rememberSaveable(events.size, events.first().title) { mutableStateOf(0) }
    val current = events[selected.coerceIn(0, events.lastIndex)]
    val fraction = if (events.size <= 1) 1f else selected.toFloat() / (events.size - 1)
    BlockCard {
        Box(Modifier.fillMaxWidth().height(64.dp)) {
            Box(
                Modifier
                    .padding(start = 14.dp, end = 14.dp, top = 15.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(c.line, MM.radius.pill)
            )
            Box(
                Modifier
                    .padding(start = 14.dp, top = 15.dp)
                    .fillMaxWidth(fraction)
                    .height(3.dp)
                    .background(c.accent, MM.radius.pill)
            )
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween) {
                events.forEachIndexed { i, event ->
                    val isSelected = i == selected
                    Column(
                        Modifier
                            .width(56.dp)
                            .heightIn(min = MMSize.minTouch)
                            .clickable(role = Role.Button, onClick = { selected = i })
                            .semantics { contentDescription = "${event.date}: ${event.title}" },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .padding(top = if (isSelected) 0.dp else 5.dp)
                                .size(if (isSelected) 32.dp else 22.dp)
                                .clip(MM.radius.pill)
                                .background(if (i <= selected) c.accent else c.surface, MM.radius.pill)
                                .border(3.dp, c.accent, MM.radius.pill)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            event.date,
                            style = MM.type.caption.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold),
                            color = if (isSelected) c.ink else c.inkSecondary
                        )
                    }
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MM.radius.small)
                .background(c.surfaceSunk, MM.radius.small)
                .padding(MM.space.m),
            verticalArrangement = Arrangement.spacedBy(MM.space.xs)
        ) {
            Text(current.date, style = MM.type.caption, color = c.accent)
            Text(current.title, style = MM.type.bodyStrong, color = c.ink)
            Text(current.body, style = MM.type.secondary, color = c.inkSecondary)
            current.sourceMs?.let { ms ->
                Spacer(Modifier.height(MM.space.xs))
                LectureTimeButton(ms, onPlayFrom)
            }
        }
    }
}

// ---------------------------------------------------------------------------------- cards and views

/** Who wanted what: a title and cards in two columns. */
@Composable
internal fun CardsBlockView(cards: StudyBlock.Cards) {
    val c = MM.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Text(cards.title, style = MM.type.bodyStrong, color = c.ink)
        cards.items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                pair.forEach { item ->
                    MMCard(Modifier.weight(1f), contentPadding = MM.space.m) {
                        Text(item.name, style = MM.type.bodyStrong, color = c.ink)
                        Text(item.line, style = MM.type.secondary, color = c.inkSecondary)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Opposing views side by side: each with its source and the claim it makes. */
@Composable
internal fun ViewsBlockView(views: StudyBlock.Views) {
    val c = MM.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        views.items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                pair.forEach { item ->
                    MMCard(Modifier.weight(1f), contentPadding = MM.space.m) {
                        Text(item.source, style = MM.type.caption, color = c.inkMuted)
                        Text(
                            item.claim,
                            style = MM.type.heading.copy(fontFamily = LearningReadingFamily),
                            color = c.ink
                        )
                        Text(item.line, style = MM.type.secondary, color = c.inkSecondary)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------------------------- worked example and code

/** A worked example from the lecture: the problem, numbered steps, then the answer. */
@Composable
internal fun WorkedExampleBlockView(example: StudyBlock.WorkedExample) {
    val c = MM.colors
    BlockCard {
        Text("Worked example", style = MM.type.caption, color = c.accent)
        Text(example.problem, style = MM.type.body, color = c.ink)
        example.steps.forEachIndexed { i, step ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Text("${i + 1}", style = MM.type.caption.copy(fontFamily = FontFamily.Monospace), color = c.accent)
                Text(step, style = MM.type.body, color = c.ink, modifier = Modifier.weight(1f))
            }
        }
        Text(example.answer, style = MM.type.bodyStrong, color = c.ink)
    }
}

/** Code from the lecture, in a monospace box that scrolls sideways rather than wrapping. */
@Composable
internal fun CodeBlockView(code: StudyBlock.Code) {
    val c = MM.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
        code.language?.let { Text(it, style = MM.type.caption, color = c.inkMuted) }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(MM.radius.small)
                .background(c.surfaceSunk, MM.radius.small)
                .horizontalScroll(rememberScrollState())
                .padding(MM.space.m)
        ) {
            Text(
                code.code,
                style = MM.type.secondary.copy(fontFamily = FontFamily.Monospace),
                color = c.ink
            )
        }
    }
}
