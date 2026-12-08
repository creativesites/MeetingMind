package com.craftflowtechnologies.meetingmind.feature.work.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.stats.Momentum
import com.craftflowtechnologies.meetingmind.core.work.stats.Streak
import com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** The words on the streak and momentum chips. Pure, so the rules are tested on the JVM. */
internal object WorkStatLabels {
    fun streak(s: Streak): String = when (s.length) {
        0 -> "Start a streak today"
        1 -> "1-day streak"
        else -> "${s.length}-day streak"
    }

    fun momentum(m: Momentum): String {
        if (m.thisWeek == 0 && m.lastWeek == 0) return "Nothing done this week yet"
        val change = m.changePercent ?: return "${m.thisWeek} this week"
        return when {
            change > 0 -> "${m.thisWeek} this week · +$change% on last week"
            change < 0 -> "${m.thisWeek} this week · $change% on last week"
            else -> "${m.thisWeek} this week · level with last week"
        }
    }
}

/** The streak and momentum chips under the skyline. Momentum is left out until the stats have loaded. */
@Composable
internal fun WorkStatChips(streak: Streak, momentum: Momentum?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().testTag("work_home_chips"), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        StatChip(WorkStatLabels.streak(streak), MM.colors.goldWash, MM.colors.goldInk, Modifier.testTag("work_home_streak"))
        momentum?.let {
            StatChip(WorkStatLabels.momentum(it), MM.colors.accentWash, MM.colors.accent, Modifier.testTag("work_home_momentum"))
        }
    }
}

@Composable
private fun StatChip(text: String, background: androidx.compose.ui.graphics.Color, ink: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Box(
        modifier.clip(MM.radius.pill).background(background).padding(horizontal = MM.space.m, vertical = MM.space.s)
    ) {
        Text(text, style = MM.type.caption, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The "Drop it in" bar: a paste-style input row. Tapping it calls [onClick]; the Drop it in screen is built by another
 * part of the app, so the caller decides where it goes.
 */
@Composable
internal fun DropItInBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(MM.radius.card).background(MM.colors.ink)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(MM.space.m).testTag("work_home_drop_it_in"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MM.colors.onInk.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = MM.colors.onInk)
        }
        Column(Modifier.weight(1f)) {
            Text("Drop it in", style = MM.type.bodyStrong, color = MM.colors.onInk)
            Text(
                "Paste from Claude, ChatGPT or an email. I'll file it.",
                style = MM.type.caption, color = MM.colors.onInk.copy(alpha = 0.75f), maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** A text link to book a meeting in the scheduler, with a full-height touch target. */
@Composable
internal fun BookMeetingLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = MMSize.minTouch).clickable(role = Role.Button, onClick = onClick).testTag("work_home_book_meeting"),
        contentAlignment = Alignment.CenterStart
    ) {
        Text("Book a meeting", style = MM.type.bodyStrong, color = MM.colors.accent)
    }
}
