package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.feature.work.alive.CityTower
import com.craftflowtechnologies.meetingmind.feature.work.alive.weekSkyBrush
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** One project as the city panel draws it: a tower in its colour, sized by [activity] and lit by [open] items. */
internal data class AliveCityTower(
    val id: String,
    val label: String,
    val color: Color,
    val activity: Float,
    val open: Int,
    val attention: Boolean
)

/**
 * Activity from the last time a project was touched: 1 when it was touched today, fading to 0 over [days] days.
 * A project never touched reads as 0, so its tower is the shortest.
 */
internal fun aliveActivity(lastActivity: Long?, now: Long, days: Int = 14): Float {
    if (lastActivity == null) return 0f
    val daysAgo = (now - lastActivity).coerceAtLeast(0L).toFloat() / 86_400_000f
    return (1f - daysAgo / days).coerceIn(0f, 1f)
}

/**
 * The city panel on Work › Projects: a sky with one tower per project. Taller means busier, lit windows are open
 * items, and a red beacon marks a project that needs attention. Tapping a tower selects it ([onSelect]).
 */
@Composable
internal fun AliveProjectsCity(
    towers: List<AliveCityTower>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    Column(
        modifier
            .fillMaxWidth()
            .height(224.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(weekSkyBrush())
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp)
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceRaised.copy(alpha = 0.78f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                "Taller means busier. Lit windows are open items.",
                color = c.ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            towers.forEach { t ->
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CityTower(
                        color = t.color,
                        activity = t.activity,
                        open = t.open,
                        attention = t.attention,
                        selected = t.id == selectedId,
                        label = t.label,
                        modifier = Modifier.fillMaxWidth(0.62f).widthIn(max = 64.dp).weight(1f),
                        onClick = { onSelect(t.id) }
                    )
                    Text(
                        t.label,
                        color = if (t.id == selectedId) c.ink else c.inkSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = if (t.id == selectedId) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}
