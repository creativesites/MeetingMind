package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.feature.learn.SkyState
import com.craftflowtechnologies.meetingmind.feature.learn.ui.common.SkyView
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.StudyFixedColors

/*
 * The Learn home's pieces. The evening's night-sky surfaces use StudyFixedColors in both themes,
 * on purpose: the sky is dark in light mode too (design/learning-homes/README.md).
 */

/** A night-sky card: the one dark surface in light mode. */
@Composable
internal fun NightCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MM.radius.card)
            .background(StudyFixedColors.Night)
            .padding(MM.space.l),
        verticalArrangement = spacedBy(MM.space.m),
        content = content
    )
}

/** The sky with an optional labelled comet for an exam within two weeks. */
@Composable
internal fun SkyBlock(sky: SkyState, comet: ExamComet?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth()) {
        SkyView(sky = sky, ignite = emptySet())
        if (comet != null) {
            Row(
                Modifier.align(Alignment.TopEnd).padding(MM.space.s).semantics { contentDescription = "Exam: ${comet.label}" },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(Modifier.size(width = 44.dp, height = 10.dp)) {
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(Color.Transparent, StudyFixedColors.Gold)),
                        start = Offset(0f, size.height / 2),
                        end = Offset(size.width - 6.dp.toPx(), size.height / 2),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(StudyFixedColors.Gold, radius = 3.5.dp.toPx(), center = Offset(size.width - 4.dp.toPx(), size.height / 2))
                }
                Spacer(Modifier.width(MM.space.xs))
                Text(comet.label, style = MM.type.caption, color = StudyFixedColors.Gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A readiness ring: a track, an arc for [readiness] (0..1), the percentage in the middle. */
@Composable
internal fun ExamRing(readiness: Float, label: String, size: Dp = 52.dp) {
    val fraction = readiness.coerceIn(0f, 1f)
    val percent = (fraction * 100).toInt()
    val track = MM.colors.track
    val arc = MM.colors.accent
    Box(
        Modifier.size(size).semantics(mergeDescendants = true) { contentDescription = "$label, $percent percent ready" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2
            val box = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, -90f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = box, style = Stroke(stroke))
            drawArc(arc, -90f, 360f * fraction, useCenter = false, topLeft = Offset(inset, inset), size = box, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text("$percent%", style = MM.type.caption, color = MM.colors.ink)
    }
}

/** A tile with a big number, a label and a line of detail. Quiet surface; the whole tile is the target. */
@Composable
internal fun StatTile(
    headline: String,
    label: String,
    detail: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    ring: (@Composable () -> Unit)? = null
) {
    MMCard(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "$headline $label. $detail"
        }.then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentPadding = MM.space.m
    ) {
        if (ring != null) {
            ring()
        } else {
            Text(headline, style = MM.type.display, color = MM.colors.ink)
        }
        Spacer(Modifier.height(MM.space.xs))
        Text(label, style = MM.type.bodyStrong, color = MM.colors.ink)
        Text(detail, style = MM.type.caption, color = MM.colors.inkSecondary)
    }
}

/** A lecture from today: course chip, time, the stressed moments as marks, and whether its lesson is ready. */
@Composable
internal fun ClassLectureCard(lecture: ClassLecture, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val marks = lecture.stressedCount.coerceIn(0, MAX_MARKS)
    Column(
        modifier
            .width(LECTURE_CARD_WIDTH)
            .clip(MM.radius.card)
            .background(StudyFixedColors.Night)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(MM.space.m),
        verticalArrangement = spacedBy(MM.space.s)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            lecture.courseCode?.let { code ->
                Text(
                    code,
                    style = MM.type.caption,
                    color = StudyFixedColors.Night,
                    modifier = Modifier.clip(MM.radius.small).background(StudyFixedColors.Star).padding(horizontal = MM.space.s, vertical = MM.space.xs)
                )
                Spacer(Modifier.width(MM.space.s))
            }
            Text("${lecture.timeLabel}${lecture.durationLabel?.let { " · $it" }.orEmpty()}", style = MM.type.caption, color = StudyFixedColors.InkSoft)
        }
        Text(lecture.title, style = MM.type.bodyStrong, color = StudyFixedColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Canvas(Modifier.fillMaxWidth().heightIn(min = 20.dp)) {
            val track = 4.dp.toPx()
            val y = size.height / 2
            drawLine(StudyFixedColors.Faint.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), track, StrokeCap.Round)
            val progress = if (lecture.ready) 1f else 0.5f
            drawLine(StudyFixedColors.Star, Offset(0f, y), Offset(size.width * progress, y), track, StrokeCap.Round)
            for (i in 0 until marks) {
                val x = size.width * (i + 1f) / (marks + 1f)
                drawLine(StudyFixedColors.Gold, Offset(x, y - 8.dp.toPx()), Offset(x, y + 8.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        val moments = when (marks) {
            0 -> ""
            1 -> "1 moment your lecturer stressed"
            else -> "$marks moments your lecturer stressed"
        }
        val lesson = if (lecture.ready) countWord(lecture.ideaCount, "idea", "ideas") else "Making lesson…"
        Text(listOf(moments, lesson).filter { it.isNotBlank() }.joinToString(" · "), style = MM.type.caption, color = StudyFixedColors.InkSoft)
    }
}

private const val MAX_MARKS = 4
private val LECTURE_CARD_WIDTH: Dp = 258.dp

/** The one red action on a Learn screen: the recording colour with its on-colour, as the mockups' record button. */
@Composable
internal fun RecordButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    Button(
        onClick = onClick,
        shape = MM.radius.pill,
        modifier = modifier.heightIn(min = MMSize.minTouch),
        colors = ButtonDefaults.buttonColors(containerColor = c.recording, contentColor = c.onAccent),
        contentPadding = PaddingValues(horizontal = MM.space.xl, vertical = MM.space.s)
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(c.onAccent))
        Spacer(Modifier.width(MM.space.s))
        Text(text, style = MM.type.bodyStrong, maxLines = 1)
    }
}

/** Dots for the seven days of this week, Monday first. Studied days are filled; the words say it too. */
@Composable
internal fun WeekDots(studied: List<Boolean>, todayIndex: Int, modifier: Modifier = Modifier) {
    val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    val letters = listOf("M", "T", "W", "T", "F", "S", "S")
    val count = studied.count { it }
    MMCard(modifier, contentPadding = MM.space.l) {
        Text("This week", style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.semantics { heading() })
        Row(Modifier.fillMaxWidth().padding(top = MM.space.s), horizontalArrangement = Arrangement.SpaceBetween) {
            letters.forEachIndexed { i, letter ->
                val done = studied.getOrElse(i) { false }
                val state = when {
                    done -> "studied"
                    i == todayIndex -> "today"
                    else -> "not studied"
                }
                Column(
                    Modifier.semantics(mergeDescendants = true) { contentDescription = "${names[i]}, $state" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = spacedBy(MM.space.xs)
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .then(
                                when {
                                    done -> Modifier.background(MM.colors.accent)
                                    i == todayIndex -> Modifier.border(2.dp, MM.colors.accent, CircleShape)
                                    else -> Modifier.background(MM.colors.surfaceSunk)
                                }
                            )
                    )
                    Text(letter, style = MM.type.caption, color = MM.colors.inkSecondary)
                }
            }
        }
        Text(
            if (count == 0) "Short and often beats long and rare." else "$count study ${if (count == 1) "day" else "days"} so far. Short and often beats long and rare.",
            style = MM.type.secondary,
            color = MM.colors.inkSecondary,
            modifier = Modifier.padding(top = MM.space.s)
        )
    }
}

/** Zuri's one line, beside the companion. */
@Composable
internal fun ZuriLine(line: String, modifier: Modifier = Modifier) {
    if (line.isBlank()) return
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        ZuriSlot(CompanionPage.STUDY_HOME, 44.dp, state = CompanionState.IDLE)
        Spacer(Modifier.width(MM.space.m))
        Text(
            line,
            style = MM.type.body,
            color = MM.colors.ink,
            modifier = Modifier
                .weight(1f)
                .clip(MM.radius.bubble)
                .background(MM.colors.surface)
                .border(MMSize.hairline, MM.colors.line, MM.radius.bubble)
                .padding(MM.space.m)
        )
    }
}

/**
 * The four "Add to your learning" tiles: Record (the one red action), Video link, Slides, Board.
 * Each is at least 48 dp tall and labelled.
 */
@Composable
internal fun AddToLearningRow(
    onRecord: () -> Unit,
    onVideo: () -> Unit,
    onSlides: () -> Unit,
    onBoard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = spacedBy(MM.space.s)) {
        AddTile("Record", Modifier.weight(1f), recording = true, onClick = onRecord) { tint ->
            Box(Modifier.size(16.dp).clip(CircleShape).background(tint))
        }
        AddTile("Video link", Modifier.weight(1f).testTag("learning_tile_video"), onClick = onVideo) { tint ->
            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = tint, modifier = Modifier.size(MMSize.iconSmall))
        }
        AddTile("Slides", Modifier.weight(1f), onClick = onSlides) { tint ->
            Icon(Icons.Rounded.Description, contentDescription = null, tint = tint, modifier = Modifier.size(MMSize.iconSmall))
        }
        AddTile("Board", Modifier.weight(1f), onClick = onBoard) { tint ->
            Icon(Icons.Rounded.Image, contentDescription = null, tint = tint, modifier = Modifier.size(MMSize.iconSmall))
        }
    }
}

@Composable
private fun AddTile(
    label: String,
    modifier: Modifier,
    recording: Boolean = false,
    onClick: () -> Unit,
    glyph: @Composable (Color) -> Unit
) {
    val c = MM.colors
    val tint = if (recording) c.onAccent else c.ink
    Column(
        modifier
            .heightIn(min = 88.dp)
            .clip(MM.radius.card)
            .background(if (recording) c.recording else c.surface)
            .then(if (recording) Modifier else Modifier.border(MMSize.hairline, c.line, MM.radius.card))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = MM.space.m)
            .semantics(mergeDescendants = true) { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        glyph(tint)
        Spacer(Modifier.height(MM.space.xs))
        Text(label, style = MM.type.caption, color = if (recording) c.onAccent else c.ink, maxLines = 1)
    }
}
