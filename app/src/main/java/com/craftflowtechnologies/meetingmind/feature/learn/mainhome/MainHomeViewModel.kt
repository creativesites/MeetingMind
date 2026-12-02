package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.model.LearningActivity
import com.craftflowtechnologies.meetingmind.core.repository.LearningRepository
import com.craftflowtechnologies.meetingmind.feature.learn.StudyHomeState
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningFormat
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeBuilder
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningHomeSource
import com.craftflowtechnologies.meetingmind.feature.learn.home.LearningInputs
import com.craftflowtechnologies.meetingmind.feature.learn.home.inputs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * The Learn home style. Merges the study state, the Learning data, the class timetable and today's
 * calendar into [MainHomeState]. It re-reads the clock and the timetable every minute, and on
 * [refresh] (after a permission or a timetable change). `null` until the first build.
 */
class MainHomeViewModel(
    study: Flow<StudyHomeState>,
    source: LearningHomeSource,
    private val timetable: () -> ClassTimetable,
    private val calendarToday: suspend (dayStart: Long, dayEnd: Long) -> List<CalendarEvent>,
    private val calendarGranted: () -> Boolean,
    private val warmUps: suspend (LearningInputs) -> Map<String, List<LearningActivity>> = { emptyMap() },
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val format: LearningFormat = LearningFormat.system()
) : ViewModel() {

    private val _state = MutableStateFlow<MainHomeState?>(null)
    val state: StateFlow<MainHomeState?> = _state.asStateFlow()

    private val manual = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            val minutes = flow { while (true) { emit(Unit); delay(MINUTE_MS) } }
            combine(study, source.inputs(), minutes, manual) { s, inputs, _, _ -> s to inputs }
                .collect { (studyState, inputs) -> _state.value = build(studyState, inputs) }
        }
    }

    /** Re-reads the timetable and the calendar now, e.g. after the learner adds class times. */
    fun refresh() {
        manual.value = manual.value + 1
    }

    private suspend fun build(studyState: StudyHomeState, inputs: LearningInputs): MainHomeState {
        val at = now()
        val day = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val granted = calendarGranted()
        return MainHomeBuilder.build(
            MainHomeInput(
                now = at,
                zone = zone,
                study = studyState,
                home = LearningHomeBuilder.build(studyState, inputs, at, format),
                inputs = inputs,
                timetable = timetable(),
                calendarEvents = if (granted) calendarToday(dayStart, dayEnd) else emptyList(),
                calendarGranted = granted,
                warmUpActivities = warmUps(inputs),
                format = format
            )
        )
    }

    private companion object {
        const val MINUTE_MS = 60_000L
    }
}

/**
 * The activities of each course's latest lecture, for the warm-up. One read per course that has a
 * lecture with a lesson; a course without one has no entry.
 */
suspend fun warmUpActivities(repo: LearningRepository, inputs: LearningInputs): Map<String, List<LearningActivity>> {
    val out = HashMap<String, List<LearningActivity>>()
    inputs.courses.forEach { course ->
        val latest = inputs.lectures
            .filter { it.sessionId != null && (it.notebookId == course.notebook.id || it.sessionId in course.sessionIds) }
            .maxByOrNull { it.updatedAt }
            ?: return@forEach
        val sessionId = latest.sessionId ?: return@forEach
        repo.getSessionDetail(sessionId)?.let { out[course.notebook.id] = it.activities }
    }
    return out
}
