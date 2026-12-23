package com.craftflowtechnologies.meetingmind.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 35 -> 36: the project_pages table (S8 Make a page). Existing notes are untouched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration35To36Test {
    private lateinit var context: Context
    private val dbName = "migration-35-36-test.db"
    private var migrated: MeetMindDatabase? = null

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        ExportedSchema.create(context.getDatabasePath(dbName), 35)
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

    private fun openMigrated(): MeetMindDatabase =
        Room.databaseBuilder(context, MeetMindDatabase::class.java, dbName)
            .addMigrations(*MeetMindDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
            .also { migrated = it }

    @Test
    fun theChainPasses36AndAddsTheTable() {
        val db = openMigrated()
        assertTrue(MeetMindDatabase.VERSION >= 36)
        assertEquals(MeetMindDatabase.VERSION, db.openHelper.readableDatabase.version)
        val tables = db.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type='table' AND name='project_pages'")
        assertTrue(tables.moveToFirst())
        tables.close()
    }

    @Test
    fun existingNotesSurvive() = runBlocking {
        val db = openMigrated()
        val note = db.noteDao().getById("n1")
        assertEquals("Board notes", note?.title)
    }

    @Test
    fun pagesCanBeSavedAndReadBack() = runBlocking {
        val dao = openMigrated().projectPageDao()
        dao.upsert(
            ProjectPageEntity(
                id = "p1", projectId = "atlas", title = "Board status", purpose = "BOARD",
                specJson = "{\"components\":[]}", createdAt = 1000, updatedAt = 1000
            )
        )
        assertEquals(1, dao.countForProject("atlas"))
        assertEquals("BOARD", dao.getById("p1")?.purpose)
        dao.delete("p1")
        assertEquals(0, dao.countForProject("atlas"))
    }
}
