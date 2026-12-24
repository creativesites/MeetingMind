package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.SettingsWorld
import androidx.compose.runtime.remember

/** One place in Work that is not among the five at the foot. */
internal data class MorePlace(val key: String, val title: String, val sub: String)

/** Everything in Work that is not used every day, one tap from Today. */
@Composable
internal fun MorePage(places: List<MorePlace>, open: (String) -> Unit, back: () -> Unit, nav: RoomNav) {
    val scene = remember { SettingsWorld() }
    RoomPage("More", "room_more_page", scene, RoomTab.TODAY, nav, back, windowShare = .24f) {
        Lead("More", "The rest of Work.")
        RowList(places) { p -> LineRow(p.title, p.sub, Modifier.testTag("more_${p.key}"), onClick = { open(p.key) }) }
    }
}
