package com.craftflowtechnologies.meetingmind.core.companion.play

import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Test-only sample notes: they never reach the app.
class CompanionPlayTest {
    private val day = PlayNotes.DAY
    private val now = 1_800_000_000_000L
    private val who = PlayWho("Zuri", "Thandi", "Wednesday 9 December")
    private val whenLabel: (Long) -> String = { PlayWhen.label(it, now, ZoneId.of("UTC")) }

    private val pricingText = "We agreed the pricing page should lead with the yearly plan. Mwila will rewrite the comparison table before Friday. " +
        "Nobody wants a third tier until the second one sells."
    private val sermonText = "The speaker said patience is not waiting, it is how you behave while you wait. " +
        "He returned to the pricing of discipleship more than once during the evening."
    private val lectureText = "Compound interest rewards the patient investor far more than the clever one. The lecturer drew the curve twice to make sure we saw it bend."

    private fun facts(id: String, title: String, text: String, workflow: String = "MEETING", private: Boolean = false, daysAgo: Int = 1) =
        PlayNoteFacts(id, title, text, workflow, workflow.lowercase().replaceFirstChar { it.uppercase() }, private, now - daysAgo * day)

    private val notes = PlayNotes.eligible(
        listOf(
            facts("a", "Pricing review", pricingText, daysAgo = 1),
            facts("b", "On patience", sermonText, workflow = "SERMON", daysAgo = 9),
            facts("c", "Economics 101", lectureText, workflow = "LECTURE", daysAgo = 30)
        )
    )

    @Test
    fun privateAndIntimateNotesAreNeverRead() {
        val read = PlayNotes.eligible(
            listOf(
                facts("a", "Pricing review", pricingText),
                facts("p", "Private thing", pricingText, private = true),
                facts("j", "Journal", pricingText, workflow = "JOURNAL"),
                facts("r", "Prayer", pricingText, workflow = "PRAYER"),
                facts("q", "Request", pricingText, workflow = "PRAYER_REQUEST"),
                facts("d", "Devotional", pricingText, workflow = "DEVOTIONAL"),
                facts("s", "Stub", "Too short to say anything.")
            )
        )
        assertEquals(listOf("a"), read.map { it.id })
    }

    @Test
    fun eligibleNotesAreNewestFirstAndFaithNotesAreMarked() {
        assertEquals(listOf("a", "b", "c"), notes.map { it.id })
        assertEquals(listOf(false, true, false), notes.map { it.faith })
    }

    @Test
    fun aSurprisePrefersWhatIsHalfForgotten() {
        val chosen = PlayNotes.choose(PlayKind.SURPRISE, notes, Random(1), now)
        assertTrue(chosen.isNotEmpty() && chosen.none { it.id == "a" })
    }

    @Test
    fun whatYouMissedIsOnlyWhatIsNewSinceLastTime() {
        assertEquals(listOf("a"), PlayNotes.choose(PlayKind.MISSED, notes, Random(1), now, since = now - 3 * day).map { it.id })
        assertTrue(PlayNotes.choose(PlayKind.MISSED, notes, Random(1), now, since = now).isEmpty())
    }

    @Test
    fun connectingPicksTwoNotesThatReallyShareAWord() {
        val pair = PlayNotes.choose(PlayKind.CONNECT, notes, Random(1), now)
        assertEquals(2, pair.size)
        assertNotNull(PlayNotes.sharedWord(pair[0], pair[1]))
    }

    @Test
    fun aQuestionFindsTheNotesThatMentionIt() {
        assertEquals("c", PlayNotes.choose(PlayKind.ASK, notes, Random(1), now, question = "what about compound interest?").first().id)
        assertTrue(PlayNotes.choose(PlayKind.ASK, notes, Random(1), now, question = "giraffes").isEmpty())
    }

    @Test
    fun sentencesAreWholeAndQuotable() {
        val s = PlayNotes.sentences("Agenda\n- Short one.\nWe agreed the pricing page should lead with the yearly plan. And then a fragment without an end")
        assertEquals(listOf("We agreed the pricing page should lead with the yearly plan."), s)
    }

    @Test
    fun parsesAJsonReplyAndKeepsOnlyTheCitedSources() {
        val r = PlayParser.parse("""Here you go: {"say":"You **agreed** on the yearly plan. Still sure?","sources":[1,7]}""", PlayKind.CHALLENGE, notes, PlayOrigin.CLOUD)!!
        assertEquals("You agreed on the yearly plan. Still sure?", r.text)
        assertEquals(listOf("a"), r.sources.map { it.noteId })
        assertEquals(PlayOrigin.CLOUD, r.origin)
        assertNull(r.quiz)
    }

    @Test
    fun plainProseIsAcceptedAndAllShownNotesAreItsSource() {
        val r = PlayParser.parse("You keep coming back to patience. [laughs] Odd, that.", PlayKind.LATELY, notes, PlayOrigin.PHONE_MODEL)!!
        assertEquals("You keep coming back to patience. Odd, that.", r.text)
        assertEquals(3, r.sources.size)
    }

    @Test
    fun aQuizWithoutARealQuestionIsRejected() {
        assertNull(PlayParser.parse("""{"say":"Ready?"}""", PlayKind.QUIZ, notes, PlayOrigin.CLOUD))
        assertNull(PlayParser.parse("""{"say":"Ready?","quiz":{"options":["Yes","Yes"],"answer":0,"why":""}}""", PlayKind.QUIZ, notes, PlayOrigin.CLOUD))
        assertNull(PlayParser.parse("""{"say":"Ready?","quiz":{"options":["A","B","C"],"answer":3,"why":""}}""", PlayKind.QUIZ, notes, PlayOrigin.CLOUD))
        val ok = PlayParser.parse("""{"say":"Who rewrites the table?","sources":[1],"quiz":{"options":["Mwila","Thandi","Nobody"],"answer":0,"why":"Mwila, before Friday."}}""", PlayKind.QUIZ, notes, PlayOrigin.CLOUD)!!
        assertEquals(0, ok.quiz!!.answer)
        assertNull(PlayParser.parse("   ", PlayKind.SURPRISE, notes, PlayOrigin.CLOUD))
    }

    @Test
    fun aMadeUpQuotationIsCaughtAndARealOneIsNot() {
        assertTrue(PlayGuard.grounded("You wrote “nobody wants a third tier until the second one sells”. Bold.", notes))
        assertTrue(PlayGuard.grounded("In “Pricing review” you sounded sure.", notes))
        assertFalse(PlayGuard.grounded("You wrote “we will double the price by next spring”. Bold.", notes))
        assertTrue(PlayGuard.grounded("No quotations here at all.", notes))
    }

    @Test
    fun everyPlayAnswersWithoutAModelAndOnlyFromTheNotes() {
        for (kind in PlayKind.entries) {
            val chosen = PlayNotes.choose(kind, notes, Random(3), now, since = now - 3 * day, question = "pricing")
            val r = LocalPlay.reply(kind, chosen, notes, who, Random(3), whenLabel, "pricing")
            assertEquals(PlayOrigin.NOTES, r.origin)
            assertTrue("$kind said nothing", r.text.isNotBlank())
            assertTrue("$kind quoted something that is not in the notes: ${r.text}", PlayGuard.grounded(r.text, notes))
            assertTrue(r.sources.all { s -> notes.any { it.id == s.noteId } })
        }
    }

    @Test
    fun theLocalQuizAsksWhichNoteARealLineIsFrom() {
        val r = LocalPlay.reply(PlayKind.QUIZ, notes.take(1), notes, who, Random(5), whenLabel)
        val quiz = r.quiz!!
        assertEquals(3, quiz.options.size)
        val right = notes.first { it.title == quiz.options[quiz.answer] }
        val line = r.text.substringAfter("“").substringBeforeLast("”")
        assertTrue(line in right.text)
    }

    @Test
    fun withNothingToReadItSaysSoAndInventsNothing() {
        for (kind in PlayKind.entries) {
            val r = LocalPlay.reply(kind, emptyList(), emptyList(), who, Random(1), whenLabel)
            assertEquals(LocalPlay.nothingYet(who), r.text)
            assertTrue(r.sources.isEmpty())
            assertNull(r.quiz)
        }
        assertEquals(LocalPlay.nothingYet(who), LocalPlay.opening(who, 10, 0, Random(1)))
    }

    @Test
    fun theVerdictGivesTheRightAnswerWhenWrong() {
        val quiz = PlayQuiz(listOf("Mwila", "Thandi"), 0, "Mwila, before Friday.")
        assertTrue(LocalPlay.quizVerdict(false, quiz, Random(1)).contains("It was “Mwila”."))
        assertFalse(LocalPlay.quizVerdict(true, quiz, Random(1)).contains("It was"))
    }

    @Test
    fun todaysLineIsARealSentenceTheSameAllDay() {
        val spark = PlaySparks.pick(notes, 20_000)!!
        assertEquals(spark, PlaySparks.pick(notes, 20_000))
        assertTrue(spark.quote in notes.first { it.id == spark.source.noteId }.text)
        assertNull(PlaySparks.pick(emptyList(), 20_000))
    }

    @Test
    fun daysReadTheWayPeopleSayThem() {
        val utc = ZoneId.of("UTC")
        assertEquals("today", PlayWhen.label(now, now, utc))
        assertEquals("yesterday", PlayWhen.label(now - day, now, utc))
        assertTrue(PlayWhen.label(now - 3 * day, now, utc).startsWith("on "))
        assertEquals("Today", PlayWhen.chip(now, now, utc))
        assertEquals("Yesterday", PlayWhen.chip(now - day, now, utc))
    }

    @Test
    fun thePromptCarriesTheNotesAndTheRuleAgainstInventing() {
        val system = PlayPersona.system(who)
        assertTrue("Zuri" in system)
        val prompt = PlayPersona.prompt(PlayKind.CHALLENGE, notes.take(2), listOf(PlayLine(true, "Go on.")), "", whenLabel)
        assertTrue("Pricing review" in prompt && "On patience" in prompt)
        assertFalse("Economics 101" in prompt)
    }
}
