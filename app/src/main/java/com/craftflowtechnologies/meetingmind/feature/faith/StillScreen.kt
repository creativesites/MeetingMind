package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** A line to be still with. The words are the World English Bible's (public domain), bundled so this works anywhere. */
data class StillVerse(val reference: String, val text: String)

val STILL_VERSES = listOf(
    StillVerse("Psalm 46:10", "Be still, and know that I am God."),
    StillVerse("Psalm 62:5", "My soul, wait in silence for God alone, for my expectation is from him."),
    StillVerse("Isaiah 26:3", "You will keep whoever’s mind is steadfast in perfect peace, because he trusts in you."),
    StillVerse("Matthew 11:28", "Come to me, all you who labor and are heavily burdened, and I will give you rest."),
    StillVerse("Psalm 121:1-2", "I will lift up my eyes to the hills. Where does my help come from? My help comes from Yahweh, who made heaven and earth."),
    StillVerse("Lamentations 3:22-23", "It is because of Yahweh’s loving kindnesses that we are not consumed, because his mercies don’t fail. They are new every morning. Great is your faithfulness.")
)

/** One breath: in for four seconds, a moment held, out for five. */
private const val IN_MS = 4_000L
private const val HOLD_MS = 1_000L
private const val BREATH_MS = 10_000L

/** 0 at the start of a breath, 1 full. */
internal fun breath(ms: Long): Float {
    val t = ms % BREATH_MS
    return when {
        t < IN_MS -> t / IN_MS.toFloat()
        t < IN_MS + HOLD_MS -> 1f
        else -> 1f - (t - IN_MS - HOLD_MS) / (BREATH_MS - IN_MS - HOLD_MS).toFloat()
    }.let { it * it * (3 - 2 * it) }
}

/** A quiet moment: a circle that breathes, one verse, and three ways on. Nothing is counted or kept. */
@Composable
fun StillScreen(onRead: (String) -> Unit, onPray: () -> Unit, onDone: () -> Unit, start: Int = (System.currentTimeMillis() / 60_000 % STILL_VERSES.size).toInt()) {
    val index by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(start) }
    val verse = STILL_VERSES[index.mod(STILL_VERSES.size)]
    val c = MM.colors
    val still = LocalCompanionReducedMotion.current ?: MM.motion.reduced
    var elapsed by androidx.compose.runtime.remember { mutableFloatStateOf(0f) }
    if (!still) LaunchedEffect(Unit) {
        val first = withFrameMillis { it }
        while (true) withFrameMillis { elapsed = (it - first).toFloat() }
    }
    val size = if (still) .8f else .55f + .45f * breath(elapsed.toLong())
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding().padding(MM.space.xl).testTag("still"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(if (still) "Breathe slowly" else if (elapsed.toLong() % BREATH_MS < IN_MS + HOLD_MS) "Breathe in" else "And out", style = MM.type.secondary, color = c.inkSecondary)
        Box(Modifier.size(MM.space.xxl * 7).graphicsLayer { scaleX = size; scaleY = size }.clip(CircleShape).background(c.accentWash))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MM.space.m)) {
            Text(verse.text, style = MM.type.title, color = c.ink, textAlign = TextAlign.Center)
            Text(verse.reference, style = MM.type.caption, color = c.inkMuted)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s, Alignment.CenterHorizontally)) {
                SecondaryButton("Read it", { onRead(verse.reference) })
                SecondaryButton("Pray", onPray)
                PrimaryButton("I’m ready", onDone)
            }
        }
    }
}
