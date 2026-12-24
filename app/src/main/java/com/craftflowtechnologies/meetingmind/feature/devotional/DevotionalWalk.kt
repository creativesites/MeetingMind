package com.craftflowtechnologies.meetingmind.feature.devotional

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ai.voice.VoiceSection
import com.craftflowtechnologies.meetingmind.core.devotional.Devotional
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalOrigin
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.WalkScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.WalkStop
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldAction
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldCard
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldPlace
import com.craftflowtechnologies.meetingmind.ui.theme.MM

internal data class WalkPart(val stop: WalkStop, val text: String)

/** Today's devotional as stations, in the order the page has them. A part with nothing in it is left out. */
internal fun walkParts(d: Devotional): List<WalkPart> {
    fun join(vararg parts: String?) = parts.filterNotNull().filter { it.isNotBlank() }.joinToString("\n\n")
    return listOf(
        WalkPart(WalkStop.SCRIPTURE, join(d.scripture.joinToString("; ") { it.display() }, d.keyText)),
        WalkPart(WalkStop.REFLECTION, join(*d.reflection.toTypedArray())),
        WalkPart(WalkStop.TODAY, join(*d.application.toTypedArray(), d.liveItToday, d.question)),
        WalkPart(WalkStop.PRAYER, join(d.prayer)),
        WalkPart(WalkStop.WORD, join(d.motivation, d.insight?.let { "${it.text}\n${it.attribution}" }))
    ).filter { it.text.isNotBlank() }
}

private fun WalkStop.voice() = when (this) {
    WalkStop.SCRIPTURE -> VoiceSection.SCRIPTURE
    WalkStop.REFLECTION -> VoiceSection.REFLECTION
    WalkStop.TODAY -> VoiceSection.APPLY
    WalkStop.PRAYER -> VoiceSection.PRAYER
    WalkStop.WORD -> VoiceSection.WORD
}

/**
 * Today's devotional walked a station at a time. "The whole devotional" is the page as it was, with
 * every control; a care page is never turned into a walk.
 */
@Composable
fun DevotionalWalk(
    viewModel: DevotionalViewModel,
    state: DevotionalUiState,
    onBack: () -> Unit,
    onReadPassage: (ScriptureReference) -> Unit,
    classic: @Composable () -> Unit
) {
    LaunchedEffect(Unit) { viewModel.ensureToday() }
    val today = state.today
    if (today?.devotional?.origin == DevotionalOrigin.CARE) { classic(); return }
    today?.let { t -> LaunchedEffect(t.note.id) { viewModel.opened(t) } }
    val parts = remember(today?.devotional) { today?.devotional?.let(::walkParts).orEmpty() }
    var step by rememberSaveable(today?.note?.id) { mutableIntStateOf(0) }
    val at = step.coerceIn(0, maxOf(0, parts.lastIndex))
    val scene = remember(parts, at) { WalkScene(parts.map { it.stop }, at) }
    val part = parts.getOrNull(at)

    val card = if (part == null) WorldCard(
        "Today’s devotional", if (state.writing || state.loading) "Getting it ready." else "Open it to begin.", everything = "Open the devotional"
    ) else WorldCard(
        title = today!!.devotional.title,
        line = "${part.stop.title} · ${at + 1} of ${parts.size}",
        actions = buildList {
            if (at < parts.lastIndex) add(WorldAction("Walk on", "walk_next", primary = true) { step = at + 1 })
            if (at > 0) add(WorldAction("Back", "walk_back") { step = at - 1 })
            if (part.stop == WalkStop.SCRIPTURE) today.devotional.scripture.firstOrNull()?.let { ref -> add(WorldAction("Read the passage", "walk_passage") { onReadPassage(ref) }) }
            if (today.devotional.origin != DevotionalOrigin.MINE) add(WorldAction("Listen", "walk_listen") { viewModel.listen(part.stop.voice(), true) })
        },
        everything = "The whole devotional",
        extra = {
            Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(remember(at) { androidx.compose.foundation.ScrollState(0) }).testTag("walk_text")) {
                SelectionContainer { Text(part.text, style = MM.type.body, color = MM.colors.ink) }
            }
        }
    )
    WorldPlace(
        name = "faith_walk", scene = scene, aboveBar = false, onBack = onBack, card = card,
        onTap = { if (it.kind == WorldTap.Kind.PAGE) it.id.toIntOrNull()?.let { i -> step = i } }, classic = classic
    )
}
