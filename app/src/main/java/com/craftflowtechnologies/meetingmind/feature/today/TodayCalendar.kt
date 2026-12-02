package com.craftflowtechnologies.meetingmind.feature.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineDays
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineItem
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineLayer
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import java.util.Date

/**
 * The calendar in five views (Agenda, Day, Week, Month, Timeline), shared by the Today and Horizon homes:
 * the period row, the view chips, the week strip and the chosen view, as items of the home's list.
 */
internal class CalendarSection(
    val view: CalendarView,
    val items: List<TimelineItem>,
    val selectedDay: Long,
    val activity: Map<Int, List<TimelineLayer>>,
    val riverPage: TimelinePage,
    val now: Long,
    /** Timeline cards already animated in, so scrolling back past them doesn't replay it. */
    val revealed: HashSet<String>,
    val accent: Color,
    val onShift: (Int) -> Unit,
    val onToday: () -> Unit,
    val onJump: () -> Unit,
    val onLayers: () -> Unit,
    val onView: (CalendarView) -> Unit,
    val onSelect: (Long) -> Unit,
    val onOpen: (TimelineItem) -> Unit,
    val onQuick: (TimelineItem) -> Unit,
    val onPlan: (Long) -> Unit,
    val onMore: () -> Unit,
    val topPadding: androidx.compose.ui.unit.Dp = 24.dp
)

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.calendarSection(c: CalendarSection) {
    item(key = "controls") {
        Column(Modifier.padding(top = c.topPadding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { c.onShift(-1) }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Earlier", tint = Ink) }
                Text(
                    java.text.SimpleDateFormat(if (c.view == CalendarView.DAY) "EEEE d MMMM" else "MMMM yyyy", java.util.Locale.getDefault()).format(Date(c.selectedDay)),
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold, fontFamily = OutfitFamily, color = Ink,
                    modifier = Modifier.weight(1f).clickable(onClick = c.onJump).testTag("today_period")
                )
                if (TimelineDays.key(c.selectedDay) != TimelineDays.key(System.currentTimeMillis())) {
                    TextButton(onClick = c.onToday) { Text("Today", color = c.accent) }
                }
                IconButton(onClick = { c.onShift(1) }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Later", tint = Ink) }
                IconButton(onClick = c.onLayers, modifier = Modifier.testTag("today_layers")) { Icon(Icons.Filled.Layers, contentDescription = "What shows", tint = Ink) }
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("view_chips")) {
                items(CalendarView.entries) { v ->
                    val on = v == c.view
                    Surface(onClick = { c.onView(v) }, shape = CircleShape, color = if (on) Ink else SurfaceBase, border = if (on) null else BorderStroke(1.dp, Line),
                        modifier = Modifier.testTag("view_${v.name.lowercase()}")) {
                        Text(v.label, color = if (on) OnInk else Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                }
            }
            if (c.view == CalendarView.AGENDA || c.view == CalendarView.DAY || c.view == CalendarView.WEEK) {
                WeekStrip(c.selectedDay, c.activity, c.accent, onSelect = c.onSelect, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp))
            } else Spacer(Modifier.height(12.dp))
        }
    }

    when (c.view) {
        CalendarView.AGENDA -> item(key = "agenda") { AgendaView(c.items, c.selectedDay, c.onOpen, c.onQuick, onPlan = c.onPlan) }
        CalendarView.DAY -> item(key = "day") { DayView(c.items, c.selectedDay, c.onOpen, c.onQuick, onPlan = c.onPlan) }
        CalendarView.WEEK -> item(key = "week") {
            WeekView(c.items, TimelineDays.startOfWeek(c.selectedDay), onDay = { c.onSelect(it); c.onView(CalendarView.DAY) }, onOpen = c.onOpen)
        }
        CalendarView.MONTH -> {
            item(key = "month") {
                MonthView(c.items, TimelineDays.startOfWeek(TimelineDays.startOfMonth(c.selectedDay)), c.selectedDay, c.selectedDay) { c.onSelect(it) }
            }
            val dayItems = c.items.filter { it.dayKey == TimelineDays.key(c.selectedDay) }
            item(key = "month-day") {
                Text(java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.getDefault()).format(Date(c.selectedDay)),
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp))
            }
            if (dayItems.isEmpty()) item(key = "month-empty") { Text("Nothing on this day.", color = InkMuted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp)) }
            items(dayItems.distinctBy { it.id }, key = { "m-" + it.id }) { TimelineCard(it, c.onOpen, c.onQuick, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
        }
        CalendarView.RIVER -> {
            // Newest first, grouped by month, with big picture cards, a page at a time.
            val river = TimelinePaging.riverItems(c.items, c.now)
            val byMonth = TimelinePaging.visible(river, c.riverPage).withIndex()
                .groupBy { java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.getDefault()).format(Date(it.value.start)) }
            byMonth.forEach { (month, list) ->
                stickyHeader(key = "h-$month") {
                    Text(month, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = OutfitFamily, color = Ink,
                        modifier = Modifier.fillMaxWidth().background(SurfaceBase.copy(alpha = 0.96f)).padding(horizontal = 16.dp, vertical = 8.dp))
                }
                items(list, key = { "r-" + it.value.id }) { (index, item) ->
                    val animateIn = remember(item.id) { index >= c.riverPage.revealFrom && c.revealed.add(item.id) }
                    TimelineCard(item, c.onOpen, c.onQuick,
                        Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem().revealIn(animateIn, index - c.riverPage.revealFrom),
                        height = if (item.coverPath != null) 190.dp else 132.dp, showDate = true)
                }
            }
            if (c.riverPage.loading) items(2, key = { "river-skeleton-$it" }) { TimelineSkeleton(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem()) }
            item(key = "river-more") {
                TimelineFooter(
                    page = c.riverPage,
                    hasMore = TimelinePaging.hasMore(river.size, c.riverPage),
                    empty = river.isEmpty(),
                    onMore = c.onMore,
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}
