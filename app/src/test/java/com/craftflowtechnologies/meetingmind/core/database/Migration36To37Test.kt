package com.craftflowtechnologies.meetingmind.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 36 -> 37: the note_knowledge table (what was read in each note). Notes are untouched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration36To37Test {
    private lateinit var context: Context
    private val dbName = "migration-36-37-test.db"
    private var migrated: MeetMindDatabase? = null

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        ExportedSchema.create(context.getDatabasePath(dbName), 36)
        SQLiteDatabase.openDatabase(context.getDatabasePath(dbName).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO notes (id, title, workflow, notebookId, createdAt, updatedAt, pinned, isPrivate, status, metadataJson, plainText) " +
                    "VALUES ('n1', 'Board notes', 'LECTURE', NULL, 1000, 1000, 0, 0, 'OPEN', '{}', 'Scope grew')"
            )
        }
    }

    @After
    fun tearDown() {
        migrated?.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun theTableIsAddedAndNotesSurvive() = runBlocking {
        val db = Room.databaseBuilder(context, MeetMindDatabase::class.java, dbName)
            .addMigrations(*MeetMindDatabase.ALL_MIGRATIONS).allowMainThreadQueries().build().also { migrated = it }
        assertEquals(MeetMindDatabase.VERSION, db.openHelper.readableDatabase.version)
        assertEquals("Scope grew", db.noteDao().getById("n1")?.plainText)
        db.noteKnowledgeDao().upsert(NoteKnowledgeEntity("n1", "h", "{}", 1L))
        assertEquals(listOf("h"), db.noteKnowledgeDao().forNotes(listOf("n1")).map { it.contentHash })
    }
}
