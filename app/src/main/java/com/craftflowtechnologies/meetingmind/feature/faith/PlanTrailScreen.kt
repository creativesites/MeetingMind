package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.core.faith.PlanProgress
import com.craftflowtechnologies.meetingmind.core.faith.ReadingPlan
import com.craftflowtechnologies.meetingmind.core.faith.ReadingPlans
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TrailDay
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TrailScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.trailWindow
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldAction
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldCard
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldPlace
import com.craftflowtechnologies.meetingmind.ui.theme.MM

internal fun trailDays(p: PlanProgress): List<TrailDay> = trailWindow(p.plan.length, p.nextUnread).map {
    TrailDay(it, ReadingPlans.describe(p.plan.days[it]), it in p.done, it == p.nextUnread)
}

/**
 * Reading plans as a road. Tapping a lantern chooses that day; the card reads it or ticks it off.
 * "All plans" is the screen as it was, which is also all a phone without the world shows.
 */
@Composable
fun PlanTrailScreen(
    vm: FaithExtrasViewModel,
    onBack: () -> Unit,
    onReadDay: (ReadingPlan, Int) -> Unit,
    classic: @Composable () -> Unit
) {
    val plans by vm.plans.collectAsStateWithLifecycle()
    var chosenPlan by rememberSaveable { mutableStateOf<String?>(null) }
    var chosenDay by rememberSaveable { mutableStateOf<Int?>(null) }
    val p = plans.firstOrNull { it.plan.id == chosenPlan } ?: plans.firstOrNull()
    val days = remember(p) { p?.let(::trailDays).orEmpty() }
    val scene = remember(days, p?.plan?.id) { TrailScene(days, p?.plan?.name ?: "a plan not started yet") }
    val day = p?.let { (chosenDay ?: it.nextUnread)?.takeIf { d -> d in 0 until it.plan.length } }

    val card = if (p == null) WorldCard("No plan yet", "Pick one and its road begins here.", everything = "Choose a plan")
    else WorldCard(
        title = p.plan.name,
        line = if (day == null) "Every day read. Well walked." else
            "Day ${day + 1}: ${ReadingPlans.describe(p.plan.days[day])}" + if (day in p.done) " (read)" else "",
        actions = if (day == null) emptyList() else listOf(
            WorldAction("Read it", "trail_read", primary = true) { onReadDay(p.plan, day) },
            WorldAction(if (day in p.done) "Mark not read" else "Mark read", "trail_mark") { vm.setDone(p.plan, day, day !in p.done); chosenDay = null }
        ),
        everything = "All days and plans",
        extra = if (plans.size < 2) null else {
            {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    plans.forEach {
                        FilterChip(it.plan.id == p.plan.id, { chosenPlan = it.plan.id; chosenDay = null }, { Text(it.plan.name) },
                            modifier = Modifier.testTag("trail_plan_${it.plan.id}"))
                    }
                }
            }
        }
    )
    WorldPlace(
        name = "faith_trail", scene = scene, aboveBar = false, onBack = onBack, card = card,
        onTap = { if (it.kind == WorldTap.Kind.DAY) chosenDay = it.id.toIntOrNull() }, classic = classic
    )
}
