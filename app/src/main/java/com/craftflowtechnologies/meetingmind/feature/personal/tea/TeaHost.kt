package com.craftflowtechnologies.meetingmind.feature.personal.tea

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalEntry
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLock
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalMood
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalPageDraft
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalQuestions
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalUiState
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Tea, ready for a place to show: null [panel] while there is none. */
class TeaTable(val open: () -> Unit, val view: TeaView?, val panel: (@Composable () -> Unit)?)

/**
 * Sets the table: gathers what Zuri may know (journal pages only after a yes, and never while the
 * journal is locked) and runs the panel. [garden] is what grows outside, in plain words.
 */
@Composable
fun rememberTeaTable(garden: List<String>): TeaTable {
    val tea: TeaViewModel = viewModel()
    val view by tea.view.collectAsStateWithLifecycle()
    val settings by tea.settings.collectAsStateWithLifecycle()
    val locked by JournalLock.hidesJournal.collectAsStateWithLifecycle()
    val printed by tea.paper.collectAsStateWithLifecycle()
    // The journal needs Android 8; before it there are no pages to read or keep.
    val journal: JournalViewModel? = if (Build.VERSION.SDK_INT >= 26) viewModel() else null
    val pages: JournalUiState? = journal?.let { val state by it.state.collectAsStateWithLifecycle(); state }
    val material = remember(pages?.entries, locked, settings.reads, garden) {
        if (Build.VERSION.SDK_INT < 26 || locked || settings.reads != TeaReads.JOURNAL || pages == null) TeaMaterial(garden = if (locked) emptyList() else garden, locked = locked)
        else {
            val today = LocalDate.now()
            val open = JournalQuestions.open(pages.entries, today)
            val day = DateTimeFormatter.ofPattern("EEE d MMM")
            fun page(it: JournalEntry) = TeaPage(it.date.format(day), it.title, it.text, it.shownMood?.name?.lowercase())
            TeaMaterial(
                pages = open.take(8).map(::page),
                week = open.filter { it.date.isAfter(today.minusDays(7)) }.map(::page),
                garden = garden,
                heavyLately = open.firstOrNull()?.let { !it.date.isBefore(today.minusDays(1)) && it.shownMood == JournalMood.HEAVY } == true
            )
        }
    }
    LaunchedEffect(material) { tea.stock(material) }
    LaunchedEffect(view?.closed) { if (view?.closed == true) tea.shut() }
    DisposableEffect(Unit) { onDispose { tea.shut() } }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shown = view
    val panel: (@Composable () -> Unit)? = if (shown == null) null else {
        {
            BackHandler { tea.shut() }
            fun keeper(words: () -> String, done: String): (() -> Unit)? = journal?.let { vm ->
                {
                    val words = words()
                    val page = pages?.nextPage ?: 1
                    if (words.isNotBlank() && Build.VERSION.SDK_INT >= 26) scope.launch {
                        val kept = runCatching { vm.keep(JournalPageDraft(text = words), page) }.getOrNull()
                        Toast.makeText(context, if (kept != null) done else "That page wasn’t saved", Toast.LENGTH_SHORT).show()
                        if (kept != null) tea.shut()
                    }
                }
            }
            val week = TeaWeek(
                offered = !locked && tea.canPrint, heavy = tea.heavyWeek, state = printed, print = tea::print,
                keep = keeper({ printed.paper?.asPage().orEmpty() }, "Kept in your journal")
            )
            TeaPanel(
                shown, settings, locked,
                TeaActions(tea::pick, tea::send, tea::shut, keeper(tea::mine, "Kept in your journal, in your words"), tea::chooseReads, tea::setVoice, tea::keepOff, tea::allow),
                week = week
            )
        }
    }
    return TeaTable({ tea.open() }, view, panel)
}
