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

/** 37 -> 38: Zuri's batches, New marks and memory, and "doing" on a task. Tasks and notes are untouched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration37To38Test {
    private lateinit var context: Context
    private val dbName = "migration-37-38-test.db"
    private var migrated: MeetMindDatabase? = null

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        ExportedSchema.create(context.getDatabasePath(dbName), 37)
        SQLiteDatabase.openDatabase(context.getDatabasePath(dbName).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO notes (id, title, workflow, notebookId, createdAt, updatedAt, pinned, isPrivate, status, metadataJson, plainText) " +
                    "VALUES ('n1', 'Board notes', 'LECTURE', NULL, 1000, 1000, 0, 0, 'OPEN', '{}', 'Scope grew')"
            )
            db.execSQL(
                "INSERT INTO tasks (id, title, notes, kind, repeat, createdAt, updatedAt) VALUES ('t1', 'Call Lee', '', 'TASK', 'NONE', 1000, 1000)"
            )
        }
    }

    @After
    fun tearDown() {
        migrated?.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun theTablesAreAddedAndTasksSurvive() = runBlocking {
        val db = Room.databaseBuilder(context, MeetMindDatabase::class.java, dbName)
            .addMigrations(*MeetMindDatabase.ALL_MIGRATIONS).allowMainThreadQueries().build().also { migrated = it }
        assertEquals(MeetMindDatabase.VERSION, db.openHelper.readableDatabase.version)
        assertEquals("Scope grew", db.noteDao().getById("n1")?.plainText)
        assertEquals("Call Lee", db.taskDao().getById("t1")?.title)
        assertEquals(null, db.taskDao().getById("t1")?.startedAt)
        db.taskDao().setStarted("t1", 5L, 6L)
        assertEquals(5L, db.taskDao().getById("t1")?.startedAt)
        db.zuriDao().upsertBatch(ZuriBatchEntity("b1", "Paste", "ASKING", changesJson = "{}", createdAt = 1L, updatedAt = 1L))
        assertEquals(listOf("b1"), db.zuriDao().asking().map { it.id })
        // A note from before the update is not read until it changes, or the person asks.
        assertEquals(null, db.zuriDao().readOf("n1")?.hash)
        assertEquals(1000L, db.zuriDao().readOf("n1")?.at)
        assertEquals(emptyList<String>(), db.zuriDao().unread())
    }
}
