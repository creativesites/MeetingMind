package com.craftflowtechnologies.meetingmind.core.personal

import com.craftflowtechnologies.meetingmind.core.database.PersonalDailyPlanEntity
import org.json.JSONArray

/**
 * Pure domain models for the Personal Vertical ("Remember · Reflect · Build · Grow · Preserve").
 * No Android or Compose dependencies so business logic is fast and unit-testable on the plain JVM.
 */

enum class JournalMoodVibe(val label: String) {
    PEACEFUL("Peaceful"),
    GRATEFUL("Grateful"),
    JOYFUL("Joyful"),
    REFLECTIVE("Reflective"),
    CELEBRATORY("Celebratory");

    companion object {
        fun fromNameOrNull(name: String?): JournalMoodVibe? =
            entries.firstOrNull { it.name == name }
    }
}

data class PersonalDailyPlan(
    val epochDay: Long,
    val intentionText: String = "",
    val intentionNoteBlockId: String? = null,
    val committedItemIds: List<String> = emptyList(),
    val dismissedItemIds: Set<String> = emptySet(),
    val isMinEffortDay: Boolean = false,
    val moodVibe: JournalMoodVibe? = null,
    val dayPageNoteId: String? = null,
    val updatedAt: Long = 0L
) {
    fun toEntity(): PersonalDailyPlanEntity = PersonalDailyPlanEntity(
        epochDay = epochDay,
        intentionText = intentionText,
        intentionNoteBlockId = intentionNoteBlockId,
        committedItemIdsJson = encodeStringList(committedItemIds),
        dismissedItemIdsJson = encodeStringList(dismissedItemIds.toList()),
        isMinEffortDay = isMinEffortDay,
        moodVibe = moodVibe?.name,
        dayPageNoteId = dayPageNoteId,
        updatedAt = updatedAt
    )

    companion object {
        fun fromEntity(e: PersonalDailyPlanEntity): PersonalDailyPlan = PersonalDailyPlan(
            epochDay = e.epochDay,
            intentionText = e.intentionText,
            intentionNoteBlockId = e.intentionNoteBlockId,
            committedItemIds = decodeStringList(e.committedItemIdsJson),
            dismissedItemIds = decodeStringList(e.dismissedItemIdsJson).toSet(),
            isMinEffortDay = e.isMinEffortDay,
            moodVibe = JournalMoodVibe.fromNameOrNull(e.moodVibe),
            dayPageNoteId = e.dayPageNoteId,
            updatedAt = e.updatedAt
        )
    }
}

/** Metadata keys stored on [com.craftflowtechnologies.meetingmind.core.model.Note.metadata] for Personal features. */
object PersonalNoteMeta {
    /** ISO local date "YYYY-MM-DD" for a stitched Day-Page Journal entry. */
    const val DAY_PAGE_DATE = "personal_day_page_date"
    /** Epoch day string matching [PersonalDailyPlan.epochDay]. */
    const val DAY_PAGE_EPOCH_DAY = "personal_day_page_epoch_day"
    /** Selected emotional vibe palette for the day's entry. */
    const val MOOD_VIBE = "personal_mood_vibe"
    /** Idea studio pipeline stage: SPARK, SIMMERING, BUILDING, SHIPPED. */
    const val IDEA_STAGE = "personal_idea_stage"
    /** Epoch millis when a sealed 3D Time Capsule unlocks. */
    const val CAPSULE_UNLOCK_AT_MS = "personal_capsule_unlock_at_ms"
    /** Label for a Time Capsule seal ("New Year's Eve", "1 year from today"). */
    const val CAPSULE_LABEL = "personal_capsule_label"
    /** Routine ID or Journey ID that created/linked this reflection. */
    const val SOURCE_NOTE_TITLE = "personal_source_note_title"
}

enum class IdeaStage(val label: String) {
    SPARK("Seed"),
    SIMMERING("Simmering"),
    BUILDING("Building"),
    SHIPPED("Shipped");

    companion object {
        fun fromNameOrDefault(name: String?): IdeaStage =
            entries.firstOrNull { it.name == name } ?: SPARK
    }
}

internal fun encodeStringList(items: List<String>): String =
    JSONArray(items).toString()

internal fun decodeStringList(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())
}
