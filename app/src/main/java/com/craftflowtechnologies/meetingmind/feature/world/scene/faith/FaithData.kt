package com.craftflowtechnologies.meetingmind.feature.world.scene.faith

/* What the Faith world reads (design/playable-world/SPEC.md §6). Built from the app's view models; empty stays empty. */

/** The eight places of Faith, in the map's order. [at] is where each sits on the island. */
enum class FaithPlace(val title: String, val line: String) {
    FAITH("Faith", "where today begins"),
    BIBLE("Bible", "read, and stay a while"),
    DEVOTIONAL("Devotional", "bread for today"),
    PRAYER("Prayer", "the ones you carry"),
    PLANS("Plans", "one day at a time"),
    REMEMBRANCE("Remembrance", "what God has done"),
    SERMON("Sermon", "hear it, keep it"),
    CIRCLES("Circles", "pray, study and share")
}

/** Where a tap leads out of the world: one of the screens the app already has. */
enum class FaithDoor { HOME, BIBLE, DEVOTIONAL, PRAY, PRAYER_LIST, PLANS, REMEMBRANCE, SERMON, CIRCLES, SERMONS, JOURNAL, SETTINGS, STILL, VERSE, STUDY, MAKE, WAYS, GARDEN, WRITE, LOOK_BACK, REMINDERS }

data class FaithWorldData(
    val verse: String? = null,
    val reading: String? = null,
    val devotional: String? = null,
    /** The last seven days, oldest first: true where something was kept. */
    val week: List<Boolean> = emptyList(),
    /** Open prayer requests, newest first. */
    val requests: List<String> = emptyList(),
    val answered: Int = 0,
    val plan: String? = null,
    /** 0 to 100. */
    val planPercent: Int = 0
)

/** How the person asked to pray; the look of the clearing follows [PrayPlace], the behaviour [PrayTurns]. */
enum class PrayPlace { FIRE, ACTS, PSALMS, LITURGICAL, QUIET }

enum class PrayTurns { TOGETHER, FOR_ME, TAKE_TURNS, ONE_AT_A_TIME, LISTEN }

/** Who has the floor, as the light shows it. */
enum class PrayLight(val core: Int, val ring: Int) {
    READY(0xf6d365, 0xff9f4a),
    CONNECTING(0x7b74d8, 0x9d8cf0),
    LISTENING(0x5fd6e8, 0x8eeaf7),
    SPEAKING(0xffd86a, 0xff8f5a),
    THINKING(0xb79cff, 0x7b74d8),
    PAUSED(0x8a93a8, 0x5a6280),
    ENDED(0xffe29a, 0xc9a2ff)
}

data class PrayLantern(val id: String, val title: String, val brought: Boolean)

data class PrayData(
    val place: PrayPlace = PrayPlace.FIRE,
    val turns: PrayTurns = PrayTurns.TOGETHER,
    val light: PrayLight = PrayLight.READY,
    val lanterns: List<PrayLantern> = emptyList(),
    /** Null when there is no devotional today. */
    val devotional: Boolean? = null,
    val heart: String = "",
    /** How far the morning has come behind the clearing, 0 to 1. */
    val dawn: Float = 0f
)

/** How loud each side is right now, 0 to 1. Set from the live session; read every frame. */
class PrayLevels {
    @Volatile var companion = 0f
    @Volatile var you = 0f
}
