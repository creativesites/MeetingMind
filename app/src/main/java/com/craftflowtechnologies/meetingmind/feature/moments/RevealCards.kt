package com.craftflowtechnologies.meetingmind.feature.moments

import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.notes.NoteCitations

/** One key point of the opening reveal: a label for its slot ("The gist") and the note's own words. */
data class RevealCard(val label: String, val text: String, val meta: String? = null)

/**
 * The opening reveal's three cards, drawn from the note's blocks. Pure: the caller decides whether the note is
 * eligible (sensitive Faith notes included) and passes its blocks in any order.
 *
 * Slot 1 is the note's summary (the first callout or paragraph with real text). Slot 2 is a decision (Work), the
 * scripture (Faith), an exam callout (Learning), or else the next bullet. Slot 3 is the first unchecked
 * checklist item (Work, Personal, Faith), a question (Learning), or else the next bullet. A slot with nothing that
 * fits is skipped; the labels stay with their slots. Transcript, recording, heading and empty blocks are never used.
 */
object RevealCards {

    private const val MAX_CHARS = 140

    private val LABELS: Map<NotebookSpace, List<String>> = mapOf(
        NotebookSpace.WORK to listOf("The gist", "Decided", "Next for you"),
        NotebookSpace.FAITH to listOf("The message", "The passage", "This week"),
        NotebookSpace.LEARNING to listOf("The big idea", "On the exam", "Try it now"),
        NotebookSpace.PERSONAL to listOf("In your words", "You noticed", "Come back to")
    )

    private val SUMMARY_TYPES = setOf(NoteBlockType.CALLOUT, NoteBlockType.PARAGRAPH, NoteBlockType.MARKDOWN)
    private val BULLET_TYPES = setOf(NoteBlockType.BULLET, NoteBlockType.NUMBERED, NoteBlockType.CHECKLIST)
    private val TEXT_TYPES = SUMMARY_TYPES + BULLET_TYPES + NoteBlockType.SCRIPTURE

    private val LIST_PREFIX = Regex("""^(?:[-*•]\s+(?:\[[ xX]?]\s+)?|\d{1,3}[.)]\s+|\[[ xX]?]\s+)""")
    private val SPACES = Regex("""\s+""")
    private val HEADING_PREFIX = Regex("""^#{1,6}\s*""")

    fun from(blocks: List<NoteBlock>, workflow: RecordingType, title: String): List<RevealCard> {
        val space = Workflows.space(workflow)
        val labels = LABELS[space] ?: LABELS.getValue(NotebookSpace.PERSONAL)
        val ordered = blocks.sortedBy { it.position }
        val decisionIds = decisionBlockIds(ordered)
        val used = mutableSetOf(key(title))
        fun usable(block: NoteBlock, types: Set<NoteBlockType> = TEXT_TYPES): Boolean =
            block.type in types && block.source != BlockSource.TRANSCRIPT && !isTranscriptSection(block) &&
                textOf(block) != null && key(textOf(block)!!) !in used
        fun take(block: NoteBlock?): String? {
            val text = block?.let { textOf(it) } ?: return null
            used += key(text)
            return clip(text)
        }
        fun firstBullet(): NoteBlock? = ordered.firstOrNull { usable(it, BULLET_TYPES) }

        val gist = take(ordered.firstOrNull { usable(it, SUMMARY_TYPES) })

        val second = when (space) {
            NotebookSpace.WORK -> ordered.firstOrNull { it.id in decisionIds && usable(it) }
            NotebookSpace.FAITH -> ordered.firstOrNull { it.type == NoteBlockType.SCRIPTURE && usable(it) }
            NotebookSpace.LEARNING -> ordered.firstOrNull { it.type == NoteBlockType.CALLOUT && examCallout(it) && usable(it) }
            else -> null
        } ?: firstBullet()
        val decided = take(second)

        val third = when (space) {
            NotebookSpace.LEARNING -> ordered.firstOrNull {
                it.type in setOf(NoteBlockType.NUMBERED, NoteBlockType.BULLET) && usable(it) &&
                    textOf(it)!!.endsWith("?")
            }
            else -> ordered.firstOrNull { it.type == NoteBlockType.CHECKLIST && !it.checked && usable(it) }
        } ?: firstBullet()
        val next = take(third)

        return listOfNotNull(
            gist?.let { RevealCard(labels[0], it) },
            decided?.let { RevealCard(labels[1], it) },
            next?.let { RevealCard(labels[2], it) }
        )
    }

    /** Blocks under a heading that mentions a decision, or tagged with a decisions section. */
    private fun decisionBlockIds(ordered: List<NoteBlock>): Set<String> {
        val ids = mutableSetOf<String>()
        var inDecisions = false
        for (block in ordered) {
            if (block.type in HEADINGS) {
                inDecisions = block.content.text.contains("decid", ignoreCase = true)
                continue
            }
            if (inDecisions || block.sectionKey?.contains("decision", ignoreCase = true) == true) ids += block.id
        }
        return ids
    }

    private fun examCallout(block: NoteBlock): Boolean =
        listOf(NoteBlock.PAYLOAD_CALLOUT_TITLE, NoteBlock.PAYLOAD_CALLOUT_KIND).any {
            block.payload[it]?.contains("exam", ignoreCase = true) == true
        }

    private fun isTranscriptSection(block: NoteBlock): Boolean =
        block.sectionKey?.endsWith("transcript", ignoreCase = true) == true

    /** The block's words without citation markers, list prefixes or spacing noise; null when nothing is left. */
    private fun textOf(block: NoteBlock): String? {
        val raw = if (block.type == NoteBlockType.MARKDOWN) firstParagraph(block.content.text) else block.content.text
        val cut = NoteCitations.hidden(raw).asReversed().fold(raw) { acc, range -> acc.removeRange(range) }
        val text = SPACES.replace(LIST_PREFIX.replace(cut.trim(), ""), " ").trim()
        return text.takeIf { it.isNotEmpty() }
    }

    /** The first paragraph of a Markdown document that is not a heading. */
    private fun firstParagraph(markdown: String): String =
        markdown.split(Regex("""\n\s*\n""")).asSequence()
            .map { paragraph -> paragraph.lines().filterNot { it.trimStart().startsWith("#") || it.trimStart().startsWith("```") }.joinToString(" ") }
            .map { it.trim().replace(HEADING_PREFIX, "") }
            .firstOrNull { it.isNotBlank() } ?: ""

    private fun clip(text: String): String {
        if (text.length <= MAX_CHARS) return text
        val cut = text.substring(0, MAX_CHARS)
        val space = cut.lastIndexOf(' ')
        val head = if (space >= MAX_CHARS / 2) cut.substring(0, space) else cut
        return head.trimEnd(' ', ',', ';', ':', '-', '—') + "…"
    }

    private fun key(text: String): String = SPACES.replace(text.trim(), " ").lowercase()

    private val HEADINGS = setOf(NoteBlockType.HEADING_1, NoteBlockType.HEADING_2, NoteBlockType.HEADING_3)
}
