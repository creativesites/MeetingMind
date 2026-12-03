package com.craftflowtechnologies.meetingmind.feature.setup

import com.craftflowtechnologies.meetingmind.ui.theme.forTheme
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import android.app.Application
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.setup.PartStatus
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupPart
import com.craftflowtechnologies.meetingmind.core.setup.SetupState
import com.craftflowtechnologies.meetingmind.ui.theme.Brand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Setup state for any screen that shows the card, banner or page. */
class SetupViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = UserPreferencesManager(app)
    val state: StateFlow<SetupState?> = SetupGuide.observe(app).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val snoozedUntil: StateFlow<Long> = prefs.preferencesFlow.map { it.setupSnoozedUntil }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)
    val wifiOnly: StateFlow<Boolean> = prefs.preferencesFlow.map { it.wifiOnlyDownload }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setUp(parts: Collection<SetupPart> = SetupPart.entries) = viewModelScope.launch {
        val s = state.value ?: SetupGuide.observe(getApplication()).first()
        SetupGuide.downloadMissing(getApplication(), s, prefs.preferencesFlow.first().wifiOnlyDownload, parts)
    }

    fun setWifiOnly(value: Boolean) = viewModelScope.launch { prefs.setWifiOnlyDownload(value) }

    /** "Later": the card steps aside for a day, then comes back until setup is done. */
    fun snooze() = viewModelScope.launch { prefs.setSetupSnoozedUntil(System.currentTimeMillis() + 24 * 60 * 60 * 1000L) }
}

fun SetupPart.icon(): ImageVector = when (this) {
    SetupPart.HEAR -> Icons.Filled.GraphicEq
    SetupPart.SPEAKERS -> Icons.Filled.Groups
    SetupPart.THINK -> com.craftflowtechnologies.meetingmind.ui.icons.AiMark
}

/**
 * The Home reminder: a navy brand card that stays until the offline pack is in (or Internet mode
 * is set up). One tap starts everything that's missing; it shows each job's progress as it lands.
 */
@Composable
fun SetupCard(state: SetupState, onSetUp: () -> Unit, onDetails: () -> Unit, onLater: (() -> Unit)?, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Brand.NavyLift, Brand.Navy)))
            .border(1.dp, Brush.linearGradient(Brand.sweep.map { it.copy(alpha = 0.55f) }), RoundedCornerShape(24.dp))
            .clickable(onClick = onDetails)
            .testTag("setup_card")
    ) {
        // The brand glow in the corner, like the icon's light.
        Box(Modifier.size(160.dp).align(Alignment.TopEnd).background(Brush.radialGradient(listOf(Brand.Violet.copy(alpha = 0.28f), Color.Transparent)), CircleShape))
        Column(Modifier.padding(18.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.thinkingOnly) Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFFBBF24).forTheme(), modifier = Modifier.size(18.dp).padding(end = 2.dp))
                else Image(painterResource(R.drawable.brand_mark), contentDescription = null, modifier = Modifier.size(width = 24.dp, height = 20.dp))
                Spacer(Modifier.width(8.dp))
                Text(state.headline, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
            Text(state.detail, color = Color.White.copy(alpha = 0.72f), fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.parts.forEach { PartChip(it, Modifier.weight(1f)) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!state.downloading) {
                    Surface(onClick = onSetUp, shape = RoundedCornerShape(50), color = Color.Transparent, modifier = Modifier.testTag("setup_one_tap")) {
                        Box(Modifier.background(Brush.horizontalGradient(listOf(Brand.Cyan, Brand.Indigo, Brand.Violet))).padding(horizontal = 18.dp, vertical = 11.dp)) {
                            Text("Get Hearing · ${SetupGuide.formatBytes(state.essentialBytes)}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Text("Keep using the app — we'll let you know.", color = Color.White.copy(alpha = 0.6f), fontSize = 12.5.sp)
                }
                Spacer(Modifier.weight(1f))
                if (onLater != null && !state.downloading) Text("Later", color = Color.White.copy(alpha = 0.55f), fontSize = 13.5.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onLater).padding(8.dp))
            }
        }
    }
}

@Composable
private fun PartChip(p: PartStatus, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(if (p.installed) 1f else p.progress, label = "part")
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(SurfaceBase.copy(alpha = if (p.installed) 0.12f else 0.06f)).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            when {
                p.installed -> Box(Modifier.size(20.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Brand.Cyan, Brand.Violet))), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
                p.downloading -> CircularProgressIndicator(progress = { progress.coerceAtLeast(0.03f) }, modifier = Modifier.size(20.dp), color = Brand.Cyan, trackColor = Color.White.copy(alpha = 0.15f), strokeWidth = 2.5.dp, strokeCap = StrokeCap.Round)
                else -> Icon(p.part.icon(), contentDescription = null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(p.part.title, color = Color.White.copy(alpha = if (p.installed) 1f else 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** The slim version for Record: you can record now; here's what transcription still needs. */
@Composable
fun SetupBanner(state: SetupState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(Brand.NavyLift, Brand.Navy)))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp).testTag("setup_banner"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.downloading) CircularProgressIndicator(progress = { state.progress }, modifier = Modifier.size(18.dp), color = Brand.Cyan, trackColor = Color.White.copy(alpha = 0.15f), strokeWidth = 2.dp)
        else Icon(if (state.thinkingOnly) Icons.Filled.Warning else Icons.Filled.GraphicEq, contentDescription = null, tint = if (state.thinkingOnly) Color(0xFFFBBF24).forTheme() else Brand.Cyan, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    state.downloading -> "Getting ready to transcribe… ${(state.progress * 100).toInt()}%"
                    state.part(SetupPart.HEAR).languageMismatch -> "You can record now. ${state.headline}: add Hearing for ${SetupGuide.languageName(state.part(SetupPart.HEAR).language)}"
                    !state.part(SetupPart.HEAR).installed -> "You can record now. Transcripts need Hearing"
                    else -> "Add ${state.missingTitles} for full notes"
                },
                color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium
            )
            if (!state.downloading) Text("Tap to get Hearing · ${SetupGuide.formatBytes(state.essentialBytes)}", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        }
    }
}
