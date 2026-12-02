package com.craftflowtechnologies.meetingmind.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.navigation.SpaceStyle
import com.craftflowtechnologies.meetingmind.core.ui.work.VerticalBarItem
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** A filled action in a space's bar (Personal's ＋), drawn between its places. */
data class SpaceBarAction(val label: String, val icon: ImageVector, val container: Color, val content: Color, val onClick: () -> Unit)

/**
 * The bottom bar inside a space (Work, Learning, Faith, Personal). It is deliberately unlike the
 * app's main bar ([AppBottomNavigationBar], a floating pill of icons on the homes) so a person always
 * knows where they are:
 *
 * - docked along the bottom edge, full width, on the surface colour;
 * - a labelled **Home** first, set apart by a divider, which leaves the space;
 * - every place labelled, the current one marked in the space's own colour.
 *
 * Every space uses this same bar, so learning it once is enough. Test tags: `vbar_home`,
 * `vbar_<key>` for each place and `vbar_action` for the action.
 */
@Composable
fun SpaceBar(
    space: NotebookSpace,
    items: List<VerticalBarItem>,
    selected: String?,
    onSelect: (String) -> Unit,
    /** Leaves the space for the main home. Null hides it (a sub-screen that has its own back). */
    onHome: (() -> Unit)?,
    modifier: Modifier = Modifier,
    action: SpaceBarAction? = null,
    /** Where the action sits among the places; the middle by default. */
    actionIndex: Int = items.size / 2
) {
    val colors = MM.colors
    val tint = SpaceStyle.tint(space)
    Surface(color = colors.surface, shadowElevation = 6.dp, modifier = modifier.fillMaxWidth().testTag("space_bar_${space.name.lowercase()}")) {
        Column {
            HorizontalDivider(thickness = 1.dp, color = colors.line)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 64.dp).padding(horizontal = 4.dp).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onHome != null) {
                    Place(label = "Home", icon = Icons.Rounded.Home, selected = false, tint = tint, tag = "vbar_home", onClick = onHome, role = Role.Button)
                    Box(Modifier.width(1.dp).height(28.dp).background(colors.line))
                }
                items.forEachIndexed { i, item ->
                    if (action != null && i == actionIndex) ActionButton(action)
                    Place(
                        label = item.label, icon = item.icon, selected = item.key == selected, tint = tint,
                        tag = "vbar_${item.key}", onClick = { onSelect(item.key) }, role = Role.Tab
                    )
                }
                if (action != null && actionIndex >= items.size) ActionButton(action)
            }
        }
    }
}

@Composable
private fun RowScope.Place(label: String, icon: ImageVector, selected: Boolean, tint: Color, tag: String, onClick: () -> Unit, role: Role) {
    val colors = MM.colors
    Column(
        Modifier.weight(1f).heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = role, onClick = onClick)
            .testTag(tag).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            Modifier.width(52.dp).height(28.dp).clip(RoundedCornerShape(14.dp))
                .background(if (selected) tint.copy(alpha = if (colors.isDark) 0.24f else 0.14f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = if (selected) tint else colors.inkSecondary, modifier = Modifier.size(20.dp)) }
        Text(
            label, fontFamily = InterFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.ink else colors.inkSecondary
        )
    }
}

@Composable
private fun RowScope.ActionButton(action: SpaceBarAction) {
    Box(
        Modifier.weight(1f).heightIn(min = 56.dp)
            .semantics { contentDescription = action.label }
            .testTag("vbar_action"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(action.container).clickable(role = Role.Button, onClickLabel = action.label, onClick = action.onClick),
            contentAlignment = Alignment.Center
        ) { Icon(action.icon, contentDescription = null, tint = action.content, modifier = Modifier.size(22.dp)) }
    }
}

