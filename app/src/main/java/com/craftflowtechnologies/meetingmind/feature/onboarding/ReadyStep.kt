package com.craftflowtechnologies.meetingmind.feature.onboarding

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.CompanionRoster
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.core.ui.GoogleSignInButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.feature.circles2.AccountUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.SwitchAccountDialog
import com.craftflowtechnologies.meetingmind.feature.circles2.findHostActivity
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import java.time.LocalTime

/**
 * "You're all set": the last step. In place of a tour, a small picture of the Home the person just built (their
 * companion, their spaces, the record button) with three numbered dots: each opens one thing worth knowing. Below,
 * what they chose, as chips that go back to that step and return here, then the optional Sign in with Google for
 * Circles. The first actions sit in the pinned bar ([ReadyActions]), so the first note is one tap away.
 *
 * Nothing here is asked again later: the Home first-note card picks up from whichever action was taken.
 */
@Composable
internal fun ReadyStep(
    companion: CompanionForm?,
    userName: String,
    spaces: Set<NotebookSpace>,
    setup: SetupChoice,
    pack: PhonePack,
    account: AccountUiState,
    onLink: (Context) -> Unit,
    onSwitchAccount: () -> Unit,
    onDismissConflict: () -> Unit,
    onEdit: (OnboardingStep) -> Unit = {},
    hour: Int = remember { LocalTime.now().hour }
) {
    val c = MM.colors
    val companionName = companion?.let { stringResource(CompanionRoster.displayName(it)) }
    val name = userName.trim()
    Column(Modifier.fillMaxWidth().padding(top = MM.space.m).testTag("onboarding_ready")) {
        Text(
            if (name.isNotEmpty()) stringResource(R.string.onboarding_ready_title_named, name) else stringResource(R.string.onboarding_ready_title),
            style = MM.type.display, color = c.ink,
            modifier = Modifier.testTag("onboarding_ready_title")
        )
        Text(
            stringResource(R.string.onboarding_ready_home_line), style = MM.type.body, color = c.inkSecondary,
            modifier = Modifier.padding(top = MM.space.s)
        )
    }
    MiniHome(companion, companionName, name, spaces, hour, Modifier.padding(top = MM.space.l))
    ReadyChosen(companionName, spaces, setup, pack, onEdit, Modifier.padding(top = MM.space.xl))
    CirclesSignIn(account, onLink, onSwitchAccount, onDismissConflict, Modifier.padding(top = MM.space.xl, bottom = MM.space.l))
}

/**
 * The Home in miniature, built from the person's choices: greeting, search, their spaces, an empty notes area and
 * the record button with their companion. Three numbered dots open one tip each, shown in a dark note below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiniHome(companion: CompanionForm?, companionName: String?, name: String, spaces: Set<NotebookSpace>, hour: Int, modifier: Modifier) {
    val c = MM.colors
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    var seen by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    fun toggle(n: Int) { open = if (open == n) null else n; if (n !in seen) seen = seen + n }
    val tips = listOf(
        (if (companion != null) R.string.onboarding_ready_tip_1_title else R.string.onboarding_ready_tip_1_title_plain) to R.string.onboarding_ready_tip_1_line,
        R.string.onboarding_ready_tip_2_title to R.string.onboarding_ready_tip_2_line,
        R.string.onboarding_ready_tip_3_title to R.string.onboarding_ready_tip_3_line
    ).map { (t, l) -> stringResource(t) to stringResource(l) }
    fun label(n: Int) = tips[n - 1].first
    val labels = (1..3).map { stringResource(R.string.onboarding_ready_tip_label, it, label(it)) }

    Column(
        modifier.fillMaxWidth()
            .shadow(MM.elevation.floating, OnboardingCard, ambientColor = c.ink.copy(alpha = 0.18f), spotColor = c.ink.copy(alpha = 0.18f))
            .clip(OnboardingCard).background(c.surface).border(MMSize.hairline, c.line, OnboardingCard)
            .padding(MM.space.m).testTag("onboarding_ready_home")
    ) {
        // Greeting and search.
        Row(verticalAlignment = Alignment.CenterVertically) {
            CompanionMark(companion, 42.dp, CompanionState.CELEBRATING, contentDescription = companionName)
            Spacer(Modifier.width(MM.space.m))
            Column(Modifier.weight(1f)) {
                val greeting = stringResource(greetingFor(hour))
                Text(
                    if (name.isNotEmpty()) stringResource(R.string.onboarding_ready_greeting_named, greeting, name) else greeting,
                    style = MM.type.heading, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(stringResource(R.string.onboarding_ready_home_empty), style = MM.type.caption, color = c.inkMuted)
            }
            Box(Modifier.size(MMSize.minTouch + MM.space.s), contentAlignment = Alignment.BottomStart) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(c.surfaceSunk), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(MMSize.iconSmall))
                }
                Hotspot(2, open == 2 || 2 in seen, labels[1], { toggle(2) }, Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-12).dp))
            }
        }
        // The spaces.
        Row(Modifier.padding(top = MM.space.m), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(MM.space.xs + 2.dp), verticalArrangement = Arrangement.spacedBy(MM.space.xs + 2.dp)
            ) {
                OnboardingSpaces.filter { it in spaces }.forEach { SpacePill(it) }
            }
            Hotspot(3, open == 3 || 3 in seen, labels[2], { toggle(3) })
        }
        // Where notes will go.
        Column(
            Modifier.padding(top = MM.space.m).fillMaxWidth().dashedBorder(c.line, MM.radius.card)
                .padding(MM.space.m),
            verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            Text(stringResource(R.string.onboarding_ready_home_notes), style = MM.type.secondary, color = c.inkMuted)
            SkeletonLine(0.82f)
            SkeletonLine(0.56f)
        }
        // The record button, the companion on it.
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = MM.space.m).size(74.dp + MM.space.xl)) {
            Box(
                Modifier.align(Alignment.Center).size(74.dp).clip(CircleShape).background(c.accentWash)
                    .border(2.dp, c.accent.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (companion != null) CompanionMark(companion, 58.dp)
                else Icon(Icons.Filled.Mic, contentDescription = null, tint = c.accent, modifier = Modifier.size(32.dp))
            }
            Hotspot(1, open == 1 || 1 in seen, labels[0], { toggle(1) }, Modifier.align(Alignment.TopEnd))
        }
        // The open tip.
        AnimatedContent(
            targetState = open, label = "tip",
            transitionSpec = { (fadeIn(tween(180)) togetherWith fadeOut(tween(120))) using SizeTransform(clip = false) }
        ) { n ->
            if (n == null) Spacer(Modifier.fillMaxWidth().height(0.dp))
            else Column(
                Modifier.fillMaxWidth().padding(top = MM.space.s).clip(MM.radius.card).background(c.ink)
                    .padding(horizontal = MM.space.l, vertical = MM.space.m)
                    .semantics { liveRegion = LiveRegionMode.Polite }.testTag("onboarding_ready_tip_text")
            ) {
                Text(tips[n - 1].first, style = MM.type.bodyStrong, color = c.background)
                Text(tips[n - 1].second, style = MM.type.secondary, color = c.background.copy(alpha = 0.82f), modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

private fun greetingFor(hour: Int): Int = when (hour) {
    in 5..11 -> R.string.onboarding_ready_greeting_morning
    in 12..16 -> R.string.onboarding_ready_greeting_afternoon
    in 17..21 -> R.string.onboarding_ready_greeting_evening
    else -> R.string.onboarding_ready_greeting_late
}

/** A soft dashed outline, for the empty notes area. */
private fun Modifier.dashedBorder(color: Color, shape: Shape): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    drawOutline(outline, color, style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))))
}

/**
 * What the person chose, as chips. Tapping one goes back to that step; Continue there comes straight back here.
 * The on-this-phone download keeps its size and the room it leaves underneath.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadyChosen(
    companionName: String?,
    spaces: Set<NotebookSpace>,
    setup: SetupChoice,
    pack: PhonePack,
    onEdit: (OnboardingStep) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val spaceText = if (spaces.size == OnboardingSpaces.size) stringResource(R.string.onboarding_ready_chip_all_spaces)
    else OnboardingSpaces.filter { it in spaces }.map { stringResource(spaceTitle(it)) }.joinToString(", ")
    Column(modifier.fillMaxWidth().testTag("onboarding_ready_summary")) {
        Text(stringResource(R.string.onboarding_ready_chosen).uppercase(), style = MM.type.overline, color = c.inkMuted)
        FlowRow(
            Modifier.padding(top = MM.space.s),
            horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            EditChip(Icons.Filled.Favorite, companionName ?: stringResource(R.string.companion_onboarding_no_companion), "onboarding_ready_edit_companion") {
                onEdit(OnboardingStep.COMPANION)
            }
            EditChip(Icons.Filled.Dashboard, spaceText, "onboarding_ready_edit_spaces") { onEdit(OnboardingStep.SPACES) }
            EditChip(
                if (setup == SetupChoice.INTERNET) Icons.Filled.Cloud else Icons.Filled.PhoneAndroid,
                stringResource(if (setup == SetupChoice.INTERNET) R.string.onboarding_setup_internet else R.string.onboarding_setup_device),
                "onboarding_ready_edit_setup"
            ) { onEdit(OnboardingStep.SETUP) }
        }
        if (setup == SetupChoice.ON_DEVICE) {
            val line = if (pack.ready) stringResource(R.string.onboarding_ready_device_ready)
            else stringResource(R.string.onboarding_ready_device, SetupGuide.formatBytes(pack.bytes))
            // The room it leaves, or the same plain warning the Setup step gave when the phone is short of space.
            val detail = if (pack.ready) null else when (pack.fits) {
                true -> pack.freeAfterBytes?.let { stringResource(R.string.onboarding_ready_device_free_after, SetupGuide.formatBytes(it)) }
                false -> stringResource(R.string.onboarding_setup_device_tight, SetupGuide.formatBytes(pack.freeBytes ?: 0L))
                null -> null
            }
            Text(line, style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.m))
            detail?.let {
                Text(it, style = MM.type.caption, color = if (pack.fits == false) c.ink else c.inkMuted, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
private fun EditChip(icon: ImageVector, text: String, tag: String, onClick: () -> Unit) {
    val c = MM.colors
    val edit = stringResource(R.string.onboarding_ready_chip_edit, text)
    Row(
        Modifier.heightIn(min = MMSize.minTouch).clip(MM.radius.pill).background(c.surface)
            .border(MMSize.hairline, c.line, MM.radius.pill)
            .clickable(role = Role.Button, onClickLabel = edit, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = edit }
            .padding(start = MM.space.m, end = MM.space.s).testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(MMSize.iconSmall))
        Spacer(Modifier.width(MM.space.s))
        Text(text, style = MM.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(MM.space.xs))
        Icon(Icons.Filled.Edit, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(14.dp))
    }
}

/**
 * Optional: Sign in with Google for Circles, reusing the Circles account link (a guest account becomes a Google
 * one). Someone reinstalling gets their circles back through the same "switch to that account" question Circles asks.
 * Skipping it changes nothing.
 */
@Composable
private fun CirclesSignIn(
    account: AccountUiState,
    onLink: (Context) -> Unit,
    onSwitch: () -> Unit,
    onDismissConflict: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val context = LocalContext.current
    Column(
        modifier.fillMaxWidth().clip(OnboardingCard).background(c.surface).border(MMSize.hairline, c.line, OnboardingCard)
            .padding(MM.space.l).testTag("onboarding_ready_circles"),
        verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Filled.Groups, on = true)
            Spacer(Modifier.width(MM.space.m))
            Text(stringResource(R.string.onboarding_ready_circles_title), style = MM.type.heading, color = c.ink, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(MM.space.s))
            Text(
                stringResource(R.string.onboarding_ready_circles_optional), style = MM.type.caption, color = c.inkSecondary,
                modifier = Modifier.clip(MM.radius.pill).background(c.surfaceSunk).padding(horizontal = MM.space.s, vertical = 2.dp)
            )
        }
        if (account.linked) {
            StatusLine(
                StatusKind.Ok,
                account.email?.let { stringResource(R.string.onboarding_ready_circles_linked_email, it) }
                    ?: stringResource(R.string.onboarding_ready_circles_linked)
            )
        } else {
            Text(stringResource(R.string.onboarding_ready_circles_line), style = MM.type.secondary, color = c.inkSecondary)
            GoogleSignInButton(
                onClick = { onLink(context.findHostActivity() ?: context) },
                busy = account.busy,
                modifier = Modifier.fillMaxWidth().padding(top = MM.space.xs).testTag("onboarding_ready_google")
            )
            account.message?.let { StatusLine(StatusKind.Info, it) }
        }
    }
    SwitchAccountDialog(account, onSwitch, onDismissConflict)
}

/** The pinned actions of the "You're set" step: the first as the main button, the second outlined, the rest as quiet text actions. */
@Composable
internal fun ReadyActions(actions: List<ReadyAction>, onAction: (ReadyAction) -> Unit) {
    val first = actions.firstOrNull() ?: return
    GlowButton(stringResource(readyLabel(first)), "onboarding_ready_${first.name.lowercase()}", Modifier.fillMaxWidth()) { onAction(first) }
    actions.getOrNull(1)?.let { second ->
        SecondaryButton(
            stringResource(readyLabel(second)), onClick = { onAction(second) },
            modifier = Modifier.fillMaxWidth().padding(top = MM.space.s).testTag("onboarding_ready_${second.name.lowercase()}")
        )
    }
    actions.drop(2).forEach { action ->
        TextAction(
            stringResource(readyLabel(action)), onClick = { onAction(action) },
            modifier = Modifier.padding(top = MM.space.xs).testTag("onboarding_ready_${action.name.lowercase()}")
        )
    }
}

private fun readyLabel(action: ReadyAction): Int = when (action) {
    ReadyAction.RECORD -> R.string.onboarding_ready_record
    ReadyAction.YOUTUBE -> R.string.onboarding_ready_youtube
    ReadyAction.SET_UP_PHONE -> R.string.onboarding_button_set_up_phone
    ReadyAction.LOOK_AROUND -> R.string.onboarding_ready_look_around
}
