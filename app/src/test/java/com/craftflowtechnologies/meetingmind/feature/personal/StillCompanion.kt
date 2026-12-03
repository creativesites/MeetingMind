package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion

/** Zuri drawn on the Canvas in its static pose, so screenshots of Personal are deterministic. */
@Composable
fun StillCompanion(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCompanionForceCanvas provides true, LocalCompanionReducedMotion provides true) { content() }
}

/** [com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame] with a still companion. */
@Composable
fun StillFrame(dark: Boolean, content: @Composable () -> Unit) =
    com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame(dark) { StillCompanion(content) }
