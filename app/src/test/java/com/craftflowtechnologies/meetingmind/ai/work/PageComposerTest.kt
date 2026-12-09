package com.craftflowtechnologies.meetingmind.ai.work

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.pages.Binding
import com.craftflowtechnologies.meetingmind.core.work.pages.BindingFilter
import com.craftflowtechnologies.meetingmind.core.work.pages.BindingResolver
import com.craftflowtechnologies.meetingmind.core.work.pages.BoundData
import com.craftflowtechnologies.meetingmind.core.work.pages.ComponentType
import com.craftflowtechnologies.meetingmind.core.work.pages.PageAudience
import com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent
import com.craftflowtechnologies.meetingmind.core.work.pages.PageRules
import com.craftflowtechnologies.meetingmind.core.work.pages.PageWindow
import com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPage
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
import java.time.LocalDate
import java.time.ZoneOffset

/** The composer: deterministic layouts, the cloud reply checked by the rules, and the plan and privacy gates. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PageComposerTest {
    private lateinit var db: MeetMindDatabase
    private lateinit var resolver: BindingResolver
    private var ids = 0

    @Before
    fun setup() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        resolver = BindingResolver(db, ZoneOffset.UTC) { NOW }
        db.notebookDao().upsert(notebook("atlas", "{\"status\":\"Active\"}"))
        db.notebookDao().upsert(notebook("vault", "{\"confidential\":true}"))
        db.taskDao().upsert(TaskEntity(
            id = "t2", title = "Book the cut-over window", notes = "", kind = "TASK", dueAt = null, remindAt = null,
            repeat = "NONE", doneAt = null, personId = null, noteId = null, blockId = null, meetingId = null, startMs = null,
            scripture = null, createdAt = NOW, updatedAt = NOW, deletedAt = null, listId = "atlas"
        ))
        db.itemDao().insert(ItemEntity(id = "r1", kind = "RISK", status = "OPEN", text = "Auth is slow", projectId = "atlas", severity = "HIGH", createdAt = NOW, updatedAt = NOW))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun aDeterministicLayoutExistsForEveryAudience() = runBlocking {
        PageAudience.entries.forEach { audience ->
            val composer = composer(models = null)
            val result = composer.compose("atlas", audience, fullAccess = true)!!
            assertFalse(result.usedCloud)
            val parts = result.page.components
            assertEquals(ComponentType.STATUS_HEADER, parts.first().type)
            assertTrue("$audience has parts", parts.size >= 4)
            // Every fallback part must pass the same rules a cloud reply does.
            val known = resolver.evidence("atlas").map { it.citation }.toSet()
            assertEquals(parts.size, PageRules.check(parts, known).size)
        }
    }

    @Test
    fun theMeLayoutShowsTheUsersOwnOpenTasks() = runBlocking {
        val me = composer(null).compose("atlas", PageAudience.ME, fullAccess = false)!!.page
        val mine = me.components.first { it.binding == Binding.OPEN_TASKS && it.filter.ownerName == "You" }
        assertEquals(BindingFilter(ownerName = "You"), mine.filter)
        assertTrue(me.components.any { it.binding == Binding.OPEN_TASKS && it.filter.window == PageWindow.OVERDUE })
    }

    @Test
    fun theClientLayoutCitesTheProjectAndHasNoInternalTaskList() = runBlocking {
        val client = composer(null).compose("atlas", PageAudience.CLIENT, fullAccess = true)!!.page
        assertTrue(client.components.none { it.type == ComponentType.TASK_LIST })
        val standing = client.components.first { it.type == ComponentType.WHERE_IT_STANDS }
        assertEquals(listOf("project:atlas"), standing.citations)
    }

    @Test
    fun aConfidentialProjectNeverReachesTheModel() = runBlocking {
        val model = RecordingModels(validReply())
        val result = composerFor(model).compose("vault", PageAudience.BOARD, fullAccess = true)!!
        assertEquals(0, model.calls)
        assertFalse(result.usedCloud)
    }

    @Test
    fun aFreeProjectUsesTheDeterministicLayoutWithoutTheCloud() = runBlocking {
        val model = RecordingModels(validReply())
        val result = composerFor(model).compose("atlas", PageAudience.TEAM, fullAccess = false)!!
        assertEquals(0, model.calls)
        assertFalse(result.usedCloud)
    }

    @Test
    fun aProReplyIsParsedAndCheckedByTheRules() = runBlocking {
        val model = RecordingModels(validReply())
        val result = composerFor(model).compose("atlas", PageAudience.BOARD, fullAccess = true)!!
        assertEquals(1, model.calls)
        assertTrue(result.usedCloud)
        assertEquals("Board status for Atlas", result.page.title)
        // The unknown binding and the uncited prose are dropped; the cited prose and the header stay.
        assertEquals(listOf(ComponentType.STATUS_HEADER, ComponentType.WHERE_IT_STANDS), result.page.components.map { it.type })
        assertEquals(2, result.dropped)
        assertEquals(listOf("item:r1"), result.page.components.last().citations)
    }

    @Test
    fun anUnusableReplyFallsBackToTheLayout() = runBlocking {
        val result = composerFor(RecordingModels("I cannot do that.")).compose("atlas", PageAudience.TEAM, fullAccess = true)!!
        assertFalse(result.usedCloud)
        assertEquals(ComponentType.STATUS_HEADER, result.page.components.first().type)
    }

    @Test
    fun aMissingProjectComposesNothing() = runBlocking {
        assertNull(composer(null).compose("nope", PageAudience.ME, fullAccess = true))
    }

    @Test
    fun refreshingWordsChangesOnlyTheProse() = runBlocking {
        val composer = composerFor(RecordingModels("""{"texts":[{"id":"where","text":"Now on plan.","citations":["project:atlas"]}]}"""))
        val page = ProjectPage(
            id = "p", projectId = "atlas", title = "T", purpose = PageAudience.CLIENT,
            components = listOf(
                PageComponent(id = "head", type = ComponentType.STATUS_HEADER, binding = Binding.PROJECT_HEALTH),
                PageComponent(id = "where", type = ComponentType.WHERE_IT_STANDS, text = "Old words.", citations = listOf("project:atlas"))
            )
        )
        val after = composer.refreshWords(page, fullAccess = true)
        assertEquals("Now on plan.", after.components[1].text)
        assertEquals(page.components[0], after.components[0])
    }

    @Test
    fun refreshingWithoutProOrModelChangesNothing() = runBlocking {
        val page = ProjectPage(
            id = "p", projectId = "atlas", title = "T", purpose = PageAudience.ME,
            components = listOf(PageComponent(id = "where", type = ComponentType.WHERE_IT_STANDS, text = "Old.", citations = listOf("project:atlas")))
        )
        val model = RecordingModels("""{"texts":[{"id":"where","text":"New.","citations":["project:atlas"]}]}""")
        assertEquals(page, composerFor(model).refreshWords(page, fullAccess = false))
        assertEquals(0, model.calls)
        assertEquals(page, composer(null).refreshWords(page, fullAccess = true))
    }

    @Test
    fun theFallbackNumbersComeFromTheBindingNotTheModel() = runBlocking {
        val header = composer(null).fallbackComponents("atlas", PageAudience.BOARD).first()
        val data = resolver.resolve("atlas", header.binding!!) as BoundData.Health
        assertEquals(Binding.PROJECT_HEALTH, header.binding)
        assertTrue(data.scope >= 1)
    }

    private fun composer(models: WorkModels?) = PageComposer(
        database = db,
        models = models,
        resolver = resolver,
        clock = { NOW },
        newId = { "id-${ids++}" }
    )

    private fun composerFor(model: RecordingModels) = composer(WorkModels { sensitive -> model.forPack(sensitive) })

    private fun validReply(): String = """
        {"title":"Board status for Atlas","components":[
          {"type":"STATUS_HEADER","binding":"PROJECT_HEALTH"},
          {"type":"WHERE_IT_STANDS","title":"Where it stands","text":"Auth is the thing to watch.","citations":["item:r1"]},
          {"type":"WHERE_IT_STANDS","title":"Uncited","text":"Invented words."},
          {"type":"CHART","binding":"NOT_A_BINDING","title":"Unknown"}
        ]}
    """.trimIndent()

    private fun notebook(id: String, props: String) = NotebookEntity(
        id = id, name = id.replaceFirstChar { it.uppercase() }, space = "WORK", colorHex = null, icon = null,
        createdAt = NOW, updatedAt = NOW, archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = props
    )

    /** Counts calls. Returns [reply] for any request, or nothing when [reply] is null. */
    private class RecordingModels(private val reply: String?) {
        var calls = 0
        fun forPack(sensitive: Boolean): LanguageModel? {
            calls++
            return reply?.let { Fake(it) }
        }
    }

    private class Fake(private val reply: String) : LanguageModel {
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> = AiResult.Success(reply)
    }

    private companion object {
        val NOW: Long = LocalDate.of(2026, 12, 8).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 12 * 3_600_000L
    }
}
