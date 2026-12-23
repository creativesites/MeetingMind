package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId

/** Where the person last was, so the map can point at it. */
object WorldMemory {
    var here: PlaceId = PlaceId.GARDEN
}

@Composable
internal fun Here(place: PlaceId) = LaunchedEffect(place) { WorldMemory.here = place }
