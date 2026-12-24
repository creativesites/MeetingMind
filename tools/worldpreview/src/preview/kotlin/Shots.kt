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
private val faith = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithWorldData(
    verse = "Philippians 4:6-7", reading = "John 3:16", devotional = "Rest in the middle of the work",
    week = listOf(true, false, true, true, false, true, false),
    requests = listOf("Wisdom about the new job", "Mum’s surgery on Friday", "Rest and sleep", "My brother’s interview"),
    answered = 3, plan = "Gospel of John", planPercent = 40
)

private fun faithShots(): List<Shot> = run {
    val lanterns = faith.requests.mapIndexed { i, t -> com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayLantern("$i", t, i < 2) }
    val f = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayData(lanterns = lanterns, devotional = true)
    val places = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithPlace.entries.map {
        Shot("faith_${it.name.lowercase()}", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.faithScene(it, faith))
    }
    val pray = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayPlace.entries.map {
        Shot("faith_pray_${it.name.lowercase()}", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayScene(f.copy(place = it)), cardShare = .42f)
    }
    val levels = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayLevels().apply { companion = .8f }
    val windows = listOf("Abide in me", "He was in the boat", "Good soil", "The narrow gate", "New every morning", "Faith that holds", "The potter's house", "Come and see")
        .mapIndexed { i, t -> com.craftflowtechnologies.meetingmind.feature.world.scene.faith.ChurchWindow("$i", t, i * 37 + 3, listOf(0xd9a52b to .2f, 0x7b74d8 to .1f, 0x2f8f6b to .1f, 0x5b54a0 to .5f, 0x7b74d8 to .1f)) }
    val trail = (0 until 9).map { com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TrailDay(it + 4, "John ${it + 5}", it < 2, it == 2) }
    val stops = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.WalkStop.entries.toList()
    fun tags(vararg t: String) = t.map { com.craftflowtechnologies.meetingmind.feature.world.scene.faith.Tag(it, it) }
    val garden = (0 until 9).map { com.craftflowtechnologies.meetingmind.feature.world.scene.faith.Flower("$it", it % 4 == 1) }
    places + pray + Shot("faith_lake_night", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.LakeScene(.12f, garden, 3), cardShare = .4f) + Shot("faith_lake_dawn", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.LakeScene(1f, garden), cardShare = .4f, frames = 240) +
        Shot("faith_oak", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.OakScene(6, "Testimony"), cardShare = .4f) + Shot("faith_study", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TagScene("faith_study", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TagStand.TREE, tags("Guided", "SOAP", "Verse by verse", "Journal"), "study"), cardShare = .3f) +
        Shot("faith_make", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TagScene("faith_make", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TagStand.LINE, tags("Verse card", "Testimony", "Prayer request", "Journal"), "make"), cardShare = .28f) + Shot("faith_walk", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.WalkScene(stops, 0), cardShare = .48f) +
        Shot("faith_walk_prayer", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.WalkScene(stops, 3), cardShare = .48f) + Shot("faith_trail", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TrailScene(trail, "The Gospels in 30 days"), cardShare = .32f) + Shot("faith_church", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.ChurchScene(windows), cardShare = .3f) +
        Shot("faith_church_empty", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.ChurchScene(emptyList()), cardShare = .3f) + Shot("faith_map", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithMapScene(com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithPlace.PRAYER), cardShare = .2f) +
        Shot("faith_pray_speaking", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayScene(f.copy(light = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayLight.SPEAKING), levels), cardShare = .45f) +
        Shot("faith_pray_ended", com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayScene(f.copy(light = com.craftflowtechnologies.meetingmind.feature.world.scene.faith.PrayLight.ENDED)), cardShare = .4f, frames = 200)
}

fun shots(): List<Shot> = listOf(
    Shot("garden", GardenScene(GardenData(plants, lights = 3, ideas = 2))),
    Shot("garden-empty-night", GardenScene(GardenData()), minute = 22 * 60),
    Shot("seeds", SeedsScene(SeedsData(ideas)), frames = 150),
    Shot("seeds-chosen", SeedsScene(SeedsData(ideas, "bike")), frames = 150),
    Shot("practices", PracticesScene(PracticesData(plants)), frames = 150),
    Shot("rituals", RitualsScene(RitualsData(listOf(RitualItem("am", "Morning pages", true), RitualItem("pm", "Evening wind down", false), RitualItem("walk", "Walk and think", true)))), frames = 150),
    Shot("journeys", JourneysScene(JourneyData("m", "Seven quieter mornings", 3, 7)), frames = 200),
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
    Shot("vignette-journey", JourneyVignette(JourneyData("7", "Seven calm days", 4, 7)), cardShare = 0f, height = 340),
    Shot("vignette-capsule", CapsuleVignette("c"), cardShare = 0f, height = 360),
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
) + faithShots()
