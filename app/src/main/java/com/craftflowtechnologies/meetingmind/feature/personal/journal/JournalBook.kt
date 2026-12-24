package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.imageResource
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Wind
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalDesk
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 0 before [start], 1 after [start] + [length], linear between. */
internal fun span(t: Float, start: Float, length: Float): Float = ((t - start) / length).coerceIn(0f, 1f)

internal fun easeInOut(k: Float): Float = if (k < 0.5f) 4f * k * k * k else 1f - (-2f * k + 2f).let { it * it * it } / 2f

/** The desk under the book: linen by day, walnut at night, a lamp's pool of light and dust in it. */
internal fun DrawScope.drawDesk(d: JournalDesk, t: Float) {
    drawRect(Brush.verticalGradient(listOf(d.top, d.bottom)))
    val lamp = Offset(size.width * 0.22f, size.height * 0.12f)
    val r = size.maxDimension * 0.75f
    drawCircle(Brush.radialGradient(listOf(d.lamp, Color.Transparent), center = lamp, radius = r), radius = r, center = lamp)
    for (i in 0 until 9) {
        val period = 9f + i * 1.3f
        val k = ((t / period + i * 0.17f) % 1f + 1f) % 1f
        val x = size.width * (0.08f + 0.1f * i) + 14f * density * Wind.wave(t, period / 2f, i * 0.3f)
        val y = size.height * (0.55f - 0.45f * k)
        val a = 0.5f * kotlin.math.sin(Math.PI.toFloat() * k)
        drawCircle(d.mote.copy(alpha = a), radius = (1.2f + (i % 3) * 0.5f) * density, center = Offset(x, y))
    }
}

/** The cloth cover's face: sage cloth, the MeetingMind mark in gold foil and the gold-blocked title. */
@Composable
internal fun CoverFace(year: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp, topStart = 3.dp, bottomStart = 3.dp))
            .background(Brush.linearGradient(listOf(JournalColors.CoverTop, JournalColors.CoverBottom)))
            .drawBehind {
                // Cloth weave: fine diagonal threads.
                val step = 5.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(Color.Black.copy(alpha = 0.06f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 0.6f)
                    x += step
                }
                // The spine's hinge.
                drawRect(Color.Black.copy(alpha = 0.18f), size = Size(6.dp.toPx(), size.height))
                // A gold rule around the edge.
                val inset = 12.dp.toPx()
                drawRoundRect(
                    JournalColors.CoverGold.copy(alpha = 0.7f), topLeft = Offset(inset + 6.dp.toPx(), inset),
                    size = Size(size.width - inset * 2 - 6.dp.toPx(), size.height - inset * 2),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()), style = Stroke(1.dp.toPx())
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FoilMark(animate = false, modifier = Modifier.width(42.dp))
            Text(stringResource(R.string.journal_cover_title), color = JournalColors.CoverGold, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 24.sp)
            Text(year.toString(), color = JournalColors.CoverGold.copy(alpha = 0.85f), fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 3.sp)
        }
    }
}

/** Paper, with its grain, a soft shadow in the gutter and a vignette at the edges. */
internal fun Modifier.paper(gutter: Boolean = true): Modifier = this
    .background(JournalColors.Paper)
    .drawBehind {
        // Grain: a fixed scatter of faint flecks.
        for (i in 0 until 160) {
            val x = ((i * 73) % 997) / 997f * size.width
            val y = ((i * 131) % 991) / 991f * size.height
            drawCircle(JournalColors.PaperEdge.copy(alpha = 0.55f), radius = 0.7f + (i % 3) * 0.35f, center = Offset(x, y))
        }
        if (gutter) drawRect(Brush.horizontalGradient(listOf(JournalColors.PaperShade, Color.Transparent), endX = 22.dp.toPx()), size = Size(22.dp.toPx(), size.height))
        drawRect(Brush.radialGradient(listOf(Color.Transparent, JournalColors.PaperShade.copy(alpha = 0.12f)), center = center, radius = size.maxDimension * 0.75f))
    }

/** The date page: what the book opens on. */
@Composable
internal fun DatePage(date: LocalDate, page: Int, modifier: Modifier = Modifier, ink: Float = 1f) {
    Column(modifier.paper().padding(start = 26.dp, end = 18.dp, top = 28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            JournalDates.weekday(date), color = JournalColors.Ink.copy(alpha = ink), fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 26.sp,
            modifier = Modifier.semantics { heading() }
        )
        Canvas(Modifier.width(96.dp).height(6.dp)) {
            val w = size.width * ink
            val p = Path().apply { moveTo(0f, size.height * 0.6f); quadraticTo(w * 0.5f, size.height * 0.1f, w, size.height * 0.5f) }
            drawPath(p, JournalColors.Indigo.copy(alpha = 0.75f), style = Stroke(1.6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        Text(JournalDates.line(date, page), color = JournalColors.InkSoft.copy(alpha = ink), fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.4.sp)
        Spacer(Modifier.height(14.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val gap = 24.dp.toPx()
            var y = gap
            while (y < size.height) { drawLine(JournalColors.Rule, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f); y += gap }
        }
    }
}

/**
 * The book opening: the band slides off, the cover swings open, three leaves riffle past, the
 * book slides to centre its spine and the view settles on today's page, where Zuri peeks in.
 * [clock] runs 0 to [OpeningSeconds]; at the end the date page fills the book.
 */
@Composable
internal fun BookOpening(date: LocalDate, page: Int, clock: State<Float>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val bookW: Dp = minOf(maxWidth * 0.6f, 250.dp)
        val bookH: Dp = bookW * 1.42f
        val t = clock.value
        val open = easeInOut(span(t, 0.55f, 1.7f))
        val zoom = easeInOut(span(t, 2.6f, 1.2f))
        val z = 1f + 0.32f * zoom
        Box(
            Modifier.size(bookW, bookH).graphicsLayer {
                val w = bookW.toPx()
                scaleX = z; scaleY = z
                translationX = open * w / 2f * z - zoom * z * w / 2f
            }
        ) {
            // Shadow on the desk.
            Box(Modifier.matchParentSize().graphicsLayer { translationY = 10.dp.toPx(); alpha = 0.25f }.clip(RoundedCornerShape(10.dp)).background(Color.Black))
            DatePage(date, page, Modifier.matchParentSize().clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)), ink = span(t, 2.2f, 0.8f))
            // Three leaves riffle over after the cover.
            for (i in 0 until 3) {
                val k = easeInOut(span(t, 0.9f + i * 0.15f, 1.2f))
                if (k <= 0f || k >= 1f) continue
                Box(
                    Modifier.matchParentSize().graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        rotationY = -176f * k
                        cameraDistance = 14f * density
                        alpha = if (k > 0.5f) 0.6f else 1f
                    }.paper(gutter = false)
                )
            }
            // The cover: its face until it passes upright, then its lining.
            Box(
                Modifier.matchParentSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    rotationY = -172f * open
                    cameraDistance = 14f * density
                }
            ) {
                if (open < 0.5f) CoverFace(date.year, Modifier.matchParentSize())
                else Box(Modifier.matchParentSize().clip(RoundedCornerShape(10.dp)).background(JournalColors.CoverBottom).padding(7.dp)) {
                    // The endpaper, set into the board.
                    Box(Modifier.matchParentSize().clip(RoundedCornerShape(4.dp)).background(JournalColors.CoverInside))
                }
            }
            // The band, sliding off first.
            val band = span(t, 0f, 0.5f)
            if (band < 1f) Box(
                Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).width(12.dp).fillMaxSize()
                    .graphicsLayer { translationX = band * 60.dp.toPx(); alpha = 1f - band }
                    .background(JournalColors.Band)
            )
        }
    }
}

/** How long the opening takes. */
internal const val OpeningSeconds = 3.9f

/**
 * The book closing on a kept page: the gold seal presses down, the cover swings shut, the band
 * snaps across and a light rises from it. [clock] runs 0 to [ClosingSeconds].
 */
@Composable
internal fun BookClosing(date: LocalDate, page: Int, clock: State<Float>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val bookW: Dp = minOf(maxWidth * 0.6f, 250.dp)
        val bookH: Dp = bookW * 1.42f
        val t = clock.value
        val seal = span(t, 0f, 0.55f)
        val close = easeInOut(span(t, 0.75f, 1.25f))
        val band = span(t, 2.05f, 0.25f)
        val rise = span(t, 2.3f, 1.1f)
        val settle = 1f - 0.12f * close
        Box(Modifier.size(bookW, bookH).graphicsLayer { scaleX = settle; scaleY = settle }) {
            Box(Modifier.matchParentSize().graphicsLayer { translationY = 10.dp.toPx(); alpha = 0.25f }.clip(RoundedCornerShape(10.dp)).background(Color.Black))
            DatePage(date, page, Modifier.matchParentSize().clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)))
            if (seal > 0f && close < 0.6f) Canvas(Modifier.align(Alignment.Center).size(96.dp).graphicsLayer {
                val s = 1.6f - 0.6f * seal
                scaleX = s; scaleY = s; alpha = seal; rotationZ = -12f
            }) { drawSeal() }
            if (close > 0f) Box(
                Modifier.matchParentSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    rotationY = -178f * (1f - close)
                    cameraDistance = 14f * density
                }
            ) {
                if (close > 0.5f) CoverFace(date.year, Modifier.matchParentSize())
                else Box(Modifier.matchParentSize().clip(RoundedCornerShape(10.dp)).background(JournalColors.CoverInside))
            }
            if (band > 0f) Box(
                Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).width(12.dp).fillMaxSize()
                    .graphicsLayer { translationX = (1f - band) * 40.dp.toPx(); alpha = band }
                    .background(JournalColors.Band)
            )
        }
        if (rise > 0f && rise < 1f) Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width / 2f, size.height / 2f - size.height * 0.6f * (1f - (1f - rise) * (1f - rise)))
            val r = 16.dp.toPx()
            drawCircle(Brush.radialGradient(listOf(GardenColors.EmberGlow.copy(alpha = 0.8f * (1f - rise)), Color.Transparent), center = c, radius = r * 2.5f), radius = r * 2.5f, center = c)
            drawCircle(GardenColors.Ember.copy(alpha = 1f - rise), radius = r * 0.35f, center = c)
        }
    }
}

internal const val ClosingSeconds = 3.4f

/** The gold "KEPT" seal: a scalloped wax disc. */
private fun DrawScope.drawSeal() {
    val c = center
    val r = size.minDimension / 2f
    val p = Path()
    val n = 18
    for (i in 0..n * 2) {
        val a = Math.PI.toFloat() * i / n
        val rr = if (i % 2 == 0) r else r * 0.9f
        val x = c.x + rr * kotlin.math.cos(a)
        val y = c.y + rr * kotlin.math.sin(a)
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, JournalColors.Seal)
    drawCircle(JournalColors.SealInk.copy(alpha = 0.35f), radius = r * 0.68f, center = c, style = Stroke(r * 0.05f))
    // "KEPT" in four strokes per letter would be fussy; a leaf and a tick read as kept at any size.
    val tick = Path().apply {
        moveTo(c.x - r * 0.3f, c.y + r * 0.02f)
        lineTo(c.x - r * 0.08f, c.y + r * 0.24f)
        lineTo(c.x + r * 0.34f, c.y - r * 0.22f)
    }
    drawPath(tick, JournalColors.SealInk, style = Stroke(r * 0.11f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}

/** The top of every journal screen: close on the left, the pages on the right. */
@Composable
internal fun JournalTopBar(desk: JournalDesk, onClose: () -> Unit, onPages: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).testTag("journal_close"),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.journal_close), tint = desk.ink) }
        Spacer(Modifier.weight(1f))
        if (onPages != null) Row(
            Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onPages)
                .padding(horizontal = 14.dp).testTag("journal_pages_open"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = desk.ink, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.journal_open_pages), color = desk.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL, tint = desk.ink)
    }
}

/** A gold pill, the journal's main action. */
@Composable
internal fun GoldPill(text: String, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(GardenColors.Gold)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 24.dp).testTag(tag),
        contentAlignment = Alignment.Center
    ) { Text(text, color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

/** A quiet outlined pill. */
@Composable
internal fun QuietPill(text: String, tag: String, desk: JournalDesk, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).border(1.dp, desk.line, RoundedCornerShape(26.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 22.dp).testTag(tag),
        contentAlignment = Alignment.Center
    ) { Text(text, color = desk.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

/** The opening screen: the book on the desk opening to today's page, then three ways on. */
@Composable
fun JournalOpeningScreen(
    date: LocalDate,
    page: Int,
    animate: Boolean,
    time: State<Float>,
    onBegin: () -> Unit,
    onTalk: () -> Unit,
    onClose: () -> Unit,
    onPages: () -> Unit
) {
    val desk = JournalColors.desk(MM.colors.isDark)
    val clock = remember { Animatable(if (animate) 0f else OpeningSeconds) }
    val replays = remember { mutableIntStateOf(0) }
    LaunchedEffect(replays.intValue, animate) {
        if (!animate) return@LaunchedEffect
        clock.snapTo(0f)
        clock.animateTo(OpeningSeconds, tween((OpeningSeconds * 1000).toInt(), easing = LinearEasing))
    }
    val value = remember { androidx.compose.runtime.derivedStateOf { clock.value } }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().drawBehind { drawDesk(desk, time.value) }.testTag("journal_opening")) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            JournalTopBar(desk, onClose, onPages)
            Box(
                Modifier.weight(1f).fillMaxWidth().clickable(enabled = animate && clock.value < OpeningSeconds, onClickLabel = null, role = null) {
                    scope.launch { clock.snapTo(OpeningSeconds) }
                },
                contentAlignment = Alignment.Center
            ) {
                BookOpening(date, page, value)
                if (clock.value >= OpeningSeconds - 0.2f) Column(
                    Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        stringResource(R.string.journal_zuri_ready), color = JournalColors.Indigo, fontFamily = CaveatFamily, fontSize = 20.sp,
                        modifier = Modifier.widthIn(max = 180.dp).semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    ZuriSlot(page = CompanionPage.HOME, size = 56.dp, state = CompanionState.CURIOUS)
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GoldPill(stringResource(R.string.journal_begin), "journal_begin", Modifier.fillMaxWidth(), onBegin)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuietPill(stringResource(R.string.journal_talk), "journal_talk", desk, Modifier.weight(1f), onTalk)
                    QuietPill(stringResource(R.string.journal_replay), "journal_replay", desk, Modifier.weight(1f)) { replays.intValue++ }
                }
            }
        }
    }
}

/** After Done: the book closes on the page and a card says it is kept. */
@Composable
fun JournalKeptScreen(
    date: LocalDate, page: Int, animate: Boolean, time: State<Float>, onGarden: () -> Unit, onRead: (() -> Unit)?,
    /** Lines of the page the person might hold on to, and the one they chose. */
    lines: List<String> = emptyList(),
    held: String? = null,
    onHold: (String) -> Unit = {},
    remark: com.craftflowtechnologies.meetingmind.feature.personal.tea.Said? = null,
    onTalkItOver: () -> Unit = {}
) {
    val desk = JournalColors.desk(MM.colors.isDark)
    val clock = remember { Animatable(if (animate) 0f else ClosingSeconds) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        clock.animateTo(ClosingSeconds, tween((ClosingSeconds * 1000).toInt(), easing = LinearEasing))
    }
    val value = remember { androidx.compose.runtime.derivedStateOf { clock.value } }
    val card = clock.value >= 2.6f
    Box(Modifier.fillMaxSize().drawBehind { drawDesk(desk, time.value) }.testTag("journal_kept")) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 56.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { BookClosing(date, page, value) }
            if (card) Column(
                Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(desk.top).border(1.dp, desk.line, RoundedCornerShape(28.dp))
                    .padding(20.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZuriSlot(page = CompanionPage.HOME, size = 56.dp, state = CompanionState.CELEBRATING)
                Text(stringResource(R.string.journal_kept_title, page), color = desk.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, textAlign = TextAlign.Center)
                Text(stringResource(R.string.journal_kept_line), color = desk.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, textAlign = TextAlign.Center)
                remark?.let { com.craftflowtechnologies.meetingmind.feature.personal.tea.PageRemarkCard(it, onTalk = onTalkItOver, onDismiss = null) }
                if (lines.isNotEmpty()) HoldALine(lines, held, desk, onHold)
                Spacer(Modifier.height(4.dp))
                GoldPill(stringResource(R.string.journal_back_garden), "journal_back_garden", Modifier.fillMaxWidth(), onGarden)
                if (onRead != null) QuietPill(stringResource(R.string.journal_read), "journal_read", desk, Modifier.fillMaxWidth(), onRead)
            }
        }
    }
}

/** "One line to hold on to?": tapping a line keeps it with the page, to be met again on this day. */
@Composable
private fun HoldALine(lines: List<String>, held: String?, desk: com.craftflowtechnologies.meetingmind.ui.theme.JournalDesk, onHold: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("journal_hold"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (held == null) stringResource(R.string.journal_hold_title) else stringResource(R.string.journal_hold_done),
            color = desk.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
        )
        Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (held?.let { listOf(it) } ?: lines).forEachIndexed { i, line ->
                Text(
                    "“$line”", color = desk.ink, fontFamily = FrauncesFamily, fontSize = 15.sp, lineHeight = 20.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, desk.line, RoundedCornerShape(12.dp))
                        .clickable(enabled = held == null, role = Role.Button) { onHold(line) }.padding(10.dp).testTag("journal_hold_$i")
                )
            }
        }
    }
}

/**
 * The MeetingMind mark blocked in gold foil on the cover, the way a bookbinder stamps a maker's
 * mark: the logo's own light and shade become the foil's, pressed a hair into the cloth. With
 * [animate], its own blue and violet glint across it every few seconds, as foil catches the light.
 */
@Composable
internal fun FoilMark(animate: Boolean, modifier: Modifier = Modifier) {
    val mark = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.brand_mark)
    val sheen = if (animate) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "foil")
        t.animateFloat(
            -0.6f, 1.6f,
            androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.keyframes { durationMillis = 6000; -0.6f at 0; -0.6f at 3200; 1.6f at 5200 },
            ),
            label = "glint"
        ).value
    } else -1f
    Canvas(
        modifier.aspectRatio(mark.width.toFloat() / mark.height)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .semantics { contentDescription = "MeetingMind" }
    ) {
        val dst = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
        val src = androidx.compose.ui.unit.IntSize(mark.width, mark.height)
        // Pressed into the cloth: a soft dark edge below and to the right.
        val press = (size.width * 0.012f).coerceAtLeast(1f)
        drawImage(
            mark, srcSize = src, dstSize = dst, dstOffset = androidx.compose.ui.unit.IntOffset(press.toInt(), press.toInt()),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(JournalColors.FoilShadow, androidx.compose.ui.graphics.BlendMode.SrcIn)
        )
        drawImage(mark, srcSize = src, dstSize = dst, colorFilter = FoilGold)
        if (sheen > -0.5f && sheen < 1.5f) {
            val x = size.width * sheen
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, JournalColors.FoilSheenBlue, JournalColors.FoilSheenViolet, Color.Transparent),
                    start = Offset(x - size.width * 0.45f, 0f), end = Offset(x + size.width * 0.2f, size.height)
                ),
                blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop
            )
        }
    }
}

/** The logo's brightness, in the cover's gold: deep gold in its shade, pale gold where it shines. */
private val FoilGold: androidx.compose.ui.graphics.ColorFilter = run {
    val g = JournalColors.CoverGold
    fun row(c: Float) = floatArrayOf(0.30f * c * 0.8f, 0.59f * c * 0.8f, 0.11f * c * 0.8f, 0f, c * 255f * 0.42f)
    val r = row(g.red); val gr = row(g.green); val b = row(g.blue)
    androidx.compose.ui.graphics.ColorFilter.colorMatrix(
        androidx.compose.ui.graphics.ColorMatrix(r + gr + b + floatArrayOf(0f, 0f, 0f, 1f, 0f))
    )
}
