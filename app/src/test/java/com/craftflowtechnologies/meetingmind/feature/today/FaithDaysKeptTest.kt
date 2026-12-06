package com.craftflowtechnologies.meetingmind.feature.today

import com.craftflowtechnologies.meetingmind.core.timeline.DeepTarget
import com.craftflowtechnologies.meetingmind.core.timeline.ItemKind
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineItem
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineLayer
import org.junit.Assert.assertEquals
import org.junit.Test

class FaithDaysKeptTest {
    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_800_000_000_000L

    private fun item(id: String, start: Long, layer: TimelineLayer = TimelineLayer.FAITH, kind: ItemKind = ItemKind.NOTE) = TimelineItem(
        id = id, layer = layer, kind = kind, start = start, end = null,
        title = id, subtitle = null, coverPath = null, accent = 0L, workflow = null, target = DeepTarget.Note(id)
    )

    @Test
    fun `several faith notes on one day count as one day`() {
        assertEquals(1, faithDaysKept(listOf(item("a", now), item("b", now + 60_000), item("c", now + 120_000))))
    }

    @Test
    fun `notes from other spaces and calendar events do not count`() {
        val items = listOf(
            item("work", now, layer = TimelineLayer.NOTES),
            item("event", now - day, kind = ItemKind.EVENT),
            item("faith", now - 2 * day)
        )
        assertEquals(1, faithDaysKept(items))
    }

    @Test
    fun `distinct faith days are counted`() {
        assertEquals(3, faithDaysKept(listOf(item("a", now), item("b", now - day), item("c", now - 3 * day))))
    }
}
