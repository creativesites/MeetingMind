package com.craftflowtechnologies.meetingmind.core.notes

import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoteOpenViewTest {

    private lateinit var store: NoteOpenViewStore

    @Before
    fun setUp() {
        ApplicationProvider.getApplicationContext<android.app.Application>()
            .getSharedPreferences(NoteOpenViewStore.PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        store = NoteOpenViewStore.from(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        store.recordStayed(RecordingType.MEETING)
    }

    @Test
    fun defaultsAreTranscriptForDictationAndJournalOtherwiseNotes() {
        assertEquals(NoteOpenView.TRANSCRIPT, NoteOpenViews.defaultFor(RecordingType.DICTATION))
        assertEquals(NoteOpenView.TRANSCRIPT, NoteOpenViews.defaultFor(RecordingType.JOURNAL))
        assertEquals(NoteOpenView.NOTES, NoteOpenViews.defaultFor(RecordingType.MEETING))
        assertEquals(NoteOpenView.NOTES, NoteOpenViews.defaultFor(RecordingType.SERMON))
        RecordingType.entries.forEach { type ->
            assert(NoteOpenViews.defaultFor(type) != NoteOpenView.ASK) { "ASK is never a default: $type" }
        }
    }

    @Test
    fun preferredIsDefaultUntilSaved() {
        assertEquals(NoteOpenView.TRANSCRIPT, store.preferred(RecordingType.DICTATION))
        store.setPreferred(RecordingType.DICTATION, NoteOpenView.ASK)
        assertEquals(NoteOpenView.ASK, store.preferred(RecordingType.DICTATION))
        assertEquals(NoteOpenView.NOTES, store.preferred(RecordingType.MEETING))
    }

    @Test
    fun preferenceIsPerType() {
        store.setPreferred(RecordingType.MEETING, NoteOpenView.TRANSCRIPT)
        assertEquals(NoteOpenView.TRANSCRIPT, store.preferred(RecordingType.MEETING))
        assertEquals(NoteOpenView.TRANSCRIPT, store.preferred(RecordingType.JOURNAL))
        assertEquals(NoteOpenView.NOTES, store.preferred(RecordingType.SERMON))
    }

    @Test
    fun threeStraightSwitchesToSameViewSuggestIt() {
        val type = RecordingType.MEETING
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        assertNull(store.suggestion(type))
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        assertEquals(NoteOpenView.TRANSCRIPT, store.suggestion(type))
    }

    @Test
    fun switchingToADifferentViewRestartsTheStreak() {
        val type = RecordingType.MEETING
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        store.recordSwitch(type, NoteOpenView.ASK)
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        assertNull(store.suggestion(type))
    }

    @Test
    fun stayingOnPreferredViewResetsTheStreak() {
        val type = RecordingType.MEETING
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        store.recordStayed(type)
        store.recordSwitch(type, NoteOpenView.TRANSCRIPT)
        assertNull(store.suggestion(type))
    }

    @Test
    fun acceptingASuggestionSetsItAsDefaultAndClearsTheStreak() {
        val type = RecordingType.MEETING
        repeat(3) { store.recordSwitch(type, NoteOpenView.TRANSCRIPT) }
        store.setPreferred(type, NoteOpenView.TRANSCRIPT)
        assertEquals(NoteOpenView.TRANSCRIPT, store.preferred(type))
        assertNull(store.suggestion(type))
    }

    @Test
    fun declineStopsSuggestionsForThatTypeOnly() {
        repeat(3) { store.recordSwitch(RecordingType.MEETING, NoteOpenView.TRANSCRIPT) }
        store.decline(RecordingType.MEETING)
        assertNull(store.suggestion(RecordingType.MEETING))
        repeat(3) { store.recordSwitch(RecordingType.MEETING, NoteOpenView.TRANSCRIPT) }
        assertNull(store.suggestion(RecordingType.MEETING))

        repeat(3) { store.recordSwitch(RecordingType.SERMON, NoteOpenView.TRANSCRIPT) }
        assertEquals(NoteOpenView.TRANSCRIPT, store.suggestion(RecordingType.SERMON))
    }

    @Test
    fun switchingToPreferredViewIsNotASuggestion() {
        val type = RecordingType.DICTATION
        repeat(4) { store.recordSwitch(type, NoteOpenView.TRANSCRIPT) }
        assertNull(store.suggestion(type))
    }
}
