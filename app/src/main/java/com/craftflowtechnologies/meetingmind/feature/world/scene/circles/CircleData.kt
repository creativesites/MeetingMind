package com.craftflowtechnologies.meetingmind.feature.world.scene.circles

import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime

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

/** A chat message or post by its id and author's uid. No words; the uid is null when the post is anonymous. */
data class Said(val id: String, val by: String?)

/**
 * What the big screen, or the board above the tree, is showing. This is the one place a world carries
 * words: the card under it is showing the same ones. [by] is "Someone" for anything anonymous.
 */
data class ScreenCard(
    val id: String,
    val kicker: String,
    val body: String,
    val by: String = "",
    /** The colour of the speaker's clothes, for the face beside their name; null draws no face. */
    val colour: Int? = null,
    val meta: String = "",
    val index: Int = 0,
    val count: Int = 1,
    /** A poll's options and their votes. */
    val poll: List<Pair<String, Int>> = emptyList(),
    /** A prayer chain's hours, taken or not. */
    val hours: List<Boolean> = emptyList(),
    val mine: Boolean = false,
    /** The messages leading up to this one, oldest first, so the screen shows a conversation and not one line. */
    val talk: List<TalkLine> = emptyList(),
    /** What I have typed and not sent. Only my own screen ever shows it. */
    val draft: String = "",
    /** A quiet line under the talk, such as who is typing. */
    val note: String = ""
)

/** One bubble of the conversation on the big screen. */
data class TalkLine(val who: String, val line: String, val colour: Int, val mine: Boolean = false)

/** What the person has chosen to look at. */
data class CircleLook(
    val screen: ScreenCard? = null,
    val board: ScreenCard? = null,
    /** The member whose message is on the screen: they are kept at the table. */
    val speaker: String? = null,
    /** The member picked out on the stones. */
    val person: String? = null,
    /** The post shown on the board. */
    val post: String? = null,
    /** Fly right up to the big screen. */
    val atScreen: Boolean = false,
    /** A page is open, so only a window at the top shows the island. */
    val window: Boolean = false,
    /** The light I chose for the island; null follows the phone's clock. */
    val light: DayTime? = null,
    /** Whose post is being read on Updates; they walk over to the tree. Null for an anonymous one. */
    val reader: String? = null
)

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
    val sent: String? = null,
    /** Me, the companion's part. */
    val me: String? = null,
    /** The newest message and post, so the island can show who just did something. */
    val lastSaid: Said? = null,
    val lastPost: Said? = null
)

/** A circle as an island on the sea above the list. */
data class IsleItem(val id: String, val name: String, val kind: CircleKind, val unread: Int = 0)

data class SeaData(val circles: List<IsleItem> = emptyList(), val selected: Int = -1, val window: Boolean = false)
