package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The pages behind the index tabs on the open book's edge. Ask leaves the book for its own screen. */
enum class JournalTab(val label: String) { CONTENTS("Contents"), CALENDAR("Calendar"), PHOTOS("Photos"), ASK("Ask") }

/**
 * The journal's home: the book on the desk. Closed, it is a leather book tilted towards you; tap
 * the cover and it swings open on its spine to the contents. Index tabs turn to the calendar, the
 * photos and Ask. Tapping a line riffles the pages to that entry. Speak today and Write are always
 * under the book. Stateless (the host keeps open, tab, month and day), so it is screenshot-tested.
 */
@Composable
fun JournalHomeScreen(
    entries: List<JournalEntry>,
    shelf: JournalShelf,
    today: LocalDate,
    open: Boolean,
    tab: JournalTab,
    month: YearMonth,
    selectedDay: LocalDate?,
    askOn: Boolean,
    dark: Boolean,
    animate: Boolean,
    onBack: () -> Unit,
    onOpenBook: (Boolean) -> Unit,
    onTab: (JournalTab) -> Unit,
    onSpeak: () -> Unit,
    onWrite: () -> Unit,
    onOpen: (String) -> Unit,
    onShelf: () -> Unit,
    onMemory: () -> Unit,
    onAsk: () -> Unit,
    onHelpers: () -> Unit,
    onMonth: (YearMonth) -> Unit,
    onSelectDay: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    /** The page the open book is turned to: 0 is the contents, then each page, newest first. */
    leaf: Int = 0,
    onLeaf: (Int) -> Unit = {}
) {
    val c = JournalColors.ui(dark)
    val desk = JournalColors.desk(dark)
    val todays = entries.filter { it.date == today }
    val progress by animateFloatAsState(
        if (open) 1f else 0f, if (animate) tween(900, easing = FastOutSlowInEasing) else tween(0), label = "cover"
    )
    // A line tapped in the contents: the leaves riffle over, then the page opens.
    var riffle by remember { mutableStateOf<String?>(null) }
    val openPage: (String) -> Unit = { id -> if (animate) riffle = id else onOpen(id) }

    Column(
        modifier.fillMaxSize().background(Brush.verticalGradient(listOf(desk.top, desk.bottom)))
            .drawBehind { drawCircle(Brush.radialGradient(listOf(desk.lamp, Color.Transparent), Offset(size.width * 0.3f, 0f), size.width * 0.9f), size.width * 0.9f, Offset(size.width * 0.3f, 0f)) }
            .statusBarsPadding().navigationBarsPadding().testTag("journal_home")
    ) {
        JournalTopBar(
            if (!open) "Your journal" else if (tab == JournalTab.CONTENTS && leaf > 0) "Your pages" else tab.label, c.copy(ink = desk.ink),
            onBack = { if (open && tab == JournalTab.CONTENTS && leaf > 0) onLeaf(0) else if (open) onOpenBook(false) else onBack() }
        ) {
            JournalIconAction(Icons.Outlined.LibraryBooks, "Your shelf", c.copy(ink = desk.ink), "journal_open_shelf", onShelf)
            JournalIconAction(Icons.Outlined.Tune, "Journal helpers", c.copy(ink = desk.ink), "journal_open_helpers", onHelpers)
            com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL, tint = desk.ink)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (progress > 0.01f) {
                OpenBook(
                    entries, todays, today, tab, month, selectedDay, askOn, c,
                    onTab = { if (it == JournalTab.ASK) onAsk() else onTab(it) }, onPick = openPage,
                    onMemory = onMemory, onMonth = onMonth, onSelectDay = onSelectDay,
                    leaf = leaf, onLeaf = onLeaf, animate = animate, onOpenLeaf = onOpen,
                    modifier = Modifier.graphicsLayer { alpha = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f) }
                )
            }
            if (progress < 0.999f) {
                ClosedBook(
                    shelf, entries.size, today, progress, c,
                    onOpen = { onOpenBook(true) },
                    modifier = Modifier.graphicsLayer { alpha = if (progress > 0.85f) (1f - progress) / 0.15f else 1f },
                    animate = animate && !open
                )
            }
            riffle?.let { id ->
                Riffle(c) { riffle = null; onOpen(id) }
            }
        }
        if (!open) {
            Text(
                bookHint(entries, today), color = desk.inkSoft, fontFamily = InterFamily, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).testTag("journal_hint")
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
        ) {
            JournalPill(if (todays.isEmpty()) "Speak today" else "Speak more", c, "journal_speak", PillKind.GOLD, Icons.Outlined.Mic, onClick = onSpeak)
            JournalPill("Write", c.copy(ink = desk.ink, line = desk.line), "journal_write", PillKind.QUIET, Icons.Outlined.Edit, onClick = onWrite)
        }
    }
}

/** "Tap the cover to open · 42 pages · last written Sunday". */
internal fun bookHint(entries: List<JournalEntry>, today: LocalDate): String {
    val last = entries.maxByOrNull { it.date }?.date
    val pages = "${entries.size} ${if (entries.size == 1) "page" else "pages"}"
    val when_ = when {
        last == null -> null
        last == today -> "last written today"
        last == today.minusDays(1) -> "last written yesterday"
        last.isAfter(today.minusDays(7)) -> "last written " + last.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        else -> "last written " + last.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH))
    }
    return if (entries.isEmpty()) "Tap the cover to open · your first page is waiting" else listOfNotNull("Tap the cover to open", pages, when_).joinToString(" · ")
}

// ---------------------------------------------------------------- the closed book

/** The book lying on the desk, tilted towards you; the cover swings open on its spine as [p] goes to 1. */
@Composable
private fun ClosedBook(shelf: JournalShelf, pages: Int, today: LocalDate, p: Float, c: JournalUi, onOpen: () -> Unit, modifier: Modifier = Modifier, animate: Boolean = false) {
    val (top, bottom) = JournalColors.cover(shelf.cover.name)
    val paper = JournalColors.paper(shelf.paper.name, false)
    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 0.72f)
        Box(
            Modifier.width(w).aspectRatio(0.72f)
                .graphicsLayer {
                    val q = 1f - p
                    rotationX = 24f * q; rotationZ = -5f * q
                    val s = 0.86f + 0.14f * p
                    scaleX = s; scaleY = s
                    translationY = 10.dp.toPx() * q
                    cameraDistance = 14f * density
                }
                .clickable(role = Role.Button, onClickLabel = "Open the book", onClick = onOpen)
                .semantics { contentDescription = "Your journal, closed. $pages pages." }
                .testTag("journal_cover")
        ) {
            // The page block: edges showing along the right and bottom, under the cover.
            Box(
                Modifier.fillMaxSize().offset(x = 5.dp, y = 6.dp).shadow(18.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp))
                    .background(JournalColors.PaperEdge)
                    .drawBehind {
                        var x = size.width - 6.dp.toPx(); val step = 1.6.dp.toPx()
                        while (x < size.width) { drawLine(JournalColors.PaperShade, Offset(x, 0f), Offset(x, size.height), 0.6f); x += step }
                        var y = size.height - 6.dp.toPx()
                        while (y < size.height) { drawLine(JournalColors.PaperShade, Offset(0f, y), Offset(size.width, y), 0.6f); y += step }
                    }
            )
            // The first page under the cover, ruled.
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(paper).drawBehind {
                    var y = size.height * 0.22f; val step = 18.dp.toPx()
                    while (y < size.height - 12.dp.toPx()) { drawLine(JournalColors.Rule, Offset(14.dp.toPx(), y), Offset(size.width - 14.dp.toPx(), y), 1f); y += step }
                }
            )
            // The cover, hinged on its left edge.
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    rotationY = -176f * p
                    cameraDistance = 14f * density
                }
            ) {
                if (p < 0.5f) CoverFront(shelf, today, top, bottom, animate)
                else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(JournalColors.CoverInside))
            }
        }
    }
}

@Composable
private fun CoverFront(shelf: JournalShelf, today: LocalDate, top: Color, bottom: Color, animate: Boolean) {
    val gold = JournalColors.CoverGold
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp, topStart = 3.dp, bottomStart = 3.dp))
            .background(Brush.linearGradient(listOf(top, bottom)))
            .drawBehind {
                // The spine's crease, the gold frame, and the ribbon peeking out at the bottom.
                drawRect(JournalColors.Band.copy(alpha = 0.55f), size = Size(10.dp.toPx(), size.height))
                drawLine(JournalColors.Shadow, Offset(13.dp.toPx(), 0f), Offset(13.dp.toPx(), size.height), 1.5.dp.toPx())
                val inset = 20.dp.toPx()
                drawRoundRect(
                    gold.copy(alpha = 0.8f), Offset(inset + 6.dp.toPx(), inset), Size(size.width - inset * 2 - 6.dp.toPx(), size.height - inset * 2),
                    androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()), style = Stroke(1.2.dp.toPx())
                )
                drawRect(JournalColors.Ribbon, Offset(size.width * 0.68f, size.height - 4.dp.toPx()), Size(8.dp.toPx(), 4.dp.toPx()))
                // A strap across the right edge.
                drawRect(JournalColors.Band, Offset(size.width - 22.dp.toPx(), size.height * 0.42f), Size(22.dp.toPx(), size.height * 0.16f))
            }
            .padding(start = 34.dp, end = 30.dp, top = 40.dp, bottom = 36.dp)
    ) {
        Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Journal", color = gold, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 30.sp)
            Text(
                listOfNotNull(shelf.owner.trim().takeIf { it.isNotEmpty() }?.uppercase(), today.year.toString()).joinToString(" · "),
                color = gold.copy(alpha = 0.85f), fontFamily = InterFamily, fontSize = 11.sp, letterSpacing = 2.sp
            )
        }
        // The maker's mark, blocked in gold foil between the title and the owner's name.
        FoilMark(animate = animate, modifier = Modifier.align(Alignment.Center).padding(top = 8.dp).width(66.dp).testTag("journal_cover_mark"))
        if (shelf.owner.isNotBlank()) {
            Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("THIS JOURNAL BELONGS TO", color = gold.copy(alpha = 0.7f), fontFamily = InterFamily, fontSize = 9.sp, letterSpacing = 1.5.sp)
                Text(shelf.owner.trim(), color = gold, fontFamily = CaveatFamily, fontSize = 24.sp)
            }
        }
    }
}

/** Four leaves turning over quickly, as when you riffle to a page. */
@Composable
private fun Riffle(c: JournalUi, onDone: () -> Unit) {
    val leaves = remember { List(4) { Animatable(0f) } }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        leaves.forEachIndexed { i, a -> scope.launch { delay(i * 110L); a.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) } }
        delay(3 * 110L + 440L)
        onDone()
    }
    Box(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
        leaves.forEach { a ->
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(0.5f).align(Alignment.CenterEnd)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        rotationY = -176f * a.value
                        cameraDistance = 12f * density
                        alpha = if (a.value in 0.001f..0.999f) 1f else 0f
                    }
                    .shadow(6.dp, RoundedCornerShape(4.dp)).background(c.paper)
            )
        }
    }
}

// ---------------------------------------------------------------- the open book

@Composable
private fun OpenBook(
    entries: List<JournalEntry>, todays: List<JournalEntry>, today: LocalDate, tab: JournalTab, month: YearMonth, selectedDay: LocalDate?,
    askOn: Boolean, c: JournalUi, onTab: (JournalTab) -> Unit, onPick: (String) -> Unit, onMemory: () -> Unit,
    onMonth: (YearMonth) -> Unit, onSelectDay: (LocalDate?) -> Unit,
    leaf: Int, onLeaf: (Int) -> Unit, animate: Boolean, onOpenLeaf: (String) -> Unit, modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxSize().padding(start = 14.dp, end = 4.dp, top = 4.dp)) {
        Box(
            Modifier.weight(1f).fillMaxHeight().shadow(10.dp, RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp, topStart = 4.dp, bottomStart = 4.dp))
                .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp, topStart = 4.dp, bottomStart = 4.dp)).background(c.paper)
                .drawWithContent {
                    drawContent()
                    // The gutter's shade along the spine, over the pages.
                    drawRect(Brush.horizontalGradient(listOf(JournalColors.PaperShade, Color.Transparent), 0f, 18.dp.toPx()), size = Size(18.dp.toPx(), size.height))
                }
                .testTag("journal_open_book")
        ) {
            when (tab) {
                JournalTab.CALENDAR -> CalendarPage(entries, today, month, selectedDay, c, onPick, onMonth, onSelectDay)
                JournalTab.PHOTOS -> PhotosPage(entries, today, c, onPick)
                else -> {
                    // Contents, then each page that can be read, one leaf at a time.
                    val leaves = remember(entries, today) { entries.filterNot { it.isSealed(today) } }
                    val numbers = remember(entries) { JournalEntries.pageNumbers(entries) }
                    TurningPages(leaves.size + 1, leaf, animate, c, onLeaf) { i ->
                        if (i == 0) ContentsPage(entries, todays, today, c, onPick, onMemory)
                        else leaves[i - 1].let { e -> LeafPage(e, numbers[e.id] ?: i, entries.size, today, c) { onOpenLeaf(e.id) } }
                    }
                }
            }
        }
        IndexTabs(tab, askOn, c, onTab)
    }
}

/** The coloured index tabs that stick out of the right edge of the pages. */
@Composable
private fun IndexTabs(tab: JournalTab, askOn: Boolean, c: JournalUi, onTab: (JournalTab) -> Unit) {
    val tints = listOf(JournalColors.Ribbon, JournalColors.moodInk("LIGHT", c.isDark), JournalColors.moodInk("OKAY", c.isDark), JournalColors.Indigo)
    Column(Modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        JournalTab.entries.filter { askOn || it != JournalTab.ASK }.forEach { t ->
            val on = t == tab
            Box(
                Modifier.width(if (on) 34.dp else 30.dp).heightIn(min = 72.dp)
                    .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                    .background(tints[t.ordinal].copy(alpha = if (on) 1f else 0.72f))
                    .selectable(selected = on, role = Role.Tab) { onTab(t) }
                    .testTag("journal_tab_${t.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    t.label, color = c.onAccent.takeUnless { c.isDark } ?: c.desk, fontFamily = InterFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false, modifier = Modifier.sideways()
                )
            }
        }
    }
}

/** Lays text on its side, reading top to bottom, taking the rotated size. */
internal fun Modifier.sideways(): Modifier = layout { measurable, _ ->
    val p = measurable.measure(Constraints())
    layout(p.height, p.width) { p.place(-(p.width - p.height) / 2, (p.width - p.height) / 2) }
}.rotate(90f)

private val ContentsDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** Contents: date, title, dot leaders, the page number, marks for photos, voice and video. */
@Composable
private fun ContentsPage(entries: List<JournalEntry>, todays: List<JournalEntry>, today: LocalDate, c: JournalUi, onPick: (String) -> Unit, onMemory: () -> Unit) {
    val numbers = remember(entries) { JournalEntries.pageNumbers(entries) }
    val years = remember(entries) { entries.map { it.date.year }.distinct().sorted() }
    val volume = (years.indexOf(today.year).takeIf { it >= 0 } ?: years.size) + 1
    LazyColumn(Modifier.fillMaxSize().background(c.paper).testTag("journal_contents"), contentPadding = PaddingValues(start = 26.dp, end = 16.dp, top = 22.dp, bottom = 56.dp)) {
        item(key = "head") {
            Column(Modifier.padding(bottom = 10.dp)) {
                Text("VOLUME $volume · ${today.year}", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 11.sp, letterSpacing = 1.5.sp)
                Text("Contents", color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 28.sp)
            }
        }
        val starter = if (todays.isEmpty()) JournalQuestions.starters(entries, today).firstOrNull() else null
        if (starter != null) item(key = "prompt") {
            Column(Modifier.padding(bottom = 8.dp)) {
                Text(starter.whenLine(today).uppercase() + " YOU WROTE", color = c.accent, fontFamily = InterFamily, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold)
                Text(starter.prompt, color = if (c.isDark) c.paperInkSoft else JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 22.sp, lineHeight = 24.sp)
            }
        }
        if (entries.isEmpty()) item(key = "empty") {
            Text("Your first page is waiting. Speak about today, or write it.", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
        }
        items(entries, key = { it.id }) { e -> ContentsLine(e, numbers[e.id] ?: 0, today, c) { onPick(e.id) } }
        if (entries.size >= 3) item(key = "memory") {
            Row(Modifier.padding(top = 16.dp)) { JournalPill("Shuffle a memory", c.copy(ink = c.paperInk), "journal_shuffle", PillKind.QUIET, Icons.Outlined.Shuffle, onClick = onMemory) }
        }
        item(key = "hint") {
            Text(if (entries.isEmpty()) "Tap a line to turn to it." else "Tap a line to open it, or swipe to turn the pages.", color = c.paperInkSoft, fontFamily = CaveatFamily, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

@Composable
private fun ContentsLine(e: JournalEntry, number: Int, today: LocalDate, c: JournalUi, onClick: () -> Unit) {
    val sealed = e.isSealed(today)
    val title = when {
        sealed -> "Sealed until " + e.sealedUntil!!.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
        e.writing -> "Zuri is writing this page…"
        else -> e.title.ifBlank { "A page" }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClickLabel = "Turn to this page", onClick = onClick)
            .semantics { contentDescription = "${e.date.format(DayLong)}, $title, page $number" }
            .testTag("journal_line_${e.id}").padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(9.dp).clip(InkBlot).background(JournalColors.moodInk(e.shownMood?.name, c.isDark)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(e.date.format(ContentsDate).uppercase(), color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 10.sp, letterSpacing = 1.sp)
            Row(verticalAlignment = Alignment.Bottom) {
                // Dot leaders run to the page number; the title sits on paper over them.
                Box(
                    Modifier.weight(1f).drawBehind {
                        val y = size.height - 5.dp.toPx()
                        drawLine(c.paperInkSoft.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width - 4.dp.toPx(), y), 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 5f)))
                    }
                ) {
                    Text(
                        title, color = if (sealed) c.paperInkSoft else c.paperInk, fontFamily = FrauncesFamily, fontSize = 16.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.background(c.paper).padding(end = 6.dp)
                    )
                }
                MediaMarks(e, sealed, c)
                Text("p. $number", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun MediaMarks(e: JournalEntry, sealed: Boolean, c: JournalUi) {
    val marks = buildList {
        if (sealed) add(Icons.Outlined.Lock)
        else {
            if (e.pictures.isNotEmpty()) add(Icons.Outlined.PhotoCamera)
            if (e.media.any { it.kind == PageMediaKind.VIDEO }) add(Icons.Outlined.Videocam)
            if (e.fromVoice || e.media.any { it.kind == PageMediaKind.VOICE }) add(Icons.Outlined.Mic)
            if (e.bloom != null) add(Icons.Outlined.LocalFlorist)
        }
    }
    marks.forEach { Icon(it, contentDescription = null, tint = c.paperInkSoft, modifier = Modifier.padding(start = 2.dp).size(13.dp)) }
}

/** A blot of ink, a little irregular. */
internal val InkBlot = androidx.compose.foundation.shape.GenericShape { size, _ ->
    val w = size.width; val h = size.height
    moveTo(w * 0.5f, 0f)
    cubicTo(w * 0.95f, h * 0.02f, w * 1.04f, h * 0.55f, w * 0.82f, h * 0.86f)
    cubicTo(w * 0.62f, h * 1.06f, w * 0.12f, h * 1.02f, w * 0.04f, h * 0.66f)
    cubicTo(-w * 0.04f, h * 0.3f, w * 0.18f, -h * 0.02f, w * 0.5f, 0f)
    close()
}

/** The calendar page: mood-ink blots, photo corners, and On this day pressed like a flower. */
@Composable
private fun CalendarPage(
    entries: List<JournalEntry>, today: LocalDate, month: YearMonth, selected: LocalDate?, c: JournalUi,
    onPick: (String) -> Unit, onMonth: (YearMonth) -> Unit, onSelect: (LocalDate?) -> Unit
) {
    val ink = remember(entries, month) { JournalEntries.monthInk(entries, month) }
    val photos = remember(entries, month) { JournalEntries.monthPhotos(entries, month) }
    val onThisDay = remember(entries, today) { JournalEntries.onThisDay(entries, today).firstOrNull { !it.noResurface && !it.isSealed(today) } }
    LazyColumn(Modifier.fillMaxSize().testTag("journal_calendar"), contentPadding = PaddingValues(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 20.dp)) {
        item(key = "month") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonth(month.minusMonths(1)) }, modifier = Modifier.size(48.dp).testTag("journal_month_prev")) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = c.paperInkSoft)
                }
                val label = month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + if (month.year != today.year) " ${month.year}" else ""
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 20.sp)
                    Text("${ink.size} ${if (ink.size == 1) "day" else "days"} written", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 11.sp)
                }
                val canNext = month < YearMonth.from(today)
                IconButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = canNext, modifier = Modifier.size(48.dp).testTag("journal_month_next")) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = if (canNext) c.paperInkSoft else c.paperRule)
                }
            }
        }
        item(key = "grid") { MonthGrid(month, today, ink, photos, selected, c, onSelect) }
        selected?.let { day ->
            val those = entries.filter { it.date == day }
            item(key = "picked") {
                Text(day.format(DayLong), color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 17.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            }
            if (those.isEmpty()) item(key = "picked_none") {
                Text("No page that day.", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 14.sp)
            }
            items(those, key = { "picked_${it.id}" }) { e -> ContentsLine(e, JournalEntries.pageNumbers(entries)[e.id] ?: 0, today, c) { onPick(e.id) } }
        }
        onThisDay?.let { e -> item(key = "otd") { PressedFlower(e, today, c) { onPick(e.id) } } }
        item(key = "legend") { MoodLegend(c) }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth, today: LocalDate, ink: Map<Int, JournalMood?>, photos: Map<Int, String>, selected: LocalDate?, c: JournalUi, onSelect: (LocalDate?) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Text(d, color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        val lead = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
        val days = month.lengthOfMonth()
        (0 until (lead + days + 6) / 7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { col ->
                    val n = week * 7 + col - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(0.9f), contentAlignment = Alignment.Center) {
                        if (n in 1..days) DayCell(month.atDay(n), today, ink.containsKey(n), ink[n], photos[n], selected, c, onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, today: LocalDate, has: Boolean, mood: JournalMood?, photo: String?, selected: LocalDate?, c: JournalUi, onSelect: (LocalDate?) -> Unit) {
    val picked = date == selected
    val future = date.isAfter(today)
    val desc = buildString {
        append(date.format(DayLong)); append(if (has) ", a page" else ", no page")
        mood?.let { append(", ").append(it.label) }
        if (photo != null) append(", with a photo")
    }
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
            .background(if (picked) c.accentSoft else Color.Transparent)
            .then(if (date == today) Modifier.border(1.5.dp, c.accent, RoundedCornerShape(10.dp)) else Modifier)
            .selectable(selected = picked, enabled = !future, role = Role.Button) { onSelect(if (picked) null else date) }
            .semantics { contentDescription = desc }
            .testTag("journal_day_${date.dayOfMonth}"),
        contentAlignment = Alignment.Center
    ) {
        if (photo != null) {
            AsyncImage(File(photo), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(4.dp)))
            // Photo corners, as in an album.
            Canvas(Modifier.fillMaxSize().padding(1.dp)) {
                val k = 7.dp.toPx(); val ink = JournalColors.Band.copy(alpha = 0.8f)
                fun corner(a: Offset, b: Offset, d: Offset) = drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(d.x, d.y); close() }, ink)
                corner(Offset(0f, 0f), Offset(k, 0f), Offset(0f, k))
                corner(Offset(size.width, size.height), Offset(size.width - k, size.height), Offset(size.width, size.height - k))
            }
        } else if (has) {
            Box(Modifier.size(30.dp).clip(InkBlot).background(JournalColors.moodInk(mood?.name, c.isDark).copy(alpha = 0.32f)))
        }
        Text(
            "${date.dayOfMonth}", color = when { future -> c.paperRule; photo != null -> JournalColors.Paper; else -> c.paperInk },
            fontFamily = InterFamily, fontSize = 13.5.sp, fontWeight = if (date == today || has) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun MoodLegend(c: JournalUi) {
    Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        JournalMood.entries.forEach { m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(InkBlot).background(JournalColors.moodInk(m.name, c.isDark)))
                Text(" ${m.label}", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 11.sp)
            }
        }
    }
}

/** On this day, kept like a pressed flower between the pages. */
@Composable
private fun PressedFlower(e: JournalEntry, today: LocalDate, c: JournalUi, onOpen: () -> Unit) {
    val years = today.year - e.date.year
    Row(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card.copy(alpha = if (c.isDark) 0.6f else 0.9f))
            .clickable(role = Role.Button, onClickLabel = "Open the page", onClick = onOpen).testTag("journal_on_this_day").padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Canvas(Modifier.size(42.dp)) {
            val centre = Offset(size.width / 2, size.height / 2); val r = size.minDimension * 0.2f
            drawLine(JournalColors.moodInk("LIGHT", false), centre, Offset(centre.x + r * 0.6f, size.height), 2.dp.toPx())
            (0 until 5).forEach { i ->
                val a = Math.toRadians(i * 72.0 - 90).toFloat()
                drawCircle(JournalColors.PressedFlower.copy(alpha = 0.75f), r, Offset(centre.x + kotlin.math.cos(a) * r * 1.1f, centre.y + kotlin.math.sin(a) * r * 1.1f))
            }
            drawCircle(JournalColors.Seal, r * 0.6f, centre)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "ON THIS DAY · ${if (years == 1) "A YEAR AGO" else "$years YEARS AGO"}", color = c.paperInkSoft, fontFamily = InterFamily,
                fontSize = 10.sp, letterSpacing = 1.2.sp
            )
            Text("“${e.excerpt(140)}”", color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

/** Every picture in the journal, each on its page's day, as small polaroids. */
@Composable
private fun PhotosPage(entries: List<JournalEntry>, today: LocalDate, c: JournalUi, onPick: (String) -> Unit) {
    val shots = remember(entries) {
        entries.filter { !it.isSealed(today) }.flatMap { e -> e.media.filter { it.isPicture || it.kind == PageMediaKind.VIDEO }.map { e to it } }
    }
    if (shots.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(28.dp).testTag("journal_photos"), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = c.paperInkSoft, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(10.dp))
            Text("Photos you add to pages land here.", color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 18.sp, textAlign = TextAlign.Center)
            Text("Open a page and tap Add to page.", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        return
    }
    LazyVerticalGrid(
        GridCells.Fixed(3), Modifier.fillMaxSize().testTag("journal_photos"),
        contentPadding = PaddingValues(start = 22.dp, end = 12.dp, top = 18.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(shots, key = { it.second.id }) { (e, m) ->
            val tilt = ((m.id.hashCode() % 5) - 2) * 1.2f
            Column(
                Modifier.rotate(tilt).shadow(3.dp, RoundedCornerShape(2.dp)).background(JournalColors.Polaroid).padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 3.dp)
                    .clickable(role = Role.Button, onClickLabel = "Open the page") { onPick(e.id) }
                    .semantics { contentDescription = "${m.caption ?: m.kind.name.lowercase()} from ${e.date.format(DayLong)}" }
                    .testTag("journal_photo_${m.id}")
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).background(JournalColors.Band), contentAlignment = Alignment.Center) {
                    if (m.kind == PageMediaKind.VIDEO) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = JournalColors.Paper, modifier = Modifier.size(28.dp))
                    } else {
                        AsyncImage(File(m.path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
                Text(
                    e.date.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)), color = JournalColors.InkSoft, fontFamily = CaveatFamily,
                    fontSize = 14.sp, maxLines = 1, modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
