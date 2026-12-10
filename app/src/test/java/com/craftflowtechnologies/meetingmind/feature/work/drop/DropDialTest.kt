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
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.agent.ZuriUndo
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.ZuriDial
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

/** A paste in a project follows that project's dial: Watch, Propose, Handle safe things. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DropDialTest {
    private lateinit var app: Application
    private lateinit var db: MeetMindDatabase
    private val now = 1_800_000_000_000L
    private val month = DropAllowance.monthOf(now, ZoneOffset.UTC)
    private var mayHandle = true
    private var model: LanguageModel? = null
    private val pagesAsked = mutableListOf<Set<String>>()

    private class MemoryTally(var stored: DropTally) : DropTallyStore {
        override fun read(): DropTally = stored
        override fun write(tally: DropTally) { stored = tally }
    }

    private class Fixed(private val reply: String) : LanguageModel {
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> = AiResult.Success(reply)
    }

    private val newThings = """
        {"summary":"Notes from a planning chat.",
         "changes":[
          {"id":"c1","kind":"CREATE_TASK","label":"Task for Sam","source":{"label":"Sam: write the rollback script by Friday"},
           "title":"Write the rollback script","projectId":"atlas"},
          {"id":"c2","kind":"CREATE_ITEM","itemKind":"DECISION","text":"Keep v1 endpoints alive for 90 days","projectId":"atlas",
           "label":"Decision to keep v1","source":{"label":"Keep v1 endpoints alive for 90 days"}}
        ]}
    """.trimIndent()

    private val newAndEdit = """
        {"summary":"The launch moved.",
         "changes":[
          {"id":"c1","kind":"CREATE_ITEM","itemKind":"DECISION","text":"Launch on 21 October","projectId":"atlas",
           "label":"New launch date","source":{"label":"the launch moves to 21 October"}},
          {"id":"c2","kind":"SET_ITEM_STATUS","itemId":"dec1","status":"SUPERSEDED","reason":"The launch moved to 21 October",
           "label":"The 14 October launch date is replaced","source":{"label":"the launch moves to 21 October"}}
        ]}
    """.trimIndent()

    private val planning = "Sam: write the rollback script by Friday\n- Keep v1 endpoints alive for 90 days"
    private val moved = "Update: the launch moves to 21 October."

    @Before fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        db.itemDao().insert(ItemEntity(id = "dec1", kind = "DECISION", status = "ACTIVE", text = "Launch on 14 October", createdAt = now, updatedAt = now, projectId = "atlas"))
        ZuriUndo.clear()
    }

    @After fun tearDown() = db.close()

    private suspend fun atlas(dial: ZuriDial?) = db.notebookDao().upsert(
        NotebookEntity(
            id = "atlas", name = "Atlas", space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
            archivedAt = null, sortOrder = 0, kind = "PROJECT",
            propertiesJson = if (dial == null) "{}" else "{\"zuri\":\"${dial.key}\"}"
        )
    )

    private fun viewModel(): DropItInViewModel {
        val validator = ChangeSetValidator(db)
        return DropItInViewModel(
            app,
            DropItInDeps(
                database = db,
                notes = NoteRepository(app, db) { now },
                splitter = DropSplitter(validator, clock = { now }, zone = ZoneOffset.UTC),
                validator = validator,
                models = { model },
                unlimited = { true },
                tally = MemoryTally(DropTally(month, 0)),
                clock = { now },
                zone = ZoneOffset.UTC,
                pages = { ids -> pagesAsked += ids; 1 },
                mayHandle = { mayHandle }
            )
        )
    }

    private suspend fun paste(text: String): DropItInViewModel {
        val vm = viewModel()
        vm.readAgainstNow("atlas")
        vm.setText(text)
        vm.splitNow()
        return vm
    }

    @Test fun handleFilesNewThingsAtOnceAndUndoPutsThemBack() = runBlocking {
        atlas(ZuriDial.HANDLE)
        model = Fixed(newThings)
        val vm = paste(planning)

        val s = vm.state.value
        assertEquals(ZuriDial.HANDLE, s.dial)
        assertEquals(DropStep.DONE, s.step)
        assertEquals(2, s.filed)
        assertEquals(2, s.filedAtOnce)
        assertEquals(1, s.pagesUpdated)
        assertEquals(listOf(setOf("atlas")), pagesAsked)
        val task = db.taskDao().getOpen().single { it.title == "Write the rollback script" }
        assertEquals("atlas", task.listId)

        assertTrue(vm.undoNow() > 0)
        assertEquals(DropStep.UNDONE, vm.state.value.step)
        assertNotNull(db.taskDao().getById(task.id)?.deletedAt)
    }

    @Test fun handleLeavesChangesToExistingThingsForATap() = runBlocking {
        atlas(ZuriDial.HANDLE)
        model = Fixed(newAndEdit)
        val vm = paste(moved)

        val s = vm.state.value
        assertEquals(DropStep.REVIEW, s.step)
        assertEquals(1, s.filedAtOnce)
        assertEquals(listOf("c2"), s.pieces.map { it.id })
        assertEquals("ACTIVE", db.itemDao().getById("dec1")!!.status)

        assertEquals(1, vm.fileNow())
        assertEquals(2, vm.state.value.filed)
        assertEquals("SUPERSEDED", db.itemDao().getById("dec1")!!.status)

        // One Undo puts back both the tap and what was filed at once.
        vm.undoNow()
        assertEquals("ACTIVE", db.itemDao().getById("dec1")!!.status)
        assertTrue(db.itemDao().allLive().none { it.projectId == "atlas" && it.text == "Launch on 21 October" })
    }

    @Test fun proposeFilesNothingUntilTheTap() = runBlocking {
        atlas(null)
        model = Fixed(newThings)
        val vm = paste(planning)

        val s = vm.state.value
        assertEquals(ZuriDial.PROPOSE, s.dial)
        assertEquals(DropStep.REVIEW, s.step)
        assertEquals(0, s.filedAtOnce)
        assertEquals(2, s.pieces.size)
        assertTrue(db.taskDao().getOpen().none { it.title == "Write the rollback script" })
        assertTrue(pagesAsked.isEmpty())
    }

    @Test fun handleOnAFreePlanBehavesAsPropose() = runBlocking {
        atlas(ZuriDial.HANDLE)
        mayHandle = false
        model = Fixed(newThings)
        val vm = paste(planning)

        assertEquals(ZuriDial.PROPOSE, vm.state.value.dial)
        assertEquals(DropStep.REVIEW, vm.state.value.step)
        assertTrue(db.taskDao().getOpen().none { it.title == "Write the rollback script" })
    }

    @Test fun thePlainSplitIsNeverFiledUnasked() = runBlocking {
        atlas(ZuriDial.HANDLE)
        model = null
        val vm = paste("# Plan\nShip the first cut in May.\n\n# Risks\nThe vendor may slip.")

        val s = vm.state.value
        assertEquals(DropStep.REVIEW, s.step)
        assertEquals(0, s.filedAtOnce)
        assertTrue(s.pieces.isNotEmpty())
    }

    @Test fun watchFilesOnATapAndLeavesThePagesAlone() = runBlocking {
        atlas(ZuriDial.WATCH)
        model = Fixed(newThings)
        val vm = paste(planning)

        assertEquals(ZuriDial.WATCH, vm.state.value.dial)
        assertEquals(DropStep.REVIEW, vm.state.value.step)
        assertEquals(2, vm.fileNow())
        assertTrue(pagesAsked.isEmpty())
        assertEquals(0, vm.state.value.pagesUpdated)
    }
}
