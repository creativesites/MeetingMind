package com.craftflowtechnologies.meetingmind.core.work.pages

import com.craftflowtechnologies.meetingmind.core.database.ProjectPageDao
import com.craftflowtechnologies.meetingmind.core.database.ProjectPageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Saves and reads project pages. Writes only the spec and title; the numbers are never stored. */
class ProjectPageRepository(
    private val dao: ProjectPageDao,
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend fun pagesFor(projectId: String): List<ProjectPage> = withContext(Dispatchers.IO) {
        dao.forProject(projectId).map { it.toPage() }
    }

    /** The project's pages, updated when any of them is saved. */
    fun observe(projectId: String): Flow<List<ProjectPage>> = dao.observeForProject(projectId).map { rows -> rows.map { it.toPage() } }

    suspend fun get(pageId: String): ProjectPage? = withContext(Dispatchers.IO) { dao.getById(pageId)?.toPage() }

    suspend fun count(projectId: String): Int = withContext(Dispatchers.IO) { dao.countForProject(projectId) }

    /** Inserts or replaces the page. The first save keeps its creation time. */
    suspend fun save(page: ProjectPage): ProjectPage = withContext(Dispatchers.IO) {
        val now = clock()
        val createdAt = dao.getById(page.id)?.createdAt ?: now
        dao.upsert(
            ProjectPageEntity(
                id = page.id,
                projectId = page.projectId,
                title = page.title,
                purpose = page.purpose.name,
                specJson = PageMapping.specOf(page),
                createdAt = createdAt,
                updatedAt = now
            )
        )
        page
    }

    suspend fun delete(pageId: String) = withContext(Dispatchers.IO) { dao.delete(pageId) }

    private fun ProjectPageEntity.toPage(): ProjectPage =
        PageMapping.fromRow(id = id, projectId = projectId, title = title, purpose = purpose, specJson = specJson)
}
