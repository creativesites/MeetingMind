package com.craftflowtechnologies.meetingmind.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Schema 36 (S8 Make a page): a project page is a saved spec. [specJson] holds the components
 * (type, binding, filter, chart kind, prose and citations). Numbers are never stored here: every
 * figure is a binding the app runs against its own data when the page is opened.
 */
@Entity(
    tableName = "project_pages",
    indices = [Index(value = ["projectId"])]
)
data class ProjectPageEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,
    /** The audience the page was made for: ME, TEAM, CLIENT or BOARD. */
    val purpose: String,
    val specJson: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Dao
interface ProjectPageDao {

    @Query("SELECT * FROM project_pages WHERE projectId = :projectId ORDER BY createdAt ASC")
    fun observeForProject(projectId: String): Flow<List<ProjectPageEntity>>

    @Query("SELECT * FROM project_pages WHERE projectId = :projectId ORDER BY createdAt ASC")
    suspend fun forProject(projectId: String): List<ProjectPageEntity>

    @Query("SELECT * FROM project_pages WHERE id = :id")
    suspend fun getById(id: String): ProjectPageEntity?

    @Query("SELECT COUNT(*) FROM project_pages WHERE projectId = :projectId")
    suspend fun countForProject(projectId: String): Int

    @Upsert
    suspend fun upsert(page: ProjectPageEntity)

    @Query("DELETE FROM project_pages WHERE id = :id")
    suspend fun delete(id: String)
}
