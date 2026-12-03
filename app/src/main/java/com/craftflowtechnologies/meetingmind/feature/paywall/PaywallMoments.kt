package com.craftflowtechnologies.meetingmind.feature.paywall

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.analytics.Analytics
import com.craftflowtechnologies.meetingmind.core.analytics.Events
import com.craftflowtechnologies.meetingmind.core.billing.PaywallGate
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.companion.moment.NoteOutcome
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.DecisionType
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.feature.moments.MomentOverlay
import com.craftflowtechnologies.meetingmind.feature.moments.readNoteFacts
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How long the person reads their notes before the first-result card may rise (the timing plan: about 10 s). */
internal const val FIRST_RESULT_READ_MS = 10_000L

/** A short sheet in the paywall's language, for a paid feature or a limit. "Not now" just closes it. */
@Composable
fun UpgradeDialog(title: String, body: String, onSeePlans: () -> Unit, onNotNow: () -> Unit) {
    PaywallSheet(title = title, onDismiss = onNotNow) {
        Text(body, style = MM.type.secondary, color = MM.colors.inkSecondary)
        PaywallSheetPrimary(stringResource(R.string.paywall_upgrade_see_plans), onSeePlans, Modifier.testTag("upgrade_see_plans"))
        PaywallSheetSecondary(stringResource(R.string.paywall_upgrade_not_now), onNotNow, Modifier.testTag("upgrade_not_now"))
    }
}

/** The bottom sheet the moments that ask something use: a title, then the person's own choices. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MM.colors.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = MM.space.l).padding(bottom = MM.space.l),
            verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            Text(title, style = MM.type.title, color = MM.colors.ink)
            content()
        }
    }
}

/** The offer's own button: filled with the accent, large enough to tap. */
@Composable
internal fun PaywallSheetPrimary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PaywallColors.Accent, contentColor = PaywallColors.OnSky)
    ) { Text(text, style = MM.type.bodyStrong) }
}

/** The free way forward: an outlined button, so it reads as a choice and not as small print. */
@Composable
internal fun PaywallSheetSecondary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(26.dp)
    ) { Text(text, style = MM.type.bodyStrong, color = MM.colors.ink) }
}

/**
 * The first-result offer: after a real recording has become notes (never after the sample), once, and only
 * after the person has read for a while. It rises from the bottom over the notes, never over half the screen,
 * and leaves the notes readable above it.
 */
@Composable
fun PostResultOfferHost(onResultScreen: Boolean, onOpenPlans: (PaywallTrigger) -> Unit, meetingId: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var counts by remember { mutableStateOf<NoteCounts?>(null) }
    var show by remember { mutableStateOf(false) }

    LaunchedEffect(onResultScreen, meetingId) {
        if (!onResultScreen || meetingId == null) { show = false; return@LaunchedEffect }
        if (show) return@LaunchedEffect
        // Never over Zuri's moment: wait for the First Keep to finish, then let the person read their notes.
        MomentOverlay.showing.first { !it }
        delay(FIRST_RESULT_READ_MS)
        if (MomentOverlay.showing.value) return@LaunchedEffect
        // Only after a real recording that became notes: never a failed, partial, silent or still-processing one.
        val outcome = withContext(Dispatchers.IO) {
            runCatching { readNoteFacts(context, meetingId)?.outcome }.getOrNull()
        }
        val succeeded = outcome == NoteOutcome.COMPLETE || outcome == NoteOutcome.AI_FALLBACK
        if (!succeeded) return@LaunchedEffect
        if (!PaywallGate.mayShow(context, PaywallTrigger.FIRST_RESULT)) return@LaunchedEffect
        counts = readNoteCounts(context, meetingId)
        PaywallGate.markShown(context, PaywallTrigger.FIRST_RESULT)
        show = true
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = show,
            enter = slideInVertically(tween(550)) { it },
            exit = slideOutVertically(tween(300)) { it }
        ) {
            FirstResultCard(
                counts = counts,
                onSeePlans = {
                    show = false
                    onOpenPlans(PaywallTrigger.FIRST_RESULT)
                },
                onReadNotes = {
                    show = false
                    Analytics.track(Events.PAYWALL_DISMISSED, "placement" to "first_result_card")
                    scope.launch { PaywallGate.markDismissed(context) }
                }
            )
        }
    }
}

/**
 * The moment card itself: a dusk sky, the first tower of the person's skyline growing from the horizon, the real
 * counts from their note, one honest line and two buttons. At most half the screen tall; it scrolls if it must.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirstResultCard(counts: NoteCounts?, onSeePlans: () -> Unit, onReadNotes: () -> Unit, modifier: Modifier = Modifier) {
    val reduced = MM.motion.reduced
    val maxHeight = (LocalConfiguration.current.screenHeightDp / 2).dp
    val grow = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) { if (!reduced) grow.animateTo(1f, tween(900, delayMillis = 350)) }
    val chips = noteCountChips(counts)
    val a11y = stringResource(R.string.moment_first_result_a11y)

    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Brush.verticalGradient(listOf(PaywallColors.SkyTop, PaywallColors.SkyMid, PaywallColors.SkyDusk)))
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
            .padding(bottom = 20.dp)
            .semantics { contentDescription = a11y }
            .testTag("moment_first_result_card"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SkylineTower(grow = grow.value)
        Text(
            stringResource(R.string.moment_first_result_title),
            style = MM.type.title.copy(color = PaywallColors.OnSky, textAlign = TextAlign.Center),
            modifier = Modifier.padding(top = 4.dp)
        )
        if (chips.isNotEmpty()) {
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                chips.forEach { chip ->
                    val text = when (chip.kind) {
                        NoteCountKind.DECISIONS -> pluralStringResource(R.plurals.moment_chip_decisions, chip.count, chip.count)
                        NoteCountKind.TASKS -> pluralStringResource(R.plurals.moment_chip_tasks, chip.count, chip.count)
                        NoteCountKind.PROMISES -> pluralStringResource(R.plurals.moment_chip_promises, chip.count, chip.count)
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = PaywallColors.SkyGlass) {
                        Text(
                            text,
                            style = MM.type.caption.copy(color = PaywallColors.OnSky, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
        Text(
            stringResource(R.string.moment_first_result_line),
            style = MM.type.secondary.copy(color = PaywallColors.OnSkySoft, textAlign = TextAlign.Center),
            modifier = Modifier.padding(top = 14.dp)
        )
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                onClick = onSeePlans,
                shape = RoundedCornerShape(26.dp),
                color = PaywallColors.OnSky,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("moment_first_result_see_pro")
            ) {
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.moment_first_result_see_pro), style = MM.type.bodyStrong, color = PaywallColors.AccentInk)
                }
            }
            Surface(
                onClick = onReadNotes,
                shape = RoundedCornerShape(26.dp),
                color = PaywallColors.SkyGlass,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("moment_first_result_read_notes")
            ) {
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.moment_first_result_read_notes), style = MM.type.bodyStrong, color = PaywallColors.OnSky)
                }
            }
        }
    }
}

/** The first tower: grows up from the horizon with its windows lit. [grow] runs from 0 to 1. */
@Composable
private fun SkylineTower(grow: Float) {
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val towerW = 40.dp.toPx()
        val towerH = 96.dp.toPx() * grow
        val bottom = size.height - 2.dp.toPx()
        val left = (size.width - towerW) / 2f
        val top = bottom - towerH
        drawRect(
            brush = Brush.verticalGradient(listOf(PaywallColors.TowerLit, PaywallColors.TowerBase)),
            topLeft = Offset(left, top),
            size = Size(towerW, towerH)
        )
        val windowW = 6.dp.toPx()
        val windowH = 5.dp.toPx()
        val rowStep = 12.dp.toPx()
        var y = bottom - rowStep
        while (y - windowH >= top + 6.dp.toPx()) {
            drawRect(PaywallColors.Window, Offset(left + 7.dp.toPx(), y), Size(windowW, windowH))
            drawRect(PaywallColors.Window, Offset(left + towerW - 7.dp.toPx() - windowW, y), Size(windowW, windowH))
            y -= rowStep
        }
        drawRect(
            color = PaywallColors.OnSky.copy(alpha = 0.3f),
            topLeft = Offset(0f, size.height - 1.dp.toPx()),
            size = Size(size.width, 2.dp.toPx())
        )
    }
}

/** Counts from the person's own note: decisions made, tasks, and promises. A null count means it could not be read. */
suspend fun readNoteCounts(context: Context, meetingId: String): NoteCounts = withContext(Dispatchers.IO) {
    val db = MeetMindDatabase.getInstance(context)
    NoteCounts(
        decisions = runCatching {
            db.decisionDao().getDecisionsForMeetingDirect(meetingId).count { it.type == DecisionType.DECISION.name }
        }.getOrNull(),
        tasks = runCatching { db.actionItemDao().getActionItemsForMeetingDirect(meetingId).size }.getOrNull(),
        promises = runCatching {
            db.itemDao().forMeeting(meetingId).count { it.kind == ItemKind.COMMITMENT.name }
        }.getOrNull()
    )
}

/**
 * The second look (design/paywall, Timing board): a later uninvited offer, only on Home, after the person has settled in
 * for [SECOND_LOOK_SETTLE_MS] in this visit. [PaywallGate] decides the rest: three or more recordings, no offer for 14 days,
 * not paused by dismissals, not already shown in this session, and the weekly and 30-day caps.
 */
@Composable
fun SecondLookHost(onHome: Boolean, onOpenPlans: (PaywallTrigger) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(onHome) {
        if (!onHome) return@LaunchedEffect
        delay(SECOND_LOOK_SETTLE_MS)
        if (!PaywallGate.mayShow(context, PaywallTrigger.SECOND_LOOK)) return@LaunchedEffect
        PaywallGate.markShown(context, PaywallTrigger.SECOND_LOOK)
        onOpenPlans(PaywallTrigger.SECOND_LOOK)
    }
}

/** How long the person stays on Home before a second look may open. */
const val SECOND_LOOK_SETTLE_MS = 20_000L
