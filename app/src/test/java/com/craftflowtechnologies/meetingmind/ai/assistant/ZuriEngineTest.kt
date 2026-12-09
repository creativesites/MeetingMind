package com.craftflowtechnologies.meetingmind.ai.assistant

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTransport
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZuriEngineTest {
    private class Script(val replies: List<String>) : GeminiTransport {
        val prompts = mutableListOf<GeminiRequest>()
        override suspend fun execute(request: GeminiRequest): AiResult<String> {
            prompts += request
            return AiResult.Success(replies[prompts.size - 1])
        }
        override fun isConfigured() = true
    }

    /** Records the cloud flag of every turn, so routing can be checked. */
    private class RecordingHost(override val scope: AssistantScope) : AssistantHost {
        val cloudTurns = mutableListOf<Boolean>()
        override suspend fun outline() = ""
        override suspend fun read(call: ToolCall) = ToolResult("Read", "ok")
        override suspend fun write(call: ToolCall): Pair<ToolResult, AssistantAction> =
            ToolResult("Added", "ok") to AssistantAction("a1", "Added")
        override suspend fun beginTurn(cloud: Boolean) {
            cloudTurns += cloud
        }
    }

    private fun projectScope(confidential: Boolean = false) = AssistantScope(
        title = "Acme",
        faith = false,
        kindLabel = "Project",
        projectId = "acme",
        projectConfidential = confidential,
        space = AssistantSpace.WORK
    )

    @Test fun projectToolsAreOfferedOnlyInAProjectScope() {
        val plain = AssistantEngine(Script(emptyList()), RecordingHost(AssistantScope("Notes", false, "Notes", noteId = "n")))
        assertFalse(plain.scopedTools().contains(AssistantTool.READ_PROJECT))
        assertFalse(plain.scopedTools().contains(AssistantTool.SEARCH_PROJECT))

        val inProject = AssistantEngine(Script(emptyList()), RecordingHost(projectScope()))
        val tools = inProject.scopedTools()
        assertTrue(tools.containsAll(listOf(AssistantTool.READ_PROJECT, AssistantTool.LIST_PROJECT_ITEMS, AssistantTool.SEARCH_PROJECT)))
        assertTrue(tools.containsAll(listOf(AssistantTool.CLOSE_TASKS, AssistantTool.MERGE_TASKS, AssistantTool.SET_ITEM_STATUS)))
    }

    @Test fun nativeDeclarationsNameTheNewToolsAndTheirRequiredArgs() {
        val decls = JSONArray(AssistantTool.nativeDeclarationsJson(AssistantTool.entries)).getJSONObject(0).getJSONArray("functionDeclarations")
        val byName = (0 until decls.length()).map { decls.getJSONObject(it) }.associateBy { it.getString("name") }
        assertEquals(setOf("keep_id", "merge_ids"), requiredOf(byName.getValue("merge_tasks")))
        assertEquals(setOf("task_ids", "reason"), requiredOf(byName.getValue("close_tasks")))
        assertTrue(byName.getValue("update_task").getJSONObject("parameters").getJSONObject("properties").has("project_id"))
        // list_tasks keeps working with no arguments at all.
        assertFalse(byName.getValue("list_tasks").getJSONObject("parameters").has("required"))
        assertTrue(byName.getValue("create_note").getJSONObject("parameters").getJSONObject("properties").has("project_id"))
    }

    private fun requiredOf(decl: JSONObject): Set<String> {
        val req = decl.getJSONObject("parameters").optJSONArray("required") ?: return emptySet()
        return (0 until req.length()).map { req.getString(it) }.toSet()
    }

    @Test fun newToolNamesParseFromTheProtocol() {
        val turn = AssistantProtocol.parse(
            "{\"say\":\"\",\"calls\":[{\"tool\":\"close_tasks\",\"args\":{\"task_ids\":[\"t1\"],\"reason\":\"sent\"}}," +
                "{\"tool\":\"append_to_note\",\"args\":{\"note_id\":\"n1\",\"markdown\":\"Hi\"}}]}"
        )
        assertEquals(listOf(AssistantTool.CLOSE_TASKS, AssistantTool.APPEND_TO_NOTE), turn.calls.map { it.tool })
        assertEquals(listOf("t1"), turn.calls.first().list("task_ids"))
    }

    @Test fun confidentialProjectNeverReachesTheCloudModel() = runBlocking {
        val script = Script(emptyList())
        val host = RecordingHost(projectScope(confidential = true))
        val reply = AssistantEngine(script, host).reply(emptyList(), "where does Acme stand?")
        assertEquals(ZuriRules.CONFIDENTIAL_NO_MODEL, reply.text)
        assertTrue(reply.error)
        assertTrue("no cloud request may be made", script.prompts.isEmpty())
        assertEquals(listOf(false), host.cloudTurns)
    }

    @Test fun cloudTurnIsReportedToTheHost() = runBlocking {
        val script = Script(listOf("{\"say\":\"Acme is on track.\",\"calls\":[]}"))
        val host = RecordingHost(projectScope(confidential = false))
        val reply = AssistantEngine(script, host).reply(emptyList(), "where does Acme stand?")
        assertEquals("Acme is on track.", reply.text)
        assertEquals(listOf(true), host.cloudTurns)
        assertEquals(1, script.prompts.size)
    }
}
