package com.craftflowtechnologies.meetingmind.feature.paywall

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * The first weekly review's one quiet line: what Pro would add that week, with the real meeting count. It sits under
 * the review, is shown once, and the X closes it for good. The caller decides whether it may show ([PaywallGate]).
 */
@Composable
fun WeeklyReviewProLine(meetings: Int, onSeePro: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = c.surfaceRaised,
        border = BorderStroke(1.dp, c.lineSoft),
        modifier = modifier.fillMaxWidth().padding(horizontal = MM.space.l).testTag("weekly_review_pro_line")
    ) {
        Row(Modifier.padding(start = MM.space.m, end = MM.space.xs, top = MM.space.xs, bottom = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.moment_weekly_line, meetings),
                    style = MM.type.secondary,
                    color = c.ink
                )
            }
            TextButton(onClick = onSeePro, modifier = Modifier.heightIn(min = 44.dp).testTag("weekly_review_see_pro")) {
                Text(stringResource(R.string.moment_weekly_see_pro), style = MM.type.bodyStrong, color = c.accent)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp).testTag("weekly_review_pro_close")) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.moment_weekly_close), tint = c.inkMuted)
            }
        }
    }
}
