package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.HeroCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.HomeScaffold
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.ui.theme.LearningReadingFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.StudyFixedColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What the Learn home can do. The host wires each one to Learning, the recorder, the importer or YouTube. */
data class MainHomeCallbacks(
    val onAsk: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onRecordThisClass: (courseId: String) -> Unit = {},
    val onRecord: () -> Unit = {},
    val onVideoLink: () -> Unit = {},
    val onSlides: () -> Unit = {},
    val onBoard: () -> Unit = {},
    val onStartRound: () -> Unit = {},
    val onOpenLesson: (noteId: String) -> Unit = {},
    val onOpenNote: (noteId: String) -> Unit = {},
    val onOpenLecture: (ClassLecture) -> Unit = {},
    val onOpenCourse: (courseId: String) -> Unit = {},
    /** The Learning tab: the sky, every lecture. */
    val onOpenLearning: () -> Unit = {},
    /** Opens the add-by-hand class times sheet. */
    val onEditTimetable: () -> Unit = {},
    /** Begin the first step of tonight's path. */
    val onBegin: (PathStep) -> Unit = {},
    val onJustFiveMinutes: () -> Unit = {}
)

/**
 * The Learn home style. Draws one of three layouts from [state] (morning, evening, first day); the
 * first-day set-up is passed in as [setup] so the host can give it its own state and sheets.
 */
@Composable
fun MainHomeScreen(
    state: MainHomeState?,
    callbacks: MainHomeCallbacks,
    modifier: Modifier = Modifier,
    setup: @Composable () -> Unit = {},
    phoneAiGuide: @Composable () -> Unit = {}
) {
    if (state == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MM.colors.accent)
        }
        return
    }
    HomeScaffold(
        modifier = modifier.fillMaxSize().background(MM.colors.background),
        header = {
            Column(verticalArrangement = spacedBy(MM.space.s)) {
                Header(state.dayLine, state.greeting, callbacks)
                phoneAiGuide()
            }
        },
        sections = {
            when (state.mode) {
                MainHomeMode.MORNING -> state.morning?.let { morning(it, state, callbacks) }
                MainHomeMode.EVENING -> state.evening?.let { evening(it, state, callbacks) }
                MainHomeMode.FIRST_DAY -> firstDay(state.firstDay, callbacks, setup)
            }
            item(key = "zuri") { ZuriLine(state.companionLine) }
        }
    )
}

@Composable
private fun Header(dayLine: String, greeting: String, callbacks: MainHomeCallbacks) {
    Row(Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch), verticalAlignment = Alignment.CenterVertically) {
        AppMenuButton(focus = NotebookSpace.LEARNING)
        Column(Modifier.weight(1f).padding(horizontal = MM.space.s)) {
            Text(dayLine, style = MM.type.caption, color = MM.colors.inkSecondary)
            Text(greeting, style = serifDisplay(), color = MM.colors.ink, modifier = Modifier.semantics { heading() })
        }
        IconButton(onClick = callbacks.onAsk, modifier = Modifier.semantics { contentDescription = "Ask your lectures" }) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MM.colors.ink)
        }
    }
}

// ───────────────────────────── Morning ─────────────────────────────

private fun androidx.compose.foundation.lazy.LazyListScope.morning(
    m: MorningContent,
    state: MainHomeState,
    cb: MainHomeCallbacks
) {
    item(key = "classes") { TodayClasses(m, cb) }
    m.warmUp?.let { warm -> item(key = "warmup") { WarmUpCard(warm) } }
    item(key = "tiles") {
        Row(horizontalArrangement = spacedBy(MM.space.m)) {
            StatTile(
                headline = m.bringBack.count.toString(),
                label = if (m.bringBack.count == 1) "idea to bring back" else "ideas to bring back",
                detail = "${m.bringBack.minutes} min · good for the bus",
                modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = cb.onStartRound)
            )
            m.exam?.let { exam ->
                StatTile(
                    headline = "",
                    label = if (exam.daysLeft <= 0) "Exam today" else "${daysWord(exam.daysLeft)} to the ${exam.title} exam",
                    detail = "${(exam.readiness * 100).toInt()}% ready",
                    modifier = Modifier.weight(1f),
                    ring = { ExamRing(exam.readiness, exam.title) }
                )
            }
        }
    }
    m.lastNight?.let { night ->
        item(key = "lastnight") {
            LastNightCard(night, cb.onOpenLearning)
        }
    }
    item(key = "add") { AddToLearningRow(cb.onRecord, cb.onVideoLink, cb.onSlides, cb.onBoard) }
    item(key = "youtube") { com.craftflowtechnologies.meetingmind.core.ui.YouTubeNotesCard(onClick = cb.onVideoLink, modifier = Modifier.testTag("learn_youtube"), title = "Lecture from a YouTube video", benefit = "Paste a link: study notes you can walk through") }
    // Personal, one card away (it hides itself when Personal is off).
    item(key = "personal") { com.craftflowtechnologies.meetingmind.feature.personal.PersonalHomeCard() }
    item(key = "week") { WeekDots(state.studiedDays, state.todayIndex) }
}

@Composable
private fun TodayClasses(m: MorningContent, cb: MainHomeCallbacks) {
    val zone = ZoneId.systemDefault()
    MMCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Today's classes", style = serifTitle(), color = MM.colors.ink, modifier = Modifier.weight(1f).semantics { heading() })
            TextAction("Timetable", cb.onEditTimetable)
        }
        if (m.classes.isEmpty()) {
            Text("No classes today. Add your class times and they will appear here.", style = MM.type.secondary, color = MM.colors.inkSecondary)
        }
        m.classes.forEach { c ->
            val isNext = c == m.next
            val place = c.place?.let { " · $it" }.orEmpty()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = spacedBy(MM.space.m)) {
                Text(clockLabel(c.startMs, zone), style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.width(48.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .clip(MM.radius.card)
                        .background(if (isNext) MM.colors.accentWash else MM.colors.surfaceSunk)
                        .padding(MM.space.m),
                    verticalArrangement = spacedBy(MM.space.s)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        c.courseCode?.let { Text(it, style = MM.type.caption, color = MM.colors.onAccent, modifier = Modifier.clip(MM.radius.small).background(MM.colors.accent).padding(horizontal = MM.space.s, vertical = MM.space.xs)) }
                        Spacer(Modifier.width(MM.space.s))
                        val status = when {
                            isNext && m.nextInProgress -> "In progress$place"
                            isNext && m.startsInMinutes != null -> "Starts in ${m.startsInMinutes} min$place"
                            else -> c.place.orEmpty()
                        }
                        if (status.isNotBlank()) Text(status, style = MM.type.caption, color = MM.colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(c.title, style = MM.type.bodyStrong, color = MM.colors.ink)
                    if (isNext) {
                        RecordButton("Record this class", { cb.onRecordThisClass(c.courseId) }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun WarmUpCard(warm: WarmUp) {
    // Answers are kept for this screen only: the warm-up is a quick check before the lecture, not a record.
    val answers = remember(warm.courseId) { mutableStateMapOf<String, String>() }
    HeroCard(Modifier.semantics { contentDescription = "Warm up for ${warm.courseLabel}" }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Warm up for ${warm.courseLabel}".uppercase(), style = MM.type.overline, color = MM.colors.accent, modifier = Modifier.weight(1f))
            Text("${warm.questions.size} ${if (warm.questions.size == 1) "question" else "questions"} · ${warm.minutes} min", style = MM.type.caption, color = MM.colors.inkSecondary)
        }
        warm.questions.forEach { q ->
            Text(q.prompt, style = MM.type.bodyStrong, color = MM.colors.ink)
            if (q.options.isEmpty()) {
                Text("Think it through. Your lesson has the answer.", style = MM.type.secondary, color = MM.colors.inkSecondary)
            } else {
                val chosen = answers[q.activityId]
                q.options.forEach { option ->
                    val selected = chosen == option
                    OutlinedButton(
                        onClick = { if (chosen == null) answers[q.activityId] = option },
                        shape = MM.radius.card,
                        border = androidx.compose.foundation.BorderStroke(MMSize.hairline, if (selected) MM.colors.accent else MM.colors.line),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MM.colors.ink, containerColor = if (selected) MM.colors.accentWash else MM.colors.surface)
                    ) {
                        Text(option, style = MM.type.body)
                    }
                }
                chosen?.let { picked ->
                    val right = picked.trim().equals(q.expected.trim(), ignoreCase = true)
                    Text(
                        if (right) "Right. That is the idea." else "Not quite. The answer is ${q.expected}.",
                        style = MM.type.secondary,
                        color = if (right) MM.colors.success else MM.colors.warning
                    )
                }
            }
        }
    }
}

@Composable
private fun LastNightCard(night: LastNight, onOpen: () -> Unit) {
    MMCard(Modifier.clickable(role = Role.Button, onClick = onOpen), contentPadding = MM.space.m) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = spacedBy(MM.space.m)) {
            val accent = MM.colors.accent
            Canvas(Modifier.size(width = 56.dp, height = 40.dp)) {
                val w = size.width
                val h = size.height
                val points = listOf(0f to 0.85f, 0.2f to 0.7f, 0.38f to 0.75f, 0.57f to 0.45f, 0.75f to 0.5f, 0.95f to 0.15f)
                points.zipWithNext().forEach { (a, b) ->
                    drawLine(accent, Offset(a.first * w, a.second * h), Offset(b.first * w, b.second * h), 2.5.dp.toPx())
                }
                drawCircle(accent, 3.5.dp.toPx(), Offset(w, 0.15f * h))
            }
            Column(Modifier.weight(1f)) {
                Text("${night.count} ${if (night.count == 1) "idea" else "ideas"} became solid", style = MM.type.bodyStrong, color = MM.colors.ink)
                Text(night.names.joinToString(", "), style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ───────────────────────────── Evening ─────────────────────────────

private fun androidx.compose.foundation.lazy.LazyListScope.evening(
    e: EveningContent,
    state: MainHomeState,
    cb: MainHomeCallbacks
) {
    item(key = "sky") { SkyNightCard(e, cb) }
    item(key = "path") { TonightPathCard(e.path, cb) }
    if (e.lectures.isNotEmpty()) {
        item(key = "lectures-title") { SectionTitle("From class today", "All lectures", cb.onOpenLearning) }
        item(key = "lectures") {
            LazyRow(horizontalArrangement = spacedBy(MM.space.m)) {
                items(e.lectures.size, key = { e.lectures[it].noteId }) { i ->
                    val lecture = e.lectures[i]
                    ClassLectureCard(lecture, onOpen = { cb.onOpenLecture(lecture) })
                }
            }
        }
    }
    if (e.upcoming.isNotEmpty()) {
        item(key = "coming-title") { SectionTitle("Coming up", null, null) }
        item(key = "coming") {
            Row(horizontalArrangement = spacedBy(MM.space.m)) {
                e.upcoming.forEach { exam ->
                    StatTile(
                        headline = "",
                        label = "${exam.title} exam",
                        detail = "${examWhen(exam.daysLeft)} · ${(exam.readiness * 100).toInt()}% ready",
                        modifier = Modifier.weight(1f).let { m -> exam.courseId?.let { id -> m.clickable(role = Role.Button) { cb.onOpenCourse(id) } } ?: m },
                        ring = { ExamRing(exam.readiness, exam.title) }
                    )
                }
                if (e.upcoming.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    item(key = "add") { AddToLearningRow(cb.onRecord, cb.onVideoLink, cb.onSlides, cb.onBoard) }
    item(key = "youtube") { com.craftflowtechnologies.meetingmind.core.ui.YouTubeNotesCard(onClick = cb.onVideoLink, modifier = Modifier.testTag("learn_youtube"), title = "Lecture from a YouTube video", benefit = "Paste a link: study notes you can walk through") }
    // Personal, one card away (it hides itself when Personal is off).
    item(key = "personal") { com.craftflowtechnologies.meetingmind.feature.personal.PersonalHomeCard() }
    item(key = "week") { WeekDots(state.studiedDays, state.todayIndex) }
}

@Composable
private fun SkyNightCard(e: EveningContent, cb: MainHomeCallbacks) {
    NightCard {
        Text("Your sky", style = serifTitle(), color = StudyFixedColors.Ink, modifier = Modifier.semantics { heading() })
        SkyBlock(sky = e.sky, comet = e.comet)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${countWord(e.shining, "idea shines", "ideas shine")} · ${if (e.dimming == 1) "1 is dimming" else "${e.dimming} are dimming"}",
                style = MM.type.secondary,
                color = StudyFixedColors.InkSoft,
                modifier = Modifier.weight(1f)
            )
            Text(
                "Open your sky",
                style = MM.type.bodyStrong,
                color = StudyFixedColors.Gold,
                modifier = Modifier
                    .heightIn(min = MMSize.minTouch)
                    .clickable(role = Role.Button, onClick = cb.onOpenLearning)
                    .padding(horizontal = MM.space.s)
                    .semantics { contentDescription = "Open your sky" }
            )
        }
    }
}

@Composable
private fun TonightPathCard(path: TonightPath, cb: MainHomeCallbacks) {
    NightCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Tonight's path", style = serifTitle(), color = StudyFixedColors.Ink, modifier = Modifier.weight(1f).semantics { heading() })
            if (path.steps.isNotEmpty()) Text("About ${path.minutes} min", style = MM.type.bodyStrong, color = StudyFixedColors.Gold)
        }
        if (path.steps.isEmpty()) {
            Text("Nothing is due tonight. Explore your sky, or record a lecture.", style = MM.type.secondary, color = StudyFixedColors.InkSoft)
            return@NightCard
        }
        path.steps.forEachIndexed { i, step ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = spacedBy(MM.space.m)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(36.dp)) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .then(if (i == 0) Modifier.background(StudyFixedColors.Gold) else Modifier.border(1.5.dp, StudyFixedColors.Star, CircleShape)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${i + 1}", style = MM.type.caption, color = if (i == 0) StudyFixedColors.Night else StudyFixedColors.Star)
                    }
                }
                Column(Modifier.weight(1f).padding(bottom = MM.space.s)) {
                    Text(step.title, style = MM.type.bodyStrong, color = StudyFixedColors.Ink)
                    Text(step.detail, style = MM.type.secondary, color = StudyFixedColors.InkSoft)
                }
            }
        }
        val first = path.steps.first()
        val begin = path.doneBy?.let { "Begin · done by $it" } ?: "Begin"
        // Stacked and full width: "Begin · done by 8:14 PM" stays on one line.
        Button(
            onClick = { cb.onBegin(first) },
            shape = MM.radius.pill,
            colors = ButtonDefaults.buttonColors(containerColor = StudyFixedColors.Gold, contentColor = StudyFixedColors.Night),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Text(begin, style = MM.type.bodyStrong, maxLines = 1)
        }
        OutlinedButton(
            onClick = cb.onJustFiveMinutes,
            shape = MM.radius.pill,
            border = androidx.compose.foundation.BorderStroke(MMSize.hairline, StudyFixedColors.Faint),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StudyFixedColors.Ink),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Text("Just 5 min", style = MM.type.bodyStrong, maxLines = 1)
        }
    }
}

@Composable
private fun SectionTitle(title: String, actionLabel: String?, onAction: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.weight(1f).semantics { heading() })
        if (actionLabel != null && onAction != null) TextAction(actionLabel, onAction)
    }
}

// ───────────────────────────── First day ─────────────────────────────

private fun androidx.compose.foundation.lazy.LazyListScope.firstDay(
    content: FirstDayContent?,
    cb: MainHomeCallbacks,
    setup: @Composable () -> Unit
) {
    item(key = "welcome") { WelcomeSky() }
    item(key = "setup") { setup() }
    item(key = "turns-into-title") { SectionTitle("What a lecture turns into", null, null) }
    item(key = "turns-into") {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = spacedBy(MM.space.s)) {
            TurnsInto(Icons.Rounded.Description, "Notes you can read in 5 minutes", Modifier.weight(1f))
            TurnsInto(Icons.Rounded.Star, "A lesson with what was stressed", Modifier.weight(1f))
            TurnsInto(Icons.Rounded.Check, "Questions like your exam asks", Modifier.weight(1f))
        }
    }
    item(key = "privacy") {
        Row(Modifier.fillMaxWidth().padding(top = MM.space.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = spacedBy(MM.space.s)) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MM.colors.inkSecondary, modifier = Modifier.size(MMSize.iconSmall))
            Text("Recordings stay on your phone unless you turn on online AI.", style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun WelcomeSky() {
    NightCard(Modifier.heightIn(min = 200.dp)) {
        Canvas(Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
            drawCircle(StudyFixedColors.Gold.copy(alpha = 0.5f), 28.dp.toPx(), Offset(size.width / 2, size.height / 2))
            drawCircle(StudyFixedColors.Gold, 6.dp.toPx(), Offset(size.width / 2, size.height / 2))
        }
        Text("Your sky is waiting", style = serifTitle(), color = StudyFixedColors.Ink, modifier = Modifier.fillMaxWidth().semantics { heading() })
        Text(
            "Each idea you learn becomes a star. The first one lights up after your first lecture.",
            style = MM.type.secondary,
            color = StudyFixedColors.InkSoft
        )
    }
}

@Composable
private fun TurnsInto(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier) {
    MMCard(modifier.fillMaxHeight(), contentPadding = MM.space.m) {
        Icon(icon, contentDescription = null, tint = MM.colors.accent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(MM.space.xs))
        Text(label, style = MM.type.caption, color = MM.colors.ink)
    }
}

/** The reading face for headings: the Learning serif (LearningReadingFamily), in the home's sizes. */
@Composable
private fun serifTitle() = MM.type.title.copy(fontFamily = LearningReadingFamily)

@Composable
private fun serifDisplay() = MM.type.display.copy(fontFamily = LearningReadingFamily)

private fun daysWord(days: Int): String = when {
    days <= 0 -> "today"
    days == 1 -> "1 day"
    else -> "$days days"
}

/** "in 9 days", "in 1 day", "today" for an exam; with [prefix] for the tile headline ("9 days to"). */
private fun examWhen(days: Int, prefix: String = "in "): String = when {
    days <= 0 -> "Exam today"
    days == 1 -> "${prefix}1 day"
    else -> "$prefix$days days"
}

private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

internal fun clockLabel(ms: Long, zone: ZoneId): String = Instant.ofEpochMilli(ms).atZone(zone).format(CLOCK)
