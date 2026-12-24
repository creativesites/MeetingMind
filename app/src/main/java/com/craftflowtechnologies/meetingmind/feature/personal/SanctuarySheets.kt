package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.personal.LifeChapter
import com.craftflowtechnologies.meetingmind.core.ui.mm.EmptyState
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.feature.work.previewOf
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.flow.Flow

private val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")

/**
 * Interactive Life Chapter detail sheet: browse notes in this chapter, assign unfiled journals/ideas
 * into it, or archive the chapter when the season closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LifeChapterDetailSheet(
    chapter: LifeChapter,
    notesFlow: Flow<List<Note>>,
    candidateNotes: List<Note>,
    onOpenNote: (String) -> Unit,
    onAssignNote: (noteId: String, chapterId: String?, chapterTitle: String?) -> Unit,
    onArchiveChapter: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MM.colors
    val notes by notesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var showAddPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceRaised) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MM.space.l)
                .padding(bottom = MM.space.xl)
                .testTag("life_chapter_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(MM.space.m)
        ) {
            Text("LIFE CHAPTER", style = MM.type.overline, color = c.speaker3)
            Text(chapter.title, style = MM.type.title, color = c.ink)
            if (chapter.subtitle.isNotBlank()) {
                Text(chapter.subtitle, style = MM.type.secondary, color = c.inkSecondary)
            }

            SectionHeader(
                title = "Notes in this Chapter",
                count = notes.size,
                actionLabel = if (showAddPicker) "Done" else "Add note",
                onAction = { showAddPicker = !showAddPicker }
            )

            if (showAddPicker) {
                val available = candidateNotes.filter { it.notebookId != chapter.id }.take(8)
                if (available.isEmpty()) {
                    Text("All your recent journals and sparks are already in this chapter.", style = MM.type.caption, color = c.inkMuted)
                } else {
                    available.forEach { n ->
                        MMCard(onClick = { onAssignNote(n.id, chapter.id, chapter.title) }, contentPadding = MM.space.m) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(n.title.ifBlank { "Untitled note" }, style = MM.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(n.workflow.displayName, style = MM.type.caption, color = c.inkMuted)
                                }
                                Icon(Icons.Rounded.Add, contentDescription = "Add to chapter", tint = c.accent)
                            }
                        }
                    }
                }
            }

            if (notes.isEmpty()) {
                EmptyState(
                    title = "No notes in this chapter yet",
                    body = "Tap Add note above to gather journal entries, reflections, or sparks from this season."
                )
            } else {
                notes.forEach { note ->
                    MMCard(onClick = { onOpenNote(note.id) }, contentPadding = MM.space.m) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(note.title.ifBlank { "Journal entry" }, style = MM.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (note.plainText.isNotBlank()) {
                                    Text(previewOf(note.plainText), style = MM.type.caption, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            TextAction("Remove", onClick = { onAssignNote(note.id, null, null) })
                        }
                    }
                }
            }

            Spacer(Modifier.height(MM.space.s))
            TextAction(
                text = "Archive this Life Chapter",
                onClick = onArchiveChapter,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
