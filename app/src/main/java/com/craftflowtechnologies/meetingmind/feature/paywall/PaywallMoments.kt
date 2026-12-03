package com.craftflowtechnologies.meetingmind.feature.paywall

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.BuildConfig
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.billing.Billing
import com.craftflowtechnologies.meetingmind.core.billing.Capability
import com.craftflowtechnologies.meetingmind.core.billing.OfferKind
import com.craftflowtechnologies.meetingmind.core.billing.PaywallPolicy
import com.craftflowtechnologies.meetingmind.core.billing.PaywallState
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.billing.PlanOffer
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.ui.AppIconTile
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.feature.onboarding.AlwaysLight
import com.craftflowtechnologies.meetingmind.feature.onboarding.ChoiceMark
import com.craftflowtechnologies.meetingmind.feature.onboarding.CompanionHalo
import com.craftflowtechnologies.meetingmind.feature.onboarding.GlowButton
import com.craftflowtechnologies.meetingmind.feature.onboarding.IconTile
import com.craftflowtechnologies.meetingmind.feature.onboarding.LightBackdrop
import com.craftflowtechnologies.meetingmind.feature.onboarding.choiceCard
import com.craftflowtechnologies.meetingmind.ui.theme.Brand
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** A short, dismissible explanation in front of a paid feature or a limit. "Not now" just closes it. */
@Composable
fun UpgradeDialog(title: String, body: String, onSeePlans: () -> Unit, onNotNow: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNotNow,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onSeePlans, modifier = Modifier.testTag("upgrade_see_plans")) { Text(stringResource(R.string.paywall_upgrade_see_plans)) } },
        dismissButton = { TextButton(onClick = onNotNow, modifier = Modifier.testTag("upgrade_not_now")) { Text(stringResource(R.string.paywall_upgrade_not_now)) } }
    )
}

/**
 * The first-result offer: after a real recording has become notes (never after the sample), once,
 * and never more than weekly. It explains the plans and lets the person walk straight on.
 */
@Composable
fun PostResultOfferHost(onResultScreen: Boolean, onOpenPlans: (PaywallTrigger) -> Unit, meetingId: String? = null) {
    val context = LocalContext.current
    val prefsManager = remember { UserPreferencesManager(context) }
    val prefs by prefsManager.preferencesFlow.collectAsState(initial = null)
    val billing = Billing.gateway
    val owned by billing.entitlements.collectAsState()
    val tierMode by com.craftflowtechnologies.meetingmind.core.billing.TieringModeStore.mode.collectAsState()
    var show by remember { mutableStateOf(false) }
    val saved = prefs

    LaunchedEffect(onResultScreen, meetingId, saved?.firstResultOfferShown, tierMode) {
        com.craftflowtechnologies.meetingmind.core.billing.TieringModeStore.current(context)
        if (!onResultScreen || meetingId == null) { show = false; return@LaunchedEffect }
        if (saved == null || show) return@LaunchedEffect
        // Never over Zuri's moment: wait for the First Keep to finish, then let them read their notes.
        com.craftflowtechnologies.meetingmind.feature.moments.MomentOverlay.showing.first { !it }
        delay(2500)
        if (com.craftflowtechnologies.meetingmind.feature.moments.MomentOverlay.showing.value) return@LaunchedEffect
        // Only after a real recording that became notes: never a failed, partial, silent or still-processing one.
        val outcome = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.craftflowtechnologies.meetingmind.feature.moments.readNoteFacts(context, meetingId)?.outcome }.getOrNull()
        }
        val succeeded = outcome == com.craftflowtechnologies.meetingmind.core.companion.moment.NoteOutcome.COMPLETE ||
            outcome == com.craftflowtechnologies.meetingmind.core.companion.moment.NoteOutcome.AI_FALLBACK
        if (!succeeded) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val state = PaywallState(saved.paywallLastShownAt, saved.paywallDismissals, saved.firstResultOfferShown)
        if (PaywallPolicy.shouldShow(PaywallTrigger.FIRST_RESULT, billing, owned.effective(now), state, now, tierMode)) {
            runCatching { prefsManager.markPaywallShown(now, firstResult = true) }
            // PAYWALL_VIEWED is tracked once, by PaywallViewModel when the paywall itself opens.
            show = true
        }
    }
    if (show) UpgradeDialog(
        title = androidx.compose.ui.res.stringResource(com.craftflowtechnologies.meetingmind.R.string.first_result_offer_title),
        body = androidx.compose.ui.res.stringResource(com.craftflowtechnologies.meetingmind.R.string.first_result_offer_body),
        onSeePlans = { show = false; onOpenPlans(PaywallTrigger.FIRST_RESULT) },
        onNotNow = { show = false; com.craftflowtechnologies.meetingmind.core.analytics.Analytics.track(com.craftflowtechnologies.meetingmind.core.analytics.Events.PAYWALL_DISMISSED, "placement" to "first_result_sheet") }
    )
}
