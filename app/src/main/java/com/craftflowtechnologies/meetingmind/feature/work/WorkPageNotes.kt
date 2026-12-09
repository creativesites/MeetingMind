package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.notes.PagedState
import com.craftflowtechnologies.meetingmind.core.work.WorkNoteSort
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** Start loading the next page when this many rows are left below the viewport (WORK_UX §2.2). */
internal const val LOAD_AHEAD = 8

internal class NotesActions(
    val onSearch: (String) -> Unit = {},
    val onToggleChip: (NoteChip) -> Unit = {},
    val onPickProject: () -> Unit = {},
    val onSort: (WorkNoteSort) -> Unit = {},
    val onOpen: (WorkNoteItem) -> Unit = {},
    val onSelect: (WorkNoteItem) -> Unit = {},
    val onPin: (WorkNoteItem) -> Unit = {},
    val onMove: (WorkNoteItem) -> Unit = {},
    val onShare: (WorkNoteItem) -> Unit = {},
    val onDelete: (WorkNoteItem) -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onClearFilters: () -> Unit = {},
    val onRecord: () -> Unit = {},
    val onWriteNote: () -> Unit = {},
    val onPasteNote: (() -> Unit)? = null
)

private const val SKELETON_ROWS = 6

/** The next sort in the cycle Recent, Meeting date, Title, and back to Recent. */
private fun nextSort(sort: WorkNoteSort): WorkNoteSort {
    val all = WorkNoteSort.entries
    return all[(sort.ordinal + 1) % all.size]
}

/**
 * The Notes tab (WORK_UX §2.2, design/work-alive/Notes.dc.html): a search field, a sort chip that cycles, the filter
 * chips with the project chip, pinned notes as paper cards, then the notes grouped by day. Loaded a page at a time;
 * the first load shows skeleton cards, never a spinner on a blank page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotesContent(
    query: NotesQuery,
    state: PagedState<WorkNoteItem>,
    now: Long,
    projects: List<ProjectCard>,
    selected: Set<String>,
    listState: LazyListState,
    actions: NotesActions,
    modifier: Modifier = Modifier
) {
    // The pinned shelf shows only when nothing narrows the list; otherwise pinned notes sit in the day list.
    val shelf = !query.isSearching && !query.isFiltered
    val pinned = remember(state.items, shelf) { if (shelf) state.items.filter { it.pinned } else emptyList() }
    val entries = remember(state.items, pinned, query.sort, query.isSearching, now / 60_000L) {
        val rest = if (pinned.isEmpty()) state.items else state.items.filterNot { it.pinned }
        if (query.isSearching) rest.map { NoteEntry.Row(it) } else groupNotes(rest, query.sort, now)
    }
    val total = (if (pinned.isEmpty()) 0 else 1) + entries.size
    // Load the next page when we are near the end of what is loaded.
    LaunchedEffect(listState, total) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last -> if (total > 0 && last >= total - LOAD_AHEAD) actions.onLoadMore() }
    }

    val projectNames = projects.associate { it.notebook.id to it.notebook.name }
    val projectColors = projects.associate { it.notebook.id to projectColor(it) }
    val selectedDot = query.notebookId?.let { projectColors[it] }
    val projectLabel = query.notebookId?.let { projectNames[it] } ?: "Project"
    val fallback = MM.colors.inkFaint
    val selecting = selected.isNotEmpty()

    Column(modifier.fillMaxSize()) {
        AliveNotesSearchField(
            query.search, actions.onSearch,
            Modifier.fillMaxWidth().padding(horizontal = MM.space.l).testTag("work_notes_search")
        )
        AliveChipRow(sidePadding = MM.space.l, modifier = Modifier.padding(top = MM.space.s)) {
            AliveChip(
                query.sort.label, onClick = { actions.onSort(nextSort(query.sort)) },
                icon = Icons.AutoMirrored.Rounded.Sort,
                modifier = Modifier.heightIn(min = 44.dp).semantics { stateDescription = "Sorted by ${query.sort.label}" }
            )
            NoteChip.entries.forEach { chip ->
                val on = chip in query.chips
                AliveChip(
                    chip.label, onClick = { actions.onToggleChip(chip) },
                    tone = if (on) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL,
                    modifier = Modifier.heightIn(min = 44.dp)
                )
            }
            val filtered = query.notebookId != null
            AliveChip(
                projectLabel, onClick = actions.onPickProject, dot = selectedDot,
                modifier = Modifier.heightIn(min = 44.dp).semantics { stateDescription = if (filtered) "Filtered" else "Not filtered" }
            )
        }

        PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = actions.onRefresh, modifier = Modifier.weight(1f)) {
            LazyColumn(
                Modifier.fillMaxSize().testTag("work_notes_list"), state = listState,
                contentPadding = PaddingValues(start = MM.space.l, end = MM.space.l, top = MM.space.s, bottom = MM.space.xxl)
            ) {
                when {
                    state.isLoadingFirst && state.items.isEmpty() -> items(SKELETON_ROWS, key = { "skeleton-$it" }) { AliveNotesSkeleton(Modifier.padding(bottom = 10.dp)) }
                    state.error != null && state.items.isEmpty() -> item(key = "error") { AliveNotesError(actions.onRetry) }
                    state.items.isEmpty() -> item(key = "empty") { AliveNotesEmpty(query, actions) }
                    else -> {
                        if (pinned.isNotEmpty()) {
                            item(key = "pinned") { AliveNotesShelf(pinned, now, projectNames, projectColors, fallback, selected, actions) }
                        }
                        itemsIndexed(entries, key = { _, entry -> entry.key }) { index, entry ->
                            when (entry) {
                                is NoteEntry.Header -> AliveLabel(
                                    entry.label,
                                    Modifier.fillMaxWidth().padding(top = MM.space.l, bottom = MM.space.s, start = MM.space.xs).semantics { heading() }
                                )
                                is NoteEntry.Row -> {
                                    val id = entry.item.notebookId
                                    AliveNotesNoteCard(
                                        item = entry.item,
                                        now = now,
                                        project = id?.let { projectNames[it] },
                                        color = id?.let { projectColors[it] } ?: fallback,
                                        index = index,
                                        selecting = selecting,
                                        isSelected = entry.item.id in selected,
                                        actions = actions,
                                        modifier = Modifier.padding(bottom = MM.space.s)
                                    )
                                }
                            }
                        }
                        pagedFooter(state, "That's everything", actions.onRetry)
                    }
                }
            }
        }
    }
}

@Composable
internal fun projectColor(p: ProjectCard): Color =
    p.notebook.colorHex?.let { hex -> runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull() } ?: MM.colors.accent

/** Pick a project (or none). Used to move notes and to filter the list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProjectPickerSheet(
    title: String, projects: List<ProjectCard>, selectedId: String?, noneLabel: String?,
    onPick: (String?) -> Unit, onDismiss: () -> Unit
) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MM.colors.surfaceRaised, shape = MM.radius.sheet) {
        Column(Modifier.padding(bottom = MM.space.l)) {
            Text(title, style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.s))
            if (projects.isEmpty()) Text("No projects yet. Create one from the Projects tab.", style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.s))
            if (noneLabel != null) PickerRow(noneLabel, MM.colors.inkFaint, selectedId == null) { onPick(null) }
            projects.forEach { p -> PickerRow(p.notebook.name, projectColor(p), p.notebook.id == selectedId) { onPick(p.notebook.id) } }
        }
    }
}

@Composable
private fun PickerRow(label: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = MM.space.l)
            .padding(vertical = MM.space.s).semantics { this.selected = selected },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(MM.space.m).background(color, MM.radius.pill))
        Text(label, style = if (selected) MM.type.bodyStrong else MM.type.body, color = MM.colors.ink, modifier = Modifier.weight(1f).padding(start = MM.space.m, top = MM.space.s, bottom = MM.space.s))
        if (selected) Icon(Icons.Rounded.Check, null, tint = MM.colors.accent)
    }
}

/** The contextual bar shown while notes are selected (long-press to start). */
@Composable
internal fun SelectionBar(count: Int, onMove: () -> Unit, onDelete: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Cancel selection", tint = MM.colors.ink) }
        Text("$count selected", style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.weight(1f))
        AliveRowAction("Move", onMove)
        AliveRowAction("Delete", onDelete)
    }
}
