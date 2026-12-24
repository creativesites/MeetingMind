package com.craftflowtechnologies.meetingmind.feature.world

import android.Manifest
import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.prayer.PrayMode
import com.craftflowtechnologies.meetingmind.core.prayer.PraySetup
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerStyle
import com.craftflowtechnologies.meetingmind.feature.personal.StillFrame
import com.craftflowtechnologies.meetingmind.feature.prayer.PrayUi
import com.craftflowtechnologies.meetingmind.feature.prayer.PrayWorldSetup
import com.craftflowtechnologies.meetingmind.feature.prayer.prayTapAsk
import com.craftflowtechnologies.meetingmind.feature.prayer.sessionPrayData
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithMapScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithPlace
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithWorldData
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayData
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayLantern
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayPlace
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.faithScene
import com.craftflowtechnologies.meetingmind.feature.world.ui.FaithWorld
import com.craftflowtechnologies.meetingmind.feature.world.ui.LocalWorldEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Faith's places lead to the screens the app already has, and the prayer clearing keeps the same choices. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class FaithWorldTest {
    @get:Rule val rule = createComposeRule()

    private val data = FaithWorldData(
        verse = "Philippians 4:6-7", reading = "John 3:16", devotional = "Rest", week = List(7) { it % 2 == 0 },
        requests = listOf("New job", "Mum"), answered = 2, plan = "John", planPercent = 40
    )

    /** Taps a phone-sized view all over, as a finger would. */
    private fun reached(scene: WorldScene): Set<WorldTap> {
        val world = WorldController()
        world.resize(780, 1560, 2f)
        world.cardShare = .3f
        val taps = HashSet<WorldTap>()
        world.onTap = { taps += it }
        world.show(scene, arriving = false)
        repeat(90) { world.advance(1f / 30); world.frame() }
        for (y in 0..1560 step 16) for (x in 0..780 step 16) world.tap(x.toFloat(), y.toFloat())
        return taps
    }

    private fun opens(door: FaithDoor) = WorldTap(WorldTap.Kind.OPEN, door.name)

    @Test fun `every place can be tapped through to its screen`() {
        val doors = mapOf(
            FaithPlace.FAITH to FaithDoor.HOME, FaithPlace.BIBLE to FaithDoor.BIBLE, FaithPlace.DEVOTIONAL to FaithDoor.DEVOTIONAL,
            FaithPlace.PRAYER to FaithDoor.PRAY, FaithPlace.PLANS to FaithDoor.PLANS, FaithPlace.REMEMBRANCE to FaithDoor.REMEMBRANCE,
            FaithPlace.SERMON to FaithDoor.SERMON, FaithPlace.CIRCLES to FaithDoor.CIRCLES
        )
        for ((place, door) in doors) {
            // With a verse on the sign, the first place's sign opens the verse board; Faith home is on its card.
            val withData = if (place == FaithPlace.FAITH && data.verse != null) FaithDoor.VERSE else door
            assertTrue("$place", opens(withData) in reached(faithScene(place, data)))
            assertTrue("$place, empty", opens(door) in reached(faithScene(place, FaithWorldData())))
        }
    }

    @Test fun `the first place has its own ways into the rest of Faith`() {
        val tapped = reached(faithScene(FaithPlace.FAITH, data))
        for (door in listOf(FaithDoor.PRAY, FaithDoor.BIBLE, FaithDoor.PLANS, FaithDoor.SERMONS, FaithDoor.STILL))
            assertTrue("$door", opens(door) in tapped)
    }

    @Test fun `a plan's road starts near where the reading is and every lantern can be tapped`() {
        val window = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.trailWindow(30, 6)
        assertEquals(4..12, window)
        assertEquals(0..8, com.craftflowtechnologies.meetingmind.feature.world.scene.faith.trailWindow(30, 0))
        assertEquals(21..29, com.craftflowtechnologies.meetingmind.feature.world.scene.faith.trailWindow(30, null))
        val days = window.map { com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TrailDay(it, "John ${it + 1}", it < 6, it == 6) }
        val tapped = reached(com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TrailScene(days, "a plan"))
            .filter { it.kind == WorldTap.Kind.DAY }.map { it.id }.toSet()
        assertEquals(window.map { it.toString() }.toSet(), tapped)
    }

    @Test fun `every station still ahead on the devotional walk can be tapped`() {
        val stops = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.WalkStop.entries.toList()
        val tapped = reached(com.craftflowtechnologies.meetingmind.feature.world.scene.faith.WalkScene(stops, 2))
            .filter { it.kind == WorldTap.Kind.PAGE }.map { it.id }.toSet()
        assertEquals(setOf("2", "3", "4"), tapped)
    }

    @Test fun `every tag on the study tree and the making line can be tapped`() {
        for (stand in com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TagStand.entries) {
            val tags = (1..4).map { com.craftflowtechnologies.meetingmind.feature.world.scene.faith.Tag("$it", "Tag $it") }
            val tapped = reached(com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TagScene("faith_$stand", stand, tags, "tags"))
                .filter { it.kind == WorldTap.Kind.PAGE }.map { it.id }.toSet()
            assertEquals("$stand", setOf("1", "2", "3", "4"), tapped)
        }
    }

    @Test fun `every flower in the prayer garden can be tapped`() {
        val flowers = (1..8).map { com.craftflowtechnologies.meetingmind.feature.world.scene.faith.Flower("$it", it % 2 == 0) }
        val tapped = reached(com.craftflowtechnologies.meetingmind.feature.world.scene.faith.LakeScene(1f, flowers))
            .filter { it.kind == WorldTap.Kind.PAGE }.map { it.id }.toSet()
        assertEquals(flowers.map { it.id }.toSet(), tapped)
    }

    @Test fun `the map reaches every place`() {
        val places = reached(FaithMapScene(FaithPlace.FAITH)).filter { it.kind == WorldTap.Kind.FAITH_PLACE }.map { it.id }.toSet()
        assertEquals(FaithPlace.entries.map { it.name }.toSet(), places)
    }

    @Test fun `the clearing answers to its lanterns, book, light and stones`() {
        val taps = reached(PrayScene(PrayData(place = PrayPlace.ACTS, lanterns = listOf(PrayLantern("a", "Mum", false), PrayLantern("b", "Job", true)), devotional = false)))
        assertTrue(WorldTap(WorldTap.Kind.ORB) in taps)
        assertTrue(WorldTap(WorldTap.Kind.BOOK) in taps)
        assertTrue(WorldTap(WorldTap.Kind.LANTERN, "a") in taps)
        assertTrue(WorldTap(WorldTap.Kind.LANTERN, "b") in taps)
        assertEquals(4, taps.count { it.kind == WorldTap.Kind.STONE })
    }

    @Test fun `in a session, touching a lantern or stone asks for that, and nothing else is made up`() {
        val data = sessionPrayData(PrayUi(mode = PrayMode.TOGETHER, setup = PraySetup(mode = PrayMode.TOGETHER, style = PrayerStyle.ACTS, about = "", requests = listOf("Mum’s surgery"), devotional = null)))
        assertEquals(PrayPlace.ACTS, data.place)
        assertNull(data.devotional)
        assertEquals("Please pray with me now about this: Mum’s surgery", prayTapAsk(WorldTap(WorldTap.Kind.LANTERN, "0"), data))
        assertEquals("Please lead us in the confession part of our prayer now.", prayTapAsk(WorldTap(WorldTap.Kind.STONE, "1"), data))
        assertNull(prayTapAsk(WorldTap(WorldTap.Kind.PAGE), data))
    }

    private fun show(world: Boolean = true, content: @Composable () -> Unit) = rule.setContent {
        StillFrame(false) { CompositionLocalProvider(LocalWorldEnabled provides world) { content() } }
    }

    @Test fun `the card opens the existing screens and the chips move between places`() {
        val opened = mutableListOf<FaithDoor>()
        show { FaithWorld(data, { opened += it }, {}) }
        rule.onNodeWithTag("faith_open_home").performClick()
        rule.onNodeWithTag("faith_place_devotional").performScrollTo().performClick()
        rule.onNodeWithText("Rest").assertIsDisplayed()
        rule.onNodeWithTag("faith_open_devotional").performClick()
        rule.onNodeWithTag("faith_open_pray").performClick()
        rule.onNodeWithTag("world_map_button").performClick()
        rule.onNodeWithText("Your Faith world").assertIsDisplayed()
        rule.onNodeWithTag("faith_back_here").performClick()
        assertEquals(listOf(FaithDoor.HOME, FaithDoor.DEVOTIONAL, FaithDoor.PRAY), opened)
    }

    @Test fun `without a world it goes straight back`() {
        var back = 0
        show(world = false) { FaithWorld(data, {}, { back++ }) }
        rule.waitForIdle()
        assertEquals(1, back)
    }

    @Test fun `the clearing sends the same choices the plain page does`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val begun = mutableListOf<PraySetup>()
        show { PrayWorldSetup(PrayUi(available = true, requests = listOf("1" to "Mum’s surgery"), devotional = "Rest", devotionalPrayer = "Lord"), null, {}, {}) { s, _ -> begun += s } }
        rule.onNodeWithText("Take turns").performScrollTo().performClick()
        rule.onNodeWithTag("pray_tab_where").performClick()
        rule.onNodeWithText("ACTS").performClick()
        rule.onNodeWithTag("pray_tab_bring").performClick()
        rule.onNodeWithText("Mum’s surgery").performClick()
        rule.onNodeWithText("Pray from today's devotional").performScrollTo().performClick()
        rule.onNodeWithTag("pray_begin").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        val s = begun.single()
        assertEquals(PrayMode.TAKE_TURNS, s.mode)
        assertEquals(PrayerStyle.ACTS, s.style)
        assertEquals(listOf("Mum’s surgery"), s.requests)
        assertTrue(s.devotional!!.contains("Lord"))
    }
}
