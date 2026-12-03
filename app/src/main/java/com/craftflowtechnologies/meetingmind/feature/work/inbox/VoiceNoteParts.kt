package com.craftflowtechnologies.meetingmind.feature.work.inbox

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTileShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors

/**
 * The strip shown while a voice note records, in the Work Inbox list: a pulsing dot, "Voice note · 0:SS" with the live
 * timer, and Stop (keeps the note) and Cancel (discards it). Both buttons are at least 44 dp. The dot holds still under
 * reduced motion.
 */
@Composable
internal fun VoiceNoteStrip(elapsedMs: Long, onStop: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(AliveTileShape)
            .background(WorkAliveColors.Toast)
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PulsingRecordDot()
        Text(
            "Voice note · ${VoiceNoteRules.formatTimer(elapsedMs)}",
            style = MM.type.secondary,
            fontWeight = FontWeight.SemiBold,
            color = WorkAliveColors.OnScene,
            modifier = Modifier.weight(1f).padding(start = 4.dp)
        )
        StripButton("Cancel", "Cancel voice note", WorkAliveColors.OnScene.copy(alpha = 0.16f), WorkAliveColors.OnScene, onCancel)
        StripButton("Stop", "Stop voice note", WorkAliveColors.OnScene, WorkAliveColors.Toast, onStop)
    }
}

@Composable
private fun PulsingRecordDot() {
    val reduced = rememberAliveReducedMotion()
    val alpha = if (reduced) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "voice-dot")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 700), RepeatMode.Reverse),
            label = "voice-dot-alpha"
        ).value
    }
    Box(
        Modifier
            .padding(start = 2.dp)
            .size(10.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .background(WorkAliveColors.Beacon)
    )
}

@Composable
private fun StripButton(text: String, description: String, background: Color, ink: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .widthIn(min = 44.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MM.type.secondary, fontWeight = FontWeight.SemiBold, color = ink)
    }
}
