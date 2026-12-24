package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.billing.Capability
import com.craftflowtechnologies.meetingmind.core.billing.Plan
import com.craftflowtechnologies.meetingmind.core.billing.PlanCapabilities
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.database.TranscriptSegmentEntity
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Keep it moving, its parser and prompt. Pure text rules first, then the pipeline against a real (in-memory) database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeepItMovingTest {

    private val scope = KeepItMovingScope(taskIds = setOf("t1", "t2"), itemIds = setOf("q1", "d1", "d2"))
    private val lines = listOf(
        TranscriptLine(4_000L, "Sam", "Ship moved to Monday"),
        TranscriptLine(9_000L, null, "Who signs the contract?")
    )

    private fun parse(raw: String, scope: KeepItMovingScope = this.scope) =
        KeepItMovingParser.parse(raw, meetingId = "m1", scope = scope, createdAt = 500L, newId = { "chg_fixed" })

    // ------------------------------------------------------------- rules

    @Test fun `a confidential project or an on-device recording uses the phone model only`() {
        assertTrue(KeepItMovingRules.mustUsePhoneModel(confidentialProject = true, stayOnDevice = false))
        assertTrue(KeepItMovingRules.mustUsePhoneModel(confidentialProject = false, stayOnDevice = true))
        assertFalse(KeepItMovingRules.mustUsePhoneModel(confidentialProject = false, stayOnDevice = false))
        assertTrue(KeepItMovingRules.isConfidentialProject("""{"confidential":true,"status":"Active"}"""))
        assertFalse(KeepItMovingRules.isConfidentialProject("""{"status":"Active"}"""))
        assertFalse(KeepItMovingRules.isConfidentialProject(null))
    }

    @Test fun `a long meeting is cut into parts and no line is lost`() {
        val long = (0 until 900).map { TranscriptLine(it * 1000L, "Sam", "Line number $it of a meeting that goes on") }
        val parts = KeepItMovingRules.parts(long)
        assertTrue(parts.size > 3)
        assertEquals(long, parts.flatten())
        parts.forEach { part -> assertEquals(part.size, KeepItMovingRules.excerpt(part).lines().size) }
    }

    @Test fun `the excerpt keeps each line's start time and stops at the budget`() {
        val text = KeepItMovingRules.excerpt(lines)
        assertTrue(text.startsWith("[4000] Sam: Ship moved to Monday"))
        assertTrue(text.contains("[9000] Who signs the contract?"))
        assertEquals("[4000] Sam: Ship moved to Monday", KeepItMovingRules.excerpt(lines, budget = 40))
    }

    // ------------------------------------------------------------- prompt

    @Test fun `the prompt carries the excerpt, the open rows with ids, and the rules`() {
        val prompt = KeepItMovingPrompt.build(
            KeepItMovingInput(
                meetingTitle = "Acme call", projectName = "Acme", lines = lines,
                tasks = listOf(KimTask("t1", "Send the quote", null, "p1")),
                items = listOf(KimItem("q1", com.craftflowtechnologies.meetingmind.core.work.ItemKind.QUESTION, "OPEN", "Who signs?")),
                people = listOf(KimPerson("p1", "Priya"))
            )
        )
        assertTrue(prompt.contains("t1 | Send the quote | none | p1"))
        assertTrue(prompt.contains("q1 | QUESTION | OPEN | Who signs?"))
        assertTrue(prompt.contains("p1 | Priya"))
        assertTrue(prompt.contains("[4000] Sam: Ship moved to Monday"))
        assertTrue(prompt.contains("UPDATE_TASK"))
        assertTrue(prompt.contains("Do not create anything new"))
        assertTrue(prompt.contains("JSON only"))
    }

    // ------------------------------------------------------------- parser

    @Test fun `admits updates to existing rows and stamps our meeting id on every source`() {
        val reply = """
            Here you go:
            ```json
            {"title":"Acme call","changes":[
              {"kind":"UPDATE_TASK","label":"Move the quote to Monday","taskId":"t1","dueAt":"2026-12-14",
               "source":{"label":"Acme call, 0:04","meetingId":"someone-else","startMs":4000}},
              {"kind":"SET_ITEM_STATUS","label":"Mark the question answered","itemId":"q1","status":"ANSWERED","reason":"Priya said yes",
               "source":{"label":"Acme call","startMs":9000}}
            ]}
            ```
        """.trimIndent()
        val set = parse(reply)
        assertEquals(2, set.changes.size)
        val update = set.changes[0] as Change.UpdateTask
        assertEquals("t1", update.taskId)
        assertEquals("m1", update.source.meetingId)
        assertEquals(4_000L, update.source.startMs)
        assertEquals("Acme call, 0:04", update.source.label)
        assertEquals("q1", (set.changes[1] as Change.SetItemStatus).itemId)
    }

    @Test fun `drops anything outside the kinds, the ids, or the source rules`() {
        val reply = """{"changes":[
            {"kind":"CREATE_TASK","label":"New task","title":"x","source":{"startMs":1}},
            {"kind":"UPDATE_TASK","label":"Other project's task","taskId":"t999","dueAt":"2026-12-14","source":{"startMs":1}},
            {"kind":"CLOSE_TASKS","label":"Mixed","taskIds":["t1","t999"],"source":{"startMs":1}},
            {"kind":"SET_ITEM_STATUS","label":"Superseded by a stranger","itemId":"d1","status":"SUPERSEDED","supersededById":"d9","source":{"startMs":1}},
            {"kind":"UPDATE_TASK","label":"No moment","taskId":"t1","dueAt":"2026-12-14","source":{"label":"x"}},
            {"kind":"UPDATE_TASK","taskId":"t1","dueAt":"2026-12-14","source":{"startMs":1}},
            {"kind":"CLOSE_TASKS","label":"Done here","taskIds":["t2"],"reason":"Said done","source":{"startMs":12}}
        ]}"""
        val set = parse(reply)
        assertEquals(listOf("Done here"), set.changes.map { it.label })
    }

    @Test fun `a reply with no usable object gives an empty set`() {
        assertTrue(parse("I could not find anything to update.").changes.isEmpty())
        assertTrue(parse("""{"changes":"nope"}""").changes.isEmpty())
    }

    @Test fun `at most twelve changes are kept`() {
        val many = (1..20).joinToString(",") {
            """{"kind":"CLOSE_TASKS","label":"Close $it","taskIds":["t1"],"source":{"startMs":$it}}"""
        }
        assertEquals(KeepItMovingRules.MAX_CHANGES, parse("""{"changes":[$many]}""").changes.size)
    }

    // ------------------------------------------------------------- gate

    @Test fun `keep it moving is part of the recipes capability, so Free does not have it`() {
        assertFalse(PlanCapabilities.has(Plan.FREE, Capability.AUTOMATION_RECIPES))
        assertTrue(PlanCapabilities.has(Plan.PRO, Capability.AUTOMATION_RECIPES))
        assertTrue(PlanCapabilities.has(Plan.BYOK, Capability.AUTOMATION_RECIPES))
    }
}

/** The pipeline against a real in-memory database, with a fake model that records what it was asked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeepItMovingRunnerTest {
    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private val now = 1_800_000_000_000L
    private val asked = mutableListOf<Boolean>()
    private var modelCalls = 0
    private var reply: String = """{"changes":[]}"""
    private var phoneModelAvailable = true
    private var lastPrompt = ""

    private val model = object : LanguageModel {
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
            modelCalls++
            lastPrompt = prompt
            return AiResult.Success(reply)
        }
    }

    private val models = object : WorkModels {
        override suspend fun forPack(sensitive: Boolean): LanguageModel? {
            asked += sensitive
            return if (sensitive && !phoneModelAvailable) null else model
        }
    }

    @Before fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        seedProject(id = "acme", name = "Acme", properties = "{}")
    }

    @After fun tearDown() = db.close()

    private suspend fun seedProject(id: String, name: String, properties: String) {
        db.notebookDao().upsert(NotebookEntity(
            id = id, name = name, space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
            archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = properties
        ))
        db.noteDao().upsert(NoteEntity("n1", "Acme call", "MEETING", id, now, now, null, false, false, "OPEN", null, "{}", null, ""))
        db.meetingDao().insertMeeting(MeetingEntity("m1", "Acme call", now, 60_000L, "LOCAL_RECORDING", null, "READY", 2, "en", null,
            recordingType = "MEETING", noteId = "n1"))
        db.transcriptDao().insertSegments(listOf(
            TranscriptSegmentEntity(id = "s1", meetingId = "m1", speakerId = "spk1", speakerName = "Sam",
                startMs = 4_000L, endMs = 8_000L, text = "Ship moved to Monday", confidence = null),
            TranscriptSegmentEntity(id = "s2", meetingId = "m1", speakerId = "spk2", speakerName = "Priya",
                startMs = 9_000L, endMs = 12_000L, text = "Yes, I will sign it.", confidence = null)
        ))
        db.taskDao().upsert(TaskEntity(id = "t1", title = "Send the quote", notes = "", kind = "TASK", dueAt = now - 86_400_000L * 3,
            remindAt = null, repeat = "NONE", doneAt = null, personId = null, noteId = "n1", blockId = null, meetingId = null,
            startMs = null, scripture = null, createdAt = now, updatedAt = now))
        db.itemDao().insert(ItemEntity(id = "q1", kind = "QUESTION", status = "OPEN", text = "Who signs?", projectId = id,
            noteId = "n1", createdAt = now, updatedAt = now))
    }

    private var ids = 0
    private fun runner(stayOnDevice: Boolean = false) = KeepItMovingRunner(
        db, models, mustStayOnDevice = { _, _ -> stayOnDevice }, clock = { now }, newId = { "chg_${++ids}" }
    )

    @Test fun `a normal project asks the cloud model and validates what comes back`() = runBlocking {
        reply = """{"changes":[
            {"kind":"UPDATE_TASK","label":"Move the quote to Monday","taskId":"t1","dueAt":"2026-12-14","source":{"startMs":4000}},
            {"kind":"SET_ITEM_STATUS","label":"Answer who signs","itemId":"q1","status":"ANSWERED","source":{"startMs":9000}},
            {"kind":"UPDATE_TASK","label":"Gone task","taskId":"t404","dueAt":"2026-12-14","source":{"startMs":9000}}
        ]}"""
        val set: ChangeSet? = runner().propose("m1", unlocked = true)
        assertEquals(listOf(false), asked)
        assertEquals(2, set!!.changes.size)
        assertEquals("m1", set.changes[0].source.meetingId)
        assertTrue(lastPrompt.contains("[4000] Sam: Ship moved to Monday"))
        assertTrue(lastPrompt.contains("t1 | Send the quote"))
    }

    @Test fun `a confidential project is read by the phone model only, and skipped without one`() = runBlocking {
        db.notebookDao().upsert(NotebookEntity(id = "secret", name = "Secret", space = "WORK", colorHex = null, icon = null,
            createdAt = now, updatedAt = now, archivedAt = null, sortOrder = 0, kind = "PROJECT",
            propertiesJson = """{"confidential":true}"""))
        db.noteDao().upsert(NoteEntity("n2", "Secret call", "MEETING", "secret", now, now, null, false, false, "OPEN", null, "{}", null, ""))
        db.meetingDao().insertMeeting(MeetingEntity("m2", "Secret call", now, 60_000L, "LOCAL_RECORDING", null, "READY", 2, "en", null,
            recordingType = "MEETING", noteId = "n2"))
        db.taskDao().upsert(TaskEntity(id = "t9", title = "Finish the audit", notes = "", kind = "TASK", dueAt = null,
            remindAt = null, repeat = "NONE", doneAt = null, personId = null, noteId = "n2", blockId = null, meetingId = null,
            startMs = null, scripture = null, createdAt = now, updatedAt = now))
        db.transcriptDao().insertSegments(listOf(
            TranscriptSegmentEntity(id = "s3", meetingId = "m2", speakerId = "spk1", speakerName = "Sam",
                startMs = 1_000L, endMs = 2_000L, text = "Done with the audit", confidence = null)
        ))
        reply = """{"changes":[{"kind":"CLOSE_TASKS","label":"Close audit","taskIds":["t9"],"source":{"startMs":1000}}]}"""

        // The phone's model is there: it answers, and the cloud is never asked for this meeting.
        assertTrue(runner().propose("m2", unlocked = true) != null)
        assertEquals(listOf(true), asked)

        // No phone model: the meeting is skipped and the cloud is still never asked.
        asked.clear()
        phoneModelAvailable = false
        modelCalls = 0
        assertNull(runner().propose("m2", unlocked = true))
        assertEquals(listOf(true), asked)
        assertEquals(0, modelCalls)
    }

    @Test fun `a recording that must stay on the phone is read by the phone model`() = runBlocking {
        reply = """{"changes":[{"kind":"CLOSE_TASKS","label":"Close quote","taskIds":["t1"],"source":{"startMs":4000}}]}"""
        runner(stayOnDevice = true).propose("m1", unlocked = true)
        assertEquals(listOf(true), asked)
    }

    @Test fun `while locked nothing is read and no model is asked`() = runBlocking {
        assertNull(runner().propose("m1", unlocked = false))
        assertTrue(asked.isEmpty())
        assertEquals(0, modelCalls)
    }

    @Test fun `a meeting outside any project is skipped`() = runBlocking {
        db.noteDao().upsert(NoteEntity("n1", "Acme call", "MEETING", null, now, now, null, false, false, "OPEN", null, "{}", null, ""))
        assertNull(runner().propose("m1", unlocked = true))
        assertTrue(asked.isEmpty())
    }
}
