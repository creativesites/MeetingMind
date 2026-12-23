package com.craftflowtechnologies.meetingmind.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

/**
 * Schema 37 (project pages in the work town): what the cloud model read in one note. It is a cache
 * of the note, never a source: deleting a row only means the note is read again. [contentHash] tells
 * whether the note has changed since.
 */
@Entity(tableName = "note_knowledge")
data class NoteKnowledgeEntity(
    @PrimaryKey val noteId: String,
    val contentHash: String,
    val json: String,
    val updatedAt: Long
)

@Dao
interface NoteKnowledgeDao {
    @Query("SELECT * FROM note_knowledge WHERE noteId IN (:noteIds)")
    suspend fun forNotes(noteIds: List<String>): List<NoteKnowledgeEntity>

    @Upsert
    suspend fun upsert(row: NoteKnowledgeEntity)

    @Query("DELETE FROM note_knowledge WHERE noteId IN (:noteIds)")
    suspend fun delete(noteIds: List<String>)
}
