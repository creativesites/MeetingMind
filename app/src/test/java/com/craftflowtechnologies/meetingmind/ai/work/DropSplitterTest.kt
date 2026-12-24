package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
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
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DropSplitterTest {
    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private val now = 1_800_000_000_000L
    private var counter = 0
    private lateinit var splitter: DropSplitter

    private val pile = """
        ## Atlas
        Sam: write the rollback script by Friday
        - Keep v1 endpoints alive for 90 days

        ## Acme
        Does Acme still need SSO by March?
        Priya said the Acme demo moved to Tuesday
    """.trimIndent()

    /** A fake cloud model: records the prompt and answers with [reply] (or fails when it is null). */
    private class FakeModel(private val reply: String?) : LanguageModel {
        val prompts = mutableListOf<String>()
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
            prompts += prompt
            return reply?.let { AiResult.Success(it) } ?: AiResult.Failed("The model is down.")
        }
    }

    @Before fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        db.notebookDao().upsert(project("atlas", "Atlas"))
        db.notebookDao().upsert(project("acme", "Acme"))
        db.notebookDao().upsert(project("payroll", "Payroll Redesign", confidential = true))
        splitter = DropSplitter(ChangeSetValidator(db), clock = { now }, zone = ZoneOffset.UTC, newId = { "id${counter++}" })
    }

    @After fun tearDown() = db.close()

    private fun project(id: String, name: String, confidential: Boolean = false) = NotebookEntity(
        id = id, name = name, space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
        archivedAt = null, sortOrder = 0, kind = "PROJECT",
        propertiesJson = if (confidential) "{\"confidential\":true}" else "{}"
    )

    private val reply = """
        Here you go: {"changes": [
          {"id":"c1","kind":"CREATE_TASK","label":"Task for Sam","source":{"label":"Sam: write the rollback script by Friday"},
           "title":"Write the rollback script","dueAt":"2026-12-11","ownerName":"Sam","projectId":"atlas"},
          {"id":"c2","kind":"CREATE_ITEM","itemKind":"DECISION","text":"Keep v1 endpoints alive for 90 days","projectId":"atlas",
           "label":"Decision to keep v1","source":{"label":"Keep v1 endpoints alive for 90 days"}},
          {"id":"c3","kind":"CREATE_ITEM","itemKind":"QUESTION","text":"Does Acme still need SSO by March?","projectId":"acme",
           "label":"Open question","source":{"label":"Does Acme still need SSO by March?"}},
          {"id":"c4","kind":"CREATE_NOTE","title":"Payroll notes","markdown":"secret","projectId":"payroll",
           "label":"Payroll note","source":{"label":"Priya said the Acme demo moved to Tuesday"}},
          {"id":"c5","kind":"CREATE_TASK","title":"Invented","label":"Invented task","source":{"label":"A line that is not in the text"},"projectId":"acme"},
          {"id":"c6","kind":"UPDATE_TASK","taskId":"t1","label":"Move a task","source":{"label":"Priya said the Acme demo moved to Tuesday"}}
        ]}
    """.trimIndent()

    @Test fun aModelSplitKeepsCheckedPiecesAndDropsTheRest() = runBlocking {
        val model = FakeModel(reply)
        val result = splitter.split(pile, listOf(DropProject("atlas", "Atlas"), DropProject("acme", "Acme")), setOf("payroll"), model)

        assertTrue(result.usedModel)
        assertNull(result.notice)
        assertEquals(listOf("c1", "c2", "c3"), result.set.changes.map { it.id })
        assertEquals("Sam: write the rollback script by Friday", result.set.changes[0].source.label)
        val reasons = result.dropped.associate { it.change.id to it.reason }
        assertTrue(reasons.getValue("c4").contains("stays on your phone"))
        assertTrue(reasons.getValue("c5").contains("source line isn't in the pasted text"))
        assertTrue(reasons.getValue("c6").contains("only adds new pieces"))
    }

    @Test fun thePromptNamesOnlyTheProjectsItMayUse() = runBlocking {
        val model = FakeModel(reply)
        splitter.split(pile, listOf(DropProject("atlas", "Atlas"), DropProject("acme", "Acme")), setOf("payroll"), model)

        val prompt = model.prompts.single()
        assertTrue(prompt.contains("atlas: Atlas"))
        assertTrue(prompt.contains("acme: Acme"))
        assertTrue("confidential project name must never be sent", !prompt.contains("Payroll Redesign"))
        assertTrue("confidential project id must never be sent", !prompt.contains("payroll"))
        assertTrue(prompt.contains("Sam: write the rollback script by Friday"))
    }

    @Test fun aConfidentialProjectIsNotOfferedEvenIfTheModelAsksForIt() = runBlocking {
        val onlyPayroll = """{"changes":[{"id":"c9","kind":"CREATE_TASK","title":"Pay the team","label":"Pay","source":{"label":"Sam: write the rollback script by Friday"},"projectId":"payroll"}]}"""
        val result = splitter.split(pile, emptyList(), setOf("payroll"), FakeModel(onlyPayroll))
        assertTrue(result.set.changes.isEmpty())
        assertEquals(1, result.dropped.size)
    }

    @Test fun aVeryLongPasteIsReadInPartsAndNothingPastTheFirstIsLost() = runBlocking {
        val filler = (1..900).joinToString("\n\n") { "Paragraph $it of the planning chat, with enough words to take up room." }
        val long = "Sam: write the rollback script by Friday\n\n$filler\n\nPriya: book the room for the workshop"
        assertTrue(long.length > DropSplitter.MAX_CHARS)
        fun task(title: String, line: String) =
            """{"changes":[{"id":"c1","kind":"CREATE_TASK","title":"$title","label":"$title","source":{"label":"$line"},"projectId":"atlas"}]}"""
        val model = object : LanguageModel {
            var calls = 0
            override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> =
                AiResult.Success(
                    if (++calls == 1) task("Write the rollback script", "Sam: write the rollback script by Friday")
                    else task("Book the room", "Priya: book the room for the workshop")
                )
        }
        val result = splitter.split(long, listOf(DropProject("atlas", "Atlas")), emptySet(), model)

        assertTrue(model.calls > 1)
        assertNull(result.notice)
        assertEquals(listOf("c1", "p2_c1"), result.set.changes.map { it.id })
    }

    @Test fun noModelFallsBackToNotesOnly() = runBlocking {
        val result = splitter.split(pile, listOf(DropProject("atlas", "Atlas")), emptySet(), model = null)

        assertFalse(result.usedModel)
        assertEquals(DropSplitter.NO_MODEL_NOTICE, result.notice)
        assertTrue(result.set.changes.all { it is Change.CreateNote && it.projectId == null })
        assertEquals(listOf("Atlas", "Acme"), result.set.changes.map { (it as Change.CreateNote).title })
    }

    @Test fun aFailedOrEmptyReplyFallsBackToo() = runBlocking {
        val failed = splitter.split(pile, emptyList(), emptySet(), FakeModel(reply = null))
        assertFalse(failed.usedModel)
        assertTrue(failed.notice!!.contains("did not answer"))
        assertEquals(2, failed.set.changes.size)

        val garbled = splitter.split(pile, emptyList(), emptySet(), FakeModel("sorry, I can't help with that"))
        assertFalse(garbled.usedModel)
        assertTrue(garbled.notice!!.contains("nothing usable"))
    }

    @Test fun theFallbackSplitsHeadingsAndLooseBulletsAndKeepsTheSourceLine() {
        val text = "- Call Lee\n- Book room\n\n## Acme\nSend the quote\n- Ask about SSO"
        val result = splitter.fallback(text, notice = null)

        assertEquals(listOf("Call Lee", "Book room", "Acme"), result.set.changes.map { (it as Change.CreateNote).title })
        val acme = result.set.changes[2]
        assertEquals("## Acme", acme.source.label)
        assertTrue((acme as Change.CreateNote).markdown.contains("- Ask about SSO"))
        assertEquals("- Call Lee", result.set.changes[0].source.label)
    }
}
