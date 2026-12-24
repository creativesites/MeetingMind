package com.craftflowtechnologies.meetingmind.feature.assistant

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.assistant.AskSource
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantScope
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantSpace
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantTool
import com.craftflowtechnologies.meetingmind.ai.assistant.SourceKind
import com.craftflowtechnologies.meetingmind.ai.assistant.ToolCall
import com.craftflowtechnologies.meetingmind.ai.assistant.ZuriRules
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.WorkAiStatus
import com.craftflowtechnologies.meetingmind.core.work.WorkRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Zuri does what the person asks for in Work, and nothing it was not asked (docs/planning/WORK_MASTER_PLAN, stage F2). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZuriActsTest {
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private lateinit var zuri: ZuriWorkTools
    private val now = 1_800_000_000_000L
    private val cafe = AssistantScope("Café", faith = false, kindLabel = "Project", projectId = "cafe", space = AssistantSpace.WORK)
    private val anywhere = AssistantScope("Work", faith = false, kindLabel = "Work", space = AssistantSpace.WORK)

    @Before fun setUp() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, db) { now }
        zuri = ZuriWorkTools(db, notes, clock = { now }, zone = ZoneOffset.UTC)
        db.notebookDao().upsert(NotebookEntity("cafe", "Café", "WORK", null, null, now, now, null, 0, kind = "PROJECT", propertiesJson = "{}"))
        db.taskDao().upsert(
            TaskEntity(
                id = "t1", title = "Send quote", notes = "", kind = "TASK", dueAt = now, remindAt = null, repeat = "NONE", doneAt = null, personId = null,
                noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null, createdAt = now, updatedAt = now, listId = "cafe", space = "WORK"
            )
        )
        db.itemDao().insert(ItemEntity(id = "q1", kind = "QUESTION", status = "OPEN", text = "Who holds the keys?", createdAt = now, updatedAt = now, projectId = "cafe"))
    }

    @After fun tearDown() = db.close()

    private suspend fun write(tool: AssistantTool, json: String, scope: AssistantScope = cafe) = zuri.write(ToolCall(tool, JSONObject(json)), "act", scope)!!
    private suspend fun task() = db.taskDao().getById("t1")!!

    @Test fun `one request changes a time, a reminder, a priority and a repeat, and Undo takes all of it back`() = runBlocking {
        val before = task()
        val done = write(AssistantTool.UPDATE_TASK, """{"task_id":"t1","due":"2027-02-01T15:30","remind_at":"2027-02-01T14:00","priority":1,"repeat":"weekly","notes":"Ask for two prices","state":"doing"}""")
        assertTrue(done.result.text, done.result.ok)
        val after = task()
        fun at(h: Int, m: Int) = LocalDateTime.of(2027, 2, 1, h, m).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(at(15, 30), after.dueAt)
        assertEquals(at(14, 0), after.remindAt)
        assertEquals(1, after.priority)
        assertEquals("FREQ=WEEKLY", after.repeatRule)
        assertEquals("Ask for two prices", after.notes)
        assertNotNull(after.startedAt)
        done.undo!!()
        assertEquals(before.copy(updatedAt = 0), task().copy(updatedAt = 0))
    }

    @Test fun `none takes a date off and a wrong value changes nothing`() = runBlocking {
        val before = task()
        assertFalse(write(AssistantTool.UPDATE_TASK, """{"task_id":"t1","priority":9}""").result.ok)
        assertFalse(write(AssistantTool.UPDATE_TASK, """{"task_id":"t1","due":"soon"}""").result.ok)
        assertFalse(write(AssistantTool.UPDATE_TASK, """{"task_id":"t1","remind_at":"2020-01-01T09:00"}""").result.ok)
        assertFalse(write(AssistantTool.UPDATE_TASK, """{"task_id":"t1"}""").result.ok)
        assertEquals(before, task())
        assertTrue(write(AssistantTool.UPDATE_TASK, """{"task_id":"t1","due":"none"}""").result.ok)
        assertNull(task().dueAt)
    }

    @Test fun `deleting waits for a yes`() = runBlocking {
        val ask = write(AssistantTool.DELETE_TASKS, """{"task_ids":["t1"]}""")
        assertTrue(ask.action.needsConfirmation)
        assertNull(task().deletedAt)
        assertTrue(ask.confirm!!())
        assertNotNull(task().deletedAt)
    }

    @Test fun `a new project is made once and can be added to by name`() = runBlocking {
        assertTrue(write(AssistantTool.CREATE_PROJECT, """{"name":"Garden"}""", anywhere).result.ok)
        assertFalse(write(AssistantTool.CREATE_PROJECT, """{"name":"garden"}""", anywhere).result.ok)
        val made = write(AssistantTool.ADD_ITEM, """{"kind":"RISK","text":"Frost before planting","project_id":"Garden","severity":"HIGH"}""", anywhere)
        assertTrue(made.result.text, made.result.ok)
        val garden = db.notebookDao().getAll().single { it.name == "Garden" }
        assertEquals("PROJECT", garden.kind)
        assertEquals("HIGH", db.itemDao().allLive().filter { it.projectId == garden.id }.single().severity)
    }

    @Test fun `an item with no project asks which one`() = runBlocking {
        val asked = write(AssistantTool.ADD_ITEM, """{"kind":"QUESTION","text":"When do we open?"}""", anywhere)
        assertFalse(asked.result.ok)
        assertTrue(asked.result.text.contains("which"))
    }

    @Test fun `a decision the person states is a decision, and can be reworded`() = runBlocking {
        write(AssistantTool.ADD_ITEM, """{"kind":"DECISION","text":"Open in May","reason":"The permit"}""")
        val decision = db.itemDao().allLive().filter { it.projectId == "cafe" }.single { it.kind == "DECISION" }
        assertEquals("ACTIVE", decision.status)
        assertEquals("The permit", decision.reason)
        val change = write(AssistantTool.UPDATE_ITEM, """{"item_id":"${decision.id}","text":"Open in June"}""")
        assertEquals("Open in June", db.itemDao().getById(decision.id)!!.text)
        change.undo!!()
        assertEquals("Open in May", db.itemDao().getById(decision.id)!!.text)
    }

    @Test fun `an answer is kept with its question, and only after a yes`() = runBlocking {
        val ask = write(AssistantTool.SET_ITEM_STATUS, """{"item_id":"q1","status":"ANSWERED","reason":"Ann holds them"}""")
        assertEquals("OPEN", db.itemDao().getById("q1")!!.status)
        assertTrue(ask.confirm!!())
        assertEquals("Ann holds them", db.itemDao().getById("q1")!!.answerText)
    }

    @Test fun `a question can be given to someone or let go by hand`() = runBlocking {
        val work = WorkRepository(db)
        work.giveQuestion("q1", "Ann")
        val ann = db.peopleDao().findByName("Ann")!!
        assertEquals(ann.id, db.itemDao().getById("q1")!!.ownerPersonId)
        work.dropQuestion("q1")
        assertEquals("DROPPED", db.itemDao().getById("q1")!!.status)
        assertTrue(db.itemDao().observeQuestions(10).first().isEmpty())
    }

    @Test fun `only the sources the answer names are shown, in its order`() {
        fun source(title: String, id: String) = AskSource(0, SourceKind.NOTE, title, "", noteId = id)
        val looked = listOf(source("Kickoff", "a"), source("Budget talk", "b"), source("Not used", "c"), source("Kickoff", "a"), source("", "d"))
        assertEquals(listOf("b", "a"), ZuriRules.shownSources("Set in \"Budget talk\", first raised in \"kickoff\".", looked).map { it.noteId })
        assertTrue(ZuriRules.shownSources("Nothing is recorded.", looked).isEmpty())
    }

    @Test fun `the reason Zuri is off is the person's own choice first`() {
        assertEquals(WorkAiStatus.ON_DEVICE_MODE, WorkAiStatus.of(onDeviceMode = true, online = false, connected = false))
        assertEquals(WorkAiStatus.NO_INTERNET, WorkAiStatus.of(onDeviceMode = false, online = false, connected = false))
        assertEquals(WorkAiStatus.NOT_CONNECTED, WorkAiStatus.of(onDeviceMode = false, online = true, connected = false))
        assertNull(WorkAiStatus.of(onDeviceMode = false, online = true, connected = true).line)
    }

    @Test fun `the page is rearranged in words, and Undo puts it back`() = runBlocking {
        val pictures = com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository(db)
        val done = write(AssistantTool.CHANGE_PAGE, """{"part":"Tasks by state","action":"add"}""")
        assertTrue(done.result.text, done.result.ok)
        assertEquals(listOf("by-state"), pictures.state("cafe")!!.layout.added.map { it.id })
        done.undo!!()
        assertTrue(pictures.state("cafe")!!.layout.added.isEmpty())
        val wrong = write(AssistantTool.CHANGE_PAGE, """{"part":"Weather","action":"hide"}""")
        assertTrue("it says what the page does have", !wrong.result.ok && "Figures" in wrong.result.text)
    }

    @Test fun `a note goes under a heading and is marked out of date without its words changing`() = runBlocking {
        val note = notes.createNote(title = "Old menu", notebookId = "cafe", useTemplate = false)
        val done = write(AssistantTool.ORGANISE_NOTE, """{"note_id":"${note.id}","heading":"Menus","out_of_date":true}""")
        assertTrue(done.result.text, done.result.ok)
        val pictures = com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository(db)
        pictures.state("cafe")!!.let { assertEquals("Menus", it.groups[note.id]); assertTrue(note.id in it.old) }
        done.undo!!()
        pictures.state("cafe")!!.let { assertEquals(null, it.groups[note.id]); assertTrue(it.old.isEmpty()) }
    }

    @Test fun `a page is not made for a locked project`() = runBlocking {
        db.notebookDao().upsert(db.notebookDao().getById("cafe")!!.copy(propertiesJson = "{\"confidential\":true}"))
        assertTrue(!write(AssistantTool.MAKE_PAGE, """{"request":"an update for the client"}""").result.ok)
    }

    @Test fun `a fact the person corrects is kept as their own word, and Undo takes it back`() = runBlocking {
        val pictures = com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository(db) { now }
        pictures.setFact("cafe", "Opening day", "1 March")
        val done = write(AssistantTool.CHOOSE_FACT, """{"fact":"Opening day","value":"8 March"}""")
        assertTrue(done.result.text, done.result.ok)
        assertEquals("8 March", pictures.fact("cafe", "Opening day")!!.current.value)
        done.undo!!()
        assertEquals("1 March", pictures.fact("cafe", "Opening day")!!.current.value)
    }

    private class Diary : com.craftflowtechnologies.meetingmind.core.calendar.MeetingBooker {
        val booked = mutableMapOf<Long, com.craftflowtechnologies.meetingmind.core.calendar.BookingDraft>()
        override suspend fun free(from: Long, until: Long, minutes: Int, preference: com.craftflowtechnologies.meetingmind.core.calendar.TimePreference) =
            listOf(com.craftflowtechnologies.meetingmind.core.calendar.Slot(from, from + minutes * 60_000L, "Free"))
        override fun canBook() = true
        override suspend fun book(draft: com.craftflowtechnologies.meetingmind.core.calendar.BookingDraft) = 9L.also { booked[it] = draft }
        override suspend fun cancel(eventId: Long) = booked.remove(eventId) != null
    }

    @Test fun `a meeting is booked only after a yes, and Undo takes it out of the calendar`() = runBlocking {
        val diary = Diary()
        zuri = ZuriWorkTools(db, notes, clock = { now }, zone = ZoneOffset.UTC, booker = diary)
        val asked = write(AssistantTool.BOOK_MEETING, """{"title":"Site visit","start":"2027-02-01T10:00","minutes":45,"people":["Sam"]}""")
        assertTrue(asked.result.text, asked.result.ok)
        assertTrue(asked.action.needsConfirmation)
        assertTrue("nothing is booked before the yes", diary.booked.isEmpty())
        assertTrue("it says nobody will be invited", "No email for Sam" in asked.action.preview!!)
        assertTrue(asked.confirm!!())
        assertEquals("Site visit", diary.booked[9L]!!.title)
        assertEquals(45 * 60_000L, diary.booked[9L]!!.let { it.endMs - it.startMs })
        asked.undo!!()
        assertTrue(diary.booked.isEmpty())
        assertTrue(!write(AssistantTool.BOOK_MEETING, """{"title":"Late","start":"2020-01-01T10:00"}""").result.ok)
        assertTrue(!write(AssistantTool.BOOK_MEETING, """{"title":"When","start":"Tuesday"}""").result.ok)
    }

    @Test fun `a message is written, never sent`() = runBlocking {
        val done = write(AssistantTool.DRAFT_MESSAGE, """{"to":"Sam","subject":"Quote","text":"Hi Sam, any news on the quote?"}""")
        assertEquals("Hi Sam, any news on the quote?", done.action.draft!!.body)
        assertEquals("A message for Sam", done.action.label)
        assertTrue("nothing has been sent" in done.result.text)
    }

    @Test fun `what the person asks Zuri to remember is kept, used, and forgotten when asked`() = runBlocking {
        val kept = write(AssistantTool.REMEMBER, """{"text":"Call me Tj in messages"}""", anywhere)
        assertTrue(kept.result.text, kept.result.ok)
        write(AssistantTool.REMEMBER, """{"text":"Call me Tj in messages"}""", anywhere)
        assertEquals(1, db.zuriDao().memoryFor(null).size)
        assertTrue(write(AssistantTool.FORGET, """{"text":"call me tj"}""", anywhere).result.ok)
        assertTrue(db.zuriDao().memoryFor(null).isEmpty())
        val again = write(AssistantTool.REMEMBER, """{"text":"Prices in kwacha","project_id":"cafe"}""")
        assertEquals(listOf("Prices in kwacha"), db.zuriDao().memoryFor("cafe").map { it.text })
        assertTrue("one project's memory is not another's", db.zuriDao().memoryFor(null).isEmpty())
        again.undo!!()
        assertTrue(db.zuriDao().memoryFor("cafe").isEmpty())
    }

    @Test fun `nothing from a locked project is remembered or tracked`() = runBlocking {
        db.notebookDao().upsert(db.notebookDao().getById("cafe")!!.copy(propertiesJson = "{\"confidential\":true}"))
        assertFalse(write(AssistantTool.REMEMBER, """{"text":"The buyer is Mia"}""").result.ok)
        assertFalse(write(AssistantTool.TRACK, """{"what":"supplier quotes"}""").result.ok)
        assertTrue(db.zuriDao().memoryFor("cafe").isEmpty())
    }

    @Test fun `asking to keep track puts a list on the project's page, and Undo takes it off`() = runBlocking {
        val done = write(AssistantTool.TRACK, """{"what":"supplier quotes","columns":["Supplier","Price"]}""")
        assertTrue(done.result.text, done.result.ok)
        assertTrue("supplier quotes" in db.notebookDao().getById("cafe")!!.propertiesJson)
        done.undo!!()
        assertFalse("supplier quotes" in db.notebookDao().getById("cafe")!!.propertiesJson)
    }
}
