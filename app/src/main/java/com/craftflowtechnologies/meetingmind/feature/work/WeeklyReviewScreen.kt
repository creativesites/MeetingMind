package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import com.craftflowtechnologies.meetingmind.core.billing.PaywallGate
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.feature.paywall.WeeklyReviewProLine
import com.craftflowtechnologies.meetingmind.feature.paywall.weeklyProLineWanted
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.timeline.WorkWeek
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.core.work.BriefTarget
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.DueDates
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.WeekTotals
import com.craftflowtechnologies.meetingmind.core.work.PlanChoice
import com.craftflowtechnologies.meetingmind.core.work.PlanDecision
import com.craftflowtechnologies.meetingmind.core.work.isOverdue
import com.craftflowtechnologies.meetingmind.core.work.itemDirection
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveDot
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePulseStrip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSegmented
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveStat
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTitle
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTopBar
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveZuri
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveZuriLine
import com.craftflowtechnologies.meetingmind.feature.work.alive.WeekSkyline
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.weekSkyBrush
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val DAY_MS = 86_400_000L

/**
 * The weekly review (docs/PLAN_PROFESSIONAL.md D5.6), built as the dusk skyline: the week's towers, its figures, and
 * every open item decided once (carry, move, or drop) before "Create next week's plan". Nothing changes until that tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReviewScreen(
    viewModel: WorkViewModel,
    onNavigateBack: () -> Unit,
    onOpenContext: (ContextType, String) -> Unit,
    onOpenBrief: (BriefTarget) -> Unit,
    onOpenPro: () -> Unit = {},
    onOpenFriday: () -> Unit = {},
    onOpenProject: (String) -> Unit = { onOpenContext(ContextType.PROJECT, it) }
) {
    val review by viewModel.review.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadReview() }

    // The first weekly review may carry one quiet line about Pro: once, and only if the paywall gate allows it.
    val proContext = LocalContext.current
    val scope = rememberCoroutineScope()
    val proWeek = review?.from
    var proLine by remember(proWeek) { mutableStateOf(false) }
    LaunchedEffect(proWeek) {
        val meetings = review?.week?.work?.meetings ?: 0
        if (proWeek == null || !weeklyProLineWanted(meetings)) return@LaunchedEffect
        if (PaywallGate.mayShow(proContext, PaywallTrigger.WEEKLY_REVIEW)) {
            PaywallGate.markShown(proContext, PaywallTrigger.WEEKLY_REVIEW)
            proLine = true
        }
    }

    // One decision per open item. Nothing is pre-chosen, so the plan waits until every item has one.
    val decisions = remember { mutableStateMapOf<String, PlanDecision>() }
    var movingFor by remember { mutableStateOf<ItemEntity?>(null) }
    var dateFor by remember { mutableStateOf<ItemEntity?>(null) }
    var doneSummary by remember { mutableStateOf<String?>(null) }

    fun decide(itemId: String, choice: PlanChoice, dueAt: Long? = null) {
        decisions[itemId] = PlanDecision(itemId, choice, dueAt, null)
    }

    var tidying by remember { mutableStateOf<String?>(null) }
    if (com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable()) {
        tidying?.let { id ->
            val app = androidx.compose.ui.platform.LocalContext.current.applicationContext
            TidySheet(
                projectId = id, projectName = review?.projects?.firstOrNull { it.projectId == id }?.name.orEmpty(),
                fullAccess = remember { com.craftflowtechnologies.meetingmind.ai.synthesis.DeepSynthesisWorkspace.hasPaidAccess(app) }, viewModel = viewModel,
                onOpenPaywall = { tidying = null; onOpenPro() }, onDismiss = { tidying = null; viewModel.loadReview() }
            )
        }
        val settings by viewModel.settings.collectAsState()
        val day = java.time.DayOfWeek.of(((settings.weeklyReviewDay + 5) % 7) + 1).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
        val time = "%02d:%02d".format(settings.weeklyReviewMinute / 60, settings.weeklyReviewMinute % 60)
        com.craftflowtechnologies.meetingmind.feature.work.room.WeekPage(
            review = review,
            choices = decisions.mapValues { it.value.choice },
            saved = doneSummary,
            prepareOn = settings.notifyWeekly,
            prepareWhen = "Every $day at $time you get a nudge that the week is ready.",
            now = System.currentTimeMillis(),
            actions = com.craftflowtechnologies.meetingmind.feature.work.room.WeekActions(
                back = onNavigateBack,
                summary = { onOpenBrief(BriefTarget.weekly) },
                friday = onOpenFriday,
                tidy = { tidying = it },
                choose = { id, choice ->
                    decide(id, choice, if (choice == PlanChoice.RESCHEDULE) com.craftflowtechnologies.meetingmind.core.work.DueDates.startOfDay(System.currentTimeMillis()) + 7 * 86_400_000L else null)
                },
                save = {
                    viewModel.applyPlan(decisions.values.toList()) { n ->
                        doneSummary = if (n == 0) "Nothing needed changing." else "Plan saved: $n ${if (n == 1) "thing" else "things"} changed."
                        decisions.clear()
                        viewModel.loadReview()
                    }
                },
                project = onOpenProject,
                prepare = { on -> viewModel.updateSettings { it.copy(notifyWeekly = on) } },
                pro = if (proLine) onOpenPro else null
            )
        )
        return
    }

    Box(Modifier.fillMaxSize().background(MM.colors.background).testTag("weekly_review")) {
        val r = review
        if (r == null) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                AliveTopBar(onBack = onNavigateBack, title = "Weekly review")
                Text("Reading your week…", color = MM.colors.inkMuted, style = MM.type.secondary, modifier = Modifier.padding(16.dp))
            }
            return@Box
        }

        val w: WorkWeek = r.week.work ?: WorkWeek(0, 0, 0, 0, 0, 0)
        val days = weekBuckets(r.totals)
        val plan = r.planItems
        val decidedCount = plan.count { decisions.containsKey(it.id) }
        val allDecided = decidedCount == plan.size
        val changing = plan.count { (decisions[it.id]?.choice ?: PlanChoice.CARRY) != PlanChoice.CARRY }
        val stats = listOf(
            AliveStat("${w.meetings}", "Meetings"),
            AliveStat("${w.commitmentsDone}", "Promises kept", MM.colors.success),
            AliveStat("${w.decisions}", "Decisions"),
            AliveStat("${w.slipped}", "Slipped", if (w.slipped > 0) MM.colors.warning else null)
        )

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 128.dp)) {
            item(key = "hero") { WeekHero(r.to, days, onNavigateBack) }
            // Overlaps the bottom of the hero, as the board's pulse strip does.
            item(key = "pulse") { AlivePulseStrip(stats, Modifier.offset(y = (-18).dp)) }
            if (proLine) item(key = "pro_line") {
                WeeklyReviewProLine(
                    meetings = w.meetings,
                    onSeePro = {
                        proLine = false
                        onOpenPro()
                    },
                    onDismiss = {
                        proLine = false
                        scope.launch { PaywallGate.markDismissed(proContext) }
                    }
                )
            }
            item(key = "companion") {
                AliveZuriLine(
                    weekCompanionLine(w.meetings, busiestDay(days), w.commitmentsDone, plan.size),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            item(key = "open-title") {
                AliveLabel(
                    "Still open",
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 2.dp),
                    trailing = if (plan.isEmpty()) null else "$decidedCount of ${plan.size} decided"
                )
            }
            if (plan.isEmpty()) {
                item(key = "open-empty") {
                    AliveCard(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                        Text("Nothing open to plan. Enjoy the clear week.", color = MM.colors.inkSecondary, style = MM.type.secondary)
                    }
                }
            }
            items(plan, key = { "plan-" + it.id }) { item ->
                OpenRow(
                    item = item,
                    decision = decisions[item.id],
                    now = r.to,
                    onOpenProject = item.projectId?.let { id -> { onOpenContext(ContextType.PROJECT, id) } },
                    onCarry = { decide(item.id, PlanChoice.CARRY) },
                    onMove = { movingFor = item },
                    onDrop = { decide(item.id, PlanChoice.DROP) }
                )
            }
        }

        // The one commit: enabled once every open item has a decision.
        val ctaText = if (allDecided) "Create next week's plan · $changing changes" else "Decide ${plan.size - decidedCount} more to finish"
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, MM.colors.background)))
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 14.dp)
        ) {
            AlivePrimaryButton(
                text = ctaText,
                onClick = {
                    val carried = plan.count { (decisions[it.id]?.choice ?: PlanChoice.CARRY) == PlanChoice.CARRY }
                    val moved = plan.count { decisions[it.id]?.choice == PlanChoice.RESCHEDULE }
                    val dropped = plan.count { decisions[it.id]?.choice == PlanChoice.DROP }
                    val summary = "$carried carried, $moved moved, $dropped dropped." +
                        if (dropped > 0) " Nothing you dropped comes back on next week's list." else ""
                    viewModel.applyPlan(plan.map { decisions[it.id] ?: PlanDecision(it.id, PlanChoice.CARRY) }) {
                        decisions.clear()
                        doneSummary = summary
                    }
                },
                enabled = allDecided,
                modifier = Modifier.fillMaxWidth().testTag("weekly_create_plan")
            )
        }

        // Move to…: Monday, Wednesday, or a date picked from the calendar.
        movingFor?.let { item ->
            val monday = viewModel.nextMonday
            val wednesday = Calendar.getInstance().apply { timeInMillis = monday; add(Calendar.DAY_OF_MONTH, 2) }.timeInMillis
            ModalBottomSheet(
                onDismissRequest = { movingFor = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).navigationBarsPadding()) {
                    Text("Move to…", style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.padding(bottom = 8.dp))
                    MoveOption("Monday", dayLabel(monday)) { decide(item.id, PlanChoice.RESCHEDULE, monday); movingFor = null }
                    MoveOption("Wednesday", dayLabel(wednesday)) { decide(item.id, PlanChoice.RESCHEDULE, wednesday); movingFor = null }
                    MoveOption("Pick a date", "") { dateFor = item; movingFor = null }
                }
            }
        }

        dateFor?.let { item ->
            val state = rememberDatePickerState(initialSelectedDateMillis = localDayToUtc(viewModel.nextMonday))
            DatePickerDialog(
                onDismissRequest = { dateFor = null },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { decide(item.id, PlanChoice.RESCHEDULE, utcToLocalDay(it)) }
                        dateFor = null
                    }) { Text("Move") }
                },
                dismissButton = { TextButton(onClick = { dateFor = null }) { Text("Cancel") } }
            ) { DatePicker(state = state) }
        }

        // Next week is set.
        doneSummary?.let { summary ->
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MM.colors.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 34.dp)
                    .testTag("weekly_done"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AliveZuri(110.dp, state = CompanionState.CELEBRATING)
                AliveTitle("Next week is set", Modifier.padding(top = 16.dp), size = 26)
                Text(summary, color = MM.colors.inkSecondary, style = MM.type.secondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                AlivePrimaryButton("Back to Today", onNavigateBack, Modifier.fillMaxWidth().padding(top = 20.dp))
                Box(
                    Modifier.heightIn(min = 44.dp).clickable(role = Role.Button) { onOpenBrief(BriefTarget.weekly) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Make a brief of this week", color = aliveInk(MM.colors.accent), style = MM.type.bodyStrong)
                }
            }
        }
    }
}

/** The dusk hero: back, the day and week, the title, a sun, and one tower per day sized by its meetings. */
@Composable
private fun WeekHero(to: Long, days: List<Pair<String, Int>>, onBack: () -> Unit) {
    val onScene = WorkAliveColors.OnScene
    val weekday = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(to))
    val week = Calendar.getInstance().apply { timeInMillis = to }.get(Calendar.WEEK_OF_YEAR)
    Box(Modifier.fillMaxWidth().height(300.dp).background(weekSkyBrush())) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 84.dp, end = 44.dp)
                .size(54.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(WorkAliveColors.SunCore, WorkAliveColors.Sun)))
        )
        Column(Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding()) {
            AliveTopBar(onBack = onBack, tint = onScene)
            Column(Modifier.padding(start = 20.dp, top = 12.dp)) {
                AliveEyebrow("$weekday · week $week", color = onScene.copy(alpha = 0.85f))
                AliveTitle("Your week, built", Modifier.padding(top = 4.dp), color = onScene, size = 30)
            }
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 26.dp)) {
            WeekSkyline(days)
        }
    }
}

/** One open item: its title and a line of who owes what, then Carry, Move to… and Drop. */
@Composable
private fun OpenRow(
    item: ItemEntity,
    decision: PlanDecision?,
    now: Long,
    onOpenProject: (() -> Unit)?,
    onCarry: () -> Unit,
    onMove: () -> Unit,
    onDrop: () -> Unit
) {
    val choice = decision?.choice
    val selected = when (choice) {
        PlanChoice.CARRY -> 0
        PlanChoice.RESCHEDULE -> 1
        PlanChoice.DROP -> 2
        null -> -1
    }
    val moveLabel = decision?.takeIf { it.choice == PlanChoice.RESCHEDULE }?.dueAt?.let { dayLabel(it) } ?: "Move to…"
    val dot = item.projectId?.let { projectColor(it) } ?: MM.colors.inkMuted
    val dropped = choice == PlanChoice.DROP
    AliveCard(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).testTag("plan_${item.id}"), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            AliveDot(dot, Modifier.padding(top = 6.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    item.text,
                    color = if (dropped) MM.colors.inkMuted else MM.colors.ink,
                    style = MM.type.body.copy(fontWeight = FontWeight.SemiBold),
                    textDecoration = if (dropped) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (onOpenProject != null) Modifier.clickable(onClick = onOpenProject) else Modifier
                )
                Text(metaLine(item, now), color = MM.colors.inkMuted, style = MM.type.caption, modifier = Modifier.padding(top = 2.dp))
            }
        }
        AliveSegmented(
            labels = listOf("Carry", moveLabel, "Drop"),
            selected = selected,
            onSelect = { i ->
                when (i) {
                    0 -> onCarry()
                    1 -> onMove()
                    else -> onDrop()
                }
            },
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}

@Composable
private fun MoveOption(label: String, hint: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MM.colors.ink, style = MM.type.body.copy(fontWeight = FontWeight.SemiBold))
        if (hint.isNotEmpty()) Text(hint, color = MM.colors.inkMuted, style = MM.type.secondary)
    }
}

/** Who owes what, and when it is due, in words. Read from the item; nothing inferred. */
private fun metaLine(item: ItemEntity, now: Long): String {
    val who = when {
        item.kind == ItemKind.QUESTION.name -> "Open question"
        item.itemDirection == Direction.THEIRS -> "They owe you"
        item.itemDirection == Direction.MINE -> "You owe"
        else -> "Open"
    }
    val due = item.dueAt
    val whenText = when {
        due == null -> "no date"
        item.isOverdue(now) -> {
            val days = ((DueDates.startOfDay(now) - DueDates.startOfDay(due)) / DAY_MS).toInt().coerceAtLeast(1)
            if (days == 1) "1 day late" else "$days days late"
        }
        else -> "due ${dayLabel(due)}"
    }
    return "$who · $whenText"
}

/** The companion's line, built only from the week's figures. */
internal fun weekCompanionLine(meetings: Int, busiest: Pair<String, Int>?, kept: Int, open: Int): String {
    val first = if (meetings == 0) "No meetings were recorded this week."
    else plural(meetings, "meeting") + (busiest?.let { ", most on ${it.first}" } ?: "") + "."
    val second = "${plural(kept, "promise")} kept."
    val third = if (open == 0) "Nothing is still open." else "${plural(open, "thing")} still open. Decide where each one goes next week."
    return "$first $second $third"
}

private fun plural(n: Int, word: String) = "$n ${if (n == 1) word else word + "s"}"

/** The work days of the week, Monday first, with the recordings made on each (counted from the record, not a list). */
private fun weekBuckets(totals: WeekTotals): List<Pair<String, Int>> {
    val names = SimpleDateFormat("EEE", Locale.getDefault())
    return totals.dayStarts.zip(totals.meetingsPerDay) { day, n -> names.format(Date(day)) to n }
}

private fun busiestDay(days: List<Pair<String, Int>>): Pair<String, Int>? = days.maxByOrNull { it.second }?.takeIf { it.second > 0 }

private fun dayLabel(ms: Long) = SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(ms))

/** A local day (midnight) as the UTC midnight a date picker expects. */
private fun localDayToUtc(local: Long): Long {
    val l = Calendar.getInstance().apply { timeInMillis = local }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/** The date a date picker chose (UTC midnight) as the local midnight of that day. */
private fun utcToLocalDay(utc: Long): Long {
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
    return Calendar.getInstance().apply {
        clear()
        set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}
