package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.ai.work.FridaySweepRules
import com.craftflowtechnologies.meetingmind.ai.work.PendingSweep
import com.craftflowtechnologies.meetingmind.feature.work.changes.ChangeSetReviewSheet
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/**
 * The Friday wrap (design/work-agents/Insights.dc.html): the week's count, where time went, how far
 * each project moved, the overdue trend, the decisions that stuck, and the Friday sweep switches.
 * Free: the wrap itself. The sweep is Pro (AUTOMATION_RECIPES); Free sees it locked.
 */
@Composable
fun FridayWrapScreen(
    onNavigateBack: () -> Unit,
    onOpenWeeklyReview: () -> Unit,
    onOpenPaywall: () -> Unit,
    viewModel: FridayWrapViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val controller by viewModel.controller.collectAsState()
    val pendingSweep by PendingSweep.projectId.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }
    // A tapped Friday notification opens its project's review straight away.
    LaunchedEffect(pendingSweep) {
        pendingSweep?.let { id ->
            PendingSweep.projectId.value = null
            viewModel.openSweep(id)
        }
    }

    Scaffold(containerColor = MM.colors.surface) { padding ->
        val s = state
        LazyColumn(Modifier.fillMaxSize().padding(padding).navigationBarsPadding().testTag("friday_wrap"), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = MM.space.xxl)) {
            item {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = MM.space.s, end = MM.space.s, top = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MM.colors.ink) }
                    Text("Your week in Work", style = MM.type.title, color = MM.colors.ink)
                }
            }
            if (s == null) {
                item { Text("Reading your week…", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(MM.space.l)) }
                return@LazyColumn
            }

            item { Hero(s) }
            item { Card { TimeCard(s) } }
            item { Card { ProjectsCard(s) } }
            item { Card { OverdueCard(s) } }
            item { Card { DecisionsCard(s) } }
            item { Card { StreakCard(s) } }
            item { Card { SweepCard(s, locked = s.locked, onToggle = viewModel::setSweep, onReview = viewModel::openSweep, onUpgrade = onOpenPaywall) } }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    Button(onClick = onOpenWeeklyReview, modifier = Modifier.weight(1f).height(48.dp)) { Text("Plan next week") }
                }
            }
        }
    }

    controller?.let { review ->
        val set = review.set.collectAsState().value
        val applied = review.appliedCount.collectAsState().value
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        if (set != null) ChangeSetReviewSheet(
            title = set.title,
            set = set,
            appliedCount = applied,
            onApply = { ids -> scope.launch { review.apply(ids) } },
            onUndo = { scope.launch { review.undo() } },
            onDismiss = { viewModel.closeSweep() }
        ) else LaunchedEffect(Unit) { viewModel.closeSweep() }
    }
}

@Composable
private fun Hero(s: FridayWrapState) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = MM.space.m).clip(RoundedCornerShape(28.dp)).background(MM.colors.accent)
            .padding(MM.space.l),
        verticalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        Text("FRIDAY WRAP · ${s.weekStartLabel.uppercase()}", style = MM.type.caption, fontWeight = FontWeight.Bold, color = MM.colors.onAccent)
        Text("${s.done}", style = MM.type.title, fontWeight = FontWeight.Bold, color = MM.colors.onAccent)
        Text("things done this week", style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.onAccent)
        Text(s.doneCopy + (s.momentumCopy?.let { " · $it" } ?: ""), style = MM.type.secondary, color = MM.colors.onAccent)
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = MM.space.m, vertical = MM.space.xs)
            .clip(RoundedCornerShape(22.dp)).background(MM.colors.surfaceRaised)
            .border(1.dp, MM.colors.lineSoft, RoundedCornerShape(22.dp)).padding(MM.space.m),
        verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) { content() }
}

@Composable
private fun TimeCard(s: FridayWrapState) {
    val meetings = s.meetingMinutes
    val other = s.otherMinutes
    Text("Where your time went", style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
        Donut(meetings, other)
        Column(verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            Legend(MM.colors.accent, "Meetings · ${FridayWrapStateBuilder.hoursCopy(meetings)}")
            if (other != null) {
                Legend(MM.colors.gold, "Everything else · ${FridayWrapStateBuilder.hoursCopy(other)}")
            } else {
                Text("Focus time isn't tracked yet.", style = MM.type.caption, color = MM.colors.inkMuted)
            }
        }
    }
}

@Composable
private fun Donut(meetings: Int, other: Int?) {
    val track = MM.colors.track
    val accent = MM.colors.accent
    val gold = MM.colors.gold
    val total = (meetings + (other ?: 0)).coerceAtLeast(1).toFloat()
    Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(104.dp)) {
            val stroke = Stroke(width = 14.dp.toPx())
            drawArc(color = track, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
            val meetingSweep = 360f * meetings / total
            if (meetingSweep > 0f) drawArc(color = accent, startAngle = -90f, sweepAngle = meetingSweep, useCenter = false, style = stroke)
            val otherSweep = 360f * (other ?: 0) / total
            if (otherSweep > 0f) drawArc(color = gold, startAngle = -90f + meetingSweep, sweepAngle = otherSweep, useCenter = false, style = stroke)
        }
        Text(FridayWrapStateBuilder.hoursCopy(meetings), style = MM.type.body, fontWeight = FontWeight.Bold, color = MM.colors.ink)
    }
}

@Composable
private fun Legend(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(MM.space.xs))
        Text(label, style = MM.type.secondary, color = MM.colors.ink)
    }
}

@Composable
private fun ProjectsCard(s: FridayWrapState) {
    Text("How far each project moved", style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
    if (s.projects.isEmpty()) Text("No project has tasks yet.", style = MM.type.secondary, color = MM.colors.inkMuted)
    s.projects.forEach { p ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(p.name, style = MM.type.secondary, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
                Text(if (p.gain >= 0) "+${p.gain}%" else "${p.gain}%", style = MM.type.secondary, fontWeight = FontWeight.Bold,
                    color = if (p.gain >= 0) MM.colors.success else MM.colors.danger)
            }
            val track = MM.colors.track
            val accent = MM.colors.accent
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(color = track, cornerRadius = r)
                val before = size.width * p.before.coerceIn(0, 100) / 100f
                val after = size.width * p.after.coerceIn(0, 100) / 100f
                if (before > 0f) drawRoundRect(color = accent.copy(alpha = 0.3f), size = Size(before, size.height), cornerRadius = r)
                if (after > before) drawRoundRect(color = accent, topLeft = Offset(before, 0f), size = Size(after - before, size.height), cornerRadius = r)
            }
        }
    }
    Text("Light is where it started the week; bright is this week's progress.", style = MM.type.caption, color = MM.colors.inkMuted)
}

@Composable
private fun OverdueCard(s: FridayWrapState) {
    val trend = s.overdueTrend
    val start = s.overdueStart
    val end = s.overdueEnd
    val (copy, tone) = when {
        start == 0 && end == 0 -> "No overdue tasks" to MM.colors.inkSecondary
        end < start -> "Down from $start to $end" to MM.colors.success
        end > start -> "Up from $start to $end" to MM.colors.danger
        else -> "Level at $end" to MM.colors.inkSecondary
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Overdue tasks", style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
        Text(copy, style = MM.type.secondary, fontWeight = FontWeight.Bold, color = tone)
    }
    if (trend.size >= 2) {
        val line = MM.colors.accent
        val base = MM.colors.lineSoft
        Canvas(Modifier.fillMaxWidth().height(100.dp)) {
            val max = (trend.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
            val step = size.width / (trend.size - 1)
            drawLine(color = base, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            val path = Path()
            trend.forEachIndexed { i, v ->
                val x = i * step
                val y = size.height - (v / max) * (size.height - 8.dp.toPx())
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Mon", style = MM.type.caption, color = MM.colors.inkMuted)
            Text("Fri", style = MM.type.caption, color = MM.colors.inkMuted)
        }
    }
}

@Composable
private fun DecisionsCard(s: FridayWrapState) {
    Text("${s.decisions.size} ${if (s.decisions.size == 1) "decision" else "decisions"} made", style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
    if (s.decisions.isEmpty()) Text("No decisions recorded this week yet.", style = MM.type.secondary, color = MM.colors.inkMuted)
    s.decisions.take(6).forEach { Text(it, style = MM.type.body, color = MM.colors.ink) }
}

@Composable
private fun StreakCard(s: FridayWrapState) {
    Text("Streak", style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
    Text(
        if (s.streak == 0) "No streak yet. A finished task or a decision starts one."
        else "${s.streak} ${if (s.streak == 1) "day" else "days"} in a row with something done or decided.",
        style = MM.type.secondary, color = MM.colors.inkSecondary
    )
}

@Composable
private fun SweepCard(s: FridayWrapState, locked: Boolean, onToggle: (String, Boolean) -> Unit, onReview: (String) -> Unit, onUpgrade: () -> Unit) {
    Text("Friday sweep", style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
    if (locked) {
        Text(
            "On Friday at 3 pm, Zuri prepares updates for each project you choose: overdue tasks to move, settled tasks to close, and old questions. It never applies anything. Part of Pro.",
            style = MM.type.secondary, color = MM.colors.inkSecondary
        )
        TextButton(onClick = onUpgrade) { Text("See plans", color = MM.colors.accent) }
        return
    }
    Text(
        "On Friday at 3 pm, Zuri prepares updates for the projects you choose. Off until you turn it on. Nothing changes until you review it.",
        style = MM.type.secondary, color = MM.colors.inkSecondary
    )
    if (s.sweeps.isEmpty()) Text("Add a project to turn the sweep on.", style = MM.type.secondary, color = MM.colors.inkMuted)
    s.sweeps.forEach { row ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.name, style = MM.type.body, color = MM.colors.ink)
                if (row.pending > 0) {
                    TextButton(onClick = { onReview(row.projectId) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text("Zuri prepared ${row.pending} ${if (row.pending == 1) "update" else "updates"} · Review", color = MM.colors.accent)
                    }
                }
            }
            Switch(checked = row.enabled, onCheckedChange = { onToggle(row.projectId, it) })
        }
    }
    // The rules the sweep uses, in the person's own words (kept here so the copy and the code agree).
    Text(
        "Overdue after today moves to the next working day. Settled tasks close. Questions open more than ${FridaySweepRules.STALE_QUESTION_DAYS} days are dropped.",
        style = MM.type.caption, color = MM.colors.inkMuted
    )
}
