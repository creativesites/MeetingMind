package com.craftflowtechnologies.meetingmind.core.personal

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.NoteLinkKind
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the Personal engine:
 * - Day-Page Journal Stitching (morning intention + an evening reflection in one daily document)
 * - Idea collisions, life chapters, people, replies to past memories, Obsidian and Day One
 * - Private "Reflect in Personal Journal" bi-directional bridge from a Work note
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PersonalRepositoryTest {
    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private lateinit var noteRepo: NoteRepository
    private lateinit var repo: PersonalRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        noteRepo = NoteRepository(context, db)
        repo = PersonalRepository(context, db, noteRepo) { 1_763_720_000_000L }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun dayPageStitchingCombinesMorningIntentionAndEveningReflectionIntoOneNote() = runBlocking {
        val day = 20410L
        val plan = repo.setTodayIntention("Stay unhurried and finish the design", epochDay = day)
        assertNotNull(plan.dayPageNoteId)

        val (eveningNoteId, _) = repo.stitchEntryIntoDayPage(
            epochDay = day,
            sectionHeading = "Evening Wind-Down",
            bodyText = "Finished the spec and went for a sunset walk."
        )
        assertEquals(plan.dayPageNoteId, eveningNoteId)

        val doc = noteRepo.getDocument(eveningNoteId)!!
        assertTrue(doc.note.isPrivate)
        assertTrue(doc.note.plainText.contains("Stay unhurried and finish the design"))
        assertTrue(doc.note.plainText.contains("sunset walk"))
    }

    @Test
    fun privateReflectionBridgeLinksBackToWorkNoteAndStaysPrivate() = runBlocking {
        val workNote = noteRepo.createNote(
            workflow = RecordingType.MEETING,
            title = "Q4 Roadmap Review",
            isPrivate = false
        )
        val reflection = repo.createPrivateReflectionForNote(workNote.id)
        assertNotNull(reflection)
        assertTrue(reflection!!.isPrivate)
        assertEquals(RecordingType.JOURNAL, reflection.workflow)

        val links = noteRepo.getLinks(reflection.id)
        assertTrue(links.any { it.toNoteId == workNote.id && it.kind == NoteLinkKind.PERSONAL_REFLECTION })
    }

    @Test
    fun ideaCollisionsAndLifeChaptersWorkOffline() = runBlocking {
        // 1. Idea Collision Engine
        val ideaA = repo.captureQuickSpark("Builder Dinner Series", "Host monthly dinner conversations with founders and designers")
        val ideaB = repo.captureQuickSpark("Monthly Founders Salon", "Small dinner table for founders to share creative prototypes")
        val collision = PersonalGrowthIntelligence.findBestIdeaCollision(listOf(ideaA, ideaB))
        assertNotNull(collision)
        assertTrue(collision!!.sharedThemes.any { it.equals("Dinner", ignoreCase = true) || it.equals("Founders", ignoreCase = true) })

        // 2. Graduate Idea -> Life Chapter
        val chapter = repo.graduateIdeaToLifeChapter(ideaA.id)
        assertNotNull(chapter)
        assertEquals("Builder Dinner Series", chapter!!.title)
        assertEquals(1, repo.observeLifeChapters().first().size)
    }

    @Test
    fun lifeChaptersHoldNotesAndCanBeArchived() = runBlocking {
        val chapter = repo.createLifeChapter("Moving to Lisbon", "A fresh season")
        val spark = repo.captureQuickSpark("Neighborhood cafes", "List of quiet morning cafes")
        repo.assignNoteToChapter(spark.id, chapter.id)
        assertEquals(1, repo.observeNotesInChapter(chapter.id).first().size)

        repo.archiveLifeChapter(chapter.id)
        assertTrue(repo.observeLifeChapters().first().none { it.id == chapter.id })
    }

    @Test
    fun linkedStoryThreadsAreExcludedFromFutureIdeaCollisions() = runBlocking {
        val a = repo.captureQuickSpark("Builder Dinner Series", "Host monthly dinner conversations with founders and designers")
        val b = repo.captureQuickSpark("Monthly Founders Salon", "Small dinner table for founders to share creative prototypes")
        assertNotNull(PersonalGrowthIntelligence.findBestIdeaCollision(listOf(a, b)))

        repo.connectIdeasIntoThread(a.id, b.id)
        val linked = repo.getStoryThreadLinkedPairs()
        assertTrue(PersonalGrowthIntelligence.canonicalPair(a.id, b.id) in linked)
        assertEquals(null, PersonalGrowthIntelligence.findBestIdeaCollision(listOf(a, b), excludedPairs = linked))
    }

    @Test
    fun replyToPastMemoryCreatesPrivateStoryThreadNote() = runBlocking {
        val past = noteRepo.createNote(
            workflow = RecordingType.JOURNAL,
            title = "Letter from 2025",
            isPrivate = true,
            useTemplate = false
        )
        val reply = repo.replyToPastMemory(past.id, "Reading this a year later makes me so grateful we kept going.")
        assertNotNull(reply)
        assertTrue(reply!!.isPrivate)
        assertEquals(RecordingType.JOURNAL, reply.workflow)
        assertTrue(reply.plainText.contains("grateful we kept going"))

        val links = noteRepo.getLinks(reply.id)
        assertTrue(links.any { it.toNoteId == past.id && it.kind == NoteLinkKind.STORY_THREAD })
    }

    @Test
    fun innerCirclePeopleAndGiftMentionRadarSurfaceJournalLines() = runBlocking {
        val person = repo.addInnerCirclePerson("Sarah", "Sister", "Loves ceramics and oat lattes")
        assertEquals("PERSONAL", person.space)
        val people = repo.observeInnerCirclePeople().first()
        assertEquals(1, people.size)

        val (_, _) = repo.stitchEntryIntoDayPage(
            epochDay = 20410L,
            sectionHeading = "Afternoon Walk",
            bodyText = "Coffee with Sarah today — she mentioned wanting a handmade ceramic pour-over dripper."
        )
        val journals = repo.observeJournalNotes().first()
        val mentions = repo.findMentionsForPerson("Sarah", journals)
        assertEquals(1, mentions.size)
        assertTrue(mentions.first().second.contains("ceramic pour-over"))
    }

    @Test
    fun obsidianMarkdownRendererAndDayOneJsonImporterWorkOffline() = runBlocking {
        val sample = noteRepo.createNote(
            workflow = RecordingType.JOURNAL,
            title = "Quiet Sunday Walk",
            isPrivate = true,
            metadata = mapOf(PersonalNoteMeta.MOOD_VIBE to JournalMoodVibe.GRATEFUL.name),
            initialBlocks = listOf(
                com.craftflowtechnologies.meetingmind.core.model.NoteBlock(
                    id = NoteRepository.newId("b"),
                    noteId = "",
                    position = 0,
                    type = com.craftflowtechnologies.meetingmind.core.model.NoteBlockType.PARAGRAPH,
                    content = com.craftflowtechnologies.meetingmind.core.notes.RichText.plain("Felt calm walking by the sea.")
                )
            ),
            useTemplate = false
        )
        val doc = noteRepo.getDocument(sample.id)!!
        val md = PersonalVaultIntegrations.renderObsidianMarkdown(
            note = doc.note,
            blocks = doc.blocks,
            linkedTitles = listOf("Coastal Mornings"),
            chapterTitle = "Cape Town Season"
        )
        assertTrue(md.contains("space: personal"))
        assertTrue(md.contains("mood: grateful"))
        assertTrue(md.contains("chapter: \"Cape Town Season\""))
        assertTrue(md.contains("[[Coastal Mornings]]"))
        assertTrue(PersonalVaultIntegrations.obsidianFileName(doc.note).endsWith(".md"))

        val dayOneJson = """
            {
              "entries": [
                {
                  "text": "# Rainy Morning in Kyoto\nWalked through the cedar path before sunrise.",
                  "creationDate": "2024-05-10T06:30:00Z",
                  "tags": ["travel", "gratitude"],
                  "location": { "placeName": "Philosopher's Path", "localityName": "Kyoto" }
                }
              ]
            }
        """.trimIndent()
        val parsed = PersonalVaultIntegrations.parseDayOneJson(dayOneJson)
        assertEquals(1, parsed.size)
        assertEquals("Rainy Morning in Kyoto", parsed.first().title)
        assertEquals("Philosopher's Path, Kyoto", parsed.first().locationLabel)

        val importedCount = PersonalVaultIntegrations.importDayOneEntries(noteRepo, dayOneJson)
        assertEquals(1, importedCount)
        val allJournals = repo.observeJournalNotes().first()
        assertTrue(allJournals.any { it.title == "Rainy Morning in Kyoto" && it.isPrivate })
    }
}
