package com.craftflowtechnologies.meetingmind.ai.work

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.cloud.AiPurpose
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.agent.ZuriAsks
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

/** Zuri reading a note by herself: adds what is new, asks before changing, never doubles, leaves what the person removed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZuriReaderTest {
    private lateinit var app: Application
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private var now = 1_800_000_000_000L
    private val day = 86_400_000L

    /** Answers the sorting prompt with [sort], the facts prompt with nothing, and counts what it was sent. */
    private inner class Model(var sort: String? = "{\"changes\":[]}") : LanguageModel {
        val prompts = mutableListOf<String>()
        val purposes = mutableListOf<AiPurpose?>()
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
            prompts += prompt
            purposes += AiPurpose.current()
            if ("You read one note a person keeps" !in prompt) return AiResult.Success("{}")
            return sort?.let { AiResult.Success(it) } ?: AiResult.Success("sorry, no")
        }
    }

    private val model = Model()
    private var cloud: LanguageModel? = model

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(app, db) { now }
    }

    @After fun tearDown() = db.close()

    private fun reader() = ZuriReader(db, notes, WorkModels { sensitive -> cloud.takeIf { !sensitive } }, { now }, ZoneOffset.UTC)
    private fun applier() = ChangeApplier(db, notes, { now })
    private fun asks() = ZuriAsks(db, applier(), { now }, ZoneOffset.UTC)

    private suspend fun atlas(props: String = "{}") = db.notebookDao().upsert(
        NotebookEntity("atlas", "Atlas", "WORK", null, null, createdAt = now, updatedAt = now, archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = props)
    )

    private suspend fun note(text: String): String =
        notes.createNote(title = "Monday", notebookId = "atlas", useTemplate = false, initialBlocks = MarkdownImport.parse(text, "")).id

    private suspend fun rewrite(id: String, text: String) {
        now += 120_000
        notes.saveBlocks(id, MarkdownImport.parse(text, id))
        now += 120_000
    }

    private suspend fun open(id: String, title: String, due: Long? = null, note: String? = null) = db.taskDao().upsert(
        TaskEntity(id, title, "", "TASK", due, null, "NONE", null, null, note, null, null, null, null, now, now, listId = "atlas", space = "WORK")
    )

    private fun task(id: String, title: String, line: String, due: String? = null) =
        """{"id":"$id","kind":"CREATE_TASK","label":"$title","title":"$title","projectId":"atlas",${due?.let { "\"dueAt\":\"$it\"," }.orEmpty()}"source":{"label":"$line"}}"""

    private fun reply(vararg changes: String) = "{\"changes\":[${changes.joinToString(",")}]}"
    private suspend fun titles() = db.workDao().tasksIn("atlas").map { it.title }.sorted()

    @Test fun whatIsNewIsAddedMarkedNewTiedToTheNoteAndCanBeTakenBack() = runBlocking {
        atlas()
        val id = note("Sam will write the rollback script.\nWe will keep v1 alive for 90 days.")
        val before = db.noteDao().getById(id)!!.plainText
        model.sort = reply(
            task("c1", "Write the rollback script", "Sam will write the rollback script."),
            """{"id":"c2","kind":"CREATE_ITEM","itemKind":"DECISION","text":"Keep v1 alive for 90 days","projectId":"atlas","label":"d","source":{"label":"We will keep v1 alive for 90 days."}}"""
        )
        assertEquals(listOf(id), db.zuriDao().unread())
        assertEquals(NoteReading.READ, reader().read(id))

        val task = db.workDao().tasksIn("atlas").single()
        assertEquals(id, task.noteId)
        assertEquals("PROPOSED", db.itemDao().allLive().single { it.kind == "DECISION" }.status)
        assertEquals(2, db.zuriDao().newSince(0).size)
        assertEquals(before, db.noteDao().getById(id)!!.plainText)
        assertTrue("reading a note is not on the monthly allowance", model.purposes.all { it == AiPurpose.NoteRead })
        assertEquals(emptyList<String>(), db.zuriDao().unread())

        applier().undoBatch(db.zuriDao().batchesAt("atlas", db.zuriDao().newSince(0).map { it.at }.distinct()).single())
        assertEquals(emptyList<String>(), titles())
        assertEquals(0, db.zuriDao().newSince(0).size)
    }

    @Test fun editingANoteThreeTimesMakesNoDoublesAndKeepsWhatThePersonDid() = runBlocking {
        atlas()
        val id = note("Sam will write the rollback script.\nBook the room for the launch.")
        val both = arrayOf(task("c1", "Write the rollback script", "Sam will write the rollback script."), task("c2", "Book the launch room", "Book the room for the launch."))
        model.sort = reply(*both)
        reader().read(id)
        assertEquals(2, titles().size)
        // The person renames one and deletes the other.
        val (room, script) = db.workDao().tasksIn("atlas").sortedBy { it.title }
        db.taskDao().upsert(script.copy(title = "Rollback, first draft"))
        db.taskDao().upsert(room.copy(deletedAt = now))

        model.sort = reply(*both, task("c3", "Send the invites", "Send the invites on Monday."))
        for (extra in listOf("Send the invites on Monday.", "Send the invites on Monday.\nThe weather was fine.", "Send the invites on Monday.\nThe weather was fine. So was lunch.")) {
            rewrite(id, "Sam will write the rollback script.\nBook the room for the launch.\n$extra")
            reader().read(id)
        }
        assertEquals(listOf("Rollback, first draft", "Send the invites"), titles())
    }

    @Test fun aNoteThatOnlyMovedOrWasPinnedIsNotSentAgain() = runBlocking {
        atlas()
        val id = note("Sam will write the rollback script.")
        reader().read(id)
        val sent = model.prompts.size
        now += 1000
        db.noteDao().getById(id)!!.let { db.noteDao().upsert(it.copy(pinned = true, updatedAt = now)) }
        assertEquals(NoteReading.NOTHING_NEW, reader().read(id))
        assertEquals(sent, model.prompts.size)
    }

    @Test fun changesToWhatIsThereAreAskedAndNeverMade() = runBlocking {
        atlas()
        open("t1", "Pay the deposit", due = now + day)
        open("t2", "Call the venue")
        db.itemDao().insert(ItemEntity("dec1", "DECISION", "ACTIVE", "Launch on 14 October", createdAt = now, updatedAt = now, projectId = "atlas"))
        val id = note("The deposit moves to 30 January.\nCalled the venue, all fine.\nWe launch on 21 October instead.")
        model.sort = reply(
            """{"id":"c1","kind":"UPDATE_TASK","label":"Deposit moved","taskId":"t1","dueAt":"2027-01-30","source":{"label":"The deposit moves to 30 January."}}""",
            """{"id":"c2","kind":"CLOSE_TASKS","label":"Venue called","taskIds":["t2"],"reason":"Done","source":{"label":"Called the venue, all fine."}}""",
            """{"id":"c3","kind":"CREATE_ITEM","itemKind":"DECISION","text":"Launch on 21 October","projectId":"atlas","label":"d","source":{"label":"We launch on 21 October instead."}}""",
            """{"id":"c4","kind":"SET_ITEM_STATUS","itemId":"dec1","status":"SUPERSEDED","reason":"Moved","label":"Old date","source":{"label":"We launch on 21 October instead."}}"""
        )
        reader().read(id)
        assertEquals(now + day, db.taskDao().getById("t1")!!.dueAt)
        assertNull(db.taskDao().getById("t2")!!.doneAt)
        assertEquals("ACTIVE", db.itemDao().getById("dec1")!!.status)

        val waiting = asks().waiting("atlas")
        assertEquals(3, waiting.size)
        // No: it stays, and is not asked again.
        asks().no(waiting.single { "Pay the deposit" in it.title })
        // Yes: it is done, and can be put back.
        val done = asks().yes(waiting.single { "Call the venue" in it.title })
        assertNotNull(db.taskDao().getById("t2")!!.doneAt)
        done!!.undoAll()
        assertNull(db.taskDao().getById("t2")!!.doneAt)
        // Agreeing that the decision changed confirms the new one.
        asks().yes(waiting.single { "decision" in it.title })
        assertEquals("SUPERSEDED", db.itemDao().getById("dec1")!!.status)
        assertEquals("ACTIVE", db.itemDao().allLive().single { it.text == "Launch on 21 October" }.status)
        assertEquals(0, asks().waiting("atlas").size)
        assertEquals("Launch on 14 October", db.itemDao().getById("dec1")!!.text)
    }

    @Test fun aQuestionGoesWhenItsLineIsTakenOutOfTheNote() = runBlocking {
        atlas()
        open("t2", "Call the venue")
        val id = note("Called the venue, all fine.")
        model.sort = reply("""{"id":"c2","kind":"CLOSE_TASKS","label":"Venue called","taskIds":["t2"],"source":{"label":"Called the venue, all fine."}}""")
        reader().read(id)
        assertEquals(1, asks().waiting("atlas").size)
        model.sort = reply()
        rewrite(id, "Something else entirely happened today.")
        reader().read(id)
        assertEquals(0, asks().waiting("atlas").size)
    }

    @Test fun somethingAlreadyThereIsNotAddedAgainFromAnotherNote() = runBlocking {
        atlas()
        open("t1", "Write the rollback script")
        val id = note("Remember to write a rollback script. Order 2 cables.")
        open("t3", "Order 3 cables")
        model.sort = reply(task("c1", "Write a rollback script", "Remember to write a rollback script."), task("c2", "Order 2 cables", "Order 2 cables."))
        reader().read(id)
        assertEquals(listOf("Order 2 cables", "Order 3 cables", "Write the rollback script"), titles())
    }

    @Test fun lockedAndPrivateAreNeverSentAndNoCloudWaits() = runBlocking {
        atlas("{\"confidential\":true}")
        val id = note("Sam will write the rollback script.")
        assertEquals(NoteReading.NOT_READ, reader().read(id))
        atlas()
        db.noteDao().getById(id)!!.let { db.noteDao().upsert(it.copy(isPrivate = true)) }
        assertEquals(NoteReading.NOT_READ, reader().read(id))
        assertEquals(0, model.prompts.size)

        db.noteDao().getById(id)!!.let { db.noteDao().upsert(it.copy(isPrivate = false)) }
        cloud = null
        assertEquals(NoteReading.WAITING, reader().read(id))
        assertEquals(listOf(id), db.zuriDao().unread())
    }

    @Test fun aNoteThatCannotBeReadIsTriedThreeTimesThenSaysSo() = runBlocking {
        atlas()
        val id = note("Sam will write the rollback script.")
        model.sort = null
        repeat(2) { assertEquals(NoteReading.FAILED, reader().read(id)); assertEquals(listOf(id), db.zuriDao().unread()) }
        reader().read(id)
        assertEquals(emptyList<String>(), db.zuriDao().unread())
        assertEquals(listOf(id), db.zuriDao().failedIn("atlas"))
        db.zuriDao().forgetReads(listOf(id))
        model.sort = reply(task("c1", "Write the rollback script", "Sam will write the rollback script."))
        reader().read(id)
        assertEquals(listOf("Write the rollback script"), titles())
    }

    @Test fun aProjectSetToAskFirstOnlyAsks() = runBlocking {
        atlas("{\"zuri\":\"propose\"}")
        val id = note("Sam will write the rollback script.")
        model.sort = reply(task("c1", "Write the rollback script", "Sam will write the rollback script."))
        reader().read(id)
        assertEquals(emptyList<String>(), titles())
        asks().yes(asks().waiting("atlas").single())
        assertEquals(listOf("Write the rollback script"), titles())
        assertEquals("what the person agreed to is not marked New", 0, db.zuriDao().newSince(0).size)
    }

    @Test fun aNoteStillBeingWrittenIsLeftAlone() = runBlocking {
        atlas()
        note("Sam will write the rollback script.")
        assertEquals(1, reader().readWaiting())
        assertEquals(0, model.prompts.size)
        now += 61_000
        assertEquals(0, reader().readWaiting())
        assertTrue(model.prompts.isNotEmpty())
    }

    @Test fun theTidyCopyMustKeepEveryNumberAndMostOfTheWords() {
        val note = "budget is 12,000 and launch 14 oct, call ann about the venue and the 3 signs"
        assertTrue(NoteCleaner.faithful(note, "## Plan\n- Budget: 12,000\n- Launch: 14 Oct\n- Call Ann about the venue and the 3 signs"))
        assertFalse(NoteCleaner.faithful(note, "## Plan\n- Budget: 12,000\n- Call Ann about the venue and the 3 signs, launch soon"))
        assertFalse(NoteCleaner.faithful(note, "12,000, 14 Oct, 3 signs"))
    }
}
