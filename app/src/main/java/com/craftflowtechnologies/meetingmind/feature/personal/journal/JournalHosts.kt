package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.feature.world.ui.JournalWorld
import android.widget.Toast
import kotlinx.coroutines.flow.map
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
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
    /** Straight to a blank page, without the book opening first. */
    val onWritePage: () -> Unit,
    val onOpenPage: (noteId: String) -> Unit,
    val onBook: () -> Unit,
    val onAsk: () -> Unit,
    val onHelpers: () -> Unit,
    val onOpenNote: (noteId: String) -> Unit,
    val onShelf: () -> Unit,
    val onMemory: () -> Unit,
    val onSeal: (noteId: String) -> Unit,
    /** A volume on the shelf: a year, or a book for one thing. */
    val onVolume: (year: Int?, book: String?) -> Unit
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
    var leaf by rememberSaveable { mutableStateOf(0) }
    // A new page from here goes into the main journal, with no question put to it.
    val speak = { JournalShelfStore.writingInto = null; nav.onSpeak(null) }
    val write = { JournalShelfStore.writingInto = null; nav.onWritePage() }
    JournalWorld(
        entries = state.entries,
        shelf = state.shelf,
        loaded = state.loaded,
        today = today,
        onSpeak = speak,
        onWrite = write,
        onOpenPage = nav.onOpenPage,
        onShelf = nav.onShelf,
        onSearch = nav.onBook,
        onBack = nav.onBack
    ) {
        // Back turns to the contents, then closes the book, before leaving the journal.
        androidx.activity.compose.BackHandler(enabled = open) { if (tab == JournalTab.CONTENTS && leaf > 0) leaf = 0 else open = false }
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
            onOpenBook = { open = it; if (!it) leaf = 0 },
            onTab = { tab = it; leaf = 0 },
            onSpeak = speak,
            onWrite = write,
            onOpen = nav.onOpenPage,
            onShelf = nav.onShelf,
            onMemory = nav.onMemory,
            onAsk = nav.onAsk,
            onHelpers = nav.onHelpers,
            onMonth = { month = it.toString(); day = null },
            onSelectDay = { day = it?.toString() },
            leaf = leaf,
            onLeaf = { leaf = it }
        )
    }
}

/** Every page, searchable, and read one at a time like a book. */
@Composable
fun JournalBookHost(journal: JournalViewModel, nav: JournalNav) {
    val state by journal.state.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    JournalBookScreen(
        entries = state.entries.filterNot { it.isSealed(today) },
        today = today,
        dark = MM.colors.isDark,
        animate = rememberSystemAnimationScale() > 0f,
        onBack = nav.onBack,
        onOpen = nav.onOpenPage,
        onWrite = { JournalShelfStore.writingInto = null; nav.onWrite(null) },
        onPrint = rememberPrintVolume(state.entries.filter { it.book == null }, JournalYearPdf.title(null, null), state.shelf.owner, today)
    )
}

/**
 * Saves a volume as a PDF: the system's save dialog picks where, then the pages are written there.
 * Returns null when there is nothing to print.
 */
@Composable
internal fun rememberPrintVolume(entries: List<JournalEntry>, title: String, owner: String, today: LocalDate): (() -> Unit)? {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest = androidx.compose.runtime.rememberUpdatedState(entries)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        Toast.makeText(context, "Printing your pages…", Toast.LENGTH_SHORT).show()
        scope.launch {
            val message = runCatching { JournalYearPdf.write(context, uri, latest.value, title, owner, today) }
                .fold({ n -> "Saved $n ${if (n == 1) "page" else "pages"} as a PDF." }, { "Couldn't save the PDF." })
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    if (JournalYearPdf.pages(entries, today).isEmpty()) return null
    return { save.launch(JournalYearPdf.fileName(title)) }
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context.applicationContext).preferencesFlow }
    val lockOn by prefs.map { it.journalLockEnabled }.collectAsStateWithLifecycle(initialValue = null)
    val lock = rememberJournalLockSwitch()
    JournalHelpersScreen(
        h = helpers ?: JournalHelpers(), dark = MM.colors.isDark, onBack = nav.onBack, onChange = journal::setHelpers,
        lockOn = lockOn, onLock = lock::set
    )
    lock.Problem()
}

/** One volume from the shelf: a year's pages, or a book for one thing, with Write in this book. */
@Composable
fun JournalVolumeHost(year: Int?, book: String?, journal: JournalViewModel, nav: JournalNav) {
    val state by journal.state.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    val topic = state.shelf.book(book)
    val pages = JournalEntries.inBook(state.entries, year = year, book = book).filterNot { it.isSealed(today) }
        .let { if (book == null) it.filter { e -> e.book == null } else it }
    JournalBookScreen(
        entries = pages,
        today = today,
        dark = MM.colors.isDark,
        animate = rememberSystemAnimationScale() > 0f,
        onBack = nav.onBack,
        onOpen = nav.onOpenPage,
        onWrite = { JournalShelfStore.writingInto = book; nav.onWrite(null) },
        title = topic?.name ?: year?.toString() ?: "All pages",
        onWriteHere = topic?.let { { JournalShelfStore.writingInto = it.id; nav.onWrite(null) } },
        onPrint = rememberPrintVolume(pages, JournalYearPdf.title(year, topic?.name), state.shelf.owner, today)
    )
}

/** The shelf: year volumes, books for one thing, binding a new one, and the cover. */
@Composable
fun JournalShelfHost(journal: JournalViewModel, nav: JournalNav) {
    val state by journal.state.collectAsStateWithLifecycle()
    JournalShelfScreen(
        entries = state.entries,
        shelf = state.shelf,
        today = remember { LocalDate.now() },
        dark = MM.colors.isDark,
        onBack = nav.onBack,
        onOpenYear = { nav.onVolume(it, null) },
        onOpenBook = { nav.onVolume(null, it) },
        onSearch = nav.onBook,
        onOpenSealed = nav.onOpenPage,
        onCover = { owner, cover -> journal.saveShelf { it.copy(owner = owner, cover = cover) } },
        onBind = { name, cover, paper -> journal.bindBook(name, cover, paper) }
    )
}

/** Shuffle a memory. */
@Composable
fun JournalMemoryHost(journal: JournalViewModel, nav: JournalNav) {
    val state by journal.state.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    var filter by rememberSaveable { mutableStateOf(MemoryFilter.ANY) }
    var seed by rememberSaveable { mutableStateOf((System.nanoTime() % 100_000).toInt()) }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    val pool = JournalMemories.candidates(state.entries, filter, today)
    // Keep the shown page while it is still a candidate (a mood change elsewhere shouldn't swap it).
    val memory = pool.firstOrNull { it.id == shown } ?: JournalMemories.pick(pool, null, seed)
    LaunchedEffect(memory?.id) { shown = memory?.id }
    JournalMemoryScreen(
        memory = memory,
        pageNumber = memory?.let { JournalEntries.pageNumbers(state.entries.filter { e -> e.book == memory.book })[it.id] },
        filter = filter,
        sunday = state.shelf.sundayMemories,
        today = today,
        dark = MM.colors.isDark,
        onBack = nav.onBack,
        onFilter = { filter = it; shown = null },
        onAnother = {
            val next = JournalMemories.pick(pool, shown, ++seed)
            shown = next?.id
        },
        onTurn = nav.onOpenPage,
        onHide = { id -> journal.setResurface(id, false); shown = null; seed++ },
        onSunday = { on -> journal.saveShelf { it.copy(sundayMemories = on) } }
    )
}

/** Seal a page for later. */
@Composable
fun JournalSealHost(noteId: String, journal: JournalViewModel, nav: JournalNav) {
    val state by journal.state.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    val entry = state.entries.firstOrNull { it.id == noteId } ?: return
    JournalSealScreen(
        entry = entry,
        waiting = state.entries.filter { it.isSealed(today) && it.id != noteId }.sortedBy { it.sealedUntil },
        today = today,
        dark = MM.colors.isDark,
        animate = rememberSystemAnimationScale() > 0f,
        onBack = nav.onBack,
        onSeal = { until, line -> journal.seal(noteId, until, line); nav.onBack() },
        onOpenSealed = nav.onOpenPage
    )
}
