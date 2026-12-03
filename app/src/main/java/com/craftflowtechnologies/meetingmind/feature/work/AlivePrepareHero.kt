package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveAvatar
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTitle
import com.craftflowtechnologies.meetingmind.feature.work.alive.drawTower
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInitials
import com.craftflowtechnologies.meetingmind.feature.work.alive.drawCity
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors

/**
 * The Prepare sky: a blue meeting sky with the far city, the meeting's own tower lit at the right, and a beacon on
 * top (drawn as [DaySkyline] draws the next tower). The title, the time and the guests sit on the left. Still under
 * reduced motion; the beacon breathes otherwise.
 */
@Composable
internal fun AlivePrepareHero(
    headline: String,
    subtitle: String?,
    countdown: String?,
    guests: List<String>,
    isSheet: Boolean,
    onBack: () -> Unit,
    onOpenFull: (() -> Unit)?
) {
    val dark = MM.colors.isDark
    val ink = if (dark) WorkAliveColors.OnScene else WorkAliveColors.PrepareSkyInk
    val reduced = rememberAliveReducedMotion()
    val beacon = if (reduced) 1f else rememberInfiniteTransition(label = "prepare-beacon").animateFloat(
        0.4f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "prepare-beacon"
    ).value
    val avatarColors = listOf(WorkAliveColors.KindTheyOwe, WorkAliveColors.KindChange, WorkAliveColors.KindDecision, WorkAliveColors.KindQuestion)

    Box(Modifier.fillMaxWidth().height(288.dp)) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(
                Brush.verticalGradient(
                    if (dark) listOf(WorkAliveColors.PrepareSkyTopNight, WorkAliveColors.PrepareSkyMidNight, WorkAliveColors.PrepareSkyBottomNight)
                    else listOf(WorkAliveColors.PrepareSkyTop, WorkAliveColors.PrepareSkyMid, WorkAliveColors.PrepareSkyBottom)
                )
            )
            drawCity(
                if (dark) WorkAliveColors.CityFarNight else WorkAliveColors.CityFarDay,
                if (dark) WorkAliveColors.CityNearNight else WorkAliveColors.CityNearDay,
                seed = 4, maxHeightFraction = 0.2f
            )
            val w = 64.dp.toPx()
            val h = 176.dp.toPx()
            val left = size.width - 54.dp.toPx() - w
            val top = size.height - h
            drawTower(left, top, w, h, body = WorkAliveColors.TowerAhead, deep = WorkAliveColors.TowerAheadDeep, lit = 0.7f)
            val cx = left + w / 2f
            drawLine(WorkAliveColors.OnScene.copy(alpha = 0.8f), Offset(cx, top), Offset(cx, top - 16.dp.toPx()), strokeWidth = 2.dp.toPx())
            drawCircle(WorkAliveColors.BeaconGlow.copy(alpha = 0.4f * beacon), radius = 11.dp.toPx(), center = Offset(cx, top - 18.dp.toPx()))
            drawCircle(WorkAliveColors.Beacon, radius = 4.5.dp.toPx(), center = Offset(cx, top - 18.dp.toPx()))
        }

        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (isSheet) Modifier else Modifier.statusBarsPadding())
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    if (isSheet) Icon(Icons.Filled.Close, contentDescription = "Close", tint = ink)
                    else Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ink)
                }
                Spacer(Modifier.weight(1f))
                countdown?.let {
                    Text(
                        it,
                        color = ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(WorkAliveColors.SceneGlassStrong)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("prepare_countdown")
                    )
                }
                onOpenFull?.let {
                    Spacer(Modifier.width(4.dp))
                    AliveRowAction("Open full screen", it, Modifier.testTag("prepare_open_full"))
                }
            }

            Column(Modifier.padding(start = 20.dp, end = 130.dp, top = 12.dp)) {
                AliveEyebrow("Prepare", color = ink.copy(alpha = 0.85f))
                AliveTitle(headline, color = ink, size = 32, modifier = Modifier.padding(top = 4.dp))
                subtitle?.let {
                    Text(it, color = ink.copy(alpha = 0.85f), fontSize = 13.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (guests.isNotEmpty()) {
                    Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        guests.take(4).forEachIndexed { i, name ->
                            AliveAvatar(aliveInitials(name), avatarColors[i % avatarColors.size], size = 34.dp)
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            guests.joinToString(", "), color = ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
