package com.craftflowtechnologies.meetingmind.feature.work

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.automation.AutopilotWorkspace
import com.craftflowtechnologies.meetingmind.ai.work.ChangeSetStore
import com.craftflowtechnologies.meetingmind.ai.work.FridaySweep
import com.craftflowtechnologies.meetingmind.ai.work.FridaySweepPrefs
import com.craftflowtechnologies.meetingmind.ai.work.FridaySweepScheduler
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkStatsRepository
import com.craftflowtechnologies.meetingmind.feature.work.changes.ChangeReviewController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Friday wrap (Insights): the week's numbers from [WorkStatsRepository], the per-project Friday
 * sweep switches, and the sweep's review. The screen is free; the sweep itself is gated, so a Free
 * account sees the card locked and nothing is prepared for it.
 */
class FridayWrapViewModel(application: Application) : AndroidViewModel(application) {
    private val database = MeetMindDatabase.getInstance(application)
    private val store = ChangeSetStore(application)
    private val sweepPrefs = FridaySweepPrefs(application)

    private val _state = MutableStateFlow<FridayWrapState?>(null)
    val state: StateFlow<FridayWrapState?> = _state.asStateFlow()

    private val _controller = MutableStateFlow<ChangeReviewController?>(null)
    /** The open sweep review, if any. The screen shows its sheet while this is set. */
    val controller: StateFlow<ChangeReviewController?> = _controller.asStateFlow()

    private fun unlocked(): Boolean = AutopilotWorkspace.isUnlocked(getApplication())

    fun load(now: Long = System.currentTimeMillis()) = viewModelScope.launch {
        val built = withContext(Dispatchers.IO) {
            val stats = WorkStatsRepository(database)
            val wrap = stats.weekWrap(trackedMinutes = null, now = now)
            val projects = database.workDao().observeProjects().first().map { with(NoteCodec) { it.toDomain() } }
            val sweepOn = sweepPrefs.projects()
            val pending = projects
                .associate { it.id to (store.get(FridaySweep.key(it.id))?.changes?.size ?: 0) }
                .filterValues { it > 0 }
            FridayWrapStateBuilder.build(
                wrap = wrap,
                momentum = stats.momentum(now),
                streak = stats.streak(now),
                locked = !unlocked(),
                projects = projects.map { it.id to it.name },
                sweepOn = sweepOn.filter { id -> projects.any { it.id == id } }.toSet(),
                pending = pending
            )
        }
        _state.value = built
    }

    /** Turns the Friday sweep on or off for one project. Ignored while locked. */
    fun setSweep(projectId: String, enabled: Boolean) = viewModelScope.launch {
        if (!unlocked()) return@launch
        withContext(Dispatchers.IO) {
            sweepPrefs.setEnabled(projectId, enabled)
            FridaySweepScheduler.sync(getApplication())
        }
        load()
    }

    /** Opens the review for one project's prepared sweep. Nothing is applied until the person taps Apply. */
    fun openSweep(projectId: String) = viewModelScope.launch {
        val app = getApplication<Application>()
        val review = ChangeReviewController(database, NoteRepository(app, database), store, FridaySweep.key(projectId))
        withContext(Dispatchers.IO) { review.load(allowed = unlocked()) }
        _controller.value = review
    }

    fun closeSweep() {
        _controller.value = null
        load()
    }
}
