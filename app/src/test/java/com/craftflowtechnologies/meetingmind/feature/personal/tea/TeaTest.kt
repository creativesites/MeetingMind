package com.craftflowtechnologies.meetingmind.feature.personal.tea

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeaTest {
    private class Pantry(
        override var reads: TeaReads = TeaReads.JOURNAL,
        override var locked: Boolean = false,
        override var off: List<String> = emptyList(),
        val written: List<TeaItem> = emptyList(),
        val heavy: Boolean = false
    ) : TeaPantry {
        override val voice = TeaVoice.BESTIE
        private val told = mutableSetOf<String>()
        override fun pages() = listOf(TeaPage("Tue 3 Mar", "Walk", "Mum told me about the neighbour. Ten minutes outside changed the afternoon."))
        override fun garden() = listOf("Small practice: Evening stretch")
        override fun pack() = written
        override fun told(id: String) = id in told
        override fun tell(id: String) { told += id }
        override fun heavyLately() = heavy
    }

    private class Kettle(val reply: String, val problem: String? = null) : TeaKettle {
        val prompts = mutableListOf<String>()
        val pots = mutableListOf<String>()
        override suspend fun pour(system: String, prompt: String, teaId: String, onText: (String) -> Unit): String? {
            prompts += prompt
            pots += teaId
            if (problem == null) for (i in 1..reply.length step 7) onText(reply.take(i))
            if (problem == null) onText(reply)
            return problem
        }
    }

    private fun talk(pantry: Pantry, kettle: TeaKettle? = null) = TeaTalk(pantry, kettle, show = {}).also { it.open() }
    private fun TeaTalk.said() = view.lines.filterNot { it.mine }.map { it.text }

    @Test
    fun `a quote that is not in their words is never said`() {
        val corpus = Tea.corpus(listOf(TeaPage("d", "Walk", "I didn’t mind at all.")), emptyList(), emptyList())
        assertTrue(Tea.honest("You “didn't mind at all”.", corpus))
        assertFalse(Tea.honest("You “hated every minute”.", corpus))
        assertFalse(Tea.honest("You “didn’t mind", corpus))
        assertFalse("part of a word is not a quote", Tea.honest("“mind at al”", corpus))
    }

    @Test
    fun `a live reply is shown sentence by sentence with the made-up quote dropped`() = runBlocking {
        val kettle = Kettle("[side] Mm. You said “the neighbour” again. You said “I quit my job”. What did she do?\n>> Nothing | Loads")
        val talk = talk(Pantry(), kettle)
        talk.send("She was at it again today")
        assertTrue(talk.said().any { it.contains("“the neighbour”") })
        assertTrue(talk.said().none { it.contains("quit") })
        assertTrue(talk.said().contains("What did she do?"))
        assertEquals(listOf("Nothing", "Loads"), talk.view.choices.map { it.label })
    }

    @Test
    fun `nothing is read before a yes, and nothing but the chat while locked`() = runBlocking {
        val asked = Kettle("[wonder] Go on.")
        val first = talk(Pantry(reads = TeaReads.UNASKED), asked)
        assertTrue(first.view.choices.all { it is TeaChoice.Consent })
        first.pick(first.view.choices[1])
        first.send("It was a long day")
        assertFalse(asked.prompts.last().contains("neighbour"))

        val shut = Kettle("[wonder] Go on.")
        val locked = talk(Pantry(locked = true), shut)
        locked.send("It was a long day")
        assertFalse(shut.prompts.last().contains("neighbour"))
        assertFalse(shut.prompts.last().contains("Evening stretch"))
        assertTrue(shut.prompts.last().contains("locked"))
    }

    @Test
    fun `possible danger stops everything and points to real people, without the model`() = runBlocking {
        val kettle = Kettle("[giggle] Ha!")
        val talk = talk(Pantry(), kettle)
        talk.send("Some days I want to die")
        assertTrue(talk.view.care)
        assertTrue(talk.view.choices.isEmpty())
        assertTrue(talk.said().last().contains("emergency number"))
        assertTrue(kettle.prompts.isEmpty())
    }

    @Test
    fun `a heavy last page means no tea`() {
        val talk = talk(Pantry(written = listOf(TeaItem("a", "A", null, TeaFeel.GASP, listOf("Guess what."))), heavy = true))
        assertTrue(talk.said().first().startsWith("No tea today"))
    }

    @Test
    fun `off limits keeps a written line from being said`() {
        val item = TeaItem("mum", "The neighbour", "Mum", TeaFeel.SIDE, listOf("Okay, sit. “the neighbour”."))
        assertTrue(talk(Pantry(written = listOf(item))).said().contains(item.lines.first()))
        assertFalse(talk(Pantry(written = listOf(item), off = listOf("Mum"))).said().contains(item.lines.first()))
    }

    @Test
    fun `one pot holds twenty replies, then a fresh one is asked for`() = runBlocking {
        val kettle = Kettle("[wonder] Go on.")
        val talk = talk(Pantry(), kettle)
        repeat(Tea.REPLIES_PER_POT) { talk.send("And then another thing $it") }
        talk.send("One more thing though")
        assertEquals(Tea.REPLIES_PER_POT, kettle.prompts.size)
        assertEquals(1, kettle.pots.distinct().size)
        talk.pick(talk.view.choices.first { it is TeaChoice.Pour })
        talk.send("One more thing though")
        assertEquals(2, kettle.pots.distinct().size)
    }

    @Test
    fun `without the cloud their own words come back, and it says why`() = runBlocking {
        val talk = talk(Pantry(), Kettle("", problem = "You’re offline."))
        talk.send("I finally called the garage about the car")
        assertEquals("You’re offline.", talk.view.note)
        assertTrue(talk.said().last().contains("“called the garage about the car”"))
    }

    @Test
    fun `keeping takes only their words`() = runBlocking {
        val talk = talk(Pantry(), Kettle("[wonder] Tell me everything about it."))
        talk.send("I walked to the river after work today")
        assertEquals("I walked to the river after work today", talk.mine())
    }

    @Test
    fun `the paper prints only what is on the pages, and a heavy week gets no paper`() {
        val week = listOf(TeaPage("a", "Walk", "Ten minutes outside changed the afternoon.", "light"), TeaPage("b", "Bake", "She chose cinnamon. Saturday works.", "okay"))
        val reply = """{"stories":[{"headline":"Walk declared a success","quote":"changed the afternoon"},{"headline":"Resigns at dawn","quote":"I quit my job"}]}"""
        val paper = TeaPapers.parse(reply, PaperKind.PAPER, week, emptyList())!!
        assertEquals(listOf("Walk declared a success"), paper.stories.map { it.headline })
        assertTrue(TeaPapers.parse(reply, PaperKind.PAPER, week, listOf("walk")) == null)
        assertFalse(TeaPapers.heavyWeek(week))
        assertTrue(TeaPapers.heavyWeek(week.map { it.copy(mood = "heavy") }))
        assertTrue(TeaPapers.heavyWeek(week + TeaPage("c", "Night", "I want to die.")))
    }
}
