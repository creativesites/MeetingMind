package com.craftflowtechnologies.meetingmind.feature.work.home

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvents
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkStatsRepository
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The Work home's figures: the skyline, streak, momentum, Bytes and the next seven days. Read once when Work
 * opens and again on each resume ([refresh]); nothing here is recomputed in the UI.
 */
class WorkHomeViewModel(
    private val data: WorkHomeData,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val _state = MutableStateFlow(WorkHomeStats())
    val state: StateFlow<WorkHomeStats> = _state.asStateFlow()

    private var job: Job? = null

    init { refresh() }

    /** Reads every section again. A call while a load is running replaces that load. */
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = loadWorkHome(data, clock(), zone, _state.value)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                val db = MeetMindDatabase.getInstance(app)
                WorkHomeViewModel(RepoWorkHomeData(WorkStatsRepository(db), CalendarEvents(app)))
            }
        }
    }
}
