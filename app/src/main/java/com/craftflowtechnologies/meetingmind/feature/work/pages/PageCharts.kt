package com.craftflowtechnologies.meetingmind.feature.work.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.pages.ChartKind
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlin.math.max

/*
 * Native charts for a page part (bar, line, donut). Values are the bound figures as given; the chart
 * only draws them. Every chart shows its labels and values as text too, so nothing depends on colour.
 */

@Composable
internal fun PageChart(kind: ChartKind, labels: List<String>, values: List<Int>, modifier: Modifier = Modifier) {
    val palette = listOf(MM.colors.accent, MM.colors.success, MM.colors.warning, MM.colors.danger, MM.colors.inkMuted, MM.colors.ink)
    val track = MM.colors.lineSoft
    val inkMuted = MM.colors.inkMuted
    Column(modifier.fillMaxWidth()) {
        when (kind) {
            ChartKind.DONUT -> Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Canvas(Modifier.height(132.dp).width(132.dp)) {
                    val total = values.sum().coerceAtLeast(1).toFloat()
                    val stroke = 26.dp.toPx()
                    var start = -90f
                    values.forEachIndexed { i, v ->
                        val sweep = v / total * 360f
                        if (sweep > 0f) {
                            drawArc(
                                color = palette[i % palette.size],
                                startAngle = start,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(stroke / 2, stroke / 2),
                                size = Size(size.width - stroke, size.height - stroke),
                                style = Stroke(width = stroke)
                            )
                        }
                        start += sweep
                    }
                    if (values.sum() == 0) {
                        drawArc(track, 0f, 360f, false, Offset(stroke / 2, stroke / 2), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                    }
                }
                Spacer(Modifier.width(MM.space.m))
                Legend(labels, values, palette, Modifier.weight(1f))
            }
            ChartKind.BAR -> {
                Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                    val top = max(values.maxOrNull() ?: 0, 1).toFloat()
                    val n = values.size.coerceAtLeast(1)
                    val slot = size.width / n
                    val barW = slot * 0.56f
                    values.forEachIndexed { i, v ->
                        val h = (v / top) * size.height
                        drawRect(
                            color = palette[0],
                            topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h),
                            size = Size(barW, h)
                        )
                    }
                }
                AxisLabels(labels, values, inkMuted)
            }
            ChartKind.LINE -> {
                Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                    val top = max(values.maxOrNull() ?: 0, 1).toFloat()
                    val n = values.size
                    if (n == 0) return@Canvas
                    val step = if (n > 1) size.width / (n - 1) else 0f
                    val path = Path()
                    values.forEachIndexed { i, v ->
                        val p = Offset(i * step, size.height - (v / top) * size.height)
                        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                    drawPath(path, color = palette[0], style = Stroke(width = 3.dp.toPx()))
                    values.forEachIndexed { i, v ->
                        drawCircle(palette[0], radius = 4.dp.toPx(), center = Offset(i * step, size.height - (v / top) * size.height))
                    }
                }
                AxisLabels(labels, values, inkMuted)
            }
        }
    }
}

@Composable
private fun Legend(labels: List<String>, values: List<Int>, palette: List<Color>, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
        labels.zip(values).forEachIndexed { i, (label, value) ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Canvas(Modifier.width(10.dp).height(10.dp)) { drawCircle(palette[i % palette.size]) }
                Spacer(Modifier.width(MM.space.xs))
                Text(label, style = MM.type.secondary, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(value.toString(), style = MM.type.secondary, color = MM.colors.inkSecondary)
            }
        }
    }
}

@Composable
private fun AxisLabels(labels: List<String>, values: List<Int>, color: Color) {
    Row(Modifier.fillMaxWidth().padding(top = MM.space.xs)) {
        labels.zip(values).forEach { (label, value) ->
            Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Text(value.toString(), style = MM.type.caption, color = MM.colors.ink)
                Text(label, style = MM.type.caption, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
