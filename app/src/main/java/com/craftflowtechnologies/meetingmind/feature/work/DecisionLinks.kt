package com.craftflowtechnologies.meetingmind.feature.work

import com.craftflowtechnologies.meetingmind.core.database.FindingRow

/*
 * The replaced-by links of Work > Decisions (items.supersedesId). A decision that replaced an older one points at it;
 * the older row is SUPERSEDED and sits in the same log. A link whose other end is not in the log is hidden.
 */

/** The older decision that [d] replaced, when that row is in [log] as SUPERSEDED. Null when there is no such row. */
internal fun replacedDecisionOf(d: FindingRow, log: List<FindingRow>): FindingRow? {
    val oldId = d.supersedesId ?: return null
    return log.firstOrNull { it.id == oldId && it.detail == "SUPERSEDED" }
}

/** The newer decision that replaced [old], when [old] is SUPERSEDED and its replacement is in [log]. */
internal fun replacingDecisionOf(old: FindingRow, log: List<FindingRow>): FindingRow? {
    if (old.detail != "SUPERSEDED") return null
    return log.firstOrNull { it.supersedesId == old.id }
}
