package com.craftflowtechnologies.meetingmind.feature.youtube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoment
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoments
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/**
 * The moments as a deck in the hand: each is kept or let go, by swipe or by button.
 * [onDone] gets the kept ones, in the order the video said them.
 */
@Composable
internal fun YouTubeMomentsDeck(
    title: String,
    moments: List<YouTubeMoment>,
    onPlay: (Long) -> Unit,
    onDone: (List<YouTubeMoment>) -> Unit
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val kept = rememberSaveable(saver = androidx.compose.runtime.saveable.listSaver(save = { it.toList() }, restore = { it.toMutableList() })) { mutableListOf<Int>() }
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val reduced = MM.motion.reduced

    fun decide(keep: Boolean) {
        if (index >= moments.size) return
        if (keep) kept += index
        scope.launch {
            if (!reduced) drag.animateTo(if (keep) 1200f else -1200f, spring(stiffness = 300f))
            index++
            drag.snapTo(0f)
        }
    }

    val done = index >= moments.size
    YouTubeStage(
        eyebrow = title,
        title = if (done) "${kept.size} kept" else "Moments worth keeping",
        modifier = Modifier.testTag("youtube_moments"),
        navigationIcon = Icons.Rounded.Close,
        navigationLabel = "Skip to the note",
        onNavigate = { onDone(kept.map { moments[it] }) },
        scene = {
            if (done) {
                StageCompanion(
                    if (kept.isEmpty()) "All good. The whole note is still there." else "Lovely choices. They go at the top of your note.",
                    CompanionState.CELEBRATING, size = 120.dp
                )
                Confetti(if (kept.isEmpty()) null else kept.size)
            } else {
                Box(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 28.dp, vertical = 16.dp), contentAlignment = Alignment.Center) {
                    // Up to two cards waiting behind the one in hand.
                    for (back in minOf(2, moments.lastIndex - index) downTo 0) {
                        val m = moments[index + back]
                        val front = back == 0
                        Surface(
                            color = MM.colors.surface,
                            shape = MM.radius.card,
                            border = BorderStroke(1.dp, MM.colors.line),
                            shadowElevation = (10 - back * 3).dp,
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth()
                                .heightIn(min = 220.dp, max = 320.dp)
                                .graphicsLayer {
                                    translationY = back * 16.dp.toPx()
                                    val s = 1f - back * 0.05f
                                    scaleX = s
                                    scaleY = s
                                    if (front) {
                                        translationX = drag.value
                                        rotationZ = drag.value / 40f
                                        rotationY = (drag.value / 24f).coerceIn(-25f, 25f)
                                        cameraDistance = 12f * density
                                    }
                                }
                                .then(
                                    if (front) Modifier.testTag("youtube_moment_card").pointerInput(index) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                when {
                                                    drag.value > size.width * 0.25f -> decide(true)
                                                    drag.value < -size.width * 0.25f -> decide(false)
                                                    else -> scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.6f)) }
                                                }
                                            },
                                            onHorizontalDrag = { change, amount -> change.consume(); scope.launch { drag.snapTo(drag.value + amount) } }
                                        )
                                    } else Modifier
                                )
                        ) {
                            Column(Modifier.verticalScroll(rememberScrollState()).padding(22.dp)) {
                                Text("MOMENT ${index + back + 1} OF ${moments.size}", style = MM.type.overline, color = MM.colors.inkMuted)
                                Spacer(Modifier.height(MM.space.s))
                                Text(m.title, style = MM.type.title, color = MM.colors.ink)
                                Spacer(Modifier.height(MM.space.s))
                                Text(m.detail, style = MM.type.body, color = MM.colors.inkSecondary)
                                Spacer(Modifier.height(MM.space.s))
                                TextButton(onClick = { onPlay(m.startMs) }, enabled = front) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MM.colors.accent)
                                    Text("Play at ${YouTubeMoments.stamp(m.startMs)}", style = MM.type.secondary, color = MM.colors.accent)
                                }
                            }
                        }
                    }
                }
            }
        },
        panel = {
            if (done) {
                StageButton("Open my note", { onDone(kept.map { moments[it] }) }, modifier = Modifier.testTag("youtube_open_note"))
            } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { decide(false) }, shape = CircleShape,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("youtube_let_go")
                ) { Text("Let it go", style = MM.type.bodyStrong, color = MM.colors.inkSecondary) }
                StageButton("Keep it", { decide(true) }, modifier = Modifier.weight(1f).testTag("youtube_keep"), gold = true)
            }
        }
    )
}
