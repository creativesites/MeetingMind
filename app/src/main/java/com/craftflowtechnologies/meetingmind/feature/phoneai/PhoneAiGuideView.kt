package com.craftflowtechnologies.meetingmind.feature.phoneai

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.setup.GuideLevel
import com.craftflowtechnologies.meetingmind.core.setup.GuideMemory
import com.craftflowtechnologies.meetingmind.core.setup.PartStatus
import com.craftflowtechnologies.meetingmind.core.setup.PhoneAiGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupPart
import com.craftflowtechnologies.meetingmind.core.setup.SetupState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.feature.setup.SetupViewModel
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/**
 * The home guide. One stateless view for every level; [PhoneAiGuideHost] feeds it and wires the
 * actions. NONE draws nothing, so a home with nothing to say shows no gap.
 */
@Composable
fun PhoneAiGuideView(
    level: GuideLevel,
    setup: SetupState,
    usage: UsageState,
    onOpen: () -> Unit,
    onGet: () -> Unit,
    onLater: () -> Unit,
    onHideChip: () -> Unit,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
    onSeePlans: (() -> Unit)? = null
) {
    when (level) {
        GuideLevel.NONE -> Unit
        GuideLevel.PROGRESS -> Progress(setup, onOpen, modifier)
        GuideLevel.CHIP -> Chip(setup, onOpen, onHideChip, modifier)
        GuideLevel.CARD -> SetupCardSlim(level, setup, onOpen, onGet, onLater, modifier)
        GuideLevel.NEAR_LIMIT -> NearLimit(level, setup, usage, onGet, onLater, modifier)
        GuideLevel.TAKEOVER -> Takeover(level, setup, usage, onGet, onLater, onSeePlans, modifier)
        GuideLevel.SWITCHED -> Switched(usage, onOk, modifier)
    }
}

@Composable
private fun Progress(setup: SetupState, onOpen: () -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(top = 12.dp).clickable(onClick = onOpen).testTag("phone_ai_progress"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Getting your phone ready", style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.weight(1f))
            Text("${(setup.progress * 100).toInt()}%", style = MM.type.caption, color = MM.colors.inkMuted)
        }
        ThinBar(setup.progress, MM.colors.accent)
    }
}

@Composable
private fun Chip(setup: SetupState, onOpen: () -> Unit, onHide: () -> Unit, modifier: Modifier) {
    Row(
        modifier.padding(top = 12.dp).heightIn(min = 44.dp).testTag("phone_ai_chip"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.height(32.dp).clip(MM.radius.pill).background(MM.colors.accentWash)
                .clickable(onClick = onOpen).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(PhoneAiGuide.chipText(setup), style = MM.type.caption, color = MM.colors.ink, fontWeight = FontWeight.SemiBold)
        }
        Box(
            Modifier.size(44.dp).clickable(onClick = onHide).semantics { contentDescription = "Hide offline backup" },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = MM.colors.inkMuted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SetupCardSlim(level: GuideLevel, setup: SetupState, onOpen: () -> Unit, onGet: () -> Unit, onLater: () -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(top = 12.dp).clip(MM.radius.card)
            .background(MM.colors.surface).border(1.dp, MM.colors.line, MM.radius.card)
            .clickable(onClick = onOpen).padding(14.dp).testTag("phone_ai_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZuriSlot(page = CompanionPage.HOME, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(setup.headline, style = MM.type.bodyStrong, color = MM.colors.ink, fontWeight = FontWeight.Bold)
                Text(setup.detail, style = MM.type.secondary, color = MM.colors.inkSecondary)
            }
        }
        SegmentBar(setup.parts)
        ActionRow(level, setup, onGet, onLater)
    }
}

@Composable
private fun NearLimit(level: GuideLevel, setup: SetupState, usage: UsageState, onGet: () -> Unit, onLater: () -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(top = 12.dp).clip(MM.radius.card)
            .background(MM.colors.surface).border(1.dp, MM.colors.line, MM.radius.card)
            .padding(14.dp).testTag("phone_ai_near_limit"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(PhoneAiGuide.nearLimitTitle(usage), style = MM.type.bodyStrong, color = MM.colors.ink, fontWeight = FontWeight.Bold)
        Text(PhoneAiGuide.nearLimitBody(), style = MM.type.secondary, color = MM.colors.inkSecondary)
        ActionRow(level, setup, onGet, onLater)
    }
}

@Composable
private fun Takeover(
    level: GuideLevel, setup: SetupState, usage: UsageState,
    onGet: () -> Unit, onLater: () -> Unit, onSeePlans: (() -> Unit)?, modifier: Modifier
) {
    Column(
        modifier.fillMaxWidth().padding(top = 12.dp).clip(MM.radius.card)
            .background(MM.colors.ink).padding(16.dp).testTag("phone_ai_takeover"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZuriSlot(page = CompanionPage.HOME, size = 40.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                PhoneAiGuide.takeoverTitle(usage), style = MM.type.heading, color = MM.colors.onInk,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
            )
        }
        Text(PhoneAiGuide.takeoverBody(setup), style = MM.type.secondary, color = MM.colors.onInk)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            setup.parts.forEach { JobLine(it) }
        }
        if (setup.downloading) ThinBar(setup.progress, MM.colors.onInk)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onGet, modifier = Modifier.testTag("phone_ai_get")) {
                Text(PhoneAiGuide.actionLabel(level, setup))
            }
            Spacer(Modifier.weight(1f))
            if (onSeePlans != null) TextButton(onClick = onSeePlans) { Text("See plans", color = MM.colors.onInk) }
            TextButton(onClick = onLater, modifier = Modifier.testTag("phone_ai_later")) { Text("Later", color = MM.colors.onInk) }
        }
    }
}

@Composable
private fun Switched(usage: UsageState, onOk: () -> Unit, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().padding(top = 12.dp).testTag("phone_ai_switched"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            PhoneAiGuide.switchedText(usage), style = MM.type.secondary, color = MM.colors.success,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onOk) { Text("OK", color = MM.colors.success) }
    }
}

@Composable
private fun ActionRow(level: GuideLevel, setup: SetupState, onGet: () -> Unit, onLater: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = onGet, modifier = Modifier.testTag("phone_ai_get")) {
            Text(PhoneAiGuide.actionLabel(level, setup))
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onLater, modifier = Modifier.testTag("phone_ai_later")) {
            Text("Later", color = MM.colors.inkSecondary)
        }
    }
}

@Composable
private fun JobLine(p: PartStatus) {
    val status = if (p.installed) "on your phone" else SetupGuide.formatBytes(p.remainingBytes)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (p.installed) "✓" else "○", style = MM.type.bodyStrong, color = MM.colors.onInk, modifier = Modifier.width(20.dp))
        Text("${p.part.title} · $status", style = MM.type.secondary, color = MM.colors.onInk)
    }
}

/** Three segments, one per job: full when installed, filled to its progress while fetching. */
@Composable
private fun SegmentBar(parts: List<PartStatus>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        parts.forEach { p ->
            Box(Modifier.weight(1f).height(4.dp).clip(MM.radius.pill).background(MM.colors.track)) {
                val fraction = if (p.installed) 1f else p.progress.coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(MM.radius.pill).background(MM.colors.accent))
            }
        }
    }
}

@Composable
private fun ThinBar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(4.dp).clip(MM.radius.pill).background(MM.colors.track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(4.dp).clip(MM.radius.pill).background(color))
    }
}

/**
 * Feeds [PhoneAiGuideView] from the app's state and wires its actions. Placed in every home style,
 * under the header. Shares the activity's [SetupViewModel], so Settings and the homes agree.
 */
@Composable
fun PhoneAiGuideHost(
    onOpenPhoneAi: (SetupPart?) -> Unit,
    onSeePlans: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val setupVm: SetupViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
    val setup by setupVm.state.collectAsState()
    val snoozedUntil by setupVm.snoozedUntil.collectAsState()
    val usage by UsageMeter.state.collectAsState()
    val prefsManager = remember(context) { UserPreferencesManager(context) }
    val prefs by prefsManager.preferencesFlow.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val current = setup ?: return
    val p = prefs ?: return

    val now = System.currentTimeMillis()
    val memory = GuideMemory(
        chipHidden = p.phoneAiChipHidden,
        snoozedUntilMs = snoozedUntil,
        nearLimitSeenTag = p.phoneAiNearLimitSeen,
        switchedSeenTag = p.phoneAiSwitchedSeen,
        takeoverShrunkUntilMs = p.phoneAiTakeoverShrunkUntil
    )
    val level = PhoneAiGuide.level(current, usage, memory, now)
    val tag = PhoneAiGuide.periodTag(usage)

    PhoneAiGuideView(
        level = level,
        setup = current,
        usage = usage,
        onOpen = { onOpenPhoneAi(current.missing.firstOrNull()?.part) },
        onGet = { setupVm.setUp() },
        onLater = {
            scope.launch {
                when (level) {
                    GuideLevel.CARD -> prefsManager.setSetupSnoozedUntil(PhoneAiGuide.snoozeUntil(current, now))
                    GuideLevel.NEAR_LIMIT -> prefsManager.setPhoneAiNearLimitSeen(tag)
                    GuideLevel.TAKEOVER -> prefsManager.setPhoneAiTakeoverShrunkUntil(PhoneAiGuide.shrinkUntil(now))
                    else -> Unit
                }
            }
        },
        onHideChip = { scope.launch { prefsManager.setPhoneAiChipHidden(true) } },
        onOk = { scope.launch { prefsManager.setPhoneAiSwitchedSeen(tag) } },
        onSeePlans = onSeePlans,
        modifier = modifier
    )
}
