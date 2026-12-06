package com.craftflowtechnologies.meetingmind.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Saving a lecture's session, concept or activity again must never delete what hangs off it. With REPLACE, SQLite
 * deletes the old row first and the foreign keys cascade: pausing a lecture erased its questions, attempts and
 * review schedules.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LearningUpsertKeepsProgressTest {
    private lateinit var db: MeetMindDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO notes (id, title, workflow, notebookId, createdAt, updatedAt, pinned, isPrivate, status, metadataJson, plainText) " +
                "VALUES ('n1', 'Enzymes', 'LECTURE', NULL, 1000, 1000, 0, 0, 'OPEN', '{}', 'Km')"
        )
        runBlocking {
            db.learningSessionDao().upsert(LearningSessionEntity(id = "s1", noteId = "n1", title = "Enzymes", createdAt = 1, updatedAt = 1))
            db.learningActivityDao().upsert(
                LearningActivityEntity(id = "a1", sessionId = "s1", type = "RECALL", prompt = "Km?", expectedAnswer = "Half speed", createdAt = 1, updatedAt = 1)
            )
            db.activityAttemptDao().insert(
                ActivityAttemptEntity(id = "t1", activityId = "a1", sessionId = "s1", userResponse = "Half", isCorrect = true, createdAt = 2)
            )
            db.reviewScheduleDao().upsert(
                ReviewScheduleEntity(id = "r1", activityId = "a1", sessionId = "s1", dueAt = 99, repetitionCount = 3, createdAt = 2, updatedAt = 2)
            )
        }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun savingTheSessionAgainKeepsItsQuestionsAttemptsAndSchedules() = runBlocking {
        db.learningSessionDao().upsert(
            LearningSessionEntity(id = "s1", noteId = "n1", title = "Enzymes", status = "PAUSED", createdAt = 1, updatedAt = 5)
        )
        assertEquals("PAUSED", db.learningSessionDao().getById("s1")?.status)
        assertNotNull(db.learningActivityDao().getById("a1"))
        assertEquals(1, db.activityAttemptDao().getByActivity("a1").size)
        assertEquals(3, db.reviewScheduleDao().getByActivity("a1")?.repetitionCount)
    }

    @Test
    fun savingAnActivityAgainKeepsItsAttemptsAndSchedule() = runBlocking {
        val a = db.learningActivityDao().getById("a1")!!
        db.learningActivityDao().upsert(a.copy(prompt = "What does Km tell you?", updatedAt = 5))
        assertEquals("What does Km tell you?", db.learningActivityDao().getById("a1")?.prompt)
        assertEquals(1, db.activityAttemptDao().getByActivity("a1").size)
        assertNotNull(db.reviewScheduleDao().getByActivity("a1"))
    }
}
