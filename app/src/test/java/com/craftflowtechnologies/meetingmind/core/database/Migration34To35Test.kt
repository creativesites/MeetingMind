package com.craftflowtechnologies.meetingmind.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.model.ActivityExtras
import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 34 -> 35: exam-style question extras on learning activities. Existing activities keep their content. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration34To35Test {
    private lateinit var context: Context
    private val dbName = "migration-34-35-test.db"
    private var migrated: MeetMindDatabase? = null

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        ExportedSchema.create(context.getDatabasePath(dbName), 34)
        SQLiteDatabase.openDatabase(context.getDatabasePath(dbName).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO notes (id, title, workflow, notebookId, createdAt, updatedAt, pinned, isPrivate, status, metadataJson, plainText) " +
                    "VALUES ('n1', 'Enzymes', 'LECTURE', NULL, 1000, 1000, 0, 0, 'OPEN', '{}', 'Km is half speed')"
            )
            db.execSQL(
                "INSERT INTO learning_sessions (id, noteId, title, createdAt, updatedAt) VALUES ('s1', 'n1', 'Enzymes', 1000, 1000)"
            )
            db.execSQL(
                "INSERT INTO learning_activities (id, sessionId, type, prompt, expectedAnswer, createdAt, updatedAt) " +
                    "VALUES ('a1', 's1', 'RECALL', 'What does Km tell you?', 'The substrate level at half Vmax', 1000, 1000)"
            )
            // The rejected template cards and a placeholder concept, as older builds wrote them.
            db.execSQL(
                "INSERT INTO learning_activities (id, sessionId, type, prompt, expectedAnswer, createdAt, updatedAt) VALUES " +
                    "('t1', 's1', 'RECALL', 'Define **Km** and explain its significance in Enzymes.', 'x', 1000, 1000), " +
                    "('t2', 's1', 'MULTIPLE_CHOICE', 'Which of the following best describes Km in Enzymes?', 'x', 1000, 1000), " +
                    "('t3', 's1', 'RECALL', 'Explain the significance of Vmax in this context.', 'x', 1000, 1000)"
            )
            db.execSQL(
                "INSERT INTO learning_concepts (id, sessionId, name, definition, createdAt, updatedAt) VALUES " +
                    "('c_bad', 's1', 'Enzyme', 'Key concept introduced in lecture regarding Enzyme.', 1000, 1000), " +
                    "('c_ok', 's1', 'Km', 'The substrate level at half Vmax.', 1000, 1000)"
            )
            db.execSQL(
                "INSERT INTO learning_activities (id, sessionId, conceptId, type, prompt, expectedAnswer, createdAt, updatedAt) VALUES " +
                    "('t4', 's1', 'c_bad', 'RECALL', 'What is an enzyme?', 'x', 1000, 1000)"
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
    fun existingActivitiesSurviveWithNoExtras() = runBlocking {
        val db = openMigrated()
        // The chain now runs on to the current schema (36 adds project_pages); this step must still reach VERSION.
        assertEquals(MeetMindDatabase.VERSION, db.openHelper.readableDatabase.version)
        val a = db.learningActivityDao().getById("a1")!!.toDomain()
        assertEquals("What does Km tell you?", a.prompt)
        assertEquals(ActivityExtras.NONE, a.extras)
    }

    @Test
    fun rejectedTemplateCardsAndPlaceholderConceptsAreDismissedNotDeleted() = runBlocking {
        val db = openMigrated()
        val acts = db.learningActivityDao()
        listOf("t1", "t2", "t3", "t4").forEach { id ->
            assertEquals("$id dismissed", true, acts.getById(id)!!.isDismissed)
        }
        assertEquals(false, acts.getById("a1")!!.isDismissed)
        assertEquals(true, db.learningConceptDao().getById("c_bad")!!.isDismissed)
        assertEquals(false, db.learningConceptDao().getById("c_ok")!!.isDismissed)
    }

    @Test
    fun workedProblemExtrasRoundTrip() = runBlocking {
        val db = openMigrated()
        val dao = db.learningActivityDao()
        val old = dao.getById("a1")!!.toDomain()
        val extras = ActivityExtras(
            numericAnswer = 75.0, unit = "µmol/min", tolerance = 0.5,
            steps = listOf("v = 100 × 6 ÷ (2 + 6)", "v = 600 ÷ 8", "v = 75 µmol/min"),
            sourceMs = 842_000L, kind = "WORKED"
        )
        dao.upsert(LearningActivityEntity.fromDomain(old.copy(id = "a2", type = LearningActivityType.WORKED_PROBLEM, extras = extras)))
        val back = dao.getById("a2")!!.toDomain()
        assertEquals(extras, back.extras)
        assertEquals(LearningActivityType.WORKED_PROBLEM, back.type)
    }
}
