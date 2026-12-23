package preview

import com.craftflowtechnologies.meetingmind.feature.world.kit.motifsIn
import com.craftflowtechnologies.meetingmind.feature.world.scene.*
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.*
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.*

class Shot(
    val name: String,
    val scene: WorldScene,
    val minute: Int = 11 * 60,
    val cardShare: Float = .3f,
    val frames: Int = 90,
    /** The view's height in pixels, for scenes that sit in part of a page. */
    val height: Int = 1560,
    val then: (WorldController) -> Unit = {}
)

private val plants = listOf(
    PlantItem("walk", "Lunch walk", 1.1f, tendedToday = true),
    PlantItem("read", "Read one page", .6f, tendedToday = false),
    PlantItem("stretch", "Evening stretch", .25f, tendedToday = false, resting = true),
    PlantItem("hour", "Protect the first hour", 1.4f, tendedToday = true, bloomed = true)
)

private val ideas = listOf(
    SeedItem("walk", "A walking meeting on Fridays", 4),
    SeedItem("bake", "Teach my niece to bake", 1),
    SeedItem("letter", "A tiny newsletter", 6),
    SeedItem("bike", "Fix the bike", 0)
)

private val themes = listOf(ThemeStars("Inbox", 5), ThemeStars("Mornings", 3), ThemeStars("Walking", 4))

private const val PHOTO = "../../docs-preview-none.png"

private val pages = listOf(
    PageItem("a", "2026-12-22", "Tue 22 Dec", "Rain on the walk home", "It rained all the way home. I made tea and read by the window while the dog slept. Tomorrow I will walk by the river.", 2, photos = listOf("../../app/src/main/res/mipmap-xxxhdpi/ic_launcher.png")),
    PageItem("b", "2026-12-20", "Sun 20 Dec", "Market morning", "Went to the market with Dad. Bought tomatoes and a cake. The morning sun was warm.", 3),
    PageItem("c", "2026-12-15", "Tue 15 Dec", "Too many meetings", "Work ran late. So many emails. I was tired by night.", 1),
    PageItem("d", "2026-12-09", "Wed 9 Dec", "A year from now", "Secret words that must never show.", 2, sealed = true),
    PageItem("e", "2026-12-03", "Thu 3 Dec", "The hills", "We hiked the hills and lit a fire.", 0)
)

private fun journal(view: JournalView) = JournalData(
    view = view, owner = "Ada", pages = pages, month = "2026-12", today = "2026-12-23",
    books = listOf(BookItem("2025", "2025", 120, 1), BookItem("2026", "2026", 58, 0), BookItem("garden", "Garden notes", 9, 2), BookItem("travel", "Travel", 14, 4))
)

/** Made-up data, only for looking at the scenes. */
fun shots(): List<Shot> = listOf(
    Shot("garden", GardenScene(GardenData(plants, lights = 3, ideas = 2))),
    Shot("garden-empty-night", GardenScene(GardenData()), minute = 22 * 60),
    Shot("seeds", SeedsScene(SeedsData(ideas)), frames = 150),
    Shot("seeds-chosen", SeedsScene(SeedsData(ideas, "bike")), frames = 150),
    Shot("practices", PracticesScene(PracticesData(plants)), frames = 150),
    Shot("sky", SkyScene(SkyData(themes, answeredToday = true)), frames = 150),
    Shot("sky-up", SkyScene(SkyData(themes, answeredToday = true), lookingUp = true), frames = 200, cardShare = .34f),
    Shot("keepsakes", KeepsakesScene(KeepsakesData(listOf(CapsuleItem("a", "To me, a year on", false), CapsuleItem("b", "Birthday", true)))), frames = 150),
    Shot("privacy", PrivacyScene(PrivacyData(lockOn = false)), frames = 150),
    Shot("privacy-locked", PrivacyScene(PrivacyData(lockOn = true)), frames = 150),
    Shot("map", MapScene(MapData(PlaceId.GARDEN)), cardShare = .16f, frames = 90),
    Shot("vignette-page", PageVignette(pages[0]), cardShare = 0f, height = 440),
    Shot("vignette-para", ParagraphVignette(ParagraphVignette.choose(listOf("We went to the market with Dad.", "Then home for tea."))[0]!!, "x", com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime.DAY), cardShare = 0f, height = 360),
    Shot("vignette-seed", SeedVignette("s", "A tiny newsletter", 3, "Send it on Sunday with a photo and music."), cardShare = 0f, height = 520),
    Shot("vignette-write-empty", WriteVignette(emptyList(), null), cardShare = 0f, height = 340),
    Shot("vignette-write", WriteVignette(motifsIn("It rained, so we had tea and I read my book by the window."), null), cardShare = 0f, height = 340),
    Shot("vignette-practice", PracticeVignette(PlantItem("walk", "Morning walk", .9f, false), "7 of 10 days kept"), cardShare = 0f, height = 360),
    Shot("vignette-capsule", CapsuleVignette("c"), cardShare = 0f, height = 360),
    Shot("read-day", ReadScene(ReadScene.motifsOf("We walked to the river under the big tree, then tea."), com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime.DAY, ledge = .7f), cardShare = 0f, frames = 150),
    Shot("read-night", ReadScene(ReadScene.motifsOf("Tonight it rained while I read my book."), com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime.NIGHT, ledge = .7f), cardShare = 0f, frames = 150),
    Shot("journal-glade", JournalGladeScene(), frames = 150),
    Shot("book", BookScene(journal(JournalView.BOOK)), frames = 150),
    Shot("book-sealed", BookScene(journal(JournalView.BOOK).copy(index = 3)), frames = 150),
    Shot("book-turn", BookScene(journal(JournalView.BOOK)), frames = 150, then = { w ->
        w.show(BookScene(journal(JournalView.BOOK).copy(index = 1)))
        repeat(10) { w.advance(1f / 30); w.frame() }
    }),
    Shot("inside", InsideScene(journal(JournalView.INSIDE)), frames = 150),
    Shot("days", DaysScene(journal(JournalView.DAYS)), frames = 120),
    Shot("photos", PhotosScene(journal(JournalView.PHOTOS)), frames = 120),
    Shot("shelf", ShelfScene(journal(JournalView.SHELF)), frames = 120)
)
