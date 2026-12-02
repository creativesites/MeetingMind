package com.craftflowtechnologies.meetingmind.feature.learn

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.learning.StudyModelSource
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.routing.ResolvedLanguageModel
import com.craftflowtechnologies.meetingmind.core.database.LearningActivityEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.learning.StudyKitStore
import com.craftflowtechnologies.meetingmind.core.learning.StudyServices
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.repository.LearningRepository
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * A lecture's title is its note's title. Renaming the note (or the course, or the lesson) must
 * carry through to the learning session, its activity text and the course copy on each session.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LectureTitleFollowTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var app: Application
    private lateinit var db: MeetMindDatabase
    private lateinit var learning: LearningRepository
    private lateinit var notes: NoteRepository

    private val oldTitle = "Week 3: Entropy"
    private val newTitle = "Entropy and free energy"

    /** A model that is never available, so a lesson opens without generating anything. */
    private class NoModel : LanguageModel {
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> =
            AiResult.ModelUnavailable("local-llm", "No local language model is installed on this device.")
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        learning = LearningRepository(db)
        notes = NoteRepository(app, db)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
    }

    /** A lecture note with a session whose one activity quotes the note's title. */
    private fun lectureWithActivity(courseId: String? = null): Pair<String, String> = runBlocking {
        val note = notes.createNote(
            workflow = RecordingType.LECTURE,
            title = oldTitle,
            notebookId = courseId,
            useTemplate = false
        )
        val session = learning.ensureSessionForNote(note.id, title = oldTitle)
        val now = System.currentTimeMillis()
        db.learningActivityDao().upsert(
            LearningActivityEntity(
                id = "act_${note.id}",
                sessionId = session.id,
                conceptId = null,
                type = "RECALL",
                prompt = "Define **Entropy** and explain its significance in $oldTitle.",
                expectedAnswer = "Key concept from $oldTitle.",
                createdAt = now,
                updatedAt = now
            )
        )
        note.id to session.id
    }

    @Test
    fun `renaming a note moves its session title and the title inside its activities`() = runBlocking {
        val (noteId, sessionId) = lectureWithActivity()

        notes.renameNote(noteId, newTitle)

        val detail = learning.getSessionDetail(sessionId)!!
        assertEquals(newTitle, detail.session.title)
        val activity = detail.activities.single()
        assertEquals("Define **Entropy** and explain its significance in $newTitle.", activity.prompt)
        assertEquals("Key concept from $newTitle.", activity.expectedAnswer)
    }

    @Test
    fun `updating a note's title through updateNote does the same`() = runBlocking {
        val (noteId, sessionId) = lectureWithActivity()

        notes.updateNote(notes.getNote(noteId)!!.copy(title = newTitle))

        val detail = learning.getSessionDetail(sessionId)!!
        assertEquals(newTitle, detail.session.title)
        assertTrue(detail.activities.single().prompt.endsWith("in $newTitle."))
    }

    @Test
    fun `renaming a course renames the courseName of its sessions only`() = runBlocking {
        val course = learning.createOrUpdateCourse(name = "Thermo")
        val (_, inCourseSession) = lectureWithActivity(courseId = course.notebook.id)
        val (_, otherSession) = lectureWithActivity()
        assertEquals("Thermo", learning.getSessionDetail(inCourseSession)!!.session.courseName)
        assertNull(learning.getSessionDetail(otherSession)!!.session.courseName)

        val renamed = learning.renameCourse(course.notebook.id, "  Thermodynamics  ")

        assertEquals("Thermodynamics", renamed?.notebook?.name)
        assertEquals("Thermodynamics", learning.getSessionDetail(inCourseSession)!!.session.courseName)
        assertNull(learning.getSessionDetail(otherSession)!!.session.courseName)
    }

    @Test
    fun `renaming a course to blank changes nothing`() = runBlocking {
        val course = learning.createOrUpdateCourse(name = "Thermo")
        val renamed = learning.renameCourse(course.notebook.id, "   ")
        assertNull(renamed)
        assertEquals("Thermo", db.notebookDao().getById(course.notebook.id)!!.name)
    }

    @Test
    fun `sync repairs a session and its activities whose title drifted from the note`() = runBlocking {
        val (noteId, sessionId) = lectureWithActivity()
        // An older build wrote the note's title without the session following it.
        val note = db.noteDao().getById(noteId)!!
        db.noteDao().upsert(note.copy(title = newTitle))
        assertEquals(oldTitle, db.learningSessionDao().getById(sessionId)!!.title)

        learning.syncLectureNotesToSessions()

        val detail = learning.getSessionDetail(sessionId)!!
        assertEquals(newTitle, detail.session.title)
        assertEquals("Define **Entropy** and explain its significance in $newTitle.", detail.activities.single().prompt)
    }

    @Test
    fun `renaming a lesson renames its note, and the session follows`() {
        val (noteId, sessionId) = lectureWithActivity()
        val kits = StudyKitStore(File(folder.root, "study/kits"))
        val resolved = ResolvedLanguageModel(languageModel = NoModel(), modelId = "none", contextLengthTokens = 4096, isCloud = true)
        val services = StudyServices(
            context = app,
            database = db,
            kits = kits,
            models = StudyModelSource { resolved }
        )
        val lesson = LessonViewModel(app, noteId, services)

        lesson.renameLecture("  $newTitle  ")

        awaitTrue { runBlocking { notes.getNote(noteId)?.title } == newTitle }
        assertEquals(newTitle, lesson.state.value.title)
        assertEquals(newTitle, runBlocking { learning.getSessionDetail(sessionId)!!.session.title })
    }

    @Test
    fun `renaming a lesson to blank does nothing`() {
        val (noteId, _) = lectureWithActivity()
        val kits = StudyKitStore(File(folder.root, "study/kits"))
        val resolved = ResolvedLanguageModel(languageModel = NoModel(), modelId = "none", contextLengthTokens = 4096, isCloud = true)
        val services = StudyServices(context = app, database = db, kits = kits, models = StudyModelSource { resolved })
        val lesson = LessonViewModel(app, noteId, services)

        lesson.renameLecture("   ")

        assertEquals(oldTitle, runBlocking { notes.getNote(noteId)!!.title })
    }

    private fun awaitTrue(timeoutMs: Long = 5000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper(25, TimeUnit.MILLISECONDS)
            if (condition()) return
        }
        assertTrue("condition not met within ${timeoutMs}ms", condition())
    }
}
