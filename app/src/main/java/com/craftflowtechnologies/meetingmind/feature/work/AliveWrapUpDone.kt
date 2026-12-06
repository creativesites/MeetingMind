package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSecondaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveWash
import com.craftflowtechnologies.meetingmind.feature.work.alive.drawCity
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.feature.work.alive.weekSkyBrush
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import kotlinx.coroutines.delay
import kotlin.random.Random

/*
 * The Wrap-up, saved (design/work-alive/WrapUpDone.dc.html): a dusk hero where the meeting's tower lights one window
 * at a time, what went where, Share to a team circle, and the follow-up. Nothing is sent from here: Review opens the
 * follow-up sheet, and the person taps to send it.
 */

/** The Done state of the Wrap-up. [onShare] opens the team-circle sheet; [onReview] opens the follow-up. */
@Composable
internal fun AliveWrapDone(
    summary: WrapUpSummary,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onReview: () -> Unit,
    onClose: () -> Unit,
    headerModifier: Modifier = Modifier
) {
    val c = MM.colors
    val saved = summary.decisions + summary.myTasks + summary.theirTasks + summary.questions + summary.changesConfirmed
    val headline = when (saved) {
        0 -> "Nothing new to link"
        1 -> "1 thing, all linked"
        else -> "$saved things, all linked"
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        WrapDoneHero(
            eyebrow = "Saved to ${summary.project ?: "your records"}",
            headline = headline,
            onBack = onBack,
            textModifier = headerModifier
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            AliveCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                WrapSummaryRow("Decisions", summary.decisions, WorkAliveColors.KindDecision)
                WrapSummaryRow("Your tasks", summary.myTasks, c.accent)
                WrapSummaryRow("Waiting on others", summary.theirTasks, WorkAliveColors.KindTheyOwe)
                WrapSummaryRow("Open questions", summary.questions, WorkAliveColors.KindQuestion)
                WrapSummaryRow("Changes confirmed", summary.changesConfirmed, WorkAliveColors.KindChange)
                if (summary.changesSuggested > 0) WrapSummaryRow("Left as suggested", summary.changesSuggested, c.warning)
            }
            Text(
                if (summary.changesSuggested > 0) "Unconfirmed changes stay \"suggested\". They don't overwrite older decisions or dates."
                else "Everything is linked to this recording. Tomorrow's Work page picks it up.",
                color = c.inkMuted, fontSize = 13.sp, lineHeight = 19.sp,
                modifier = Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp)
            )
            AliveSecondaryButton(
                "Share decisions and tasks to a team circle", onClick = onShare,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp), icon = Icons.Rounded.Groups
            )
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AlivePrimaryButton("Review follow-up", onClick = onReview, modifier = Modifier.fillMaxWidth())
            AliveSecondaryButton("Close", onClick = onClose, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** The dusk hero: the week's sky, the city, this meeting's tower, and its windows lighting one by one. */
@Composable
private fun WrapDoneHero(eyebrow: String, headline: String, onBack: () -> Unit, textModifier: Modifier) {
    val reduced = rememberAliveReducedMotion()
    val sky = weekSkyBrush()
    // A fixed scatter, so the windows light in the same irregular order each time.
    val order = remember { (0 until WindowCount).shuffled(Random(7)) }
    Box(Modifier.fillMaxWidth().height(300.dp).background(sky)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCity(WorkAliveColors.CityFarNight, WorkAliveColors.CityNearNight, seed = 3)
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .width(92.dp)
                .height(196.dp)
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                .background(WorkAliveColors.WeekTower)
                .padding(horizontal = 10.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (row in 0 until 6) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0 until 5) {
                        val i = row * 5 + col
                        LightWindow(
                            delayMs = 300L + order.indexOf(i) * 60L,
                            reduced = reduced,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        Column(
            textModifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 58.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                eyebrow.uppercase(), color = WorkAliveColors.OnScene, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, textAlign = TextAlign.Center
            )
            Text(
                headline, color = WorkAliveColors.OnScene,
                style = MM.type.title.copy(fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp).semantics { heading() }
            )
        }
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = WorkAliveColors.OnScene)
        }
    }
}

private const val WindowCount = 30

/** One lit window. It fades from dark to lit after its turn; with reduced motion it is lit at once. */
@Composable
private fun LightWindow(delayMs: Long, reduced: Boolean, modifier: Modifier) {
    val lit = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            delay(delayMs)
            lit.animateTo(1f, tween(400))
        }
    }
    Box(
        modifier
            .height(12.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(lerp(WorkAliveColors.WindowDark, WorkAliveColors.WindowLit, lit.value))
    )
}

/** One saved count: a tinted number in its kind's colour, then the label. */
@Composable
private fun WrapSummaryRow(label: String, value: Int, color: Color) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(aliveWash(color)),
            contentAlignment = Alignment.Center
        ) {
            Text("$value", color = aliveInk(color), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    }
}
