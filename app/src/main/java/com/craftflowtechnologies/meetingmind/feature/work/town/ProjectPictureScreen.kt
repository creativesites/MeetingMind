package com.craftflowtechnologies.meetingmind.feature.work.town

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.craftflowtechnologies.meetingmind.core.work.picture.FactGroup
import com.craftflowtechnologies.meetingmind.core.work.picture.PagePart
import com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow
import com.craftflowtechnologies.meetingmind.core.work.picture.SourceRef
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the page can lead to. */
data class PictureActions(
    val back: () -> Unit = {},
    val openNote: (String) -> Unit = {},
    val add: () -> Unit = {},
    val everything: () -> Unit = {},
    val tick: (PictureRow) -> Unit = {},
    val pick: (FactGroup, String) -> Unit = { _, _ -> }
)

@Composable
fun ProjectPictureScreen(viewModel: ProjectPictureViewModel, actions: PictureActions) {
    val state by viewModel.state.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    ProjectPictureContent(state, actions.copy(tick = { viewModel.tick(it) }, pick = { f, v -> viewModel.pick(f, v) }))
}

/** The page without its data source, so it can be shot in tests. */
@Composable
fun ProjectPictureContent(state: PictureUiState, actions: PictureActions) {
    val project = state.project
    Scaffold(
        containerColor = MM.colors.background,
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(MM.colors.surface).navigationBarsPadding().padding(horizontal = MM.space.l, vertical = MM.space.s)) {
                Button(
                    onClick = actions.add,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MM.colors.ink, contentColor = MM.colors.onInk)
                ) { Text("Add to this project", style = MM.type.bodyStrong) }
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).testTag("project-picture"),
            contentPadding = PaddingValues(bottom = MM.space.xxl),
            verticalArrangement = Arrangement.spacedBy(MM.space.m)
        ) {
            item("top") {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = actions.back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MM.colors.ink) }
                    Text(project?.project?.name.orEmpty(), style = MM.type.title, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TextButton(onClick = actions.everything) { Text("All", color = MM.colors.accent) }
                }
                if (project != null && project.notes.isNotEmpty()) {
                    val n = project.notes.size
                    Text(
                        "Made from $n ${if (n == 1) "note" else "notes"}. Your words stay as you wrote them.",
                        style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(horizontal = MM.space.l)
                    )
                }
            }
            if (state.reading) item("reading") {
                Column(Modifier.padding(horizontal = MM.space.l)) {
                    Text("Zuri is reading your newest notes…", style = MM.type.secondary, color = MM.colors.inkSecondary)
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = MM.space.xs), color = MM.colors.accent)
                }
            }
            state.notice?.let { notice ->
                item("notice") {
                    Text(
                        notice, style = MM.type.secondary, color = MM.colors.ink,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MM.space.l).clip(RoundedCornerShape(14.dp)).background(MM.colors.surfaceSunk).padding(MM.space.m)
                    )
                }
            }
            val news = state.news
            val parts = project?.picture?.parts.orEmpty().filter { it !is PagePart.SinceLast }
            if (news != null) item("news") {
                Part("Since your last note", "From “${news.noteTitle}”", highlight = true) {
                    news.lines.forEach { Line(it) }
                    Source("Read the note") { actions.openNote(news.noteId) }
                }
            }
            if (!state.loading && !state.reading && parts.isEmpty()) item("empty") {
                Text(
                    "Nothing on this page yet. Add a chat, an email thread or your own notes, and the page is built from them.",
                    style = MM.type.body, color = MM.colors.inkSecondary, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.xl)
                )
            }
            items(parts, key = { it.key }) { part -> PartCard(part, actions) }
        }
    }
}

@Composable
private fun PartCard(part: PagePart, actions: PictureActions) {
    fun open(ref: SourceRef): () -> Unit = { actions.openNote(ref.noteId) }
    Part(part.title, highlight = part is PagePart.Disagree) {
        when (part) {
            is PagePart.SinceLast -> Unit
            is PagePart.Stands -> { Line(part.text.text); Source(part.text.ref.noteTitle, open(part.text.ref)) }
            is PagePart.Disagree -> part.facts.forEach { fact ->
                Text("${fact.label}: which is right?", style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.padding(top = MM.space.s))
                fact.values.forEach { v ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable(onClick = open(v.ref)).padding(vertical = MM.space.xs)) {
                            Text(v.value, style = MM.type.body, color = MM.colors.ink)
                            Text(v.ref.noteTitle, style = MM.type.caption, color = MM.colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(onClick = { actions.pick(fact, v.value) }) { Text("This one", color = MM.colors.ink) }
                    }
                }
            }
            is PagePart.Facts -> part.facts.forEach { fact ->
                Row(Modifier.fillMaxWidth().clickable(onClick = open(fact.current.ref)).padding(vertical = MM.space.xs)) {
                    Text(fact.label, style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.weight(1f))
                    Text(fact.current.value, style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.weight(1f))
                }
            }
            is PagePart.Steps -> part.lists.forEach { list ->
                if (list.title.isNotBlank()) Text(list.title, style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.padding(top = MM.space.xs))
                list.steps.forEachIndexed { i, step -> Line("${i + 1}.  $step") }
                Source(list.ref.noteTitle, open(list.ref))
            }
            is PagePart.ToDo -> part.rows.forEach { Tick(it, actions.tick) }
            is PagePart.Waiting -> part.rows.forEach { Tick(it, actions.tick) }
            is PagePart.Questions -> part.rows.forEach { Line(it.text, detail = it.owner?.let { who -> "Ask $who" }) }
            is PagePart.Answered -> part.answers.forEach { a -> Line(a.question, detail = a.answer, onClick = open(a.ref)) }
            is PagePart.Decided -> part.rows.forEach { Line(it.text, detail = if (it.done) "Replaced since" else null) }
            is PagePart.Risks -> part.rows.forEach { Line(it.text) }
            is PagePart.Needs -> part.rows.forEach { Line(it.text) }
            is PagePart.Tables -> part.tables.forEach { Line(it.title, detail = it.header.joinToString(" · "), onClick = open(it.ref)) }
            is PagePart.Code -> part.pieces.forEach { Line(it.title, detail = it.language, onClick = open(it.ref)) }
            is PagePart.Tracked -> part.tracker.shown.forEach { r -> Line(r.cells.filter { it.isNotBlank() }.joinToString(" · ")) }
            is PagePart.Tools -> part.tools.forEach { Line(it.text, onClick = open(it.ref)) }
            is PagePart.Ideas -> part.ideas.forEach { Line(it.text, detail = it.ref.noteTitle, onClick = open(it.ref)) }
            is PagePart.Missing -> part.gaps.forEach { Line(it) }
        }
    }
}

@Composable
private fun Part(title: String, under: String? = null, highlight: Boolean = false, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = MM.space.l).clip(shape).background(MM.colors.surface)
            .border(if (highlight) 2.dp else 1.dp, if (highlight) MM.colors.warning else MM.colors.lineSoft, shape)
            .padding(MM.space.l)
    ) {
        Text(title, style = MM.type.bodyStrong, color = MM.colors.ink)
        under?.let { Text(it, style = MM.type.caption, color = MM.colors.inkMuted) }
        content()
    }
}

@Composable
private fun Line(text: String, detail: String? = null, onClick: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = MM.space.xs)) {
        Text(text, style = MM.type.body, color = MM.colors.ink)
        detail?.let { Text(it, style = MM.type.caption, color = MM.colors.inkSecondary) }
    }
}

@Composable
private fun Source(title: String, onClick: () -> Unit) {
    Text(
        "$title  ›", style = MM.type.caption, color = MM.colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = MM.space.s)
    )
}

@Composable
private fun Tick(row: PictureRow, tick: (PictureRow) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { tick(row) }.padding(vertical = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (row.done) Icons.Filled.CheckCircle else Icons.Outlined.Circle, if (row.done) "Done" else "Mark done",
            tint = if (row.done) MM.colors.success else MM.colors.inkMuted, modifier = Modifier.size(22.dp)
        )
        Column(Modifier.padding(start = MM.space.m)) {
            Text(row.text, style = MM.type.body, color = MM.colors.ink)
            val under = listOfNotNull(row.owner, row.dueAt?.let(::dueWords))
            if (under.isNotEmpty()) Text(under.joinToString(" · "), style = MM.type.caption, color = MM.colors.inkSecondary)
        }
    }
}

private fun dueWords(at: Long): String {
    val day = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
    val words = day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
    return if (day.isBefore(LocalDate.now())) "Late · $words" else words
}
