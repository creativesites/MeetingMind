package com.craftflowtechnologies.meetingmind.feature.paywall

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.billing.Entitlements
import com.craftflowtechnologies.meetingmind.core.billing.PaywallFeature
import com.craftflowtechnologies.meetingmind.core.billing.TrialStatus
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.feature.onboarding.ChoiceMark
import com.craftflowtechnologies.meetingmind.feature.onboarding.GlowButton
import com.craftflowtechnologies.meetingmind.feature.onboarding.choiceCard
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** A date as the phone shows dates, for the trial end and the renewal on the Welcome page. */
private fun longDate(ms: Long): String = DateFormat.getDateInstance(DateFormat.LONG, Locale.getDefault()).format(Date(ms))

/**
 * The feature moment: the Pro feature the person reached for, in one honest sentence, with a preview built from their own
 * recordings (their latest titles) when there are any, and a plain sentence when there are none. "See plans" reveals the
 * main page; "Not now" closes.
 */
@Composable
internal fun FeatureMoment(
    feature: PaywallFeature,
    proof: ProofCounts,
    onSeePlans: () -> Unit,
    onNotNow: () -> Unit
) {
    val c = MM.colors
    val copy = PaywallCopy.featureCopy(feature)
    Column(Modifier.fillMaxSize().testTag("paywall_feature")) {
        PaywallSky(PaywallProof.towerHeightsDp(proof.durationsMs), dawn = false, height = 230.dp) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = MM.space.xl, top = MM.space.l),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZuriSlot(page = CompanionPage.HOME, size = 46.dp)
                Spacer(Modifier.width(MM.space.s))
                Text(stringResource(R.string.paywall_brand).uppercase(), style = MM.type.overline, color = PaywallColors.OnSkySoft)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().offset(y = -SheetOverlap)
                .clip(MM.radius.sheet).background(c.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MM.space.xl).padding(top = MM.space.l, bottom = MM.space.l)
        ) {
            Text(copy.title, style = MM.type.display, color = c.ink, modifier = Modifier.testTag("paywall_feature_title"))
            Text(copy.body, style = MM.type.body, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.s))
            FeaturePreview(copy.previewHead, proof.recent)
            Spacer(Modifier.height(MM.space.xl))
            GlowButton(
                stringResource(R.string.paywall_feature_see_plans),
                "paywall_feature_see_plans",
                Modifier.fillMaxWidth(),
                showArrow = false,
                onClick = onSeePlans
            )
            TextAction(
                stringResource(R.string.paywall_feature_not_now),
                onClick = onNotNow,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = MM.space.s).testTag("paywall_feature_not_now")
            )
        }
    }
}

/** The live-looking preview: the person's latest recordings. With none, a plain sentence, never invented items. */
@Composable
private fun FeaturePreview(head: String, recent: List<RecentRecording>) {
    val c = MM.colors
    val dots = listOf(PaywallColors.Accent, PaywallColors.AccentDeep, PaywallColors.Save, PaywallColors.Warm)
    Column(
        Modifier.fillMaxWidth().padding(top = MM.space.l).clip(MM.radius.card).background(c.surface)
            .border(MMSize.hairline, c.line, MM.radius.card).padding(MM.space.m)
            .testTag("paywall_feature_preview")
    ) {
        if (recent.isEmpty()) {
            Text(stringResource(R.string.paywall_feature_preview_plain), style = MM.type.secondary, color = c.inkSecondary)
        } else {
            Text(head, style = MM.type.caption, color = c.inkMuted)
            recent.forEachIndexed { i, rec ->
                Row(Modifier.fillMaxWidth().padding(vertical = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(MM.radius.pill).background(dots[i % dots.size]))
                    Spacer(Modifier.width(MM.space.s))
                    Text(
                        rec.title, style = MM.type.bodyStrong, color = c.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        stringResource(R.string.paywall_feature_preview_min, (rec.durationMs / 60_000L).coerceAtLeast(1L).toInt()),
                        style = MM.type.caption, color = c.inkMuted
                    )
                }
            }
        }
    }
}

/**
 * Every plan, from the store's offers only: Pro, Pro with the person's own key, Church (in the chosen billing period) and
 * Lifetime. Continuing selects the plan and returns to the main page, where the one button buys it.
 */
@Composable
internal fun MorePlansSheet(
    state: PaywallUiState,
    vm: PaywallViewModel,
    onDismiss: () -> Unit,
    onPicked: () -> Unit
) {
    val c = MM.colors
    var yearly by rememberSaveable { mutableStateOf(state.selected?.isYearly ?: true) }
    val rows = PaywallCopy.morePlanRows(state.offers, yearly)
    var pickedName by rememberSaveable {
        mutableStateOf(
            state.selected?.let { sel -> PaywallCopy.morePlanRows(state.offers, sel.isYearly).firstOrNull { it.offer.id == sel.id }?.name }
                ?: "MeetingMind Pro"
        )
    }
    val picked = rows.firstOrNull { it.name == pickedName } ?: rows.firstOrNull()

    Box(Modifier.fillMaxSize().testTag("paywall_more_plans_sheet")) {
        Box(Modifier.fillMaxSize().background(PaywallColors.Scrim).clickable(onClick = onDismiss))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(MM.radius.sheet).background(c.background)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MM.space.xl).padding(top = MM.space.s, bottom = MM.space.l)
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).clip(MM.radius.pill).background(c.line))
            Row(Modifier.fillMaxWidth().padding(top = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.paywall_all_plans), style = MM.type.title, color = c.ink, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("paywall_more_close")) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = c.inkSecondary)
                }
            }
            // Yearly or monthly: the same plans, priced for the period chosen.
            Row(
                Modifier.fillMaxWidth().padding(top = MM.space.s).clip(MM.radius.small).background(c.surfaceSunk)
                    .padding(MM.space.xs).selectableGroup()
            ) {
                listOf(true to R.string.paywall_card_yearly, false to R.string.paywall_card_monthly).forEach { (isYearly, label) ->
                    val on = yearly == isYearly
                    Box(
                        Modifier.weight(1f).heightIn(min = MMSize.minTouch).clip(MM.radius.small)
                            .background(if (on) c.surface else c.surfaceSunk)
                            .selectable(selected = on, role = Role.RadioButton, onClick = { yearly = isYearly })
                            .testTag(if (isYearly) "paywall_more_yearly" else "paywall_more_monthly"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(label), style = MM.type.bodyStrong, color = if (on) c.ink else c.inkSecondary)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = MM.space.m).selectableGroup(), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                rows.forEach { row ->
                    val on = picked?.name == row.name
                    val per = if (row.offer.isLifetime) stringResource(R.string.paywall_row_once) else stringResource(R.string.paywall_row_per, row.offer.period)
                    Row(
                        Modifier.fillMaxWidth()
                            .choiceCard(c, MM.radius.card, on, MM.elevation.floating)
                            .selectable(selected = on, role = Role.RadioButton, onClick = { pickedName = row.name })
                            .padding(horizontal = MM.space.m, vertical = MM.space.m)
                            .testTag("more_${row.offer.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChoiceMark(on)
                        Spacer(Modifier.width(MM.space.m))
                        Column(Modifier.weight(1f)) {
                            Text(row.name, style = MM.type.bodyStrong, color = c.ink)
                            Text(row.who, style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = 2.dp))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(row.offer.priceText, style = MM.type.heading, color = c.ink)
                            Text(per, style = MM.type.caption, color = c.inkMuted)
                        }
                    }
                }
            }
            if (picked == null) {
                Text(PaywallCopy.plansUnavailableLine(configured = true), style = MM.type.body, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.m))
            } else {
                GlowButton(
                    stringResource(R.string.paywall_continue_with, picked.name),
                    "paywall_more_continue",
                    Modifier.fillMaxWidth().padding(top = MM.space.l),
                    showArrow = false
                ) {
                    vm.select(picked.offer.id)
                    onPicked()
                }
                Text(
                    PaywallCopy.termsLine(picked.offer),
                    style = MM.type.caption, color = c.inkMuted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = MM.space.s)
                )
            }
        }
    }
}

/**
 * Shown once, when someone leaves with a yearly plan selected: what stays free, and one offer to try Pro first (the trial
 * when the store has one, otherwise one month). The buttons are the same size; "Keep using free" is outlined.
 */
@Composable
internal fun ExitSheet(
    exit: ExitOffer,
    canBuy: Boolean,
    onStart: () -> Unit,
    onKeep: () -> Unit
) {
    val c = MM.colors
    Box(Modifier.fillMaxSize().testTag("paywall_exit")) {
        Box(Modifier.fillMaxSize().background(PaywallColors.Scrim).clickable(onClick = onKeep))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(MM.radius.sheet).background(c.background)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MM.space.xl).padding(top = MM.space.l, bottom = MM.space.l)
        ) {
            ZuriSlot(page = CompanionPage.HOME, size = 52.dp)
            Text(
                stringResource(R.string.paywall_exit_heading),
                style = MM.type.title, color = c.ink,
                modifier = Modifier.padding(top = MM.space.s)
            )
            PaywallCopy.freeOnExit.forEach { line ->
                Row(Modifier.fillMaxWidth().padding(top = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = c.success, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(MM.space.s))
                    Text(line, style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f))
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(top = MM.space.l).clip(MM.radius.card).background(c.surfaceSunk).padding(MM.space.m)
            ) {
                Text(PaywallCopy.exitTitle(exit), style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.testTag("paywall_exit_offer_title"))
                Text(PaywallCopy.exitSub(exit), style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = 2.dp))
            }
            GlowButton(
                PaywallCopy.exitButton(exit),
                "paywall_exit_start",
                Modifier.padding(top = MM.space.m).fillMaxWidth().height(56.dp),
                enabled = canBuy,
                showArrow = false,
                onClick = onStart
            )
            Box(
                Modifier.padding(top = MM.space.s).fillMaxWidth().height(56.dp)
                    .clip(MM.radius.pill).border(MMSize.hairline, c.line, MM.radius.pill)
                    .clickable(role = Role.Button, onClick = onKeep)
                    .testTag("paywall_exit_keep"),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.paywall_exit_keep_free), style = MM.type.bodyStrong, color = c.ink)
            }
            Text(
                PaywallCopy.exitFine(exit),
                style = MM.type.caption, color = c.inkMuted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = MM.space.s)
            )
        }
    }
}

/**
 * After a purchase: the same skyline at sunrise with the towers lit, where to start, one dark button back to the notes, and
 * the plan's status from the store (the trial end or the renewal, when it has one).
 */
@Composable
internal fun PaywallWelcome(state: PaywallUiState, owned: Entitlements, onDone: () -> Unit) {
    val c = MM.colors
    val now = System.currentTimeMillis()
    val trialEnd = TrialStatus.of(owned, now)?.endsAtMs
    val status = PaywallCopy.welcomeStatus(
        plan = owned.plan,
        offer = state.purchasedOffer,
        trialEndsText = trialEnd?.let(::longDate),
        renewsText = if (trialEnd == null) owned.expiresAtMs?.let(::longDate) else null
    )
    val animate = !com.craftflowtechnologies.meetingmind.core.ui.mm.glow.rememberGlowReducedMotion()
    // The plan as the AI service sees it: refreshed right after the purchase (PaywallViewModel.showPlanEverywhere).
    val usage by com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter.state.collectAsState()
    val unlocked = unlockedLines(
        outcomeRows = state.outcome.rows.map { it.title },
        audioLimitSeconds = usage.audioLimitSeconds.takeIf { usage.known && usage.plan != "free" }
    )
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().testTag("paywall_welcome")) {
        PaywallSky(PaywallProof.towerHeightsDp(state.proof.durationsMs), dawn = true, height = skyHeight()) {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = MM.space.xl, end = MM.space.xl, top = MM.space.l)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZuriSlot(page = CompanionPage.HOME, size = 46.dp)
                    Spacer(Modifier.width(MM.space.s))
                    ProSeal(stringResource(R.string.paywall_welcome_badge), animate = animate)
                }
                Text(
                    stringResource(R.string.paywall_welcome_title),
                    style = MM.type.display, color = PaywallColors.OnSky,
                    modifier = Modifier.padding(top = MM.space.m).testTag("paywall_welcome_title")
                )
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().offset(y = -SheetOverlap)
                .clip(MM.radius.sheet).background(c.background)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = MM.space.l).padding(top = MM.space.l, bottom = MM.space.l)
        ) {
            // What they bought and when it renews, first: no one should have to scroll to find it.
            Text(
                status,
                style = MM.type.caption, color = c.inkSecondary, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = MM.space.m).testTag("paywall_welcome_status")
            )
            if (state.replacedSubscription) CancelOldSubscriptionCard(Modifier.padding(bottom = MM.space.m))
            UnlockedList(unlocked, Modifier.padding(bottom = MM.space.m))
            Text("Where to start", style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.padding(bottom = MM.space.s))
            PaywallCopy.welcomeStarts(state.proof.recordings).forEachIndexed { i, card ->
                val (tint, ink) = when (i) {
                    0 -> PaywallColors.AccentSoft to PaywallColors.AccentInk
                    1 -> PaywallColors.WarmSoft to PaywallColors.Warm
                    else -> PaywallColors.SaveSoft to PaywallColors.Save
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = MM.space.s)
                        .clip(MM.radius.card).background(c.surface)
                        .border(MMSize.hairline, c.lineSoft, MM.radius.card)
                        .clickable(role = Role.Button, onClick = onDone)
                        .padding(horizontal = MM.space.m, vertical = MM.space.m)
                        .testTag("paywall_welcome_start_$i"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(38.dp).clip(MM.radius.small).background(tint), contentAlignment = Alignment.Center) {
                        Icon(card.icon.vector(), contentDescription = null, tint = ink, modifier = Modifier.size(MMSize.iconSmall))
                    }
                    Spacer(Modifier.width(MM.space.m))
                    Column(Modifier.weight(1f)) {
                        Text(card.title, style = MM.type.bodyStrong, color = c.ink)
                        Text(card.sub, style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = 1.dp))
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(MMSize.iconSmall))
                }
            }
            Box(
                Modifier.fillMaxWidth().padding(top = MM.space.m).heightIn(min = 56.dp)
                    .clip(MM.radius.pill).background(PaywallColors.SkyTop)
                    .clickable(role = Role.Button, onClick = onDone)
                    .testTag("paywall_welcome_back"),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.paywall_welcome_back), style = MM.type.bodyStrong, color = PaywallColors.OnSky)
            }
        }
    }
    // Over everything, once: sparks thrown up from the sunrise. Takes no touches.
    CelebrationBurst(Modifier.fillMaxWidth().height(skyHeight() + 80.dp), animate = animate)
    }
}

/**
 * Lifetime bought over a subscription that still renews: Google Play doesn't stop the subscription by itself,
 * so say so plainly and take them straight to it.
 */
@Composable
private fun CancelOldSubscriptionCard(modifier: Modifier = Modifier) {
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth()
            .clip(MM.radius.card)
            .background(PaywallColors.AccentSoft)
            .padding(MM.space.m)
            .testTag("paywall_welcome_cancel_old"),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(MM.space.s)
    ) {
        Text("One last step", style = MM.type.bodyStrong, color = PaywallColors.AccentInk)
        Text(
            "Lifetime is yours. Your old subscription still renews until you cancel it, so cancel it in Google Play now and you won't be charged again.",
            style = MM.type.secondary, color = MM.colors.ink
        )
        androidx.compose.material3.TextButton(onClick = { manageSubscription(activity) }, modifier = Modifier.testTag("paywall_welcome_cancel_old_open")) {
            Text("Open my Google Play subscriptions", color = PaywallColors.AccentInk)
        }
    }
}

/**
 * Calm, guided bottom sheet for redeeming a Google Play promo or lifetime gift code.
 * Explains the three steps cleanly, reminds existing subscribers to cancel their old renewing plan
 * after upgrading to Lifetime, and lets anyone who already redeemed tap straight into Restore.
 */
@Composable
internal fun RedeemCodeSheet(
    owned: Entitlements,
    canOpenStore: Boolean,
    supportId: String?,
    onOpenPlay: (code: String) -> Unit,
    onAlreadyRedeemed: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MM.colors
    val steps = listOf(
        Triple("1", R.string.paywall_redeem_step_1_title, R.string.paywall_redeem_step_1_body),
        Triple("2", R.string.paywall_redeem_step_2_title, R.string.paywall_redeem_step_2_body),
        Triple("3", R.string.paywall_redeem_step_3_title, R.string.paywall_redeem_step_3_body)
    )
    Box(Modifier.fillMaxSize().testTag("paywall_redeem_sheet")) {
        Box(Modifier.fillMaxSize().background(PaywallColors.Scrim).clickable(onClick = onDismiss))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(MM.radius.sheet).background(c.background)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MM.space.xl).padding(top = MM.space.s, bottom = MM.space.l)
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).clip(MM.radius.pill).background(c.line))
            Row(Modifier.fillMaxWidth().padding(top = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
                ZuriSlot(page = CompanionPage.HOME, size = 44.dp)
                Spacer(Modifier.width(MM.space.s))
                Text(stringResource(R.string.paywall_redeem_sheet_title), style = MM.type.title, color = c.ink, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("paywall_redeem_close")) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = c.inkSecondary)
                }
            }
            Text(
                stringResource(R.string.paywall_redeem_sheet_sub),
                style = MM.type.secondary, color = c.inkSecondary,
                modifier = Modifier.padding(top = MM.space.xs)
            )
            Column(
                Modifier.fillMaxWidth().padding(top = MM.space.m)
                    .clip(MM.radius.card).background(c.surface)
                    .border(MMSize.hairline, c.lineSoft, MM.radius.card)
                    .padding(MM.space.m),
                verticalArrangement = Arrangement.spacedBy(MM.space.m)
            ) {
                steps.forEach { (num, titleRes, bodyRes) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(28.dp).clip(MM.radius.pill).background(PaywallColors.AccentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(num, style = MM.type.caption, color = PaywallColors.AccentInk)
                        }
                        Spacer(Modifier.width(MM.space.m))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(titleRes), style = MM.type.bodyStrong, color = c.ink)
                            Text(stringResource(bodyRes), style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
            // The code can be typed here: Google Play's redeem page then opens with it filled in.
            var code by rememberSaveable { mutableStateOf("") }
            androidx.compose.material3.OutlinedTextField(
                value = code,
                onValueChange = { code = it.take(PaywallViewModel.MAX_CODE_LENGTH + 16) },
                singleLine = true,
                label = { Text(stringResource(R.string.paywall_redeem_code_field)) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false
                ),
                modifier = Modifier.fillMaxWidth().padding(top = MM.space.m).testTag("paywall_redeem_code_field")
            )
            if (owned.isPaid && owned.willRenew) {
                Column(
                    Modifier.fillMaxWidth().padding(top = MM.space.m)
                        .clip(MM.radius.card).background(PaywallColors.WarmSoft)
                        .padding(MM.space.m)
                        .testTag("paywall_redeem_upgrade_note")
                ) {
                    Text(stringResource(R.string.paywall_redeem_upgrade_title), style = MM.type.bodyStrong, color = PaywallColors.Warm)
                    Text(
                        stringResource(R.string.paywall_redeem_upgrade_body),
                        style = MM.type.caption, color = c.ink,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            GlowButton(
                stringResource(R.string.paywall_redeem_open_play),
                "paywall_redeem_open_play",
                Modifier.padding(top = MM.space.l).fillMaxWidth().height(56.dp),
                enabled = canOpenStore,
                showArrow = false,
                onClick = { onOpenPlay(code) }
            )
            Box(
                Modifier.padding(top = MM.space.s).fillMaxWidth().height(52.dp)
                    .clip(MM.radius.pill).border(MMSize.hairline, c.line, MM.radius.pill)
                    .clickable(role = Role.Button, onClick = onAlreadyRedeemed)
                    .testTag("paywall_redeem_already"),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.paywall_redeem_already), style = MM.type.bodyStrong, color = c.ink)
            }
            if (supportId != null) RedeemHelp(supportId)
        }
    }
}

/**
 * "Code not working?": the person's support id, to copy and send to MeetingMind. The plan is then granted in
 * RevenueCat directly, which works whatever Google Play says about the code (country, account, expired promotion).
 */
@Composable
private fun RedeemHelp(supportId: String) {
    val c = MM.colors
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = MM.space.l).testTag("paywall_redeem_help")) {
        Text(stringResource(R.string.paywall_redeem_help_title), style = MM.type.bodyStrong, color = c.ink)
        Text(
            stringResource(R.string.paywall_redeem_help_body),
            style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = 2.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(top = MM.space.s)
                .clip(MM.radius.card).background(c.surface)
                .border(MMSize.hairline, c.lineSoft, MM.radius.card)
                .padding(horizontal = MM.space.m, vertical = MM.space.s),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                supportId, style = MM.type.caption, color = c.ink, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(MM.space.s))
            Text(
                stringResource(if (copied) R.string.paywall_redeem_help_copied else R.string.paywall_redeem_help_copy),
                style = MM.type.bodyStrong, color = PaywallColors.AccentInk,
                modifier = Modifier
                    .clip(MM.radius.pill)
                    .clickable(role = Role.Button) {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(supportId))
                        copied = true
                    }
                    .padding(horizontal = MM.space.s, vertical = MM.space.xs)
                    .testTag("paywall_redeem_copy_id")
            )
        }
    }
}
