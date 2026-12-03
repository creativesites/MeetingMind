package com.craftflowtechnologies.meetingmind.feature.work

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.timeline.WorkWeek
import com.craftflowtechnologies.meetingmind.core.work.BriefTarget
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.PlanChoice
import com.craftflowtechnologies.meetingmind.core.work.PlanDecision
import com.craftflowtechnologies.meetingmind.core.work.WeeklyReviewData
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


/**
 * The weekly review (docs/PLAN_PROFESSIONAL.md D5.6): the week's facts, the five questions, and
 * next week's plan in one pass — every open item is carried, moved to a day, or dropped. Nothing
 * changes until "Create next week's plan".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyReviewScreen(
    viewModel: WorkViewModel,
    onNavigateBack: () -> Unit,
    onOpenContext: (ContextType, String) -> Unit,
    onOpenBrief: (BriefTarget) -> Unit
) {
    val context = LocalContext.current
    val review by viewModel.review.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadReview() }
    // What to do with each open item. Everything starts as "carry", so doing nothing loses nothing.
    val choices = remember { mutableStateMapOf<String, PlanDecision>() }

    Scaffold(containerColor = MM.colors.surface) { padding ->
        val r = review
        LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("weekly_review"), contentPadding = PaddingValues(bottom = MM.space.xxl)) {
            item {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = MM.space.s, end = MM.space.s, top = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MM.colors.ink) }
                    Column(Modifier.weight(1f)) {
                        Text("Weekly review", style = MM.type.title, color = MM.colors.ink)
                        if (r != null) Text("${day(r.from)} – ${day(r.to)}", style = MM.type.secondary, color = MM.colors.inkMuted)
                    }
                    com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = null)
                }
            }
            if (r == null) { item { EmptyLine("Reading your week…") }; return@LazyColumn }

            item { Facts(r) }

            item { WorkSectionTitle("What changed") }
            if (r.changed.isEmpty()) item { EmptyLine("Nothing moved this week.") }
            r.changed.forEach { g ->
                item(key = "cg-${g.title}") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs)) {
                        Text(g.title, style = MM.type.secondary, fontWeight = FontWeight.SemiBold, color = MM.colors.inkSecondary,
                            modifier = if (g.entityType != null && g.entityId != null) Modifier.clickable { onOpenContext(g.entityType, g.entityId) } else Modifier)
                        g.lines.take(4).forEach { Text("• ${it.text}", style = MM.type.body, color = MM.colors.ink, modifier = Modifier.padding(top = MM.space.xs)) }
                    }
                }
            }

            item { WorkSectionTitle("What I finished", "${r.finished.size}") }
            if (r.finished.isEmpty()) item { EmptyLine("Nothing ticked off yet this week.") }
            items(r.finished.take(6), key = { "fin-" + it.id }) { Line(it, null) }

            item { WorkSectionTitle("What slipped", "${r.slipped.size}") }
            if (r.slipped.isEmpty()) item { EmptyLine("Nothing is overdue. ") }
            items(r.slipped, key = { "slp-" + it.id }) { Line(it, "Was due ${it.dueAt?.let(::day) ?: ""}") }

            item { WorkSectionTitle("Waiting on me", "${r.waitingOnMe.size}") }
            if (r.waitingOnMe.isEmpty()) item { EmptyLine("Nothing else on you.") }
            items(r.waitingOnMe.take(8), key = { "me-" + it.id }) { Line(it, it.dueAt?.let { d -> "Due ${day(d)}" }) }

            item { WorkSectionTitle("Waiting on them", "${r.waitingOnThem.size}") }
            if (r.waitingOnThem.isEmpty()) item { EmptyLine("Nobody owes you anything open.") }
            items(r.waitingOnThem.take(8), key = { "th-" + it.id }) { Line(it, it.dueAt?.let { d -> "Due ${day(d)}" }) }

            item { WorkSectionTitle("Needs attention") }
            if (r.projects.isEmpty()) item { EmptyLine("No project is asking for you.") }
            items(r.projects, key = { "pj-" + it.projectId }) { p ->
                val why = listOfNotNull(p.overdue.takeIf { it > 0 }?.let { "$it overdue" }, p.proposedDecisions.takeIf { it > 0 }?.let { "$it to decide" }, p.openRisks.takeIf { it > 0 }?.let { "$it open ${if (it == 1) "risk" else "risks"}" })
                Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = 3.dp).clip(MM.radius.card).background(MM.colors.surfaceRaised).border(MMSize.hairline, MM.colors.lineSoft, MM.radius.card)
                    .clickable { onOpenContext(ContextType.PROJECT, p.projectId) }.padding(MM.space.m)) {
                    Text(p.name, style = MM.type.body, fontWeight = FontWeight.SemiBold, color = MM.colors.ink)
                    Text(why.joinToString(" · "), style = MM.type.caption, color = MM.colors.inkSecondary)
                }
            }

            // Next week's plan, in one pass.
            item { WorkSectionTitle("Next week's plan") }
            val plan = r.planItems
            if (plan.isEmpty()) item { EmptyLine("Nothing open to plan. Enjoy the clear week.") }
            else {
                item { Text("Carry keeps it (a date that has passed moves to Monday). Choose a day to move it, or drop it.", style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.xs)) }
                items(plan, key = { "plan-" + it.id }) { item ->
                    val d = choices[item.id] ?: PlanDecision(item.id, PlanChoice.CARRY)
                    PlanRow(item, d, viewModel.nextMonday) { choices[item.id] = it }
                }
                item {
                    val changing = choices.values.count { it.choice != PlanChoice.CARRY }
                    Box(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.m)
                        .clip(MM.radius.pill).background(MM.colors.accent).clickable {
                            viewModel.applyPlan(plan.map { choices[it.id] ?: PlanDecision(it.id, PlanChoice.CARRY) }) { n ->
                                choices.clear()
                                Toast.makeText(context, if (n == 0) "Next week's plan is set" else "Next week's plan is set · $n updated", Toast.LENGTH_SHORT).show()
                            }
                        }.padding(vertical = MM.space.m).testTag("weekly_create_plan"), contentAlignment = Alignment.Center) {
                        Text("Create next week's plan" + if (changing > 0) " · $changing changes" else "", color = MM.colors.onAccent, fontWeight = FontWeight.SemiBold, style = MM.type.body)
                    }
                }
            }

            item {
                Row(Modifier.padding(horizontal = MM.space.l).padding(top = MM.space.l)) { Pill("Create brief") { onOpenBrief(BriefTarget.weekly) } }
                Text("A short status, with every line traced to what was said, ready to send.", style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.s))
            }
        }
    }
}

@Composable
private fun Facts(r: WeeklyReviewData) {
    val w: WorkWeek = r.week.work ?: WorkWeek(0, 0, 0, 0, 0, 0)
    Row(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Fact("${w.meetings}", "Meetings", Modifier.weight(1f))
        Fact("${w.decisions}", "Decisions", Modifier.weight(1f))
        Fact("${w.commitmentsMade}", "Promised", Modifier.weight(1f))
        Fact("${w.commitmentsDone}", "Done", Modifier.weight(1f))
        Fact("${w.openQuestions}", "Open questions", Modifier.weight(1f))
    }
}

@Composable
private fun Fact(number: String, label: String, modifier: Modifier) {
    Column(modifier.clip(MM.radius.card).background(MM.colors.surfaceRaised).border(MMSize.hairline, MM.colors.lineSoft, MM.radius.card).padding(vertical = MM.space.s), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(number, style = MM.type.title, fontWeight = FontWeight.Bold, color = MM.colors.ink)
        Text(label, style = MM.type.caption, color = MM.colors.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Line(item: ItemEntity, detail: String?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs)) {
        Text(item.text, style = MM.type.body, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (!detail.isNullOrBlank()) Text(detail, style = MM.type.caption, color = MM.colors.inkMuted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanRow(item: ItemEntity, d: PlanDecision, monday: Long, onChange: (PlanDecision) -> Unit) {
    var picking by remember(item.id) { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs).clip(MM.radius.card).background(MM.colors.surfaceRaised).border(MMSize.hairline, MM.colors.lineSoft, MM.radius.card).padding(MM.space.m).testTag("plan_${item.id}")) {
        Text(item.text, style = MM.type.body, color = if (d.choice == PlanChoice.DROP) MM.colors.inkMuted else MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        FlowRow(Modifier.padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Choice("Carry", d.choice == PlanChoice.CARRY) { picking = false; onChange(PlanDecision(item.id, PlanChoice.CARRY)) }
            Choice(if (d.choice == PlanChoice.RESCHEDULE && d.dueAt != null) "Move · ${day(d.dueAt)}" else "Move to…", d.choice == PlanChoice.RESCHEDULE) { picking = !picking }
            Choice("Drop", d.choice == PlanChoice.DROP) { picking = false; onChange(PlanDecision(item.id, PlanChoice.DROP)) }
        }
        if (picking) FlowRow(Modifier.padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            (0..4).forEach { i ->
                val at = monday + i * 86_400_000L
                Choice(SimpleDateFormat("EEE d", Locale.getDefault()).format(Date(at)), d.dueAt == at) { picking = false; onChange(PlanDecision(item.id, PlanChoice.RESCHEDULE, at, null)) }
            }
        }
    }
}

@Composable
private fun Choice(label: String, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = MMSize.minTouch).clip(MM.radius.pill).background(if (on) MM.colors.accentWash else MM.colors.surface).border(MMSize.hairline, if (on) MM.colors.accent else MM.colors.lineSoft, MM.radius.pill).clickable(role = Role.Button, onClick = onClick).padding(horizontal = MM.space.m, vertical = MM.space.s), contentAlignment = Alignment.Center) {
        Text(label, style = MM.type.secondary, fontWeight = FontWeight.Medium, color = if (on) MM.colors.accent else MM.colors.ink)
    }
}

private fun day(ms: Long) = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ms))
