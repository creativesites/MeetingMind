package com.craftflowtechnologies.meetingmind.feature.world.scene

/*
 * The data contract (design/playable-world/SPEC.md §6). Each scene reads one of these and nothing
 * else. feature/world/ui builds them from the app's view models.
 */

/** The seven places of Personal, in the map's order. */
enum class PlaceId(val title: String, val line: String) {
    GARDEN("Garden", "grow a little every day"),
    JOURNAL("Journal", "a page under the big tree"),
    SEEDS("Seeds", "ideas, left to grow"),
    PRACTICES("Practices", "little by little"),
    SKY("Sky", "stand still and look up"),
    KEEPSAKES("Keepsakes", "sealed until their day"),
    PRIVACY("Privacy", "yours alone")
}

/** A practice as a growing thing. [grown] runs from 0 (just planted) to 1.5 (lush). */
data class PlantItem(val id: String, val title: String, val grown: Float, val tendedToday: Boolean, val bloomed: Boolean = false, val resting: Boolean = false, val keptThisWeek: Int = 0)

data class GardenData(
    val plants: List<PlantItem> = emptyList(), val lights: Int = 0, val ideas: Int = 0, val wild: List<WildFlower> = emptyList(),
    /** This week's paper lies rolled on the tea table, not yet read. */
    val paperWaiting: Boolean = false
)

data class PracticesData(val practices: List<PlantItem> = emptyList(), val selectedId: String? = null)

data class SeedItem(val id: String, val title: String, val waters: Int = 0)

data class SeedsData(val seeds: List<SeedItem> = emptyList(), val selectedId: String? = null)

data class ThemeStars(val name: String, val count: Int)

data class SkyData(
    val themes: List<ThemeStars> = emptyList(), val answeredToday: Boolean = false, val selected: Int = -1,
    /** The constellation the person drew: stars as (azimuth, elevation), in the order placed. */
    val own: List<Pair<Float, Float>> = emptyList()
)

data class CapsuleItem(val id: String, val label: String, val ready: Boolean)

data class KeepsakesData(val capsules: List<CapsuleItem> = emptyList())

data class PrivacyData(val lockOn: Boolean = false, val shieldOn: Boolean = false)

/**
 * What hangs in the journal glade: the mood of recent pages (0 heavy to 3 light, null if not
 * circled), and lines the person kept. Sealed pages give neither.
 */
data class GladeData(val moods: List<Int?> = emptyList(), val lines: List<GladeLine> = emptyList())

data class GladeLine(val text: String, val dateLabel: String)

/** A journal page as the world shows it. [mood] is 0 heavy, 1 tired, 2 okay, 3 light; null if not circled. */
data class PageItem(
    val id: String,
    /** yyyy-mm-dd */
    val date: String,
    val dateLabel: String,
    val title: String,
    val text: String,
    val mood: Int? = null,
    val sealed: Boolean = false,
    /** Photo and doodle files on the page. */
    val photos: List<String> = emptyList()
)

data class BookItem(val id: String, val name: String, val pages: Int, val cover: Int)

enum class JournalView { BOOK, INSIDE, DAYS, PHOTOS, SHELF }

data class JournalData(
    val view: JournalView = JournalView.BOOK,
    val owner: String = "",
    /** Newest first. */
    val pages: List<PageItem> = emptyList(),
    val index: Int = 0,
    /** yyyy-mm of the month the meadow shows, and today as yyyy-mm-dd. */
    val month: String = "",
    val today: String = "",
    val books: List<BookItem> = emptyList(),
    /** The open book's cover, 0 to 4. */
    val cover: Int = 0
) {
    val page: PageItem? get() = pages.getOrNull(index.coerceIn(0, maxOf(0, pages.size - 1)))
}

/** What a tap in the world means. `ui` turns it into navigation or a view model call. */
data class WorldTap(val kind: Kind, val id: String = "") {
    enum class Kind {
        /** Go to the place named by [id] (a [PlaceId] name). */
        PLACE,
        /** The tea table, and the rolled paper on it. */
        TEA, PAPER,
        PLANT, NEW_PLANT, PRACTICE, SEED, NEW_SEED, STAR, CAPSULE, GATE,
        QUESTION, BOOK, PAGE, DAY, SPINE, NEWER, OLDER, MOTIF,
        /** Faith: go to a place, open one of the app's screens, and the prayer clearing's things. */
        FAITH_PLACE, OPEN, LANTERN, STONE, ORB,
        /** Circles: an island on the sea, a post, a member, an event, or one of a circle's places. */
        CIRCLE, POST, FACE, EVENT, SPOT, SCREEN,
        /** A long drag down on a place: tip the view up into the sky. */
        LOOK_UP,
        /** A practice held until it was tended. */
        TEND,
        /** The person's own constellation, in [WorldTap.id] (see [starsToText]). */
        OWN_STARS,
        /** The wild flowers as they now stand, in [WorldTap.id] (see [wildToText]). */
        WILD,
        /** A sermon's window in the church. */
        WINDOW
    }
}

/** The whole world from above. [here] is where the person last was. */
data class MapData(val here: PlaceId = PlaceId.GARDEN)
