package com.craftflowtechnologies.meetingmind.feature.aitime

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.craftflowtechnologies.meetingmind.core.ui.mm.glow.GlowButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.glow.GlowPeekCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.glow.rememberAiTime
import com.craftflowtechnologies.meetingmind.core.usage.AiActivity
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood

/**
 * Glow in a home header (design/ai-meter): the orb button, its peek card, and the app-wide "Your AI time" sheet.
 * Resting, a tap opens "When the time runs out" straight away; otherwise it shows the peek, whose "See where it
 * went" opens the sheet. Used by every home header that had the home switcher (Today, Horizon).
 */
@Composable
fun GlowHeaderButton(
    modifier: Modifier = Modifier,
    aiTime: AiTime = rememberAiTime(),
    onOpenAiTime: () -> Unit = {}
) {
    val job by AiActivity.job.collectAsState()
    val sheet = LocalAiTimeSheet.current
    var peekOpen by remember { mutableStateOf(false) }
    Box(modifier.wrapContentSize()) {
        com.craftflowtechnologies.meetingmind.core.ui.mm.glow.GlowChip(time = aiTime, working = job != null, onClick = {
            if (aiTime.mood == GlowMood.RESTING && sheet != null) sheet.orbTapped(aiTime) else peekOpen = !peekOpen
        })
        if (peekOpen) Popup(
            alignment = Alignment.TopEnd,
            offset = IntOffset(0, with(LocalDensity.current) { 56.dp.roundToPx() }),
            onDismissRequest = { peekOpen = false },
            properties = PopupProperties(focusable = true)
        ) {
            GlowPeekCard(
                time = aiTime,
                working = job != null,
                onSeeWhereItWent = { peekOpen = false; onOpenAiTime(); sheet?.showAiTime() }
            )
        }
    }
}
