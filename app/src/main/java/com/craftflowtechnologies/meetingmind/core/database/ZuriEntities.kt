package com.craftflowtechnologies.meetingmind.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Schema 38 (docs/planning/WORK_MASTER_PLAN_2026-12-24.md): what Zuri applied and what she is
 * waiting to be told, so both outlive the app being closed.
 *
 * APPLIED rows carry the steps that put the batch back ([undoJson]). ASKING rows carry changes
 * nobody has agreed to yet; nothing in them has been written.
 */
@Entity(tableName = "zuri_batches", indices = [Index(value = ["state", "createdAt"]), Index(value = ["projectId"]), Index(value = ["noteId"])])
data class ZuriBatchEntity(
    @PrimaryKey val id: String,
    val title: String,
    /** ASKING, APPLIED, UNDONE or DISMISSED. */
    val state: String,
    val projectId: String? = null,
    /** The note it came from, so an edit to that note can take back a question that no longer applies. */
    val noteId: String? = null,
    /** The changes, as ChangeSetJson writes them. */
    val changesJson: String,
    val undoJson: String = "[]",
    val createdAt: Long,
    val updatedAt: Long
)

/** Something Zuri added that the person has not opened, changed or kept yet. Shown as "New". */
@Entity(tableName = "zuri_new", primaryKeys = ["entityType", "entityId"], indices = [Index(value = ["projectId"])])
data class ZuriNewEntity(
    /** TASK, ITEM or NOTE. */
    val entityType: String,
    val entityId: String,
    val projectId: String? = null,
    val at: Long
)

/** Something the person told Zuri to remember. [projectId] is null when it holds everywhere. */
@Entity(tableName = "zuri_memory", indices = [Index(value = ["projectId"])])
data class ZuriMemoryEntity(
    @PrimaryKey val id: String,
    val projectId: String? = null,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * What Zuri last read of a note. [units] are the note's sentences at that reading, as short codes, so a second reading
 * looks only at what is new: nothing is made twice, and what the person deleted or corrected stays that way.
 * [hash] is null for a note that was here before Zuri read on her own; it is read when it next changes, or when asked.
 */
@Entity(tableName = "zuri_reads")
data class ZuriReadEntity(
    @PrimaryKey val noteId: String,
    val hash: String? = null,
    val units: String = "",
    /** The note's own time of change at that reading. */
    val at: Long,
    /** READ, or FAILED after [ZuriReadEntity.MAX_TRIES] tries on the same words. */
    val state: String = READ,
    val tries: Int = 0
) {
    companion object {
        const val READ = "READ"
        const val FAILED = "FAILED"
        const val MAX_TRIES = 3
    }
}

/** A tidy version of a note, kept beside the original. [hash] is the original it was made from. */
@Entity(tableName = "note_clean")
data class NoteCleanEntity(
    @PrimaryKey val noteId: String,
    val hash: String,
    val markdown: String,
    val at: Long
)

/** A finished note in a live, unlocked-or-not Work project that changed after it was last read. The lock is checked before anything is sent. */
private const val UNREAD = "WHERE n.deletedAt IS NULL AND n.archivedAt IS NULL AND n.isDraft = 0 AND n.isPrivate = 0 " +
    "AND p.kind = 'PROJECT' AND p.space = 'WORK' AND p.deletedAt IS NULL AND p.archivedAt IS NULL " +
    "AND (r.noteId IS NULL OR n.updatedAt > r.at) AND NOT EXISTS (SELECT 1 FROM meetings m WHERE m.noteId = n.id)"

@Dao
interface ZuriDao {
    /** Notes in a live project whose words may have changed since Zuri read them. Notes made by a recording are read with it. */
    @Query("SELECT n.id FROM notes n JOIN notebooks p ON p.id = n.notebookId LEFT JOIN zuri_reads r ON r.noteId = n.id $UNREAD ORDER BY n.updatedAt")
    suspend fun unread(): List<String>

    /** Moves whenever [unread] may have a new answer. */
    @Query("SELECT COUNT(*) || ':' || COALESCE(MAX(n.updatedAt), 0) FROM notes n JOIN notebooks p ON p.id = n.notebookId LEFT JOIN zuri_reads r ON r.noteId = n.id $UNREAD")
    fun observeUnread(): Flow<String>

    /** Notes of one project that were here before Zuri read on her own, and were never read. */
    @Query("SELECT n.id FROM notes n JOIN zuri_reads r ON r.noteId = n.id WHERE n.notebookId = :projectId AND n.deletedAt IS NULL AND n.isDraft = 0 AND n.isPrivate = 0 AND r.hash IS NULL AND NOT EXISTS (SELECT 1 FROM meetings m WHERE m.noteId = n.id)")
    suspend fun older(projectId: String): List<String>

    @Query("SELECT * FROM zuri_reads WHERE noteId = :noteId")
    suspend fun readOf(noteId: String): ZuriReadEntity?

    @Query("SELECT * FROM zuri_reads WHERE noteId IN (:noteIds)")
    suspend fun readsOf(noteIds: List<String>): List<ZuriReadEntity>

    /** Notes of one project that could not be read after several tries, and have not changed since. */
    @Query("SELECT n.id FROM notes n JOIN zuri_reads r ON r.noteId = n.id WHERE n.notebookId = :projectId AND n.deletedAt IS NULL AND r.state = 'FAILED' AND n.updatedAt <= r.at")
    suspend fun failedIn(projectId: String): List<String>

    @Query("SELECT id FROM zuri_batches WHERE state = 'APPLIED' AND projectId = :projectId AND createdAt IN (:ats)")
    suspend fun batchesAt(projectId: String, ats: List<Long>): List<String>

    @Upsert suspend fun upsertRead(read: ZuriReadEntity)

    @Query("DELETE FROM zuri_reads WHERE noteId IN (:noteIds)")
    suspend fun forgetReads(noteIds: List<String>)

    @Query("SELECT * FROM note_clean WHERE noteId = :noteId")
    suspend fun cleanOf(noteId: String): NoteCleanEntity?

    @Upsert suspend fun upsertClean(clean: NoteCleanEntity)


    @Upsert suspend fun upsertBatch(batch: ZuriBatchEntity)

    @Query("SELECT * FROM zuri_batches WHERE id = :id")
    suspend fun batch(id: String): ZuriBatchEntity?

    @Query("SELECT id FROM zuri_batches WHERE state = 'APPLIED' AND id IN (:ids)")
    suspend fun undoable(ids: List<String>): List<String>

    @Query("SELECT * FROM zuri_batches WHERE state = 'ASKING' ORDER BY createdAt DESC")
    fun observeAsking(): Flow<List<ZuriBatchEntity>>

    @Query("SELECT * FROM zuri_batches WHERE state = 'ASKING' ORDER BY createdAt DESC")
    suspend fun asking(): List<ZuriBatchEntity>

    /** Every question ever raised from this note, answered or not: a question is asked once. */
    @Query("SELECT * FROM zuri_batches WHERE noteId = :noteId")
    suspend fun fromNote(noteId: String): List<ZuriBatchEntity>

    @Query("UPDATE zuri_batches SET state = :state, updatedAt = :now WHERE id = :id")
    suspend fun setBatchState(id: String, state: String, now: Long)

    /** The steps to undo are kept for a season; the record itself is in item_events. */
    @Query("DELETE FROM zuri_batches WHERE state != 'ASKING' AND updatedAt < :before")
    suspend fun purgeBatches(before: Long)

    @Upsert suspend fun markNew(rows: List<ZuriNewEntity>)

    @Query("SELECT * FROM zuri_new WHERE at >= :since")
    fun observeNew(since: Long): Flow<List<ZuriNewEntity>>

    @Query("SELECT * FROM zuri_new WHERE at >= :since")
    suspend fun newSince(since: Long): List<ZuriNewEntity>

    @Query("DELETE FROM zuri_new WHERE entityId IN (:ids)")
    suspend fun clearNew(ids: List<String>)

    @Query("DELETE FROM zuri_new WHERE projectId = :projectId")
    suspend fun clearNewIn(projectId: String)

    @Upsert suspend fun upsertMemory(memory: ZuriMemoryEntity)

    @Query("SELECT * FROM zuri_memory ORDER BY updatedAt DESC")
    fun observeMemory(): Flow<List<ZuriMemoryEntity>>

    @Query("SELECT * FROM zuri_memory WHERE projectId IS NULL OR projectId = :projectId ORDER BY updatedAt DESC")
    suspend fun memoryFor(projectId: String?): List<ZuriMemoryEntity>

    @Query("DELETE FROM zuri_memory WHERE id = :id")
    suspend fun forget(id: String)
}
