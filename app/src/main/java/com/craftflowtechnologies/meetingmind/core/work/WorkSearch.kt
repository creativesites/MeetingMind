package com.craftflowtechnologies.meetingmind.core.work

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** One thing search found, and where it opens. */
data class WorkHit(val kind: Kind, val id: String, val title: String, val sub: String, val at: Long = 0, val quote: String? = null) {
    enum class Kind(val label: String) { PROJECT("Projects"), PERSON("People"), TASK("Tasks"), DECISION("Decisions"), QUESTION("Questions"), RECORD("Also recorded"), NOTE("Notes and meetings") }
}

/** Search inside Work: projects, people, tasks, decisions, questions and the words of every note. No AI, and it works offline. */
class WorkSearch(private val database: MeetMindDatabase) {

    suspend fun find(query: String, perKind: Int = 8): List<WorkHit> = withContext(Dispatchers.IO) {
        val words = words(query)
        if (words.isEmpty()) return@withContext emptyList()
        val projects = database.notebookDao().getAll().filter { it.kind == "PROJECT" && it.space == "WORK" && it.deletedAt == null }
        val names = projects.associate { it.id to it.name }
        fun project(id: String?) = names[id]
        val found = projects.map { WorkHit(WorkHit.Kind.PROJECT, it.id, it.name, if (it.archivedAt != null) "Archived project" else "Project", it.updatedAt) } +
            database.workDao().allPeople().filter { !it.isSelf }.map {
                WorkHit(WorkHit.Kind.PERSON, it.id, it.name, it.relationship?.ifBlank { null } ?: if (it.kind == PersonKind.ORG.name) "Organisation" else "Person", it.updatedAt)
            } +
            database.workDao().searchableTasks().map {
                WorkHit(WorkHit.Kind.TASK, it.id, it.title, listOfNotNull(if (it.doneAt != null) "Done" else "To do", project(it.listId)).joinToString(" · "), it.updatedAt)
            } +
            database.itemDao().allLive().filter { it.space == "WORK" && it.taskId == null }.mapNotNull {
                val kind = when (it.itemKind) {
                    ItemKind.DECISION -> WorkHit.Kind.DECISION
                    ItemKind.QUESTION -> WorkHit.Kind.QUESTION
                    ItemKind.COMMITMENT -> WorkHit.Kind.TASK
                    ItemKind.RISK, ItemKind.REQUIREMENT -> WorkHit.Kind.RECORD
                    else -> return@mapNotNull null
                }
                WorkHit(kind, it.id, it.text, listOfNotNull(it.itemKind.name.lowercase().replaceFirstChar(Char::uppercase).takeIf { _ -> kind == WorkHit.Kind.RECORD }, project(it.projectId), it.reason).joinToString(" · "), it.updatedAt)
            }
        val notes = WorkRepository(database).searchWorkNotes(query, perKind * 3).map { n ->
            WorkHit(WorkHit.Kind.NOTE, n.id, ProjectPictureRepository.title(n), project(n.notebookId) ?: "Not in a project", n.updatedAt, passage(n.plainText, words))
        }
        rank(found, words, perKind) + notes.take(perKind * 2)
    }

    companion object {
        fun words(query: String): List<String> = query.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

        /** Every word has to be there; a title that starts with what was typed comes first, then the newest. */
        fun rank(hits: List<WorkHit>, words: List<String>, perKind: Int): List<WorkHit> = hits.filter { h ->
            val text = "${h.title} ${h.sub}".lowercase(Locale.ROOT)
            words.all { it in text } && words.any { it in h.title.lowercase(Locale.ROOT) }
        }.groupBy { it.kind }.toSortedMap().flatMap { (_, list) ->
            list.sortedWith(compareByDescending<WorkHit> { it.title.lowercase(Locale.ROOT).startsWith(words.first()) }.thenByDescending { it.at }).take(perKind)
        }

        /** The line of a note the words are on, so it opens there. */
        fun passage(text: String, words: List<String>): String? =
            text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
                .maxByOrNull { l -> words.count { it in l.lowercase(Locale.ROOT) } }
                ?.takeIf { l -> words.any { it in l.lowercase(Locale.ROOT) } }?.take(200)
    }
}
