package com.craftflowtechnologies.meetingmind.feature.personal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.practice.Practice
import com.craftflowtechnologies.meetingmind.core.practice.PracticeGrowth
import com.craftflowtechnologies.meetingmind.core.practice.PracticeRepository
import com.craftflowtechnologies.meetingmind.core.practice.Rhythm
import com.craftflowtechnologies.meetingmind.core.repository.NoteContent
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenQuestions
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenTime
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The garden's state: practices as plants, this week's reflections as fireflies, ideas in the jar,
 * and the clock that decides the sky. Everything here stays on the phone.
 */
class PersonalViewModel(app: Application) : AndroidViewModel(app) {
    private val db = MeetMindDatabase.getInstance(app)
    private val practices = PracticeRepository(
        db, onRemindersChanged = { com.craftflowtechnologies.meetingmind.core.tasks.TaskReminders.sync(app) }
    )
    private val notes = NoteRepository(app, db)
    private val zone: ZoneId = ZoneId.systemDefault()

    /** Ticks each minute so the sky turns and "today" moves on at midnight. */
    private val clock = flow {
        while (true) {
            emit(LocalDateTime.now(zone))
            delay(60_000)
        }
    }

    /** Recent talk and how-to notes, with the lines in their "try this" sections. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val packetSources = notes.observeNotesForWorkflows(SeedPackets.WORKFLOWS).mapLatest { list ->
        list.filterNot { NoteContent.isDraft(it) }.sortedByDescending { it.createdAt }.take(SeedPackets.MAX_PACKETS).mapNotNull { note ->
            // A note that can't be read is skipped; a cancelled load (a newer list arrived) is not swallowed.
            val doc = try { notes.getDocument(note.id) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }
                ?: return@mapNotNull null
            val lines = SeedPackets.lines(doc.blocks.map { SeedPackets.Line(it.sectionKey, it.type.name, it.content.text) })
            if (lines.isEmpty()) null else Triple(note, lines, note.workflow)
        }
    }

    /** Everything that belongs to Personal, newest first: the source of the lights, the jar and Recent. */
    private val personalNotes = notes.observeNotesForWorkflows(PERSONAL_WORKFLOWS)

    private val reflectionsAndIdeas = combine(personalNotes, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hidden) { all, journalHidden ->
        val kept = all.filterNot { NoteContent.isDraft(it) }
        // The lights only count; Recent shows titles, so journal pages leave it while the journal is locked.
        val shown = com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.filter(kept, journalHidden) { it.workflow.name }
        Triple(kept.filter { it.workflow in REFLECTIONS }, kept.filter { it.workflow == RecordingType.IDEA }, shown.sortedByDescending { it.createdAt }.take(RECENT_COUNT))
    }

    val state: StateFlow<PersonalUiState> = combine(
        practices.observeGarden(),
        practices.observeLetGo(),
        reflectionsAndIdeas,
        packetSources,
        clock
    ) { garden, letGo, (reflections, ideas, recent), sources, now ->
        val today = now.toLocalDate()
        val weekAgo = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
        val planted = (garden + letGo).filter { it.sourceNoteId != null }.groupBy({ it.sourceNoteId!! }, { SeedPackets.key(it.title) })
        PersonalUiState(
            phase = GardenTime.phase(now.toLocalTime()),
            whenLine = GardenTime.whenLine(today, now.toLocalTime()),
            questionLabel = GardenTime.questionLabel(now.toLocalTime()),
            question = GardenQuestions.forDay(today, now.toLocalTime()),
            lights = reflections.count { it.createdAt >= weekAgo },
            answeredToday = reflections.any { it.createdAt >= today.atStartOfDay(zone).toInstant().toEpochMilli() },
            plants = garden.map { PlantMapping.toUi(it, today, zone) },
            ideas = ideas.size,
            letGo = letGo.map { PlantMapping.letGo(it) },
            packets = sources.map { (note, lines, workflow) ->
                val done = planted[note.id].orEmpty().toSet()
                SeedPacketUi(note.id, note.title.ifBlank { workflow.displayName }, workflow.displayName, lines.map { SeedUi(it, SeedPackets.key(it) in done) })
            },
            recent = recent.map { note ->
                RecentUi(
                    id = note.id,
                    title = note.title.ifBlank { note.plainText.lineSequence().firstOrNull { it.isNotBlank() }?.take(80) ?: "" },
                    kindLabel = note.workflow.displayName,
                    whenLabel = RecentWhen.label(LocalDateTime.ofInstant(Instant.ofEpochMilli(note.createdAt), zone), now),
                    kind = recentKind(note.workflow)
                )
            },
            loaded = true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PersonalUiState())

    fun plant(request: PlantRequest) = write {
        practices.plant(
            title = request.title,
            rhythm = PlantMapping.rhythm(request.rhythm),
            remindMinutes = request.nudge.minutes,
            checkInWeeks = request.checkInWeeks,
            sourceNoteId = request.sourceNoteId,
            sourceTitle = request.sourceTitle
        )
    }

    fun adjust(id: String, rhythm: PlantRhythm, nudge: PlantNudge) = write {
        practices.adjust(id, PlantMapping.rhythm(rhythm), nudge.minutes)
    }

    fun tend(id: String, done: Boolean) = write { if (done) practices.tendToday(id) else practices.untendToday(id) }
    fun keepGoing(id: String) = write { practices.keepGoing(id) }
    fun bloom(id: String) = write { practices.bloom(id) }
    fun letGo(id: String) = write { practices.letGo(id) }

    /** A garden write that a failing database (disk full, a bad row) cannot turn into a crash. */
    private fun write(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("PersonalViewModel", "A garden change was not saved", e)
        }
    }

    /** A written answer: a private journal note titled with the question, opened for typing. */
    suspend fun startWrittenAnswer(question: String): String =
        notes.createNote(workflow = RecordingType.JOURNAL, title = question, draft = true).id

    /** A blank journal entry, opened for writing; it stays a draft (and out of lists) until written in. */
    suspend fun startJournal(): String = notes.createNote(workflow = RecordingType.JOURNAL, draft = true).id

    companion object {
        /** The notes that count as a reflection, and light a firefly. */
        val REFLECTIONS = listOf(RecordingType.JOURNAL, RecordingType.REFLECTION, RecordingType.GRATITUDE)

        /** Everything that is Personal's: its own workflows, plus reflections and gratitude wherever they're filed. */
        val PERSONAL_WORKFLOWS: List<RecordingType> =
            (RecordingType.entries.filter { com.craftflowtechnologies.meetingmind.core.model.Workflows.space(it) == com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL } + REFLECTIONS).distinct()

        const val RECENT_COUNT = 6

        fun recentKind(type: RecordingType): RecentKind = when (type) {
            RecordingType.JOURNAL, RecordingType.REFLECTION, RecordingType.GRATITUDE -> RecentKind.JOURNAL
            RecordingType.IDEA -> RecentKind.IDEA
            RecordingType.VOICE_MEMO, RecordingType.DICTATION -> RecentKind.MEMO
            RecordingType.MOTIVATION, RecordingType.LIFE_SKILLS -> RecentKind.TALK
            else -> RecentKind.NOTE
        }
    }
}

/** From a stored practice to a plant on screen. Pure, so it is unit-tested on the JVM. */
object PlantMapping {

    fun toUi(p: Practice, today: LocalDate, zone: ZoneId): GardenPlantUi {
        val started = Instant.ofEpochMilli(p.startedAt).atZone(zone).toLocalDate()
        val bloomed = p.state == com.craftflowtechnologies.meetingmind.core.practice.PracticeState.BLOOMED
        val stage = PracticeGrowth.stage(p.days.size, bloomed)
        val resting = !bloomed && PracticeGrowth.resting(p.days.maxOrNull(), started, p.rhythm, today)
        val tended = today in p.days
        val week = PracticeGrowth.week(p.days, p.rhythm, started, today).map { DayDotUi(it.letter.toString(), dayState(it.state)) }
        val keptThisWeek = PracticeGrowth.keptThisWeek(p.days, today)
        val (kept, scheduled) = PracticeGrowth.window(p.days, p.rhythm, started, today)
        return GardenPlantUi(
            id = p.id,
            title = p.title,
            look = look(stage, resting, tended),
            tendedToday = tended,
            bloomed = bloomed,
            resting = resting,
            week = week,
            rhythmLine = PracticeGrowth.rhythmLine(keptThisWeek),
            rhythmLabel = p.rhythm.label,
            sourceLine = p.sourceTitle?.let { "From “$it”" },
            sourceNoteId = p.sourceNoteId,
            windowLine = when {
                bloomed -> "Part of you now"
                started == today -> "Planted today"
                scheduled == 0 -> "Its first day is coming up"
                else -> "$kept of $scheduled ${if (scheduled == 1) "day" else "days"} kept since you planted it"
            },
            checkInDue = !bloomed && PracticeGrowth.checkInDue(p.checkInAt, System.currentTimeMillis()),
            rhythm = plantRhythm(p.rhythm),
            nudge = PlantNudges.of(p.remindMinutes)
        )
    }

    fun letGo(p: Practice): LetGoUi = LetGoUi(
        id = p.id, title = p.title, keptDays = p.days.size, rhythm = plantRhythm(p.rhythm),
        nudge = PlantNudges.of(p.remindMinutes), sourceNoteId = p.sourceNoteId, sourceTitle = p.sourceTitle
    )

    fun plantRhythm(r: Rhythm): PlantRhythm = when (r) {
        Rhythm.DAILY -> PlantRhythm.DAILY
        Rhythm.WEEKDAYS -> PlantRhythm.WEEKDAYS
        Rhythm.THREE_A_WEEK -> PlantRhythm.THREE_A_WEEK
        Rhythm.WEEKLY -> PlantRhythm.WEEKLY
    }

    fun look(stage: PracticeGrowth.Stage, resting: Boolean, tended: Boolean): PlantLook = when (stage) {
        PracticeGrowth.Stage.SEED -> PlantLook(leaves = 0)
        PracticeGrowth.Stage.SPROUT -> PlantLook(leaves = 2, resting = resting, glowing = tended)
        PracticeGrowth.Stage.LEAFY -> PlantLook(leaves = 4, resting = resting, glowing = tended)
        PracticeGrowth.Stage.BUDDING -> PlantLook(leaves = 4, bud = true, resting = resting, glowing = tended)
        PracticeGrowth.Stage.BLOOM -> PlantLook(leaves = 2, bloom = true)
    }

    fun rhythm(r: PlantRhythm): Rhythm = when (r) {
        PlantRhythm.DAILY -> Rhythm.DAILY
        PlantRhythm.WEEKDAYS -> Rhythm.WEEKDAYS
        PlantRhythm.THREE_A_WEEK -> Rhythm.THREE_A_WEEK
        PlantRhythm.WEEKLY -> Rhythm.WEEKLY
    }

    private fun dayState(s: PracticeGrowth.DayState): DayState = when (s) {
        PracticeGrowth.DayState.KEPT -> DayState.KEPT
        PracticeGrowth.DayState.MISSED -> DayState.MISSED
        PracticeGrowth.DayState.TODAY -> DayState.TODAY
        PracticeGrowth.DayState.UPCOMING -> DayState.UPCOMING
        PracticeGrowth.DayState.OFF -> DayState.OFF
    }
}
