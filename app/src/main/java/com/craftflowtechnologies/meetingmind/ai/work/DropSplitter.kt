package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetJson
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import com.craftflowtechnologies.meetingmind.core.agent.DroppedChange
import com.craftflowtechnologies.meetingmind.core.agent.ValidatedChangeSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** A project the model may file a piece into: its id and the name the person knows it by. */
data class DropProject(val id: String, val name: String)

/**
 * What a drop produced. [set] holds only pieces the person may see; [dropped] says why each other
 * piece was removed. [usedModel] is false for the deterministic split. [notice] is a plain line for
 * the screen when something fell back (no model, a bad reply, the allowance used up).
 */
data class DropResult(
    val set: ChangeSet,
    val dropped: List<DroppedChange>,
    val usedModel: Boolean,
    val notice: String? = null
)

/**
 * "Drop it in": splits a messy pile of pasted text into pieces (notes, tasks, decisions, risks,
 * questions) that the person reviews before anything is filed.
 *
 * Rules, all enforced here before the person sees a piece:
 * - Projects marked confidential are never named to the model, and a piece filed to one is dropped.
 * - Every piece must carry a source line, and that line must appear in the pasted text.
 * - Only new pieces are kept (notes, tasks, items); edits to existing rows are not part of a drop.
 * - The shared [ChangeSetValidator] rules then apply (live projects, no empty pieces, no repeats).
 */
class DropSplitter(
    private val validator: ChangeSetValidator,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val newId: () -> String = { "chg_${UUID.randomUUID()}" }
) {

    suspend fun split(
        text: String,
        projects: List<DropProject>,
        confidentialIds: Set<String>,
        model: LanguageModel?
    ): DropResult {
        val now = clock()
        val clean = text.trim()
        if (clean.isEmpty()) return DropResult(ChangeSet(newId(), "", emptyList(), now), emptyList(), false, "Paste something to split.")
        val bounded = clean.take(MAX_CHARS)
        val notice = if (bounded.length < clean.length) "Only the first ${MAX_CHARS} characters were sorted." else null
        val safeProjects = projects.filter { it.id !in confidentialIds }
        if (model == null) return fallback(bounded, notice ?: NO_MODEL_NOTICE)
        val raw = (model.generate(DropPrompt.build(bounded, safeProjects, now, zone), MAX_OUTPUT_TOKENS) as? AiResult.Success)?.value
            ?: return fallback(bounded, "The model didn't answer, so this is split by headings and bullets into notes.")
        val parsed = ChangeSetJson.parse(raw, now, newId)
        if (parsed.changes.isEmpty()) {
            return fallback(bounded, "The reply had nothing usable, so this is split by headings and bullets into notes.")
        }
        val shapeDropped = parsed.changes.mapNotNull { c -> shapeReason(c, bounded, confidentialIds)?.let { DroppedChange(c, it) } }
        val kept = parsed.changes.filter { c -> shapeReason(c, bounded, confidentialIds) == null }
        val validated: ValidatedChangeSet = validator.validate(parsed.copy(changes = kept))
        return DropResult(
            set = validated.kept,
            dropped = shapeDropped + validated.dropped,
            usedModel = true,
            notice = notice
        )
    }

    /** Null when the drop rules keep the piece; otherwise the plain reason it is removed. */
    private fun shapeReason(change: Change, text: String, confidentialIds: Set<String>): String? {
        val projectId = projectOf(change)
        return when {
            change !is Change.CreateNote && change !is Change.CreateTask && change !is Change.CreateItem ->
                "A drop only adds new pieces."
            projectId != null && projectId in confidentialIds -> "That project stays on your phone, so nothing is filed there."
            change.source.label.isBlank() -> "It has no source line, so it can't be checked."
            !appearsIn(change.source, text) -> "Its source line isn't in the pasted text."
            else -> null
        }
    }

    private fun projectOf(change: Change): String? = when (change) {
        is Change.CreateNote -> change.projectId
        is Change.CreateTask -> change.projectId
        is Change.CreateItem -> change.projectId
        else -> null
    }

    /**
     * The deterministic split, used with no model. A heading starts a section that runs to the next
     * heading, and becomes one note. Bullets and loose lines outside a section each become one note.
     * Every note keeps its first line as the source line.
     */
    fun fallback(text: String, notice: String?): DropResult {
        val now = clock()
        val pieces = splitPlain(text)
        val changes = pieces.map { piece ->
            Change.CreateNote(
                id = newId(),
                label = "Note: ${piece.title}",
                source = ChangeSource(label = piece.sourceLine),
                title = piece.title,
                markdown = piece.markdown,
                projectId = null
            )
        }
        return DropResult(
            set = ChangeSet(newId(), "Dropped text", changes, now),
            dropped = emptyList(),
            usedModel = false,
            notice = notice
        )
    }

    private data class Piece(val title: String, val markdown: String, val sourceLine: String)

    private fun splitPlain(text: String): List<Piece> {
        val pieces = mutableListOf<Piece>()
        var section: MutableList<String>? = null
        var sectionHead = ""
        fun flush() {
            val lines = section ?: return
            val body = lines.joinToString("\n").trim()
            if (body.isNotEmpty()) pieces += Piece(titleOf(sectionHead), body, sectionHead)
            section = null
        }
        for (raw in text.lines()) {
            val line = raw.trimEnd()
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> section?.add("")
                HEADING.matches(trimmed) -> {
                    flush()
                    sectionHead = trimmed
                    section = mutableListOf(trimmed)
                }
                section != null -> section!!.add(line)
                else -> {
                    // Loose line or bullet outside any heading: one note each.
                    val body = trimmed
                    pieces += Piece(titleOf(body), body, trimmed)
                }
            }
        }
        flush()
        return pieces
    }

    private fun titleOf(line: String): String {
        val plain = line.trim().replace(Regex("^#+\\s*"), "").replace(Regex("^([-*+]|\\d+[.)])\\s+"), "").replace(Regex("[*_`]"), "").trim()
        return plain.take(TITLE_MAX).ifBlank { "Untitled" }
    }

    private fun appearsIn(source: ChangeSource, text: String): Boolean {
        val needle = normal(source.label)
        return needle.isNotEmpty() && normal(text).contains(needle)
    }

    private fun normal(s: String): String = s.lowercase().replace(Regex("\\s+"), " ").trim()

    companion object {
        const val MAX_CHARS = 30_000
        const val MAX_OUTPUT_TOKENS = 4096
        const val TITLE_MAX = 80
        const val NO_MODEL_NOTICE = "Internet mode is off, so this is split by headings and bullets into notes. Turn it on to sort into projects."
        private val HEADING = Regex("^#{1,6}\\s+.+$")
    }
}

/** The prompt for the cloud model. Project names are only ever the ones passed in (never confidential ones). */
object DropPrompt {
    fun build(text: String, projects: List<DropProject>, now: Long, zone: ZoneId): String = buildString {
        appendLine("You sort a pasted pile of text (agent output, chat logs, status dumps from several projects) into pieces for a person's work app.")
        appendLine("Reply with ONLY one JSON object: {\"changes\": [ ... ]}. No prose, no code fence.")
        appendLine()
        appendLine("Each piece is one of these kinds (the \"kind\" field):")
        appendLine("- CREATE_NOTE: a block of context worth keeping. Fields: title, markdown, projectId (optional).")
        appendLine("- CREATE_TASK: something someone has to do. Fields: title, dueAt (optional, yyyy-MM-dd), ownerName (optional), projectId (optional).")
        appendLine("- CREATE_ITEM: a decision, question, risk, requirement or similar. Fields: itemKind (DECISION, QUESTION, RISK, REQUIREMENT, CONSTRAINT, ASSUMPTION, DEPENDENCY, DEADLINE, METRIC, APPROVAL), text, projectId (required), severity (optional).")
        appendLine()
        appendLine("Every piece also needs: \"label\" (one short plain sentence saying what it is), and \"source\": {\"label\": \"<the line it came from, copied word for word from the text>\"}.")
        appendLine("Only use a projectId from the list below. Leave projectId out when no project fits a note or task. Never invent facts, names, dates or numbers. Never write a piece without a source line.")
        appendLine()
        appendLine("Projects (id: name):")
        if (projects.isEmpty()) appendLine("(none)") else projects.forEach { appendLine("${it.id}: ${it.name}") }
        appendLine()
        appendLine("Today is ${LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)}.")
        appendLine()
        appendLine("Text to sort:")
        appendLine("<<<")
        appendLine(text)
        append(">>>")
    }
}
