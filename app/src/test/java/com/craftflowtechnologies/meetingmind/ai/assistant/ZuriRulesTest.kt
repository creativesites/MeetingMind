package com.craftflowtechnologies.meetingmind.ai.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZuriRulesTest {
    private val today = 1_800_000_000_000L
    private val yesterday = today - 86_400_000L
    private val tomorrow = today + 86_400_000L

    private fun task(
        id: String,
        projectId: String? = "acme",
        space: String? = "WORK",
        personId: String? = null,
        dueAt: Long? = null,
        doneAt: Long? = null,
        confidential: Boolean = false
    ) = TaskFacts(id, id, projectId, space, personId, dueAt, doneAt, projectConfidential = confidential)

    private val tasks = listOf(
        task("overdue", dueAt = yesterday, personId = "sam"),
        task("later", dueAt = tomorrow),
        task("finished", doneAt = yesterday, dueAt = yesterday),
        task("faith", projectId = "church", space = "FAITH"),
        task("secret", projectId = "secret", confidential = true)
    )

    @Test fun spaceAcceptsItsOwnSpaceOnly() {
        assertTrue(AssistantSpace.WORK.accepts("WORK"))
        assertFalse(AssistantSpace.WORK.accepts("FAITH"))
        assertFalse(AssistantSpace.WORK.accepts(null))
        assertTrue(AssistantSpace.EVERYTHING.accepts(null))
        assertTrue(AssistantSpace.EVERYTHING.accepts("FAITH"))
    }

    @Test fun spaceNamesParseCaseInsensitively() {
        assertEquals(AssistantSpace.LEARNING, AssistantSpace.fromName("learning"))
        assertNull(AssistantSpace.fromName("Office"))
    }

    @Test fun phoneModelTakesShortQuestionsOnly() {
        assertTrue(ZuriRules.phoneAcceptsQuestion("a".repeat(ZuriRules.PHONE_QUESTION_MAX_CHARS)))
        assertFalse(ZuriRules.phoneAcceptsQuestion("a".repeat(ZuriRules.PHONE_QUESTION_MAX_CHARS + 1)))
    }

    @Test fun phoneModelMakesOneChangeAtATime() {
        assertTrue(ZuriRules.phoneAcceptsWrites(0))
        assertTrue(ZuriRules.phoneAcceptsWrites(1))
        assertFalse(ZuriRules.phoneAcceptsWrites(2))
    }

    @Test fun confidentialProjectNeverReadsOnCloudTurn() {
        assertFalse(ZuriRules.cloudMayRead(projectConfidential = true, cloudTurn = true))
        assertTrue(ZuriRules.cloudMayRead(projectConfidential = true, cloudTurn = false))
        assertTrue(ZuriRules.cloudMayRead(projectConfidential = false, cloudTurn = true))
    }

    @Test fun filterByProjectPersonAndOverdue() {
        val q = TaskQuery(projectId = "acme", done = false, startOfToday = today)
        assertEquals(listOf("overdue", "later"), ZuriTaskFilter.select(tasks, q).map { it.id })
        assertEquals(listOf("overdue"), ZuriTaskFilter.select(tasks, q.copy(personId = "sam")).map { it.id })
        assertEquals(listOf("overdue"), ZuriTaskFilter.select(tasks, q.copy(overdue = true)).map { it.id })
        assertEquals(listOf("later"), ZuriTaskFilter.select(tasks, q.copy(overdue = false)).map { it.id })
    }

    @Test fun doneFilterSelectsFinishedTasksOnly() {
        val done = ZuriTaskFilter.select(tasks, TaskQuery(done = true, startOfToday = today))
        assertEquals(listOf("finished"), done.map { it.id })
        assertEquals(tasks.size, ZuriTaskFilter.select(tasks, TaskQuery(done = null, startOfToday = today)).size)
    }

    @Test fun overdueMeansOpenAndDueBeforeToday() {
        assertTrue(ZuriTaskFilter.isOverdue(task("a", dueAt = yesterday), today))
        assertFalse(ZuriTaskFilter.isOverdue(task("a", dueAt = yesterday, doneAt = yesterday), today))
        assertFalse(ZuriTaskFilter.isOverdue(task("a", dueAt = tomorrow), today))
        assertFalse(ZuriTaskFilter.isOverdue(task("a"), today))
    }

    @Test fun spaceFilterKeepsOtherSpacesOut() {
        val work = ZuriTaskFilter.select(tasks, TaskQuery(space = AssistantSpace.WORK, done = null, startOfToday = today))
        assertFalse(work.any { it.id == "faith" })
        val faith = ZuriTaskFilter.select(tasks, TaskQuery(space = AssistantSpace.FAITH, done = null, startOfToday = today))
        assertEquals(listOf("faith"), faith.map { it.id })
    }

    @Test fun confidentialTasksAreHiddenFromCloudTurnsOnly() {
        val cloud = ZuriTaskFilter.select(tasks, TaskQuery(done = null, cloudTurn = true, startOfToday = today))
        assertFalse(cloud.any { it.id == "secret" })
        val phone = ZuriTaskFilter.select(tasks, TaskQuery(done = null, cloudTurn = false, startOfToday = today))
        assertTrue(phone.any { it.id == "secret" })
    }
}
