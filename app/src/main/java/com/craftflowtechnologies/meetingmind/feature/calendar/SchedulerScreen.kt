package com.craftflowtechnologies.meetingmind.feature.calendar

import android.Manifest
import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarWriter
import com.craftflowtechnologies.meetingmind.core.calendar.Slot
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.ScreenHeader
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.SchedulerPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val FIRST_HOUR = 9
private const val LAST_HOUR = 17
private val HourHeight = 42.dp
private val TimelineHeight = 380.dp
private val DurationChoices = listOf(15, 30, 45, 60)

/**
 * The Scheduler, reached from Work (and from a project). Design: design/work-agents/Scheduler.dc.html.
 * The person says what to book; the screen finds times in their own week, drafts the agenda from the
 * project's open items, and writes the meeting to their calendar when they tap Book it.
 */
@Composable
fun SchedulerScreen(
    projectId: String?,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val vm: SchedulerViewModel = viewModel(key = "scheduler-${projectId.orEmpty()}", factory = SchedulerViewModel.factory(app, projectId))
    val s by vm.state.collectAsState()

    val readLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.reloadWeek()
    }
    val writeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.book() else vm.showMessage("Calendar writing is off. Allow it to book meetings from here.")
    }

    if (com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable()) {
        com.craftflowtechnologies.meetingmind.feature.work.room.SchedulePage(
            s,
            com.craftflowtechnologies.meetingmind.feature.work.room.ScheduleActions(
                back = onNavigateBack, request = vm::setRequest, person = vm::togglePerson, project = vm::selectProject,
                duration = vm::setDuration, day = vm::selectDay,
                pick = { at -> s.slots.firstOrNull { it.startMs == at }?.let(vm::pick) },
                book = {
                    if (CalendarWriter(app).hasPermission()) vm.book()
                    else writeLauncher.launch(Manifest.permission.WRITE_CALENDAR)
                },
                undo = vm::undo, allow = { readLauncher.launch(Manifest.permission.READ_CALENDAR) },
                record = vm::setRecordWhenStarts, brief = vm::setBriefBefore, agenda = vm::setSendAgenda
            )
        )
        return
    }
    Scaffold(containerColor = MM.colors.background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .testTag("scheduler")
        ) {
            ScreenHeader(
                title = "Calendar",
                modifier = Modifier.padding(horizontal = MM.space.s),
                leading = { IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MM.colors.ink) } },
                actions = { Text(s.monthName, style = MM.type.bodyStrong, color = MM.colors.accent) }
            )

            WeekStrip(s, onPick = { vm.selectDay(it) }, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))

            DayTimeline(s, modifier = Modifier.padding(horizontal = 18.dp))

            Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!s.canReadCalendar) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Your events are hidden, so these times may clash. Allow calendar reading to check.",
                            style = MM.type.caption, color = MM.colors.inkSecondary, modifier = Modifier.weight(1f)
                        )
                        PrimaryButton("Allow", onClick = { readLauncher.launch(Manifest.permission.READ_CALENDAR) })
                    }
                }

                PromptCard(request = s.request, onChange = vm::setRequest, enabled = s.booked == null)

                ChoiceRow(label = "Who") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(s.people, key = { it.id }) { p ->
                            FilterChip(
                                selected = p.id in s.selectedPeople,
                                onClick = { vm.togglePerson(p.id) },
                                label = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
                if (s.people.isEmpty()) {
                    Text("People you've met in your notes appear here to invite.", style = MM.type.caption, color = MM.colors.inkMuted)
                }

                ChoiceRow(label = "Agenda from") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "none") {
                            FilterChip(selected = s.projectId == null, onClick = { vm.selectProject(null) }, label = { Text("No project") })
                        }
                        items(s.projects, key = { it.id }) { p ->
                            FilterChip(selected = s.projectId == p.id, onClick = { vm.selectProject(p.id) }, label = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                        }
                    }
                }

                ChoiceRow(label = "How long") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DurationChoices.forEach { m ->
                            FilterChip(selected = s.durationMin == m, onClick = { vm.setDuration(m) }, label = { Text("$m min") })
                        }
                    }
                }

                if (s.booked == null) {
                    Text("TIMES THAT WORK", style = MM.type.overline, color = MM.colors.inkSecondary)
                    if (s.slots.isEmpty()) {
                        Text(
                            "No free time in the next week at this length. Try a shorter meeting.",
                            style = MM.type.body, color = MM.colors.inkSecondary
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            s.slots.forEach { slot -> SlotRow(slot, picked = slot.startMs == s.pickedStart, onClick = { vm.pick(slot) }) }
                        }
                    }
                }

                val picked = s.pickedStart?.let { start -> s.slots.firstOrNull { it.startMs == start } }
                if (picked != null && s.booked == null) {
                    DraftCard(
                        s = s,
                        slot = picked,
                        onRecord = { vm.setRecordWhenStarts(it) },
                        onBrief = { vm.setBriefBefore(it) },
                        onAgenda = { vm.setSendAgenda(it) },
                        onBook = {
                            if (CalendarWriter(app).hasPermission()) vm.book()
                            else writeLauncher.launch(Manifest.permission.WRITE_CALENDAR)
                        },
                    )
                }

                s.booked?.let { BookedCard(it, s, onUndo = { vm.undo() }) }

                s.message?.let { msg ->
                    Text(
                        msg, style = MM.type.caption, color = MM.colors.danger,
                        modifier = Modifier.fillMaxWidth().clickable { vm.dismissMessage() }
                    )
                }

                Text(
                    "Booked through the calendar already on your phone (Google, Samsung, Outlook), so invites come from you. No extra account.",
                    style = MM.type.caption, color = MM.colors.inkMuted
                )
            }
        }
    }
}

@Composable
private fun WeekStrip(s: SchedulerState, onPick: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val dayName = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        s.week.forEach { d ->
            val selected = d.date == s.selectedDay
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                    .background(if (selected) SchedulerPalette.PromptCard else MM.colors.surfaceSunk)
                    .clickable { onPick(d.date) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    d.date.format(dayName).take(3), style = MM.type.caption,
                    color = (if (selected) SchedulerPalette.OnDark else MM.colors.inkSecondary)
                )
                Text(
                    d.date.dayOfMonth.toString(), style = MM.type.bodyStrong,
                    color = if (selected) SchedulerPalette.OnDark else MM.colors.ink
                )
                Text(
                    "•".repeat(minOf(d.eventCount, 4)).ifEmpty { " " }, style = MM.type.caption,
                    color = if (selected) SchedulerPalette.Amber else MM.colors.accent
                )
            }
        }
    }
}

@Composable
private fun DayTimeline(s: SchedulerState, modifier: Modifier = Modifier) {
    val zone = ZoneId.systemDefault()
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    val hours = (FIRST_HOUR..LAST_HOUR).toList()
    fun topOf(hourFraction: Float): Dp = HourHeight * (hourFraction - FIRST_HOUR) + 4.dp
    fun hourOf(ms: Long): Float = Instant.ofEpochMilli(ms).atZone(zone).let { it.hour + it.minute / 60f }

    val pickedHour = s.pickedStart?.takeIf { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() == s.selectedDay }?.let { hourOf(it) }

    Box(
        modifier.fillMaxWidth().height(TimelineHeight).clip(RoundedCornerShape(22.dp)).background(MM.colors.surfaceSunk)
    ) {
        hours.forEach { h ->
            Box(Modifier.offset(y = topOf(h.toFloat())).fillMaxWidth().height(1.dp).background(MM.colors.lineSoft))
            Text(
                "$h:00", style = MM.type.caption, color = MM.colors.inkMuted,
                modifier = Modifier.offset(x = 10.dp, y = topOf(h.toFloat()) + 3.dp)
            )
        }
        s.dayEvents.filter { hourOf(it.end) > FIRST_HOUR && hourOf(it.begin) < LAST_HOUR }.forEach { e ->
            val start = maxOf(hourOf(e.begin), FIRST_HOUR.toFloat())
            val end = minOf(hourOf(e.end), LAST_HOUR.toFloat())
            TimelineBlock(
                title = e.title.ifBlank { "Busy" },
                meta = "${timeFmt.format(Instant.ofEpochMilli(e.begin).atZone(zone))} · ${e.calendarName.orEmpty()}".trimEnd(' ', '·'),
                top = topOf(start), height = HourHeight * (end - start) - 4.dp,
                bg = SchedulerPalette.BlockWash, fg = SchedulerPalette.BlockInk, border = null,
            )
        }
        if (pickedHour != null && s.pickedStart != null) {
            val durationH = s.durationMin / 60f
            PulsingPick(
                title = s.title,
                meta = "${timeFmt.format(Instant.ofEpochMilli(s.pickedStart).atZone(zone))} · ${s.durationMin} min",
                top = topOf(pickedHour), height = HourHeight * durationH - 4.dp,
            )
        }
    }
}

@Composable
private fun TimelineBlock(title: String, meta: String, top: Dp, height: Dp, bg: Color, fg: Color, border: BorderStroke?) {
    Column(
        Modifier.offset(x = 50.dp, y = top).padding(end = 12.dp).fillMaxWidth().height(height.coerceAtLeast(28.dp))
            .clip(RoundedCornerShape(12.dp)).background(bg)
            .let { if (border != null) it.border(border, RoundedCornerShape(12.dp)) else it }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = MM.type.bodyStrong, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(meta, style = MM.type.caption, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PulsingPick(title: String, meta: String, top: Dp, height: Dp) {
    val transition = rememberInfiniteTransition(label = "pick")
    val spread by transition.animateFloat(
        initialValue = 0f, targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "spread"
    )
    val alpha by transition.animateFloat(
        initialValue = 0.55f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "alpha"
    )
    Column(
        Modifier.offset(x = 50.dp, y = top).padding(end = 12.dp).fillMaxWidth().height(height.coerceAtLeast(36.dp))
            .drawBehind {
                // The amber ring that pulses out from the picked slot (box-shadow in the design).
                val s = spread.dp.toPx()
                drawRoundRect(
                    color = SchedulerPalette.Amber.copy(alpha = alpha),
                    topLeft = Offset(-s, -s),
                    size = Size(size.width + 2 * s, size.height + 2 * s),
                    cornerRadius = CornerRadius(12.dp.toPx() + s),
                )
            }
            .clip(RoundedCornerShape(12.dp)).background(SchedulerPalette.Amber)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = MM.type.bodyStrong, color = SchedulerPalette.AmberInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(meta, style = MM.type.caption, color = SchedulerPalette.AmberInk, maxLines = 1)
    }
}

@Composable
private fun PromptCard(request: String, onChange: (String) -> Unit, enabled: Boolean) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(SchedulerPalette.PromptCard).padding(12.dp, 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(
                Brush.radialGradient(listOf(SchedulerPalette.AmberOrbLight, SchedulerPalette.Amber, SchedulerPalette.AmberOrbDark))
            )
        )
        BasicTextField(
            value = request,
            onValueChange = onChange,
            enabled = enabled,
            textStyle = TextStyle(color = SchedulerPalette.OnDark, fontSize = 14.5.sp, lineHeight = 20.sp),
            cursorBrush = SolidColor(SchedulerPalette.Amber),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            decorationBox = { inner ->
                if (request.isEmpty()) {
                    Text(
                        "Say what to book, e.g. “Design sync with Thandi this week, 30 minutes”",
                        style = TextStyle(fontSize = 14.5.sp, lineHeight = 20.sp), color = Color.White.copy(alpha = 0.55f)
                    )
                }
                inner()
            }
        )
    }
}

@Composable
private fun ChoiceRow(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label.uppercase(), style = MM.type.overline, color = MM.colors.inkSecondary)
        content()
    }
}

@Composable
private fun SlotRow(slot: Slot, picked: Boolean, onClick: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val whenFmt = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault())
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (picked) SchedulerPalette.AmberWash else MM.colors.surface)
            .border(if (picked) 2.dp else 1.dp, if (picked) SchedulerPalette.Amber else MM.colors.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            Instant.ofEpochMilli(slot.startMs).atZone(zone).format(whenFmt),
            style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.width(104.dp)
        )
        Text(slot.reason, style = MM.type.caption, color = MM.colors.inkSecondary, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DraftCard(
    s: SchedulerState,
    slot: Slot,
    onRecord: (Boolean) -> Unit,
    onBrief: (Boolean) -> Unit,
    onAgenda: (Boolean) -> Unit,
    onBook: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val whenFmt = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault())
    val invitees = s.people.filter { it.id in s.selectedPeople }
    val projectName = s.projects.firstOrNull { it.id == s.projectId }?.name
    Column(
        Modifier.fillMaxWidth().border(1.dp, MM.colors.line, RoundedCornerShape(22.dp)).padding(16.dp)
            .testTag("scheduler_draft"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("${s.title} · ${Instant.ofEpochMilli(slot.startMs).atZone(zone).format(whenFmt)}", style = MM.type.title, color = MM.colors.ink)
        Text(
            listOfNotNull("${s.durationMin} min", invitees.joinToString { it.name }.ifEmpty { null }, projectName).joinToString(" · "),
            style = MM.type.caption, color = MM.colors.inkSecondary
        )
        Text("AGENDA · FROM ${(projectName ?: "NOTHING YET").uppercase()}", style = MM.type.overline, color = MM.colors.accent)
        if (s.agenda.isEmpty) {
            Text(
                if (s.projectId == null) "Pick a project above and its open questions, risks and overdue tasks become the agenda."
                else "Nothing open in $projectName yet.",
                style = MM.type.body, color = MM.colors.inkSecondary
            )
        } else {
            Text(s.agenda.numbered(), style = MM.type.body, color = MM.colors.ink)
        }

        ToggleRow("Record when it starts", s.recordWhenStarts, onRecord)
        ToggleRow("Brief me 10 minutes before", s.briefBefore, onBrief)
        ToggleRow(
            if (invitees.isEmpty()) "Send the agenda (no one invited)" else "Send ${invitees.first().name.substringBefore(' ')} the agenda",
            s.sendAgenda, onAgenda
        )
        Text(
            "Recording and the brief don't start from a booked meeting yet. Your choice is saved.",
            style = MM.type.caption, color = MM.colors.inkMuted
        )

        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp))
                .background(SchedulerPalette.PromptCard).clickable(onClick = onBook),
            contentAlignment = Alignment.Center
        ) {
            Text("Book it", style = MM.type.bodyStrong, color = SchedulerPalette.OnDark)
        }
    }
}

@Composable
private fun ToggleRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MM.type.body, color = MM.colors.ink, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
private fun BookedCard(b: BookedMeeting, s: SchedulerState, onUndo: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val whenFmt = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault())
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(SchedulerPalette.BookedWash).padding(16.dp)
            .testTag("scheduler_booked"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Booked for ${Instant.ofEpochMilli(b.startMs).atZone(zone).format(whenFmt)}", style = MM.type.title, color = SchedulerPalette.BookedInk)
        val invite = if (b.invitedCount > 0) "Your calendar sent ${b.invitedCount} invite${if (b.invitedCount == 1) "" else "s"} with the agenda."
        else "It's in your calendar. No one was invited."
        Text(
            "$invite I'll brief you 10 minutes before and start recording when you join.",
            style = MM.type.body, color = SchedulerPalette.BookedBody
        )
        if (b.withoutEmail.isNotEmpty()) {
            Text(
                "${b.withoutEmail.joinToString()} has no email on this phone, so they won't get an invite.",
                style = MM.type.caption, color = SchedulerPalette.BookedBody
            )
        }
        Box(
            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(SchedulerPalette.OnDark)
                .border(1.dp, SchedulerPalette.BookedBorder, RoundedCornerShape(22.dp))
                .clickable(onClick = onUndo).padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) { Text("Undo", style = MM.type.bodyStrong, color = MM.colors.ink) }
    }
}
