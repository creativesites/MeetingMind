package com.craftflowtechnologies.meetingmind.feature.personal.garden

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPresence
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.companion.LocalClock
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionGarden
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings
import com.craftflowtechnologies.meetingmind.ui.theme.GardenLife
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPhase
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import kotlinx.coroutines.delay

/** What Zuri is doing in the garden right now, and what it says. Worked out by [GardenZuriMood]. */
data class GardenZuriMoment(val state: CompanionState, val line: String)

/**
 * Zuri's mood in the garden, from the hour and the plants. Pure, so it is unit-tested on the JVM.
 * It only ever invites: a resting plant gets "five minutes?", never a missed-days count.
 */
object GardenZuriMood {
    data class Lines(
        val morning: String, val day: String, val empty: String, val tendedAll: String,
        val evening: String, val night: String,
        val bloomed: (String) -> String, val noticing: (String) -> String
    )

    data class PlantFacts(val title: String, val bloomed: Boolean, val resting: Boolean, val tendedToday: Boolean)

    fun moment(phase: GardenPhase, hour: Int, plants: List<PlantFacts>, lines: Lines): GardenZuriMoment {
        // After ten at night (or before five) Zuri sleeps on the moss.
        if (hour >= 22 || hour < 5) return GardenZuriMoment(CompanionState.SLEEPY, lines.night)
        if (phase == GardenPhase.NIGHT || phase == GardenPhase.DUSK) return GardenZuriMoment(CompanionState.IDLE, lines.evening)
        val growing = plants.filter { !it.bloomed }
        val resting = growing.firstOrNull { it.resting && !it.tendedToday }
        if (resting != null) return GardenZuriMoment(CompanionState.CURIOUS, lines.noticing(resting.title))
        if (phase == GardenPhase.DAWN) return GardenZuriMoment(CompanionState.IDLE, lines.morning)
        if (plants.isEmpty()) return GardenZuriMoment(CompanionState.IDLE, lines.empty)
        val bloom = plants.firstOrNull { it.bloomed }
        if (bloom != null) return GardenZuriMoment(CompanionState.IDLE, lines.bloomed(bloom.title))
        if (growing.isNotEmpty() && growing.all { it.tendedToday }) return GardenZuriMoment(CompanionState.IDLE, lines.tendedAll)
        return GardenZuriMoment(CompanionState.IDLE, lines.day)
    }
}

/**
 * Zuri on the garden's hill, with a little speech bubble. Honours "No companion" and presence: when
 * the companion is hidden, neither Zuri nor the bubble shows. [joy] is a line to celebrate a tend
 * with; while it is set Zuri hops. With [animate] off the bubble simply shows.
 */
@Composable
fun GardenZuri(moment: GardenZuriMoment, joy: String?, life: GardenLife, animate: Boolean, modifier: Modifier = Modifier) {
    val settings by rememberCompanionSettings()
    val visible = CompanionPresence.visibleOn(CompanionPage.HOME, settings, LocalClock(System.currentTimeMillis()))
    if (!visible) return
    // The idle line pops in a moment after the garden opens and rests after a while; a tend's line
    // replaces it for a few seconds.
    var idleShown by remember { mutableStateOf(!animate) }
    LaunchedEffect(animate, moment.line) {
        if (!animate) return@LaunchedEffect
        delay(1200)
        idleShown = true
        delay(9000)
        idleShown = false
    }
    val line = joy ?: moment.line.takeIf { idleShown }
    Column(modifier, horizontalAlignment = Alignment.End) {
        AnimatedVisibility(
            visible = line != null,
            enter = if (animate) fadeIn(tween(240)) + scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.6f, transformOrigin = TransformOrigin(0.85f, 1f)) else fadeIn(tween(0)),
            exit = fadeOut(tween(if (animate) 400 else 0)) + scaleOut(targetScale = 0.9f, transformOrigin = TransformOrigin(0.85f, 1f))
        ) {
            var last by remember { mutableStateOf(line.orEmpty()) }
            if (line != null) last = line
            Text(
                last, color = life.bubbleInk, fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 16.sp,
                modifier = Modifier.widthIn(max = 188.dp)
                    .shadow(10.dp, RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp), clip = false)
                    .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).background(life.bubble)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("personal_zuri_bubble")
            )
        }
        // With the garden still (reduced motion, tests), Zuri holds still too.
        CompositionLocalProvider(
            LocalCompanionGarden provides true,
            com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion provides (if (animate) null else true)
        ) {
            ZuriSlot(
                page = CompanionPage.HOME, size = 68.dp,
                state = if (joy != null) CompanionState.CELEBRATING else moment.state,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp).testTag("personal_zuri")
            )
        }
    }
}
