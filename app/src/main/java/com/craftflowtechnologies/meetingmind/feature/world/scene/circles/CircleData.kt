package com.craftflowtechnologies.meetingmind.feature.world.scene.circles

/*
 * The data contract for Circles' worlds (design/playable-world/SPEC.md §6). A scene reads this and
 * nothing else. feature/world/ui builds it from the Circles view-model state, so the world only ever
 * shows what the pages under it already show.
 */

/** The kind of circle: it decides what its island looks like. */
enum class CircleKind(val word: String) { FAITH("Faith"), LEARNING("Study"), WORK("Work"), GENERAL("Community") }

/** The app's four places inside a circle, in the dock's order. */
enum class CircleSpot { HOME, UPDATES, CHAT, PEOPLE }

/** A member as a little person. [colour] is their dress, the same every time. */
data class FaceItem(val id: String, val name: String, val colour: Int, val leader: Boolean = false)

enum class HangKind { PRAYER, PRAISE, QUESTION, TASK, BLOCKER, DECISION, NOTE }

/** A post as a thing on the tree, wall or line. It carries no words and no author. */
data class HangItem(val id: String, val kind: HangKind, val lit: Boolean = false, val done: Boolean = false, val fresh: Boolean = false)

data class EventSign(val id: String, val title: String, val whenLabel: String)

/** The newest chat message, for the sign over the table. Only drawn while Chat is open. */
data class ChatSign(val who: String, val line: String)

data class CircleSceneData(
    val id: String,
    val name: String,
    val kind: CircleKind,
    val spot: CircleSpot = CircleSpot.HOME,
    val faces: List<FaceItem> = emptyList(),
    /** Newest first. */
    val hanging: List<HangItem> = emptyList(),
    val event: EventSign? = null,
    val said: ChatSign? = null,
    val typing: Boolean = false,
    /** People waiting to be let in (admins only). */
    val waiting: Int = 0,
    /** Hours taken in the newest running prayer chain, or null when there is none. */
    val chainHours: Int? = null,
    val done: Int = 0,
    val total: Int = 0,
    val unread: Int = 0,
    /* Counts of what I and others have done, so the island can answer when one of them grows. */
    val prayed: Int = 0,
    val reacted: Int = 0,
    val celebration: String? = null,
    val sent: String? = null
)

/** A circle as an island on the sea above the list. */
data class IsleItem(val id: String, val name: String, val kind: CircleKind, val unread: Int = 0)

data class SeaData(val circles: List<IsleItem> = emptyList())
