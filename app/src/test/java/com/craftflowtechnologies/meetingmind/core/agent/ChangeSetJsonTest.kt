package com.craftflowtechnologies.meetingmind.core.agent

import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ChangeSetJsonTest {
    private val createdAt = 1_800_000_000_000L

    @Test fun parsesValidChangesInsideProseAndFences() {
        val reply = """
            Here is the change set:
            ```json
            {"title":"Tidy Acme","changes":[
              {"kind":"CREATE_TASK","label":"Add a quote task","title":"Send the quote","dueAt":"2026-12-10","projectId":"acme",
               "source":{"label":"From the call","meetingId":"m1","startMs":4200},"id":"c1"},
              {"kind":"close_tasks","label":"Close the call task","taskIds":["t3","t3"," "],"reason":"Done on the call","id":"c2"},
              {"type":"SET_ITEM_STATUS","label":"Mark the old date superseded","itemId":"d1","status":"SUPERSEDED","reason":"Moved"},
              {"kind":"APPEND_TO_NOTE","label":"Add the actions","noteId":"n1","markdown":"- Send it"}
            ]}
            ```
            Let me know if you want more.
        """.trimIndent()
        val set = ChangeSetJson.parse(reply, createdAt)
        assertEquals("Tidy Acme", set.title)
        assertEquals(createdAt, set.createdAt)
        assertEquals(4, set.changes.size)

        val task = set.changes[0] as Change.CreateTask
        assertEquals("c1", task.id)
        assertEquals("Send the quote", task.title)
        assertEquals(LocalDate.of(2026, 12, 10).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), task.dueAt)
        assertEquals(ChangeSource("From the call", meetingId = "m1", startMs = 4200L), task.source)

        assertEquals(listOf("t3"), (set.changes[1] as Change.CloseTasks).taskIds)
        assertEquals(ItemStatus.SUPERSEDED, (set.changes[2] as Change.SetItemStatus).status)
        // A change with no source gets one from its label.
        assertEquals("Add the actions", set.changes[3].source.label)
    }

    @Test fun dropsUnknownKindsAndIncompleteChangesWithoutKeepingHalves() {
        val reply = """{"changes":[
            {"kind":"DELETE_EVERYTHING","label":"Nope","id":"x1"},
            {"kind":"CREATE_TASK","label":"No title","id":"x2"},
            {"kind":"SET_ITEM_STATUS","label":"Bad status","itemId":"d1","status":"MAYBE","id":"x3"},
            {"kind":"UPDATE_TASK","label":"Bad date","taskId":"t1","dueAt":"next Tuesday","id":"x4"},
            {"kind":"CREATE_ITEM","label":"Bad kind","itemKind":"GOSSIP","text":"x","projectId":"p","id":"x5"},
            {"kind":"CLOSE_TASKS","label":"No ids","taskIds":[],"id":"x6"},
            {"kind":"FILE_NOTE","noteId":"n1","projectId":"p","id":"x7"},
            {"kind":"CREATE_ITEM","label":"Good risk","itemKind":"risk","text":"Vendor may slip","projectId":"p","severity":"HIGH","id":"ok"}
        ]}"""
        val set = ChangeSetJson.parse(reply, createdAt)
        assertEquals(listOf("ok"), set.changes.map { it.id })
        val risk = set.changes.single() as Change.CreateItem
        assertEquals(ItemKind.RISK, risk.kind)
        assertEquals("HIGH", risk.severity)
    }

    @Test fun garbageGivesAnEmptySetNotAnError() {
        assertTrue(ChangeSetJson.parse("I could not do that.", createdAt).changes.isEmpty())
        assertTrue(ChangeSetJson.parse("{not json", createdAt).changes.isEmpty())
        assertTrue(ChangeSetJson.parse("""{"changes":"nope"}""", createdAt).changes.isEmpty())
    }

    @Test fun generatesIdsWhenTheReplyHasNone() {
        var n = 0
        val set = ChangeSetJson.parse(
            """{"changes":[{"kind":"APPEND_TO_NOTE","label":"Add","noteId":"n1","markdown":"x"}]}""",
            createdAt
        ) { "gen${++n}" }
        val changeId = set.changes.single().id
        assertTrue(changeId.startsWith("gen"))
        assertTrue(set.id.startsWith("gen"))
        assertTrue(changeId != set.id)
    }

    @Test fun storedFormReadsBackEqual() {
        val source = ChangeSource("From the call", noteId = "n1", meetingId = "m1", startMs = 9L, itemId = "d1")
        val set = ChangeSet(
            id = "set1",
            title = "Everything",
            createdAt = createdAt,
            changes = listOf(
                Change.CreateNote("c1", "Add a note", source, title = "Recap", markdown = "Body", projectId = "p"),
                Change.CreateTask("c2", "Add a task", source, title = "Task", dueAt = 123L, ownerName = "Priya", projectId = "p"),
                Change.UpdateTask("c3", "Move it", source, taskId = "t1", dueAt = 456L, ownerPersonId = "s1", title = "Renamed", projectId = "p"),
                Change.CloseTasks("c4", "Close", source, taskIds = listOf("t1", "t2"), reason = "Done"),
                Change.MergeTasks("c5", "Merge", source, keepId = "t1", mergeIds = listOf("t9")),
                Change.CreateItem("c6", "Risk", source, kind = ItemKind.RISK, text = "Slip", projectId = "p", severity = "HIGH"),
                Change.SetItemStatus("c7", "Supersede", source, itemId = "d1", status = ItemStatus.SUPERSEDED, reason = "Moved", supersededById = "d2"),
                Change.FileNote("c8", "File", source, noteId = "n1", projectId = "p"),
                Change.AppendToNote("c9", "Append", source, noteId = "n1", markdown = "- item"),
            )
        )
        val back = ChangeSetJson.parse(ChangeSetJson.toJson(set), createdAt = 0L)
        assertEquals(set, back)
    }
}
