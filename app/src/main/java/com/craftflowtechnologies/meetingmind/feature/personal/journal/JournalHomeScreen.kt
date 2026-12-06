package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * The journal's home: today's page (speak it or write it), the month in mood ink, a page from this
 * day in an earlier year, the latest pages, and Ask. Stateless, so it is screenshot-tested.
 */
@Composable
fun JournalHomeScreen(
    entries: List<JournalEntry>,
    today: LocalDate,
    month: YearMonth,
    selectedDay: LocalDate?,
    askOn: Boolean,
    dark: Boolean,
    onBack: () -> Unit,
    onSpeak: () -> Unit,
    onWrite: () -> Unit,
    onOpen: (String) -> Unit,
    onBook: () -> Unit,
    onAsk: () -> Unit,
    onHelpers: () -> Unit,
    onMonth: (YearMonth) -> Unit,
    onSelectDay: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = JournalColors.ui(dark)
    val todays = entries.filter { it.date == today }
    val onThisDay = JournalEntries.onThisDay(entries, today).firstOrNull()
    val ink = JournalEntries.monthInk(entries, month)
    LazyColumn(
        modifier.fillMaxSize().background(c.desk).statusBarsPadding().testTag("journal_home"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "bar") {
            JournalTopBar("Your journal", c, onBack) {
                JournalIconAction(Icons.Outlined.MenuBook, "All pages", c, "journal_open_book", onBook)
                JournalIconAction(Icons.Outlined.Tune, "Journal helpers", c, "journal_open_helpers", onHelpers)
                com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL, tint = c.ink)
            }
        }
        item(key = "today") { TodayPage(today, todays, JournalEntries.weekLine(entries, today), c, onSpeak, onWrite, onOpen) }
        item(key = "calendar") {
            MonthCard(month, today, ink, selectedDay, c, onMonth, onSelectDay)
        }
        selectedDay?.let { day ->
            val those = entries.filter { it.date == day }
            item(key = "picked_label") { JournalLabel(day.format(DayLong), c, Modifier.padding(horizontal = 20.dp)) }
            if (those.isEmpty()) item(key = "picked_none") {
                Text("No page that day.", color = c.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
            }
            items(those, key = { "picked_${it.id}" }) { e -> EntryCard(e, c, { onOpen(e.id) }, Modifier.padding(horizontal = 16.dp)) }
        }
        onThisDay?.let { e ->
            item(key = "otd") { OnThisDay(e, today, c) { onOpen(e.id) } }
        }
        val recent = entries.filter { it.date != today }.take(5)
        if (recent.isNotEmpty()) {
            item(key = "recent_label") {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    JournalLabel("Recent pages", c, Modifier.weight(1f))
                    JournalPill("All pages", c, "journal_all_pages", onClick = onBook)
                }
            }
            items(recent, key = { "recent_${it.id}" }) { e -> EntryCard(e, c, { onOpen(e.id) }, Modifier.padding(horizontal = 16.dp)) }
        }
        if (askOn) item(key = "ask") { AskBar(c, onAsk) }
    }
}

/** Today's page on the desk: the date, the day's question in pencil, and Speak it / Write. */
@Composable
private fun TodayPage(
    today: LocalDate, todays: List<JournalEntry>, weekLine: String?, c: JournalUi,
    onSpeak: () -> Unit, onWrite: () -> Unit, onOpen: (String) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(IntrinsicSize.Min).clip(shape).background(c.paper).testTag("journal_today")) {
        Box(Modifier.width(18.dp).fillMaxHeight().background(Brush.verticalGradient(listOf(JournalColors.CoverTop, JournalColors.CoverBottom))))
        Column(
            Modifier.weight(1f).drawBehind {
                // Ruled lines, as on the paper in the book.
                var y = 52.dp.toPx(); val step = 28.dp.toPx()
                while (y < size.height) { drawLine(c.paperRule, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += step }
            }.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(today.format(DayLong), color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 19.sp, modifier = Modifier.weight(1f))
                weekLine?.let { Text(it, color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 11.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(120.dp)) }
            }
            if (todays.isEmpty()) {
                Text(JournalPrompts.forDay(today), color = JournalColors.Pencil.takeUnless { c.isDark } ?: c.paperInkSoft, fontFamily = CaveatFamily, fontSize = 26.sp, lineHeight = 28.sp)
            } else {
                todays.take(2).forEach { e ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Open today's page") { onOpen(e.id) }
                            .testTag("journal_today_page_${e.id}").padding(vertical = 4.dp)
                    ) {
                        Text(e.title, color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 17.sp)
                        Text(if (e.writing) "Zuri is writing this page…" else e.excerpt(140), color = if (e.writing) c.accent else c.paperInkSoft, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                JournalPill(if (todays.isEmpty()) "Speak it" else "Speak more", c, "journal_speak", PillKind.GOLD, Icons.Outlined.Mic, onClick = onSpeak)
                JournalPill("Write", c.copy(ink = c.paperInk, line = c.paperRule.copy(alpha = 0.6f)), "journal_write", PillKind.QUIET, Icons.Outlined.Edit, onClick = onWrite)
            }
        }
    }
}

/** The month as a calendar: each day with a page carries a dot in its mood's ink. */
@Composable
private fun MonthCard(
    month: YearMonth, today: LocalDate, ink: Map<Int, JournalMood?>, selected: LocalDate?, c: JournalUi,
    onMonth: (YearMonth) -> Unit, onSelect: (LocalDate?) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape).background(c.card).padding(12.dp).testTag("journal_calendar")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonth(month.minusMonths(1)) }, modifier = Modifier.size(48.dp).testTag("journal_month_prev")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = c.inkSoft)
            }
            val label = month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + if (month.year != today.year) " ${month.year}" else ""
            Text(label, color = c.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text(
                "${ink.size} ${if (ink.size == 1) "day" else "days"}", color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.sp
            )
            IconButton(
                onClick = { onMonth(month.plusMonths(1)) }, enabled = month < YearMonth.from(today),
                modifier = Modifier.size(48.dp).testTag("journal_month_next")
            ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = if (month < YearMonth.from(today)) c.inkSoft else c.line) }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Text(d, color = c.inkSoft, fontFamily = InterFamily, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        val lead = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
        val days = month.lengthOfMonth()
        val cells = lead + days
        (0 until (cells + 6) / 7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { col ->
                    val n = week * 7 + col - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (n in 1..days) {
                            val date = month.atDay(n)
                            val has = ink.containsKey(n)
                            val isToday = date == today
                            val isPicked = date == selected
                            val future = date.isAfter(today)
                            val desc = buildString {
                                append(date.format(DayLong))
                                if (has) append(", a page") else append(", no page")
                                ink[n]?.let { append(", ").append(it.label) }
                            }
                            Column(
                                Modifier.size(44.dp).clip(CircleShape)
                                    .background(if (isPicked) c.accentSoft else c.card)
                                    .then(if (isToday) Modifier.border(1.5.dp, c.accent, CircleShape) else Modifier)
                                    .selectable(selected = isPicked, enabled = !future, role = Role.Button) { onSelect(if (isPicked) null else date) }
                                    .semantics { contentDescription = desc }
                                    .testTag("journal_day_$n"),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                            ) {
                                Text("$n", color = if (future) c.line else c.ink, fontFamily = InterFamily, fontSize = 13.5.sp, fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal)
                                Box(Modifier.padding(top = 2.dp).size(6.dp).clip(CircleShape).background(if (has) JournalColors.moodInk(ink[n]?.name, c.isDark) else c.card))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnThisDay(e: JournalEntry, today: LocalDate, c: JournalUi, onOpen: () -> Unit) {
    val years = today.year - e.date.year
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card)
            .clickable(role = Role.Button, onClickLabel = "Open the page", onClick = onOpen).testTag("journal_on_this_day").padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        JournalLabel("On this day, ${e.date.year} · ${if (years == 1) "a year ago" else "$years years ago"}", c)
        Text("“${e.excerpt(180)}”", color = c.ink, fontFamily = FrauncesFamily, fontSize = 16.sp, lineHeight = 23.sp)
    }
}

@Composable
private fun AskBar(c: JournalUi, onAsk: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(28.dp)).background(c.card)
            .border(1.dp, c.line, RoundedCornerShape(28.dp)).clickable(role = Role.Button, onClick = onAsk).testTag("journal_ask_bar")
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
        Text("Ask your journal…", color = c.inkSoft, fontFamily = InterFamily, fontSize = 15.sp)
    }
}
