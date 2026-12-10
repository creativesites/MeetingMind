package com.craftflowtechnologies.meetingmind.ai.work

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.pages.Binding
import com.craftflowtechnologies.meetingmind.core.work.pages.BindingResolver
import com.craftflowtechnologies.meetingmind.core.work.pages.ComponentType
import com.craftflowtechnologies.meetingmind.core.work.pages.PageAudience
import com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent
import com.craftflowtechnologies.meetingmind.core.work.pages.PageWords
import com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

/** A page asked for, or changed, in the person's own words. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PageInWordsTest {
    private lateinit var db: MeetMindDatabase
    private lateinit var resolver: BindingResolver
    private var ids = 0
    private val now = 1_800_000_000_000L

    private class Recording(private val reply: String?) : LanguageModel {
        val prompts = mutableListOf<String>()
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
            prompts += prompt
            return reply?.let { AiResult.Success(it) } ?: AiResult.ModelUnavailable("test", "no answer")
        }
    }

    @Before fun setUp() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        resolver = BindingResolver(db, ZoneOffset.UTC) { now }
        db.notebookDao().upsert(notebook("atlas", "{}"))
        db.notebookDao().upsert(notebook("vault", "{\"confidential\":true}"))
        db.itemDao().insert(ItemEntity(id = "r1", kind = "RISK", status = "OPEN", text = "Auth is slow", projectId = "atlas", severity = "HIGH", createdAt = now, updatedAt = now))
    }

    @After fun tearDown() = db.close()

    private fun notebook(id: String, props: String) = NotebookEntity(
        id = id, name = id.replaceFirstChar { it.uppercase() }, space = "WORK", colorHex = null, icon = null,
        createdAt = now, updatedAt = now, archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = props
    )

    private fun composer(model: LanguageModel?) = PageComposer(
        database = db, models = WorkModels { model }, resolver = resolver, clock = { now }, newId = { "id-${ids++}" }
    )

    private fun page(projectId: String = "atlas") = ProjectPage(
        id = "p", projectId = projectId, title = "Atlas for the board", purpose = PageAudience.BOARD,
        components = listOf(
            PageComponent(id = "head", type = ComponentType.STATUS_HEADER, title = "Status", binding = Binding.PROJECT_HEALTH),
            PageComponent(id = "tasks", type = ComponentType.TASK_LIST, title = "Open tasks", binding = Binding.OPEN_TASKS)
        )
    )

    private val risksFirst = """
        {"title":"Atlas: the risks","components":[
          {"type":"RISKS","binding":"OPEN_RISKS","title":"Risks"},
          {"id":"head","type":"STATUS_HEADER","binding":"PROJECT_HEALTH","title":"Status"},
          {"type":"CALLOUT","title":"Watch","text":"Auth is the thing to watch.","citations":["item:r1"]},
          {"type":"CALLOUT","title":"Uncited","text":"Invented words."}
        ]}
    """.trimIndent()

    @Test fun theAudienceIsReadFromTheWordsAndDefaultsToMe() {
        assertEquals(PageAudience.BOARD, PageWords.audienceOf("A one-pager for the board on the risks"))
        assertEquals(PageAudience.CLIENT, PageWords.audienceOf("something calm I can send the client"))
        assertEquals(PageAudience.TEAM, PageWords.audienceOf("What should the team look at on Monday?"))
        assertEquals(PageAudience.ME, PageWords.audienceOf("what am I late on"))
        // "steam" is not "team", and "aboard" is not "board".
        assertEquals(PageAudience.ME, PageWords.audienceOf("steam pipes aboard"))
        assertEquals("a b c", PageWords.clean("  a \n b\t c  "))
        assertEquals(PageWords.MAX_REQUEST, PageWords.clean("x".repeat(900)).length)
    }

    @Test fun aRequestInWordsReachesTheComposerAsAsked() = runBlocking {
        val model = Recording(risksFirst)
        val composed = composer(model).compose("atlas", PageAudience.BOARD, fullAccess = true, request = "a one-pager on the risks")!!
        assertTrue(composed.usedCloud)
        assertTrue(model.prompts.single().contains("<request>a one-pager on the risks</request>"))
        assertEquals(ComponentType.RISKS, composed.page.components.first().type)
        // With no request the prompt carries no request block.
        val plain = Recording(risksFirst)
        composer(plain).compose("atlas", PageAudience.BOARD, fullAccess = true)
        assertFalse(plain.prompts.single().contains("<request>"))
    }

    @Test fun aChangeInWordsReordersKeepsIdsAndDropsWhatFailsTheChecks() = runBlocking {
        val model = Recording(risksFirst)
        val result = composer(model).revise(page(), "put the risks first and drop the task list")
        assertTrue(result.changed)
        assertEquals("Atlas: the risks", result.page.title)
        assertEquals("p", result.page.id)
        assertEquals(listOf(ComponentType.RISKS, ComponentType.STATUS_HEADER, ComponentType.CALLOUT), result.page.components.map { it.type })
        assertEquals("head", result.page.components[1].id)
        assertEquals("Changed. 1 part did not pass the checks and was left out.", result.why)
        val prompt = model.prompts.single()
        assertTrue(prompt.contains("<request>put the risks first and drop the task list</request>"))
        assertTrue(prompt.contains("id=tasks | TASK_LIST | binding=OPEN_TASKS"))
    }

    @Test fun aLockedProjectIsNeverSentAndThePageStaysAsItWas() = runBlocking {
        val model = Recording(risksFirst)
        val before = page("vault")
        val result = composer(model).revise(before, "put the risks first")
        assertFalse(result.changed)
        assertEquals(before, result.page)
        assertTrue(result.why.startsWith("You locked this project"))
        assertTrue(model.prompts.isEmpty())
    }

    @Test fun withNoCloudOrNoAnswerThePageStaysAndTheReasonIsSaid() = runBlocking {
        val before = page()
        val offline = composer(null).revise(before, "put the risks first")
        assertFalse(offline.changed)
        assertEquals(before, offline.page)
        assertTrue(offline.why.contains("could not reach the cloud"))

        val silent = composer(Recording(null)).revise(before, "put the risks first")
        assertFalse(silent.changed)
        assertTrue(silent.why.startsWith("Zuri did not answer"))

        val nonsense = composer(Recording("Sure, here you go.")).revise(before, "put the risks first")
        assertFalse(nonsense.changed)
        assertTrue(nonsense.why.contains("could not be read"))

        assertEquals("Say what to change.", composer(Recording(risksFirst)).revise(before, "   ").why)
    }
}
