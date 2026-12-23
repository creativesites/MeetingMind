package com.craftflowtechnologies.meetingmind.feature.youtube

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.youtube.VideoWorld
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoments
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubePreviews
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenScene
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Plant
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * The video as a place to walk through: a path in the order it was said, one bud per moment.
 * Opening a bud makes it bloom and shows what was meant, when, and the words around it. "Test me"
 * holds the answer back until the person has had a go.
 */
@Composable
internal fun VideoWorldScreen(
    state: VideoNoteState,
    onClose: () -> Unit,
    onPlay: (Long) -> Unit,
    onFind: (Long) -> Unit,
    onPlant: (String, com.craftflowtechnologies.meetingmind.core.practice.Rhythm) -> Unit
) {
    val moments = state.moments
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    var testing by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable { mutableIntStateOf(-1) }
    val palette = stagePalette()
    val reduced = MM.motion.reduced
    val all = VideoWorld.allFound(moments, state.found)
    val count = moments.count { it.startMs in state.found }
    val path = rememberLazyListState()

    fun open(i: Int) {
        selected = i
        shown = -1
        if (!testing) onFind(moments[i].startMs)
    }
    LaunchedEffect(selected) {
        if (selected >= 0) { if (reduced) path.scrollToItem(selected) else path.animateScrollToItem(selected) }
    }

    Box(Modifier.fillMaxSize().testTag("video_world")) {
        GardenScene(palette, fireflies = count, animate = !reduced, modifier = Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(state.title, style = MM.type.secondary, color = palette.inkSoft, maxLines = 1)
                    Text("$count of ${moments.size} found", style = MM.type.title, color = palette.ink, modifier = Modifier.semantics { heading() })
                }
                FilterChip(
                    selected = testing,
                    onClick = { testing = !testing; shown = -1 },
                    label = { Text("Test me", style = MM.type.secondary) },
                    modifier = Modifier.testTag("world_test_me")
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("world_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Back to the note", tint = palette.ink)
                }
            }
            // The video floats over its own path, its bar showing how far along you are.
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 40.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                val at = moments.getOrNull(selected)?.startMs
                val length = maxOf(state.spoken.lastOrNull()?.first ?: 0L, moments.maxOfOrNull { it.startMs } ?: 0L, 1L)
                state.video?.let { video ->
                    VideoScreen3D(
                        YouTubePreviews.thumbnailUrl(video.videoId), state.title,
                        Modifier.clickable(onClickLabel = "Play on YouTube") { onPlay(at ?: 0L) }.testTag("world_screen"),
                        progress = (at ?: 0L).toFloat() / length
                    )
                }
            }
            LazyRow(state = path, modifier = Modifier.fillMaxWidth().height(230.dp).testTag("world_path")) {
                itemsIndexed(moments) { i, m ->
                    Station(
                        number = i + 1,
                        time = YouTubeMoments.stamp(m.startMs),
                        found = m.startMs in state.found,
                        here = i == selected,
                        onClick = { open(i) }
                    )
                }
            }
            Surface(
                color = MM.colors.surface,
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 360.dp)
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp)) {
                    val m = moments.getOrNull(selected)
                    if (m == null) {
                        StageCompanion(
                            if (all) "You've walked the whole video." else "Tap a bud. I'll show you what was said there.",
                            if (all) CompanionState.CELEBRATING else CompanionState.CURIOUS,
                            size = 80.dp
                        )
                    } else {
                        Text(m.title, style = MM.type.title, color = MM.colors.ink)
                        if (testing && shown != selected) {
                            Text("Say what you think they meant, then look.", style = MM.type.body, color = MM.colors.inkSecondary)
                            Spacer(Modifier.height(MM.space.s))
                            StageButton("Show me", { shown = selected; onFind(m.startMs) }, modifier = Modifier.testTag("world_show"), gold = true)
                        } else {
                            Text(m.detail, style = MM.type.body, color = MM.colors.ink)
                            val said = VideoWorld.saidAround(state.spoken, m.startMs)
                            if (said.isNotEmpty()) {
                                Text("WHAT WAS SAID", style = MM.type.overline, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 10.dp))
                                said.forEach { (ms, line) ->
                                    Text("${YouTubeMoments.stamp(ms)}  $line", style = MM.type.secondary, color = MM.colors.inkSecondary)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onPlay(m.startMs) }, modifier = Modifier.testTag("world_play")) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MM.colors.accent)
                                Text("Play at ${YouTubeMoments.stamp(m.startMs)}", style = MM.type.secondary, color = MM.colors.accent)
                            }
                            Spacer(Modifier.weight(1f))
                            VideoWorld.nextUnfound(moments, state.found, selected)?.takeIf { it != selected }?.let { next ->
                                TextButton(onClick = { open(next) }, modifier = Modifier.testTag("world_next")) {
                                    Text("Walk on", style = MM.type.bodyStrong, color = MM.colors.accent)
                                }
                            }
                        }
                    }
                    if (all && state.toTry.isNotEmpty()) {
                        Text("Now put one to use", style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.padding(vertical = 8.dp))
                        state.toTry.forEach { SeedPacket(it, it in state.planted, onPlant) }
                    }
                }
            }
        }
        Confetti(if (all) moments.size else null)
    }
}

/** One stop on the path: a plant that blooms once opened, its time on a marker, Zuri when you're there. */
@Composable
private fun Station(number: Int, time: String, found: Boolean, here: Boolean, onClick: () -> Unit) {
    val reduced = MM.motion.reduced
    val grow by animateFloatAsState(if (found) 1f else 0.72f, if (reduced) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.4f), label = "bloom")
    Column(
        Modifier
            .width(132.dp)
            .height(230.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("world_station_$number")
            .semantics { contentDescription = "Moment $number at $time, ${if (found) "opened" else "not opened yet"}" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        if (here) StageCompanion(null, CompanionState.PROUD, size = 56.dp)
        Plant(
            PlantLook(leaves = if (found) 5 else 2, bud = !found, bloom = found, glowing = here),
            animate = !reduced,
            swayOffset = number,
            modifier = Modifier.size(width = 84.dp, height = 112.dp).graphicsLayer {
                scaleX = grow
                scaleY = grow
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            }
        )
        val surface = MM.colors.surface
        Box(Modifier.fillMaxWidth().height(16.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                drawLine(
                    surface.copy(alpha = 0.85f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f),
                    strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx()))
                )
                drawCircle(GardenColors.Gold, radius = if (here) 8.dp.toPx() else 5.dp.toPx(), center = center)
            }
        }
        Surface(color = surface, shape = CircleShape, border = BorderStroke(1.dp, MM.colors.line), modifier = Modifier.padding(bottom = 8.dp)) {
            Text(time, style = MM.type.caption, color = MM.colors.ink, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
        }
    }
}

/** The way into the world, at the top of the note. */
@Composable
internal fun WorldPortal(found: Int, total: Int, onOpen: () -> Unit) {
    val palette = stagePalette()
    Surface(
        onClick = onOpen,
        shape = MM.radius.card,
        color = palette.skyMid,
        modifier = Modifier.fillMaxWidth().testTag("video_world_portal")
    ) {
        Box(Modifier.fillMaxWidth().height(132.dp)) {
            GardenScene(palette, fireflies = found, animate = false, modifier = Modifier.fillMaxSize())
            Row(Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 6.dp)) {
                repeat(total.coerceAtMost(4)) { i ->
                    Plant(PlantLook(leaves = 3, bud = i >= found, bloom = i < found), animate = false, modifier = Modifier.size(width = 36.dp, height = 56.dp))
                }
            }
            Column(Modifier.padding(16.dp)) {
                Text("Walk through the video", style = MM.type.title, color = palette.ink)
                Text(if (found == 0) if (total == 1) "1 moment is waiting" else "$total moments are waiting" else "$found of $total found", style = MM.type.caption, color = palette.inkSoft)
            }
        }
    }
}
