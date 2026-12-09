package com.craftflowtechnologies.meetingmind.core.notes

import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasteNotesTest {

    private val chatGptAnswer = """
        ## Atlas API migration plan

        Here's a plan in three phases:

        - Freeze v1 schema
        - Dual-write for two weeks
          - Compare reads nightly
        - Cut over in the Sunday window

        | Phase | Owner | When |
        |---|---|---|
        | Freeze | Sam | Mon |
        | Cut over | Priya | Sun |

        ```kotlin
        fun rollback() = restore(snapshot)
        ```
    """.trimIndent()

    // --- titles

    @Test fun `the title is the first heading`() {
        assertEquals("Atlas API migration plan", PasteNotes.title(chatGptAnswer))
    }

    @Test fun `a heading further down beats a plain first line`() {
        assertEquals("Phases", PasteNotes.title("Here is the answer.\n\n## Phases\n\n1. Freeze"))
    }

    @Test fun `without a heading the first line is the title, without list or quote marks`() {
        assertEquals("Call Sam about the rollout", PasteNotes.title("- Call Sam about the rollout\n- Book Friday"))
        assertEquals("A quote worth keeping", PasteNotes.title("> A quote worth keeping\n> and more"))
    }

    @Test fun `formatting is taken out of the title`() {
        assertEquals("Bold plan for Atlas", PasteNotes.title("# **Bold** plan for *Atlas*"))
    }

    @Test fun `a code fence is never the title`() {
        assertEquals("Notes on the fix", PasteNotes.title("```kotlin\nfun main() {}\n```\nNotes on the fix"))
        assertEquals("Heading after code", PasteNotes.title("```\n# not a heading\n```\n## Heading after code"))
    }

    @Test fun `a long first line is trimmed to 80 characters at a word`() {
        val long = "word ".repeat(40).trim()
        val title = PasteNotes.title(long)
        assertTrue("was ${title.length}", title.length <= PasteNotes.MAX_TITLE)
        assertTrue(title.endsWith("…"))
        assertTrue(title.startsWith("word word"))
    }

    @Test fun `blank text gets the fallback title`() {
        assertEquals(PasteNotes.FALLBACK_TITLE, PasteNotes.title("   \n\n  "))
    }

    // --- blocks

    @Test fun `blank text makes no blocks`() {
        assertTrue(PasteNotes.blocks("", "  \n ").isEmpty())
    }

    @Test fun `a paste is one Markdown block, and opens into headings, lists, a table and code`() {
        val blocks = PasteNotes.blocks("", chatGptAnswer)
        assertEquals(listOf(NoteBlockType.MARKDOWN), blocks.map { it.type })
        assertTrue(blocks.single().content.text.startsWith("## Atlas API migration plan"))

        val opened = com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport.expand(blocks).map { it.type }
        assertTrue("headings: $opened", NoteBlockType.HEADING_2 in opened)
        assertTrue("bullets: $opened", NoteBlockType.BULLET in opened)
        assertTrue("table: $opened", NoteBlockType.TABLE in opened)
        assertTrue("code: $opened", NoteBlockType.CODE in opened)
    }

    @Test fun `the title and the blocks come from the same paste`() {
        val blocks = PasteNotes.blocks("", chatGptAnswer)
        assertEquals("Atlas API migration plan", PasteNotes.title(blocks.single().content.text))
    }

    @Test fun `chat buttons and status lines are tidied out and the paste as it arrived is kept`() {
        val pasted = "## Plan\n\nCopy code\n\n- Ship it\n\nRegenerate"
        val block = PasteNotes.blocks("", pasted).single()
        assertTrue(!block.content.text.contains("Regenerate"))
        assertNotNull(block.payload[com.craftflowtechnologies.meetingmind.core.model.NoteBlock.PAYLOAD_RAW])
    }

    @Test fun `plain lines keep their line breaks as separate paragraphs`() {
        val opened = com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport.expand(
            PasteNotes.blocks("", "Call Sam about the rollout\nSend the deck\nBook Friday room")
        )
        assertEquals(listOf(NoteBlockType.PARAGRAPH, NoteBlockType.PARAGRAPH, NoteBlockType.PARAGRAPH), opened.map { it.type })
    }

    @Test fun `a Markdown answer with no headings still opens as formatted blocks`() {
        val opened = com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport.expand(
            PasteNotes.blocks("", "1. Freeze the schema\n2. Dual-write\n3. Cut over")
        ).map { it.type }
        assertEquals(3, opened.count { it == NoteBlockType.NUMBERED })
    }
}
