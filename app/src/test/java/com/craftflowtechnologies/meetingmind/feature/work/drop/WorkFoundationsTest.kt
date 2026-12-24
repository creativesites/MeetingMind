package com.craftflowtechnologies.meetingmind.feature.work.drop

import android.app.Application
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.agent.ZuriRecord
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.work.Filing
import com.craftflowtechnologies.meetingmind.core.work.FilingAction
import com.craftflowtechnologies.meetingmind.core.work.FilingTarget
import com.craftflowtechnologies.meetingmind.core.work.InboxFiler
import com.craftflowtechnologies.meetingmind.core.work.InboxKind
import com.craftflowtechnologies.meetingmind.core.work.InboxProposer
import com.craftflowtechnologies.meetingmind.core.work.InboxRepository
import com.craftflowtechnologies.meetingmind.core.work.InboxStatus
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemRepository
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.SharedPart
import com.craftflowtechnologies.meetingmind.core.work.WorkPeople
import com.craftflowtechnologies.meetingmind.core.work.WorkRepository
import org.junit.Assert.assertFalse
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.work.DropAllowance
import com.craftflowtechnologies.meetingmind.ai.work.DropSplitter
import com.craftflowtechnologies.meetingmind.ai.work.DropTally
import com.craftflowtechnologies.meetingmind.ai.work.DropTallyStore
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkStatsRepository

/** What the December audit found wrong, as a person would expect it (docs/planning/WORK_MASTER_PLAN, stage F1). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkFoundationsTest {
    private lateinit var app: Application
    private lateinit var db: MeetMindDatabase
    private lateinit var tally: MemoryTally
    private lateinit var model: CountingModel
    private var unlimited = false
    private val now = 1_800_000_000_000L
    private val month = DropAllowance.monthOf(now, ZoneOffset.UTC)

    private class MemoryTally(var stored: DropTally) : DropTallyStore {
        override fun read(): DropTally = stored
        override fun write(tally: DropTally) { stored = tally }
    }

    private class CountingModel(private val reply: String) : LanguageModel {
        var calls = 0
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
            calls++
            return AiResult.Success(reply)
        }
    }

    private val reply = """
        {"changes": [
          {"id":"c1","kind":"CREATE_TASK","label":"Task for Sam","source":{"label":"Sam: write the rollback script by Friday"},
           "title":"Write the rollback script","dueAt":"2026-12-11","ownerName":"Sam","projectId":"atlas"},
          {"id":"c2","kind":"CREATE_ITEM","itemKind":"DECISION","text":"Keep v1 endpoints alive for 90 days","projectId":"atlas",
           "label":"Decision to keep v1","source":{"label":"Keep v1 endpoints alive for 90 days"}},
          {"id":"c3","kind":"CREATE_ITEM","itemKind":"QUESTION","text":"Does Acme still need SSO by March?","projectId":"acme",
           "label":"Open question","source":{"label":"Does Acme still need SSO by March?"}}
        ]}
    """.trimIndent()

    private val pile = "## Atlas\nSam: write the rollback script by Friday\n- Keep v1 endpoints alive for 90 days\n\n## Acme\nDoes Acme still need SSO by March?"

    @Before fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        db.notebookDao().upsert(project("atlas", "Atlas"))
        db.notebookDao().upsert(project("acme", "Acme"))
        db.notebookDao().upsert(project("payroll", "Payroll Redesign", confidential = true))
        tally = MemoryTally(DropTally(month, 0))
        model = CountingModel(reply)
    }

    @After fun tearDown() = db.close()

    private fun project(id: String, name: String, confidential: Boolean = false) = NotebookEntity(
        id = id, name = name, space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
        archivedAt = null, sortOrder = 0, kind = "PROJECT",
        propertiesJson = if (confidential) "{\"confidential\":true}" else "{}"
    )

    private fun viewModel(): DropItInViewModel {
        val validator = ChangeSetValidator(db)
        val deps = DropItInDeps(
            database = db,
            notes = NoteRepository(app, db) { now },
            splitter = DropSplitter(validator, clock = { now }, zone = ZoneOffset.UTC),
            validator = validator,
            models = { model },
            unlimited = { unlimited },
            tally = tally,
            clock = { now },
            zone = ZoneOffset.UTC
        )
        return DropItInViewModel(app, deps)
    }


    // Each test asserts what a person would expect. A failure is a confirmed problem.
    @Test fun p1_ownerOfAPastedTaskIsWaitedOn() = runBlocking {
        val vm = viewModel(); vm.setText(pile); vm.splitNow(); vm.fileNow()
        val t = db.taskDao().exportAll().single()
        assertTrue("person linked", t.personId != null)
        assertTrue("Sam's task is something I wait on", t.waitingOn)
    }
    @Test fun p2_theOriginalPasteIsKept() = runBlocking {
        val vm = viewModel(); vm.setText(pile); vm.splitNow(); vm.fileNow()
        assertEquals("notes kept", 1, db.noteDao().getAll().size)
    }
    @Test fun p3_aPastedTaskPointsAtItsSource() = runBlocking {
        val vm = viewModel(); vm.setText(pile); vm.splitNow(); vm.fileNow()
        assertTrue(db.taskDao().exportAll().single().noteId != null)
    }
    @Test fun p4_oneNoteFromAProjectStaysInIt() = runBlocking {
        val vm = viewModel(); vm.readAgainstNow("atlas"); vm.setText(pile); vm.keepAsOneNote()
        assertEquals("atlas", (vm.state.value.pieces.single() as Change.CreateNote).projectId)
    }
    @Test fun p5_aMeetingTaskCountsInItsProject() = runBlocking {
        val n = NoteRepository(app, db) { now }.createNote(RecordingType.GENERAL, "Call", "atlas", useTemplate = false)
        viewModel().let { it.setText(pile); it.splitNow(); it.fileNow() }
        val t = db.taskDao().exportAll().single()
        db.taskDao().upsert(t.copy(id = "m", title = "From the meeting", listId = null, noteId = n.id))
        val zuri = WorkStatsRepository(db).projectStats("atlas")!!.openTasks
        val old = db.workDao().observeTasksIn("atlas").first().size
        assertEquals("the old screen's count", 2, old)
        assertEquals("Zuri's count", 2, zuri)
    }
    @Test fun whatIsAddedFromAProjectStaysInIt() = runBlocking {
        val inbox = InboxRepository(db) { now }
        val home = Filing(FilingAction.NOTE, FilingTarget.PROJECT, "acme", "Acme")
        // The words name another project; where the person was when they added it decides.
        val item = inbox.add(listOf(SharedPart(InboxKind.TEXT, text = "Notes about Atlas and its launch", title = "Notes")), home).single()
        val filing = InboxProposer(db).propose(item)!!
        assertTrue(filing.home)
        assertEquals("acme", filing.targetId)
        assertTrue(InboxFiler(app, db) { now }.file(item.id, filing))
        assertEquals("acme", db.noteDao().getAll().single().notebookId)
        // Looking at it again does not bring a filed thing back.
        InboxProposer(db).propose(item)
        assertEquals(InboxStatus.FILED.name, inbox.get(item.id)!!.status)
    }

    @Test fun oneCountEverywhere() = runBlocking {
        val work = WorkRepository(db)
        val note = NoteRepository(app, db) { now }.createNote(RecordingType.GENERAL, "Call", "atlas", useTemplate = false)
        work.addTask("In the project", listId = "atlas")
        work.addTask("From its note", noteId = note.id)
        work.addTask("Elsewhere", listId = "acme")
        assertEquals(2, WorkStatsRepository(db).projectStats("atlas")!!.openTasks)
        assertEquals(2, db.workDao().observeTasksIn("atlas").first().size)
        assertEquals(2, db.workDao().observeOpenTaskCountsByNotebook().first().single { it.notebookId == "atlas" }.count)
        assertEquals(2, ProjectPictureRepository(db).state("atlas")!!.rows.count { it.isTask })
    }

    @Test fun somethingYouOweAPersonIsLinkedToThem() = runBlocking {
        val sam = WorkPeople(db).createPerson("Sam", null, null, null, null)
        val id = WorkRepository(db).addTask("Send the deck", forPersonId = sam.id)
        val task = db.taskDao().getById(id)!!
        assertEquals(sam.id, task.personId)
        assertFalse("it is mine to do", task.waitingOn)
        assertEquals("Send the deck", task.title)
        assertEquals(sam.id, db.itemDao().allLive().single().counterpartyPersonId)
    }

    @Test fun notDecidedLeavesThePageAndUnconfirmedIsNeverShownAsDecided() = runBlocking {
        val items = ItemRepository(db) { now }
        val d = items.create(ItemEntity("", ItemKind.DECISION.name, ItemStatus.PROPOSED.name, "Drop the old plan", projectId = "atlas", createdAt = now, updatedAt = now))
        val repo = ProjectPictureRepository(db)
        assertTrue(repo.state("atlas")!!.rows.single().toConfirm)
        WorkRepository(db).notDecided(d.id)
        assertTrue(repo.state("atlas")!!.rows.isEmpty())
        assertEquals("the record is kept", ItemStatus.REVERSED.name, db.itemDao().getById(d.id)!!.status)
    }

    @Test fun tickingARepeatingTaskMovesItOn() = runBlocking {
        val work = WorkRepository(db)
        val id = work.addTask("Water the plants")
        db.taskDao().upsert(db.taskDao().getById(id)!!.copy(repeat = "DAILY", dueAt = now))
        work.toggle(id)
        val after = db.taskDao().getById(id)!!
        assertNull(after.doneAt)
        assertTrue(after.dueAt!! > now)
    }

    @Test fun aProjectPutAwayComesBackWithItsNotes() = runBlocking {
        val notes = NoteRepository(app, db) { now }
        val note = notes.createNote(RecordingType.GENERAL, "Call", "atlas", useTemplate = false)
        notes.trashNotebook("atlas")
        assertEquals(listOf("atlas"), db.workDao().observePutAwayProjects().first().map { it.id })
        notes.restoreNotebook("atlas")
        notes.archiveNotebook("atlas")
        assertEquals(listOf("atlas"), db.workDao().observePutAwayProjects().first().map { it.id })
        notes.unarchiveNotebook("atlas")
        assertTrue(db.workDao().observePutAwayProjects().first().isEmpty())
        assertEquals("atlas", db.noteDao().getById(note.id)!!.notebookId)
    }

    @Test fun undoStillWorksAfterTheAppIsClosed() = runBlocking {
        val vm = viewModel(); vm.setText(pile); vm.splitNow(); vm.fileNow()
        assertEquals(1, db.taskDao().getOpen().size)
        val batch = ZuriRecord.since(db, 0L).first { it.canUndo }.batchId!!
        // A new applier knows nothing but what was written down.
        assertTrue(ChangeApplier(db, NoteRepository(app, db) { now }).undoBatch(batch) > 0)
        assertEquals(0, db.taskDao().getOpen().size)
        assertEquals("the paste itself is kept", 1, db.noteDao().getAll().count { it.deletedAt == null })
    }
}
