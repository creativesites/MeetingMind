package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.craftflowtechnologies.meetingmind.feature.navigation.Routes
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace
import com.craftflowtechnologies.meetingmind.feature.world.scene.MapData
import com.craftflowtechnologies.meetingmind.feature.world.scene.MapScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap

/** Where each place on the map lives. */
fun worldRoute(place: PlaceId): String = when (place) {
    PlaceId.GARDEN -> Routes.PERSONAL
    PlaceId.SEEDS -> Routes.PERSONAL_SEEDS
    PlaceId.PRACTICES -> Routes.PERSONAL_PRACTICES
    PlaceId.SKY -> Routes.PERSONAL_SKY
    PlaceId.JOURNAL -> Routes.PERSONAL_JOURNAL_HOME
    PlaceId.RITUALS -> GardenPlace.RITUALS.route
    PlaceId.JOURNEYS -> GardenPlace.JOURNEYS.route
    PlaceId.KEEPSAKES -> GardenPlace.KEEPSAKES.route
    PlaceId.PRIVACY -> GardenPlace.PRIVACY.route
}

/** The island from above. A tap on a place goes there. */
@Composable
fun WorldMapScreen(onPlace: (PlaceId) -> Unit, onBack: () -> Unit) {
    val here = WorldMemory.here
    val scene = remember(here) { MapScene(MapData(here)) }
    WorldPlace(
        name = "map", scene = scene, aboveBar = false, onBack = onBack,
        card = WorldCard(
            title = "Your little world",
            line = "Tap a place to go there.",
            actions = listOf(WorldAction("Back to ${here.title}", "world_back_here", primary = true) { onPlace(here) }),
            everything = null
        ),
        onTap = { tap -> if (tap.kind == WorldTap.Kind.PLACE) PlaceId.entries.firstOrNull { it.name == tap.id }?.let(onPlace) },
        // Without a world there is no map: go straight back.
        classic = { Box { androidx.compose.runtime.LaunchedEffect(Unit) { onBack() } } }
    )
}
