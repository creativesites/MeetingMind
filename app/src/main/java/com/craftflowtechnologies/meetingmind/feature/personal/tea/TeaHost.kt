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
    // The journal needs Android 8; before it there are no pages to read or keep.
    val journal: JournalViewModel? = if (Build.VERSION.SDK_INT >= 26) viewModel() else null
    val pages: JournalUiState? = journal?.let { val state by it.state.collectAsStateWithLifecycle(); state }
    val material = remember(pages?.entries, locked, settings.reads, garden) {
        if (Build.VERSION.SDK_INT < 26 || locked || settings.reads != TeaReads.JOURNAL || pages == null) TeaMaterial(garden = if (locked) emptyList() else garden, locked = locked)
        else {
            val today = LocalDate.now()
            val open = JournalQuestions.open(pages.entries, today)
            val day = DateTimeFormatter.ofPattern("EEE d MMM")
            TeaMaterial(
                pages = open.take(8).map { TeaPage(it.date.format(day), it.title, it.text, it.shownMood?.name?.lowercase()) },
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
            val keep: (() -> Unit)? = journal?.let { vm ->
                {
                    val words = tea.mine()
                    val page = pages?.nextPage ?: 1
                    if (words.isNotBlank() && Build.VERSION.SDK_INT >= 26) scope.launch {
                        val kept = runCatching { vm.keep(JournalPageDraft(text = words), page) }.getOrNull()
                        Toast.makeText(context, if (kept != null) "Kept in your journal, in your words" else "That page wasn’t saved", Toast.LENGTH_SHORT).show()
                        if (kept != null) tea.shut()
                    }
                }
            }
            TeaPanel(shown, settings, locked, TeaActions(tea::pick, tea::send, tea::shut, keep, tea::chooseReads, tea::setVoice, tea::keepOff, tea::allow))
        }
    }
    return TeaTable({ tea.open() }, view, panel)
}
