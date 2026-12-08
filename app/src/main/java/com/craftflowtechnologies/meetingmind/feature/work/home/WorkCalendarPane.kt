package com.craftflowtechnologies.meetingmind.feature.work.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.ui.mm.ListRow
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** The day's heading on the calendar tab: "Today", "Tomorrow", or "Wed 9 Dec". */
internal fun agendaDayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
}

/** One meeting's line on the calendar tab: its time (or "All day") and place, joined with a dot. */
internal fun agendaEventLine(e: CalendarEvent, timeFormat: DateFormat): String {
    val time = if (e.allDay) "All day" else "${timeFormat.format(Date(e.begin))} to ${timeFormat.format(Date(e.end))}"
    return listOfNotNull(time, e.location?.takeIf { it.isNotBlank() }).joinToString(" · ")
}

/**
 * The Calendar tab in Work: the next seven days of meetings, grouped by day, with "Book a meeting" to the scheduler.
 * Without calendar access it says so and points to Work settings, rather than showing an empty list.
 */
@Composable
internal fun WorkCalendarPane(
    week: List<AgendaDay>,
    granted: Boolean,
    nowMs: Long,
    onBook: () -> Unit,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault()
) {
    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    LazyColumn(
        modifier.fillMaxSize().testTag("work_calendar_list"),
        contentPadding = PaddingValues(horizontal = MM.space.l, vertical = MM.space.s),
        verticalArrangement = Arrangement.spacedBy(MM.space.l)
    ) {
        item(key = "book") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Next 7 days", style = MM.type.title, color = MM.colors.ink)
                    Text(
                        "Invites go out from your own calendar.", style = MM.type.caption, color = MM.colors.inkSecondary,
                        modifier = Modifier.padding(top = MM.space.xs)
                    )
                }
                PrimaryButton("Book a meeting", onBook, Modifier.testTag("work_calendar_book"), leadingIcon = Icons.Rounded.Add)
            }
        }
        when {
            !granted -> item(key = "off") {
                MMCard {
                    Text(
                        "Calendar access is off. Turn it on in Work settings to see your meetings here.",
                        style = MM.type.secondary, color = MM.colors.inkSecondary
                    )
                }
            }
            week.isEmpty() -> item(key = "empty") {
                MMCard {
                    Text("Nothing booked for the next 7 days.", style = MM.type.secondary, color = MM.colors.inkSecondary)
                }
            }
            else -> items(week, key = { it.date.toString() }) { day ->
                Column {
                    SectionHeader(agendaDayLabel(day.date, today), count = day.events.size)
                    MMCard(contentPadding = MM.space.s) {
                        day.events.forEach { e ->
                            ListRow(
                                e.title.ifBlank { "Untitled" },
                                subtitle = agendaEventLine(e, timeFormat),
                                modifier = Modifier.padding(horizontal = MM.space.s).testTag("work_calendar_event_${e.key}")
                            )
                        }
                    }
                }
            }
        }
    }
}
