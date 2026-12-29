package com.craftflowtechnologies.meetingmind.feature.world

import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.scene.GardenData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pin
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlantItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.GardenStop
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.QuietGardenScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The quiet garden: walking to its places, the names pinned there, and what can be done in each. */
class QuietGardenTest {
    private val two = GardenData(
        listOf(
            PlantItem("walk", "Walk for ten minutes", grown = .6f, resting = false, tendedToday = true),
            PlantItem("call", "Call someone I miss on the weekend", grown = .3f, resting = false, tendedToday = false)
        )
    )

    private class Garden(data: GardenData, openAt: GardenStop = GardenStop.GATE) {
        val scene = QuietGardenScene(data, openAt = openAt)
        val world = WorldController()
        val taps = mutableListOf<WorldTap>()
        var pins = emptyList<Pin>()

        init {
            world.onTap = { taps += it }
            world.onPins = { pins = it }
            world.resize(780, 1560, 2f)
            world.cardShare = .34f
            world.show(scene, arriving = false)
            run()
        }

        fun run(frames: Int = 90) = repeat(frames) { world.advance(1f / 30); world.frame() }
        fun act(name: String) { world.act(name); run() }
        fun names() = pins.map { it.id }.toSet()

        fun tapGround(x: Float, z: Float) {
            val at = world.stage.camera.project(v(x, 0f, z), 780f, 1560f)!!
            world.tap(at.first, at.second)
            run()
        }
    }

    @Test fun `from the gate every place is named`() {
        val g = Garden(two)
        assertEquals(setOf("go:BEDS", "go:WATER", "go:BENCH", "lantern", "tea"), g.names())
    }

    @Test fun `at the beds each plant has its name, cut short if long`() {
        val g = Garden(two)
        g.act("walk:BEDS")
        assertEquals(listOf(WorldTap(WorldTap.Kind.SPOT, "BEDS")), g.taps)
        assertEquals(setOf("plant:walk", "plant:call"), g.names())
        assertTrue(g.pins.all { it.text.length <= 20 })
    }

    @Test fun `empty beds offer a planting`() {
        val g = Garden(GardenData(emptyList()), openAt = GardenStop.BEDS)
        assertEquals(setOf("new"), g.names())
    }

    @Test fun `open ground is walked to, and belongs to no named place`() {
        val g = Garden(two)
        g.tapGround(0f, -2.4f)
        assertEquals(WorldTap(WorldTap.Kind.SPOT, QuietGardenScene.WANDERING), g.taps.last())
        g.act("walk:GATE")
        assertEquals(WorldTap(WorldTap.Kind.SPOT, "GATE"), g.taps.last())
    }

    @Test fun `every stop draws a picture`() {
        for (stop in GardenStop.entries) {
            val g = Garden(two, openAt = stop)
            assertTrue("$stop should draw", g.world.frame().cmds.isNotEmpty())
        }
    }

    @Test fun `pouring grows small flowers where the water lands`() {
        val g = Garden(two)
        g.act("pour")
        assertTrue("no names in the way while pouring", g.pins.isEmpty())
        g.world.grab(200f, 1000f)
        for (i in 1..20) { g.world.drag(i * 10f, i * 5f); g.run(2) }
        g.world.release()
        assertTrue(g.taps.any { it.kind == WorldTap.Kind.WILD && it.id.isNotBlank() })
        g.act("pour-done")
        assertTrue(g.names().contains("go:BEDS"))
    }

    @Test fun `the plants and the lantern answer a finger`() {
        val g = Garden(two, openAt = GardenStop.BEDS)
        val found = mutableSetOf<WorldTap>()
        g.world.onTap = { found += it }
        var y = 200f
        while (y < 1000f) {
            var x = 0f
            while (x < 780f) { g.world.tap(x, y); x += 30f }
            y += 30f
        }
        assertTrue(found.any { it.kind == WorldTap.Kind.PLANT && it.id == "walk" })
    }

    @Test fun `touching the swing or the paper lantern moves it instead of walking`() {
        val g = Garden(two)
        for (spot in listOf(v(-2.35f, .45f, -2.45f), v(1f, 1f, 3.2f))) {
            val at = g.world.stage.camera.project(spot, 780f, 1560f)!!
            g.world.tap(at.first, at.second)
        }
        assertTrue(g.taps.none { it.kind == WorldTap.Kind.SPOT })
    }
}
