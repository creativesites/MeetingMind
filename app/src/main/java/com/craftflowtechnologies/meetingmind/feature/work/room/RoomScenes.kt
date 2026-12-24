package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.ui.graphics.toArgb
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.Health
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.HouseItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ParcelItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.PersonSpot
import com.craftflowtechnologies.meetingmind.ui.theme.WorkRoomColors

/** The world stands for the same things as the page: these turn one into the other. */
internal fun worldColour(projectId: String): Int = projectColor(projectId, false).toArgb() and 0xFFFFFF

internal fun houseOf(p: RoomProject): HouseItem = HouseItem(
    p.id, p.name,
    done = p.done, total = p.total,
    health = when { p.locked -> Health.GOOD; p.late > 0 -> Health.LATE; p.toDecide > 0 || p.risks > 0 -> Health.RISK; else -> Health.GOOD },
    colour = worldColour(p.id),
    locked = p.locked, news = p.news, clash = p.toDecide > 0
)

internal fun parcelOf(t: WorkTask, now: Long): ParcelItem = ParcelItem(t.id, worldColour(t.id), RoomRules.isLate(t, now))

internal fun personSpot(id: String, name: String, open: Int = 0): PersonSpot =
    PersonSpot(id, name, WorkRoomColors.People[RoomRules.personColour(id, WorkRoomColors.People.size)].toArgb() and 0xFFFFFF, open)
