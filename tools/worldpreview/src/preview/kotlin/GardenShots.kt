package preview

import com.craftflowtechnologies.meetingmind.feature.world.scene.GardenData
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlantItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.GardenStop
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.QuietGardenScene

private val growing = listOf(
    PlantItem("walk", "Lunch walk", 1.1f, tendedToday = true),
    PlantItem("read", "Read one page", .6f, tendedToday = false),
    PlantItem("stretch", "Evening stretch", .25f, tendedToday = false, resting = true),
    PlantItem("hour", "Protect the first hour", 1.4f, tendedToday = true, bloomed = true),
    PlantItem("call", "Call someone", .9f, tendedToday = false),
    PlantItem("water", "Drink water", .5f, tendedToday = false)
)

/** The quiet garden from every stop, and at dusk and night. */
fun gardenShots(): List<Shot> = GardenStop.entries.map {
    Shot("quiet-garden-${it.name.lowercase()}", QuietGardenScene(GardenData(growing), openAt = it), cardShare = .3f)
} + listOf(
    Shot("quiet-garden-dusk", QuietGardenScene(GardenData(growing)), minute = 18 * 60, cardShare = .3f),
    Shot("quiet-garden-night", QuietGardenScene(GardenData(growing, paperWaiting = true), answeredToday = true), minute = 22 * 60, cardShare = .3f),
    Shot("quiet-garden-empty", QuietGardenScene(GardenData(), openAt = GardenStop.BEDS), cardShare = .3f)
)

/** The quiet garden mid-action: rain, pouring, feeding, tea. */
fun gardenActionShots(): List<Shot> {
    fun shot(name: String, stop: GardenStop = GardenStop.GATE, frames: Int = 40, start: (com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController) -> Unit) =
        Shot("quiet-action-$name", QuietGardenScene(GardenData(growing), openAt = stop), cardShare = .3f, then = { w ->
            start(w); repeat(frames) { w.advance(1f / 30); w.frame() }
        })
    return listOf(
        shot("rain", frames = 90) { it.act("weather:rain") },
        Shot("quiet-action-toys-night", QuietGardenScene(GardenData(growing)), cardShare = .3f, minute = 22 * 60, then = { w -> repeat(30) { w.advance(1f / 30); w.frame() } }),
        shot("pour", frames = 20) { w -> w.act("pour"); repeat(30) { w.advance(1f / 30); w.frame() }; w.grab(160f, 1010f); for (i in 1..14) { w.drag(i * 9f, i * 6f); w.advance(1f / 30); w.frame() } },
        shot("feed", GardenStop.WATER, frames = 45) { it.act("feed") },
        shot("tea", frames = 20) { it.act("tea-pour") },
        shot("wander", frames = 90) { w -> w.walkOn(0f, -2.4f) }
    )
}

private fun com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController.walkOn(x: Float, z: Float) {
    stage.camera.project(com.craftflowtechnologies.meetingmind.feature.world.engine.v(x, 0f, z), 780f, 1560f)?.let { tap(it.first, it.second) }
}
