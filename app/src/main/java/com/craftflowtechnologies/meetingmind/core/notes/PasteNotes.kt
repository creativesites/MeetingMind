package com.craftflowtechnologies.meetingmind.core.notes

import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository

/**
 * The pure parts of "Paste notes": the title a pasted text gets, and the blocks it becomes.
 *
 * A paste becomes one Markdown block, the same as a paste into an open note (`BlockEditing.pasteMarkdown`);
 * [MarkdownImport.expand] opens it into headings, lists, tables and code when the note is shown.
 */
object PasteNotes {

    /** The longest title a pasted note gets. */
    const val MAX_TITLE = 80

    /** The title when the paste has no words to take one from. */
    const val FALLBACK_TITLE = "Pasted note"

    private val HEADING = Regex("""^\s{0,3}#{1,6}\s+(.+?)\s*#*\s*$""")
    private val FENCE = Regex("""^\s*(```|~~~)""")
    private val LEAD = Regex("""^\s*(>\s*|[-*+]\s+(\[[ xX]\]\s+)?|\d+[.)]\s+)""")

    /**
     * The first Markdown heading's words, else the first line's, with the formatting taken out and
     * trimmed to [MAX_TITLE] characters. Code fences are never the title.
     */
    fun title(markdown: String): String {
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').lines()
        var fenced = false
        var firstLine: String? = null
        for (line in lines) {
            if (FENCE.containsMatchIn(line)) { fenced = !fenced; continue }
            if (fenced || line.isBlank()) continue
            HEADING.matchEntire(line)?.let { m ->
                val heading = clean(m.groupValues[1])
                if (heading.isNotEmpty()) return clip(heading)
            }
            if (firstLine == null) firstLine = clean(line.replace(LEAD, ""))
        }
        return firstLine?.takeIf { it.isNotEmpty() }?.let { clip(it) } ?: FALLBACK_TITLE
    }

    /** The Markdown a paste is kept as: the clipboard's formatted version when there is one, and otherwise the text, tidied. */
    fun markdownSource(pasted: String, clipboardMarkdown: String?): String {
        val text = pasted.trim('\n', ' ')
        clipboardMarkdown?.trim()?.takeIf { it.isNotEmpty() }?.let { return AiPasteCleanup.clean(it).markdown }
        val tidied = AiPasteCleanup.clean(text).markdown
        if (MarkdownImport.looksLikeMarkdown(text) && !AiPasteCleanup.looksLikeAiAnswer(text)) return tidied
        return keepLines(tidied)
    }

    /**
     * Text copied from a rendered page has one line per paragraph or item; Markdown would run
     * those together. A blank line goes between plain lines, never inside code, tables, lists or quotes.
     */
    fun keepLines(markdown: String): String {
        val out = StringBuilder()
        var fenced = false
        var previousPlain = false
        for (line in markdown.lines()) {
            val t = line.trim()
            if (t.startsWith("```")) fenced = !fenced
            val plain = !fenced && t.isNotEmpty() && !t.startsWith("```") && !t.startsWith("|") && !t.startsWith(">") &&
                !t.startsWith("#") && !Regex("^([-*+]|\\d+[.)])\\s").containsMatchIn(t)
            if (plain && previousPlain) out.append('\n')
            out.append(line).append('\n')
            previousPlain = plain
        }
        return out.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /**
     * The blocks a pasted text becomes in a new note: one Markdown block holding the tidied Markdown,
     * with the paste as it arrived kept for "Show original". Empty for blank text. [noteId] may be
     * empty when the note is not created yet; the repository sets it.
     */
    fun blocks(noteId: String, pasted: String, clipboardMarkdown: String? = null): List<NoteBlock> {
        if (pasted.isBlank()) return emptyList()
        val markdown = markdownSource(pasted, clipboardMarkdown)
        val tidy = AiPasteCleanup.clean(pasted)
        val payload = buildMap {
            if (markdown.trim() != pasted.trim()) put(NoteBlock.PAYLOAD_RAW, pasted.trim())
            tidy.source?.let { put(NoteBlock.PAYLOAD_PASTE_SOURCE, it) }
        }
        return listOf(
            NoteBlock(
                id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = NoteBlockType.MARKDOWN,
                content = com.craftflowtechnologies.meetingmind.core.notes.RichText.plain(markdown), payload = payload,
                source = BlockSource.USER
            )
        )
    }

    /** The words with the Markdown around them taken out, on one line. */
    private fun clean(s: String): String =
        MarkdownImport.stripInline(s).replace(Regex("\\s+"), " ").trim()

    /** At most [MAX_TITLE] characters, cut at a word where there is one. */
    private fun clip(s: String): String {
        if (s.length <= MAX_TITLE) return s
        val cut = s.take(MAX_TITLE - 1)
        val word = cut.substringBeforeLast(' ', cut).trimEnd()
        return word + "…"
    }
}
