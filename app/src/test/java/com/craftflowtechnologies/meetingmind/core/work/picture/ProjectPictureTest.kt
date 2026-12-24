package com.craftflowtechnologies.meetingmind.core.work.picture

import com.craftflowtechnologies.meetingmind.ai.work.LongText
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The page composed from note readings and items. Robolectric only for org.json. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectPictureTest {

    private fun note(id: String, at: Long, vararg facts: Pair<String, String>, summary: String? = null, answers: List<Answer> = emptyList()) =
        SourceNote(id, "Note $id", at, NoteKnowledge(
            summary = summary?.let { Cited(it, it) },
            facts = facts.map { Fact(it.first, it.second, "${it.first}: ${it.second}") },
            answers = answers
        ))

    private val rows = listOf(
        PictureRow("t1", RowKind.TASK, "Send the quote", done = false, dueAt = 5),
        PictureRow("t2", RowKind.TASK, "Book the room", done = false, owner = "Ann"),
        PictureRow("q1", RowKind.QUESTION, "Who pays for hosting?", done = false),
        PictureRow("d1", RowKind.DECISION, "Use the blue design", done = false)
    )

    @Test
    fun `an entry whose quote is not in the note is dropped`() {
        val json = JSONObject("""{"summary":{"text":"All good","quote":"nowhere to be seen"},
            "facts":[{"label":"Price","value":"K500","quote":"the price is **K500**"},{"label":"Seats","value":"9","quote":"nine seats"}]}""")
        val k = KnowledgeJson.parse(json, "We agreed the price is K500 today.")
        assertNull(k.summary)
        assertEquals(listOf("Price"), k.facts.map { it.label })
        assertEquals(k, KnowledgeJson.decode(KnowledgeJson.encode(k)))
    }

    @Test
    fun `two answers for one fact are a disagreement until the person picks`() {
        val notes = listOf(note("a", 1, "Launch date" to "14 October"), note("b", 2, "Launch date" to "21 October"))
        val open = ProjectPicture.build(notes, emptyList())
        assertEquals(1, open.disagreements)
        assertEquals("clash", open.parts.first().key)

        val picks = mapOf("launch date" to "14 October", ProjectPicture.seenKey("launch date") to "2")
        val picked = ProjectPicture.build(notes, emptyList(), picks)
        assertEquals(0, picked.disagreements)
        assertEquals("14 October", picked.facts.single().current.value)

        val later = ProjectPicture.build(notes + note("c", 3, "Launch date" to "28 October"), emptyList(), picks)
        assertEquals("a newer value asks again", 1, later.disagreements)
    }

    @Test
    fun `parts appear only when there is something to put in them`() {
        val p = ProjectPicture.build(listOf(note("a", 1, "Price" to "K500", summary = "Waiting on the client.")), rows)
        assertEquals(listOf("stand", "facts", "todo", "wait", "open", "decided", "gaps"), p.parts.map { it.key })
        assertTrue(ProjectPicture.build(emptyList(), emptyList()).parts.isEmpty())
    }

    @Test
    fun `a later note that answers a question moves it out of the questions`() {
        val answered = note("b", 2, answers = listOf(Answer("Who pays for hosting?", "The client", "client pays")))
        val p = ProjectPicture.build(listOf(answered), rows)
        assertTrue(p.parts.none { it.key == "open" })
        assertTrue(p.parts.any { it.key == "answered" })
    }

    @Test
    fun `news says what the new note settled, added and contradicted`() {
        val a = note("a", 1, "Price" to "K500")
        val before = ProjectPicture.build(listOf(a), rows)
        val afterRows = rows.map { if (it.id == "t1") it.copy(done = true) else it } + PictureRow("t3", RowKind.TASK, "Call Ben", done = false)
        val after = ProjectPicture.build(listOf(a, note("b", 2, "Price" to "K650")), afterRows)
        val news = News.between(rows, afterRows, PictureDiff.between(before, after), "b", "Note b")!!
        assertEquals("Your notes now disagree on price: K500 or K650", news.lines[0])
        assertTrue("Settled: Send the quote" in news.lines)
        assertTrue("New to do: Call Ben" in news.lines)
        assertEquals(1, news.added)
        assertEquals(1, news.settled)
        assertEquals(news, ProjectNews.fromJson(news.toJson()))
        assertNull(News.between(rows, rows, PictureDiff.between(before, before), "a", "Note a"))
    }

    @Test
    fun `long text is cut into parts that lose nothing`() {
        val paragraphs = (1..200).map { "Paragraph $it " + "word ".repeat(40) }
        val parts = LongText.parts(paragraphs.joinToString("\n\n"), 2_000)
        assertTrue(parts.size > 1)
        assertTrue(parts.all { it.length <= 2_000 })
        val joined = parts.joinToString("\n\n")
        assertTrue(paragraphs.all { it.trim() in joined })
    }

    @Test fun aLaterNoteThatSaysTheValueMovedIsAnUpdateNotADisagreement() {
        val facts = ProjectPicture.build(
            listOf(
                SourceNote("a", "Kickoff", 1, NoteKnowledge(facts = listOf(Fact("Launch date", "14 October", "Launch date is 14 October")))),
                SourceNote("b", "Call", 2, NoteKnowledge(facts = listOf(Fact("Go live", "21 October", "Go live moved to 21 October", replaces = true))))
            ),
            emptyList()
        ).facts
        val launch = facts.single()
        assertEquals("21 October", launch.current.value)
        assertEquals("14 October", launch.changedFrom?.value)
        assertFalse(launch.disagrees)
    }

    @Test fun twoValuesWithNothingSayingWhichIsRightStillDisagree() {
        val fact = ProjectPicture.build(
            listOf(
                SourceNote("a", "Kickoff", 1, NoteKnowledge(facts = listOf(Fact("Launch", "14 October", "Launch: 14 October")))),
                SourceNote("b", "Call", 2, NoteKnowledge(facts = listOf(Fact("Release date", "21 October", "Release date 21 October"))))
            ),
            emptyList()
        ).facts.single()
        assertTrue(fact.disagrees)
        assertNull(fact.changedFrom)
        assertNotEquals(ProjectPicture.factKey("Price"), ProjectPicture.factKey("Cost"))
    }
}
