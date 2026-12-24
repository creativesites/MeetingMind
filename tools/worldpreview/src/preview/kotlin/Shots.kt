package preview

import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Feeling
import com.craftflowtechnologies.meetingmind.feature.world.scene.WildFlower
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.motifsIn
import com.craftflowtechnologies.meetingmind.feature.world.scene.*
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.*
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.*
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.*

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

private fun circle(kind: CircleKind, spot: CircleSpot) = CircleSceneData(
    id = kind.name, name = "Sample", kind = kind, spot = spot,
    faces = listOf("Grace", "David", "Ruth", "Musa", "Ada", "Tendai").mapIndexed { i, n -> FaceItem("u$i", n, intArrayOf(0x6a58a8, 0x2f8f6b, 0xe0655f, 0xc9922e, 0x4f6fc0, 0x7c3a55)[i], i < 2) },
    hanging = listOf(HangItem("a", HangKind.PRAYER, lit = true), HangItem("b", HangKind.PRAISE, fresh = true), HangItem("c", HangKind.QUESTION), HangItem("d", HangKind.NOTE),
        HangItem("e", HangKind.TASK, done = true), HangItem("f", HangKind.BLOCKER, fresh = true), HangItem("g", HangKind.DECISION)),
    event = EventSign("e", "Cell group gathering", "In 4 days"), said = ChatSign("Ruth", "See you all at seven."), typing = true,
    waiting = 1, chainHours = if (kind == CircleKind.FAITH) 9 else null, done = 2, total = 5, unread = 3, me = "u4",
    lastSaid = Said("m1", "u2"), lastPost = Said("a", "u0")
)

private val message = ScreenCard("m1", "Chat", "Bring a chair if you can, we’re full tonight!", "Grace", 0x6a58a8, "5m", 3, 4)
private val post = ScreenCard("a", "Prayer request", "Mum’s operation is on Friday. Please pray for steady hands and a calm night before.", "Ruth", 0xe0655f, "2h", 0, 7)
private val slide = ScreenCard("p", "Pinned", "Psalm 27 this week. Read it slowly before Tuesday.", "Grace", 0x6a58a8, "1d", 0, 4)

private fun look(spot: CircleSpot) = CircleLook(
    screen = if (spot == CircleSpot.CHAT) message else slide, board = post, speaker = "u0", person = "u1", post = "a"
)

private fun isles(n: Int) = SeaData(
    listOf("Tuesday cell group" to CircleKind.FAITH, "Atlas launch team" to CircleKind.WORK, "BIO 201 night owls" to CircleKind.LEARNING, "The Banda family" to CircleKind.GENERAL,
        "Sunday choir" to CircleKind.FAITH, "Organic Chem 201" to CircleKind.LEARNING, "Board" to CircleKind.WORK)
        .take(n).mapIndexed { i, (name, kind) -> IsleItem("$i", name, kind, unread = if (i % 3 == 0) 4 else 0) }
)

/** The companion close up, once for each face it can pull. */
private fun zuriShots(): List<Shot> {
    fun shot(name: String, set: (WorldController) -> Unit) = Shot("zuri-$name", GardenScene(GardenData(plants)), height = 780, cardShare = 0f, then = { w ->
        val c = w.stage.companion
        w.stage.camera.closer(c.x, c.z, 4.2f)
        repeat(120) { w.advance(1f / 30); w.frame() }
        set(w)
        repeat(3) { w.advance(1f / 30); w.frame() }
    })
    return Feeling.entries.map { f -> shot(f.name.lowercase()) { it.stage.companion.feel(f, 3f) } } + listOf(
        shot("talk") { it.stage.companion.talkFor = 2f },
        shot("tea") { it.stage.companion.cup = true },
        shot("umbrella") { it.stage.companion.prop = Prop.UMBRELLA },
        shot("held") { w -> w.stage.companion.lift(); w.stage.companion.carry(w.stage.companion.x, .9f, w.stage.companion.z, .2f) }
    )
}

private fun toyShots(): List<Shot> = listOf(
    Shot("toy-seeds", SeedsScene(SeedsData()), then = { w ->
        w.act("toss"); repeat(14) { w.advance(1f / 30); w.frame() }
    }),
    Shot("toy-shake", KeepsakesScene(KeepsakesData(listOf(CapsuleItem("a", "To me in spring", true)))), then = { w ->
        val (x, y) = w.stage.camera.project(v(.05f, .45f, 1.55f), 780f, 1560f)!!
        w.grab(x, y)
        for (i in 1..9) { w.drag(if (i % 2 == 0) 40f else -40f, 0f); w.advance(1f / 30); w.frame() }
    }),
    Shot("toy-fetch", PrivacyScene(PrivacyData()), then = { w ->
        w.act("throw"); repeat(22) { w.advance(1f / 30); w.frame() }
    }),
    Shot("toy-stars", SkyScene(SkyData(listOf(ThemeStars("rest", 4))), true), then = { w ->
        repeat(60) { w.advance(1f / 30); w.frame() }
        w.act("draw"); repeat(5) { w.act("star") }
        repeat(60) { w.advance(1f / 30); w.frame() }
    }),
    Shot("toy-leaf", JournalGladeScene(GladeData(listOf(3, 2, 0, 1, 3), listOf(GladeLine("The long way home was worth it.", "Tue 3 Mar")))), then = { w ->
        w.act("shake"); repeat(18) { w.advance(1f / 30); w.frame() }
    }),
    Shot("toy-pour", GardenScene(GardenData(plants, wild = List(18) { WildFlower(-2.4f + it % 6 * .95f, 2.2f + it / 6 * .6f, it) })), then = { w ->
        w.act("pour")
        w.grab(420f, 1000f)
        for (i in 1..12) { w.drag(i * 12f, 0f); w.advance(1f / 30); w.frame() }
    }),
    Shot("toy-hold", PracticesScene(PracticesData(plants.mapIndexed { i, p -> p.copy(tendedToday = false, resting = false, keptThisWeek = i + 1) })), then = { w ->
        val (x, y) = w.stage.camera.project(v(1.15f, .45f, -1.15f), 780f, 1560f)!!
        w.press(x, y)
        repeat(20) { w.advance(1f / 30); w.frame() }
    }),
    Shot("toy-koi", GardenScene(GardenData(plants)), then = { w ->
        val (x, y) = w.stage.camera.project(v(1.75f, .05f, 1.35f), 780f, 1560f)!!
        w.tap(x, y)
        repeat(45) { w.advance(1f / 30); w.frame() }
    })
)

fun allShots(): List<Shot> = shots() + toyShots() + zuriShots() + workShots()

private fun circleShots(): List<Shot> = CircleKind.entries.flatMap { kind ->
    CircleSpot.entries.map { spot -> Shot("circle-${kind.name.lowercase()}-${spot.name.lowercase()}", CircleScene(circle(kind, spot), look(spot)), cardShare = .36f, frames = 150) }
} + listOf(
    Shot("circle-faith-night", CircleScene(circle(CircleKind.FAITH, CircleSpot.HOME)), minute = 22 * 60, cardShare = .52f, frames = 150),
    Shot("circle-screen", CircleScene(circle(CircleKind.FAITH, CircleSpot.HOME), look(CircleSpot.HOME).copy(atScreen = true)), cardShare = .36f, frames = 150),
    Shot("circle-window-chat", CircleScene(circle(CircleKind.GENERAL, CircleSpot.CHAT), look(CircleSpot.CHAT).copy(window = true)), cardShare = 0f, frames = 150),
    Shot("circle-window-home", CircleScene(circle(CircleKind.FAITH, CircleSpot.HOME), look(CircleSpot.HOME).copy(window = true)), cardShare = 0f, frames = 150),
    Shot("circle-reading", CircleScene(circle(CircleKind.FAITH, CircleSpot.UPDATES), look(CircleSpot.UPDATES).copy(window = true, reader = "u2")), cardShare = 0f, frames = 150),
    Shot("circle-letter", CircleScene(circle(CircleKind.GENERAL, CircleSpot.CHAT), look(CircleSpot.CHAT)), cardShare = .36f, frames = 150, then = { w ->
        w.show(CircleScene(circle(CircleKind.GENERAL, CircleSpot.CHAT).copy(lastSaid = Said("m2", "u0")), look(CircleSpot.CHAT)))
        repeat(30) { w.advance(1f / 30); w.frame() }
    }),
    Shot("circle-walk-in", CircleScene(circle(CircleKind.FAITH, CircleSpot.PEOPLE), look(CircleSpot.PEOPLE)), cardShare = .36f, frames = 150, then = { w ->
        val d = circle(CircleKind.FAITH, CircleSpot.PEOPLE)
        w.show(CircleScene(d.copy(faces = d.faces + FaceItem("new", "Kay", 0x3f8fa8)), look(CircleSpot.PEOPLE)))
        repeat(40) { w.advance(1f / 30); w.frame() }
    }),
    Shot("circles-sea-chosen", SeaScene(isles(4).copy(selected = 1)), cardShare = .3f),
    Shot("circles-sea", SeaScene(isles(4)), cardShare = .3f), Shot("circles-sea-full", SeaScene(isles(7)), cardShare = .52f)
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
    Shot("garden-paper", GardenScene(GardenData(plants, paperWaiting = true), answeredToday = true), minute = 19 * 60),
    Shot("garden-rain", GardenScene(GardenData(plants)), then = { w -> w.act("weather:rain"); repeat(90) { w.advance(1f / 30); w.frame() } }),
    Shot("garden-tea-pour", GardenScene(GardenData(plants)), then = { w -> w.act("tea-pour"); repeat(20) { w.advance(1f / 30); w.frame() } }),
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
) + faithShots() + circleShots()
