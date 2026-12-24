package com.craftflowtechnologies.meetingmind.feature.faith.sermons

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.pipeline.MeetingProcessingPipeline
import com.craftflowtechnologies.meetingmind.ai.scene.SceneMap
import com.craftflowtechnologies.meetingmind.ai.scene.SemanticActivity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.faith.ChurchChoiceStore
import com.craftflowtechnologies.meetingmind.core.faith.ChurchChoices
import com.craftflowtechnologies.meetingmind.core.faith.ChurchProfile
import com.craftflowtechnologies.meetingmind.core.faith.SermonKeys
import com.craftflowtechnologies.meetingmind.core.faith.SermonRecord
import com.craftflowtechnologies.meetingmind.core.faith.SermonRepository
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.repository.TranscriptRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class SermonsState(
    /** Newest first. */
    val sermons: List<SermonRecord> = emptyList(),
    val loaded: Boolean = false,
    /** A line about the last thing done, for the page to show once. */
    val message: String? = null,
    val writing: Boolean = false
)

/** The church and a sermon's page: reading sermons, keeping corrections and the person's choices per church. */
class SermonsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = MeetMindDatabase.getInstance(application)
    private val repository = SermonRepository(database)
    private val choices = ChurchChoiceStore.inFilesDir(application.filesDir)
    private val pipeline by lazy { MeetingProcessingPipeline(application, database) }

    private val _state = MutableStateFlow(SermonsState())
    val state: StateFlow<SermonsState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val sermons = runCatching { repository.all() }.getOrDefault(emptyList())
            _state.value = _state.value.copy(sermons = sermons, loaded = true)
        }
    }

    fun profile(church: String): ChurchProfile =
        ChurchProfile.of(church, _state.value.sermons.map { it.entry }, choices.get(church))

    fun choose(church: String, value: ChurchChoices) = choices.set(church, value)

    fun setDetails(noteId: String, church: String, gathering: String, preacher: String, series: String) {
        viewModelScope.launch {
            val notes = NoteRepository(getApplication(), database)
            listOf(SermonKeys.CHURCH to church, SermonKeys.GATHERING to gathering, SermonKeys.PREACHER to preacher, SermonKeys.SERIES to series)
                .forEach { (key, value) -> notes.setMetadata(noteId, key, value.trim()) }
            refresh()
        }
    }

    /** The person says what a part of the service was. Kept beside the recording; a retry reads it. */
    fun say(record: SermonRecord, startMs: Long, activity: SemanticActivity) {
        val audio = record.audioPath ?: return
        val map = record.scenes ?: return
        val changed = map.saying(startMs, activity)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { SceneMap.save(File(audio), changed) }
            refresh()
        }
    }

    /** Writes the sermon's notes again, from the service as it now stands. */
    fun writeAgain(record: SermonRecord) {
        val meetingId = record.meetingId ?: return
        if (_state.value.writing) return
        _state.value = _state.value.copy(writing = true, message = null)
        viewModelScope.launch {
            val message = runCatching {
                val meeting = database.meetingDao().getMeetingById(meetingId) ?: error("The recording is gone.")
                val segments = TranscriptRepository(database).getTranscriptDirect(meetingId).segments
                if (segments.isEmpty()) return@runCatching "There is no transcript to write notes from yet."
                val profile = UserPreferencesManager(getApplication()).preferencesFlow.first().processingProfile
                pipeline.regenerateFaithNotes(
                    meetingId, com.craftflowtechnologies.meetingmind.core.model.RecordingType.valueOf(meeting.recordingType), segments,
                    processingProfile = com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy.forMeeting(getApplication(), meetingId, profile)
                )
                "Sermon notes updated."
            }.getOrElse { "The notes couldn't be written: ${it.message ?: "something went wrong"}" }
            _state.value = _state.value.copy(writing = false, message = message)
            refresh()
        }
    }
}
