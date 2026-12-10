package com.craftflowtechnologies.meetingmind.feature.assistant

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantScope
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantSpace
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantTool
import com.craftflowtechnologies.meetingmind.ai.assistant.ToolCall
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId

/**
 * Zuri's reads across all of Work, with no project open: the questions a person asks from Work
 * home ("what needs me", "what does Sam owe me", "what is on today") have to be answerable.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZuriWorkWideToolsTest {
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private val utc: ZoneId = ZoneId.of("UTC")
    // 2027-01-15T08:00:00Z, a Friday.
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private var calendar: List<UpcomingMeeting>? = emptyList()

    /** Work home: the Work space, and no project in view. */
    private val workHome = AssistantScope(title = "Work", faith = false, kindLabel = "Work", space = AssistantSpace.WORK)

    private fun zuri(staysOnPhone: Set<String> = emptySet()) = ZuriWorkTools(
        db, notes, clock = { now }, zone = utc,
        calendar = { from, to -> calendar?.filter { it.begin < to && it.end > from } },
        staysOnPhone = { it in staysOnPhone }
    )

    private fun call(tool: AssistantTool, json: String = "{}") = ToolCall(tool, JSONObject(json))

    private fun project(id: String, name: String, propertiesJson: String = "{}") = NotebookEntity(
        id = id, name = name, space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
        archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = propertiesJson
    )

    private fun task(id: String, title: String, listId: String, dueAt: Long? = null, personId: String? = null) = TaskEntity(
        id = id, title = title, notes = "", kind = "TASK", dueAt = dueAt, remindAt = null, repeat = "NONE", doneAt = null,
        personId = personId, noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null,
        createdAt = now, updatedAt = now, listId = listId, space = "WORK"
    )

    private fun person(id: String, name: String, confidential: Boolean = false) =
        PersonEntity(id = id, name = name, relationship = null, notes = "", createdAt = now, updatedAt = now, confidential = confidential)

    @Before fun setUp() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, db) { now }
        db.notebookDao().upsert(project("acme", "Acme rollout", "{\"status\":\"Active\"}"))
        db.notebookDao().upsert(project("hiring", "Hiring"))
        db.notebookDao().upsert(project("secret", "Secret deal", "{\"confidential\":true}"))
        db.peopleDao().upsert(person("sam", "Sam Okoro"))
        db.peopleDao().upsert(person("lee", "Lee Chan"))
        db.peopleDao().upsert(person("vip", "Dana Vale", confidential = true))
        db.taskDao().upsert(task("t1", "Send quote", "acme", dueAt = now - 2 * day, personId = "sam"))
        db.taskDao().upsert(task("t2", "Book room", "acme"))
        db.taskDao().upsert(task("t3", "Post the role", "hiring"))
        db.taskDao().upsert(task("s1", "Confidential call", "secret", personId = "sam"))
        val items = db.itemDao()
        items.insert(ItemEntity(id = "dec1", kind = "DECISION", status = "ACTIVE", text = "Launch moves to 14 October", createdAt = now, updatedAt = now, projectId = "acme"))
        items.insert(ItemEntity(id = "risk1", kind = "RISK", status = "OPEN", text = "Vendor contract is unsigned", createdAt = now, updatedAt = now, projectId = "acme", severity = "HIGH"))
        items.insert(ItemEntity(id = "c1", kind = "COMMITMENT", status = "OPEN", text = "Sam sends the signed contract", createdAt = now, updatedAt = now, projectId = "acme", ownerPersonId = "sam", direction = "THEIRS", dueAt = now - 3 * day))
        items.insert(ItemEntity(id = "c2", kind = "COMMITMENT", status = "OPEN", text = "Send Sam the pricing sheet", createdAt = now, updatedAt = now, projectId = "acme", counterpartyPersonId = "sam", direction = "MINE"))
        items.insert(ItemEntity(id = "old", kind = "DECISION", status = "SUPERSEDED", text = "Launch on 1 October", createdAt = now - day, updatedAt = now - day, projectId = "acme"))
        items.insert(ItemEntity(id = "sec", kind = "DECISION", status = "ACTIVE", text = "Buy the vendor outright", createdAt = now, updatedAt = now, projectId = "secret"))
        items.insert(ItemEntity(id = "rec", kind = "QUESTION", status = "OPEN", text = "Who signs for the vendor?", createdAt = now, updatedAt = now, projectId = "hiring", meetingId = "m-private"))
    }

    @After fun tearDown() = db.close()

    @Test fun listProjectsCountsEveryProjectAndPutsTheOverdueOneFirst() = runBlocking {
        val r = zuri().read(call(AssistantTool.LIST_PROJECTS), workHome, cloud = false)!!
        assertTrue(r.ok)
        val lines = r.text.lines()
        assertEquals(3, lines.size)
        assertTrue("the project with overdue work leads", lines.first().startsWith("acme | Acme rollout"))
        assertTrue(lines.first().contains("2 open tasks, 1 overdue"))
    }

    @Test fun aConfidentialProjectIsNamedOnACloudTurnAndNothingMore() = runBlocking {
        val r = zuri().read(call(AssistantTool.LIST_PROJECTS), workHome, cloud = true)!!
        val secret = r.text.lines().single { it.startsWith("secret") }
        assertTrue(secret.contains("locked"))
        assertFalse(secret.contains("open tasks"))
    }

    @Test fun findPersonSaysWhatIsOwedEachWay() = runBlocking {
        val r = zuri().read(call(AssistantTool.FIND_PERSON, "{\"name\":\"sam\"}"), workHome, cloud = false)!!
        assertTrue(r.ok)
        assertTrue(r.text.contains("name: Sam Okoro"))
        val owes = r.text.substringAfter("they owe the person:").substringBefore("the person owes them:")
        assertTrue(owes.contains("c1") && owes.contains("overdue"))
        assertTrue(r.text.substringAfter("the person owes them:").contains("c2"))
        assertTrue(r.text.contains("t1: Send quote") && r.text.contains("overdue"))
    }

    @Test fun findPersonKeepsAConfidentialProjectsTasksOffACloudTurn() = runBlocking {
        val onPhone = zuri().read(call(AssistantTool.FIND_PERSON, "{\"name\":\"Sam Okoro\"}"), workHome, cloud = false)!!
        assertTrue(onPhone.text.contains("s1"))
        val onCloud = zuri().read(call(AssistantTool.FIND_PERSON, "{\"name\":\"Sam Okoro\"}"), workHome, cloud = true)!!
        assertFalse(onCloud.text.contains("s1"))
    }

    @Test fun aConfidentialPersonIsRefusedOnACloudTurn() = runBlocking {
        assertFalse(zuri().read(call(AssistantTool.FIND_PERSON, "{\"name\":\"Dana\"}"), workHome, cloud = true)!!.ok)
        assertTrue(zuri().read(call(AssistantTool.FIND_PERSON, "{\"name\":\"Dana\"}"), workHome, cloud = false)!!.ok)
    }

    @Test fun anUnknownOrAmbiguousNameIsSaidPlainly() = runBlocking {
        db.peopleDao().upsert(person("sam2", "Sam Reyes"))
        val many = zuri().read(call(AssistantTool.FIND_PERSON, "{\"name\":\"Sam\"}"), workHome, cloud = false)!!
        assertTrue(many.text.contains("Sam Okoro") && many.text.contains("Sam Reyes"))
        val none = zuri().read(call(AssistantTool.FIND_PERSON, "{\"name\":\"Zed\"}"), workHome, cloud = false)!!
        assertTrue(none.text.contains("no person called Zed"))
    }

    @Test fun listWorkItemsFiltersByKindProjectPersonAndOpen() = runBlocking {
        val decisions = zuri().read(call(AssistantTool.LIST_WORK_ITEMS, "{\"kind\":\"decision\",\"open\":true}"), workHome, cloud = false)!!
        assertTrue(decisions.text.contains("dec1"))
        assertFalse("a superseded decision is not open", decisions.text.contains("old |"))
        assertFalse(decisions.text.contains("risk1"))

        val sams = zuri().read(call(AssistantTool.LIST_WORK_ITEMS, "{\"person\":\"Sam Okoro\"}"), workHome, cloud = false)!!
        assertTrue(sams.text.contains("c1") && sams.text.contains("c2"))
        assertFalse(sams.text.contains("dec1"))

        val hiring = zuri().read(call(AssistantTool.LIST_WORK_ITEMS, "{\"project\":\"Hiring\"}"), workHome, cloud = false)!!
        assertTrue(hiring.text.contains("rec"))
        assertFalse(hiring.text.contains("dec1"))
    }

    @Test fun cloudTurnsNeverSeeLockedProjectsOrRecordingsKeptOnThePhone() = runBlocking {
        val tools = zuri(staysOnPhone = setOf("m-private"))
        val all = tools.read(call(AssistantTool.LIST_WORK_ITEMS), workHome, cloud = true)!!
        assertFalse(all.text.contains("sec |"))
        assertFalse(all.text.contains("rec |"))
        assertTrue(all.text.contains("dec1"))
        assertFalse(tools.read(call(AssistantTool.LIST_WORK_ITEMS, "{\"project\":\"secret\"}"), workHome, cloud = true)!!.ok)

        val found = tools.read(call(AssistantTool.SEARCH_WORK, "{\"query\":\"vendor\"}"), workHome, cloud = true)!!
        assertTrue(found.text.contains("risk1"))
        assertFalse(found.text.contains("sec |"))
        assertFalse(found.text.contains("rec |"))

        val onPhone = tools.read(call(AssistantTool.SEARCH_WORK, "{\"query\":\"vendor\"}"), workHome, cloud = false)!!
        assertTrue(onPhone.text.contains("sec |") && onPhone.text.contains("rec |"))
    }

    @Test fun projectReadsTakeAProjectByNameFromWorkHome() = runBlocking {
        val read = zuri().read(call(AssistantTool.READ_PROJECT, "{\"project\":\"acme rollout\"}"), workHome, cloud = true)!!
        assertTrue(read.ok)
        assertTrue(read.text.contains("name: Acme rollout"))
        val items = zuri().read(call(AssistantTool.LIST_PROJECT_ITEMS, "{\"project\":\"Hiring\",\"kind\":\"QUESTION\"}"), workHome, cloud = true)!!
        assertTrue(items.text.contains("rec"))
        // With no project named and none in view there is nothing to read, and it says so.
        assertFalse(zuri().read(call(AssistantTool.READ_PROJECT), workHome, cloud = true)!!.ok)
    }

    @Test fun briefForAProjectCarriesItsFiguresItemsAndLatestNotes() = runBlocking {
        notes.createNote(title = "Vendor call", notebookId = "acme", useTemplate = false)
        val r = zuri().read(call(AssistantTool.GET_BRIEF, "{\"project\":\"Acme rollout\"}"), workHome, cloud = true)!!
        assertTrue(r.ok)
        assertTrue(r.text.contains("project: Acme rollout"))
        assertTrue(r.text.contains("2 open, 1 overdue"))
        assertTrue(r.text.contains("Vendor call"))
        assertFalse(zuri().read(call(AssistantTool.GET_BRIEF, "{\"project\":\"secret\"}"), workHome, cloud = true)!!.ok)
        assertFalse(zuri().read(call(AssistantTool.GET_BRIEF), workHome, cloud = true)!!.ok)
    }

    @Test fun listMeetingsReadsTodayAndTheWeekFromTheCalendar() = runBlocking {
        val nine = now + 3_600_000L
        calendar = listOf(
            UpcomingMeeting("Acme weekly", nine, nine + 3_600_000L, allDay = false, people = listOf("Sam Okoro")),
            UpcomingMeeting("Board review", now + 3 * day, now + 3 * day + 3_600_000L, allDay = false, people = emptyList())
        )
        val today = zuri().read(call(AssistantTool.LIST_MEETINGS), workHome, cloud = true)!!
        assertTrue(today.text.contains("09:00: Acme weekly with Sam Okoro"))
        assertFalse(today.text.contains("Board review"))
        val week = zuri().read(call(AssistantTool.LIST_MEETINGS, "{\"when\":\"week\"}"), workHome, cloud = true)!!
        assertTrue(week.text.contains("Board review"))
    }

    @Test fun listMeetingsSaysSoWhenTheCalendarIsOffOrEmpty() = runBlocking {
        calendar = null
        assertTrue(zuri().read(call(AssistantTool.LIST_MEETINGS), workHome, cloud = true)!!.text.contains("not been allowed to read the calendar"))
        calendar = emptyList()
        assertTrue(zuri().read(call(AssistantTool.LIST_MEETINGS), workHome, cloud = true)!!.text.contains("nothing on the calendar today"))
        assertTrue(zuri().read(call(AssistantTool.LIST_MEETINGS, "{\"when\":\"recent\"}"), workHome, cloud = true)!!.text.contains("no Work meetings"))
    }
}
