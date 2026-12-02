package com.craftflowtechnologies.meetingmind.feature.learn.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** The three views of one lecture: its note, its study lesson and its practice round. */
enum class LectureTab(val label: String) { NOTES("Notes"), STUDY("Study"), PRACTICE("Practice") }

/**
 * The lecture's view switch, shown at the top of both the study lesson and the lecture's note, so the two read as
 * one thing. [selected] is drawn as the raised pill. Each tab is 48 dp tall and announces itself as a tab.
 *
 * [practiceCount] is shown after "Practice" when known. Pass [showPractice] = false where no practice round is
 * known (the note editor): the switch then has two tabs.
 */
@Composable
fun LectureTabs(
    selected: LectureTab,
    onSelect: (LectureTab) -> Unit,
    modifier: Modifier = Modifier,
    practiceCount: Int? = null,
    showPractice: Boolean = true
) {
    val c = MM.colors
    val tabs = if (showPractice) LectureTab.entries.toList() else listOf(LectureTab.NOTES, LectureTab.STUDY)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp + MM.space.xs * 2)
            .clip(MM.radius.pill)
            .background(c.track)
            .padding(MM.space.xs)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == selected
            val label = when {
                tab == LectureTab.PRACTICE && practiceCount != null -> "${tab.label} · $practiceCount"
                else -> tab.label
            }
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = MMSize.minTouch)
                    .clip(MM.radius.pill)
                    .then(if (isSelected) Modifier.shadow(1.dp, MM.radius.pill).background(c.surface, MM.radius.pill) else Modifier)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { if (!isSelected) onSelect(tab) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MM.type.bodyStrong.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold),
                    color = if (isSelected) c.ink else c.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = MM.space.s)
                )
            }
        }
    }
}
