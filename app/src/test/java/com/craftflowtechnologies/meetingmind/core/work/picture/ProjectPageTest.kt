package com.craftflowtechnologies.meetingmind.core.work.picture

import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.feature.work.room.AddableParts
import com.craftflowtechnologies.meetingmind.feature.work.room.RoomRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The project page: how it is arranged, facts put right by hand, notes out of date, and what moved since last time. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectPageTest {
    private val day = 86_400_000L
    private fun note(id: String, at: Long, vararg facts: Pair<String, String>, old: Boolean = false) =
        SourceNote(id, "Note $id", at, NoteKnowledge(facts = facts.map { (l, v) -> Fact(l, v, "$l is $v") }), old)

    private fun row(id: String, kind: RowKind = RowKind.TASK, due: Long? = null, made: Long = 1, done: Long? = null, text: String = "Thing $id") =
        PictureRow(id, kind, text, done != null, due, createdAt = made, doneAt = done)

    private fun state(rows: List<PictureRow>, picture: ProjectPicture = ProjectPicture.build(emptyList(), rows)) = ProjectState(
        NotebookEntity("p", "Atlas", "WORK", null, null, createdAt = 1, updatedAt = 1, archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = "{}"),
        emptyList(), rows, picture, null, locked = false, unread = 0
    )

    // ------------------------------------------------------------------ arranging

    @Test fun aNewPartGoesToTheBottomMarkedNewAndTheOrderIsKept() {
        val first = PageLayout()
        assertEquals("the app's own order until it has been looked at", listOf("stand", "facts"), first.arrange(listOf("stand", "facts")))
        assertFalse(first.isNew("facts"))
        val seen = first.looked(listOf("stand", "facts")).move(listOf("stand", "facts"), "facts", PageLayout.Move.UP)
        val parts = listOf("stand", "flow", "facts")
        assertEquals(listOf("facts", "stand", "flow"), seen.arrange(parts))
        assertTrue(seen.isNew("flow"))
        assertFalse(seen.looked(parts).isNew("flow"))
        // A part that goes away for a while comes back to its place.
        val away = seen.looked(parts).looked(listOf("flow", "facts"))
        assertEquals(setOf("facts", "stand", "flow"), away.arrange(parts).toSet())
    }

    @Test fun hiddenPinnedAndAddedPartsSurviveBeingStored() {
        val chart = AddableParts.first { it.id == "done-weekly" }
        val layout = PageLayout().hide("facts").add(chart).pin(PageLayout.keyOf(chart), true)
        val back = PageLayout.fromJson(org.json.JSONObject(layout.toJson().toString()))
        assertEquals(listOf("x:done-weekly", "stand"), back.arrange(listOf("stand", "facts")))
        assertEquals(chart.binding, back.added.single().binding)
        assertEquals(chart.chart, back.added.single().chart)
        assertEquals(listOf("stand"), back.remove("x:done-weekly").arrange(listOf("stand", "facts")))
        assertEquals("a part of the app's own is hidden, not lost", listOf("stand", "facts"), PageLayout().remove("facts").show("facts").arrange(listOf("stand", "facts")))
    }

    // ------------------------------------------------------------------ facts

    @Test fun aFactPutRightByHandStandsUntilALaterNoteSaysOtherwise() {
        val fix = mapOf("budget" to FactFix("Budget", "K900", 5))
        val now = ProjectPicture.build(listOf(note("a", 1, "Budget" to "K500")), emptyList(), fixes = fix).facts.single()
        assertEquals("K900", now.current.value)
        assertTrue(now.current.ref.byHand)
        assertEquals("K500", now.changedFrom?.value)
        assertFalse(now.disagrees)
        val later = ProjectPicture.build(listOf(note("a", 1, "Budget" to "K500"), note("b", 9, "Budget" to "K700")), emptyList(), fixes = fix).facts.single()
        assertTrue("a later note is asked about, never quietly followed", later.disagrees)
        assertEquals("a fact no note gives", "Lusaka", ProjectPicture.build(emptyList(), emptyList(), fixes = mapOf("venue" to FactFix("Venue", "Lusaka", 5))).facts.single().current.value)
    }

    @Test fun aNoteOutOfDateOnlySpeaksWhereNoOtherDoes() {
        val facts = ProjectPicture.build(listOf(note("a", 1, "Budget" to "K500", "Venue" to "Ndola", old = true), note("b", 2, "Budget" to "K700")), emptyList()).facts
        assertEquals("K700", facts.first { it.label == "Budget" }.current.value)
        assertEquals(1, facts.first { it.label == "Budget" }.values.size)
        assertEquals("Ndola", facts.first { it.label == "Venue" }.current.value)
    }

    // ------------------------------------------------------------------ what is asked, and how it is going

    @Test fun aProjectIsAskedOnlyForWhatItNeeds() {
        fun gaps(vararg rows: PictureRow) = ProjectPicture.build(listOf(note("a", 1, "Venue" to "Ndola")), rows.toList()).parts.filterIsInstance<PagePart.Missing>().flatMap { it.gaps }
        assertTrue("nobody asked about money", gaps(row("1", due = 5)).none { "price" in it })
        assertTrue(gaps(row("1", due = 5, text = "Send the invoice")).any { "price" in it })
        assertTrue("nothing to do, so no date to ask for", gaps(row("1", RowKind.RISK)).isEmpty())
    }

    @Test fun onTrackIsSaidOnlyWhenTheCountsSaySo() {
        val now = 1_800_000_000_000L
        fun word(vararg rows: PictureRow) = RoomRules.lineOf(state(rows.toList()), now).let { RoomRules.statusWord(it)?.first to RoomRules.statusWhy(it, now) }
        assertEquals("On track", word(row("1", due = now + 3 * day, made = now - day), row("2", made = now - day, done = now)).first)
        assertEquals("No dates", word(row("1", made = now - day)).first)
        assertEquals("Quiet" to "1 thing open, and nothing has moved in 20 days", word(row("1", due = now + 3 * day, made = now - 20 * day)))
        assertEquals("Late", word(row("1", due = now - 2 * day, made = now - 3 * day)).first)
        assertEquals("All done", word(row("1", made = now - 3 * day, done = now - day)).first)
        assertEquals(null, word().first)
    }

    @Test fun whatMovedSinceLastTimeIsListed() {
        val rows = listOf(row("1", made = 2), row("2", made = 20), row("3", made = 2, done = 30), row("4", RowKind.RISK, made = 40))
        val picture = ProjectPicture.build(listOf(note("a", 1, "Budget" to "K500"), note("b", 25, "Venue" to "Ndola")), rows)
        assertEquals(listOf("Venue: Ndola", "Done: Thing 3", "New to do: Thing 2", "Watch out: Thing 4"), SinceVisit.lines(state(rows, picture), 10))
        assertTrue("a first visit has nothing to compare with", SinceVisit.lines(state(rows, picture), null).isEmpty())
        assertTrue(SinceVisit.lines(state(rows, picture).copy(locked = true), 10).isEmpty())
    }

    // ------------------------------------------------------------------ tables and code

    @Test fun tablesAndCodeAreCopiedExactlyFromTheNote() {
        val md = "## Prices\n\n| Item | Cost |\n|---|---|\n| Stage | K500 |\n| Sound | K200 |\n\n## Setup\n\n```bash\nnpm run build\n```\n"
        val block = NoteBlock(id = "b", noteId = "n", position = 0, type = NoteBlockType.MARKDOWN, content = RichText.plain(md))
        val (tables, code) = NoteParts.of("n", "Plan", listOf(block))
        assertEquals("Prices", tables.single().title)
        assertEquals(listOf("Item", "Cost"), tables.single().header)
        assertEquals(listOf(listOf("Stage", "K500"), listOf("Sound", "K200")), tables.single().rows)
        assertEquals("npm run build", code.single().code)
        assertEquals("bash", code.single().language)
    }
}
