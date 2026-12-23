package com.craftflowtechnologies.meetingmind.feature.personal.sky

import com.craftflowtechnologies.meetingmind.feature.world.ui.SkyWorld
import android.text.format.DateUtils
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.feature.personal.GardenSerif
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPalette
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPhase
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.sin

/** The sky's background stars: fixed positions as fractions of the screen, with a twinkle phase each. */
private val BACKDROP_STARS: List<FloatArray> = (0 until 46).map { StarLayout.unitsFor("sky-backdrop-$it", 3) }

/** Constellation tint by index, cycled. */
private fun tintAt(index: Int): Color = GardenColors.SkyTints[index.coerceAtLeast(0) % GardenColors.SkyTints.size]

/** Your sky: the month's reflections as stars, joined into constellations, with the pattern card and Zuri's read. */
@Composable
fun SkyHost(
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onUpgrade: () -> Unit,
    onOpenSetup: () -> Unit,
    vm: SkyViewModel = viewModel(factory = SkyViewModel.Factory)
) {
    // Your sky is made of reflections: journal content, behind the journal lock.
    if (com.craftflowtechnologies.meetingmind.feature.personal.journal.journalItemLocked("sky", { "REFLECTION" }, onBack)) return
    val state by vm.state.collectAsStateWithLifecycle()
    SkyWorld(state = state, onSelect = vm::select, onBack = onBack) {
        SkyScreen(
            state = state,
            animate = rememberSystemAnimationScale() > 0f,
            onBack = onBack,
            onPreviousMonth = vm::previousMonth,
            onNextMonth = vm::nextMonth,
            onSelect = vm::select,
            onOpenNote = onOpenNote,
            onRequestZuri = { vm.requestZuri() },
            onUpgrade = onUpgrade,
            onOpenSetup = onOpenSetup,
            onKeepRead = vm::keepRead
        )
    }
}

/**
 * The sky, stateless: everything it shows comes from [state]. Motion is off when [animate] is false,
 * so the screenshots are deterministic.
 */
@Composable
fun SkyScreen(
    state: SkyUiState,
    animate: Boolean,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelect: (String) -> Unit,
    onOpenNote: (String) -> Unit,
    onRequestZuri: () -> Unit,
    onUpgrade: () -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
    /** "Keep it in my journal", from Zuri's letter. */
    onKeepRead: () -> Unit = {}
) {
    val p = GardenColors.palette(GardenPhase.NIGHT, MM.colors.isDark)
    var listing by rememberSaveable { mutableStateOf(false) }
    // A new letter opens over the sky by itself; once closed it waits behind "Read Zuri's letter".
    var letterOpen by rememberSaveable(state.zuri.text) { mutableStateOf(true) }
    Box(modifier.fillMaxSize().testTag("sky_screen")) {
        SkyBackdrop(p, animate, Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)
        ) {
            SkyHeader(state, p, onBack, onPreviousMonth, onNextMonth)
            SkySky(state, p, animate, onSelect, Modifier.weight(1f).fillMaxWidth())
            if (state.constellations.isNotEmpty()) ChipRow(state, p, onSelect)
            PatternCard(
                state, p, animate, onRead = { listing = true }, onOpenNote = onOpenNote, onRequestZuri = onRequestZuri,
                onUpgrade = onUpgrade, onOpenSetup = onOpenSetup, onOpenLetter = { letterOpen = true }
            )
        }
        val zuri = state.zuri
        if (zuri.phase == ZuriPhase.WRITTEN && letterOpen) {
            val nights = if (zuri.name == state.selected?.name) state.selectedEntries.asReversed() else emptyList()
            ZuriLetter(
                theme = zuri.name ?: state.selected?.name.orEmpty(), text = zuri.text, cloud = zuri.cloud, nights = nights,
                kept = zuri.kept, animate = animate, onOpenNote = onOpenNote, onKeep = onKeepRead,
                onAskAgain = onRequestZuri, onClose = { letterOpen = false }
            )
        }
    }
    if (listing) {
        state.selected?.let { c ->
            ReadThemSheet(
                name = c.name,
                entries = state.selectedEntries,
                onDismiss = { listing = false },
                onOpenNote = { id -> listing = false; onOpenNote(id) }
            )
        }
    }
}

@Composable
private fun SkyBackdrop(p: GardenPalette, animate: Boolean, modifier: Modifier) {
    val t = if (animate) {
        val transition = rememberInfiniteTransition(label = "sky")
        val v by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "sky_t")
        v
    } else 0.3f
    // A shooting star crosses now and then (once every 11 seconds); none when motion is off.
    val shoot = if (animate) {
        val v by rememberInfiniteTransition(label = "shooting").animateFloat(0f, 1f, infiniteRepeatable(tween(11_000, easing = LinearEasing), RepeatMode.Restart), label = "shooting_t")
        v
    } else 1f
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(0f to p.skyTop, 0.48f to p.skyMid, 0.78f to p.skyLow, 1f to p.skyLow))
        with(SkyScene) {
            milkyWay(p)
            moon(p, t)
            if (animate) shootingStar(shoot)
            horizon(p)
        }
        BACKDROP_STARS.forEach { u ->
            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(2f * PI.toFloat() * (t + u[2])))
            drawCircle(
                p.star.copy(alpha = p.stars * twinkle),
                radius = (0.6f + 1.1f * u[2]).dp.toPx(),
                center = Offset(u[0] * size.width, u[1] * size.height)
            )
        }
    }
}

@Composable
private fun SkyHeader(state: SkyUiState, p: GardenPalette, onBack: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    val count = state.entries.size
    val monthName = SkyPatterns.monthName(state.month, YearMonth.now())
    // "November · 9 reflections on 7 days. Mostly Okay." when there is a month to sum up.
    val monthLine = state.monthSummary?.let { "$monthName · ${it.removeSuffix(".")}" } ?: stringResource(
        R.string.sky_month_line,
        monthName,
        context.resources.getQuantityString(R.plurals.sky_reflections_count, count, count)
    )
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp).testTag("sky_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.sky_back), tint = p.ink)
            }
            Spacer(Modifier.weight(1f))
            com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL, tint = p.ink)
        }
        Text(
            stringResource(R.string.sky_title), color = p.ink, fontFamily = GardenSerif, fontWeight = FontWeight.SemiBold,
            fontSize = 34.sp, lineHeight = 40.sp, modifier = Modifier.semantics { heading() }
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(44.dp).testTag("sky_previous")) {
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.sky_previous_month), tint = p.inkSoft)
            }
            Text(
                monthLine, color = p.inkSoft, fontFamily = InterFamily, fontSize = 15.sp,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onNext, modifier = Modifier.size(44.dp).testTag("sky_next")) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.sky_next_month), tint = p.inkSoft)
            }
        }
        if (state.entries.isNotEmpty()) {
            Text(
                stringResource(R.string.sky_legend), color = p.inkSoft, fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 17.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("sky_legend")
            )
        }
    }
}

/** The stars, their lines, and one tap target per constellation over its middle. */
@Composable
private fun SkySky(state: SkyUiState, p: GardenPalette, animate: Boolean, onSelect: (String) -> Unit, modifier: Modifier) {
    val pulse = if (animate) {
        val transition = rememberInfiniteTransition(label = "newest")
        val v by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "newest_t")
        v
    } else 0.5f
    // The chosen constellation draws itself, star to star, each time it is chosen.
    val draw = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(state.selected?.name, animate) {
        if (animate && state.selected != null) { draw.snapTo(0f); draw.animateTo(1f, tween(1600, easing = FastOutSlowInEasing)) } else draw.snapTo(1f)
    }
    BoxWithConstraints(modifier.testTag("sky_stars")) {
        val w = maxWidth.value
        val h = maxHeight.value
        val ids = state.entries.map { it.id }
        val spots = remember(ids, w, h) { StarLayout.place(ids, w, h) }
        val starsDescription = stringResource(R.string.sky_stars_ungrouped, state.entries.size)
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = starsDescription }
        ) {
            drawSky(state, spots, pulse, light = !p.darkScene, drawn = draw.value)
        }
        ConstellationLabels(state, spots, p, draw.value, w)
        state.constellations.forEachIndexed { i, c ->
            val pts = c.entryIds.mapNotNull { spots[it] }
            if (pts.isEmpty()) return@forEachIndexed
            val cx = pts.map { it.x }.average().toFloat()
            val cy = pts.map { it.y }.average().toFloat()
            val label = stringResource(R.string.sky_stars_description, c.name, c.entryIds.size)
            Box(
                Modifier
                    .offset(x = (cx - TAP_HALF).dp, y = (cy - TAP_HALF).dp)
                    .size(TAP_SIZE)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = label) { onSelect(c.name) }
                    .semantics { contentDescription = label }
                    .testTag("sky_cluster_${i}")
            )
        }
        if (state.entries.isEmpty() && state.loaded) {
            Box(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.sky_empty), color = p.ink, fontFamily = GardenSerif, fontSize = 20.sp,
                    lineHeight = 27.sp, textAlign = TextAlign.Center, modifier = Modifier.testTag("sky_empty_text")
                )
            }
        }
    }
}

private val TAP_SIZE = 56.dp
private const val TAP_HALF = 28f

private fun DrawScope.drawSky(state: SkyUiState, spots: Map<String, StarLayout.Point>, pulse: Float, light: Boolean = false, drawn: Float = 1f) {
    fun at(point: StarLayout.Point) = Offset(point.x.dp.toPx(), point.y.dp.toPx())

    val selected = state.selected
    if (selected != null) {
        val tint = if (light) GardenColors.GoldInk else tintAt(state.constellations.indexOf(selected))
        val pts = StarLayout.chain(selected.entryIds.mapNotNull { spots[it] }).map { at(it) }
        // [drawn] runs 0..1 over the whole chain: whole segments first, then the part of the next one.
        val reach = drawn * (pts.size - 1)
        for (i in 1 until pts.size) {
            val part = (reach - (i - 1)).coerceIn(0f, 1f)
            if (part <= 0f) break
            val end = pts[i - 1] + (pts[i] - pts[i - 1]) * part
            if (!light) drawLine(tint.copy(alpha = 0.18f), pts[i - 1], end, strokeWidth = 4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(tint.copy(alpha = if (light) 0.7f else 0.7f), pts[i - 1], end, strokeWidth = (if (light) 1.5f else 1.2f).dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            if (part < 1f) drawCircle(tint, radius = 2.5f.dp.toPx(), center = end)
        }
    }
    val newest = state.entries.lastOrNull()?.id
    val count = state.entries.size
    state.entries.forEachIndexed { index, entry ->
        val point = spots[entry.id] ?: return@forEachIndexed
        val rank = if (count <= 1) 1f else index.toFloat() / (count - 1)
        val group = state.constellations.indexOfFirst { entry.id in it.entryIds }
        val inSelected = selected != null && group >= 0 && state.constellations[group].name == selected.name
        val color = when {
            light && inSelected -> GardenColors.GoldInk
            light -> GardenColors.ChartInk
            group >= 0 -> tintAt(group)
            else -> GardenColors.Star
        }
        val dim = if (selected == null || inSelected) 1f else 0.35f
        val radius = ((1.6f + 1.0f * rank) * (if (light) 1.25f else 1f)).dp.toPx()
        val center = at(point)
        if (entry.id == newest) {
            drawCircle(color.copy(alpha = 0.18f + 0.18f * pulse), radius = radius * (2.6f + 1.2f * pulse), center = center)
        }
        drawCircle(color.copy(alpha = (0.45f + 0.55f * rank) * dim), radius = radius, center = center)
    }
}

/** The chips: one per constellation, a real button each, 44 dp tall. */
@Composable
private fun ChipRow(state: SkyUiState, p: GardenPalette, onSelect: (String) -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        state.constellations.forEachIndexed { i, c ->
            val selected = c.name == state.selected?.name
            val shape = RoundedCornerShape(22.dp)
            Box(
                Modifier
                    .height(44.dp)
                    .clip(shape)
                    .background(if (selected) tintAt(i) else p.glass)
                    .border(BorderStroke(1.dp, if (selected) tintAt(i) else p.glassLine), shape)
                    .selectable(selected = selected, role = Role.Button, onClick = { onSelect(c.name) })
                    .testTag("sky_chip_${c.name}")
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.sky_chip_label, c.name, c.entryIds.size),
                    color = if (selected) GardenColors.OnGold else p.ink,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

/** The glass card at the bottom: the pattern line, "Read them", and Zuri's read (or the locked card). */
@Composable
private fun PatternCard(
    state: SkyUiState,
    p: GardenPalette,
    animate: Boolean,
    onRead: () -> Unit,
    onOpenNote: (String) -> Unit,
    onRequestZuri: () -> Unit,
    onUpgrade: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenLetter: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
            // Room for the stars above; the card scrolls when a theme has a lot to say.
            .heightIn(max = 400.dp)
            .clip(shape)
            // Nearly solid, so background stars never sit on the words.
            .background(p.skyMid.copy(alpha = 0.94f))
            .border(1.dp, p.glassLine, shape)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .testTag("sky_pattern"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.sky_kicker), color = p.inkSoft, fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp
        )
        val selected = state.selected
        if (selected != null) {
            // The month's story first, in a sentence; then the facts behind it.
            Text(
                stringResource(R.string.sky_story, selected.name.lowercase()), color = p.ink, fontFamily = GardenSerif,
                fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp, modifier = Modifier.testTag("sky_story")
            )
            Text(
                state.patternLines.joinToString(" "), color = p.inkSoft, fontFamily = InterFamily,
                fontSize = 14.sp, lineHeight = 20.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.zuriAllowed && state.route != SkyRoute.NONE && state.zuri.phase != ZuriPhase.WRITTEN) {
                    GoldButton(stringResource(R.string.sky_zuri), enabled = state.zuri.phase != ZuriPhase.READING, onClick = onRequestZuri, tag = "sky_zuri")
                }
                if (state.zuri.phase == ZuriPhase.WRITTEN) {
                    GoldButton(stringResource(R.string.sky_letter_open), enabled = true, onClick = onOpenLetter, tag = "sky_letter_open")
                }
                QuietButton(stringResource(R.string.sky_read_them), p, onClick = onRead, tag = "sky_read")
            }
            if (state.zuriAllowed) {
                ZuriSection(state, p, animate, onOpenSetup)
            } else {
                LockedCard(p, onUpgrade)
            }
            // The facts and the person's own words under the actions, so the buttons never scroll away.
            if (state.insightLines.isNotEmpty()) FactChips(state.insightLines, p)
            if (state.quotes.isNotEmpty()) QuotesBlock(state.quotes, p, onOpenNote)
        } else {
            Text(
                stringResource(R.string.sky_no_patterns), color = p.ink, fontFamily = GardenSerif,
                fontSize = 21.sp, lineHeight = 28.sp
            )
        }
    }
}

/** "In your words": the person's own sentences about the theme, each opening its note. */
@Composable
private fun QuotesBlock(quotes: List<SkyQuote>, p: GardenPalette, onOpenNote: (String) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.testTag("sky_quotes"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(R.string.sky_in_your_words), color = p.inkSoft, fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp
        )
        quotes.forEach { q ->
            val date = DateUtils.formatDateTime(context, q.createdAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = "Open the reflection") { onOpenNote(q.entryId) }
                    .padding(vertical = 8.dp)
                    .testTag("sky_quote_${q.entryId}"),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.width(2.dp).fillMaxHeight().background(p.glassLine))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(q.text, color = p.ink, fontFamily = GardenSerif, fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 22.sp)
                    Text(date, color = p.inkSoft, fontFamily = InterFamily, fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * What Zuri's read is doing below the buttons: the envelope while she writes, why it can't run, or
 * why it failed. The letter itself opens over the sky (see [ZuriLetter]).
 */
@Composable
private fun ZuriSection(state: SkyUiState, p: GardenPalette, animate: Boolean, onOpenSetup: () -> Unit) {
    val zuri = state.zuri
    if (state.route == SkyRoute.NONE && zuri.phase != ZuriPhase.WRITTEN) {
        SetupNeeded(p, onOpenSetup)
        return
    }
    when (zuri.phase) {
        ZuriPhase.READING -> Column(Modifier.fillMaxWidth().testTag("sky_zuri_reading"), horizontalAlignment = Alignment.CenterHorizontally) {
            ZuriEnvelope(animate)
            Text(stringResource(R.string.sky_zuri_reading), color = p.inkSoft, fontFamily = InterFamily, fontSize = 13.sp)
        }
        ZuriPhase.NEEDS_SETUP -> SetupNeeded(p, onOpenSetup)
        ZuriPhase.FAILED -> Text(zuri.text, color = p.inkSoft, fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp)
        ZuriPhase.WRITTEN, ZuriPhase.IDLE -> Unit
    }
}

/** The facts behind the story, as small glass chips. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FactChips(lines: List<String>, p: GardenPalette) {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.testTag("sky_insights"),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        lines.forEach { line ->
            Row(
                Modifier.clip(RoundedCornerShape(14.dp)).background(p.glass).border(1.dp, p.glassLine, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(GardenColors.Gold))
                Text(line, color = p.ink, fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

/**
 * The chosen constellation's name beside it, and the night each of its stars was written (the day
 * of the month) under the star. They fade in as the lines reach them.
 */
@Composable
private fun ConstellationLabels(state: SkyUiState, spots: Map<String, StarLayout.Point>, p: GardenPalette, drawn: Float, width: Float) {
    val selected = state.selected ?: return
    val pts = selected.entryIds.mapNotNull { id -> spots[id]?.let { id to it } }
    if (pts.isEmpty()) return
    val byId = state.entries.associateBy { it.id }
    val zone = java.time.ZoneId.systemDefault()
    val ink = if (p.darkScene) tintAt(state.constellations.indexOf(selected)) else GardenColors.GoldInk
    val alpha = ((drawn - 0.6f) / 0.4f).coerceIn(0f, 1f)
    val top = pts.minBy { it.second.y }.second
    val nameX = (top.x - 60f).coerceIn(4f, (width - 124f).coerceAtLeast(4f))
    val nameY = (top.y - 30f).coerceAtLeast(0f)
    Text(
        selected.name, color = ink.copy(alpha = alpha), fontFamily = GardenSerif, fontStyle = FontStyle.Italic, fontSize = 15.sp,
        textAlign = TextAlign.Center, maxLines = 1,
        modifier = Modifier.offset(x = nameX.dp, y = nameY.dp).width(120.dp).testTag("sky_constellation_name")
    )
    pts.forEach { (id, pt) ->
        val day = byId[id]?.let { java.time.Instant.ofEpochMilli(it.createdAt).atZone(zone).dayOfMonth } ?: return@forEach
        Text(
            day.toString(), color = p.inkSoft.copy(alpha = alpha * 0.9f), fontFamily = InterFamily, fontSize = 10.sp,
            modifier = Modifier.offset(x = (pt.x + 5f).dp, y = (pt.y + 4f).dp)
        )
    }
}

/** No on-device model yet: say why the read is kept on the phone, and offer Setup. */
@Composable
private fun SetupNeeded(p: GardenPalette, onOpenSetup: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("sky_setup_needed"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.sky_setup_needed), color = p.inkSoft, fontFamily = InterFamily,
            fontSize = 13.sp, lineHeight = 18.sp
        )
        QuietButton(stringResource(R.string.sky_setup), p, onClick = onOpenSetup, tag = "sky_setup")
    }
}

/** The calm locked card: Zuri's read is paid. The free parts above stay as they are. */
@Composable
private fun LockedCard(p: GardenPalette, onUpgrade: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().testTag("sky_locked"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            stringResource(R.string.sky_locked), color = p.inkSoft, fontFamily = InterFamily,
            fontSize = 13.sp, lineHeight = 18.sp
        )
        QuietButton(stringResource(R.string.sky_see_plans), p, onClick = onUpgrade, tag = "sky_see_plans")
    }
}

/** A quiet outlined pill: a real button, 48 dp tall. */
@Composable
private fun QuietButton(label: String, p: GardenPalette, onClick: () -> Unit, tag: String) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .border(1.dp, p.glassLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = p.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

/** The gold pill for Zuri's read, the same gold as the lantern. */
@Composable
private fun GoldButton(label: String, enabled: Boolean, onClick: () -> Unit, tag: String) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (enabled) GardenColors.Gold else GardenColors.GoldDeep)
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

/** The list of the constellation's reflections. A tap opens the note and closes the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadThemSheet(
    name: String,
    entries: List<ReflectionEntry>,
    onDismiss: () -> Unit,
    onOpenNote: (String) -> Unit
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("sky_sheet")) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                stringResource(R.string.sky_sheet_title, name), fontFamily = GardenSerif,
                fontWeight = FontWeight.SemiBold, fontSize = 22.sp, modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            if (entries.isEmpty()) {
                Text(stringResource(R.string.sky_sheet_empty), fontFamily = InterFamily)
            }
            entries.asReversed().forEach { entry ->
                val date = DateUtils.formatDateTime(
                    context, entry.createdAt,
                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_WEEKDAY
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) { onOpenNote(entry.id) }
                        .padding(vertical = 12.dp)
                        .testTag("sky_sheet_entry_${entry.id}")
                ) {
                    Text(date, fontFamily = InterFamily, fontSize = 12.sp)
                    // The sentence about the theme, not the note's first line (often a heading).
                    Text(
                        SkyInsights.sentenceAbout(entry.text, SkyInsights.keyOf(name)) ?: entry.text,
                        fontFamily = GardenSerif, fontSize = 16.sp, lineHeight = 22.sp,
                        maxLines = 3, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
