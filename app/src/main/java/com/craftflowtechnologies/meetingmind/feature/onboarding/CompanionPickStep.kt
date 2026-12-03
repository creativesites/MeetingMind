package com.craftflowtechnologies.meetingmind.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.CompanionRoster
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.companion.CompanionVariant
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.Companion
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.ui.theme.Brand
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlinx.coroutines.delay

private val PreviewSize = 132.dp
private val PickSize = 44.dp
private val StageHeight = 236.dp

/** What each companion says when picked: a hello in its own voice, then the one thing it does. */
@Composable
private fun pickLine(form: CompanionForm?, userName: String): String {
    if (form == null) return stringResource(R.string.onboarding_pick_none)
    val name = stringResource(CompanionRoster.displayName(form))
    val (hello, line) = when (form) {
        CompanionForm.ZURI -> R.string.onboarding_pick_hello_zuri to R.string.onboarding_pick_line_zuri
        CompanionForm.NAS -> R.string.onboarding_pick_hello_nas to R.string.onboarding_pick_line_nas
        CompanionForm.WREN -> R.string.onboarding_pick_hello_wren to R.string.onboarding_pick_line_wren
        CompanionForm.PAGE -> R.string.onboarding_pick_hello_page to R.string.onboarding_pick_line_page
    }
    val greeting = userName.trim().takeIf { it.isNotEmpty() }?.let { stringResource(R.string.onboarding_pick_named, it) } ?: stringResource(hello, name)
    return greeting + " " + stringResource(line)
}

/**
 * Onboarding step 1 (Z-15, spec 5.1; launch redesign 2026-12-03): "Who keeps you company?". The picked companion
 * stands on a soft light and says hello in its own voice, by name once the person has typed one below. A pick makes
 * it hop. The roster at 44 dp plus "No companion", Zuri already chosen: Continue alone keeps Zuri.
 *
 * Launch-time screen, so the first render is Canvas-only; Rive is allowed once the person has
 * tapped a companion (by then the app has been up for a moment and RiveSafety has had its say).
 */
@Composable
fun CompanionPickStep(
    selected: CompanionForm?,
    onSelect: (CompanionForm?) -> Unit,
    roster: List<CompanionForm> = CompanionRoster.enabled,
    userName: String = ""
) {
    var interacted by rememberSaveable { mutableStateOf(false) }
    var nodForm by remember { mutableStateOf<CompanionForm?>(null) }
    var picks by remember { mutableStateOf(0) }
    LaunchedEffect(nodForm) { if (nodForm != null) { delay(700); nodForm = null } }
    val forceCanvas = LocalCompanionForceCanvas.current || !interacted

    val c = MM.colors
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.onboarding_pick_title), style = MM.type.display, color = c.ink,
            modifier = Modifier.padding(top = MM.space.l).testTag("onboarding_companion_title")
        )
        Text(
            stringResource(R.string.onboarding_pick_body), style = MM.type.body, color = c.inkSecondary,
            modifier = Modifier.padding(top = MM.space.s)
        )

        // The stage: what the companion says, above it standing on a soft light.
        Box(Modifier.fillMaxWidth().padding(top = MM.space.m).height(StageHeight), contentAlignment = Alignment.BottomCenter) {
            Glow(Modifier.padding(bottom = MM.space.xs).size(StageHeight - MM.space.xxl))
            Hop(picks, Modifier.padding(bottom = MM.space.m).size(PreviewSize)) {
                if (selected != null) {
                    CompositionLocalProvider(LocalCompanionForceCanvas provides forceCanvas) {
                        Companion(
                            form = selected, state = CompanionState.IDLE, size = PreviewSize,
                            variant = if (nodForm == selected) CompanionVariant.Nod else CompanionVariant.Normal,
                            contentDescription = stringResource(CompanionRoster.displayName(selected))
                        )
                    }
                } else {
                    CompanionMark(null, PreviewSize * 0.7f)
                }
            }
            androidx.compose.animation.AnimatedContent(
                pickLine(selected, userName), label = "line",
                modifier = Modifier.align(Alignment.TopCenter)
            ) { line ->
                SpeechBubble(line, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, tag = "onboarding_companion_line")
            }
        }

        // The picks.
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = MM.space.s).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            roster.forEach { form ->
                Pick(
                    selected = form == selected, tag = "onboarding_companion_${form.name.lowercase()}",
                    label = stringResource(CompanionRoster.displayName(form)), modifier = Modifier.weight(1f),
                    onClick = { interacted = true; nodForm = form; picks++; onSelect(form) }
                ) {
                    Companion(form = form, state = CompanionState.IDLE, size = PickSize)
                }
            }
            Pick(
                selected = selected == null, tag = "onboarding_companion_none",
                label = stringResource(R.string.companion_onboarding_no_companion), modifier = Modifier.weight(1.5f),
                onClick = { interacted = true; nodForm = null; picks++; onSelect(null) }
            ) {
                Box(Modifier.size(PickSize), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Mic, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(MMSize.icon))
                }
            }
        }
        Text(
            stringResource(R.string.companion_onboarding_step1_footnote), style = MM.type.caption, color = c.inkMuted,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = MM.space.m, bottom = MM.space.s)
        )
    }
}

@Composable
private fun Pick(
    selected: Boolean, tag: String, label: String, modifier: Modifier, onClick: () -> Unit, face: @Composable () -> Unit
) {
    val c = MM.colors
    Surface(
        shape = MM.radius.card,
        color = if (selected) c.surfaceRaised else c.surface,
        border = BorderStroke(if (selected) 1.5.dp else MMSize.hairline, if (selected) c.accent else c.line),
        shadowElevation = if (selected) MMSize.hairline * 4 else 0.dp,
        modifier = modifier.fillMaxHeight().heightIn(min = MMSize.minTouch).testTag(tag)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Column(
            Modifier.fillMaxSize().background(if (selected) c.accentWash else Color.Transparent).padding(vertical = MM.space.s, horizontal = MM.space.xs),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            face()
            Text(
                label, style = MM.type.caption, color = if (selected) c.ink else c.inkSecondary,
                textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = MM.space.xs)
            )
        }
    }
}
