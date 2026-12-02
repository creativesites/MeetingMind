package com.craftflowtechnologies.meetingmind.feature.notes.ai

import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteZuriMenusTest {

    private fun menuFor(space: NotebookSpace) =
        NoteZuriMenus.forNote(RecordingType.GENERAL, space, hasRecording = true)

    @Test fun `each space gives four distinct first tiles`() {
        NotebookSpace.entries.forEach { space ->
            val first = menuFor(space).first
            assertEquals("$space first count", 4, first.size)
            assertEquals("$space distinct actions", 4, first.map { it.action }.toSet().size)
        }
    }

    @Test fun `heading for client call is FOR THIS CLIENT CALL`() {
        val menu = NoteZuriMenus.forNote(RecordingType.CLIENT_CALL, NotebookSpace.WORK, hasRecording = false)
        assertEquals("FOR THIS CLIENT CALL", menu.heading)
    }

    @Test fun `change chips never repeat a first tile`() {
        NotebookSpace.entries.forEach { space ->
            val menu = menuFor(space)
            val firstActions = menu.first.map { it.action }.toSet()
            menu.change.forEach { tile ->
                assertFalse("$space change ${tile.action} duplicates first", tile.action in firstActions)
            }
        }
    }

    @Test fun `read to me is the last change chip`() {
        NotebookSpace.entries.forEach { space ->
            assertEquals(ZuriAction.READ_TO_ME, menuFor(space).change.last().action)
        }
    }

    @Test fun `across rows are the three reach-past-this-note actions`() {
        val across = menuFor(NotebookSpace.WORK).across
        assertEquals(listOf(ZuriAction.DEEP_SYNTHESIS, ZuriAction.AUTOPILOT, ZuriAction.RELATED_NOTES), across.map { it.action })
        assertEquals(listOf(true, true, false), across.map { it.pro })
    }

    @Test fun `faith never offers open questions`() {
        val menu = menuFor(NotebookSpace.FAITH)
        assertTrue(menu.first.none { it.action == ZuriAction.OPEN_QUESTIONS })
        assertTrue(menu.change.none { it.action == ZuriAction.OPEN_QUESTIONS })
    }

    @Test fun `every recording type returns a menu in its space`() {
        RecordingType.entries.forEach { type ->
            val space = Workflows.space(type)
            val menu = NoteZuriMenus.forNote(type, space, hasRecording = false)
            assertTrue("$type heading", menu.heading.startsWith("FOR THIS "))
            assertEquals("$type first", 4, menu.first.size)
            assertTrue("$type ask hint", menu.askHint.isNotBlank())
        }
    }
}
