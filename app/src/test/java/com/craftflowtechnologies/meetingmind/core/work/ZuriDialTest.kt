package com.craftflowtechnologies.meetingmind.core.work

import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The per-project dial: Watch, Propose, Handle safe things. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZuriDialTest {
    private val src = ChangeSource("Pasted text")
    private val note = Change.CreateNote("c1", "Note", src, title = "Plan", markdown = "# Plan", projectId = "p1")
    private val task = Change.CreateTask("c2", "Task", src, title = "Send the quote", projectId = "p1")
    private val item = Change.CreateItem("c3", "Decision", src, kind = ItemKind.DECISION, text = "Ship in May", projectId = "p1")
    private val status = Change.SetItemStatus("c4", "Set status", src, itemId = "i1", status = ItemStatus.ANSWERED, reason = "Answered")
    private val append = Change.AppendToNote("c5", "Add to note", src, noteId = "n1", markdown = "More")

    @Test
    fun aProjectWithNoDialAddsNewThingsByItself() {
        assertEquals(ZuriDial.HANDLE, ZuriDials.of(null))
        assertEquals(ZuriDial.HANDLE, ZuriDials.of(""))
        assertEquals(ZuriDial.HANDLE, ZuriDials.of("""{"status":"Active"}"""))
        assertEquals(ZuriDial.HANDLE, ZuriDials.of("not json"))
        assertEquals(ZuriDial.HANDLE, ZuriDials.of("""{"zuri":"everything"}"""))
    }

    @Test
    fun settingTheDialKeepsEveryOtherProperty() {
        val stored = ZuriDials.put("""{"status":"On hold","confidential":true,"orgId":"o1"}""", ZuriDial.HANDLE)
        val props = JSONObject(stored)
        assertEquals("On hold", props.getString("status"))
        assertTrue(props.getBoolean("confidential"))
        assertEquals("o1", props.getString("orgId"))
        assertEquals(ZuriDial.HANDLE, ZuriDials.of(stored))
        assertEquals(ZuriDial.WATCH, ZuriDials.of(ZuriDials.put(stored, ZuriDial.WATCH)))
    }

    @Test
    fun handleNeedsAPaidPlanAndAnUnlockedProject() {
        assertEquals(ZuriDial.HANDLE, ZuriDials.inForce(ZuriDial.HANDLE, mayHandle = true, locked = false))
        assertEquals(ZuriDial.PROPOSE, ZuriDials.inForce(ZuriDial.HANDLE, mayHandle = false, locked = false))
        assertEquals(ZuriDial.PROPOSE, ZuriDials.inForce(ZuriDial.HANDLE, mayHandle = true, locked = true))
        assertEquals(ZuriDial.WATCH, ZuriDials.inForce(ZuriDial.WATCH, mayHandle = false, locked = true))
        assertEquals(ZuriDial.PROPOSE, ZuriDials.inForce(ZuriDial.PROPOSE, mayHandle = true, locked = false))
    }

    @Test
    fun onlyNewThingsAreSafe() {
        assertTrue(ZuriDials.safe(note))
        assertTrue(ZuriDials.safe(task))
        assertTrue(ZuriDials.safe(item))
        assertFalse(ZuriDials.safe(status))
        assertFalse(ZuriDials.safe(append))
        assertFalse(ZuriDials.safe(Change.CloseTasks("c6", "Close", src, taskIds = listOf("t1"), reason = "Done")))
        assertFalse(ZuriDials.safe(Change.MergeTasks("c7", "Merge", src, keepId = "t1", mergeIds = listOf("t2"))))
        assertFalse(ZuriDials.safe(Change.FileNote("c8", "File", src, noteId = "n1", projectId = "p1")))
        assertFalse(ZuriDials.safe(Change.UpdateTask("c9", "Update", src, taskId = "t1")))
    }

    @Test
    fun onlyHandleFilesAtOnceAndOnlyTheSafePieces() {
        val pieces = listOf(note, status, task, append, item)
        assertEquals(listOf(note, task, item), ZuriDials.fileAtOnce(ZuriDial.HANDLE, pieces))
        assertTrue(ZuriDials.fileAtOnce(ZuriDial.PROPOSE, pieces).isEmpty())
        assertTrue(ZuriDials.fileAtOnce(ZuriDial.WATCH, pieces).isEmpty())
    }
}
