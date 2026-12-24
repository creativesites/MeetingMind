package com.craftflowtechnologies.meetingmind.feature.world.ui

import com.craftflowtechnologies.meetingmind.feature.personal.tea.TeaHere
import com.craftflowtechnologies.meetingmind.feature.personal.tea.rememberTeaTable
import androidx.compose.material.icons.rounded.Park
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalEntry
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalShelf
import com.craftflowtechnologies.meetingmind.feature.personal.journal.ReadingDocs
import com.craftflowtechnologies.meetingmind.feature.world.scene.JournalData
import com.craftflowtechnologies.meetingmind.feature.world.scene.JournalView
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.BookScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.DaysScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.InsideScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.PhotosScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.ShelfScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.JournalGladeScene
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy")

/**
 * The journal's own world: the glade, then the pop-up book, inside a page, the meadow of days, the
 * photo line and the shelf. Call only behind the journal lock. "Everything here" is the classic
 * journal home, with its contents, calendar, photos, ask and helpers.
 */
@Composable
fun JournalWorld(
    entries: List<JournalEntry>,
    shelf: JournalShelf,
    loaded: Boolean,
    today: LocalDate,
    onSpeak: () -> Unit,
    onWrite: () -> Unit,
    onOpenPage: (String) -> Unit,
    onShelf: () -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
    classic: @Composable () -> Unit
) {
    Here(PlaceId.JOURNAL)
    // Null is the glade, where nothing written shows.
    var view by rememberSaveable { mutableStateOf<JournalView?>(null) }
    var spine by rememberSaveable { mutableStateOf<String?>(null) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val place = rememberWorldPlaceState("journal")
    // What is up on the reading board: "page:<id>" or "thread:<name>:<id of the page it came from>".
    var reading by rememberSaveable { mutableStateOf<String?>(null) }

    val main = remember(entries) { pagesOf(entries, null) }
    val open = remember(entries, spine) { pagesOf(entries, spine) }
    val shown = if (view == JournalView.DAYS || view == JournalView.PHOTOS) main else open
    val pages = remember(shown, today) { shown.map { pageItem(it, today) } }
    val at = index.coerceIn(0, maxOf(0, pages.size - 1))
    val page = pages.getOrNull(at)
    val books = remember(entries, shelf, today) { shelfBooks(entries, shelf, today) }
    val cover = books.firstOrNull { it.id == spine }?.cover ?: shelf.cover.ordinal
    val data = view?.let { JournalData(it, shelf.owner, pages, at, month, today.toString(), books, cover) }
    val glade = remember(entries, today) { gladeData(entries, today) }
    val handle = rememberWorldHandle()
    val scene: WorldScene = remember(data, glade) {
        when (data?.view) {
            null -> JournalGladeScene(glade)
            JournalView.BOOK -> BookScene(data)
            JournalView.INSIDE -> InsideScene(data)
            JournalView.DAYS -> DaysScene(data)
            JournalView.PHOTOS -> PhotosScene(data)
            JournalView.SHELF -> ShelfScene(data)
        }
    }

    fun turnTo(id: String) {
        val entry = entries.firstOrNull { it.id == id } ?: return
        spine = entry.book?.let { "book:$it" }
        index = pagesOf(entries, spine).indexOfFirst { it.id == id }.coerceAtLeast(0)
        view = JournalView.BOOK
    }

    fun read(id: String) {
        val entry = entries.firstOrNull { it.id == id } ?: return
        spine = entry.book?.let { "book:$it" }
        index = pagesOf(entries, spine).indexOfFirst { it.id == id }.coerceAtLeast(0)
        reading = "page:$id"
    }

    val board = reading
    if (board != null && !place.showingClassic && worldAvailable()) {
        if (board.startsWith("thread:")) {
            val (name, from) = board.removePrefix("thread:").split(':', limit = 2)
            val doc = remember(name, entries, today) { ReadingDocs.thread(name, entries, today) }
            ReadingBoard(doc, onClose = { reading = "page:$from" })
            return
        }
        val id = board.removePrefix("page:")
        val list = remember(entries, spine) { pagesOf(entries, spine) }
        val i = list.indexOfFirst { it.id == id }
        val entry = list.getOrNull(i)
        if (entry != null) {
            val doc = remember(entry, today) { ReadingDocs.page(entry, today) }
            val thread = remember(entry, entries, today) { ReadingDocs.threadFor(entry, entries, today) }
            fun turn(to: Int) { index = to; reading = "page:" + list[to].id }
            ReadingBoard(
                doc,
                onClose = { reading = null },
                place = "page ${list.size - i} of ${list.size}",
                onNewer = if (i > 0) ({ turn(i - 1) }) else null,
                onOlder = if (i < list.size - 1) ({ turn(i + 1) }) else null,
                tools = listOfNotNull(
                    ReadingTool(if (doc.sealed) "See the envelope" else "Open full page", "reading_open", primary = true) { onOpenPage(entry.id) },
                    thread?.let { name -> ReadingTool("Follow “$name”", "reading_follow") { reading = "thread:$name:${entry.id}" } }
                )
            )
            return
        }
        // The page has gone (moved or deleted): put the board away once the pages are here.
        if (loaded) reading = null
    }

    if (view != null && !place.showingClassic) BackHandler { view = if (view == JournalView.BOOK) null else JournalView.BOOK }

    val latest = remember(main, today) { main.firstOrNull { !it.isSealed(today) } }
    val kept = remember(entries, today) { ReadingDocs.onThisDay(entries, today) }

    val tabs: @Composable () -> Unit = { JournalTabs(view) { view = it } }
    val lookUp = lookUpAction()
    val card = when (view) {
        null -> WorldCard(
            slim = true,
            title = "Your journal",
            line = when {
                !loaded -> ""
                main.isEmpty() -> "Your first page is waiting."
                kept != null -> "A line you kept on this day in ${kept.date.year} is waiting."
                else -> "${main.size} ${if (main.size == 1) "page" else "pages"} under the big tree."
            },
            actions = listOfNotNull(
                WorldAction("Open the book", "world_book", Icons.Rounded.AutoStories, primary = true) { view = JournalView.BOOK },
                kept?.let { e -> WorldAction("On this day", "world_on_this_day", Icons.Rounded.History) { read(e.id) } },
                latest?.let { e -> WorldAction("Read my last page here", "world_read_last", Icons.AutoMirrored.Rounded.MenuBook) { read(e.id) } },
                WorldAction("Speak", "world_speak", Icons.Rounded.Mic, onClick = onSpeak),
                WorldAction("Write", "world_write", Icons.Rounded.EditNote, onClick = onWrite),
                if (glade.lines.isEmpty()) null else WorldAction("Shake the tree", "world_shake_tree", Icons.Rounded.Park) { handle.act("shake") },
                lookUp
            )
        )
        JournalView.BOOK -> WorldCard(
            title = when { page == null -> "Your first page is waiting"; page.sealed -> "Sealed"; else -> page.title.ifBlank { page.dateLabel } },
            line = if (page == null) "Say it or write it. It stands up off the page."
            else "${page.dateLabel} · page ${pages.size - at} of ${pages.size}",
            extra = tabs,
            actions = buildList {
                if (page != null) {
                    if (at > 0) add(WorldAction("Newer", "world_newer", Icons.AutoMirrored.Rounded.ArrowBack) { index = at - 1 })
                    if (page.sealed) add(WorldAction("See the envelope", "world_read", primary = true) { onOpenPage(page.id) })
                    else {
                        add(WorldAction("Read here", "world_read_here", primary = true) { reading = "page:" + page.id })
                        add(WorldAction("Step inside", "world_inside") { view = JournalView.INSIDE })
                        add(WorldAction("Open", "world_read") { onOpenPage(page.id) })
                    }
                    if (at < pages.size - 1) add(WorldAction("Older", "world_older", Icons.AutoMirrored.Rounded.ArrowForward) { index = at + 1 })
                }
                add(WorldAction("Write", "world_write", Icons.Rounded.EditNote, primary = page == null, onClick = onWrite))
                add(WorldAction("Speak", "world_speak", Icons.Rounded.Mic, onClick = onSpeak))
            }
        )
        JournalView.INSIDE -> WorldCard(
            title = page?.title?.ifBlank { page.dateLabel } ?: "A quiet page",
            line = "Tap anything to hear the line behind it.",
            actions = listOfNotNull(
                WorldAction("Back to the book", "world_back_book", Icons.Rounded.AutoStories, primary = true) { view = JournalView.BOOK },
                page?.let { p -> WorldAction("Read", "world_read") { onOpenPage(p.id) } }
            )
        )
        JournalView.DAYS -> {
            val shownMonth = YearMonth.parse(month)
            val written = main.filter { YearMonth.from(it.date) == shownMonth }.map { it.date }.distinct().size
            val yearAgo = main.firstOrNull { it.date == today.minusYears(1) && !it.isSealed(today) }
            WorldCard(
                title = shownMonth.format(MONTH),
                line = "$written ${if (written == 1) "day" else "days"} written · a flower for each.",
                extra = tabs,
                actions = listOfNotNull(
                    WorldAction("Earlier", "world_month_back", Icons.AutoMirrored.Rounded.ArrowBack) { month = shownMonth.minusMonths(1).toString() },
                    if (shownMonth < YearMonth.from(today)) WorldAction("Later", "world_month_on", Icons.AutoMirrored.Rounded.ArrowForward) { month = shownMonth.plusMonths(1).toString() } else null,
                    yearAgo?.let { e -> WorldAction("A year ago today", "world_year_ago", primary = true) { turnTo(e.id) } }
                )
            )
        }
        JournalView.PHOTOS -> WorldCard(
            title = "Your photo line",
            line = if (pages.any { it.photos.isNotEmpty() }) "Tap a picture to turn the book to its day." else "Photos and doodles you add to pages are pegged up here.",
            extra = tabs
        )
        JournalView.SHELF -> WorldCard(
            title = "Your shelf",
            line = "One book a year, and books for one thing. Tap a spine to open it.",
            extra = tabs,
            actions = listOf(
                WorldAction("Bind a new book", "world_bind", primary = true, onClick = onShelf),
                WorldAction("Search", "world_search", onClick = onSearch)
            )
        )
    }

    // Zuri sits under the tree; inside the book the pages have the room to themselves.
    val tea = rememberTeaTable(TeaHere(journal = true, holdsPages = true))
    WorldPlace(
        zuri = if (view == null) tea else null,
        name = "journal", scene = scene, card = card, state = place, onBack = onBack, handle = handle,
        onTap = { tap ->
            when (tap.kind) {
                WorldTap.Kind.BOOK -> view = JournalView.BOOK
                WorldTap.Kind.PAGE -> if (view == JournalView.BOOK) onOpenPage(tap.id) else turnTo(tap.id)
                WorldTap.Kind.OLDER -> if (view == JournalView.BOOK) index = (at + 1).coerceAtMost(maxOf(0, pages.size - 1))
                WorldTap.Kind.NEWER -> if (view == JournalView.BOOK) index = (at - 1).coerceAtLeast(0)
                WorldTap.Kind.DAY -> {
                    val written = main.firstOrNull { it.date.toString() == tap.id }
                    if (written != null) turnTo(written.id) else if (tap.id == today.toString()) onWrite()
                }
                WorldTap.Kind.SPINE -> { spine = tap.id; index = 0; view = JournalView.BOOK }
                else -> Unit
            }
        },
        classic = classic
    )
}

/** The journal world's views, side by side. */
@Composable
private fun JournalTabs(current: JournalView?, onView: (JournalView?) -> Unit) {
    val colors = MM.colors
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(null to "Glade", JournalView.BOOK to "Book", JournalView.DAYS to "Days", JournalView.PHOTOS to "Photos", JournalView.SHELF to "Shelf").forEach { (view, label) ->
            val on = view == current
            Box(
                Modifier.clip(CircleShape).background(if (on) colors.ink else colors.surface)
                    .clickable(role = Role.Tab) { onView(view) }.semantics { selected = on }
                    .heightIn(min = 40.dp).padding(horizontal = 14.dp).testTag("world_tab_" + label.lowercase()),
                contentAlignment = Alignment.Center
            ) { Text(label, color = if (on) colors.surface else colors.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
        }
    }
}
