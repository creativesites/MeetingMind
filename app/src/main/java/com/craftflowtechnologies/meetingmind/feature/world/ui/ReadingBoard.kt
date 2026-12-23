package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.AsyncImage
import com.craftflowtechnologies.meetingmind.ai.voice.CompanionVoice
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.play.CompanionSpeech
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.feature.personal.journal.ReadingBlock
import com.craftflowtechnologies.meetingmind.feature.personal.journal.ReadingDoc
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.ReadScene
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/** Autoplay speeds, in words a minute. */
private val PACES = listOf("Slow" to 130, "Steady" to 180, "Quick" to 240)

/** A button under the board. */
class ReadingTool(val label: String, val tag: String, val primary: Boolean = false, val onClick: () -> Unit)

/**
 * The whole of something, read where you stand: a board in the glade that scrolls, plays by itself
 * or is read aloud, with the world following the paragraph. The words are real text, so a screen
 * reader reads them too. [onNewer] and [onOlder] turn to the reading either side, when there is one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadingBoard(
    doc: ReadingDoc,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    place: String? = null,
    onNewer: (() -> Unit)? = null,
    onOlder: (() -> Unit)? = null,
    tools: List<ReadingTool> = emptyList(),
    /** True when a bottom bar already sits under the board. */
    aboveBar: Boolean = true
) {
    val context = LocalContext.current
    val reduced = LocalCompanionReducedMotion.current ?: (MM.motion.reduced || rememberSystemAnimationScale() == 0f)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var playing by rememberSaveable { mutableStateOf(false) }
    var pace by rememberSaveable { mutableIntStateOf(1) }
    var listening by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }
    val dragged by scroll.interactionSource.collectIsDraggedAsState()

    // Where each block starts on the board, to know which one is being read.
    val tops = remember(doc.key) { mutableStateMapOf<Int, Int>() }
    var viewport by remember { mutableIntStateOf(0) }

    val voice = remember { CompanionVoice(context) }
    val speaking by voice.speaking.collectAsState()
    val spokenChars by voice.spokenChars.collectAsState()
    val available by voice.available.collectAsState()
    val spoken = remember(doc) { doc.spoken }
    val aloud = remember(spoken) { spoken.joinToString("\n\n") { it.second } }
    val starts = remember(spoken) { spoken.runningFold(0) { at, (_, t) -> at + t.length + 2 }.dropLast(1) }

    fun hush() {
        voice.stop()
        listening = false
    }
    DisposableEffect(Unit) { onDispose { voice.shutdown() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { hush(); playing = false }
    // The voice finishing, or failing, ends the listening.
    var began by remember { mutableStateOf(false) }
    LaunchedEffect(speaking, available) {
        if (speaking) began = true
        else if (listening && (began || available == false)) listening = false
    }

    // Coming back to the same reading keeps the place; a new one starts at the top.
    var shown by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(doc.key) {
        hush()
        countdown = 0
        if (doc.sealed) playing = false
        if (shown != doc.key) { shown = doc.key; scroll.scrollTo(0) }
    }

    val current by remember(doc) {
        derivedStateOf {
            val line = scroll.value + viewport * (.2f + .6f * if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f)
            spoken.lastOrNull { (i, _) -> (tops[i] ?: Int.MAX_VALUE) <= line }?.first ?: spoken.firstOrNull()?.first ?: -1
        }
    }
    val heard = if (listening) starts.indexOfLast { it <= spokenChars }.let { spoken.getOrNull(it)?.first } else null
    val reading = heard ?: current
    LaunchedEffect(heard) {
        val at = heard?.let { tops[it] } ?: return@LaunchedEffect
        val to = (at - viewport / 4).coerceIn(0, scroll.maxValue)
        if (reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to)
    }

    fun page(direction: Int) {
        countdown = 0
        scope.launch {
            val by = viewport * .7f * direction
            if (reduced) scroll.scrollBy(by) else scroll.animateScrollBy(by)
        }
    }

    LaunchedEffect(dragged) { if (dragged) { playing = false; countdown = 0 } }

    // Autoplay: a steady scroll at the pace chosen, or a screenful at a time when motion is reduced.
    LaunchedEffect(playing, pace, doc.key, reduced) {
        if (!playing) return@LaunchedEffect
        delay(if (reduced) 5_000 else 900)
        if (reduced) {
            while (scroll.value < scroll.maxValue) { scroll.scrollBy(viewport * .7f); delay(7_000) }
        } else {
            var last = 0L
            var carry = 0f
            while (scroll.value < scroll.maxValue) {
                val now = withFrameNanos { it }
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.1f)
                last = now
                val seconds = maxOf(4f, doc.words * 60f / PACES[pace].second)
                carry += (scroll.maxValue + viewport) / seconds * dt
                if (carry >= 1f) { scroll.scrollBy(carry.toInt().toFloat()); carry -= carry.toInt() }
            }
        }
        // At the end: the next page follows, unless the person says stay.
        val next = onOlder
        if (next == null) { playing = false; return@LaunchedEffect }
        for (s in 4 downTo 1) { countdown = s; delay(1_000) }
        countdown = 0
        next()
    }

    BackHandler { hush(); onClose() }

    BoxWithConstraints(modifier.fillMaxSize().testTag("reading_board")) {
        val total = constraints.maxHeight.coerceAtLeast(1)
        var controls by remember { mutableIntStateOf(0) }
        val density = LocalDensity.current
        val strip = minOf(116.dp, maxHeight * .135f)
        // The ledge sits just above the controls; the scene is framed to put it there.
        val ledge = remember(total, controls) {
            val from = if (controls == 0) total * .72f else total - controls - with(density) { 14.dp.toPx() }
            (from / total * 100).roundToInt() / 100f
        }
        val words = (doc.blocks.getOrNull(reading)).let {
            when (it) {
                is ReadingBlock.Paragraph -> it.text
                is ReadingBlock.Kept -> it.line
                is ReadingBlock.Question -> it.text
                else -> ""
            }
        }
        val sky = if (doc.night) DayTime.NIGHT else ReadScene.skyOf(words)
        val motifs = remember(words, doc.sealed) { if (doc.sealed) emptyList() else ReadScene.motifsOf(words) }
        val scene = remember(motifs.map { it.motif.id }, sky, ledge) { ReadScene(motifs, sky, ledge, "The journal glade, behind what you are reading") }
        WorldView(scene, Modifier.fillMaxSize())

        val dark = sky == DayTime.NIGHT
        val paper = if (dark) JournalColors.BoardNight else JournalColors.Paper
        val ink = if (dark) JournalColors.BoardNightInk else JournalColors.Ink
        val soft = if (dark) JournalColors.BoardNightSoft else JournalColors.InkSoft
        val accent = if (dark) JournalColors.BoardNightAccent else JournalColors.Indigo

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", "reading_back") { hush(); onClose() }
                if (onNewer != null) RoundButton(Icons.Rounded.ChevronLeft, "Newer page", "reading_newer") { onNewer() }
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(MM.colors.surface.copy(alpha = .88f)).padding(horizontal = 12.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(doc.title, color = MM.colors.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                    Text(
                        listOfNotNull(if (doc.sealed) "sealed" else "${doc.minutes} min read", place).joinToString(" · "),
                        color = MM.colors.inkSecondary, fontFamily = InterFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (onOlder != null) RoundButton(Icons.Rounded.ChevronRight, "Older page", "reading_older") { onOlder() }
            }

            // The board: a wooden frame round a sheet of paper.
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                    .shadow(10.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(JournalColors.BoardWood).padding(7.dp)
                    .clip(RoundedCornerShape(16.dp)).background(paper)
                    .pointerInput(doc.key, onNewer, onOlder) {
                        var moved = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { moved = 0f },
                            onDragEnd = { if (moved < -64.dp.toPx()) onOlder?.invoke() else if (moved > 64.dp.toPx()) onNewer?.invoke() }
                        ) { change, amount -> change.consume(); moved += amount }
                    }
            ) {
                Column(
                    Modifier.fillMaxSize().onSizeChanged { viewport = it.height }.verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 18.dp).testTag("reading_text"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(doc.kicker.uppercase(), color = soft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp)
                    Text(doc.title, color = ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 25.sp, lineHeight = 30.sp)
                    Box(Modifier.width(44.dp).height(3.dp).background(accent, CircleShape))
                    doc.blocks.forEachIndexed { i, block ->
                        val dim = (playing || listening) && block !is ReadingBlock.Photo && block !is ReadingBlock.Chips && i != reading
                        Box(Modifier.fillMaxWidth().onPlaced { tops[i] = it.positionInParent().y.roundToInt() }.alpha(if (dim) .42f else 1f)) {
                            when (block) {
                                is ReadingBlock.Paragraph -> Text(block.text, color = ink, fontFamily = FrauncesFamily, fontSize = 19.sp, lineHeight = 30.sp)
                                is ReadingBlock.Question -> Text(block.text, color = accent, fontFamily = CaveatFamily, fontSize = 23.sp, lineHeight = 27.sp)
                                is ReadingBlock.Label -> Text(block.text.uppercase(), color = soft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp)
                                is ReadingBlock.Kept -> Column(Modifier.fillMaxWidth().border(1.5.dp, accent.copy(alpha = .5f), RoundedCornerShape(16.dp)).padding(14.dp)) {
                                    Text("THE LINE YOU KEPT", color = soft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.2.sp)
                                    Text("“${block.line}”", color = ink, fontFamily = CaveatFamily, fontSize = 26.sp, lineHeight = 30.sp)
                                }
                                is ReadingBlock.Photo -> Column(
                                    Modifier.fillMaxWidth(.82f).align(Alignment.Center).rotate(if (i % 2 == 0) -1.4f else 1.4f)
                                        .shadow(4.dp, RoundedCornerShape(3.dp)).background(JournalColors.Polaroid).padding(8.dp)
                                ) {
                                    AsyncImage(File(block.path), contentDescription = block.caption ?: "A picture on this page", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1.4f).background(JournalColors.PaperEdge))
                                    block.caption?.let { Text(it, color = JournalColors.InkSoft, fontFamily = CaveatFamily, fontSize = 19.sp, modifier = Modifier.padding(top = 4.dp)) }
                                }
                                is ReadingBlock.Chips -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(block.label, color = soft, fontFamily = InterFamily, fontSize = 11.sp)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        block.items.forEach {
                                            Text(it, color = ink, fontFamily = InterFamily, fontSize = 13.sp, modifier = Modifier.clip(CircleShape).background(accent.copy(alpha = .14f)).padding(horizontal = 12.dp, vertical = 6.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(if (doc.sealed) "· sealed ·" else "· the end of this page ·", color = soft, fontFamily = InterFamily, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
                }
            }

            // The ledge strip: Zuri and what stands up show through here.
            Box(Modifier.fillMaxWidth().height(strip), contentAlignment = Alignment.TopEnd) {
                if (countdown > 0) Text(
                    "Next page in $countdown · tap to stay", color = MM.colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    modifier = Modifier.padding(12.dp).clip(CircleShape).background(MM.colors.surface)
                        .clickable(role = Role.Button) { countdown = 0; playing = false }.padding(horizontal = 14.dp, vertical = 10.dp).testTag("reading_stay")
                )
            }

            Column(
                Modifier.fillMaxWidth().onSizeChanged { controls = it.height }
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(MM.colors.surface)
                    .then(if (aboveBar) Modifier else Modifier.navigationBarsPadding())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!doc.sealed) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Icons.Rounded.KeyboardArrowUp, "Scroll up", "reading_up", outlined = true) { page(-1) }
                    RoundButton(Icons.Rounded.KeyboardArrowDown, "Scroll down", "reading_down", outlined = true) { page(1) }
                    Row(
                        Modifier.weight(1f).heightIn(min = 46.dp).clip(CircleShape).background(GardenColors.Gold)
                            .clickable(role = Role.Button) {
                                countdown = 0
                                if (!playing) {
                                    hush()
                                    if (scroll.value >= scroll.maxValue) scope.launch { scroll.scrollTo(0) }
                                }
                                playing = !playing
                            }.testTag("reading_play"),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, tint = GardenColors.OnGold, modifier = Modifier.size(20.dp))
                        Text(if (playing) "Pause" else "Autoplay", color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                    }
                    SmallButton("pace", PACES[pace].first, "Autoplay speed, ${PACES[pace].first}", "reading_pace") { pace = (pace + 1) % PACES.size }
                    SmallButton(
                        if (listening) "stop" else "hear it", if (listening) "Listening" else "Listen",
                        if (listening) "Stop reading aloud" else "Read this page aloud", "reading_listen"
                    ) {
                        if (listening) hush() else {
                            playing = false
                            countdown = 0
                            began = false
                            listening = true
                            voice.speak(aloud, CompanionSpeech.style(CompanionForm.ZURI))
                        }
                    }
                }
                if (available == false) Text("This phone has no reading voice set up.", color = MM.colors.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tools.forEach { tool -> WorldButton(WorldAction(tool.label, tool.tag, primary = tool.primary) { hush(); playing = false; tool.onClick() }) }
                    WorldButton(WorldAction("Close", "reading_close") { hush(); onClose() })
                }
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, tag: String, outlined: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .then(if (outlined) Modifier.border(1.dp, MM.colors.line, CircleShape) else Modifier.background(MM.colors.surface.copy(alpha = .88f)))
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.testTag(tag),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = MM.colors.ink, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun SmallButton(small: String, big: String, label: String, tag: String, onClick: () -> Unit) {
    Column(
        Modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, MM.colors.line, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.padding(horizontal = 12.dp).testTag(tag),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(small, color = MM.colors.inkSecondary, fontFamily = InterFamily, fontSize = 10.sp)
        Text(big, color = MM.colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}
