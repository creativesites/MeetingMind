package com.craftflowtechnologies.meetingmind.feature.learn.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.craftflowtechnologies.meetingmind.core.learning.NumberCheck
import com.craftflowtechnologies.meetingmind.core.ui.mm.InsetPanel
import com.craftflowtechnologies.meetingmind.feature.learn.AnswerFeedback
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeAnswer
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeItem
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeNumber
import com.craftflowtechnologies.meetingmind.feature.learn.numberText
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * Number entry for a calculation: type the number (decimal keyboard, the unit shown after the box), Check,
 * then the result is marked within the tolerance and the lecture's steps are shown.
 */
@Composable
internal fun NumberItem(
    item: PracticeNumber,
    index: Int,
    feedback: AnswerFeedback?,
    onAnswer: (PracticeAnswer) -> Unit,
    onNotSure: () -> Unit,
    onContinue: () -> Unit,
    onPlaySource: (PracticeItem) -> Unit
) {
    val c = MM.colors
    var text by remember(index) { mutableStateOf("") }
    val parsed = NumberCheck.parse(text)
    val pose = rememberChoicePose(index, feedback?.correct)
    val unitLabel = item.unit.takeIf { it.isNotBlank() }
    val unitSuffix: (@Composable () -> Unit)? = if (unitLabel == null) null else {
        { Text(unitLabel, style = MM.type.bodyStrong) }
    }
    ItemFrame(
        item = item,
        sourceLabel = item.sourceLabel,
        sourceStartMs = item.sourceStartMs,
        pose = pose,
        feedback = feedback,
        onPlaySource = onPlaySource,
        onContinue = onContinue,
        bottom = {
            if (feedback == null && parsed != null) {
                InkButton("Check", onClick = { onAnswer(PracticeAnswer.Number(parsed)) })
            }
            AnswerHintRow(
                if (feedback == null && parsed == null) "Type the number you get, then check it." else "Within a small margin counts as right.",
                onNotSure
            )
        }
    ) {
        Text(
            "Work it out, then type the answer.",
            style = MM.type.secondary,
            color = c.inkSecondary,
            modifier = Modifier.padding(top = MM.space.l)
        )
        Text(
            item.prompt,
            style = MM.type.title,
            color = c.ink,
            modifier = Modifier.padding(top = MM.space.s).semantics { heading() }
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Your answer") },
            suffix = unitSuffix,
            singleLine = true,
            enabled = feedback == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = MM.space.xl)
                .testTag("number_answer")
                .semantics { contentDescription = "Your answer${unitLabel?.let { " in $it" }.orEmpty()}" }
        )
        if (feedback != null) {
            Column(
                Modifier.fillMaxWidth().padding(top = MM.space.xl),
                verticalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                InsetPanel(Modifier.fillMaxWidth().testTag("number_result")) {
                    Text("The answer", style = MM.type.caption, color = c.accent)
                    Text(
                        listOfNotNull(numberText(item.numericAnswer), unitLabel).joinToString(" "),
                        style = MM.type.bodyStrong,
                        color = c.ink
                    )
                }
                item.steps.forEachIndexed { i, step ->
                    InsetPanel(Modifier.fillMaxWidth().testTag("number_step_$i")) {
                        Text("Step ${i + 1}", style = MM.type.caption, color = c.accent)
                        Text(step, style = MM.type.body, color = c.ink)
                    }
                }
            }
        }
    }
}
