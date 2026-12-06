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
import com.craftflowtechnologies.meetingmind.core.ui.mm.InsetPanel
import com.craftflowtechnologies.meetingmind.feature.learn.AnswerFeedback
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeAnswer
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeItem
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeWritten
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * A written answer, as in an exam: the learner types it, the lecture marks it against the rubric, and the headline,
 * the points met and what would earn more marks come back in the answer panel. Offline the marking is a key-word check,
 * and the panel says so.
 */
@Composable
internal fun WrittenItem(
    item: PracticeWritten,
    index: Int,
    feedback: AnswerFeedback?,
    marking: Boolean,
    onAnswer: (PracticeAnswer) -> Unit,
    onNotSure: () -> Unit,
    onContinue: () -> Unit,
    onPlaySource: (PracticeItem) -> Unit
) {
    val c = MM.colors
    var text by remember(index) { mutableStateOf("") }
    val pose = rememberChoicePose(index, feedback?.correct)
    val open = feedback == null && !marking
    ItemFrame(
        item = item,
        sourceLabel = item.sourceLabel,
        sourceStartMs = item.sourceStartMs,
        pose = pose,
        feedback = feedback,
        onPlaySource = onPlaySource,
        onContinue = onContinue,
        bottom = {
            if (feedback == null) {
                if (open && text.isNotBlank()) {
                    InkButton("Mark my answer", onClick = { onAnswer(PracticeAnswer.Written(text.trim())) })
                }
                AnswerHintRow(
                    when {
                        marking -> "Marking against your lecture..."
                        text.isBlank() -> "Write it in your own words, as you would in the exam."
                        else -> "Marks come from the lecture's own points."
                    },
                    onNotSure
                )
            }
        }
    ) {
        Text(
            "Write your answer. Worth ${item.marks} ${if (item.marks == 1) "mark" else "marks"}.",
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
            minLines = 4,
            enabled = open,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = MM.space.xl)
                .testTag("written_answer")
                .semantics { contentDescription = "Your written answer" }
        )
        if (feedback != null) {
            Column(
                Modifier.fillMaxWidth().padding(top = MM.space.xl),
                verticalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                InsetPanel(Modifier.fillMaxWidth().testTag("written_model")) {
                    Text("Model answer", style = MM.type.caption, color = c.accent)
                    Text(item.modelAnswer, style = MM.type.body, color = c.ink)
                }
                if (item.rubric.isNotEmpty()) {
                    InsetPanel(Modifier.fillMaxWidth().testTag("written_rubric")) {
                        Text("Full marks need", style = MM.type.caption, color = c.accent)
                        item.rubric.forEach { Text("- $it", style = MM.type.body, color = c.ink) }
                    }
                }
            }
        }
    }
}
