package com.craftflowtechnologies.meetingmind.feature.work.changes

import com.craftflowtechnologies.meetingmind.ai.work.ChangeSetStore
import com.craftflowtechnologies.meetingmind.core.agent.AppliedChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Runs one stored change set through the review: load what is stored (checked against the rows now),
 * apply the ticked changes, and undo them all. Storage is the only thing it keeps between steps, so a
 * set that is applied and then undone is back in the store, ready to review again.
 */
class ChangeReviewController(
    private val database: MeetMindDatabase,
    private val notes: NoteRepository,
    private val store: ChangeSetStore,
    private val storeKey: String
) {
    private val _set = MutableStateFlow<ChangeSet?>(null)
    /** What the person may review: validated against the app as it is now. */
    val set: StateFlow<ChangeSet?> = _set.asStateFlow()

    private val _appliedCount = MutableStateFlow<Int?>(null)
    /** Null until something is applied; then how many changes were written. */
    val appliedCount: StateFlow<Int?> = _appliedCount.asStateFlow()

    private var applied: AppliedChangeSet? = null

    /**
     * Reads the stored set and keeps only what still passes the rules. [allowed] is the gate: when
     * false nothing is shown and the store is left alone. A set with nothing left is removed.
     */
    suspend fun load(allowed: Boolean): ChangeSet? {
        if (_appliedCount.value != null) return _set.value
        if (!allowed) {
            _set.value = null
            return null
        }
        val stored = store.get(storeKey)
        val kept = stored?.let { ChangeSetValidator(database).validate(it).kept }?.takeIf { it.changes.isNotEmpty() }
        if (kept == null) store.remove(storeKey)
        _set.value = kept
        return kept
    }

    /** Applies the ticked changes in one transaction and takes the stored set out of the queue. */
    suspend fun apply(selected: Set<String>): Int {
        val current = _set.value ?: return 0
        val result = ChangeApplier(database, notes).apply(current, selected)
        applied = result
        store.remove(storeKey)
        _appliedCount.value = result.applied.size
        return result.applied.size
    }

    /** Puts back everything the last apply wrote, and returns the set to the queue. */
    suspend fun undo(): Int {
        val last = applied ?: return 0
        val count = last.undoAll()
        applied = null
        _appliedCount.value = null
        _set.value?.let { store.put(storeKey, it) }
        return count
    }
}
