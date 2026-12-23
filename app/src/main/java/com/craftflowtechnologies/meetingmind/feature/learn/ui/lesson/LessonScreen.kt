package com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.stateDescription
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.LessonReading
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.aireport.AiFeature
import com.craftflowtechnologies.meetingmind.core.aireport.AiReportSource
import com.craftflowtechnologies.meetingmind.core.aireport.ReportAiAction
import com.craftflowtechnologies.meetingmind.core.ui.mm.EmptyState
import com.craftflowtechnologies.meetingmind.core.ui.mm.HeroCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.feature.learn.ExplainMode
import com.craftflowtechnologies.meetingmind.feature.learn.ExplainState
import com.craftflowtechnologies.meetingmind.feature.learn.LessonKitStatus
import com.craftflowtechnologies.meetingmind.feature.learn.LessonSection
import com.craftflowtechnologies.meetingmind.feature.learn.LessonState
import com.craftflowtechnologies.meetingmind.feature.learn.LessonTerm
import com.craftflowtechnologies.meetingmind.feature.learn.PartState
import com.craftflowtechnologies.meetingmind.feature.learn.QuickCheck
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.StressedMoment
import com.craftflowtechnologies.meetingmind.feature.learn.StudyKit
import com.craftflowtechnologies.meetingmind.feature.learn.StudyTheme
import com.craftflowtechnologies.meetingmind.feature.learn.TimeRange
import com.craftflowtechnologies.meetingmind.feature.learn.formatLectureTime
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.CheckMarkState
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.ConceptFlags
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.LegacyLesson
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.LessonAskScope
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.partStates
import com.craftflowtechnologies.meetingmind.feature.learn.lesson.stressedBySection
import com.craftflowtechnologies.meetingmind.feature.learn.ui.ask.AskCiteTarget
import com.craftflowtechnologies.meetingmind.feature.learn.ui.ask.AskSheet
import com.craftflowtechnologies.meetingmind.feature.learn.ui.ask.AskSheetScope
import com.craftflowtechnologies.meetingmind.feature.learn.ui.ask.LessonAskUi
import com.craftflowtechnologies.meetingmind.feature.learn.ui.ask.toSheetUi
import com.craftflowtechnologies.meetingmind.feature.learn.ui.common.LectureTab
import com.craftflowtechnologies.meetingmind.feature.learn.ui.common.LectureTabs
import com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson.LessonOverflowMenu
import com.craftflowtechnologies.meetingmind.ui.theme.LearningReadingFamily
import com.craftflowtechnologies.meetingmind.ui.theme.LearningTheme
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The Study lesson page, the approved study studio (design/learning-homes/StudioMath.dc.html and StudioHistory.dc.html).
 * The lecture is the page: its title, the Notes · Study · Practice tabs, the lecture in parts (tap one to jump to it),
 * "In 30 seconds", then each section: its body, its blocks (chart, formula, table...), the stressed moments said in
 * it, and its checks. A bottom bar holds Listen, "Practise · N" and Ask.
 *
 * Stateless: [state], [explain], [checkMarks] come from the view model. [openConceptId] opens the concept sheet.
 */
@Composable
fun LessonScreen(
    state: LessonState,
    explain: ExplainState,
    openConceptId: String?,
    onBack: () -> Unit,
    onPlayFrom: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onHearSummary: () -> Unit,
    onOpenConcept: (String) -> Unit,
    onCloseConcept: () -> Unit,
    onExplain: (String, ExplainMode) -> Unit,
    onQuizConcept: (String) -> Unit,
    onReportConcept: (String) -> Unit,
    onListen: () -> Unit,
    onPractice: () -> Unit,
    onAsk: () -> Unit,
    onGenerate: () -> Unit,
    onFixAudio: () -> Unit,
    modifier: Modifier = Modifier,
    /** Whether this lecture's reviews are paused (the overflow menu's Pause or Resume reviews). */
    reviewsPaused: Boolean = false,
    /** Per concept: hidden, reported, edited. The concept sheet reads it. */
    conceptFlags: Map<String, ConceptFlags> = emptyMap(),
    /** Opens the lecture's note: the Notes tab, the overflow's "Open full notes", and the note offer. */
    onOpenNote: () -> Unit = {},
    onExplainAloud: ((conceptId: String) -> Unit)? = null,
    onTogglePauseReviews: () -> Unit = {},
    /** Shares the lecture's study pack (summary, key ideas, stressed moments) to a Circle. */
    onShareStudyPack: () -> Unit = {},
    /** "Study pack after every lecture": on, and whether the learner's plan allows it. */
    autoPackOn: Boolean = false,
    autoPackOpen: Boolean = true,
    onToggleAutoPack: (Boolean) -> Unit = {},
    onOpenPremiumPlans: () -> Unit = {},
    onToggleConceptHidden: (String) -> Unit = {},
    onRenameConcept: (conceptId: String, name: String) -> Unit = { _, _ -> },
    /** Renames the lecture (and so its note). The pencil in the header. */
    onRename: () -> Unit = {},
    /** Opens Plans, for the allowance panel. Null when this build cannot sell plans: the panel then has no button. */
    onSeePlans: (() -> Unit)? = null,
    /** Per check id: a written answer's marking. */
    checkMarks: Map<String, CheckMarkState> = emptyMap(),
    /** Marks a written answer (EXPLAIN, ARGUE) for [check]. */
    onMarkAnswer: (StudyCheck, String) -> Unit = { _, _ -> },
    /** Non-null while the Ask sheet is open. */
    ask: LessonAskUi? = null,
    onAskQuestion: (String) -> Unit = {},
    onAskGeneral: (String) -> Unit = {},
    onAskScope: (LessonAskScope) -> Unit = {},
    onAskQuiz: () -> Unit = {},
    onCloseAsk: () -> Unit = {},
    /** The person's place in a long lecture. When given, the lesson reads one chapter at a time. */
    reading: LessonReading? = null,
    onReading: (LessonReading) -> Unit = {}
) {
    StudyTheme {
        val c = MM.colors
        val kit = state.kit
        val openConcept = openConceptId?.let { id -> state.concepts.firstOrNull { it.id == id } }
        val scrollState = rememberScrollState()
        val scope = rememberCoroutineScope()
        // Where the viewport and each section sit on screen. A part tap turns those into a scroll position.
        val viewportTop = remember { FloatHolder() }
        val sectionRoots = remember { mutableMapOf<Int, Float>() }
        val parts = kit?.let { partStates(it.sections, state.concepts, state.playheadMs) }.orEmpty()
        val stressedSplit = kit?.let { stressedBySection(it.sections, it.stressed) }
        // Reading a chapter at a time, once there is a lesson to read.
        val chapters = if (reading != null && state.status == LessonKitStatus.Ready) kit?.sections.orEmpty() else emptyList()
        var view by rememberSaveable { mutableStateOf(ReaderView.CHAPTER) }
        var chapter by rememberSaveable(chapters.size) { mutableStateOf((reading?.nextChapter ?: 0).coerceIn(0, maxOf(chapters.size - 1, 0))) }
        var contents by rememberSaveable { mutableStateOf(false) }
        var picked by rememberSaveable { mutableStateOf<String?>(null) }
        var noting by rememberSaveable { mutableStateOf<String?>(null) }
        fun open(index: Int) {
            chapter = index.coerceIn(0, chapters.size - 1)
            picked = null
            view = ReaderView.CHAPTER
            contents = false
            reading?.let { onReading(it.copy(chapter = chapter, chapterCount = chapters.size)) }
            scope.launch { scrollState.scrollTo(0) }
        }
        if (chapters.isNotEmpty() && reading != null) {
            LaunchedEffect(state.noteId, chapters.size) {
                // A lesson made again has new chapters: which ones were read no longer holds.
                val read = if (reading.chapterCount in listOf(0, chapters.size)) reading.read else emptySet()
                onReading(reading.copy(chapter = chapter, chapterCount = chapters.size, read = read, openedAt = System.currentTimeMillis()))
            }
        }
        Box(
            modifier.fillMaxSize().background(c.background).onGloballyPositioned { viewportTop.value = it.positionInRoot().y }
        ) {
            val top: @Composable () -> Unit = {
                LessonTopBar(
                    courseName = state.courseName,
                    reviewsPaused = reviewsPaused,
                    onBack = onBack,
                    onRename = onRename,
                    onOpenNote = onOpenNote,
                    onTogglePauseReviews = onTogglePauseReviews,
                    onShareStudyPack = onShareStudyPack,
                    autoPackOn = autoPackOn,
                    autoPackOpen = autoPackOpen,
                    onToggleAutoPack = onToggleAutoPack,
                    onOpenPremiumPlans = onOpenPremiumPlans
                )
                LessonHeader(title = state.title, metaLine = state.metaLine)
                LectureTabs(
                    selected = LectureTab.STUDY,
                    onSelect = { tab ->
                        when (tab) {
                            LectureTab.NOTES -> onOpenNote()
                            LectureTab.PRACTICE -> onPractice()
                            LectureTab.STUDY -> Unit
                        }
                    },
                    practiceCount = state.practiceCount,
                    modifier = Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.l)
                )
                if (chapters.isNotEmpty()) ReaderViewPicker(view) { view = it }
            }
            if (chapters.isNotEmpty() && view == ReaderView.TRANSCRIPT) {
                TranscriptReader(
                    lines = state.transcript,
                    onPlayFrom = onPlayFrom,
                    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                    header = { Column { top() } }
                )
            } else Column(Modifier.fillMaxSize().verticalScroll(scrollState).statusBarsPadding().navigationBarsPadding().padding(bottom = 120.dp)) {
                top()
                coveredLine(kit?.coveredUntilMs)?.let { line ->
                    StatusLine(
                        kind = StatusKind.Info,
                        text = line,
                        modifier = Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.m),
                        actionLabel = "Make it again",
                        onAction = onGenerate
                    )
                }
                if (chapters.isNotEmpty() && reading != null && kit != null) {
                    if (view == ReaderView.MINE) {
                        MyMarks(chapters, reading, ::open)
                    } else {
                        Spacer(Modifier.height(MM.space.m))
                        ChapterBar(chapters, chapter, reading.read, ::open) { contents = true }
                        ChapterBody(
                            kit = kit,
                            index = chapter.coerceIn(0, chapters.size - 1),
                            state = state,
                            part = parts.getOrElse(chapter) { PartState.NEW },
                            stressed = stressedSplit?.bySection?.getOrNull(chapter).orEmpty(),
                            unplaced = stressedSplit?.unplaced.orEmpty(),
                            reading = reading,
                            picked = picked,
                            onPick = { picked = if (picked == it) null else it },
                            onHighlight = { key, passage ->
                                onReading(reading.copy(
                                    marks = if (key in reading.marks) reading.marks - key else reading.marks + key,
                                    passages = reading.passages + (key to passage)
                                ))
                            },
                            onNote = { noting = it },
                            onAsk = onAsk,
                            onDone = {
                                val done = reading.read + chapter
                                val next = if (chapter + 1 < chapters.size) chapter + 1 else chapter
                                onReading(reading.copy(chapter = next, chapterCount = chapters.size, read = done, finishedAt = System.currentTimeMillis()))
                                chapter = next
                                picked = null
                                scope.launch { scrollState.scrollTo(0) }
                            },
                            onPrevious = { open(chapter - 1) },
                            checkMarks = checkMarks,
                            onMarkAnswer = onMarkAnswer,
                            onHearSummary = onHearSummary,
                            onPlayFrom = onPlayFrom,
                            onOpenConcept = onOpenConcept,
                            onFixAudio = onFixAudio
                        )
                    }
                } else {
                if (kit != null && kit.sections.isNotEmpty() && state.status == LessonKitStatus.Ready) {
                    PartMap(
                        sections = kit.sections,
                        states = parts,
                        stressedCount = kit.stressed.size,
                        onTap = { index ->
                            sectionRoots[index]?.let { root ->
                                val target = (root - viewportTop.value + scrollState.value - 8f).roundToInt().coerceAtLeast(0)
                                scope.launch { scrollState.animateScrollTo(target) }
                            }
                        }
                    )
                }
                LectureCard(state = state, onPlayFrom = onPlayFrom, onTogglePlay = onTogglePlay)
                if (kit != null && state.status == LessonKitStatus.Ready) {
                    LessonBody(
                        kit = kit,
                        noteId = state.noteId,
                        parts = parts,
                        unplaced = stressedSplit?.unplaced.orEmpty(),
                        bySection = stressedSplit?.bySection.orEmpty(),
                        checkMarks = checkMarks,
                        onMarkAnswer = onMarkAnswer,
                        onHearSummary = onHearSummary,
                        onPlayFrom = onPlayFrom,
                        onOpenConcept = onOpenConcept,
                        onFixAudio = onFixAudio,
                        anchorFor = { index ->
                            Modifier.onGloballyPositioned { sectionRoots[index] = it.positionInRoot().y }
                        }
                    )
                } else {
                    LessonStatusPanel(status = state.status, onGenerate = onGenerate, onOpenNote = onOpenNote, onSeePlans = onSeePlans)
                }
                }
            }
            if (contents && reading != null) ContentsSheet(chapters, chapter, reading.read, ::open) { contents = false }
            noting?.let { key ->
                val passage = chapters.getOrNull(chapter)?.let { section ->
                    paragraphs(section.body).firstOrNull { LessonReading.key(chapter, it) == key }
                }.orEmpty()
                NoteSheet(
                    passage = passage,
                    initial = reading?.notes?.get(key).orEmpty(),
                    onSave = { note ->
                        reading?.let {
                            onReading(it.copy(
                                notes = if (note.isEmpty()) it.notes - key else it.notes + (key to note),
                                passages = it.passages + (key to passage)
                            ))
                        }
                        noting = null
                    },
                    onDismiss = { noting = null }
                )
            }
            LessonBottomBar(
                practiceCount = state.practiceCount,
                onListen = onListen,
                onPractice = onPractice,
                onAsk = onAsk,
                // Above the gesture bar, not under it.
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
            )
            if (openConcept != null) {
                val id = openConcept.id
                ConceptSheet(
                    concept = openConcept,
                    explain = explain,
                    onSeePlans = onSeePlans,
                    onDismiss = onCloseConcept,
                    onPlayQuote = onPlayFrom,
                    onExplain = { onExplain(id, it) },
                    onQuizMe = { onQuizConcept(id) },
                    onNotRight = {},
                    flags = conceptFlags[id] ?: ConceptFlags(),
                    onRename = { onRenameConcept(id, it) },
                    onToggleHidden = { onToggleConceptHidden(id) },
                    onToggleReported = { onReportConcept(id) },
                    aiSource = {
                        AiReportSource(
                            AiFeature.LECTURE_NOTES,
                            listOf(openConcept.name, openConcept.definition).filter { it.isNotBlank() }.joinToString("\n"),
                            noteId = state.noteId
                        )
                    },
                    onExplainAloud = onExplainAloud?.let { open -> { open(id) } }
                )
            }
            if (ask != null) {
                AskSheet(
                    ui = ask.toSheetUi(),
                    onSeePlans = onSeePlans,
                    onQuestion = onAskQuestion,
                    onScope = { onAskScope(if (it == AskSheetScope.COURSE) LessonAskScope.COURSE else LessonAskScope.THIS_LECTURE) },
                    onGeneral = onAskGeneral,
                    onQuiz = { onAskQuiz() },
                    onCite = { target -> if (target is AskCiteTarget.Play) onPlayFrom(target.ms) },
                    onDismiss = onCloseAsk
                )
            }
        }
    }
}

/** A mutable float that Compose does not track: the viewport's top, read when a part is tapped. */
private class FloatHolder {
    var value: Float = 0f
}

@Composable
private fun LessonTopBar(
    courseName: String?,
    reviewsPaused: Boolean,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onOpenNote: () -> Unit,
    onTogglePauseReviews: () -> Unit,
    onShareStudyPack: () -> Unit,
    autoPackOn: Boolean,
    autoPackOpen: Boolean,
    onToggleAutoPack: (Boolean) -> Unit,
    onOpenPremiumPlans: () -> Unit
) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().padding(start = MM.space.s, end = MM.space.s, top = MM.space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.ink)
        }
        Text(
            courseName.orEmpty(),
            style = MM.type.caption.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
            color = c.accent,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = MM.space.xs)
        )
        IconButton(onClick = onRename) {
            Icon(Icons.Rounded.Edit, contentDescription = "Rename this lecture", tint = c.ink)
        }
        com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(
            focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.LEARNING, tint = c.ink
        )
        LessonOverflowMenu(
            reviewsPaused = reviewsPaused,
            onOpenNotes = onOpenNote,
            onTogglePauseReviews = onTogglePauseReviews,
            onShareStudyPack = onShareStudyPack,
            autoPackOn = autoPackOn,
            autoPackOpen = autoPackOpen,
            onToggleAutoPack = onToggleAutoPack,
            onSeePlans = onOpenPremiumPlans
        )
    }
}

/** The serif title and the meta line. Titles come from the note. */
@Composable
private fun LessonHeader(title: String, metaLine: String) {
    val c = MM.colors
    Column(
        Modifier.fillMaxWidth().padding(start = MM.space.xl, end = MM.space.l, top = MM.space.s),
        verticalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        Text(
            title,
            style = MM.type.display.copy(fontFamily = LearningReadingFamily),
            color = c.ink,
            modifier = Modifier.semantics { heading() }
        )
        Text(metaLine, style = MM.type.secondary, color = c.inkSecondary)
    }
}

/** "The lecture in N parts": one dot per section, with its state. Tapping a part scrolls to that section. */
@Composable
private fun PartMap(sections: List<LessonSection>, states: List<PartState>, stressedCount: Int, onTap: (Int) -> Unit) {
    val c = MM.colors
    MMCard(
        modifier = Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.l),
        contentPadding = MM.space.l
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("The lecture in ${sections.size} parts", style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
            if (stressedCount > 0) {
                Text(stressedCountLabel(stressedCount), style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.goldInk)
            }
        }
        // Up to four parts share the width; more scroll sideways at a width where words fit whole.
        val many = sections.size > 4
        Row(
            (if (many) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth())
                .padding(top = MM.space.m),
            verticalAlignment = Alignment.Top
        ) {
            sections.forEachIndexed { i, section ->
                val state = states.getOrElse(i) { PartState.NEW }
                PartItem(
                    number = i + 1,
                    title = section.title,
                    state = state,
                    onClick = { onTap(i) },
                    modifier = if (many) Modifier.width(92.dp) else Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PartItem(number: Int, title: String, state: PartState, onClick: () -> Unit, modifier: Modifier) {
    val c = MM.colors
    val stateColor = when (state) {
        PartState.SOLID -> c.success
        PartState.CURRENT -> c.goldInk
        PartState.SHAKY -> c.warning
        PartState.NEW -> c.inkSecondary
    }
    Column(
        modifier
            .heightIn(min = MMSize.minTouch)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Part $number, $title, ${state.label}" }
            .padding(horizontal = MM.space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(MM.radius.pill)
                .background(if (state == PartState.SOLID) c.accent else c.surface, MM.radius.pill)
                .border(
                    if (state == PartState.CURRENT) 3.dp else 2.dp,
                    when (state) {
                        PartState.SOLID -> c.accent
                        PartState.CURRENT -> c.gold
                        PartState.SHAKY -> c.warning
                        PartState.NEW -> c.inkMuted
                    },
                    MM.radius.pill
                ),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                PartState.SOLID -> Icon(Icons.Rounded.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(MMSize.iconSmall))
                PartState.CURRENT -> Box(Modifier.size(10.dp).clip(MM.radius.pill).background(c.gold, MM.radius.pill))
                else -> Spacer(Modifier.size(0.dp))
            }
        }
        Text(
            title,
            style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = c.ink,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        Text(state.label, style = MM.type.caption, color = stateColor, textAlign = TextAlign.Center)
    }
}

/** The ribbon card: the whole lecture with its stressed moments, and a play or pause button. */
@Composable
private fun LectureCard(state: LessonState, onPlayFrom: (Long) -> Unit, onTogglePlay: () -> Unit) {
    val c = MM.colors
    val stressed = state.kit?.stressed?.map { it.startMs }.orEmpty()
    MMCard(
        modifier = Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.l),
        contentPadding = MM.space.l
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("The lecture, at a glance", style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
            IconButton(onClick = onTogglePlay) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause the lecture" else "Play the lecture",
                    tint = c.accent
                )
            }
        }
        LectureRibbon(
            waveform = state.waveform,
            positionMs = state.playheadMs,
            durationMs = state.durationMs,
            stressedAtMs = stressed,
            onSeek = onPlayFrom
        )
    }
}

@Composable
private fun LessonBody(
    kit: StudyKit,
    noteId: String,
    parts: List<PartState>,
    unplaced: List<StressedMoment>,
    bySection: List<List<StressedMoment>>,
    checkMarks: Map<String, CheckMarkState>,
    onMarkAnswer: (StudyCheck, String) -> Unit,
    onHearSummary: () -> Unit,
    onPlayFrom: (Long) -> Unit,
    onOpenConcept: (String) -> Unit,
    onFixAudio: () -> Unit,
    anchorFor: (Int) -> Modifier
) {
    val c = MM.colors
    val allTerms = kit.sections.flatMap { it.terms }
    Column(Modifier.fillMaxWidth().padding(top = MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.xl)) {
        HeroCard(Modifier.padding(horizontal = MM.space.l), contentPadding = MM.space.l) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("In 30 seconds", style = MM.type.bodyStrong, color = c.accent, modifier = Modifier.weight(1f))
                // The summary is AI-written, so "Report this" sits with it. A summary built from Learning's own
                // concepts (no AI) is the learner's own words, so it is not offered.
                if (kit.modelId != LegacyLesson.MODEL_ID && kit.summary.isNotBlank()) {
                    ReportAiAction(source = { AiReportSource(AiFeature.LECTURE_NOTES, kit.summary, noteId = noteId) })
                }
                PrimaryButton("Hear it", onClick = onHearSummary, leadingIcon = Icons.Rounded.PlayArrow)
            }
            Spacer(Modifier.height(MM.space.s))
            Text(linkTerms(kit.summary, allTerms, c.accent, onOpenConcept), style = MM.type.body, color = c.ink)
        }
        kit.sections.forEachIndexed { index, section ->
            SectionBlock(
                section = section,
                state = parts.getOrElse(index) { PartState.NEW },
                stressed = bySection.getOrElse(index) { emptyList() },
                checkMarks = checkMarks,
                onMarkAnswer = onMarkAnswer,
                onPlayFrom = onPlayFrom,
                onOpenConcept = onOpenConcept,
                modifier = anchorFor(index)
            )
        }
        if (unplaced.isNotEmpty()) {
            StressedFallback(unplaced, onPlayFrom)
        }
        hardToHearLine(kit.hardToHear)?.let { line ->
            StatusLine(
                kind = StatusKind.Info,
                text = line,
                modifier = Modifier.padding(horizontal = MM.space.l),
                actionLabel = "Listen and fix",
                onAction = onFixAudio
            )
        }
    }
}

/** One chapter of a long lecture: its place and length, the text to read and mark, its moments and checks, then on. */
@Composable
private fun ChapterBody(
    kit: StudyKit,
    index: Int,
    state: LessonState,
    part: PartState,
    stressed: List<StressedMoment>,
    unplaced: List<StressedMoment>,
    reading: LessonReading,
    picked: String?,
    onPick: (String) -> Unit,
    onHighlight: (key: String, passage: String) -> Unit,
    onNote: (String) -> Unit,
    onAsk: () -> Unit,
    onDone: () -> Unit,
    onPrevious: () -> Unit,
    checkMarks: Map<String, CheckMarkState>,
    onMarkAnswer: (StudyCheck, String) -> Unit,
    onHearSummary: () -> Unit,
    onPlayFrom: (Long) -> Unit,
    onOpenConcept: (String) -> Unit,
    onFixAudio: () -> Unit
) {
    val c = MM.colors
    val section = kit.sections[index]
    val last = index == kit.sections.size - 1
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MM.space.l)) {
        Column(Modifier.padding(horizontal = MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            Text(chapterLine(index, kit.sections), style = MM.type.caption, color = c.inkSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Text(
                    section.title,
                    style = MM.type.title.copy(fontFamily = LearningReadingFamily),
                    color = c.ink,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                PartChip(part)
            }
            section.startMs?.takeIf { it > 0 && state.durationMs > 0 }?.let { from ->
                TextAction("Hear this chapter", onClick = { onPlayFrom(from) })
            }
        }
        if (index == 0 && kit.summary.isNotBlank()) {
            HeroCard(Modifier.padding(horizontal = MM.space.l), contentPadding = MM.space.l) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("The whole lecture, briefly", style = MM.type.bodyStrong, color = c.accent, modifier = Modifier.weight(1f))
                    if (kit.modelId != LegacyLesson.MODEL_ID) {
                        ReportAiAction(source = { AiReportSource(AiFeature.LECTURE_NOTES, kit.summary, noteId = state.noteId) })
                    }
                    PrimaryButton("Hear it", onClick = onHearSummary, leadingIcon = Icons.Rounded.PlayArrow)
                }
                Spacer(Modifier.height(MM.space.s))
                Text(linkTerms(kit.summary, kit.sections.flatMap { it.terms }, c.accent, onOpenConcept), style = MM.type.body, color = c.ink)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.s)) {
            paragraphs(section.body).forEachIndexed { p, text ->
                val key = LessonReading.key(index, text)
                val marked = key in reading.marks
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(MM.radius.small)
                        .background(if (marked) c.goldWash else Color.Transparent, MM.radius.small)
                        .clickable(onClickLabel = "Highlight or add a note") { onPick(key) }
                        .semantics { if (marked) stateDescription = "Highlighted" }
                        .padding(horizontal = MM.space.s, vertical = MM.space.s)
                        .testTag("lesson_paragraph_$p")
                ) {
                    Text(linkTerms(text, section.terms, c.accent, onOpenConcept), style = MM.type.body, color = c.ink)
                    reading.notes[key]?.let { Text("Your note: $it", style = MM.type.secondary, color = c.goldInk) }
                    if (picked == key) {
                        Row(horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
                            TextAction(if (marked) "Remove highlight" else "Highlight", onClick = { onHighlight(key, text) })
                            TextAction("Note", onClick = { onNote(key) })
                            TextAction("Ask", onClick = onAsk)
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.m)) {
            section.blocks.forEach { StudyBlockView(it, onPlayFrom) }
            stressed.forEach { StressedQuote(it, onPlayFrom) }
            if (section.checks.isNotEmpty()) {
                section.checks.forEach { check ->
                    StudyCheckCard(
                        check = check,
                        mark = checkMarks[check.id] ?: CheckMarkState(),
                        onMark = { answer -> onMarkAnswer(check, answer) },
                        onPlayFrom = onPlayFrom
                    )
                }
            } else {
                section.quickCheck?.let { QuickCheckCard(it) }
            }
        }
        if (last && unplaced.isNotEmpty()) StressedFallback(unplaced, onPlayFrom)
        if (last) {
            hardToHearLine(kit.hardToHear)?.let { line ->
                StatusLine(
                    kind = StatusKind.Info,
                    text = line,
                    modifier = Modifier.padding(horizontal = MM.space.l),
                    actionLabel = "Listen and fix",
                    onAction = onFixAudio
                )
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            val done = index in reading.read
            PrimaryButton(
                text = when {
                    !last -> "Done. Next: ${kit.sections[index + 1].title}"
                    done -> "Lecture read"
                    else -> "Finish the lecture"
                },
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().testTag("lesson_chapter_done")
            )
            if (index > 0) SecondaryButton("Previous chapter", onClick = onPrevious)
        }
    }
}

/** One section: its number, serif heading and state, its body, blocks, stressed moments, then its checks. */
@Composable
private fun SectionBlock(
    section: LessonSection,
    state: PartState,
    stressed: List<StressedMoment>,
    checkMarks: Map<String, CheckMarkState>,
    onMarkAnswer: (StudyCheck, String) -> Unit,
    onPlayFrom: (Long) -> Unit,
    onOpenConcept: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = MM.space.l),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Text(
                "%02d".format(section.index),
                style = MM.type.caption.copy(fontFamily = FontFamily.Monospace),
                color = c.accent
            )
            Text(
                section.title,
                style = MM.type.title.copy(fontFamily = LearningReadingFamily),
                color = c.ink,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            PartChip(state)
        }
        Text(linkTerms(section.body, section.terms, c.accent, onOpenConcept), style = MM.type.body, color = c.ink)
        section.blocks.forEach { block -> StudyBlockView(block, onPlayFrom) }
        stressed.forEach { moment -> StressedQuote(moment, onPlayFrom) }
        if (section.checks.isNotEmpty()) {
            section.checks.forEach { check ->
                StudyCheckCard(
                    check = check,
                    mark = checkMarks[check.id] ?: CheckMarkState(),
                    onMark = { answer -> onMarkAnswer(check, answer) },
                    onPlayFrom = onPlayFrom
                )
            }
        } else {
            section.quickCheck?.let { QuickCheckCard(it) }
        }
    }
}

/** The state chip beside a section heading. The word is the state's label; colour is never the only cue. */
@Composable
private fun PartChip(state: PartState) {
    val c = MM.colors
    val palette = LearningTheme.colors
    val (wash, ink) = when (state) {
        PartState.SOLID -> palette.successWash to c.success
        PartState.CURRENT -> c.goldWash to c.goldInk
        PartState.SHAKY -> palette.clayWash to c.warning
        PartState.NEW -> c.surfaceSunk to c.inkSecondary
    }
    Text(
        state.label,
        style = MM.type.caption.copy(fontWeight = FontWeight.Bold),
        color = ink,
        modifier = Modifier
            .clip(MM.radius.small)
            .background(wash, MM.radius.small)
            .padding(horizontal = MM.space.s, vertical = MM.space.xs)
    )
}

/** A stressed moment said inside a section: its play button, the lecturer's words, and why it counts. */
@Composable
private fun StressedQuote(moment: StressedMoment, onPlayFrom: (Long) -> Unit) {
    val c = MM.colors
    val time = formatLectureTime(moment.startMs)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.m), verticalAlignment = Alignment.Top) {
        SecondaryButton(
            text = time,
            onClick = { onPlayFrom(moment.startMs) },
            modifier = Modifier.semantics { contentDescription = "Play from $time" },
            leadingIcon = Icons.Rounded.PlayArrow
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            Text(
                "“${moment.quote}”",
                style = MM.type.body.copy(fontStyle = FontStyle.Italic, fontFamily = LearningReadingFamily),
                color = c.ink
            )
            Text(moment.reason.label, style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.goldInk)
        }
    }
}

/** Stressed moments that fall in no section, kept on the page under their own heading. */
@Composable
private fun StressedFallback(moments: List<StressedMoment>, onPlayFrom: (Long) -> Unit) {
    val c = MM.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = MM.space.l),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            FourPointStar(color = c.gold, dimension = 14.dp)
            Text("What your lecturer stressed", style = MM.type.heading, color = c.ink, modifier = Modifier.semantics { heading() })
        }
        moments.forEach { moment -> StressedQuote(moment, onPlayFrom) }
    }
}

/** One folded recall question. Reveal shows the answer inline; the local state is enough here. */
@Composable
private fun QuickCheckCard(check: QuickCheck) {
    val c = MM.colors
    var revealed by rememberSaveable(check.prompt) { mutableStateOf(false) }
    MMCard(contentPadding = MM.space.l) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = c.accent, modifier = Modifier.size(MMSize.iconSmall))
            Text("Quick check", style = MM.type.bodyStrong, color = c.accent)
        }
        Text(check.prompt, style = MM.type.bodyStrong, color = c.ink)
        if (revealed) {
            Text("Answer", style = MM.type.caption, color = c.inkMuted)
            Text(check.answer, style = MM.type.body, color = c.ink)
        } else {
            SecondaryButton("Reveal", onClick = { revealed = true })
        }
    }
}

/** What the page shows instead of the lesson while it is not ready. Each state says what happened, plainly. */
@Composable
private fun LessonStatusPanel(status: LessonKitStatus, onGenerate: () -> Unit, onOpenNote: () -> Unit, onSeePlans: (() -> Unit)?) {
    when (status) {
        is LessonKitStatus.Generating -> GeneratingPanel(status.step)
        LessonKitStatus.Ready -> GeneratingPanel("Getting the lesson ready")
        // Calm, never a dead end: the note and practice still open from the page.
        is LessonKitStatus.AllowanceUsedUp -> AllowanceUsedUpPanel(
            resetsAtMs = status.resetsAtMs,
            onSeePlans = onSeePlans,
            modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.xl)
        )
        // Said plainly, and the note is still one tap away.
        is LessonKitStatus.NeedsAi -> EmptyState(
            title = "Set up AI to make this lesson",
            body = status.message,
            modifier = Modifier.padding(top = MM.space.xl),
            action = { SecondaryButton("Open the note", onClick = onOpenNote) }
        )
        is LessonKitStatus.Failed -> EmptyState(
            title = "This lesson didn't finish",
            body = status.message,
            modifier = Modifier.padding(top = MM.space.xl),
            action = { SecondaryButton("Try again", onClick = onGenerate) }
        )
        LessonKitStatus.NoTranscript -> EmptyState(
            title = "No words to read yet",
            body = "This lecture is still being processed, or nothing was heard. The lesson appears once there are words to work from.",
            modifier = Modifier.padding(top = MM.space.xl),
            action = { SecondaryButton("Open the note", onClick = onOpenNote) }
        )
    }
}

/** A calm, static skeleton while the lesson is made. No animation: the caption says what is happening. */
@Composable
private fun GeneratingPanel(step: String) {
    val c = MM.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xl),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Text("Making your lesson", style = MM.type.heading, color = c.ink, modifier = Modifier.semantics { heading() })
        Text(step, style = MM.type.secondary, color = c.inkSecondary)
        listOf(1f, 0.85f, 0.6f).forEach { fraction ->
            Box(
                Modifier.fillMaxWidth(fraction).height(14.dp).clip(MM.radius.small).background(c.track)
            )
        }
    }
}

/** The bottom bar: Listen, the one strong Practice pill with its count, and Ask (Zuri's orb). */
@Composable
private fun LessonBottomBar(
    practiceCount: Int,
    onListen: () -> Unit,
    onPractice: () -> Unit,
    onAsk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val floating = with(MM.elevation) { Modifier.floatingShadow(MM.radius.pill) }
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = MM.space.m, end = MM.space.m, bottom = MM.space.l)
            .then(floating)
            .background(c.surfaceRaised, MM.radius.pill)
            .border(MMSize.hairline, c.line, MM.radius.pill)
            .height(68.dp)
            .padding(horizontal = MM.space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        BarItem(label = "Listen", onClick = onListen, modifier = Modifier.width(76.dp)) {
            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = c.ink, modifier = Modifier.size(MMSize.icon))
        }
        PrimaryButton(
            text = "Practise · $practiceCount",
            onClick = onPractice,
            modifier = Modifier.weight(1f)
        )
        BarItem(label = "Ask", onClick = onAsk, modifier = Modifier.width(76.dp)) {
            ZuriOrbGlyph(dimension = 22.dp)
        }
    }
}

@Composable
private fun BarItem(label: String, onClick: () -> Unit, modifier: Modifier, icon: @Composable () -> Unit) {
    Column(
        modifier
            .heightIn(min = MMSize.minTouch)
            .clip(MM.radius.pill)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon()
        Text(label, style = MM.type.caption, color = MM.colors.ink)
    }
}

/** Splits the honest line out so the copy is testable. Null when nothing was hard to hear. */
internal fun hardToHearLine(ranges: List<TimeRange>): String? {
    if (ranges.isEmpty()) return null
    if (ranges.size > 1) return "Parts of this recording were hard to hear. Questions skip them."
    val range = ranges.single()
    val from = range.startMs / 60_000L
    val to = ceil(range.endMs / 60_000.0).toLong()
    return "Minutes $from–$to were hard to hear. Questions skip that part."
}

internal fun stressedCountLabel(count: Int): String =
    if (count == 1) "1 stressed moment" else "$count stressed moments"

/**
 * Renders [text] with every [terms] occurrence (whole words, ignoring case) as a link that opens its concept.
 * Earlier terms win where two overlap, so a longer term is never cut in half.
 */
internal fun linkTerms(text: String, terms: List<LessonTerm>, linkColor: Color, onOpen: (String) -> Unit): AnnotatedString {
    if (text.isEmpty() || terms.isEmpty()) return AnnotatedString(text)
    class Span(val start: Int, val end: Int, val conceptId: String)
    val spans = mutableListOf<Span>()
    terms.filter { it.text.isNotBlank() }.sortedByDescending { it.text.length }.forEach { term ->
        val pattern = "(?<![\\p{L}\\p{N}])" + Regex.escape(term.text) + "(?![\\p{L}\\p{N}])"
        Regex(pattern, RegexOption.IGNORE_CASE).findAll(text).forEach { match ->
            val start = match.range.first
            val end = match.range.last + 1
            if (spans.none { start < it.end && it.start < end }) spans += Span(start, end, term.conceptId)
        }
    }
    spans.sortBy { it.start }
    return buildAnnotatedString {
        var cursor = 0
        spans.forEach { span ->
            append(text.substring(cursor, span.start))
            withLink(
                LinkAnnotation.Clickable(
                    tag = span.conceptId,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline
                        )
                    ),
                    linkInteractionListener = { onOpen(span.conceptId) }
                )
            ) {
                append(text.substring(span.start, span.end))
            }
            cursor = span.end
        }
        append(text.substring(cursor))
    }
}
