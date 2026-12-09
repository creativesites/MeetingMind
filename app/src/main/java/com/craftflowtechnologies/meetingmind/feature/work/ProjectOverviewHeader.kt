package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealth
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealthRules
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectStats
import com.craftflowtechnologies.meetingmind.core.work.stats.Skyline
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkStatsRepository
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/*
 * The project Overview header (design/work-agents/Project.dc.html): health badge and its one-line
 * reason, the project's tower, done against scope, who carries what, the open counts, and Tidy up.
 * Every figure comes from [WorkStatsRepository] and [com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealthRules];
 * nothing is recomputed here.
 */

/** Adds the header above the Overview tab. Only for projects. */
internal fun LazyListScope.projectOverviewHeaderItems(projectId: String, page: PageData, viewModel: WorkViewModel, fullAccess: Boolean, onOpenPaywall: () -> Unit) {
    item(key = "ov-health") { ProjectHealthBlock(projectId, page, viewModel, fullAccess, onOpenPaywall) }
}

@Composable
private fun ProjectHealthBlock(
    projectId: String,
    page: PageData,
    viewModel: WorkViewModel,
    fullAccess: Boolean,
    onOpenPaywall: () -> Unit
) {
    val context = LocalContext.current
    val stats by produceState<ProjectStats?>(null, projectId, page.items, page.tasks) {
        value = WorkStatsRepository(MeetMindDatabase.getInstance(context)).projectStats(projectId)
    }
    val tidyCount by produceState<Int?>(null, projectId, page.items, page.tasks) {
        value = viewModel.tidier.plan(projectId, fullAccess = false)?.count
    }
    var tidyOpen by remember { mutableStateOf(false) }

    val s = stats ?: return
    val verdict = ProjectHealthRules.assess(s)
    val tower = Skyline.towers(listOf(s)).firstOrNull()

    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.m).testTag("project_health")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HealthBadge(verdict.health)
            Spacer(Modifier.width(MM.space.s))
            Text(verdict.reason, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }

        Row(Modifier.fillMaxWidth().padding(top = MM.space.m), verticalAlignment = Alignment.Bottom) {
            tower?.let { ProjectTower(litFraction = it.litFraction) }
            Spacer(Modifier.width(MM.space.m))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Done against scope", style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.weight(1f))
                    Text("${s.weekly.size} weeks", style = MM.type.secondary, color = MM.colors.inkMuted)
                }
                DoneAgainstScope(s, modifier = Modifier.fillMaxWidth().height(96.dp).padding(top = MM.space.xs))
                val grew = (s.scope - (s.weekly.firstOrNull()?.scope ?: s.scope)).coerceAtLeast(0)
                Text(
                    "Done · ${s.done}    Scope · ${s.scope}" + if (grew > 0) " (grew by $grew)" else "",
                    style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
                )
            }
        }

        if (s.owners.isNotEmpty()) {
            WorkSectionTitle("Who's carrying what", top = MM.space.l)
            s.owners.take(5).forEach { o ->
                Row(Modifier.fillMaxWidth().padding(vertical = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(o.name, style = MM.type.body, color = MM.colors.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${o.open} open" + if (o.late > 0) " · ${o.late} late" else "",
                        style = MM.type.secondary,
                        color = if (o.late > 0) MM.colors.danger else MM.colors.inkSecondary
                    )
                }
            }
        }

        val decisions = page.items.count { it.itemKind == ItemKind.DECISION && it.itemStatus == ItemStatus.ACTIVE }
        val risks = s.risksBySeverity.values.sum()
        val questions = s.openQuestions.size
        Row(Modifier.fillMaxWidth().padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            CountTile("Decisions", decisions, Modifier.weight(1f))
            CountTile("Risks", risks, Modifier.weight(1f))
            CountTile("Questions", questions, Modifier.weight(1f))
        }

        Button(
            onClick = { tidyOpen = true },
            modifier = Modifier.fillMaxWidth().padding(top = MM.space.m).testTag("project_tidy_up"),
            colors = ButtonDefaults.buttonColors(containerColor = MM.colors.ink, contentColor = MM.colors.onInk)
        ) {
            Text(
                if (tidyCount == null || tidyCount == 0) "Tidy up" else "Tidy up · $tidyCount",
                style = MM.type.bodyStrong
            )
        }
    }

    if (tidyOpen) {
        TidySheet(
            projectId = projectId,
            projectName = s.name,
            fullAccess = fullAccess,
            viewModel = viewModel,
            onOpenPaywall = { tidyOpen = false; onOpenPaywall() },
            onDismiss = { tidyOpen = false }
        )
    }
}

@Composable
private fun HealthBadge(health: ProjectHealth) {
    val (bg, fg) = when (health) {
        ProjectHealth.ON_TRACK, ProjectHealth.ALMOST_THERE -> MM.colors.success.copy(alpha = 0.14f) to MM.colors.success
        ProjectHealth.STARTING -> MM.colors.surfaceSunk to MM.colors.inkSecondary
        ProjectHealth.DRIFTING -> MM.colors.warning.copy(alpha = 0.14f) to MM.colors.warning
        ProjectHealth.AT_RISK -> MM.colors.dangerWash to MM.colors.danger
    }
    Box(
        Modifier.background(bg, MM.radius.small).padding(horizontal = MM.space.s, vertical = MM.space.xs).testTag("project_health_badge"),
        contentAlignment = Alignment.Center
    ) {
        Text(health.label, style = MM.type.secondary, color = fg)
    }
}

@Composable
private fun CountTile(label: String, count: Int, modifier: Modifier) {
    Column(modifier.background(MM.colors.surfaceSunk, MM.radius.small).padding(MM.space.s)) {
        Text("$count", style = MM.type.heading, color = MM.colors.ink)
        Text(label, style = MM.type.secondary, color = MM.colors.inkSecondary)
    }
}

/** The project as a tower: floors lit by the share of tasks done. Drawn from the same fraction the skyline uses. */
@Composable
private fun ProjectTower(litFraction: Float) {
    val lit = MM.colors.accent
    val dim = MM.colors.track
    Canvas(Modifier.width(44.dp).height(88.dp)) {
        val floors = 6
        val gap = 3.dp.toPx()
        val floorH = (size.height - gap * (floors - 1)) / floors
        val litFloors = (litFraction * floors).toInt().coerceIn(0, floors)
        for (i in 0 until floors) {
            val top = size.height - (i + 1) * floorH - i * gap
            drawRect(
                color = if (i < litFloors) lit else dim,
                topLeft = Offset(0f, top),
                size = Size(size.width, floorH)
            )
        }
    }
}

/** Two weekly lines: scope (dashed, behind) and done (solid). Points come from [ProjectStats.weekly]. */
@Composable
private fun DoneAgainstScope(s: ProjectStats, modifier: Modifier) {
    val done = MM.colors.accent
    val scopeColor = MM.colors.accent.copy(alpha = 0.35f)
    val grid = MM.colors.lineSoft
    val weeks = s.weekly
    Canvas(modifier) {
        val max = (weeks.maxOfOrNull { maxOf(it.scope, it.done) } ?: 0).coerceAtLeast(1).toFloat()
        val w = size.width
        val h = size.height
        for (g in 0..2) {
            val y = h * g / 2f
            drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }
        if (weeks.size < 2) return@Canvas
        fun x(i: Int) = w * i / (weeks.size - 1).toFloat()
        fun y(v: Int) = h - (h * v / max)
        val scopePath = weeks.mapIndexed { i, p -> Offset(x(i), y(p.scope)) }
        val donePath = weeks.mapIndexed { i, p -> Offset(x(i), y(p.done)) }
        for (i in 0 until scopePath.size - 1) {
            drawLine(scopeColor, scopePath[i], scopePath[i + 1], strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        }
        for (i in 0 until donePath.size - 1) {
            drawLine(done, donePath[i], donePath[i + 1], strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
        }
        drawCircle(done, radius = 5.dp.toPx(), center = donePath.last())
    }
}
