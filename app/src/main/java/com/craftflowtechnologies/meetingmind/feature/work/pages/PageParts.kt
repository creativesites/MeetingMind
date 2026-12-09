package com.craftflowtechnologies.meetingmind.feature.work.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.pages.Binding
import com.craftflowtechnologies.meetingmind.core.work.pages.ChartKind
import com.craftflowtechnologies.meetingmind.core.work.pages.BoundData
import com.craftflowtechnologies.meetingmind.core.work.pages.ComponentType
import com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealth
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * One part of a page, drawn natively. [data] is what its binding returned (null for prose parts).
 * Figures are only ever shown as the app computed them; nothing here calculates a number.
 */
@Composable
internal fun PagePartView(component: PageComponent, data: BoundData?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs)) {
        when (component.type) {
            ComponentType.STATUS_HEADER -> HeaderPart(component, data as? BoundData.Health)
            ComponentType.METRIC_TILES -> TilesPart(component, data as? BoundData.Tiles)
            ComponentType.WHERE_IT_STANDS, ComponentType.CALLOUT, ComponentType.QUOTE -> ProsePart(component)
            ComponentType.CHART -> ChartPart(component, data)
            ComponentType.TASK_LIST, ComponentType.DECISION_LOG, ComponentType.RISKS,
            ComponentType.TIMELINE, ComponentType.PEOPLE, ComponentType.TABLE -> RowsPart(component, data)
        }
    }
}

@Composable
private fun PartTitle(text: String) {
    if (text.isNotBlank()) {
        Text(text, style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.padding(bottom = MM.space.xs))
    }
}

@Composable
private fun HeaderPart(component: PageComponent, health: BoundData.Health?) {
    Column(
        Modifier.fillMaxWidth()
            .background(MM.colors.surfaceRaised, RoundedCornerShape(16.dp))
            .padding(MM.space.m)
    ) {
        if (health == null) {
            Text("Nothing to show yet.", style = MM.type.secondary, color = MM.colors.inkMuted)
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            HealthTag(health.label)
            Spacer(Modifier.width(MM.space.s))
            Text("${health.percent}% done", style = MM.type.secondary, color = MM.colors.inkSecondary)
        }
        Text(health.reason, style = MM.type.body, color = MM.colors.ink, modifier = Modifier.padding(top = MM.space.xs))
        Text(
            "${health.done} of ${health.scope} tasks" + (health.nextDeadline?.let { " · next: $it" } ?: ""),
            style = MM.type.secondary,
            color = MM.colors.inkSecondary,
            modifier = Modifier.padding(top = MM.space.xs)
        )
    }
}

@Composable
private fun HealthTag(label: String) {
    val color = when (label) {
        ProjectHealth.AT_RISK.label -> MM.colors.danger
        ProjectHealth.DRIFTING.label -> MM.colors.warning
        ProjectHealth.ALMOST_THERE.label, ProjectHealth.ON_TRACK.label -> MM.colors.success
        else -> MM.colors.accent
    }
    Text(
        label,
        style = MM.type.caption,
        color = color,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = MM.space.s, vertical = MM.space.xs)
    )
}

@Composable
private fun TilesPart(component: PageComponent, tiles: BoundData.Tiles?) {
    PartTitle(component.title)
    val items = tiles?.tiles.orEmpty()
    if (items.isEmpty()) {
        Text("Nothing to count yet.", style = MM.type.secondary, color = MM.colors.inkMuted)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        items.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                pair.forEach { t ->
                    Column(
                        Modifier.weight(1f)
                            .background(MM.colors.surfaceRaised, RoundedCornerShape(14.dp))
                            .padding(MM.space.m)
                    ) {
                        Text(t.value.toString(), style = MM.type.heading, color = MM.colors.ink)
                        Text(t.label, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProsePart(component: PageComponent) {
    PartTitle(component.title)
    Text(component.text, style = MM.type.body, color = MM.colors.ink)
    if (component.citations.isNotEmpty()) {
        Text(
            "From ${component.citations.size} ${if (component.citations.size == 1) "source" else "sources"} in your project",
            style = MM.type.caption,
            color = MM.colors.inkMuted,
            modifier = Modifier.padding(top = MM.space.xs)
        )
    }
}

@Composable
private fun ChartPart(component: PageComponent, data: BoundData?) {
    PartTitle(component.title)
    val series = data as? BoundData.Series
    if (series == null || series.values.isEmpty()) {
        Text("Nothing to chart yet.", style = MM.type.secondary, color = MM.colors.inkMuted)
        return
    }
    PageChart(kind = component.chart ?: ChartKind.BAR, labels = series.labels, values = series.values)
}

@Composable
private fun RowsPart(component: PageComponent, data: BoundData?) {
    PartTitle(component.title)
    val rows = data?.asRows()
    if (rows == null || rows.rows.isEmpty()) {
        Text(emptyCopy(component.binding), style = MM.type.secondary, color = MM.colors.inkMuted)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
        rows.rows.take(MAX_ROWS_SHOWN).forEach { row ->
            Column(Modifier.fillMaxWidth().padding(vertical = MM.space.xs)) {
                Text(row.firstOrNull().orEmpty(), style = MM.type.body, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val rest = row.drop(1).filter { it.isNotBlank() }
                if (rest.isNotEmpty()) {
                    Text(
                        rest.joinToString(" · "),
                        style = MM.type.secondary,
                        color = MM.colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (rows.rows.size > MAX_ROWS_SHOWN) {
            Text("+ ${rows.rows.size - MAX_ROWS_SHOWN} more in the project", style = MM.type.caption, color = MM.colors.inkMuted)
        }
    }
}

private fun emptyCopy(binding: Binding?): String = when (binding) {
    Binding.OPEN_RISKS -> "No open risks or questions."
    Binding.DECISIONS -> "No decisions yet."
    Binding.TIMELINE -> "No milestones yet."
    Binding.PEOPLE_LOAD -> "Nobody carries open work yet."
    else -> "Nothing here yet."
}

/** How many rows a list part shows on screen; the export shows them all. */
internal const val MAX_ROWS_SHOWN = 12
