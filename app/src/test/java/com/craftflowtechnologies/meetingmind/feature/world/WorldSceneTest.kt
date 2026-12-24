package com.craftflowtechnologies.meetingmind.feature.world

import com.craftflowtechnologies.meetingmind.feature.world.scene.starsFromText
import com.craftflowtechnologies.meetingmind.feature.world.ui.gladeData
import java.time.LocalDate
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalEntry
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.motifsIn
import com.craftflowtechnologies.meetingmind.feature.world.scene.BookItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.CapsuleVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.PracticeVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.WriteVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.CapsuleItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.GardenData
import com.craftflowtechnologies.meetingmind.feature.world.scene.JournalData
import com.craftflowtechnologies.meetingmind.feature.world.scene.JournalView
import com.craftflowtechnologies.meetingmind.feature.world.scene.KeepsakesData
import com.craftflowtechnologies.meetingmind.feature.world.scene.MapData
import com.craftflowtechnologies.meetingmind.feature.world.scene.MapScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.PageItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.PageVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.ParagraphVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlantItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.PracticesData
import com.craftflowtechnologies.meetingmind.feature.world.scene.PrivacyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.SeedItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.SeedVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.SeedsData
import com.craftflowtechnologies.meetingmind.feature.world.scene.SkyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.ThemeStars
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.wildFromText
import com.craftflowtechnologies.meetingmind.feature.world.scene.wildToText
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.BookScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.DaysScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.InsideScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.PageScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.PhotosScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.ShelfScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.GardenScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.JournalGladeScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.KeepsakesScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.PracticesScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.PrivacyScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.SeedsScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.SkyScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The scenes are plain Kotlin, so what a tap reaches is checked on the JVM: each is laid out on a
 * phone-sized view and tapped all over, as a finger would.
 */
class WorldSceneTest {
    private val plants = listOf(
        PlantItem("run", "Morning walk", .6f, tendedToday = true, bloomed = false, resting = false),
        PlantItem("read", "Read", 1.2f, tendedToday = false, bloomed = true, resting = false)
    )
    private val page = PageItem("p1", "2026-12-20", "Sun 20 Dec", "Rain and tea", "It rained. I made tea and read a book by the window.", 2)
    private val older = PageItem("p2", "2026-12-18", "Fri 18 Dec", "", "A walk to the market.", 3, photos = listOf("/nowhere.jpg"))
    private val sealed = PageItem("p3", "2026-12-10", "Thu 10 Dec", "", "", null, sealed = true)

    private fun journal(view: JournalView, pages: List<PageItem> = listOf(page, older, sealed)) = JournalData(
        view, "Tariro", pages, 0, "2026-12", "2026-12-23",
        listOf(BookItem("year:2026", "2026", pages.size, 0), BookItem("book:trip", "A trip", 0, 1))
    )

    private fun world(scene: WorldScene, cardShare: Float = .3f): WorldController {
        val world = WorldController()
        world.resize(780, 1560, 2f)
        world.cardShare = cardShare
        world.show(scene, arriving = false)
        repeat(90) { world.advance(1f / 30); world.frame() }
        return world
    }

    /** Every tap the screen can produce, from a finger tried every few points. */
    private fun taps(scene: WorldScene): Set<WorldTap> {
        val world = world(scene)
        val found = linkedSetOf<WorldTap>()
        world.onTap = { found += it }
        var y = 0f
        while (y < 1560f) {
            var x = 0f
            while (x < 780f) { world.tap(x, y); x += 20f }
            y += 20f
        }
        return found
    }

    private fun Set<WorldTap>.ids(kind: WorldTap.Kind) = filter { it.kind == kind }.map { it.id }.toSet()

    @Test fun `every plant in the garden can be reached, and the day's question`() {
        val found = taps(GardenScene(GardenData(plants, lights = 3, ideas = 2)))
        assertEquals(setOf("run", "read"), found.ids(WorldTap.Kind.PLANT))
        assertTrue(found.any { it.kind == WorldTap.Kind.QUESTION })
    }

    @Test fun `an empty garden offers a first plant and invents none`() {
        val found = taps(GardenScene(GardenData(emptyList(), lights = 0, ideas = 0)))
        assertTrue(found.any { it.kind == WorldTap.Kind.NEW_PLANT })
        assertTrue(found.none { it.kind == WorldTap.Kind.PLANT })
    }

    @Test fun `practices and seeds hand back their own ids`() {
        assertEquals(setOf("run", "read"), taps(PracticesScene(PracticesData(plants, null))).ids(WorldTap.Kind.PRACTICE))
        val seeds = taps(SeedsScene(SeedsData(listOf(SeedItem("s1", "Bakery", 2), SeedItem("s2", "Podcast", 0)), null)))
        assertEquals(setOf("s1", "s2"), seeds.ids(WorldTap.Kind.SEED))
    }

    @Test fun `a capsule and the gate can be tapped`() {
        val capsules = taps(KeepsakesScene(KeepsakesData(listOf(CapsuleItem("c1", "Sealed", false), CapsuleItem("c2", "To me", true)))))
        assertTrue(capsules.ids(WorldTap.Kind.CAPSULE).containsAll(setOf("c1", "c2")))
        assertTrue(taps(PrivacyScene(PrivacyData(lockOn = true, shieldOn = false))).any { it.kind == WorldTap.Kind.GATE })
    }

    @Test fun `looking up, each theme's stars pick that theme`() {
        val themes = listOf(ThemeStars("work", 4), ThemeStars("home", 3))
        val found = taps(SkyScene(SkyData(themes, answeredToday = false), lookingUp = true))
        assertEquals(setOf("0", "1"), found.ids(WorldTap.Kind.STAR))
    }

    @Test fun `the book opens its page, the meadow its days, the shelf its books`() {
        assertEquals(setOf("p1"), taps(BookScene(journal(JournalView.BOOK))).ids(WorldTap.Kind.PAGE))
        assertTrue(taps(DaysScene(journal(JournalView.DAYS))).ids(WorldTap.Kind.DAY).containsAll(setOf("2026-12-20", "2026-12-18")))
        assertEquals(setOf("year:2026", "book:trip"), taps(ShelfScene(journal(JournalView.SHELF))).ids(WorldTap.Kind.SPINE))
        assertTrue(taps(PhotosScene(journal(JournalView.PHOTOS))).ids(WorldTap.Kind.PAGE).contains("p2"))
        assertTrue(taps(JournalGladeScene()).any { it.kind == WorldTap.Kind.BOOK })
    }

    @Test fun `every place on the map can be tapped`() {
        assertEquals(PlaceId.entries.map { it.name }.toSet(), taps(MapScene(MapData(PlaceId.GARDEN))).ids(WorldTap.Kind.PLACE))
    }

    @Test fun `a sideways swipe turns the book's pages`() {
        val world = world(BookScene(journal(JournalView.BOOK)))
        val found = mutableListOf<WorldTap.Kind>()
        world.onTap = { found += it.kind }
        world.drag(-200f, 0f); world.release()
        world.drag(200f, 0f); world.release()
        assertEquals(listOf(WorldTap.Kind.OLDER, WorldTap.Kind.NEWER), found)
    }

    @Test fun `a sealed page stands nothing up`() {
        assertTrue(PageScene.motifsOf(sealed.copy(text = "rain and tea and a book")).isEmpty())
        assertTrue(PageScene.motifsOf(page).isNotEmpty())
    }

    @Test fun `every scene draws with nothing at all, and small scenes draw too`() {
        val empty = listOf(
            GardenScene(GardenData(emptyList(), 0, 0)), SeedsScene(SeedsData(emptyList(), null)),
            PracticesScene(PracticesData(emptyList(), null)),
            SkyScene(SkyData(emptyList(), false)), SkyScene(SkyData(emptyList(), false), true),
            KeepsakesScene(KeepsakesData(emptyList())), PrivacyScene(PrivacyData(false, false)), JournalGladeScene(),
            BookScene(journal(JournalView.BOOK, emptyList())), InsideScene(journal(JournalView.INSIDE, emptyList())),
            DaysScene(journal(JournalView.DAYS, emptyList())), PhotosScene(journal(JournalView.PHOTOS, emptyList())),
            ShelfScene(journal(JournalView.SHELF, emptyList()))
        )
        val small = listOf(
            PageVignette(page), PageVignette(sealed), SeedVignette("s1", "Bakery", 1),
            WriteVignette(emptyList(), null), WriteVignette(motifsIn("Tea in the rain."), DayTime.DUSK),
            PracticeVignette(plants[0], "3 of 10 days kept"), CapsuleVignette("c2"),
            ParagraphVignette(ParagraphVignette.choose(listOf("We had tea in the rain.", "Then work.")).getValue(0), "p1-0", PageScene.skyOf(page))
        )
        (empty + small).forEach { assertTrue(it.key, world(it).frame().cmds.isNotEmpty()) }
    }

    @Test
    fun `the companion can be picked up and put down`() {
        val w = world(GardenScene(GardenData(plants)))
        val c = w.stage.companion
        val (x, y) = w.stage.camera.project(v(c.x, c.y + .55f * .95f, c.z), 780f, 1560f)!!
        w.grab(x, y)
        assertTrue(c.held)
        w.drag(0f, -260f)
        w.advance(1f / 30)
        assertTrue("lifted off the ground", c.y > .4f)
        w.release()
        repeat(90) { w.advance(1f / 30); w.frame() }
        assertFalse(c.held)
        assertFalse(c.falling)
        assertEquals(GardenScene(GardenData()).ground!!.height(c.x, c.z), c.y, .05f)
    }

    @Test
    fun `a drag that starts elsewhere looks around and leaves the companion alone`() {
        val w = world(GardenScene(GardenData(plants)))
        w.grab(30f, 200f)
        w.drag(200f, 0f)
        w.release()
        assertFalse(w.stage.companion.held)
    }

    @Test
    fun `holding a bed tends it once, and the hold is not also a tap`() {
        val w = world(PracticesScene(PracticesData(plants.map { it.copy(bloomed = false) })))
        val found = mutableListOf<WorldTap>()
        w.onTap = { found += it }
        val (x, y) = w.stage.camera.project(v(1.15f, .45f, -1.35f + .2f), 780f, 1560f)!!
        w.press(x, y)
        repeat(60) { w.advance(1f / 30); w.frame() }
        w.unpress()
        w.tap(x, y)
        assertEquals(listOf(WorldTap(WorldTap.Kind.TEND, "read")), found)
    }

    @Test
    fun `a short press on a bed stays a tap`() {
        val w = world(PracticesScene(PracticesData(plants.map { it.copy(bloomed = false) })))
        val found = mutableListOf<WorldTap>()
        w.onTap = { found += it }
        val (x, y) = w.stage.camera.project(v(1.15f, .45f, -1.35f + .2f), 780f, 1560f)!!
        w.press(x, y)
        repeat(3) { w.advance(1f / 30); w.frame() }
        w.unpress()
        w.tap(x, y)
        assertEquals(listOf(WorldTap(WorldTap.Kind.PRACTICE, "read")), found)
    }

    @Test
    fun `watering grows flowers that are reported to be kept`() {
        val w = world(GardenScene(GardenData(plants)))
        val found = mutableListOf<WorldTap>()
        w.onTap = { found += it }
        w.act("pour")
        w.grab(200f, 1150f)
        for (i in 1..30) { w.drag(i * 14f, (i % 3) * 30f); w.advance(1f / 30); w.frame() }
        w.release()
        val kept = wildFromText(found.last { it.kind == WorldTap.Kind.WILD }.id)
        assertTrue("some flowers came up", kept.isNotEmpty())
        assertEquals(kept, wildFromText(wildToText(kept)))
    }

    @Test
    fun `a sealed page gives the glade no lantern and no leaf`() {
        val today = LocalDate.of(2026, 3, 1)
        val sealed = JournalEntry("a", today.minusDays(1), 1L, "Secret", listOf("Nobody should read this line yet at all."), sealedUntil = today.plusDays(30))
        val quiet = JournalEntry("c", today.minusDays(2), 1L, "Hard", listOf("Please do not bring this one back to me."), noResurface = true)
        val open = JournalEntry("b", today, 2L, "Walk", listOf("The long way home was worth every step today."))
        val glade = gladeData(listOf(open, sealed, quiet), today)
        assertEquals(2, glade.moods.size)
        assertEquals(listOf("The long way home was worth every step today."), glade.lines.map { it.text })
    }

    @Test
    fun `tossing a seed, throwing the ball and drawing stars all finish`() {
        world(SeedsScene(SeedsData())).let { w ->
            w.act("toss")
            repeat(90) { w.advance(1f / 30); w.frame() }
        }
        world(PrivacyScene(PrivacyData())).let { w ->
            w.act("throw")
            repeat(300) { w.advance(1f / 30); w.frame() }
        }
        world(SkyScene(SkyData(), true)).let { w ->
            val found = mutableListOf<WorldTap>()
            w.onTap = { found += it }
            w.act("draw")
            repeat(4) { w.act("star"); w.advance(1f / 30); w.frame() }
            w.act("draw-done")
            val stars = starsFromText(found.last { it.kind == WorldTap.Kind.OWN_STARS }.id)
            assertEquals(4, stars.size)
        }
    }
}
