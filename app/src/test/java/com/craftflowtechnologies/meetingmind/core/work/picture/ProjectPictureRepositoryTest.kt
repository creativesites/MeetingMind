package com.craftflowtechnologies.meetingmind.core.work.picture

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Reading notes into a project's page: what is sent, what is kept, and what is never sent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectPictureRepositoryTest {
    private lateinit var app: Application
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private lateinit var repository: ProjectPictureRepository

    private class Recording(var reply: String) : LanguageModel {
        val prompts = mutableListOf<String>()
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
            prompts += prompt
            return AiResult.Success(reply)
        }
    }

    private val first = "The launch date is 14 October. We will tell the whole team about it on Monday morning at the office."
    private val second = "Change of plan: the launch date is 21 October. Please tell everyone who needs to know before Friday."

    private fun reply(date: String) = """{"facts":[{"label":"Launch date","value":"$date","quote":"launch date is $date"}]}"""

    @Before fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(app, db)
        repository = ProjectPictureRepository(db)
        project()
    }

    @After fun tearDown() = db.close()

    private suspend fun project(props: String = "{}") {
        db.notebookDao().upsert(NotebookEntity("p", "Atlas", "WORK", null, null, 1, 1, null, 0, kind = "PROJECT", propertiesJson = props))
    }

    private suspend fun write(text: String, private: Boolean = false): String {
        val note = notes.createNote(RecordingType.GENERAL, "Note", "p", isPrivate = private, useTemplate = false)
        db.noteDao().upsert(db.noteDao().getById(note.id)!!.copy(plainText = text))
        return note.id
    }

    @Test fun aNoteIsReadOnceAndAgainOnlyWhenItChanges() = runBlocking {
        val id = write(first)
        val model = Recording(reply("14 October"))
        assertEquals(ReadOutcome.READ, repository.refresh("p", model))
        assertEquals(ReadOutcome.UP_TO_DATE, repository.refresh("p", model))
        assertEquals(1, model.prompts.size)
        db.noteDao().upsert(db.noteDao().getById(id)!!.copy(plainText = second))
        model.reply = reply("21 October")
        assertEquals(ReadOutcome.READ, repository.refresh("p", model))
        assertEquals("21 October", repository.state("p")!!.picture.facts.single().current.value)
    }

    @Test fun nothingIsSentForALockedProjectOrAPrivateNote() = runBlocking {
        write(first, private = true)
        val model = Recording(reply("14 October"))
        assertEquals(ReadOutcome.UP_TO_DATE, repository.refresh("p", model))
        write(second)
        project("""{"confidential":true}""")
        assertEquals(ReadOutcome.LOCKED, repository.refresh("p", model))
        assertTrue(model.prompts.isEmpty())
    }

    @Test fun withoutACloudModelNothingIsRead() = runBlocking {
        write(first)
        assertEquals(ReadOutcome.NO_MODEL, repository.refresh("p", null))
        assertTrue(repository.state("p")!!.picture.facts.isEmpty())
        assertEquals(1, repository.state("p")!!.unread)
    }

    @Test fun aSecondNoteMakesNewsAndAChoiceSettlesIt() = runBlocking {
        write(first)
        repository.refresh("p", Recording(reply("14 October")))
        val before = repository.state("p")!!
        write(second)
        repository.refresh("p", Recording(reply("21 October")))
        val news = repository.noteChange(before)!!
        assertEquals("Your notes now disagree on launch date: 14 October or 21 October", news.lines.first())
        val state = repository.state("p")!!
        assertEquals("changed", state.picture.parts.first().key)
        repository.pick("p", state.picture.facts.single(), "14 October")
        repository.markSeen("p")
        val after = repository.state("p")!!
        assertEquals(0, after.picture.disagreements)
        assertTrue(after.picture.parts.none { it.key == "changed" })
    }
}
