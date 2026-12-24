package com.craftflowtechnologies.meetingmind.feature.personal.tea

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

/** Tea as a place sees it. [panel] is null while there is none. */
class TeaTable(
    val open: () -> Unit,
    val view: TeaView?,
    val panel: (@Composable () -> Unit)?,
    /** What the button beside Zuri says, if anything. */
    val badge: String? = null,
    /** What Zuri says as the person arrives. */
    val aside: Said? = null,
    val rain: Boolean = false,
    val paperWaiting: Boolean = false,
    /** Opens tea on the week's paper. */
    val openPaper: () -> Unit = {}
)

/** What a place brings to the table. */
class TeaHere(
    /** What grows or waits here, in plain words, for the model. */
    val facts: List<String> = emptyList(),
    /** The place's own arrival remark; null waits for the pages to say. */
    val aside: Said? = null,
    /** The garden and the journal make their own from the pages. */
    val garden: Boolean = false,
    val journal: Boolean = false,
    /** Arriving here gives nothing away past the lock. */
    val holdsPages: Boolean = false
)

/** What Zuri may know: journal pages only after a yes, and never while the journal is locked. */
internal fun teaMaterial(entries: List<JournalEntry>?, locked: Boolean, reads: TeaReads, facts: List<String>): TeaMaterial {
    if (Build.VERSION.SDK_INT < 26 || locked || reads != TeaReads.JOURNAL || entries == null) return TeaMaterial(garden = if (locked) emptyList() else facts, locked = locked)
    val today = LocalDate.now()
    val open = JournalQuestions.open(entries, today)
    val day = DateTimeFormatter.ofPattern("EEE d MMM")
    fun page(it: JournalEntry) = TeaPage(it.date.format(day), it.title, it.text, it.shownMood?.name?.lowercase())
    return TeaMaterial(
        pages = open.take(8).map(::page),
        week = open.filter { it.date.isAfter(today.minusDays(7)) }.map(::page),
        garden = facts,
        heavyLately = open.firstOrNull()?.let { !it.date.isBefore(today.minusDays(1)) && it.shownMood == JournalMood.HEAVY } == true
    )
}

/**
 * Sets the table in a place: gathers what Zuri may know and runs the panel. Every place in the garden
 * has one, so tea is never more than a tap away.
 */
@Composable
fun rememberTeaTable(here: TeaHere): TeaTable {
    val tea: TeaViewModel = viewModel()
    val view by tea.view.collectAsStateWithLifecycle()
    val settings by tea.settings.collectAsStateWithLifecycle()
    val locked by JournalLock.hidesJournal.collectAsStateWithLifecycle()
    val printed by tea.paper.collectAsStateWithLifecycle()
    // The journal needs Android 8; before it there are no pages to read or keep.
    val journal: JournalViewModel? = if (Build.VERSION.SDK_INT >= 26) viewModel() else null
    val pages: JournalUiState? = journal?.let { val state by it.state.collectAsStateWithLifecycle(); state }
    val material = remember(pages?.entries, locked, settings.reads, here.facts) { teaMaterial(pages?.entries, locked, settings.reads, here.facts) }
    LaunchedEffect(material) { tea.stock(material) }
    LaunchedEffect(view?.closed) { if (view?.closed == true) tea.shut() }
    DisposableEffect(Unit) { onDispose { tea.shut() } }

    // The weather and the greeting are worked out here on the phone, whether or not Zuri may read.
    val newest = remember(pages?.entries, locked) {
        if (Build.VERSION.SDK_INT < 26 || locked) null else pages?.entries?.let { all ->
            JournalQuestions.open(all, LocalDate.now()).firstOrNull()?.let { DayPage(it.date, it.shownMood?.name?.lowercase(), it.text) }
        }
    }
    val heavy = Build.VERSION.SDK_INT >= 26 && ZuriSays.heavyDay(newest, LocalDate.now())
    val fresh = if (locked) null else settings.pack.firstOrNull { !tea.told(it.id) }
    val own = when {
        here.garden -> ZuriSays.garden(settings.reads, fresh != null)
        here.journal -> pages?.takeIf { it.loaded }?.let { ZuriSays.journal(it.entries.size) }
        else -> here.aside
    }
    val aside = ZuriSays.arrival(own, heavy, locked, here.holdsPages)

    var onWeek by remember { mutableStateOf(false) }
    fun openTea() { onWeek = false; tea.open() }
    fun openPaper() { onWeek = true; tea.open() }
    // "Talk it over" after a page brings the person here.
    LaunchedEffect(PageRemarks.teaNext) {
        if (PageRemarks.teaNext) { PageRemarks.teaNext = false; PageRemarks.latest = null; openTea() }
    }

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
                keep = keeper({ printed.paper?.asPage().orEmpty() }, "Kept in your journal"),
                weekly = settings.weekly, setWeekly = tea::setWeekly, seen = tea::paperSeen
            )
            TeaPanel(
                shown, settings, locked,
                TeaActions(tea::pick, tea::send, tea::shut, keeper(tea::mine, "Kept in your journal, in your words"), tea::chooseReads, tea::setVoice, tea::keepOff, tea::allow, tea::setRain),
                week = week, startOnWeek = onWeek
            )
        }
    }
    return TeaTable(
        ::openTea, view, panel,
        badge = ZuriSays.badge(locked, heavy, settings.reads, fresh?.title, settings.paperWaiting),
        aside = aside, rain = heavy && settings.rain, paperWaiting = settings.paperWaiting, openPaper = ::openPaper
    )
}
