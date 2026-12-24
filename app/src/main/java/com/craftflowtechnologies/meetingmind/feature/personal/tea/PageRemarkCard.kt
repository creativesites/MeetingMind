package com.craftflowtechnologies.meetingmind.feature.personal.tea

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** Zuri's word about a page, with a way to talk it over or wave it off. */
@Composable
fun PageRemarkCard(said: Said, onTalk: (() -> Unit)?, onDismiss: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = MM.colors
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surface).border(1.dp, colors.line, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp).testTag("zuri_remark").semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("Zuri", color = colors.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Text(said.line, color = colors.ink, fontFamily = InterFamily, fontSize = 15.sp)
        if (onTalk != null || onDismiss != null) Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable fun word(label: String, tag: String, onClick: () -> Unit) = Text(
                label, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).heightIn(min = 40.dp).padding(vertical = 10.dp).testTag(tag)
            )
            onTalk?.let { word("Talk it over", "zuri_remark_talk", it) }
            onDismiss?.let { word("Not now", "zuri_remark_dismiss", it) }
        }
    }
}
