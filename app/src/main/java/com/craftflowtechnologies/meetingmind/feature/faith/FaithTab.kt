package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable

/**
 * The Faith tab opens in the Faith world, as Personal opens in its own. [page] is the flat Faith home:
 * reached from the world, and all there is on a phone that can't draw it. Which one is showing is kept
 * while another screen is visited.
 */
@Composable
fun FaithTab(
    world: @Composable (showPage: () -> Unit) -> Unit,
    page: @Composable (showWorld: () -> Unit) -> Unit
) {
    var onPage by rememberSaveable { mutableStateOf(false) }
    val available = worldAvailable()
    if (available && !onPage) {
        world { onPage = true }
    } else {
        BackHandler(enabled = available) { onPage = false }
        page { onPage = false }
    }
}
