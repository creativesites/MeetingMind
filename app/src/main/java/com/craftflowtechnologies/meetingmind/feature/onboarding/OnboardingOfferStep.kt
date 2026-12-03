package com.craftflowtechnologies.meetingmind.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors

/**
 * The end-of-onboarding offer (design/paywall/Onboarding.dc.html): "How do you want to start?", Free and Pro side by
 * side, two equal buttons and the fine print. It is drawn over the dusk sky, with the progress dots above it. Both
 * buttons work right away: Pro opens the paywall, "Start free" finishes onboarding as it always did.
 *
 * [total] is the number of progress dots (the steps after the welcome, this one included).
 */
@Composable
internal fun OnboardingOfferStep(
    companion: CompanionForm?,
    offer: OnboardingOffer,
    total: Int,
    onStartPro: () -> Unit,
    onStartFree: () -> Unit
) {
    val c = MM.colors
    val progress = stringResource(R.string.onboarding_progress_step, total, total)
    val sky = Brush.verticalGradient(
        0f to PaywallColors.SkyTop,
        0.42f to PaywallColors.SkyMid,
        0.7f to PaywallColors.SkyDusk,
        1f to PaywallColors.Horizon
    )
    val proLine = when {
        offer.trialDays != null -> stringResource(R.string.onboarding_offer_pro_trial, offer.trialDays)
        offer.perMonth != null -> stringResource(R.string.onboarding_offer_pro_monthly, offer.perMonth)
        else -> stringResource(R.string.onboarding_offer_pro_yearly, offer.yearlyPrice)
    }
    val startLabel = offer.trialDays?.let { stringResource(R.string.onboarding_offer_start_trial, it) }
        ?: stringResource(R.string.onboarding_offer_start_pro)
    val fine = offer.trialDays?.let { stringResource(R.string.onboarding_offer_fine_trial, offer.yearlyPrice, offer.reminderDay) }
        ?: stringResource(R.string.onboarding_offer_fine_yearly, offer.yearlyPrice)

    Column(Modifier.fillMaxSize().background(sky).statusBarsPadding().navigationBarsPadding().testTag("onboarding_offer")) {
        Row(
            Modifier.fillMaxWidth().padding(top = MM.space.m)
                .semantics { contentDescription = progress },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(total) { i ->
                val current = i == total - 1
                Box(
                    Modifier.padding(horizontal = 3.dp).size(width = if (current) 22.dp else 8.dp, height = 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (current) PaywallColors.OnSky else PaywallColors.OnSky.copy(alpha = 0.4f))
                )
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = MM.space.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CompanionHalo(form = companion, size = 84.dp, modifier = Modifier.padding(top = MM.space.m))
            Text(
                stringResource(R.string.onboarding_offer_title), style = MM.type.display, color = PaywallColors.OnSky,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = MM.space.m)
            )
            Text(
                stringResource(R.string.onboarding_offer_sub), style = MM.type.body, color = PaywallColors.OnSkySoft,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = MM.space.s)
            )

            // Two honest columns, the same size: what stays free, and what Pro adds.
            Row(
                Modifier.fillMaxWidth().padding(top = MM.space.l),
                horizontalArrangement = Arrangement.spacedBy(MM.space.s),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                        .background(PaywallColors.OnSky.copy(alpha = 0.1f))
                        .border(1.dp, PaywallColors.OnSky.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                        .padding(MM.space.m)
                ) {
                    Text(stringResource(R.string.onboarding_offer_free_title), style = MM.type.heading, color = PaywallColors.OnSky)
                    Text(stringResource(R.string.onboarding_offer_free_price), style = MM.type.secondary, color = PaywallColors.OnSkySoft)
                    listOf(R.string.onboarding_offer_free_1, R.string.onboarding_offer_free_2, R.string.onboarding_offer_free_3).forEach { res ->
                        Text(stringResource(res), style = MM.type.secondary, color = PaywallColors.OnSky, modifier = Modifier.padding(top = MM.space.s))
                    }
                }
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(PaywallColors.OnSky).padding(MM.space.m)
                ) {
                    Text(stringResource(R.string.onboarding_offer_pro_title), style = MM.type.heading, color = c.ink)
                    Text(proLine, style = MM.type.secondary, color = PaywallColors.AccentInk)
                    listOf(R.string.onboarding_offer_pro_1, R.string.onboarding_offer_pro_2, R.string.onboarding_offer_pro_3).forEach { res ->
                        Text(stringResource(res), style = MM.type.secondary, color = c.ink, modifier = Modifier.padding(top = MM.space.s))
                    }
                }
            }
        }

        // Both buttons are the same size; the dark one has full contrast on the sky.
        Column(
            Modifier.fillMaxWidth().padding(horizontal = MM.space.xl).padding(top = MM.space.s, bottom = MM.space.l),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OfferButton(startLabel, "onboarding_offer_pro", PaywallColors.OnSky, c.ink, onStartPro)
            OfferButton(
                stringResource(R.string.onboarding_offer_start_free), "onboarding_offer_free", c.ink, PaywallColors.OnSky,
                onStartFree, Modifier.padding(top = MM.space.s)
            )
            Text(
                fine, style = MM.type.secondary, color = PaywallColors.OnSkySoft, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = MM.space.s)
            )
        }
    }
}

@Composable
private fun OfferButton(label: String, tag: String, background: Color, content: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(background)
            .clickable(role = Role.Button, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MM.type.bodyStrong, color = content)
    }
}
