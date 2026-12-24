package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldView
import com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * A world above and a page below, for places where a person reads or types. The page takes what it
 * needs up to two thirds of the screen and moves above the keyboard; without the world it is the
 * whole screen. [sheetKey] starts the scroll again at the top when what is shown changes.
 */
@Composable
internal fun SceneAndSheet(
    scene: WorldScene,
    title: String,
    onBack: () -> Unit,
    sheetKey: Any,
    onTap: (WorldTap) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MM.colors
    val world = worldAvailable()
    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        if (world) Box(Modifier.weight(1f).fillMaxWidth()) { WorldView(scene, Modifier.fillMaxSize(), cardShare = 0f, onTap = onTap) }
        val max = (LocalConfiguration.current.screenHeightDp * .66f).dp
        val scroll = androidx.compose.runtime.key(sheetKey) { rememberScrollState() }
        Column(
            (if (world) Modifier.heightIn(max = max) else Modifier.fillMaxSize().statusBarsPadding())
                .fillMaxWidth().background(c.surface).verticalScroll(scroll).navigationBarsPadding()
                .padding(horizontal = MM.space.l, vertical = MM.space.m).testTag("sheet"),
            verticalArrangement = Arrangement.spacedBy(MM.space.m)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.inkSecondary) }
                Text(title, style = MM.type.title, color = c.ink, modifier = Modifier.semantics { heading() })
            }
            content()
        }
    }
}
