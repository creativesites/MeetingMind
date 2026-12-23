package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.feature.world.ui.WritingWorld
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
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
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.delay
import java.time.LocalDate

/** The page's line height: every face sits on the same ruled lines. */
private val LineHeight = 30.sp

/** How long fresh ink takes to dry, milliseconds. */
private const val DryMs = 900L

/**
 * Today's page: paper with a margin and ruled lines, a ribbon, the date, an optional mood circled in
 * pencil, the day's question pencilled in, a pressed bloom taped on, and the words, which go down
 * in wet ink and dry. After a pause Zuri leaves a question in the margin; answering it is optional.
 */
@Composable
fun JournalWriteScreen(
    date: LocalDate,
    page: Int,
    draft: JournalPageDraft,
    onDraft: (JournalPageDraft) -> Unit,
    blooms: List<String>,
    animate: Boolean,
    time: State<Float>,
    onTalk: () -> Unit,
    onDone: () -> Unit,
    onClose: () -> Unit,
    onPages: () -> Unit
) {
    val desk = JournalColors.desk(MM.colors.isDark)
    var suggestion by remember { mutableStateOf<String?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    // Zuri leans in once the pen has rested a while, and only once a page.
    LaunchedEffect(draft.text, dismissed, draft.marginQuestion) {
        if (dismissed || draft.marginQuestion != null) { suggestion = null; return@LaunchedEffect }
        suggestion = null
        delay(JournalMargin.PAUSE_MS)
        if (JournalMargin.ready(draft.text, JournalMargin.PAUSE_MS)) suggestion = JournalMargin.question(draft.text)
    }
    Box(Modifier.fillMaxSize().drawBehind { drawDesk(desk, time.value) }.testTag("journal_write")) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            JournalTopBar(desk, onClose, onPages)
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp)) {
                Paper(date, page, draft, onDraft, animate, time, suggestion, onAnswer = {
                    onDraft(draft.copy(marginQuestion = suggestion)); suggestion = null
                }, onNotNow = { dismissed = true; suggestion = null })
                // Zuri peeks in from the right edge while it wonders.
                androidx.compose.animation.AnimatedVisibility(
                    visible = suggestion != null,
                    enter = slideInHorizontally(tween(if (animate) 500 else 0)) { it / 2 } + fadeIn(),
                    exit = slideOutHorizontally(tween(if (animate) 300 else 0)) { it / 2 } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 18.dp, y = (-12).dp)
                ) { ZuriSlot(page = CompanionPage.HOME, size = 60.dp, state = CompanionState.CURIOUS) }
            }
            Toolbar(draft, onDraft, blooms, onTalk, onDone)
        }
    }
}

@Composable
private fun Paper(
    date: LocalDate,
    page: Int,
    draft: JournalPageDraft,
    onDraft: (JournalPageDraft) -> Unit,
    animate: Boolean,
    time: State<Float>,
    suggestion: String?,
    onAnswer: () -> Unit,
    onNotNow: () -> Unit
) {
    val scroll = rememberScrollState()
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp)).paper()
            .drawBehind {
                // The margin line.
                val x = 40.dp.toPx()
                drawLine(JournalColors.Margin, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            }
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 52.dp, end = 22.dp, top = 22.dp, bottom = 90.dp)) {
            WritingWorld(draft.text, draft.mood)
            Text(JournalDates.weekday(date), color = JournalColors.Ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 28.sp)
            Text(JournalDates.line(date, page), color = JournalColors.InkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 2.dp))
            Moods(draft.mood, animate) { onDraft(draft.copy(mood = if (draft.mood == it) null else it)) }
            draft.prompt?.let {
                Text(it, color = JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 22.sp, lineHeight = 26.sp, modifier = Modifier.padding(top = 10.dp).testTag("journal_prompt"))
            }
            draft.bloom?.let { PressedBloom(it, Modifier.padding(top = 12.dp)) }
            InkField(
                value = draft.text, onValue = { onDraft(draft.copy(text = it)) }, hand = draft.hand, animate = animate,
                placeholder = stringResource(R.string.journal_placeholder), tag = "journal_text",
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 240.dp)
            )
            AnimatedVisibility(visible = suggestion != null, enter = fadeIn(tween(if (animate) 700 else 0)), exit = fadeOut(tween(200))) {
                MarginNote(suggestion.orEmpty(), onAnswer, onNotNow)
            }
            draft.marginQuestion?.let { q ->
                Column(Modifier.padding(top = 14.dp).testTag("journal_margin_answer")) {
                    Text(q, color = JournalColors.Indigo, fontFamily = CaveatFamily, fontSize = 22.sp, lineHeight = 26.sp)
                    InkField(
                        value = draft.marginAnswer, onValue = { onDraft(draft.copy(marginAnswer = it)) }, hand = draft.hand, animate = animate,
                        placeholder = stringResource(R.string.journal_margin_placeholder), tag = "journal_margin_text",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp)
                    )
                }
            }
        }
        Ribbon(time, animate, Modifier.align(Alignment.TopEnd).padding(end = 26.dp))
        PageCurl(time, animate, Modifier.align(Alignment.BottomEnd))
    }
}

/** The four mood words; the chosen one gets a pencil circle that draws itself. */
@Composable
private fun Moods(mood: JournalMood?, animate: Boolean, onPick: (JournalMood) -> Unit) {
    Column(Modifier.padding(top = 14.dp)) {
        Text(stringResource(R.string.journal_mood_label), color = JournalColors.InkSoft, fontFamily = InterFamily, fontSize = 11.sp)
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            JournalMood.entries.forEach { m ->
                val chosen = m == mood
                val draw = remember { Animatable(if (chosen) 1f else 0f) }
                LaunchedEffect(chosen) {
                    if (!chosen) draw.snapTo(0f)
                    else if (animate) { draw.snapTo(0f); draw.animateTo(1f, tween(520)) } else draw.snapTo(1f)
                }
                val label = stringResource(R.string.journal_mood_choose, m.label.lowercase())
                Box(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                        .selectable(selected = chosen, role = Role.RadioButton) { onPick(m) }
                        .semantics { contentDescription = label }
                        .drawBehind {
                            val k = draw.value
                            if (k > 0f) {
                                val inset = 3.dp.toPx()
                                drawArc(
                                    JournalColors.Pencil, startAngle = -100f, sweepAngle = 370f * k, useCenter = false,
                                    topLeft = Offset(inset, inset), size = Size(size.width - inset * 2, size.height - inset * 2),
                                    style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                        .padding(horizontal = 10.dp)
                        .testTag("journal_mood_${m.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(m.label.uppercase(), color = if (chosen) JournalColors.Ink else JournalColors.InkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp)
                }
            }
        }
    }
}

/**
 * The words, on ruled lines, in the book face or in handwriting. New words go down in wet blue-grey
 * ink and dry to the page's ink within a second.
 */
@Composable
private fun InkField(value: String, onValue: (String) -> Unit, hand: Boolean, animate: Boolean, placeholder: String, tag: String, modifier: Modifier) {
    var wetFrom by remember { mutableStateOf(Int.MAX_VALUE) }
    var drying by remember { mutableStateOf(1f) }
    var serial by remember { mutableStateOf(0) }
    LaunchedEffect(serial) {
        if (serial == 0) return@LaunchedEffect
        val start = withFrameMillis { it }
        while (drying < 1f) {
            val n = withFrameMillis { it }
            drying = ((n - start).toFloat() / DryMs).coerceIn(0f, 1f)
        }
        wetFrom = Int.MAX_VALUE
    }
    val style = if (hand) TextStyle(fontFamily = CaveatFamily, fontSize = 23.sp, lineHeight = LineHeight, color = JournalColors.Ink)
    else TextStyle(fontFamily = FrauncesFamily, fontSize = 17.sp, lineHeight = LineHeight, color = JournalColors.Ink)
    val ink = remember(wetFrom, drying) { WetInk(wetFrom, lerp(JournalColors.InkWet, JournalColors.Ink, drying)) }
    BasicTextField(
        value = value,
        onValueChange = { next ->
            if (animate && next.length > value.length) {
                // The words just written are wet; earlier ones have dried.
                if (wetFrom > value.length || drying >= 1f) wetFrom = value.length
                drying = 0f
                serial++
            }
            onValue(next)
        },
        textStyle = style,
        cursorBrush = SolidColor(JournalColors.Ink),
        visualTransformation = if (animate) ink else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier.testTag(tag).drawBehind {
            val lh = LineHeight.toPx()
            var y = lh - 4.dp.toPx()
            while (y < size.height) {
                drawLine(JournalColors.Rule, Offset(-12.dp.toPx(), y), Offset(size.width, y), strokeWidth = 1f)
                y += lh
            }
        },
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = JournalColors.Pencil.copy(alpha = 0.6f)))
                inner()
            }
        }
    )
}

/** Colours the characters from [from] on in [colour]: the ink still drying. */
private class WetInk(private val from: Int, private val colour: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (from >= text.length) return TransformedText(text, OffsetMapping.Identity)
        val out = buildAnnotatedString {
            append(text)
            addStyle(SpanStyle(color = colour), from.coerceAtLeast(0), text.length)
        }
        return TransformedText(out, OffsetMapping.Identity)
    }

    override fun equals(other: Any?): Boolean = other is WetInk && other.from == from && other.colour == colour
    override fun hashCode(): Int = from * 31 + colour.hashCode()
}

/** Zuri's question, in indigo ink in the margin, with an arrow towards the words. */
@Composable
private fun MarginNote(question: String, onAnswer: () -> Unit, onNotNow: () -> Unit) {
    Column(
        Modifier.padding(top = 16.dp).fillMaxWidth().semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite }.testTag("journal_margin_note"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Canvas(Modifier.size(26.dp, 18.dp)) {
                val p = Path().apply { moveTo(size.width, size.height * 0.8f); quadraticTo(size.width * 0.4f, size.height, size.width * 0.1f, size.height * 0.25f) }
                drawPath(p, JournalColors.Indigo, style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
                drawLine(JournalColors.Indigo, Offset(size.width * 0.1f, size.height * 0.25f), Offset(size.width * 0.32f, size.height * 0.2f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                drawLine(JournalColors.Indigo, Offset(size.width * 0.1f, size.height * 0.25f), Offset(size.width * 0.18f, size.height * 0.48f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
            }
            Text(stringResource(R.string.journal_margin_label).uppercase(), color = JournalColors.Indigo.copy(alpha = 0.8f), fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.2.sp)
        }
        Text(question, color = JournalColors.Indigo, fontFamily = CaveatFamily, fontSize = 23.sp, lineHeight = 27.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(JournalColors.Indigo)
                    .clickable(role = Role.Button, onClick = onAnswer).padding(horizontal = 16.dp).testTag("journal_margin_yes"),
                contentAlignment = Alignment.Center
            ) { Text(stringResource(R.string.journal_margin_answer), color = JournalColors.Paper, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, JournalColors.Indigo.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onNotNow).padding(horizontal = 16.dp).testTag("journal_margin_no"),
                contentAlignment = Alignment.Center
            ) { Text(stringResource(R.string.journal_margin_not_now), color = JournalColors.Indigo, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
        }
    }
}

/** A bloom pressed flat and taped in with two strips of washi tape, with its name pencilled under it. */
@Composable
internal fun PressedBloom(title: String, modifier: Modifier = Modifier, small: Boolean = false) {
    Column(modifier.testTag("journal_bloom"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.size(if (small) 54.dp else 84.dp, if (small) 54.dp else 84.dp)) {
            val c = Offset(size.width * 0.5f, size.height * 0.4f)
            val s = size.width / 84f
            drawLine(GardenColors.StemResting, Offset(c.x, c.y), Offset(c.x - 6f * s, size.height * 0.95f), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
            rotate(-30f, Offset(c.x - 3f * s, c.y + 30f * s)) { drawOval(GardenColors.LeafResting, topLeft = Offset(c.x - 16f * s, c.y + 26f * s), size = Size(14f * s, 7f * s)) }
            for (i in 0 until 6) rotate(i * 60f, c) {
                drawOval(GardenColors.GoldSoft.copy(alpha = 0.92f), topLeft = Offset(c.x - 6.5f * s, c.y - 20f * s), size = Size(13f * s, 20f * s))
            }
            drawCircle(GardenColors.BloomCore, radius = 6f * s, center = c)
            // Washi tape across the stem and over a petal.
            rotate(-18f, Offset(c.x - 8f * s, size.height * 0.78f)) {
                drawRect(JournalColors.Washi, topLeft = Offset(c.x - 26f * s, size.height * 0.74f), size = Size(36f * s, 10f * s))
            }
            rotate(24f, Offset(c.x + 14f * s, c.y - 16f * s)) {
                drawRect(JournalColors.Washi, topLeft = Offset(c.x + 2f * s, c.y - 22f * s), size = Size(30f * s, 9f * s))
            }
        }
        if (!small) Text(stringResource(R.string.journal_pressed_from, title), color = JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 18.sp)
    }
}

/** The ribbon bookmark, hanging from the top and swaying a little. */
@Composable
private fun Ribbon(time: State<Float>, animate: Boolean, modifier: Modifier) {
    Canvas(modifier.size(18.dp, 120.dp)) {
        val sway = if (animate) 3f * Wind.wave(time.value, 5.5f) else 0f
        rotate(sway, Offset(size.width / 2f, 0f)) {
            val w = size.width * 0.7f
            val x = (size.width - w) / 2f
            val p = Path().apply {
                moveTo(x, 0f); lineTo(x + w, 0f); lineTo(x + w, size.height); lineTo(x + w / 2f, size.height - w * 0.6f); lineTo(x, size.height); close()
            }
            drawPath(p, JournalColors.Ribbon)
            drawLine(Color.Black.copy(alpha = 0.12f), Offset(x + w * 0.5f, 0f), Offset(x + w * 0.5f, size.height - w), strokeWidth = 0.8f)
        }
    }
}

/** The corner of the page lifting a little, as if breathing. */
@Composable
private fun PageCurl(time: State<Float>, animate: Boolean, modifier: Modifier) {
    Canvas(modifier.size(46.dp)) {
        val k = if (animate) 0.85f + 0.15f * Wind.wave(time.value, 4.5f) else 1f
        val d = size.width * k
        val fold = Path().apply { moveTo(size.width, size.height - d); lineTo(size.width - d, size.height); lineTo(size.width - d * 0.9f, size.height - d * 0.9f); close() }
        drawPath(Path().apply { moveTo(size.width, size.height - d); lineTo(size.width, size.height); lineTo(size.width - d, size.height); close() }, JournalColors.PaperShade.copy(alpha = 0.5f))
        drawPath(fold, Brush.linearGradient(listOf(JournalColors.PaperEdge, JournalColors.Paper), start = Offset(size.width - d, size.height), end = Offset(size.width, size.height - d)))
    }
}

/** Talk, press a bloom, handwriting, and Done. */
@Composable
private fun Toolbar(draft: JournalPageDraft, onDraft: (JournalPageDraft) -> Unit, blooms: List<String>, onTalk: () -> Unit, onDone: () -> Unit) {
    val desk = JournalColors.desk(MM.colors.isDark)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ToolButton(stringResource(R.string.journal_tool_talk), "journal_tool_talk", desk.ink, onTalk) {
            Icon(Icons.Outlined.Mic, contentDescription = null, tint = desk.ink, modifier = Modifier.size(20.dp))
        }
        if (blooms.isNotEmpty()) {
            val pressed = draft.bloom != null
            ToolButton(
                stringResource(if (pressed) R.string.journal_tool_bloom_remove else R.string.journal_tool_bloom), "journal_tool_bloom", desk.ink,
                { onDraft(draft.copy(bloom = if (pressed) null else blooms.first())) }
            ) { Icon(Icons.Outlined.LocalFlorist, contentDescription = null, tint = if (pressed) GardenColors.GoldDeep else desk.ink, modifier = Modifier.size(20.dp)) }
        }
        val handLabel = stringResource(if (draft.hand) R.string.journal_tool_hand_off else R.string.journal_tool_hand)
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Switch, onClickLabel = handLabel) { onDraft(draft.copy(hand = !draft.hand)) }
                .semantics { contentDescription = handLabel; stateDescription = if (draft.hand) "On" else "Off" }
                .testTag("journal_tool_hand"),
            contentAlignment = Alignment.Center
        ) { Text("Aa", color = desk.ink, fontFamily = if (draft.hand) CaveatFamily else FrauncesFamily, fontSize = if (draft.hand) 22.sp else 17.sp) }
        Spacer(Modifier.weight(1f))
        GoldPill(stringResource(R.string.journal_done), "journal_done", Modifier.width(120.dp), onDone)
    }
}

@Composable
private fun ToolButton(label: String, tag: String, tint: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }.testTag(tag).graphicsLayer { },
        contentAlignment = Alignment.Center
    ) { icon() }
}
