package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.absoluteValue

/**
 * The book: every page, searchable and filterable, the year in mood ink, and the pages themselves
 * to turn through, newest first. Tapping a page in the list opens the book at it.
 */
@Composable
fun JournalBookScreen(
    entries: List<JournalEntry>,
    today: LocalDate,
    dark: Boolean,
    animate: Boolean,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onWrite: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "All pages",
    onWriteHere: (() -> Unit)? = null,
    onPrint: (() -> Unit)? = null
) {
    val c = JournalColors.ui(dark)
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(JournalFilter.ALL) }
    var mood by rememberSaveable { mutableStateOf<JournalMood?>(null) }
    var reading by rememberSaveable { mutableStateOf<String?>(null) }
    val found = JournalEntries.search(entries, query, filter, mood).filter { it.paragraphs.isNotEmpty() || it.writing }
    val readIndex = reading?.let { id -> found.indexOfFirst { it.id == id } }?.takeIf { it >= 0 }
    if (readIndex != null) {
        BookReader(found, readIndex, c, animate, onClose = { reading = null }, onOpen = onOpen)
        return
    }
    LazyColumn(
        modifier.fillMaxSize().background(c.desk).statusBarsPadding().testTag("journal_book"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "bar") {
            JournalTopBar(title, c, onBack) {
                onPrint?.let { JournalIconAction(Icons.Outlined.PictureAsPdf, "Save as a PDF", c, "journal_volume_pdf", it) }
                onWriteHere?.let { JournalIconAction(Icons.Outlined.Edit, "Write in this book", c, "journal_volume_write", it) }
            }
        }
        item(key = "search") {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = c.inkSoft) },
                placeholder = { Text("Search your pages") },
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag("journal_book_search"),
                shape = RoundedCornerShape(28.dp), textStyle = MM.type.body.copy(color = c.ink),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.line, focusedContainerColor = c.card, unfocusedContainerColor = c.card)
            )
        }
        item(key = "filters") {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JournalFilter.entries.forEach { f -> FilterChipJ(f.label, filter == f, c, "journal_filter_${f.name.lowercase()}") { filter = f } }
                JournalMood.entries.forEach { m ->
                    FilterChipJ(m.label, mood == m, c, "journal_filter_mood_${m.name.lowercase()}", ink = JournalColors.moodInk(m.name, c.isDark)) { mood = if (mood == m) null else m }
                }
            }
        }
        item(key = "year") { YearInk(entries, today.year, c) }
        item(key = "count") {
            Text(
                if (found.isEmpty()) (if (entries.isEmpty()) "No pages yet." else "No page matches that.") else "${found.size} ${if (found.size == 1) "page" else "pages"}",
                color = c.inkSoft, fontFamily = InterFamily, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        if (entries.isEmpty()) item(key = "write") { Box(Modifier.padding(horizontal = 16.dp)) { JournalPill("Write the first page", c, "journal_book_write", PillKind.GOLD, onClick = onWrite) } }
        items(found, key = { it.id }) { e -> EntryCard(e, c, { reading = e.id }, Modifier.padding(horizontal = 16.dp)) }
    }
}

@Composable
private fun FilterChipJ(label: String, on: Boolean, c: JournalUi, tag: String, ink: androidx.compose.ui.graphics.Color? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.heightIn(min = 44.dp).clip(shape).background(if (on) c.accentSoft else c.card).border(1.dp, if (on) c.accent else c.line, shape)
            .selectable(selected = on, role = Role.Checkbox, onClick = onClick).testTag(tag).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ink?.let { Box(Modifier.size(9.dp).clip(RoundedCornerShape(5.dp)).background(it)) }
        Text(label, color = c.ink, fontFamily = InterFamily, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontSize = 13.5.sp)
    }
}

/** The year in mood ink: a bar a month, stacked by mood, so the year's weather shows at a glance. */
@Composable
private fun YearInk(entries: List<JournalEntry>, year: Int, c: JournalUi) {
    val months = JournalEntries.yearInk(entries, year)
    val most = months.maxOf { it.values.sum() }.coerceAtLeast(1)
    val summary = months.mapIndexedNotNull { i, m -> m.values.sum().takeIf { it > 0 }?.let { "${Month.of(i + 1).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} $it" } }.joinToString(", ")
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(16.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$year in mood ink. Pages with a mood: ${summary.ifEmpty { "none yet" }}" }
            .testTag("journal_year_ink"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        JournalLabel("$year in mood ink", c)
        Row(Modifier.fillMaxWidth().height(88.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            months.forEach { m ->
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                    JournalMood.entries.reversed().forEach { mood ->
                        val n = m[mood] ?: 0
                        if (n > 0) Box(Modifier.fillMaxWidth().height((80 * n / most).coerceAtLeast(4).dp).background(JournalColors.moodInk(mood.name, c.isDark)))
                    }
                    if (m.isEmpty()) Box(Modifier.fillMaxWidth().height(3.dp).background(c.line))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..12).forEach { i -> Text(Month.of(i).getDisplayName(TextStyle.NARROW, Locale.ENGLISH), color = c.inkSoft, fontFamily = InterFamily, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            JournalMood.entries.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(9.dp).clip(RoundedCornerShape(5.dp)).background(JournalColors.moodInk(m.name, c.isDark)))
                    Text(m.label, color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.sp)
                }
            }
        }
    }
}

/** The pages, one at a time, turned like a book: swipe, or Newer and Older. */
@Composable
private fun BookReader(pages: List<JournalEntry>, start: Int, c: JournalUi, animate: Boolean, onClose: () -> Unit, onOpen: (String) -> Unit) {
    val pager = rememberPagerState(initialPage = start) { pages.size }
    val scope = rememberCoroutineScope()
    androidx.activity.compose.BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_reader")) {
        JournalTopBar("Your book", c, onClose)
        HorizontalPager(state = pager, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 12.dp) { i ->
            val e = pages[i]
            val offset = (pager.currentPage - i + pager.currentPageOffsetFraction)
            Column(
                Modifier.fillMaxSize().graphicsLayer {
                    if (animate) { rotationY = (offset * 12f).coerceIn(-20f, 20f); cameraDistance = 16 * density; alpha = 1f - offset.absoluteValue.coerceAtMost(1f) * 0.3f }
                }.clip(RoundedCornerShape(20.dp)).background(c.paper).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.date.format(DayYear), color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    e.shownMood?.let { m ->
                        Text(m.label, color = JournalColors.moodInk(m.name, c.isDark), fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                            modifier = Modifier.border(1.5.dp, JournalColors.moodInk(m.name, c.isDark), RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
                Text(e.title, color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 24.sp)
                e.prompt?.let { Text(it, color = if (c.isDark) c.paperInkSoft else JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 21.sp) }
                if (e.writing) Text("Zuri is writing this page…", color = c.accent, fontFamily = InterFamily, fontSize = 15.sp)
                e.paragraphs.forEach { p -> Text(p, color = c.paperInk, fontFamily = if (e.hand) CaveatFamily else FrauncesFamily, fontSize = if (e.hand) 22.sp else 17.sp, lineHeight = if (e.hand) 26.sp else 27.sp) }
                Spacer(Modifier.height(8.dp))
                JournalPill("Open this page", c.copy(ink = c.paperInk, line = c.paperRule), "journal_reader_open_$i", PillKind.QUIET) { onOpen(e.id) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            JournalPill("Newer", c, "journal_reader_newer", PillKind.QUIET, enabled = pager.currentPage > 0) { scope.launch { if (animate) pager.animateScrollToPage(pager.currentPage - 1) else pager.scrollToPage(pager.currentPage - 1) } }
            Text("${pager.currentPage + 1} of ${pages.size}", color = c.inkSoft, fontFamily = InterFamily, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            JournalPill("Older", c, "journal_reader_older", PillKind.QUIET, enabled = pager.currentPage < pages.size - 1) { scope.launch { if (animate) pager.animateScrollToPage(pager.currentPage + 1) else pager.scrollToPage(pager.currentPage + 1) } }
        }
    }
}
