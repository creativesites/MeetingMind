package com.craftflowtechnologies.meetingmind.feature.paywall

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import com.craftflowtechnologies.meetingmind.core.analytics.Analytics
import com.craftflowtechnologies.meetingmind.core.analytics.Events
import com.craftflowtechnologies.meetingmind.core.billing.Billing
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.craftflowtechnologies.meetingmind.core.setup.PhoneAiGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupState

/**
 * A usage heads-up is information, not an upsell: it is shown once for each level (nearly used, used up) in each
 * period, and never stops anything. Nearly used is recorded but shows nothing: the usage meter carries it. Used up
 * opens a sheet with the free ways on. It is separate from the weekly paywall limit so someone is never left
 * guessing why cloud processing has paused.
 */
object UsageWarning {
    /** The warning to show now, or null if there is none or this level was already shown this period. */
    fun next(usage: UsageState, warnedTag: String?): PaywallTrigger? {
        if (!usage.known) return null
        val level = when {
            usage.atLimit -> PaywallTrigger.USAGE_EXHAUSTED
            usage.nearLimit -> PaywallTrigger.USAGE_NEAR_LIMIT
            else -> return null
        }
        return level.takeIf { tag(usage, it) != warnedTag }
    }

    fun tag(usage: UsageState, level: PaywallTrigger): String = "${usage.periodEndMs}:${level.name}"

    /** Said once the allowance is used up and the phone is ready: it has already taken over. */
    fun phoneTakeoverLine(usage: UsageState): String {
        val date = PhoneAiGuide.resetDate(usage).takeIf { it.isNotBlank() }?.let { " until $it" }.orEmpty()
        return "Recordings now finish on this phone$date."
    }

    fun title(level: PaywallTrigger) =
        if (level == PaywallTrigger.USAGE_EXHAUSTED) "This month's cloud allowance is used up" else "Most of this month's cloud allowance is used"

    /**
     * What the person is told about the phone follows what the phone can actually do ([setup]), so a
     * claim is only made when it is true. Never promises a plan this build cannot sell.
     */
    fun body(level: PaywallTrigger, usage: UsageState, paid: Boolean, plansAvailable: Boolean = true, setup: SetupState? = null): String {
        val change = when {
            !plansAvailable -> ""
            paid -> " You can switch to a plan with a larger allowance."
            else -> " A plan with a larger allowance is available."
        }
        val exhausted = level == PaywallTrigger.USAGE_EXHAUSTED
        val phone = if (setup == null) {
            // The phone's state is unknown: say nothing about it.
            if (exhausted) "Cloud processing resumes when it resets." else "Your notes are safe."
        } else if (exhausted) {
            if (setup.offlineReady) phoneTakeoverLine(usage) else {
                "Your phone can keep going, privately and for free. It needs ${setup.missingTitles} (${SetupGuide.formatBytes(setup.remainingBytes)})."
            }
        } else if (setup.offlineReady) {
            "Your notes, and processing on this phone, aren't affected."
        } else {
            "Get the offline backup on Wi-Fi now, so nothing stops."
        }
        return if (exhausted) "$phone$change"
        else "You've used ${(usage.fraction * 100).toInt().coerceAtMost(99)}%. You can keep going until it runs out. $phone$change"
    }
}

@Composable
fun UsageAlertHost(onOpenPlans: (PaywallTrigger) -> Unit, onSetUpPhone: (() -> Unit)? = null) {
    val context: Context = LocalContext.current
    val prefsManager = remember { UserPreferencesManager(context) }
    val prefs by prefsManager.preferencesFlow.collectAsState(initial = null)
    val usage by UsageMeter.state.collectAsState()
    val billing = Billing.gateway
    val owned by billing.entitlements.collectAsState()
    var exhaustedSheet by remember { mutableStateOf(false) }
    val setupFlow = remember(context) { SetupGuide.observe(context) }
    val setup by setupFlow.collectAsState(initial = null)
    val saved = prefs

    LaunchedEffect(usage, saved?.usageWarned, saved != null) {
        if (saved == null || exhaustedSheet) return@LaunchedEffect
        // The heads-up is information for everyone, including a build with no plans to sell.
        val level = UsageWarning.next(usage, saved.usageWarned) ?: return@LaunchedEffect
        prefsManager.markUsageWarned(UsageWarning.tag(usage, level))
        Analytics.track(if (level == PaywallTrigger.USAGE_EXHAUSTED) Events.USAGE_LIMIT_REACHED else Events.USAGE_WARNING, "plan" to usage.plan)
        // Nearly used shows nothing here: the usage meter carries it.
        if (level == PaywallTrigger.USAGE_EXHAUSTED) exhaustedSheet = true
    }
    if (exhaustedSheet) {
        val choices = allowanceChoices(plansAvailable = billing.configured, phoneAvailable = onSetUpPhone != null && setup?.offlineReady == false)
        AllowanceSheet(
            usage = usage,
            // When the phone is ready it has already taken over; say so instead of offering to set it up.
            phoneLine = if (setup?.offlineReady == true) UsageWarning.phoneTakeoverLine(usage) else null,
            choices = choices,
            onChoose = { choice ->
                exhaustedSheet = false
                when (choice) {
                    AllowanceChoice.GET_PRO -> allowanceChoicePaywall(choice)?.let(onOpenPlans)
                    AllowanceChoice.NOTES_ON_PHONE -> onSetUpPhone?.invoke()
                    AllowanceChoice.WAIT -> Unit
                }
            },
            onDismiss = { exhaustedSheet = false }
        )
    }
}

/**
 * The sheet when this month's cloud allowance is used up: the real usage, a full bar, when it resets if known, and
 * the ways on as radio cards. Waiting is always there, so the person always has a free way forward.
 */
@Composable
fun AllowanceSheet(usage: UsageState, choices: List<AllowanceChoice>, onChoose: (AllowanceChoice) -> Unit, onDismiss: () -> Unit, phoneLine: String? = null) {
    var selected by remember(choices) { mutableStateOf(choices.first()) }
    val resetLine = resetDateLabel(usage.periodEndMs)?.let { stringResource(R.string.moment_allowance_resets, it) }
    PaywallSheet(title = stringResource(R.string.moment_allowance_title), onDismiss = onDismiss) {
        val summary = usage.summary()
        if (summary.isNotEmpty()) Text(summary, style = MM.type.secondary, color = MM.colors.inkSecondary)
        LinearProgressIndicator(
            progress = { 1f },
            color = MM.colors.warning,
            trackColor = MM.colors.track,
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
        )
        resetLine?.let { Text(it, style = MM.type.caption, color = MM.colors.inkMuted) }
        phoneLine?.let { Text(it, style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.testTag("allowance_phone_line")) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEach { choice ->
                val on = choice == selected
                val title = stringResource(
                    when (choice) {
                        AllowanceChoice.GET_PRO -> R.string.moment_allowance_get_pro
                        AllowanceChoice.NOTES_ON_PHONE -> R.string.moment_allowance_phone
                        AllowanceChoice.WAIT -> R.string.moment_allowance_wait
                    }
                )
                val sub = stringResource(
                    when (choice) {
                        AllowanceChoice.GET_PRO -> R.string.moment_allowance_get_pro_sub
                        AllowanceChoice.NOTES_ON_PHONE -> R.string.moment_allowance_phone_sub
                        AllowanceChoice.WAIT -> R.string.moment_allowance_wait_sub
                    }
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(BorderStroke(2.dp, if (on) PaywallColors.Accent else MM.colors.line), RoundedCornerShape(18.dp))
                        .selectable(selected = on, onClick = { selected = choice }, role = Role.RadioButton)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("allowance_choice_${choice.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RadioButton(selected = on, onClick = null)
                    Column {
                        Text(title, style = MM.type.bodyStrong, color = MM.colors.ink)
                        Text(sub, style = MM.type.caption, color = MM.colors.inkMuted)
                    }
                }
            }
        }
        val cta = stringResource(
            when (selected) {
                AllowanceChoice.GET_PRO -> R.string.moment_allowance_get_pro
                AllowanceChoice.NOTES_ON_PHONE -> R.string.moment_allowance_phone
                AllowanceChoice.WAIT -> R.string.moment_allowance_wait
            }
        )
        PaywallSheetPrimary(cta, onClick = { onChoose(selected) }, modifier = Modifier.testTag("allowance_continue"))
    }
}

/** "1 January" for the day the allowance resets, or null when the service did not say. */
internal fun resetDateLabel(periodEndMs: Long, locale: Locale = Locale.getDefault()): String? {
    if (periodEndMs <= 0L) return null
    return SimpleDateFormat("d MMMM", locale).format(Date(periodEndMs))
}
