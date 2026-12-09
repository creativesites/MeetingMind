package com.craftflowtechnologies.meetingmind.core.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Write a note" creates a blank note: no type template, no template blocks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WriteNoteTest {

    private lateinit var context: Context
    private lateinit var database: MeetMindDatabase
    private lateinit var notes: NoteRepository

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, database)
    }
    @After fun tearDown() = database.close()

    @Test fun `Write a note creates no template blocks, only the empty line to write on`() = runBlocking {
        val note = notes.createBlankNote(null)
        val blocks = notes.getDocument(note.id)!!.blocks
        assertEquals(listOf(NoteBlockType.PARAGRAPH), blocks.map { it.type })
        assertTrue(blocks.single().content.isEmpty)
        assertTrue(blocks.none { it.sectionKey != null })
    }

    @Test fun `a template note still gets its sections, so the blank case is a real change`() = runBlocking {
        val templated = notes.createNote(workflow = RecordingType.MEETING, useTemplate = true)
        assertTrue(notes.getDocument(templated.id)!!.blocks.any { it.type == NoteBlockType.HEADING_2 })
    }
}
