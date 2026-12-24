package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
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
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// ---------------------------------------------------------------- memories

/** What kind of day to shuffle back. */
enum class MemoryFilter(val label: String) { ANY("Any day"), LIGHT("A light day"), PHOTOS("With photos"), GOT_THROUGH("Got through") }

/** Picks pages to bring back. Pure, so the rules are tested on the JVM. */
object JournalMemories {
    /** Pages old enough to be a memory (a week at least), not sealed, not hidden, with words or pictures. */
    fun candidates(entries: List<JournalEntry>, filter: MemoryFilter, today: LocalDate): List<JournalEntry> =
        entries.filter { e ->
            e.date.isBefore(today.minusDays(6)) && !e.noResurface && !e.isSealed(today) && !e.writing &&
                (e.paragraphs.isNotEmpty() || e.pictures.isNotEmpty()) &&
                when (filter) {
                    MemoryFilter.ANY -> true
                    MemoryFilter.LIGHT -> e.shownMood == JournalMood.LIGHT
                    MemoryFilter.PHOTOS -> e.pictures.isNotEmpty()
                    // A hard day that is behind you now: heavy or tired, at least a month ago.
                    MemoryFilter.GOT_THROUGH -> (e.shownMood == JournalMood.HEAVY || e.shownMood == JournalMood.TIRED) && e.date.isBefore(today.minusDays(29))
                }
        }

    /** One page from [candidates], never [previous] when there is another choice. */
    fun pick(candidates: List<JournalEntry>, previous: String?, seed: Int): JournalEntry? {
        if (candidates.isEmpty()) return null
        val pool = candidates.filter { it.id != previous }.ifEmpty { candidates }
        return pool[Math.floorMod(seed, pool.size)]
    }

    /** "1 year, 9 months ago", "3 weeks ago", "Last week". */
    fun ago(date: LocalDate, today: LocalDate): String {
        val p = Period.between(date, today)
        val days = ChronoUnit.DAYS.between(date, today)
        fun n(v: Int, w: String) = "$v $w${if (v == 1) "" else "s"}"
        return when {
            p.years > 0 && p.months > 0 -> "${n(p.years, "year")}, ${n(p.months, "month")} ago"
            p.years > 0 -> "${n(p.years, "year")} ago"
            p.months > 0 -> "${n(p.months, "month")} ago"
            days >= 14 -> "${n((days / 7).toInt(), "week")} ago"
            days >= 7 -> "Last week"
            days == 1L -> "Yesterday"
            else -> "${n(days.toInt(), "day")} ago"
        }
    }
}

/** Shuffle a memory: one old page, with filters, Another and Turn to it, and the Sunday reminder. */
@Composable
fun JournalMemoryScreen(
    memory: JournalEntry?,
    pageNumber: Int?,
    filter: MemoryFilter,
    sunday: Boolean,
    today: LocalDate,
    dark: Boolean,
    onBack: () -> Unit,
    onFilter: (MemoryFilter) -> Unit,
    onAnother: () -> Unit,
    onTurn: (String) -> Unit,
    onHide: (String) -> Unit,
    onSunday: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = JournalColors.ui(dark)
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_memory")) {
        JournalTopBar("A memory", c, onBack)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MemoryFilter.entries.forEach { f ->
                val on = f == filter
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.ink else c.card)
                        .selectable(selected = on, role = Role.RadioButton) { onFilter(f) }
                        .testTag("journal_memory_${f.name.lowercase()}").padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) { Text(f.label, color = if (on) c.desk else c.ink, fontFamily = InterFamily, fontSize = 13.5.sp, fontWeight = FontWeight.Medium) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (memory == null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.paper).padding(24.dp).testTag("journal_memory_none"),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Shuffle, contentDescription = null, tint = c.paperInkSoft)
                    Text(
                        if (filter == MemoryFilter.ANY) "Memories start once your pages are a week old." else "No page like that yet.",
                        color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 18.sp, textAlign = TextAlign.Center
                    )
                    Text("Keep writing; they'll come back to you.", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            } else {
                MemoryCard(memory, pageNumber, today, c) { onTurn(memory.id) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    JournalPill("Another", c, "journal_memory_another", PillKind.QUIET, Icons.Outlined.Shuffle, onClick = onAnother)
                    JournalPill("Turn to it", c, "journal_memory_turn", PillKind.GOLD) { onTurn(memory.id) }
                }
                Text(
                    "Don't bring this one back", color = c.inkSoft, fontFamily = InterFamily, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { onHide(memory.id) }
                        .testTag("journal_memory_hide").padding(vertical = 10.dp)
                )
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Bring me one on Sunday mornings", color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("One quiet notification at nine. Hidden pages never appear in it.", color = c.inkSoft, fontFamily = InterFamily, fontSize = 13.sp)
                }
                Switch(
                    checked = sunday, onCheckedChange = onSunday, modifier = Modifier.testTag("journal_memory_sunday"),
                    colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent)
                )
            }
        }
    }
}

@Composable
private fun MemoryCard(e: JournalEntry, page: Int?, today: LocalDate, c: JournalUi, onOpen: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().rotate(-1f).shadow(8.dp, RoundedCornerShape(6.dp)).background(c.paper)
            .clickable(role = Role.Button, onClickLabel = "Turn to this page", onClick = onOpen).testTag("journal_memory_card").padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(e.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)), color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp, modifier = Modifier.weight(1f))
            page?.let { Text("p. $it", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp) }
        }
        Text(e.title.ifBlank { "A page" }, color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 30.sp)
        e.pictures.firstOrNull()?.let { m ->
            Column(Modifier.align(Alignment.CenterHorizontally).rotate(2f).shadow(3.dp).background(JournalColors.Polaroid).padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 3.dp)) {
                AsyncImage(File(m.path), contentDescription = m.caption, contentScale = ContentScale.Crop, modifier = Modifier.width(180.dp).aspectRatio(1.2f).background(JournalColors.PaperEdge))
                m.caption?.let { Text(it, color = JournalColors.InkSoft, fontFamily = CaveatFamily, fontSize = 17.sp) }
            }
        }
        if (e.paragraphs.isNotEmpty()) Text(e.excerpt(260), color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 16.sp, lineHeight = 24.sp)
        Text(JournalMemories.ago(e.date, today), color = c.accent, fontFamily = CaveatFamily, fontSize = 20.sp, modifier = Modifier.testTag("journal_memory_ago"))
    }
}

// ---------------------------------------------------------------- the shelf

/** Your shelf: a book for each year, books for one thing, and binding a new one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalShelfScreen(
    entries: List<JournalEntry>,
    shelf: JournalShelf,
    today: LocalDate,
    dark: Boolean,
    onBack: () -> Unit,
    onOpenYear: (Int) -> Unit,
    onOpenBook: (String) -> Unit,
    onSearch: () -> Unit,
    onOpenSealed: (String) -> Unit,
    onCover: (owner: String, cover: BookCover) -> Unit,
    onBind: (name: String, cover: BookCover, paper: BookPaper) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = JournalColors.ui(dark)
    val years = remember(entries) { JournalEntries.years(entries.filter { it.book == null }).ifEmpty { listOf(today.year to 0) } }
    val sealed = entries.filter { it.isSealed(today) }.sortedBy { it.sealedUntil }
    LazyColumn(
        modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_shelf"),
        contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "bar") {
            JournalTopBar("Your shelf", c, onBack) { JournalIconAction(Icons.Outlined.Search, "Search every page", c, "journal_shelf_search", onSearch) }
        }
        item(key = "years_label") { JournalLabel("One book a year", c, Modifier.padding(horizontal = 20.dp)) }
        item(key = "years") {
            ShelfPlank(c) {
                years.sortedBy { it.first }.forEach { (year, pages) ->
                    val coverName = if (year == today.year) shelf.cover.name else BookCover.entries[Math.floorMod(year, BookCover.entries.size)].name
                    val ink = JournalEntries.spineInk(entries.filter { it.date.year == year && it.book == null })
                    Spine(
                        label = "$year", cover = coverName, height = (128 + (pages.coerceAtMost(150) * 40 / 150)).dp, width = (38 + pages.coerceAtMost(150) / 10).dp,
                        ink = ink, leaning = year == today.year, c = c, tag = "journal_spine_$year",
                        desc = "$year, $pages ${if (pages == 1) "page" else "pages"}${if (year == today.year) ", open now" else ""}"
                    ) { onOpenYear(year) }
                }
            }
        }
        item(key = "years_note") {
            Text("Each spine is striped with that year's moods.", color = c.inkSoft, fontFamily = CaveatFamily, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 20.dp))
        }
        item(key = "topics_label") { JournalLabel("Books for one thing", c, Modifier.padding(horizontal = 20.dp)) }
        item(key = "topics") {
            if (shelf.books.isEmpty()) {
                Text("None yet. Bind one below for a trip, a hard season, or letters to someone.", color = c.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
            } else ShelfPlank(c) {
                shelf.books.forEach { b ->
                    val pages = entries.count { it.book == b.id }
                    Spine(
                        label = b.name, cover = b.cover.name, height = (124 + (b.name.length % 4) * 8).dp, width = 42.dp, ink = emptyList(), leaning = false,
                        c = c, tag = "journal_book_spine_${b.id}", desc = "${b.name}, $pages ${if (pages == 1) "page" else "pages"}"
                    ) { onOpenBook(b.id) }
                }
            }
        }
        if (sealed.isNotEmpty()) {
            item(key = "sealed_label") { JournalLabel("Waiting to be opened", c, Modifier.padding(horizontal = 20.dp)) }
            item(key = "sealed") { WaitingList(sealed, today, c, onOpenSealed, Modifier.padding(horizontal = 16.dp)) }
        }
        item(key = "bind") { BindCard(c, onBind) }
        item(key = "cover") { CoverCard(shelf, c, onCover) }
    }
}

@Composable
private fun ShelfPlank(c: JournalUi, content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom
        ) { content() }
        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(3.dp)).background(Brush.verticalGradient(listOf(JournalColors.Soil, JournalColors.Band))))
    }
}

/** A book's spine on the shelf: its cover cloth, its name on its side, and mood stripes. */
@Composable
private fun Spine(
    label: String, cover: String, height: androidx.compose.ui.unit.Dp, width: androidx.compose.ui.unit.Dp, ink: List<JournalMood>, leaning: Boolean,
    c: JournalUi, tag: String, desc: String, onClick: () -> Unit
) {
    val (top, bottom) = JournalColors.cover(cover)
    Box(
        Modifier.then(if (leaning) Modifier.rotate(-3f) else Modifier).width(width).height(height)
            .shadow(3.dp, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
            .background(Brush.horizontalGradient(listOf(bottom, top, bottom)))
            .clickable(role = Role.Button, onClickLabel = "Open", onClick = onClick)
            .semantics { contentDescription = desc }.testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.fillMaxSize().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Bottom), horizontalAlignment = Alignment.CenterHorizontally) {
            ink.forEach { m -> Box(Modifier.fillMaxWidth().height(4.dp).background(JournalColors.moodInk(m.name, false).copy(alpha = 0.9f))) }
        }
        Text(
            label, color = JournalColors.CoverGold, fontFamily = FrauncesFamily, fontSize = 13.sp, maxLines = 1, softWrap = false,
            modifier = Modifier.sideways()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BindCard(c: JournalUi, onBind: (String, BookCover, BookPaper) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var cover by rememberSaveable { mutableStateOf(BookCover.BLUE_LINEN) }
    var paper by rememberSaveable { mutableStateOf(BookPaper.DOTTED) }
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.paper).padding(18.dp).testTag("journal_bind"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Bind a new book", color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 20.sp)
        Text(
            "For a trip, a year, a hard season or a baby's first months. Every page also shows in your journal's calendar.",
            color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp
        )
        CoverSwatches(cover, c, "journal_bind_cover") { cover = it }
        JournalField(name, { name = it.take(30) }, "Name on the cover (Travel)", c, "journal_bind_name")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BookPaper.entries.forEach { p ->
                val on = p == paper
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.accent else c.chip)
                        .selectable(selected = on, role = Role.RadioButton) { paper = p }.testTag("journal_bind_paper_${p.name.lowercase()}").padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) { Text(p.label, color = if (on) c.onAccent else c.ink, fontFamily = InterFamily, fontSize = 13.sp) }
            }
        }
        JournalPill("Bind it", c, "journal_bind_save", PillKind.GOLD, enabled = name.isNotBlank()) { onBind(name, cover, paper); name = "" }
    }
}

@Composable
private fun CoverCard(shelf: JournalShelf, c: JournalUi, onCover: (String, BookCover) -> Unit) {
    var owner by rememberSaveable(shelf.owner) { mutableStateOf(shelf.owner) }
    var cover by rememberSaveable(shelf.cover) { mutableStateOf(shelf.cover) }
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.card).padding(18.dp).testTag("journal_cover_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Your journal's cover", color = c.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp)
        CoverSwatches(cover, c, "journal_main_cover") { cover = it }
        JournalField(owner, { owner = it.take(24) }, "This journal belongs to…", c.copy(paperInk = c.ink, paperInkSoft = c.inkSoft, paperRule = c.line), "journal_owner_field")
        JournalPill("Save the cover", c, "journal_cover_save", PillKind.QUIET, enabled = owner != shelf.owner || cover != shelf.cover) { onCover(owner.trim(), cover) }
    }
}

@Composable
private fun CoverSwatches(selected: BookCover, c: JournalUi, tag: String, onPick: (BookCover) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BookCover.entries.forEach { b ->
            val on = b == selected
            val (top, bottom) = JournalColors.cover(b.name)
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Brush.linearGradient(listOf(top, bottom)))
                    .border(if (on) 3.dp else 1.dp, if (on) c.gold else c.line, CircleShape)
                    .selectable(selected = on, role = Role.RadioButton) { onPick(b) }
                    .semantics { contentDescription = b.label }.testTag("${tag}_${b.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun WaitingList(sealed: List<JournalEntry>, today: LocalDate, c: JournalUi, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        sealed.forEach { e ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { onOpen(e.id) }.testTag("journal_waiting_${e.id}").padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WaxSeal(30.dp)
                Column(Modifier.weight(1f)) {
                    Text(e.sealLine ?: e.title.ifBlank { "A sealed page" }, color = c.ink, fontFamily = FrauncesFamily, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(opensLine(e.sealedUntil!!, today), color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.sp)
                }
            }
        }
    }
}

/** "opens in 24 days", "opens 3 Feb 2029". */
internal fun opensLine(until: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, until)
    return when {
        days <= 0 -> "ready to open"
        days == 1L -> "opens tomorrow"
        days <= 60 -> "opens in $days days"
        else -> "opens " + until.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    }
}

// ---------------------------------------------------------------- sealing a page

/** When a sealed page opens. "On my birthday" needs a birthday the app doesn't keep, so it is six months. */
enum class SealWhen(val label: String) { MONTH("In a month"), HALF("In six months"), YEAR("In a year"), PICK("Pick a date") }

internal fun sealDate(w: SealWhen, today: LocalDate, picked: LocalDate?): LocalDate? = when (w) {
    SealWhen.MONTH -> today.plusMonths(1)
    SealWhen.HALF -> today.plusMonths(6)
    SealWhen.YEAR -> today.plusYears(1)
    SealWhen.PICK -> picked?.takeIf { it.isAfter(today) }
}

/** Seal it for later: the envelope, when it opens, a line on the front, and Press the seal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalSealScreen(
    entry: JournalEntry,
    waiting: List<JournalEntry>,
    today: LocalDate,
    dark: Boolean,
    animate: Boolean,
    onBack: () -> Unit,
    onSeal: (LocalDate, String?) -> Unit,
    onOpenSealed: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = JournalColors.ui(dark)
    var choice by rememberSaveable { mutableStateOf(SealWhen.YEAR) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var line by rememberSaveable { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val until = sealDate(choice, today, picked?.let(LocalDate::parse))
    val long = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_seal")) {
        JournalTopBar("Seal it for later", c, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Envelope(line.ifBlank { null }, c, press.value)
            Text(
                "“${entry.title.ifBlank { "This page" }}” is folded and sealed. You won't be able to read it until the day you choose.",
                color = c.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            JournalLabel("Open it", c)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card)) {
                SealWhen.entries.forEach { w ->
                    val on = w == choice
                    val detail = when (w) {
                        SealWhen.PICK -> picked?.let { LocalDate.parse(it).format(long) }
                        else -> sealDate(w, today, null)?.format(long)
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected = on, role = Role.RadioButton) {
                            choice = w; if (w == SealWhen.PICK) picking = true
                        }.testTag("journal_seal_${w.name.lowercase()}").padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (on) c.accent else c.line, CircleShape), contentAlignment = Alignment.Center) {
                            if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(c.accent))
                        }
                        Text(w.label, color = c.ink, fontFamily = InterFamily, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                        detail?.let { Text(it, color = c.inkSoft, fontFamily = InterFamily, fontSize = 13.sp) }
                    }
                }
            }
            JournalField(line, { line = it.take(60) }, "A line on the envelope (for me, in a year)", c.copy(paperInk = c.ink, paperInkSoft = c.inkSoft, paperRule = c.line), "journal_seal_line")
            if (waiting.isNotEmpty()) {
                JournalLabel("Waiting to be opened", c)
                WaitingList(waiting, today, c, onOpenSealed)
            }
            Spacer(Modifier.height(8.dp))
        }
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            JournalPill("Press the seal", c, "journal_seal_press", PillKind.GOLD, Icons.Outlined.Lock, enabled = until != null) {
                val date = until ?: return@JournalPill
                if (!animate) { onSeal(date, line.ifBlank { null }); return@JournalPill }
                scope.launch {
                    press.snapTo(1.5f)
                    press.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
                    onSeal(date, line.ifBlank { null })
                }
            }
        }
    }
    if (picking) {
        val zoneToday = today
        val state = rememberDatePickerState(
            initialSelectedDateMillis = today.plusMonths(3).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(zoneToday)
                override fun isSelectableYear(year: Int): Boolean = year >= zoneToday.year
            }
        )
        DatePickerDialog(
            onDismissRequest = { picking = false; if (picked == null) choice = SealWhen.YEAR },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { picked = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    picking = false
                    if (picked == null) choice = SealWhen.YEAR
                }) { Text("Choose") }
            },
            dismissButton = { TextButton(onClick = { picking = false; if (picked == null) choice = SealWhen.YEAR }) { Text("Cancel") } }
        ) { DatePicker(state) }
    }
}

/** An envelope with its flap and a wax seal; [press] scales the seal as it is pressed. */
@Composable
private fun Envelope(line: String?, c: JournalUi, press: Float) {
    Box(Modifier.fillMaxWidth().padding(top = 8.dp, start = 12.dp, end = 12.dp).aspectRatio(1.55f).rotate(-2f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().shadow(8.dp, RoundedCornerShape(6.dp))) {
            drawRect(JournalColors.Envelope)
            val flap = Path().apply { moveTo(0f, 0f); lineTo(size.width / 2, size.height * 0.55f); lineTo(size.width, 0f); close() }
            drawPath(flap, JournalColors.PaperEdge)
            drawLine(JournalColors.PaperShade, Offset(0f, size.height), Offset(size.width * 0.42f, size.height * 0.5f), 2f)
            drawLine(JournalColors.PaperShade, Offset(size.width, size.height), Offset(size.width * 0.58f, size.height * 0.5f), 2f)
        }
        WaxSeal(64.dp, Modifier.scale(press))
        line?.let {
            Text(
                it, color = JournalColors.InkSoft, fontFamily = CaveatFamily, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp, start = 20.dp, end = 20.dp).testTag("journal_envelope_line")
            )
        }
    }
}

@Composable
internal fun WaxSeal(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        val o = Offset(this.size.width / 2, this.size.height / 2)
        // A drip-edged blob, then the pressed ring and a leaf.
        val blob = Path().apply {
            (0..16).forEach { i ->
                val a = i * Math.PI.toFloat() * 2 / 16
                val rr = r * (if (i % 2 == 0) 1f else 0.9f)
                val p = o + Offset(kotlin.math.cos(a), kotlin.math.sin(a)) * rr
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(blob, JournalColors.Wax)
        drawCircle(JournalColors.WaxDeep, r * 0.68f, o, style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.08f))
        drawLine(JournalColors.WaxDeep, o + Offset(-r * 0.3f, r * 0.3f), o + Offset(r * 0.3f, -r * 0.3f), r * 0.1f)
        drawCircle(JournalColors.WaxDeep, r * 0.16f, o + Offset(r * 0.12f, -r * 0.12f))
    }
}

/** A sealed page, opened before its day: only the envelope and when it opens. */
@Composable
fun JournalSealedPage(entry: JournalEntry, today: LocalDate, dark: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = JournalColors.ui(dark)
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_sealed_page")) {
        JournalTopBar("A sealed page", c, onBack)
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            Envelope(entry.sealLine, c, 1f)
            Text("Sealed on ${entry.date.format(DayLong)}", color = c.ink, fontFamily = FrauncesFamily, fontSize = 20.sp, textAlign = TextAlign.Center)
            Text(
                "You can open it on ${entry.sealedUntil!!.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))}. We'll let you know.",
                color = c.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, textAlign = TextAlign.Center
            )
        }
    }
}
