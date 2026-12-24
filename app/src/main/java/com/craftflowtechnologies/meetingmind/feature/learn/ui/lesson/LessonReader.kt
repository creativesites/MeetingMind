package com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.feature.learn.LessonSection
import com.craftflowtechnologies.meetingmind.feature.learn.TranscriptLine
import com.craftflowtechnologies.meetingmind.feature.learn.formatLectureTime
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.LessonReading
import com.craftflowtechnologies.meetingmind.feature.learn.world.readingMinutes
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/*
 * Reading a long lecture: one chapter at a time, a contents list, the transcript with search, and the person's
 * own highlights and notes. The list of chapters is the lesson's sections.
 */

enum class ReaderView(val label: String) { CHAPTER("Chapter"), TRANSCRIPT("Transcript"), MINE("My notes") }

/** A section body as paragraphs: its own blank-line breaks, else about three sentences each. */
internal fun paragraphs(body: String): List<String> {
    val given = body.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
    return given.flatMap { block ->
        if (block.length <= 600 || block.contains('\n')) listOf(block)
        else block.split(Regex("(?<=[.!?])\\s+(?=[A-Z0-9])")).chunked(3).map { it.joinToString(" ") }
    }
}

/** "Chapter 3 of 8 · starts 24:10 · about 4 min read". */
internal fun chapterLine(index: Int, sections: List<LessonSection>): String {
    val s = sections[index]
    return listOfNotNull(
        "Chapter ${index + 1} of ${sections.size}",
        s.startMs?.takeIf { it > 0 }?.let { "starts ${formatLectureTime(it)}" },
        "about ${readingMinutes(s.body)} min read"
    ).joinToString(" · ")
}

/** The honest line for a lesson that stopped part way through the recording. */
internal fun coveredLine(coveredUntilMs: Long?): String? = coveredUntilMs?.let {
    "This lesson covers the lecture up to ${formatLectureTime(it)}. The rest is still in the transcript."
}

@Composable
internal fun ReaderViewPicker(selected: ReaderView, onSelect: (ReaderView) -> Unit) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.m),
        horizontalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        ReaderView.entries.forEach { view ->
            val on = view == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = MMSize.minTouch)
                    .clip(MM.radius.pill)
                    .background(if (on) c.accent else c.surfaceSunk, MM.radius.pill)
                    .clickable(role = Role.Tab) { onSelect(view) }
                    .semantics { stateDescription = if (on) "Selected" else "Not selected" },
                contentAlignment = Alignment.Center
            ) {
                Text(view.label, style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold), color = if (on) c.onAccent else c.ink)
            }
        }
    }
}

/** Where you are in the lecture: one segment per chapter, as wide as the time it took. Tap one to open it. */
@Composable
internal fun ChapterBar(
    sections: List<LessonSection>,
    current: Int,
    read: Set<Int>,
    onOpen: (Int) -> Unit,
    onContents: () -> Unit
) {
    val c = MM.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${read.count { it < sections.size }} of ${sections.size} chapters read",
                style = MM.type.caption,
                color = c.inkSecondary,
                modifier = Modifier.weight(1f)
            )
            TextAction("Contents", onClick = onContents, modifier = Modifier.testTag("lesson_contents"))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            sections.forEachIndexed { i, s ->
                val length = ((s.endMs ?: 0L) - (s.startMs ?: 0L)).coerceAtLeast(0L)
                Box(
                    Modifier
                        .weight(maxOf(length, 60_000L).toFloat())
                        .heightIn(min = MMSize.minTouch)
                        .clickable(role = Role.Button) { onOpen(i) }
                        .semantics { contentDescription = "Chapter ${i + 1}, ${s.title}" + if (i in read) ", read" else "" },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(if (i == current) 10.dp else 6.dp).clip(MM.radius.pill)
                            .background(if (i == current) c.gold else if (i in read) c.accent else c.track)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContentsSheet(
    sections: List<LessonSection>,
    current: Int,
    read: Set<Int>,
    onOpen: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MM.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text("Contents", style = MM.type.heading, color = c.ink, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.s))
        LazyColumn(Modifier.fillMaxWidth().testTag("lesson_contents_list"), contentPadding = PaddingValues(bottom = MM.space.xl)) {
            itemsIndexed(sections) { i, s ->
                Column(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(i) }
                        .padding(horizontal = MM.space.l, vertical = MM.space.m)
                ) {
                    Text("${i + 1}. ${s.title}", style = MM.type.bodyStrong, color = if (i == current) c.accent else c.ink)
                    Text(
                        listOfNotNull(
                            s.startMs?.takeIf { it > 0 }?.let { formatLectureTime(it) },
                            "${readingMinutes(s.body)} min read",
                            if (i == current) "Reading now" else if (i in read) "Read" else null
                        ).joinToString(" · "),
                        style = MM.type.caption,
                        color = c.inkSecondary
                    )
                }
            }
        }
    }
}

/** The person's note on a paragraph. Saving an empty note removes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoteSheet(passage: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val c = MM.colors
    var text by rememberSaveable(passage) { mutableStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(bottom = MM.space.xl).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(MM.space.m)
        ) {
            Text("Your note", style = MM.type.heading, color = c.ink)
            Text(passage, style = MM.type.secondary, color = c.inkSecondary, maxLines = 4)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().testTag("lesson_note_field"),
                minLines = 3
            )
            SecondaryButton("Save note", onClick = { onSave(text.trim()) })
        }
    }
}

/** Everything the person marked, in lecture order, each opening its chapter. */
@Composable
internal fun MyMarks(sections: List<LessonSection>, reading: LessonReading, onOpen: (Int) -> Unit) {
    val c = MM.colors
    val marked = (reading.marks + reading.notes.keys).mapNotNull { key ->
        reading.passages[key]?.let { Triple(key.substringBefore(':').toInt(), key, it) }
    }.sortedBy { it.first }
    Column(Modifier.fillMaxWidth().padding(MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.m)) {
        if (marked.isEmpty()) {
            Text("Nothing marked yet. Tap a paragraph to highlight it or add a note.", style = MM.type.body, color = c.inkSecondary)
        }
        marked.forEach { (chapter, key, text) ->
            MMCard(contentPadding = MM.space.l, modifier = Modifier.clickable(role = Role.Button) { onOpen(chapter) }) {
                val title = sections.getOrNull(chapter)?.title
                Text(listOfNotNull("Chapter ${chapter + 1}", title).joinToString(" · "), style = MM.type.caption, color = c.accent)
                Text(text, style = MM.type.body, color = c.ink, maxLines = 4)
                reading.notes[key]?.let { Text("Your note: $it", style = MM.type.secondary, color = c.goldInk) }
            }
        }
    }
}

/** The whole transcript, searchable. Lazy: a two hour lecture is well over a thousand lines. */
@Composable
internal fun TranscriptReader(
    lines: List<TranscriptLine>,
    onPlayFrom: (Long) -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit
) {
    val c = MM.colors
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(lines, query) {
        if (query.isBlank()) lines else lines.filter { it.text.contains(query.trim(), ignoreCase = true) }
    }
    LazyColumn(modifier.testTag("lesson_transcript"), contentPadding = PaddingValues(bottom = 140.dp)) {
        item { header() }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Search the transcript") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.m).testTag("lesson_transcript_search")
            )
            Text(
                when {
                    lines.isEmpty() -> "No transcript for this lecture."
                    query.isBlank() -> "Tap a line to hear it."
                    else -> "${shown.size} line${if (shown.size == 1) "" else "s"} found"
                },
                style = MM.type.caption,
                color = c.inkSecondary,
                modifier = Modifier.padding(horizontal = MM.space.l)
            )
        }
        itemsIndexed(shown) { _, line ->
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onPlayFrom(line.startMs) }
                    .padding(horizontal = MM.space.l, vertical = MM.space.s),
                horizontalArrangement = Arrangement.spacedBy(MM.space.m)
            ) {
                Text(formatLectureTime(line.startMs), style = MM.type.caption, color = c.accent)
                Text(line.text, style = MM.type.body, color = c.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}
