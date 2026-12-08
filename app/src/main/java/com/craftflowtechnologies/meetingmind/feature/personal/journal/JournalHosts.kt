package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import java.time.LocalDate
import java.time.YearMonth

/** Where the journal's screens go, given by the app's navigation. */
data class JournalNav(
    val onBack: () -> Unit,
    /** Speak a page, about [question] (today's prompt when null). */
    val onSpeak: (question: String?) -> Unit,
    /** Write a page by hand (the opening book). */
    val onWrite: (question: String?) -> Unit,
    val onOpenPage: (noteId: String) -> Unit,
    val onBook: () -> Unit,
    val onAsk: () -> Unit,
    val onHelpers: () -> Unit,
    val onOpenNote: (noteId: String) -> Unit,
    val onShelf: () -> Unit = {},
    val onMemory: () -> Unit = {}
)

/** The journal's home: the book on the desk, opened to its contents, calendar or photos. */
@Composable
fun JournalHomeHost(journal: JournalViewModel, nav: JournalNav) {
    val state by journal.state.collectAsStateWithLifecycle()
    val helpers by journal.helpers.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    var open by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(JournalTab.CONTENTS) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var day by rememberSaveable { mutableStateOf<String?>(null) }
    // Closing the book with the system back, before leaving the journal.
    androidx.activity.compose.BackHandler(enabled = open) { open = false }
    JournalHomeScreen(
        entries = state.entries.filter { it.book == null },
        shelf = state.shelf,
        today = today,
        open = open,
        tab = tab,
        month = YearMonth.parse(month),
        selectedDay = day?.let(LocalDate::parse),
        askOn = helpers?.ask != false,
        dark = MM.colors.isDark,
        animate = rememberSystemAnimationScale() > 0f,
        onBack = nav.onBack,
        onOpenBook = { open = it },
        onTab = { tab = it },
        onSpeak = { nav.onSpeak(JournalPrompts.forDay(today)) },
        onWrite = { nav.onWrite(JournalPrompts.forDay(today)) },
        onOpen = nav.onOpenPage,
        onShelf = nav.onShelf,
        onMemory = nav.onMemory,
        onAsk = nav.onAsk,
        onHelpers = nav.onHelpers,
        onMonth = { month = it.toString(); day = null },
        onSelectDay = { day = it?.toString() }
    )
}

/** Every page, searchable, and read one at a time like a book. */
@Composable
fun JournalBookHost(journal: JournalViewModel, nav: JournalNav) {
    val state by journal.state.collectAsStateWithLifecycle()
    JournalBookScreen(
        entries = state.entries,
        today = remember { LocalDate.now() },
        dark = MM.colors.isDark,
        animate = rememberSystemAnimationScale() > 0f,
        onBack = nav.onBack,
        onOpen = nav.onOpenPage,
        onWrite = { nav.onWrite(null) }
    )
}

/** Ask your journal, and this week's letter. */
@Composable
fun JournalAskHost(journal: JournalViewModel, nav: JournalNav) {
    val ask by journal.ask.collectAsStateWithLifecycle()
    val helpers by journal.helpers.collectAsStateWithLifecycle()
    val state by journal.state.collectAsStateWithLifecycle()
    val letterOn = helpers?.letter != false
    // The letter reads the week's pages, so wait until they have loaded.
    LaunchedEffect(letterOn, state.loaded) { if (letterOn && state.loaded) journal.loadLetter() }
    JournalAskScreen(
        ask = ask,
        letterOn = letterOn,
        askOn = helpers?.ask != false,
        dark = MM.colors.isDark,
        onBack = nav.onBack,
        onAsk = journal::askJournal,
        onOpen = nav.onOpenPage,
        onHelpers = nav.onHelpers
    )
}

/** The journal's helpers and privacy. */
@Composable
fun JournalHelpersHost(journal: JournalViewModel, nav: JournalNav) {
    val helpers by journal.helpers.collectAsStateWithLifecycle()
    JournalHelpersScreen(h = helpers ?: JournalHelpers(), dark = MM.colors.isDark, onBack = nav.onBack, onChange = journal::setHelpers)
}
