package com.craftflowtechnologies.meetingmind.core.circles2

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.voice.SpeechSegment
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.devotional.Devotional
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalOrigin
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalRepository
import com.craftflowtechnologies.meetingmind.core.devotional.LocalDay
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Sharing a sermon or a devotional, keeping a copy, and what is read aloud. */
@RunWith(RobolectricTestRunner::class)
class SermonShareTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val notes get() = NoteRepository(context, MeetMindDatabase.getInstance(context))
    private val bridge get() = ShareBridge(context)

    private val sermon = SharedThing.Sermon(
        title = "Whose house you are in",
        date = 1_765_000_000_000,
        scripture = listOf("Psalm 27:4"),
        mainMessage = "Dwelling comes before doing.",
        keyPoints = listOf("Ask for one thing.", "Stay when it is quiet."),
        quotes = listOf("You cannot borrow yesterday's presence"),
        application = "Take ten quiet minutes each morning.",
        prayerPoints = listOf("For the families of the church."),
        questions = listOf("What would you ask for first?")
    )

    private fun block(key: String?, text: String, type: NoteBlockType = NoteBlockType.PARAGRAPH) =
        NoteBlock(NoteRepository.newId("blk"), "", 0, type, RichText.plain(text), sectionKey = key)

    @Test fun `a sermon survives the round trip`() {
        assertEquals(sermon, SharePayload.decode(SharePayload.encode(sermon)))
        val info = SharePayload.infoFor(sermon)
        assertEquals(ShareKind.Sermon, info.kind)
        assertEquals("Psalm 27:4 · Dwelling comes before doing.", info.summary)
        assertTrue(info.detail().contains("2 points"))
        assertEquals(info, ShareInfo.from(mapOf("kind" to "sermon", "title" to info.title, "summary" to info.summary, "minutes" to info.minutes, "count" to info.count, "v" to 1)))
    }

    @Test fun `faith and family circles take sermons, work and study circles do not`() {
        assertTrue(ShareKind.allowedIn(ShareKind.Sermon, "faith"))
        assertTrue(ShareKind.allowedIn(ShareKind.Sermon, "general"))
        assertFalse(ShareKind.allowedIn(ShareKind.Sermon, "work"))
        assertFalse(ShareKind.allowedIn(ShareKind.Sermon, "learning"))
    }

    @Test fun `a sermon note shares its sections and never the private ones`() = runBlocking {
        val note = notes.createNote(
            workflow = RecordingType.SERMON, title = "Whose house you are in", useTemplate = false,
            initialBlocks = listOf(
                block("main_scripture", "Scripture", NoteBlockType.HEADING_2),
                block("main_scripture", "Psalm 27:4", NoteBlockType.SCRIPTURE),
                block("key_message", "Dwelling comes before doing.", NoteBlockType.CALLOUT),
                block("key_points", "Ask for one thing.", NoteBlockType.NUMBERED),
                block("my_notes", "This was for me."),
                block("my_response", "Call my brother", NoteBlockType.CHECKLIST),
                block("my_prayer", "Help me forgive him"),
                block(null, "A loose thought")
            )
        )
        assertEquals(ShareKind.Sermon, shareKindOf(note))
        val plain = bridge.fromNote(note.id) as SharedThing.Sermon
        assertEquals(listOf("Psalm 27:4"), plain.scripture)
        assertEquals("Dwelling comes before doing.", plain.mainMessage)
        assertEquals(listOf("Ask for one thing."), plain.keyPoints)
        assertTrue(plain.notes.isEmpty())
        val withMine = bridge.fromNote(note.id, sermon = SermonParts(myNotes = true)) as SharedThing.Sermon
        assertEquals(listOf("This was for me.", "A loose thought"), withMine.notes)
        listOf(plain, withMine).forEach {
            val words = String(SharePayload.encode(it))
            assertFalse(words.contains("Call my brother"))
            assertFalse(words.contains("forgive"))
        }
    }

    @Test fun `keeping a shared sermon makes it one of my sermons, and it can be shared on again`() = runBlocking {
        val id = bridge.keep(sermon, "Grace · Cell group")
        assertNotNull(id)
        val doc = notes.getDocument(id!!)!!
        assertEquals(RecordingType.SERMON, doc.note.workflow)
        assertEquals("Grace · Cell group", doc.note.metadata["sharedFrom"])
        val again = bridge.fromNote(id) as SharedThing.Sermon
        assertEquals(sermon.scripture, again.scripture)
        assertEquals(sermon.mainMessage, again.mainMessage)
        assertEquals(sermon.keyPoints, again.keyPoints)
        assertEquals(sermon.quotes, again.quotes)
        assertEquals(sermon.application, again.application)
        assertEquals(sermon.prayerPoints, again.prayerPoints)
        assertEquals(sermon.questions, again.questions)
        // Room for the keeper's own response, empty.
        assertTrue(doc.blocks.any { it.sectionKey == "my_response" && it.content.text.isEmpty() })
    }

    @Test fun `a devotional from the notes list goes as a devotional and is kept in the devotionals`() = runBlocking {
        val shared = SharedThing.Devotional(
            title = "Peace that guards", day = "2026-12-09", scripture = listOf("Philippians 4:6-7"),
            reflection = listOf("First paragraph."), prayer = "Lord, guard my heart.", label = "Written with AI", origin = DevotionalOrigin.CLOUD_AI.name
        )
        val id = bridge.keep(shared, "Ruth · Tuesday group")!!
        assertEquals(ShareKind.Devotional, shareKindOf(notes.getNote(id)!!))
        val again = bridge.fromNote(id) as SharedThing.Devotional
        assertEquals(shared.reflection, again.reflection)
        assertEquals(shared.prayer, again.prayer)
        val listed = DevotionalRepository(context).archive().first { it.noteId == id }
        assertEquals("Ruth · Tuesday group", listed.sharedFrom)
    }

    @Test fun `a sermon is read aloud with the passage, what was preached and nothing when empty`() {
        val script = sermonScript(sermon, "Grace", emptyList(), emptyMap(), name = "Sam", hour = 9)
        val words = script.joinToString(" ") { it.text }
        assertTrue(words.startsWith("Good morning, Sam. This is a sermon Grace shared: Whose house you are in."))
        assertTrue(words.contains("Dwelling comes before doing."))
        assertTrue(words.contains("Stay when it is quiet."))
        assertTrue(script.any { it.kind == SpeechSegment.Kind.PRAYER })
        assertTrue(sermonScript(SharedThing.Sermon("Empty"), "Grace", emptyList(), emptyMap()).isEmpty())
    }
}
