package com.craftflowtechnologies.meetingmind.core.ui.work

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMElevation
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** One destination in a vertical's bottom bar. [key] names it in [VerticalBar]'s selection and test tags. */
data class VerticalBarItem(val key: String, val label: String, val icon: ImageVector)

/**
 * Work's bottom bar: the shared space bar ([com.craftflowtechnologies.meetingmind.core.ui.SpaceBar]),
 * docked and labelled so it is never mistaken for the app's main bar.
 *
 * An optional leading Home button ([homeItem]) leaves the vertical and returns to the main home.
 * Test tags: `vbar_<key>` for each item and `vbar_home` for the Home button.
 *
 * @param selected the [VerticalBarItem.key] of the current destination.
 * @param onSelect called with the key of the tapped item (including the selected one).
 * @param homeItem called when the Home button is tapped; null hides the button.
 */
@Composable
fun VerticalBar(
    items: List<VerticalBarItem>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    homeItem: (() -> Unit)? = null,
    /** A filled action between the places (Work's Zuri). Null leaves the bar as places only. */
    action: com.craftflowtechnologies.meetingmind.core.ui.SpaceBarAction? = null
) {
    // Work's places, on the one bar every space shares (core/ui/SpaceBar.kt).
    com.craftflowtechnologies.meetingmind.core.ui.SpaceBar(
        space = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK,
        items = items, selected = selected, onSelect = onSelect, onHome = homeItem, modifier = modifier, action = action
    )
}
