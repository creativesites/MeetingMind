package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMChip
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** The three set-up steps on the first day. Each one can be skipped; each one calls back and does nothing else. */
data class FirstDayCallbacks(
    val onAddCourse: (name: String) -> Unit,
    val onUseCalendar: () -> Unit,
    val onAddByHand: () -> Unit,
    val onMakeLesson: (link: String) -> Unit,
    val onRecord: () -> Unit
)

/** Step 1 of 3: courses. Typing a name and tapping + creates the course, which then shows as a chip. */
@Composable
fun FirstDaySetup(
    courses: List<CourseRef>,
    calendarOn: Boolean,
    timetableCourses: Int,
    callbacks: FirstDayCallbacks,
    modifier: Modifier = Modifier
) {
    var courseName by rememberSaveable { mutableStateOf("") }
    var link by rememberSaveable { mutableStateOf("") }
    Column(modifier.fillMaxWidth(), verticalArrangement = spacedBy(MM.space.m)) {
        Column(verticalArrangement = spacedBy(MM.space.xs)) {
            Text("Set up your semester", style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.semantics { heading() })
            Text("Three steps, about two minutes. Skip any of them.", style = MM.type.secondary, color = MM.colors.inkSecondary)
        }

        // Step 1: courses.
        MMCard {
            StepTitle(1, "Your courses")
            Text("Type a course name or code", style = MM.type.secondary, color = MM.colors.inkSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = spacedBy(MM.space.s)) {
                OutlinedTextField(
                    value = courseName,
                    onValueChange = { courseName = it },
                    placeholder = { Text("e.g. BIOC 201 Biochemistry") },
                    singleLine = true,
                    shape = MM.radius.card,
                    modifier = Modifier.weight(1f).heightIn(min = MMSize.minTouch).semantics { contentDescription = "Course name or code" }
                )
                IconButton(
                    onClick = {
                        val name = courseName.trim()
                        if (name.isNotEmpty()) {
                            callbacks.onAddCourse(name)
                            courseName = ""
                        }
                    },
                    modifier = Modifier.size(MMSize.minTouch).clip(MM.radius.card).background(MM.colors.accent)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add course", tint = MM.colors.onAccent)
                }
            }
            if (courses.isNotEmpty()) {
                LazyRow(horizontalArrangement = spacedBy(MM.space.s)) {
                    items(courses, key = { it.id }) { c ->
                        Text(
                            c.code?.takeIf { it.isNotBlank() } ?: c.name,
                            style = MM.type.caption,
                            color = MM.colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(MM.radius.pill)
                                .background(MM.colors.accentWash)
                                .padding(horizontal = MM.space.m, vertical = MM.space.s)
                        )
                    }
                }
            }
        }

        // Step 2: class times.
        MMCard {
            StepTitle(2, "When your classes are")
            Text(
                "Then this home shows the next class with a Record button, and a short warm-up before it starts.",
                style = MM.type.secondary,
                color = MM.colors.inkSecondary
            )
            if (calendarOn || timetableCourses > 0) {
                Text(
                    buildString {
                        if (calendarOn) append("Calendar connected. ")
                        if (timetableCourses > 0) append("Class times set for $timetableCourses ${if (timetableCourses == 1) "course" else "courses"}.")
                    }.trim(),
                    style = MM.type.secondary,
                    color = MM.colors.success
                )
            }
            // Stacked and full width, so each label stays on one line at 360 dp.
            PrimaryButton(if (calendarOn) "Calendar on" else "Use my calendar", callbacks.onUseCalendar, Modifier.fillMaxWidth())
            SecondaryButton("Add by hand", callbacks.onAddByHand, Modifier.fillMaxWidth())
        }

        // Step 3: the first lecture.
        MMCard {
            StepTitle(3, "Your first lecture")
            Text("Record one in class, or try it now with any lecture video you like.", style = MM.type.secondary, color = MM.colors.inkSecondary)
            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                placeholder = { Text("youtube.com/watch?v=…") },
                singleLine = true,
                shape = MM.radius.card,
                modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch).semantics { contentDescription = "Video link" }
            )
            SecondaryButton("Make lesson", { callbacks.onMakeLesson(link.trim()) }, Modifier.fillMaxWidth(), enabled = link.isNotBlank())
            RecordButton(com.craftflowtechnologies.meetingmind.core.ui.EntryPoints.learnRecordLecture.label, callbacks.onRecord, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StepTitle(number: Int, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = spacedBy(MM.space.s)) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(MM.colors.accent),
            contentAlignment = Alignment.Center
        ) {
            Text("$number", style = MM.type.caption, color = MM.colors.onAccent)
        }
        Text(title, style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.semantics { heading() })
    }
}

/**
 * Add by hand: weekly class times for one course. Days are toggles (checked and named, not colour
 * alone); times are HH:MM. Saves through [onSave] and closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassTimesSheet(
    courses: List<CourseRef>,
    onSave: (courseId: String, slots: List<WeeklySlot>) -> Unit,
    onDismiss: () -> Unit
) {
    var courseId by rememberSaveable { mutableStateOf(courses.firstOrNull()?.id.orEmpty()) }
    var days by rememberSaveable { mutableStateOf(setOf<Int>()) }
    var start by rememberSaveable { mutableStateOf("09:00") }
    var end by rememberSaveable { mutableStateOf("10:00") }
    var place by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MM.colors.surface) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(bottom = MM.space.xl),
            verticalArrangement = spacedBy(MM.space.m)
        ) {
            Text("Add class times", style = MM.type.title, color = MM.colors.ink, modifier = Modifier.semantics { heading() })
            if (courses.isEmpty()) {
                Text("Add a course first, then its class times.", style = MM.type.secondary, color = MM.colors.inkSecondary)
                return@Column
            }
            Text("Course", style = MM.type.caption, color = MM.colors.inkSecondary)
            LazyRow(horizontalArrangement = spacedBy(MM.space.s)) {
                items(courses, key = { it.id }) { c ->
                    MMChip(c.code?.takeIf { it.isNotBlank() } ?: c.name, selected = c.id == courseId, onClick = { courseId = c.id })
                }
            }
            Text("Days", style = MM.type.caption, color = MM.colors.inkSecondary)
            LazyRow(horizontalArrangement = spacedBy(MM.space.s)) {
                items(dayNames.indices.toList()) { i ->
                    val iso = i + 1
                    MMChip(dayNames[i], selected = iso in days, onClick = { days = if (iso in days) days - iso else days + iso })
                }
            }
            Row(horizontalArrangement = spacedBy(MM.space.s)) {
                OutlinedTextField(
                    value = start, onValueChange = { start = it }, singleLine = true, shape = MM.radius.card,
                    label = { Text("Starts (HH:MM)") }, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = end, onValueChange = { end = it }, singleLine = true, shape = MM.radius.card,
                    label = { Text("Ends (HH:MM)") }, modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = place, onValueChange = { place = it }, singleLine = true, shape = MM.radius.card,
                label = { Text("Place (optional)") }, modifier = Modifier.fillMaxWidth()
            )
            error?.let { Text(it, style = MM.type.secondary, color = MM.colors.danger) }
            PrimaryButton(
                "Save class times",
                {
                    val s = parseMinutes(start)
                    val e = parseMinutes(end)
                    val slots = days.sorted().map { WeeklySlot(day = it, startMinute = s ?: -1, endMinute = e ?: -1, place = place.trim()) }
                    when {
                        days.isEmpty() -> error = "Pick at least one day."
                        s == null || e == null -> error = "Use times like 09:00 and 10:30."
                        slots.any { !it.isValid } -> error = "The class must end after it starts."
                        else -> {
                            onSave(courseId, slots)
                            onDismiss()
                        }
                    }
                },
                Modifier.fillMaxWidth()
            )
        }
    }
}

/** "09:30" to minutes from midnight; null when it is not a clock time. */
internal fun parseMinutes(text: String): Int? {
    val m = Regex("^\\s*(\\d{1,2}):(\\d{2})\\s*$").matchEntire(text) ?: return null
    val h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    if (h !in 0..23 || min !in 0..59) return null
    return h * 60 + min
}
