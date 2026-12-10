package com.craftflowtechnologies.meetingmind.feature.work.drop

import android.app.Application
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DropItInViewModelTest {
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

    @Test fun splitReviewFileAndUndo() = runBlocking {
        val vm = viewModel()
        vm.setText(pile)
        vm.splitNow()

        val review = vm.state.value
        assertEquals(DropStep.REVIEW, review.step)
        assertEquals(3, review.pieces.size)
        assertEquals(3, review.selected.size)
        assertEquals(DropAllowance.FREE_PER_MONTH - 1, review.freeLeft)
        assertEquals(1, tally.stored.used)

        // Untick the question, then file the other two.
        vm.toggle("c3")
        assertEquals(2, vm.fileNow())
        assertEquals(DropStep.DONE, vm.state.value.step)
        assertEquals(2, vm.state.value.filed)
        val tasks = db.taskDao().exportAll()
        assertEquals(listOf("Write the rollback script"), tasks.map { it.title })
        assertTrue(tasks.single().deletedAt == null)

        vm.undoNow()
        assertEquals(DropStep.UNDONE, vm.state.value.step)
        assertTrue(db.taskDao().exportAll().single().deletedAt != null)
        assertEquals(0, vm.undoNow())
    }

    @Test fun aSplitThatHasNoModelAllowanceLeftDoesNotCallTheCloud() = runBlocking {
        tally.stored = DropTally(month, DropAllowance.FREE_PER_MONTH)
        val vm = viewModel()
        vm.setText(pile)
        vm.splitNow()

        assertEquals(0, model.calls)
        assertEquals(DropItInViewModel.ALLOWANCE_USED, vm.state.value.notice)
        assertEquals(0, vm.state.value.freeLeft)
        assertEquals(DropAllowance.FREE_PER_MONTH, tally.stored.used)
        assertTrue(vm.state.value.pieces.all { it is Change.CreateNote })
    }

    @Test fun proPlansAreUnlimitedAndNotCounted() = runBlocking {
        unlimited = true
        val vm = viewModel()
        vm.setText(pile)
        vm.splitNow()
        vm.splitNow()

        assertEquals(2, model.calls)
        assertNull(vm.state.value.freeLeft)
        assertEquals(0, tally.stored.used)
    }

    @Test fun aPieceCanMoveToAnotherProjectButAnItemNeedsOne() = runBlocking {
        val vm = viewModel()
        vm.setText(pile)
        vm.splitNow()

        vm.setProject("c1", "acme")
        assertEquals("acme", (vm.state.value.pieces.first { it.id == "c1" } as Change.CreateTask).projectId)
        vm.setProject("c2", null)
        assertEquals("atlas", (vm.state.value.pieces.first { it.id == "c2" } as Change.CreateItem).projectId)
    }

    @Test fun keepAsOneNoteFilesTheWholePasteAsOneNote() = runBlocking {
        val vm = viewModel()
        vm.setText(pile)
        vm.keepAsOneNote()
        assertEquals(1, vm.state.value.pieces.size)
        assertEquals(1, vm.fileNow())
        assertEquals("Atlas", (vm.state.value.pieces.single() as Change.CreateNote).title)
    }

}
