package com.craftflowtechnologies.meetingmind.feature.today

import com.craftflowtechnologies.meetingmind.core.devotional.Devotional
import com.craftflowtechnologies.meetingmind.feature.stories.StoryKind
import com.craftflowtechnologies.meetingmind.feature.today.home.StoryCardData

/** Stories from today: three shareable cards drawn from the devotional, for the Today and Horizon homes. */
internal fun devotionalStoryCards(dev: Devotional, onOpenStories: (StoryKind?) -> Unit): List<StoryCardData> {
    // Only AI-written devotionals can be reported (bundled readings are written by people).
    val aiWritten = dev.origin == com.craftflowtechnologies.meetingmind.core.devotional.DevotionalOrigin.CLOUD_AI ||
        dev.origin == com.craftflowtechnologies.meetingmind.core.devotional.DevotionalOrigin.DEVICE_AI
    fun report(vararg parts: String?) = if (!aiWritten) null else com.craftflowtechnologies.meetingmind.core.aireport.AiReportSource(
        feature = com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.HOME_STORY,
        text = parts.filterNotNull().filter { it.isNotBlank() }.joinToString("\n\n")
    )
    return listOf(
        StoryCardData(
            reference = dev.scripture.firstOrNull()?.display() ?: "Today",
            headline = dev.keyText ?: dev.title,
            body = dev.reflection.firstOrNull().orEmpty(),
            caption = dev.title,
            onOpen = { onOpenStories(StoryKind.DEVOTIONAL) },
            report = report(dev.keyText ?: dev.title, dev.reflection.firstOrNull())
        ),
        StoryCardData(
            reference = "Reflection",
            headline = dev.liveItToday ?: "One thing to do today",
            body = dev.reflection.getOrNull(1).orEmpty(),
            caption = "Live it today",
            onOpen = { onOpenStories(StoryKind.WORD) },
            report = report(dev.liveItToday, dev.reflection.getOrNull(1))
        ),
        StoryCardData(
            reference = "Prayer",
            headline = dev.prayer ?: "Lord, shape this day",
            body = dev.question.orEmpty(),
            caption = dev.insight?.author ?: "Prayer",
            onOpen = { onOpenStories(StoryKind.PRAYER) },
            report = report(dev.prayer, dev.question)
        )
    )
}
