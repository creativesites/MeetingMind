package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.billing.Billing
import com.craftflowtechnologies.meetingmind.core.billing.EntitlementState
import com.craftflowtechnologies.meetingmind.core.billing.Entitlements
import com.craftflowtechnologies.meetingmind.core.billing.TrialStatus
import com.craftflowtechnologies.meetingmind.core.billing.TrialTerms
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.feature.onboarding.CompanionHalo
import com.craftflowtechnologies.meetingmind.feature.onboarding.yearlyProOffer
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Where Google Play manages the person's subscriptions. Both billing notices open it. */
internal const val PlaySubscriptionsUrl = "https://play.google.com/store/account/subscriptions"

/** What the Home shows about billing, if anything: a running trial near its end, or a payment that needs fixing. */
sealed interface BillingCard {
    /** [daysLeft] counts whole days, as [com.craftflowtechnologies.meetingmind.core.billing.TrialInfo] does. */
    data class Trial(val daysLeft: Int, val filledSegments: Int, val segments: Int, val endsAtMs: Long) : BillingCard
    /** Google Play is still retrying a payment; access continues until it gives up. */
    data object PaymentProblem : BillingCard
}

/** The rules for the billing card, pure so they can be tested without a device. */
object BillingCardRules {
    /** The card for this state, or null. [dismissedTrialEndsAtMs] is the trial the person chose to keep ("Keep Pro"). */
    fun of(entitlements: Entitlements, nowMs: Long, dismissedTrialEndsAtMs: Long?): BillingCard? {
        val current = entitlements.effective(nowMs)
        if (current.state == EntitlementState.GRACE) return BillingCard.PaymentProblem
        val trial = TrialStatus.of(current, nowMs) ?: return null
        if (!trial.inReminderWindow(nowMs)) return null
        if (dismissedTrialEndsAtMs == trial.endsAtMs) return null
        return BillingCard.Trial(
            daysLeft = trial.daysLeft,
            filledSegments = segmentsFilled(trial.daysLeft),
            segments = TrialTerms.DAYS,
            endsAtMs = trial.endsAtMs
        )
    }

    /** Segments filled up to the elapsed days: a 14-day trial with 2 days left has 12 filled. */
    fun segmentsFilled(daysLeft: Int, totalDays: Int = TrialTerms.DAYS): Int = (totalDays - daysLeft).coerceIn(0, totalDays)
}

/**
 * The trial card and the payment banner at the top of Home (design/paywall/Reminder.dc.html, "In the app, day 12").
 * The card shows only in the reminder window; "Keep Pro" hides it for that trial, "Manage" opens Google Play.
 */
@Composable
fun HorizonBillingCard(
    entitlements: Entitlements,
    nowMs: Long,
    companion: CompanionForm?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { UserPreferencesManager(context) }
    val scope = rememberCoroutineScope()
    val dismissed by remember { prefs.preferencesFlow.map { it.trialCardDismissedFor } }.collectAsState(initial = null)
    // Nothing decided until the saved choice has loaded, so a kept card never flashes back.
    if (dismissed == null) return
    val card = BillingCardRules.of(entitlements, nowMs, dismissed?.takeIf { it > 0 }) ?: return
    val uri = LocalUriHandler.current
    when (card) {
        is BillingCard.PaymentProblem -> PaymentProblemBanner(onFix = { uri.openUri(PlaySubscriptionsUrl) }, modifier = modifier)
        is BillingCard.Trial -> {
            val yearlyPrice by produceState<String?>(initialValue = null) {
                value = yearlyProOffer(runCatching { Billing.gateway.offers() }.getOrDefault(emptyList()))?.priceText
            }
            TrialCard(
                card = card,
                yearlyPrice = yearlyPrice,
                companion = companion,
                onKeepPro = { scope.launch { prefs.dismissTrialCard(card.endsAtMs) } },
                onManage = { uri.openUri(PlaySubscriptionsUrl) },
                modifier = modifier
            )
        }
    }
}

@Composable
private fun TrialCard(
    card: BillingCard.Trial,
    yearlyPrice: String?,
    companion: CompanionForm?,
    onKeepPro: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier
) {
    val c = MM.colors
    val progress = stringResource(R.string.billing_trial_progress, card.filledSegments, card.segments)
    val date = SimpleDateFormat("d MMMM", Locale.getDefault()).format(Date(card.endsAtMs))
    Column(
        modifier.fillMaxWidth().testTag("horizon_trial_card")
            .clip(MM.radius.card)
            .background(c.surface)
            .border(1.dp, c.lineSoft, MM.radius.card)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CompanionHalo(form = companion, size = 40.dp)
            Text(pluralStringResource(R.plurals.billing_trial_days_left, card.daysLeft, card.daysLeft), style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp)
                .semantics { contentDescription = progress },
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(card.segments) { i ->
                Box(
                    Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (i < card.filledSegments) c.accent else c.track)
                )
            }
        }
        if (yearlyPrice != null) {
            Text(
                stringResource(R.string.billing_trial_charge, date, yearlyPrice),
                style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = 12.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BillingButton(stringResource(R.string.billing_trial_keep), "horizon_trial_keep", c.ink, c.onInk, onKeepPro, Modifier.weight(1f))
            BillingButton(stringResource(R.string.billing_trial_manage), "horizon_trial_manage", c.surface, c.ink, onManage, Modifier.weight(1f), outlined = true)
        }
    }
}

@Composable
private fun PaymentProblemBanner(onFix: () -> Unit, modifier: Modifier) {
    val c = MM.colors
    Row(
        modifier.fillMaxWidth().testTag("horizon_payment_banner")
            .clip(MM.radius.card)
            .background(PaywallColors.WarmSoft)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.billing_payment_problem), style = MM.type.secondary, color = c.ink,
            modifier = Modifier.weight(1f)
        )
        Box(
            Modifier.clip(MM.radius.pill).background(PaywallColors.Warm)
                .clickable(role = Role.Button, onClick = onFix)
                .height(48.dp).padding(horizontal = 16.dp)
                .testTag("horizon_payment_fix"),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.billing_payment_fix), style = MM.type.bodyStrong, color = PaywallColors.OnSky)
        }
    }
}

@Composable
private fun BillingButton(
    label: String,
    tag: String,
    background: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    outlined: Boolean = false
) {
    val c = MM.colors
    Box(
        modifier.height(48.dp).clip(MM.radius.pill)
            .background(background)
            .then(if (outlined) Modifier.border(2.dp, c.line, MM.radius.pill) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MM.type.bodyStrong, color = content)
    }
}
