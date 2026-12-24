package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.craftflowtechnologies.meetingmind.core.faith.Looked
import com.craftflowtechnologies.meetingmind.core.faith.ToLive
import com.craftflowtechnologies.meetingmind.core.faith.VerseSeen
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.OakScene
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.faith.LookBack
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerGarden
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private val VIEWS = listOf("This month", "Verses in my notes", "To live out")

/** What has been done, the verses that keep turning up, and the steps still to take. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookBackScreen(
    month: List<Looked>,
    verses: List<VerseSeen>,
    toLive: List<ToLive>,
    onNote: (String) -> Unit,
    onVerse: (ScriptureReference) -> Unit,
    onGarden: () -> Unit,
    onDone: (ToLive) -> Unit,
    onBack: () -> Unit
) {
    var view by rememberSaveable { mutableIntStateOf(0) }
    var ticked by remember { mutableStateOf(setOf<String>()) }
    val scene = remember(month.size) { OakScene(month.size, "Look back") }
    SceneAndSheet(scene, "Look back", onBack, sheetKey = view) {
        val c = MM.colors
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            VIEWS.forEachIndexed { i, name -> FilterChip(view == i, { view = i }, label = { Text(name) }, modifier = Modifier.testTag("look_$i")) }
        }
        @Composable fun entry(title: String, line: String, open: () -> Unit) =
            Column(Modifier.fillMaxWidth().clip(MM.radius.sheet).background(c.surfaceRaised).clickable(role = Role.Button, onClick = open)
                .heightIn(min = MM.space.xxl * 1.5f).padding(MM.space.m)) {
                Text(title, style = MM.type.bodyStrong, color = c.ink)
                Text(line, style = MM.type.caption, color = c.inkSecondary)
            }
        @Composable fun empty(text: String) = Text(text, style = MM.type.body, color = c.inkSecondary)
        when (view) {
            0 -> {
                if (month.isEmpty()) empty("What you write and pray this month will gather here.")
                month.forEach { l ->
                    entry(l.title, "${l.kind} · ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(l.at))}") { l.noteId?.let(onNote) ?: onGarden() }
                }
            }
            1 -> {
                if (verses.isEmpty()) empty("Verses you write into your notes will gather here.")
                verses.forEach { v -> entry(v.reference.display(), if (v.noteIds.size == 1) "In 1 note" else "In ${v.noteIds.size} notes") { onVerse(v.reference) } }
            }
            else -> {
                if (toLive.isEmpty()) empty("Steps you write under “My response” or “Today I will” wait here until you tick them.")
                toLive.forEach { t ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(t.block.id in ticked, { if (t.block.id !in ticked) { ticked = ticked + t.block.id; onDone(t) } }, modifier = Modifier.testTag("live_${t.block.id}"))
                        Column(Modifier.weight(1f).clickable(role = Role.Button) { onNote(t.note.id) }.padding(vertical = MM.space.s)) {
                            Text(t.block.content.text, style = MM.type.body, color = c.ink)
                            Text("From ${t.note.title.ifBlank { t.note.workflow.displayName }}", style = MM.type.caption, color = c.inkMuted)
                        }
                    }
                }
            }
        }
    }
}

/** Gathers what [LookBackScreen] shows from the person's notes and prayer garden. */
@Composable
fun LookBackRoute(onNote: (String) -> Unit, onVerse: (ScriptureReference) -> Unit, onGarden: () -> Unit, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val vm: FaithViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val notes by vm.faithNotes.collectAsStateWithLifecycle()
    val refs by vm.allScripture.collectAsStateWithLifecycle()
    val repo = remember { NoteRepository(context, MeetMindDatabase.getInstance(context)) }
    val prayed = remember { PrayerGarden.inFilesDir(context.filesDir).all() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var toLive by remember { mutableStateOf(emptyList<ToLive>()) }
    androidx.compose.runtime.LaunchedEffect(notes) {
        toLive = notes.sortedByDescending { it.createdAt }.take(80).flatMap { n -> LookBack.toLive(n, repo.getDocument(n.id)?.blocks.orEmpty()) }
    }
    LookBackScreen(
        month = remember(notes, prayed) { LookBack.thisMonth(notes, prayed, java.time.LocalDate.now()) },
        verses = remember(notes, refs) { LookBack.verses(refs, notes.map { it.id }.toSet()) },
        toLive = toLive, onNote = onNote, onVerse = onVerse, onGarden = onGarden, onBack = onBack,
        onDone = { t ->
            scope.launch {
                repo.getDocument(t.note.id)?.let { doc -> repo.saveBlocks(t.note.id, doc.blocks.map { if (it.id == t.block.id) it.copy(checked = true) else it }) }
            }
        }
    )
}
