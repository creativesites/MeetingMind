package com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.feature.learn.CheckKind
import com.craftflowtechnologies.meetingmind.feature.learn.MarkResult
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.CheckMarkState
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.NumberJudgement
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.encodeOrder
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.judgeNumber
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.judgeOrder
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.parseOrder
import com.craftflowtechnologies.meetingmind.ui.theme.LearningTheme
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlin.random.Random

/*
 * The exam-style questions under a section (StudyBlocks.kt, CheckKind). Each kind has its own answer shape; they all
 * sit in one accent-bordered card, headed by what kind of question it is. Written answers go to [onMark]; without a
 * marker the card shows the rubric as a self-check.
 */

/** The heading for each kind, in plain words. */
internal fun checkKindLabel(kind: CheckKind): String = when (kind) {
    CheckKind.WORKED -> "Check yourself · worked problem"
    CheckKind.CHOICE -> "Check yourself · choose"
    CheckKind.READ_GRAPH -> "Check yourself · read the graph"
    CheckKind.EXPLAIN -> "Check yourself · explain why"
    CheckKind.ARGUE -> "Check yourself · argue a point"
    CheckKind.ORDER -> "Check yourself · put in order"
    CheckKind.RECALL -> "Check yourself · recall"
    CheckKind.CODE_TRACE -> "Check yourself · trace the code"
}

/** One exam-style question, by kind. [mark] is the state of its written marking; [onMark] asks for it. */
@Composable
internal fun StudyCheckCard(
    check: StudyCheck,
    mark: CheckMarkState,
    onMark: (String) -> Unit,
    onPlayFrom: (Long) -> Unit
) {
    val c = MM.colors
    MMCard(
        modifier = Modifier.semantics { contentDescription = checkKindLabel(check.kind) },
        contentPadding = MM.space.l
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                checkKindLabel(check.kind),
                style = MM.type.caption.copy(fontWeight = FontWeight.Bold),
                color = c.accent,
                modifier = Modifier.weight(1f)
            )
            check.marks?.let { Text("$it marks", style = MM.type.caption, color = c.inkSecondary) }
        }
        Text(check.prompt, style = MM.type.bodyStrong, color = c.ink)
        when (check.kind) {
            CheckKind.WORKED -> WorkedCheckBody(check)
            CheckKind.CHOICE, CheckKind.READ_GRAPH -> ChoiceCheckBody(check, onPlayFrom)
            CheckKind.EXPLAIN, CheckKind.ARGUE -> WrittenCheckBody(check, mark, onMark)
            CheckKind.ORDER -> OrderCheckBody(check)
            CheckKind.RECALL -> RevealCheckBody(check, withField = false)
            CheckKind.CODE_TRACE -> RevealCheckBody(check, withField = true)
        }
        if (check.kind != CheckKind.CHOICE && check.kind != CheckKind.READ_GRAPH) {
            check.sourceMs?.let { LectureTimeButton(it, onPlayFrom) }
        }
    }
}

/** The learner's answer field, labelled, with an optional unit after it. */
@Composable
private fun AnswerField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    numeric: Boolean = false,
    unit: String? = null
) {
    val c = MM.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("Your answer") },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 4,
            keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
            modifier = Modifier.weight(1f).heightIn(min = MMSize.minTouch)
        )
        unit?.let { Text(it, style = MM.type.secondary, color = c.inkSecondary) }
    }
}

/** A verdict panel: a tinted box with an icon and a word, so right and wrong are not colour alone. */
@Composable
private fun Verdict(right: Boolean, headline: String, lines: List<String>, mono: Boolean = false) {
    val c = MM.colors
    val palette = LearningTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MM.radius.small)
            .background(if (right) palette.successWash else palette.clayWash, MM.radius.small)
            .padding(MM.space.m),
        verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Icon(
                if (right) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = if (right) "Right" else "Not quite",
                tint = c.ink,
                modifier = Modifier.size(MMSize.iconSmall)
            )
            Text(headline, style = MM.type.bodyStrong, color = c.ink)
        }
        lines.forEach { line ->
            Text(
                line,
                style = if (mono) MM.type.secondary.copy(fontFamily = FontFamily.Monospace) else MM.type.secondary,
                color = c.ink
            )
        }
    }
}

// ---------------------------------------------------------------------------------- WORKED

@Composable
private fun WorkedCheckBody(check: StudyCheck) {
    val c = MM.colors
    var text by rememberSaveable(check.id) { mutableStateOf("") }
    var checked by rememberSaveable(check.id) { mutableStateOf(false) }
    var showSteps by rememberSaveable(check.id) { mutableStateOf(false) }
    val expected = check.numericAnswer
    AnswerField(
        value = text,
        onValueChange = {
            text = it
            checked = false
        },
        numeric = true,
        unit = check.unit
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        PrimaryButton(
            "Check",
            onClick = { checked = true },
            modifier = Modifier.weight(1f),
            enabled = text.isNotBlank()
        )
        SecondaryButton("Show steps", onClick = {
            showSteps = true
            checked = true
        })
    }
    if (checked || showSteps) {
        val judgement = expected?.let { judgeNumber(text, it, check.tolerance) }
        val unitText = check.unit?.let { " $it" }.orEmpty()
        when {
            showSteps && judgement !is NumberJudgement.Right -> Verdict(
                right = false,
                headline = "Here is how it works",
                lines = check.steps.mapIndexed { i, s -> "${i + 1}  $s" },
                mono = true
            )
            judgement is NumberJudgement.Right -> Verdict(
                right = true,
                headline = "Right: ${formatValue(judgement.value.toFloat())}$unitText",
                lines = check.steps.mapIndexed { i, s -> "${i + 1}  $s" },
                mono = true
            )
            judgement is NumberJudgement.Wrong -> Verdict(
                right = false,
                headline = "Not quite. Here are the steps",
                lines = check.steps.mapIndexed { i, s -> "${i + 1}  $s" },
                mono = true
            )
            judgement is NumberJudgement.NotANumber -> Text(
                "Type a number, like ${expected?.let { formatValue(it.toFloat()) }.orEmpty()}.",
                style = MM.type.secondary,
                color = c.inkSecondary
            )
            judgement == NumberJudgement.Empty -> Text(
                "Type your answer first, or show the steps.",
                style = MM.type.secondary,
                color = c.inkSecondary
            )
            else -> Verdict(right = false, headline = "Here is how it works", lines = check.steps, mono = true)
        }
    }
}

// ---------------------------------------------------------------------------------- CHOICE and READ_GRAPH

@Composable
private fun ChoiceCheckBody(check: StudyCheck, onPlayFrom: (Long) -> Unit) {
    val c = MM.colors
    var picked by rememberSaveable(check.id) { mutableStateOf(-1) }
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        check.options.forEachIndexed { i, option ->
            val isPicked = picked == i
            val right = check.correctIndex == i
            val border = when {
                isPicked && right -> c.success
                isPicked -> c.warning
                else -> c.lineSoft
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(MM.radius.small)
                    .background(if (isPicked) c.accentWash else c.surfaceSunk, MM.radius.small)
                    .border(if (isPicked) 2.dp else MMSize.hairline, border, MM.radius.small)
                    .selectable(selected = isPicked, role = Role.RadioButton, onClick = { picked = i })
                    .padding(horizontal = MM.space.m, vertical = MM.space.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                Text(option, style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                if (isPicked && check.correctIndex != null) {
                    Icon(
                        if (right) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = if (right) "Right" else "Not quite",
                        tint = c.ink,
                        modifier = Modifier.size(MMSize.iconSmall)
                    )
                }
            }
        }
    }
    if (picked >= 0) {
        val right = check.correctIndex == picked
        if (check.correctIndex != null) {
            Verdict(right = right, headline = if (right) "Right." else "Not quite.", lines = listOf(check.answer))
        } else {
            Text(check.answer, style = MM.type.body, color = c.ink)
        }
        check.sourceMs?.let { LectureTimeButton(it, onPlayFrom) }
    }
}

// ---------------------------------------------------------------------------------- EXPLAIN and ARGUE

@Composable
private fun WrittenCheckBody(check: StudyCheck, mark: CheckMarkState, onMark: (String) -> Unit) {
    val c = MM.colors
    var text by rememberSaveable(check.id) { mutableStateOf("") }
    AnswerField(value = text, onValueChange = { text = it }, singleLine = false)
    PrimaryButton(
        "Mark my answer",
        onClick = { onMark(text) },
        modifier = Modifier.fillMaxWidth(),
        enabled = text.isNotBlank() && !mark.loading
    )
    when {
        mark.loading -> Text("Marking your answer against the lecture…", style = MM.type.secondary, color = c.inkSecondary)
        mark.error != null -> Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Text(mark.error, style = MM.type.secondary, color = c.warning)
            SecondaryButton("Try again", onClick = { onMark(text) })
        }
        mark.result != null -> MarkResultView(mark.result)
        mark.selfCheck -> SelfCheckView(check)
    }
}

/** The marked answer: the headline, what it met (ticked), and what would earn the rest (with the lecture to check). */
@Composable
private fun MarkResultView(result: MarkResult) {
    val c = MM.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MM.radius.small)
            .background(c.track, MM.radius.small)
            .padding(MM.space.m),
        verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        Text(result.headline, style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.semantics { contentDescription = "Marked: ${result.headline}" })
        result.met.forEach { point ->
            Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Text("✓", style = MM.type.bodyStrong, color = c.success)
                Text(point, style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f))
            }
        }
        result.toImprove.forEach { point ->
            Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Text("+", style = MM.type.bodyStrong, color = c.goldInk)
                Text(point, style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** No marker is wired: the rubric is the check, so the learner ticks their own answer against it. */
@Composable
private fun SelfCheckView(check: StudyCheck) {
    val c = MM.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MM.radius.small)
            .background(c.track, MM.radius.small)
            .padding(MM.space.m),
        verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        Text("Check your answer against these points", style = MM.type.bodyStrong, color = c.ink)
        val points = check.rubric.ifEmpty { listOf(check.answer) }
        points.forEach { point ->
            Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Text("•", style = MM.type.bodyStrong, color = c.inkSecondary)
                Text(point, style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------------------------- ORDER

@Composable
private fun OrderCheckBody(check: StudyCheck) {
    val c = MM.colors
    // The items as the learner sees them: shuffled, but the same every time for this check.
    val shown = remember(check.id, check.items) {
        val shuffled = check.items.shuffled(Random(check.id.hashCode().toLong()))
        if (shuffled == check.items && check.items.size > 1) shuffled.reversed() else shuffled
    }
    var saved by rememberSaveable(check.id) { mutableStateOf("") }
    var checked by rememberSaveable(check.id) { mutableStateOf(false) }
    val picked = parseOrder(saved, shown.size)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        shown.forEachIndexed { i, item ->
            val position = picked.indexOf(i)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = MMSize.minTouch)
                    .clip(MM.radius.small)
                    .background(if (position >= 0) c.accentWash else c.surfaceSunk, MM.radius.small)
                    .border(MMSize.hairline, c.lineSoft, MM.radius.small)
                    .clickable(role = Role.Button) {
                        val next = if (position >= 0) picked - i else picked + i
                        saved = encodeOrder(next)
                        checked = false
                    }
                    .padding(horizontal = MM.space.m, vertical = MM.space.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                Box(
                    Modifier
                        .size(MMSize.iconSmall + 8.dp)
                        .clip(MM.radius.pill)
                        .background(if (position >= 0) c.accent else c.surface, MM.radius.pill)
                        .border(MMSize.hairline, c.lineSoft, MM.radius.pill),
                    contentAlignment = Alignment.Center
                ) {
                    if (position >= 0) {
                        Text("${position + 1}", style = MM.type.caption.copy(fontWeight = FontWeight.Bold), color = c.onAccent)
                    }
                }
                Text(item, style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f))
            }
        }
    }
    if (picked.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            if (picked.size == shown.size) {
                PrimaryButton("Check my order", onClick = { checked = true }, modifier = Modifier.weight(1f))
            }
            SecondaryButton("Start again", onClick = {
                saved = ""
                checked = false
            })
        }
    }
    if (checked && picked.size == shown.size) {
        val right = judgeOrder(shown, picked, check.items)
        val correct = check.items.mapIndexed { i, item -> "${i + 1}. $item" }
        Verdict(
            right = right,
            headline = if (right) "In order." else "Not quite.",
            lines = if (right) listOf(check.answer) else correct
        )
    }
}

// ---------------------------------------------------------------------------------- RECALL and CODE_TRACE

@Composable
private fun RevealCheckBody(check: StudyCheck, withField: Boolean) {
    val c = MM.colors
    var revealed by rememberSaveable(check.id) { mutableStateOf(false) }
    var text by rememberSaveable(check.id) { mutableStateOf("") }
    if (withField) AnswerField(value = text, onValueChange = { text = it }, singleLine = false)
    if (revealed) {
        Text("Answer", style = MM.type.caption, color = c.inkMuted)
        Text(check.answer, style = MM.type.body, color = c.ink)
        check.steps.forEachIndexed { i, step ->
            Text("${i + 1}  $step", style = MM.type.secondary.copy(fontFamily = FontFamily.Monospace), color = c.ink)
        }
    } else {
        SecondaryButton("Reveal", onClick = { revealed = true })
    }
}
