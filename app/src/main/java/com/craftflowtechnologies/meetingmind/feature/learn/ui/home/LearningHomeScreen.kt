package com.craftflowtechnologies.meetingmind.feature.learn.ui.home

import com.craftflowtechnologies.meetingmind.core.ui.EntryPoints
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.HomeScaffold
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.feature.learn.PracticeStyle
import com.craftflowtechnologies.meetingmind.feature.learn.SkyState
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StudyTheme
import com.craftflowtechnologies.meetingmind.feature.learn.ui.common.skySummary
import com.craftflowtechnologies.meetingmind.feature.learn.home.ExamWeek
import com.craftflowtechnologies.meetingmind.feature.learn.home.HomeCourse
import com.craftflowtechnologies.meetingmind.feature.learn.home.HomeLecture
import com.craftflowtechnologies.meetingmind.feature.learn.home.HomeLesson
import com.craftflowtechnologies.meetingmind.feature.learn.home.LECTURE_ROWS
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeUiState
import com.craftflowtechnologies.meetingmind.feature.learn.home.LectureFilter
import com.craftflowtechnologies.meetingmind.feature.learn.home.LectureKind
import com.craftflowtechnologies.meetingmind.feature.learn.home.PlanDayUi
import com.craftflowtechnologies.meetingmind.feature.learn.home.PlanItemUi
import com.craftflowtechnologies.meetingmind.feature.learn.home.SlippingIdeas
import com.craftflowtechnologies.meetingmind.feature.learn.home.TopicBar
import com.craftflowtechnologies.meetingmind.ui.theme.ExamWeekColors
import com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite
import com.craftflowtechnologies.meetingmind.ui.theme.LearningShelfColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlin.math.roundToInt

/**
 * What the Learning home can do. Each callback is one tap; the host does the Learning work and navigates.
 * The screen is stateless: it draws [LearningHomeUiState] and calls these.
 */
data class LearningHomeCallbacks(
    /** The "Your sky" button: the sky of every idea. */
    val onSky: () -> Unit = {},
    val onAsk: () -> Unit = {},
    val onResume: (noteId: String) -> Unit = {},
    val onListen: (noteId: String) -> Unit = {},
    val onOpenCourse: (courseId: String) -> Unit = {},
    /** The "Add a course" spine and the empty shelf's button: the new-session sheet. */
    val onAddCourse: () -> Unit = {},
    /** The "New" button: the new-session sheet. */
    val onNew: () -> Unit = {},
    /** "Bring them back": practise every idea that is slipping. */
    val onBringBack: () -> Unit = {},
    val onPractise: (style: PracticeStyle, courseId: String?) -> Unit = { _, _ -> },
    /** A lecture row. The host opens its lesson, or its note when it has no lesson yet. */
    val onOpenLecture: (HomeLecture) -> Unit = {},
    val onChooseNotes: () -> Unit = {},
    val onRecord: () -> Unit = {},
    val onVideo: () -> Unit = {},
    val onImport: () -> Unit = {},
    /** The exam plan of a course, where the cram sheet is (behind its paid gate). */
    val onExamPlan: (courseId: String) -> Unit = {},
    /** "Start day 1": practise the course. */
    val onStartCourse: (courseId: String) -> Unit = {},
    /** "Review" for the other courses. */
    val onReviewOthers: () -> Unit = {}
)

/**
 * The Learning space home (design/learning-homes/SpaceHome.dc.html, SpaceExamWeek.dc.html,
 * SpaceEmpty.dc.html). Three shapes: the everyday shelf, the exam week when a course exam is within 14
 * days, and the empty shelf for a learner with no course yet. The app's global bar is drawn by the host.
 */
@Composable
fun LearningHomeScreen(
    state: LearningHomeUiState,
    cb: LearningHomeCallbacks,
    modifier: Modifier = Modifier
) {
    StudyTheme {
        Box(modifier.fillMaxSize().background(MM.colors.background).testTag("learning_home")) {
            HomeScaffold(
                header = { Header(onSky = cb.onSky, examWeek = state.examWeek != null) },
                sections = {
                    item(key = "ask") { AskField(cb.onAsk) }
                    when {
                        state.loading -> item(key = "loading") { Loading() }
                        state.examWeek != null -> examWeekSections(state.examWeek, cb)
                        state.shelfEmpty -> emptySections(state, cb)
                        else -> everydaySections(state, cb)
                    }
                }
            )
            NewButton(onClick = cb.onNew, modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}

// ---------------------------------------------------------------- everyday

private fun LazyListScope.everydaySections(state: LearningHomeUiState, cb: LearningHomeCallbacks) {
    state.continueLesson?.let { lesson ->
        item(key = "hero") { ContinueHero(lesson, cb) }
    }
    item(key = "shelf") { ShelfSection(state.courses, cb) }
    item(key = "youtube") { com.craftflowtechnologies.meetingmind.core.ui.YouTubeNotesCard(onClick = cb.onVideo, modifier = Modifier.testTag("learn_youtube"), title = "Lecture from a YouTube video", benefit = "Paste a link: study notes you can walk through") }
    state.slipping?.let { slipping ->
        item(key = "slipping") { SlippingCard(slipping, cb.onBringBack) }
    }
    item(key = "practise") { PractiseSection(cb.onPractise) }
    item(key = "lectures") { LecturesSection(state.lectures, cb.onOpenLecture) }
}

/** "Pick up where you stopped": the course-coloured cover band, the lecture, and Resume lesson and Listen. */
@Composable
private fun ContinueHero(lesson: HomeLesson, cb: LearningHomeCallbacks) {
    val spine = LearningShelfColors.at(lesson.colorIndex)
    val percent = (lesson.progress.coerceIn(0f, 1f) * 100).roundToInt()
    Surface(
        color = MM.colors.surface,
        shape = MM.radius.card,
        border = if (MM.colors.isDark) null else BorderStroke(MMSize.hairline, MM.colors.line),
        modifier = Modifier.fillMaxWidth().testTag("learning_continue")
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(112.dp).background(spine.cover)) {
                WaveArt(spine)
                lesson.courseName?.let { label ->
                    Text(
                        label.uppercase(),
                        style = MM.type.caption,
                        color = spine.cover,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = MM.space.m, top = MM.space.m)
                            .clip(MM.radius.small)
                            .background(FixedWhite)
                            .padding(horizontal = MM.space.s, vertical = MM.space.xs)
                            .widthIn(max = 260.dp)
                    )
                }
            }
            Column(Modifier.padding(MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                Text("Pick up where you stopped", style = MM.type.caption, color = MM.colors.inkSecondary)
                Text(lesson.title, style = MM.type.heading, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    continueLine(lesson.stoppedAt, percent),
                    style = MM.type.secondary,
                    color = MM.colors.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(Modifier.padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    Button(
                        onClick = { cb.onResume(lesson.noteId) },
                        shape = MM.radius.pill,
                        colors = ButtonDefaults.buttonColors(containerColor = spine.cover, contentColor = FixedWhite),
                        modifier = Modifier.weight(1f).heightIn(min = MMSize.minTouch).testTag("learning_resume"),
                        contentPadding = PaddingValues(horizontal = MM.space.l, vertical = MM.space.s)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(MMSize.iconSmall))
                        Spacer(Modifier.width(MM.space.s))
                        Text("Resume lesson", style = MM.type.bodyStrong)
                    }
                    OutlinedButton(
                        onClick = { cb.onListen(lesson.noteId) },
                        shape = MM.radius.pill,
                        border = BorderStroke(MMSize.hairline, MM.colors.line),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MM.colors.ink),
                        modifier = Modifier.heightIn(min = MMSize.minTouch).testTag("learning_listen"),
                        contentPadding = PaddingValues(horizontal = MM.space.l, vertical = MM.space.s)
                    ) {
                        Icon(Icons.Rounded.Headphones, contentDescription = null, modifier = Modifier.size(MMSize.iconSmall))
                        Spacer(Modifier.width(MM.space.s))
                        Text("Listen", style = MM.type.bodyStrong)
                    }
                }
            }
        }
    }
}

/** "Section 2 · Inhibition · 45% through" from the stop point ("2 · Inhibition"), or "Not started yet". */
internal fun continueLine(stoppedAt: String?, percent: Int): String {
    if (stoppedAt == null) return "Not started yet"
    val parts = stoppedAt.split(" · ", limit = 2)
    val section = parts.getOrNull(0)?.trim()?.takeIf { it.isNotEmpty() }
    val title = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    return if (section != null) listOfNotNull("Section $section", title, "$percent% through").joinToString(" · ")
    else "$percent% through"
}

/** Two soft waves and three gold bars, drawn in code on the cover band. */
@Composable
private fun WaveArt(spine: LearningShelfColors.Spine) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val wave = Path().apply {
            moveTo(0f, h * 0.62f)
            quadraticBezierTo(w * 0.28f, h * 0.36f, w * 0.52f, h * 0.7f)
            quadraticBezierTo(w * 0.78f, h * 1.02f, w, h * 0.5f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(wave, color = Color.Black.copy(alpha = 0.18f))
        val bar = CornerRadius(2.dp.toPx())
        listOf(0.18f to 34f, 0.5f to 22f, 0.74f to 40f).forEach { (x, top) ->
            drawRoundRect(
                color = spine.ribbon,
                topLeft = Offset(w * x, h * top / 112f),
                size = Size(4.dp.toPx(), h - h * top / 112f - 4.dp.toPx()),
                cornerRadius = bar
            )
        }
    }
}

@Composable
private fun ShelfSection(courses: List<HomeCourse>, cb: LearningHomeCallbacks) {
    Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            SectionTitle("Your shelf", Modifier.weight(1f))
            if (courses.isNotEmpty()) {
                Text(
                    "${courses.size} ${if (courses.size == 1) "course" else "courses"}",
                    style = MM.type.secondary,
                    color = MM.colors.inkSecondary
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("learning_shelf"),
                horizontalArrangement = Arrangement.spacedBy(MM.space.s),
                verticalAlignment = Alignment.Bottom
            ) {
                courses.forEach { course -> Spine(course, onClick = { cb.onOpenCourse(course.id) }) }
                AddSpine(onClick = cb.onAddCourse)
            }
            // The shelf itself.
            Box(Modifier.fillMaxWidth().height(10.dp).clip(MM.radius.small).background(MM.colors.track))
        }
        Text(
            "The gold ribbon shows how much of each course is solid. A badge counts days to the exam.",
            style = MM.type.caption,
            color = MM.colors.inkMuted
        )
    }
}

/**
 * A course as a book spine: its code, its name down the spine, a gold ribbon as tall as its solid share,
 * and a badge with the days to its exam. One TalkBack label says all of it.
 */
@Composable
private fun Spine(course: HomeCourse, onClick: () -> Unit) {
    val spine = LearningShelfColors.at(course.colorIndex)
    val codeParts = course.code.orEmpty().split(' ', limit = 2)
    Box(
        Modifier
            .width(SpineWidth)
            .height(SpineHeight)
            .clip(MM.radius.spine)
            .background(spine.cover)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("learning_course_${course.id}")
            .semantics { contentDescription = course.spokenLabel }
    ) {
        Column(
            Modifier.fillMaxSize().padding(top = MM.space.s).clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            codeParts.forEach { part ->
                Text(part, style = MM.type.caption, color = FixedWhite, maxLines = 1)
            }
            Spacer(Modifier.height(MM.space.s))
            VerticalName(course.name, Modifier.weight(1f).padding(bottom = if (course.examInDays != null) BadgeSize + MM.space.s else 0.dp))
        }
        // The gold ribbon: its height is the solid share.
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = MM.space.s)
                .width(RibbonWidth)
                .fillMaxHeight(course.progress.coerceIn(0f, 1f))
                .clip(MM.radius.small)
                .background(spine.ribbon)
        )
        course.examInDays?.let { days ->
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = MM.space.xs, bottom = MM.space.xs)
                    .size(BadgeSize)
                    .clip(CircleShape)
                    .background(FixedWhite),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (days <= 0) "today" else "${days}d",
                    style = MM.type.caption,
                    color = spine.cover,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }
        }
    }
}

/** The course name running up the spine, reading from the bottom, truncated when long. */
@Composable
private fun VerticalName(name: String, modifier: Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            name,
            style = MM.type.heading,
            color = FixedWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .requiredWidth(SpineNameLength)
                .graphicsLayer { rotationZ = -90f }
        )
    }
}

@Composable
private fun AddSpine(onClick: () -> Unit) {
    Box(
        Modifier
            .width(AddSpineWidth)
            .height(AddSpineHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .dashedOutline(LearningShelfColors.Outline, corner = 10.dp)
            .testTag("learning_add_course")
            .semantics { contentDescription = "Add a course" },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = MM.colors.inkSecondary, modifier = Modifier.size(MMSize.icon))
    }
}

/** A dashed rounded outline behind the content: the empty spines and the "Add a course" spine. */
private fun Modifier.dashedOutline(color: Color, corner: Dp): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
        size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
        cornerRadius = CornerRadius(corner.toPx()),
        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    )
}

/** "N ideas are slipping": the due and dimming ideas as chips, and Bring them back. */
@Composable
private fun SlippingCard(slipping: SlippingIdeas, onBringBack: () -> Unit) {
    val c = MM.colors
    val edge = BorderStroke(MMSize.hairline, c.gold.copy(alpha = 0.5f))
    Surface(
        color = c.goldWash,
        shape = MM.radius.card,
        border = edge,
        modifier = Modifier.fillMaxWidth().testTag("learning_slipping")
    ) {
        Column(Modifier.padding(MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.m)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (slipping.count == 1) "1 idea is slipping" else "${slipping.count} ideas are slipping",
                    style = MM.type.heading,
                    color = c.ink,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                slipping.minutes?.let { Text("$it min", style = MM.type.secondary, color = c.goldInk) }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                slipping.names.forEach { name ->
                    Surface(shape = MM.radius.pill, color = c.surface, border = edge) {
                        Text(
                            name,
                            style = MM.type.secondary,
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 200.dp).padding(horizontal = MM.space.m, vertical = MM.space.s)
                        )
                    }
                }
                if (slipping.more > 0) {
                    Surface(shape = MM.radius.pill, color = c.surface, border = edge) {
                        Text(
                            "+${slipping.more}",
                            style = MM.type.secondary,
                            color = c.inkSecondary,
                            modifier = Modifier.padding(horizontal = MM.space.m, vertical = MM.space.s)
                        )
                    }
                }
            }
            Button(
                onClick = onBringBack,
                shape = MM.radius.pill,
                colors = ButtonDefaults.buttonColors(containerColor = c.ink, contentColor = c.onInk),
                modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch).testTag("learning_bring_back")
            ) {
                Text("Bring them back", style = MM.type.bodyStrong)
            }
        }
    }
}

/** "Practise the way exams ask": four tiles, each a practice style. */
@Composable
private fun PractiseSection(onPractise: (PracticeStyle, String?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        SectionTitle("Practise the way exams ask")
        Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                StyleTile(PracticeStyle.WORKED, "Worked problems", "Step by step, with hints", Modifier.weight(1f), onPractise)
                StyleTile(PracticeStyle.EXPLAIN, "Explain why", "Short answers, marked against the lecture", Modifier.weight(1f), onPractise)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                StyleTile(PracticeStyle.PAST_PAPER, "Past-paper style", "Timed, mixed, like the real exam", Modifier.weight(1f), onPractise)
                StyleTile(PracticeStyle.RECALL, "Quick recall", "Terms and facts, only where they matter", Modifier.weight(1f), onPractise)
            }
        }
    }
}

@Composable
private fun StyleTile(
    style: PracticeStyle,
    title: String,
    body: String,
    modifier: Modifier,
    onPractise: (PracticeStyle, String?) -> Unit
) {
    Surface(
        onClick = { onPractise(style, null) },
        shape = MM.radius.card,
        color = MM.colors.surface,
        border = BorderStroke(MMSize.hairline, MM.colors.line),
        modifier = modifier.heightIn(min = 96.dp).testTag("learning_style_${style.param}")
    ) {
        Column(Modifier.padding(MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            Text(title, style = MM.type.bodyStrong, color = MM.colors.ink)
            Text(body, style = MM.type.caption, color = MM.colors.inkMuted)
        }
    }
}

/** Lectures: the filter chips, the rows, and See all. */
@Composable
private fun LecturesSection(lectures: List<HomeLecture>, onOpen: (HomeLecture) -> Unit) {
    var filterName by rememberSaveable { mutableStateOf(LectureFilter.ALL.name) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val filter = LectureFilter.valueOf(filterName)
    val matching = lectures.filter { filter.accepts(it.kind) }
    val rows = if (showAll) matching else matching.take(LECTURE_ROWS)
    Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Lectures", Modifier.weight(1f))
            if (matching.size > LECTURE_ROWS) {
                TextAction(if (showAll) "Show fewer" else "See all ${matching.size}", { showAll = !showAll }, modifier = Modifier.testTag("learning_see_all"))
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            LectureFilter.entries.forEach { option ->
                ChoiceChip(option.label, selected = option == filter, tag = "learning_filter_${option.name.lowercase()}") {
                    filterName = option.name
                }
            }
        }
        when {
            lectures.isEmpty() -> Text(
                "Lectures you record, import or write appear here.",
                style = MM.type.secondary,
                color = MM.colors.inkSecondary
            )
            rows.isEmpty() -> Text("No ${filter.label.lowercase()} yet.", style = MM.type.secondary, color = MM.colors.inkSecondary)
            else -> Surface(shape = MM.radius.card, color = MM.colors.surface, border = BorderStroke(MMSize.hairline, MM.colors.line)) {
                Column {
                    rows.forEachIndexed { i, lecture ->
                        LectureRow(lecture, onClick = { onOpen(lecture) })
                        if (i < rows.lastIndex) Box(Modifier.fillMaxWidth().padding(start = 68.dp).height(MMSize.hairline).background(MM.colors.lineSoft))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    val c = MM.colors
    Surface(
        onClick = onClick,
        shape = MM.radius.pill,
        color = if (selected) c.ink else c.surface,
        border = if (selected) null else BorderStroke(MMSize.hairline, c.line),
        modifier = Modifier.heightIn(min = MMSize.minTouch).testTag(tag)
    ) {
        Box(Modifier.heightIn(min = MMSize.minTouch).padding(horizontal = MM.space.m), contentAlignment = Alignment.Center) {
            Text(label, style = MM.type.secondary, color = if (selected) c.onInk else c.ink)
        }
    }
}

@Composable
private fun LectureRow(lecture: HomeLecture, onClick: () -> Unit) {
    val c = MM.colors
    val kind = kindColors(lecture.kind)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MM.space.m, vertical = MM.space.s)
            .testTag("learning_recent"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(MM.radius.small).background(kind.wash), contentAlignment = Alignment.Center) {
            Icon(kindIcon(lecture.kind), contentDescription = null, tint = kind.ink, modifier = Modifier.size(MMSize.iconSmall))
        }
        Spacer(Modifier.width(MM.space.m))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(lecture.title, style = MM.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(lecture.meta, style = MM.type.caption, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(MM.space.s))
        StatusPill(lecture)
    }
}

@Composable
private fun StatusPill(lecture: HomeLecture) {
    val c = MM.colors
    val (background, ink) = when {
        !lecture.isLesson -> c.surface to c.ink
        lecture.ready -> c.accentWash to c.accent
        else -> c.goldWash to c.goldInk
    }
    Surface(
        shape = MM.radius.pill,
        color = background,
        border = if (lecture.isLesson) null else BorderStroke(MMSize.hairline, c.line)
    ) {
        Text(
            lecture.pillLabel,
            style = MM.type.caption,
            color = ink,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = MM.space.s, vertical = MM.space.xs)
        )
    }
}

// ---------------------------------------------------------------- exam week

private fun LazyListScope.examWeekSections(exam: ExamWeek, cb: LearningHomeCallbacks) {
    item(key = "exam_hero") { ExamHero(exam) }
    item(key = "exam_days") { ExamDays(exam) }
    item(key = "exam_today") { TodayPlan(exam, cb) }
    item(key = "exam_tiles") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            ExamTile(
                title = "Cram sheet",
                body = "One page for the morning of",
                icon = Icons.AutoMirrored.Rounded.NoteAdd,
                tag = "learning_cram",
                modifier = Modifier.weight(1f),
                onClick = { cb.onExamPlan(exam.courseId) }
            )
            ExamTile(
                title = "Mock exam",
                body = "Timed, mixed, like the real exam",
                icon = Icons.Rounded.Flag,
                tag = "learning_mock",
                modifier = Modifier.weight(1f),
                onClick = { cb.onPractise(PracticeStyle.PAST_PAPER, exam.courseId) }
            )
        }
    }
    if (exam.otherCourses > 0) item(key = "exam_others") { OthersCard(exam, cb.onReviewOthers) }
}

/** The readiness ring, the exam's name and days, and a bar for each lecture's solid share. Fixed navy in both themes. */
@Composable
private fun ExamHero(exam: ExamWeek) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MM.radius.card)
            .background(ExamWeekColors.Navy)
            .padding(MM.space.l)
            .testTag("learning_exam_hero"),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ReadinessRing(exam.percent)
            Spacer(Modifier.width(MM.space.m))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                Text(
                    listOfNotNull(exam.code, exam.title).joinToString(" "),
                    style = MM.type.bodyStrong,
                    color = ExamWeekColors.Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (exam.daysLeft <= 0) "today" else "${exam.daysLeft} ${if (exam.daysLeft == 1) "day" else "days"}",
                    style = MM.type.display,
                    color = ExamWeekColors.Gold
                )
                Text(exam.examDateLabel, style = MM.type.secondary, color = ExamWeekColors.InkSoft, maxLines = 2)
            }
        }
        if (exam.topics.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                exam.topics.forEach { TopicRow(it) }
            }
        }
    }
}

@Composable
private fun ReadinessRing(percent: Int) {
    val fraction = percent.coerceIn(0, 100) / 100f
    Box(
        Modifier
            .size(MMSize.minTouch * 2)
            .semantics { contentDescription = "$percent percent ready" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(ExamWeekColors.Track, -90f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke))
            drawArc(
                ExamWeekColors.Gold, -90f, 360f * fraction, useCenter = false,
                topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", style = MM.type.heading, color = ExamWeekColors.Ink, modifier = Modifier.clearAndSetSemantics { })
            Text("ready", style = MM.type.caption, color = ExamWeekColors.InkSoft, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

@Composable
private fun TopicRow(topic: TopicBar) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Text(
            topic.name,
            style = MM.type.secondary,
            color = ExamWeekColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 120.dp)
        )
        Box(Modifier.weight(1f).height(8.dp).clip(MM.radius.pill).background(ExamWeekColors.Track)) {
            Box(
                Modifier
                    .fillMaxWidth(topic.percent.coerceIn(0, 100) / 100f)
                    .height(8.dp)
                    .clip(MM.radius.pill)
                    .background(ExamWeekColors.Bar)
            )
        }
        Text("${topic.percent}%", style = MM.type.caption, color = ExamWeekColors.InkSoft, modifier = Modifier.width(44.dp))
    }
}

/** "The 9 days": one chip per planned day. Rest days are dashed; the day before the exam is light. */
@Composable
private fun ExamDays(exam: ExamWeek) {
    Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        SectionTitle(if (exam.days.isEmpty()) "The days" else "The ${exam.days.size} days")
        if (exam.days.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("learning_exam_days"),
                horizontalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                exam.days.forEach { DayChip(it) }
            }
            Text("Dashed days are rest days. The day before is light review only.", style = MM.type.caption, color = MM.colors.inkMuted)
        }
    }
}

@Composable
private fun DayChip(day: PlanDayUi) {
    val c = MM.colors
    val chipColor = when {
        day.today -> c.accent
        day.light -> c.goldWash
        day.rest -> Color.Transparent
        else -> c.accentWash
    }
    val chipInk = when {
        day.today -> c.onAccent
        day.light -> c.goldInk
        day.rest -> c.inkSecondary
        else -> c.accent
    }
    val ring = when {
        day.rest -> Modifier.dashedOutline(c.line, corner = 20.dp)
        day.light -> Modifier.border(1.5.dp, c.gold, CircleShape)
        else -> Modifier
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
        Text(day.weekday, style = MM.type.caption, color = c.inkSecondary)
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(chipColor).then(ring),
            contentAlignment = Alignment.Center
        ) {
            Text(if (day.light) "Light" else day.number, style = MM.type.caption, color = chipInk, maxLines = 1)
        }
    }
}

/** "Today · day 1": the plan's first day, with Start. */
@Composable
private fun TodayPlan(exam: ExamWeek, cb: LearningHomeCallbacks) {
    val c = MM.colors
    MMCard(Modifier.fillMaxWidth().testTag("learning_today"), contentPadding = MM.space.l) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            SectionTitle("Today · day 1", Modifier.weight(1f))
            if (exam.todayMinutes > 0) Text("${exam.todayMinutes} min", style = MM.type.secondary, color = c.inkSecondary)
        }
        if (exam.todayItems.isEmpty()) {
            Text("Nothing planned for today. Start practice when you are ready.", style = MM.type.secondary, color = c.inkSecondary)
        } else {
            exam.todayItems.forEach { PlanRow(it) }
        }
        PrimaryButton(
            "Start day 1",
            { cb.onStartCourse(exam.courseId) },
            modifier = Modifier.fillMaxWidth().testTag("learning_start_day"),
            leadingIcon = Icons.Rounded.PlayArrow
        )
    }
}

@Composable
private fun PlanRow(item: PlanItemUi) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (item.review) c.goldWash else c.accentWash),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (item.review) Icons.Rounded.Headphones else Icons.Rounded.AutoStories,
                contentDescription = null,
                tint = if (item.review) c.goldInk else c.accent,
                modifier = Modifier.size(MMSize.iconSmall)
            )
        }
        Spacer(Modifier.width(MM.space.m))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MM.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (item.review) "Worth a look again" else "New to you", style = MM.type.caption, color = c.inkMuted)
        }
    }
}

@Composable
private fun ExamTile(title: String, body: String, icon: ImageVector, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val c = MM.colors
    Surface(
        onClick = onClick,
        shape = MM.radius.card,
        color = c.surface,
        border = BorderStroke(MMSize.hairline, c.line),
        modifier = modifier.heightIn(min = 104.dp).testTag(tag)
    ) {
        Column(Modifier.padding(MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            Icon(icon, contentDescription = null, tint = c.ink, modifier = Modifier.size(MMSize.icon))
            Text(title, style = MM.type.bodyStrong, color = c.ink)
            Text(body, style = MM.type.caption, color = c.inkMuted)
        }
    }
}

@Composable
private fun OthersCard(exam: ExamWeek, onReview: () -> Unit) {
    val c = MM.colors
    MMCard(Modifier.fillMaxWidth().testTag("learning_others"), contentPadding = MM.space.l) {
        Text("Your other courses can wait a little", style = MM.type.bodyStrong, color = c.ink)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (exam.otherDue) {
                    0 -> "Nothing due across them"
                    1 -> "1 idea due across them"
                    else -> "${exam.otherDue} ideas due across them"
                },
                style = MM.type.secondary,
                color = c.inkSecondary,
                modifier = Modifier.weight(1f)
            )
            TextAction("Review", onReview)
        }
    }
}

// ---------------------------------------------------------------- empty

private fun LazyListScope.emptySections(state: LearningHomeUiState, cb: LearningHomeCallbacks) {
    item(key = "empty_shelf") { EmptyShelf(cb.onAddCourse) }
    if (state.notesLikeLectures > 0) item(key = "notes") { NotesCard(state.notesLikeLectures, cb.onChooseNotes) }
    item(key = "ways") {
        Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            WayRow(Icons.Rounded.Mic, EntryPoints.learnRecordLecture.label, "In class, or play one out loud", "learning_tile_record", cb.onRecord)
            WayRow(Icons.Rounded.SmartDisplay, "A lecture video", "Paste a YouTube link", "learning_tile_video", cb.onVideo)
            WayRow(Icons.Rounded.FileUpload, "Slides or a PDF", "From your course page or email", "learning_tile_import", cb.onImport)
        }
    }
}

/** Dashed spines and one accent spine, then the one button to add a course. */
@Composable
private fun EmptyShelf(onAdd: () -> Unit) {
    val c = MM.colors
    Column(
        Modifier.fillMaxWidth().padding(vertical = MM.space.m).testTag("learning_empty"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalAlignment = Alignment.Bottom) {
            DashedSpine(width = 58.dp, height = 150.dp)
            DashedSpine(width = 54.dp, height = 132.dp)
            Box(
                Modifier.width(60.dp).height(164.dp).clip(MM.radius.spine).background(LearningShelfColors.Teal.cover),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(Modifier.padding(bottom = MM.space.s).size(22.dp).clip(CircleShape).background(FixedWhite))
            }
            DashedSpine(width = 52.dp, height = 124.dp)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(MM.radius.small).background(c.track))
        Text("Your shelf is empty", style = MM.type.heading, color = c.ink, textAlign = TextAlign.Center)
        Text(
            "Each course becomes a book here. It fills in as you learn, and shows how close you are to the exam.",
            style = MM.type.secondary,
            color = c.inkSecondary,
            textAlign = TextAlign.Center
        )
        PrimaryButton("Add your first course", onAdd, modifier = Modifier.fillMaxWidth().testTag("learning_add_first"))
    }
}

@Composable
private fun DashedSpine(width: Dp, height: Dp) {
    Box(Modifier.width(width).height(height).dashedOutline(LearningShelfColors.Outline, corner = 10.dp))
}

/** Notes that look like lectures, already in Notes: they can be turned into lessons. The notes stay as they are. */
@Composable
private fun NotesCard(count: Int, onChoose: () -> Unit) {
    val c = MM.colors
    MMCard(Modifier.fillMaxWidth().testTag("learning_notes_card"), contentPadding = MM.space.l) {
        SectionTitle("Already have something?")
        Text(
            if (count == 1) "1 note looks like a lecture" else "$count notes look like lectures",
            style = MM.type.bodyStrong,
            color = c.ink
        )
        Text("Turn them into lessons with questions. Your notes stay as they are.", style = MM.type.secondary, color = c.inkSecondary)
        TextAction("Choose notes", onChoose)
    }
}

@Composable
private fun WayRow(icon: ImageVector, title: String, body: String, tag: String, onClick: () -> Unit) {
    val c = MM.colors
    Surface(
        onClick = onClick,
        shape = MM.radius.card,
        color = c.surface,
        border = BorderStroke(MMSize.hairline, c.line),
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).testTag(tag)
    ) {
        Row(Modifier.padding(horizontal = MM.space.m, vertical = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(MM.radius.small).background(c.accentWash), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(MMSize.iconSmall))
            }
            Spacer(Modifier.width(MM.space.m))
            Column(Modifier.weight(1f)) {
                Text(title, style = MM.type.bodyStrong, color = c.ink)
                Text(body, style = MM.type.caption, color = c.inkMuted)
            }
        }
    }
}

// ---------------------------------------------------------------- shared

@Composable
private fun Header(onSky: () -> Unit, examWeek: Boolean) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch), verticalAlignment = Alignment.CenterVertically) {
        // The app menu, as every home has it (core/navigation/AppMenu.kt).
        AppMenuButton(focus = NotebookSpace.LEARNING)
        Column(Modifier.weight(1f).padding(horizontal = MM.space.s)) {
            Text("Learning", style = MM.type.display, color = c.ink, modifier = Modifier.semantics { heading() })
            if (examWeek) {
                Row(
                    Modifier
                        .padding(top = MM.space.xs)
                        .clip(MM.radius.pill)
                        .background(ExamWeekColors.Chip)
                        .padding(horizontal = MM.space.m, vertical = MM.space.xs)
                        .testTag("learning_exam_chip"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = ExamWeekColors.Gold, modifier = Modifier.size(MMSize.iconSmall))
                    Spacer(Modifier.width(MM.space.xs))
                    Text("Exam week", style = MM.type.caption, color = ExamWeekColors.Gold)
                }
            }
        }
        Surface(
            onClick = onSky,
            shape = MM.radius.pill,
            color = c.surface,
            border = BorderStroke(MMSize.hairline, c.line),
            modifier = Modifier.heightIn(min = MMSize.minTouch).testTag("learning_sky_button")
        ) {
            Row(
                Modifier.heightIn(min = MMSize.minTouch).padding(horizontal = MM.space.m),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = c.ink, modifier = Modifier.size(MMSize.iconSmall))
                Spacer(Modifier.width(MM.space.xs))
                Text("Your sky", style = MM.type.bodyStrong, color = c.ink)
            }
        }
    }
}

/** The one way to ask: opens Ask Learning, which searches the student's own lectures. */
@Composable
private fun AskField(onAsk: () -> Unit) {
    Surface(
        onClick = onAsk,
        shape = MM.radius.pill,
        color = MM.colors.surface,
        border = BorderStroke(MMSize.hairline, MM.colors.line),
        modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch).testTag("learning_ask")
    ) {
        Row(
            Modifier.padding(start = MM.space.l, end = MM.space.s, top = MM.space.s, bottom = MM.space.s),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MM.colors.inkSecondary, modifier = Modifier.size(MMSize.iconSmall))
            Spacer(Modifier.width(MM.space.s))
            Text(
                "Ask or find anything you've studied",
                style = MM.type.body,
                color = MM.colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** The extended "New" button, above the bar. Opens the new-session sheet. */
@Composable
private fun NewButton(onClick: () -> Unit, modifier: Modifier) {
    val c = MM.colors
    Surface(
        onClick = onClick,
        shape = MM.radius.pill,
        color = c.accent,
        contentColor = c.onAccent,
        modifier = modifier
            .padding(end = MM.space.l, bottom = MM.space.l + MMSize.minTouch)
            .heightIn(min = 56.dp)
            .testTag("learning_new")
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = MM.space.xl), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(MMSize.iconSmall))
            Spacer(Modifier.width(MM.space.s))
            Text("New", style = MM.type.bodyStrong, color = c.onAccent)
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(MM.space.xxl), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MM.colors.accent, modifier = Modifier.semantics { contentDescription = "Loading Learning" })
    }
}

@Composable
private fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, style = MM.type.heading, color = MM.colors.ink, modifier = modifier.semantics { heading() })
}

private val SpineWidth = 64.dp
private val SpineHeight = 188.dp
private val SpineNameLength = 124.dp
private val RibbonWidth = 10.dp
private val BadgeSize = 22.dp
private val AddSpineWidth = 56.dp
private val AddSpineHeight = 150.dp

/** The icon of a lecture's kind: a microphone for a recording, a play frame for a video, a book for a document. */
internal fun kindIcon(kind: LectureKind): ImageVector = when (kind) {
    LectureKind.RECORDING -> Icons.Rounded.Mic
    LectureKind.VIDEO -> Icons.Rounded.SmartDisplay
    LectureKind.SLIDES -> Icons.Rounded.AutoStories
}

/** The tint of a lecture's kind, from the theme. */
@Composable
private fun kindColors(kind: LectureKind): KindColors = when (kind) {
    LectureKind.RECORDING -> KindColors(MM.colors.accentWash, MM.colors.accent)
    LectureKind.VIDEO -> KindColors(MM.colors.goldWash, MM.colors.goldInk)
    LectureKind.SLIDES -> KindColors(MM.colors.surfaceSunk, MM.colors.inkSecondary)
}

private data class KindColors(val wash: Color, val ink: Color)

/** "Wednesday evening" from the clock, for a day line. Kept for the Learning home style's greeting. */
internal fun dayLine(dayName: String, hour: Int): String {
    val part = when (hour) {
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..20 -> "evening"
        else -> "night"
    }
    return "$dayName $part"
}

/** "5 shining · 4 growing · 2 worth a look": words, with zeros left out. */
internal fun skyCaption(sky: SkyState): String = listOf(
    sky.count(StarState.SHINING) to "shining",
    sky.count(StarState.GROWING) to "growing",
    sky.count(StarState.WORTH_A_LOOK) to "worth a look"
).filter { it.first > 0 }.joinToString(" · ") { "${it.first} ${it.second}" }.ifEmpty { skySummary(sky) }
