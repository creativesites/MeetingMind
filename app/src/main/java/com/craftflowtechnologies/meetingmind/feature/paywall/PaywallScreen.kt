package com.craftflowtechnologies.meetingmind.feature.paywall

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.BuildConfig
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.billing.Entitlements
import com.craftflowtechnologies.meetingmind.core.billing.OfferKind
import com.craftflowtechnologies.meetingmind.core.billing.PaywallFeature
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.billing.Plan
import com.craftflowtechnologies.meetingmind.core.billing.PlanOffer
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.ui.AppIconTile
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.feature.onboarding.AlwaysLight
import com.craftflowtechnologies.meetingmind.feature.onboarding.ChoiceMark
import com.craftflowtechnologies.meetingmind.feature.onboarding.GlowButton
import com.craftflowtechnologies.meetingmind.feature.onboarding.LightBackdrop
import com.craftflowtechnologies.meetingmind.feature.onboarding.choiceCard
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors

internal fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/** The sky's height on a normal phone, and on a short one (360 x 780 dp), where the plans scroll further down. */
@Composable
internal fun skyHeight(): Dp = if (LocalConfiguration.current.screenHeightDp < 800) 312.dp else 340.dp

/** How far the sheet slides up over the foot of the sky. */
internal val SheetOverlap: Dp = 22.dp

/**
 * The paywall (design/paywall). A dusk sky with the person's own skyline, their real counts in one line, and three
 * outcome rows for their space; then two plans, the trial path when the yearly plan has one, and one pinned button with
 * its terms. With a [feature], the feature moment comes first: a preview from the person's own recordings, then "See plans".
 * Closing once, after the plans were looked at, offers the exit sheet. Once paid, the Welcome page replaces the plans.
 * Prices, periods, trial lengths and savings all come from the store's offers.
 */
@Composable
fun PaywallScreen(
    trigger: PaywallTrigger,
    onClose: () -> Unit,
    feature: PaywallFeature? = null,
    vm: PaywallViewModel = viewModel()
) {
    AlwaysLight { PaywallContent(trigger, onClose, feature, vm) }
}

@Composable
private fun PaywallContent(trigger: PaywallTrigger, onClose: () -> Unit, feature: PaywallFeature?, vm: PaywallViewModel) {
    val state by vm.state.collectAsState()
    val owned by vm.entitlements.collectAsState()
    val activity = LocalContext.current.findActivity()
    /** Set once the person has looked at or touched the plans: only then is the exit sheet offered on leaving. */
    var engaged by rememberSaveable { mutableStateOf(false) }
    var exitShown by rememberSaveable { mutableStateOf(false) }
    var exitOpen by rememberSaveable { mutableStateOf(false) }
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var redeemOpen by rememberSaveable { mutableStateOf(false) }
    var plansRevealed by rememberSaveable { mutableStateOf(feature == null) }

    // Nothing to sell in this build: say so plainly instead of a page that cannot complete.
    if (!vm.configured) {
        PaywallUnavailable(onClose = { vm.dismissed(); onClose() })
        return
    }

    LaunchedEffect(Unit) { vm.shown(trigger, feature) }

    fun leave() { vm.dismissed(); onClose() }

    fun close() {
        // Once paid, there is nothing to offer: the Welcome page's own button leaves.
        if (state.purchased) { onClose(); return }
        // Only once, and only after the plans were looked at: offer the exit sheet to someone leaving a yearly plan.
        val exit = PaywallCopy.exitOffer(state.offers)
        if (engaged && !exitShown && exit != null && state.selected?.isYearly == true) {
            exitShown = true; exitOpen = true; vm.exitSheetShown()
        } else {
            leave()
        }
    }
    BackHandler {
        when {
            redeemOpen -> redeemOpen = false
            moreOpen -> moreOpen = false
            exitOpen -> { exitOpen = false; leave() }
            else -> close()
        }
    }

    Box(Modifier.fillMaxSize().testTag("paywall")) {
        when {
            state.purchased -> PaywallWelcome(state, owned, onDone = onClose)
            !plansRevealed && feature != null -> FeatureMoment(
                feature = feature,
                proof = state.proof,
                onSeePlans = { plansRevealed = true },
                onNotNow = { leave() }
            )
            else -> MainPlans(
                state = state,
                owned = owned,
                activity = activity,
                vm = vm,
                onClose = ::close,
                onEngaged = { engaged = true },
                onMore = { moreOpen = true },
                onRedeem = { redeemOpen = true }
            )
        }

        if (!state.purchased) {
            // Closing is always one tap, drawn over the sky from the first frame.
            IconButton(
                onClick = { if (!plansRevealed && feature != null) leave() else close() },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().testTag("paywall_close")
            ) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = PaywallColors.OnSky)
            }
        }

        if (moreOpen) {
            MorePlansSheet(
                state = state,
                vm = vm,
                onDismiss = { moreOpen = false },
                onPicked = { engaged = true; moreOpen = false }
            )
        }
        if (redeemOpen) {
            RedeemCodeSheet(
                owned = owned,
                canOpenStore = activity != null,
                supportId = androidx.compose.runtime.remember { vm.supportId() },
                onOpenPlay = { code ->
                    redeemOpen = false
                    vm.redeemCode(activity, code)
                },
                onAlreadyRedeemed = {
                    redeemOpen = false
                    vm.restore()
                },
                onDismiss = { redeemOpen = false }
            )
        }
        val exit = PaywallCopy.exitOffer(state.offers)
        if (exitOpen && exit != null) {
            ExitSheet(
                exit = exit,
                canBuy = activity != null,
                onStart = {
                    exitOpen = false
                    vm.select(exit.offer.id)
                    activity?.let(vm::buy)
                },
                onKeep = { exitOpen = false; leave() }
            )
        }
    }
}

/** The main page: sky and sheet in one scroll, the one button pinned under them. */
@Composable
private fun MainPlans(
    state: PaywallUiState,
    owned: Entitlements,
    activity: Activity?,
    vm: PaywallViewModel,
    onClose: () -> Unit,
    onEngaged: () -> Unit,
    onMore: () -> Unit,
    onRedeem: () -> Unit
) {
    val c = MM.colors
    val scroll = rememberScrollState()
    val canRedeem = vm.configured && !vm.isTestStore && owned.ownedKind != OfferKind.LIFETIME
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            PaywallSkyBlock(state)
            Column(
                Modifier.offset(y = -SheetOverlap).fillMaxWidth()
                    .clip(MM.radius.sheet).background(c.background)
                    .padding(horizontal = MM.space.l).padding(top = MM.space.l, bottom = MM.space.l)
            ) {
                OutcomeRows(state.outcome.rows)
                PlansBlock(state, owned, onSelect = { id -> onEngaged(); vm.select(id) })
                TextAction(
                    stringResource(R.string.paywall_more_plans),
                    onClick = onMore,
                    modifier = Modifier.align(Alignment.CenterHorizontally).testTag("paywall_view_all")
                )
                state.selected?.let { offer ->
                    if (PaywallCopy.trialDays(offer) != null) TrialSteps(offer)
                }
                if (canRedeem) RedeemCodeCard(owned = owned, onClick = onRedeem)
            }
        }
        PinnedFooter(state, owned, activity, vm, canRedeem = canRedeem, onRedeem = onRedeem, onClose = onClose)
    }
}

/** Calm card for promo and lifetime gift codes; shown to free users and non-lifetime subscribers. */
@Composable
private fun RedeemCodeCard(owned: Entitlements, onClick: () -> Unit) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().padding(top = MM.space.m)
            .clip(MM.radius.card).background(c.surface)
            .border(MMSize.hairline, c.lineSoft, MM.radius.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MM.space.m, vertical = MM.space.m)
            .testTag("paywall_redeem_card"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(38.dp).clip(MM.radius.small).background(PaywallColors.WarmSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = PaywallColors.Warm, modifier = Modifier.size(MMSize.iconSmall))
        }
        Spacer(Modifier.width(MM.space.m))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.paywall_redeem_card_title), style = MM.type.bodyStrong, color = c.ink)
            Text(
                stringResource(if (owned.isPaid) R.string.paywall_redeem_card_sub_upgrade else R.string.paywall_redeem_card_sub_free),
                style = MM.type.caption, color = c.inkSecondary,
                modifier = Modifier.padding(top = 1.dp)
            )
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(MMSize.iconSmall))
    }
}

/** The sky: Zuri and the brand, the outcome headline, and the proof line from the person's own counts. */
@Composable
private fun PaywallSkyBlock(state: PaywallUiState) {
    val heights = PaywallProof.towerHeightsDp(state.proof.durationsMs)
    PaywallSky(heights, dawn = false, height = skyHeight()) {
        Column(
            Modifier.fillMaxWidth().statusBarsPadding()
                .padding(start = MM.space.xl, end = MM.space.xl, top = MM.space.l)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZuriSlot(page = CompanionPage.HOME, size = 46.dp)
                Spacer(Modifier.width(MM.space.s))
                Text(
                    stringResource(R.string.paywall_brand).uppercase(),
                    style = MM.type.overline, color = PaywallColors.OnSkySoft
                )
            }
            Text(
                state.outcome.headline,
                style = MM.type.display, color = PaywallColors.OnSky,
                modifier = Modifier.padding(top = MM.space.m).testTag("paywall_headline")
            )
            Text(
                PaywallProof.proofLine(state.spaces, state.proof),
                style = MM.type.body, color = PaywallColors.OnSkySoft,
                modifier = Modifier.padding(top = MM.space.s).testTag("paywall_proof")
            )
        }
    }
}

/** The three outcomes for the person's space: the paid thing, in one line each. */
@Composable
private fun OutcomeRows(rows: List<OutcomeRow>) {
    val c = MM.colors
    val tints = listOf(
        PaywallColors.AccentSoft to PaywallColors.AccentInk,
        PaywallColors.WarmSoft to PaywallColors.Warm,
        PaywallColors.SaveSoft to PaywallColors.Save
    )
    Column(Modifier.fillMaxWidth().padding(top = MM.space.xs), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        rows.forEachIndexed { i, row ->
            val (tint, ink) = tints[i % tints.size]
            Row(Modifier.fillMaxWidth().testTag("paywall_outcome_$i"), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(MM.radius.small).background(tint), contentAlignment = Alignment.Center) {
                    Icon(row.icon.vector(), contentDescription = null, tint = ink, modifier = Modifier.size(MMSize.iconSmall))
                }
                Spacer(Modifier.width(MM.space.m))
                Column(Modifier.weight(1f)) {
                    Text(row.title, style = MM.type.bodyStrong, color = c.ink)
                    Text(row.sub, style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = 1.dp))
                }
            }
        }
    }
}

internal fun OutcomeIcon.vector(): ImageVector = when (this) {
    OutcomeIcon.INSIGHTS -> Icons.Filled.Insights
    OutcomeIcon.BOLT -> Icons.Filled.Bolt
    OutcomeIcon.HUB -> Icons.Filled.Hub
    OutcomeIcon.CALENDAR -> Icons.Filled.CalendarMonth
    OutcomeIcon.DESCRIPTION -> Icons.Filled.Description
    OutcomeIcon.LAYERS -> Icons.Filled.Layers
    OutcomeIcon.GROUP -> Icons.Filled.Group
    OutcomeIcon.CLOUD -> Icons.Filled.CloudQueue
    OutcomeIcon.CHECK -> Icons.Filled.Check
}

/** The two plans side by side: yearly (with its saving) and monthly. Only the store's individual Pro offers. */
@Composable
private fun PlansBlock(state: PaywallUiState, owned: Entitlements, onSelect: (String) -> Unit) {
    val c = MM.colors
    Text(
        stringResource(R.string.paywall_choose_plan),
        style = MM.type.heading, color = c.ink,
        modifier = Modifier.padding(top = MM.space.l, bottom = MM.space.s)
    )
    val pro = state.offers.filter { it.plan == Plan.PRO }
    val yearly = pro.firstOrNull { it.isYearly }
    val monthly = pro.firstOrNull { it.kind == OfferKind.MONTHLY }
    when {
        state.loading -> Box(Modifier.fillMaxWidth().padding(MM.space.xl), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = c.accent)
        }
        state.offers.isEmpty() -> Text(PaywallCopy.plansUnavailableLine(configured = true), style = MM.type.body, color = c.inkSecondary)
        else -> Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            yearly?.let { offer ->
                val saving = monthly?.let { PaywallCopy.yearlySavingPercent(offer.priceText, it.priceText) }
                PlanCard(
                    Modifier.weight(1f), offer,
                    name = stringResource(R.string.paywall_card_yearly),
                    big = PaywallCopy.perMonth(offer.priceText)?.let { stringResource(R.string.paywall_price_per_mo, it) }
                        ?: stringResource(R.string.paywall_price_per_period, offer.priceText, offer.period),
                    badge = if (owns(owned, offer)) stringResource(R.string.paywall_your_plan) else saving?.let { stringResource(R.string.paywall_save_percent, it) },
                    small = PaywallCopy.planCardLine(offer),
                    selected = offer.id == state.selectedId,
                    onClick = { onSelect(offer.id) }
                )
            }
            monthly?.let { offer ->
                PlanCard(
                    Modifier.weight(1f), offer,
                    name = stringResource(R.string.paywall_card_monthly),
                    big = stringResource(R.string.paywall_price_per_mo, offer.priceText),
                    badge = if (owns(owned, offer)) stringResource(R.string.paywall_your_plan) else null,
                    small = PaywallCopy.planCardLine(offer),
                    selected = offer.id == state.selectedId,
                    onClick = { onSelect(offer.id) }
                )
            }
        }
    }
    // Someone who already pays sees the step up to Lifetime here too, not only under "View all plans".
    val lifetime = pro.firstOrNull { it.isLifetime }?.takeIf { owned.isPaid && it.isUpgradeFor(owned) }
    if (!state.loading && lifetime != null) {
        PlanCard(
            Modifier.fillMaxWidth().padding(top = MM.space.s), lifetime,
            name = stringResource(R.string.paywall_card_lifetime),
            big = lifetime.priceText,
            badge = stringResource(R.string.paywall_pay_once),
            small = stringResource(R.string.paywall_lifetime_line),
            selected = lifetime.id == state.selectedId,
            onClick = { onSelect(lifetime.id) }
        )
    }
}

/** True when [offer] is the product the person pays for now. */
private fun owns(owned: Entitlements, offer: PlanOffer): Boolean = owned.isPaid && owned.plan == offer.plan && owned.ownedKind == offer.kind

/** One plan card. [badge] is the saving pill; it is only passed when the store's prices show a saving. */
@Composable
private fun PlanCard(
    modifier: Modifier,
    offer: PlanOffer,
    name: String,
    big: String,
    badge: String?,
    small: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = MM.colors
    val shape = MM.radius.card
    // The saving pill straddles the card's top edge: the card starts half a pill below the top of this box.
    Box(modifier) {
        Column(
            Modifier.padding(top = if (badge != null) MM.space.m else 0.dp).fillMaxWidth()
                .choiceCard(c, shape, selected, MM.elevation.floating)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = MM.space.m)
                .padding(top = if (badge != null) MM.space.l else MM.space.m, bottom = MM.space.m)
                .testTag("plan_${offer.id}")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MM.type.heading, color = c.ink, modifier = Modifier.weight(1f))
                ChoiceMark(selected)
            }
            Text(big, style = MM.type.heading, color = c.ink, modifier = Modifier.padding(top = MM.space.s))
            Text(small, style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = 2.dp))
        }
        badge?.let {
            Text(
                it,
                style = MM.type.overline, color = PaywallColors.OnSky,
                modifier = Modifier.offset(x = MM.space.m)
                    .clip(MM.radius.pill).background(PaywallColors.Save)
                    .padding(horizontal = MM.space.s, vertical = MM.space.xs)
                    .testTag("plan_badge_${offer.id}")
            )
        }
    }
}

/**
 * The trial as a path, on one line and expandable, next to the button: nobody is surprised by the charge. Shown only
 * when the selected plan has a trial in the store's offer.
 */
@Composable
private fun TrialSteps(offer: PlanOffer) {
    val c = MM.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val line = PaywallCopy.trialPathLine(offer) ?: return
    Column(
        Modifier.fillMaxWidth().padding(top = MM.space.s).clip(MM.radius.card).background(c.surface)
            .border(MMSize.hairline, c.lineSoft, MM.radius.card).padding(MM.space.m)
            .testTag("paywall_trial_path")
    ) {
        Text(line, style = MM.type.caption, color = c.inkSecondary)
        TextAction(
            stringResource(if (open) R.string.paywall_trial_hide else R.string.paywall_trial_how),
            onClick = { open = !open },
            modifier = Modifier.testTag("paywall_trial_toggle")
        )
        AnimatedVisibility(visible = open, enter = fadeIn(MM.motion.standard()), exit = fadeOut(MM.motion.quick())) {
            Column(Modifier.fillMaxWidth().padding(top = MM.space.xs)) {
                PaywallCopy.trialPath(offer).forEach { (whenText, what) ->
                    Row(Modifier.padding(vertical = MM.space.xs)) {
                        Text(whenText, style = MM.type.caption, color = c.accent, modifier = Modifier.width(72.dp).padding(end = MM.space.s))
                        Text(what, style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Pinned: the one button, what it commits to, and the ways out. The surface runs under the navigation bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinnedFooter(
    state: PaywallUiState,
    owned: Entitlements,
    activity: Activity?,
    vm: PaywallViewModel,
    canRedeem: Boolean,
    onRedeem: () -> Unit,
    onClose: () -> Unit
) {
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { vm.returnedFromRedeem() }
    val c = MM.colors
    Box(Modifier.fillMaxWidth().height(MMSize.hairline).background(c.lineSoft))
    Column(
        Modifier.fillMaxWidth().background(c.background).navigationBarsPadding().imePadding()
            .padding(horizontal = MM.space.l).padding(top = MM.space.m, bottom = MM.space.xs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        state.message?.let {
            Text(it, style = MM.type.secondary, color = c.inkSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = MM.space.s).testTag("paywall_message"))
        }
        if (owned.isPaid) {
            Text(stringResource(R.string.paywall_current_plan, owned.plan.label), style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.padding(bottom = MM.space.s).testTag("paywall_current_plan"))
        }
        val cta = PaywallCopy.cta(owned, state.selected, state.busy, state.pending)
        GlowButton(
            cta.label,
            "paywall_buy",
            Modifier.fillMaxWidth(),
            enabled = cta.enabled && (cta.kind != PaywallCtaKind.BUY || activity != null),
            showArrow = false
        ) {
            when (cta.kind) {
                PaywallCtaKind.MANAGE -> manageSubscription(activity)
                PaywallCtaKind.RETRY -> vm.retryPending()
                PaywallCtaKind.BUY -> activity?.let(vm::buy)
                PaywallCtaKind.UNAVAILABLE -> Unit
            }
        }
        val selected = state.selected
        val terms = when {
            cta.kind != PaywallCtaKind.BUY || selected == null -> null
            owned.isPaid -> PaywallCopy.upgradeTermsLine(selected)
            else -> PaywallCopy.termsLine(selected)
        }
        Text(
            terms ?: stringResource(R.string.paywall_change_any_time),
            style = MM.type.caption, color = c.inkMuted, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = MM.space.s, start = MM.space.xs, end = MM.space.xs).testTag("paywall_terms_line")
        )
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            SmallLink(stringResource(R.string.paywall_continue_free), "paywall_continue_free") { onClose() }
            // In a debug build with the stand-in store, a long press on Restore returns it to the free plan,
            // so the plans themselves carry nothing that says "test".
            SmallLink(stringResource(R.string.paywall_restore), "paywall_restore", onLongClick = if (vm.isTestStore) ({ vm.resetTestStore() }) else null) { vm.restore() }
            if (owned.isPaid) SmallLink(stringResource(R.string.paywall_manage), "paywall_manage") { manageSubscription(activity) }
            // Promo and lifetime codes are redeemed in Google Play; shown to free users and non-lifetime subscribers.
            if (canRedeem) SmallLink(stringResource(R.string.paywall_redeem_code), "paywall_redeem_code", onClick = onRedeem)
            // Google Play requires these for subscriptions; they appear once the URLs are configured.
            if (BuildConfig.TERMS_OF_USE_URL.isNotBlank()) SmallLink(stringResource(R.string.paywall_terms), "paywall_terms") { openLink(activity, BuildConfig.TERMS_OF_USE_URL) }
            if (BuildConfig.PRIVACY_POLICY_URL.isNotBlank()) SmallLink(stringResource(R.string.paywall_privacy), "paywall_privacy") { openLink(activity, BuildConfig.PRIVACY_POLICY_URL) }
        }
    }
}

internal fun openLink(activity: Activity?, url: String) {
    runCatching { activity?.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

internal fun manageSubscription(activity: Activity?) {
    runCatching { activity?.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/account/subscriptions"))) }
}

/** The honest end of the road when billing is off in this build: no prices, no false network blame. */
@Composable
private fun PaywallUnavailable(onClose: () -> Unit) {
    val c = MM.colors
    Box(Modifier.fillMaxSize().testTag("paywall"), contentAlignment = Alignment.Center) {
        LightBackdrop()
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().navigationBarsPadding().padding(horizontal = MM.space.xxl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppIconTile(size = 84.dp)
            Text(
                stringResource(R.string.paywall_unavailable_title),
                style = MM.type.display, color = c.ink, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = MM.space.xl).testTag("paywall_unavailable")
            )
            Text(
                stringResource(R.string.paywall_unavailable_body),
                style = MM.type.body, color = c.inkSecondary, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = MM.space.m)
            )
            TextAction(stringResource(R.string.paywall_unavailable_continue), onClick = onClose, modifier = Modifier.padding(top = MM.space.xl).testTag("paywall_close"))
        }
    }
}

/** A quiet link under the button, with a full 48 dp touch target. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun SmallLink(label: String, tag: String, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = MM.colors
    Box(
        Modifier.heightIn(min = MMSize.minTouch).clip(MM.radius.small).combinedClickable(role = Role.Button, onLongClick = onLongClick, onClick = onClick)
            .padding(horizontal = MM.space.s).testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MM.type.caption, color = c.inkSecondary)
    }
}
