package com.craftflowtechnologies.meetingmind.feature.world

import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.Health
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.HouseItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.InboxWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ParcelItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ProjectWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.PromisesWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.TownWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.WorkScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.WrapUpWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Picking things up in Work's 3D scenes: what is put down on a place is reported once, and nothing else is. */
class WorkThingsTest {
    private val house = HouseItem("p", "Atlas", 2, 5, Health.LATE)
    private val parcels = listOf(ParcelItem("a", 1, late = true), ParcelItem("b", 2), ParcelItem("c", 3))
    private val said = ArrayList<String>()

    private fun open(scene: WorkScene, reduced: Boolean = true) = WorldController(reduced).apply {
        onTap = { said += it.id }
        resize(1080, 900, 2.6f)
        show(scene)
        repeat(30) { advance(.05f) }
        frame()
        said.clear()
    }

    private fun WorldController.at(thing: String) = stage.camera.project(scene!!.things(stage).first { it.id == thing }.home, width, height)!!
    private fun WorldController.zone(thing: String, zone: String) = stage.camera.project(scene!!.zones(stage, thing).first { it.id == zone }.at, width, height)!!
    private fun WorldController.move(thing: String, zone: String) {
        val (x, y) = at(thing); val (zx, zy) = zone(thing, zone)
        assertTrue("$thing can be picked up", lift(x, y)); carry(zx, zy); frame(); drop(); frame()
    }

    @Test fun everySceneReportsWhatWasPutWhere() {
        open(TownWorld(listOf(house), due = parcels)).move("a", "done")
        open(PromisesWorld(parcels, emptyList())).run { move("a", "done"); move("b", "tomorrow") }
        open(ProjectWorld(house, blocks = parcels)).move("c", "done")
        open(WrapUpWorld(0, 0, 0, 1, card = "k:1")).run { move("k:1", "keep"); move("k:1", "drop") }
        open(InboxWorld(2, parcels, listOf(Triple("p", "Atlas", 1), Triple("q", "Garden", 2)))).move("b", "q")
    }

    @Test fun theWordsReachThePage() {
        open(PromisesWorld(parcels, emptyList())).move("b", "tomorrow")
        assertEquals(listOf("drop:tomorrow:b"), said)
    }

    @Test fun puttingItDownAnywhereElseChangesNothing() {
        val c = open(PromisesWorld(parcels, emptyList()))
        val (x, y) = c.at("a")
        assertTrue(c.lift(x, y)); c.carry(x + 6, y - 6); c.drop()
        assertTrue(c.lift(x, y)); c.cancelCarry(); c.drop()
        assertTrue(said.toString(), said.isEmpty())
        repeat(60) { c.advance(.05f); c.frame() }
        assertFalse("a still view can rest again", c.busy)
    }

    @Test fun aTapOpensIt() {
        val c = open(PromisesWorld(parcels, emptyList()))
        c.at("b").let { (x, y) -> c.tap(x, y) }
        assertEquals(listOf("task:b"), said)
    }

    @Test fun aLockedProjectHasNothingToPickUp() {
        val c = open(ProjectWorld(house.copy(locked = true), blocks = parcels))
        assertTrue(c.scene!!.things(c.stage).isEmpty())
    }

    @Test fun placesToPutThingsAreApartAndOnScreen() {
        listOf(TownWorld(listOf(house), due = parcels) to "a", PromisesWorld(parcels, emptyList()) to "a", ProjectWorld(house, blocks = parcels) to "a",
            WrapUpWorld(0, 0, 0, 1, card = "a") to "a", InboxWorld(1, parcels, listOf(Triple("p", "A", 1), Triple("q", "B", 2), Triple("r", "C", 3))) to "a").forEach { (scene, thing) ->
            val c = open(scene)
            val zones = scene.zones(c.stage, thing).map { c.zone(thing, it.id) }
            zones.forEach { (x, y) -> assertTrue("${scene.key} $x $y", x in 0f..c.width && y in 0f..c.height) }
            for (i in zones.indices) for (j in i + 1 until zones.size)
                assertTrue("${scene.key}: two places too close", kotlin.math.hypot(zones[i].first - zones[j].first, zones[i].second - zones[j].second) > 48 * 2.6f)
        }
    }
}
