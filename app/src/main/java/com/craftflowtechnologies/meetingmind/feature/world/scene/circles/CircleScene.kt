package com.craftflowtechnologies.meetingmind.feature.world.scene.circles

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.lerp
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.fire
import com.craftflowtechnologies.meetingmind.feature.world.kit.hut
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.kit.postSign
import com.craftflowtechnologies.meetingmind.feature.world.kit.rock
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Flame
import com.craftflowtechnologies.meetingmind.feature.world.scene.Flight
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.Water
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import kotlin.math.abs
import kotlin.math.hypot

/**
 * One circle's island. The four places of the app stand on it in the same spots in every circle:
 * the board for Updates, the table (or fire) for Chat, the stones for People, and the house where
 * the next gathering is. Opening a place in the app flies the camera there.
 */
class CircleScene(private val data: CircleSceneData, private val look: CircleLook = CircleLook()) : WorldScene() {
    override val key = "circle-${data.id}-${data.kind.name}"
    private val kind = data.kind
    private val shownFaces = data.faces.take(MAX_FACES)
    private val hanging = data.hanging.take(if (kind == CircleKind.WORK) 9 else MAX_HANGING)

    override val pose: Pose get() = when {
        look.atScreen -> SCREEN_POSE
        // Home's page leaves the big screen showing above it, like a window.
        look.window && data.spot == CircleSpot.HOME -> SCREEN_POSE
        look.window && data.spot == CircleSpot.CHAT -> Pose(tz = CHAT_AT.second, ty = 1.1f, dist = 9.4f, pitch = .52f)
        else -> poseOf(data.spot)
    }
    /** With a page open the island is a window at the top, so the picture moves right up. */
    override val shift: Float? get() = when {
        !look.window -> null
        // Home and Updates have taller windows, so the screen and the board sit clear of the status bar.
        data.spot == CircleSpot.HOME || data.spot == CircleSpot.UPDATES -> .6f
        else -> .72f
    }
    /** The big screen is for Home and Chat; elsewhere it would sit behind the tree's board or the people. */
    private val screenShown get() = look.screen != null && (data.spot == CircleSpot.HOME || data.spot == CircleSpot.CHAT)
    private val seated: List<FaceItem> get() {
        val others = data.faces.filter { it.id != data.me }
        val speaker = others.firstOrNull { it.id == look.speaker }
        val first = others.take(SEATS)
        return if (speaker == null || speaker in first) first else first.dropLast(1) + speaker
    }
    override val turn = .6f
    /** Watching the screen (up close, or on Chat) turns the lamps down. */
    private val watching get() = screenShown && (look.atScreen || data.spot == CircleSpot.CHAT && !look.window)
    override val dim: Float get() = if (watching) 1f else 0f
    /** While the screen is what's being looked at, a drag across reads through it instead of turning the island. */
    override val swipes: Boolean get() = screenShown && (look.atScreen || look.window || data.spot == CircleSpot.CHAT)
    override val fixedTime: DayTime? get() = look.light
    override val start: Pair<Float, Float> get() = standing(data.spot)
    override val companionScale = .82f
    override val outfit = Outfit(hat = hatOf(data.kind))
    override val prop: Prop get() = when {
        data.spot == CircleSpot.UPDATES && kind == CircleKind.LEARNING -> Prop.BOOK
        data.spot == CircleSpot.HOME && kind == CircleKind.FAITH -> Prop.LANTERN
        else -> Prop.NONE
    }
    override val greeting = when {
        data.spot != CircleSpot.HOME -> null
        data.unread > 0 -> "${data.unread} new since you were here."
        else -> "All caught up. Look around."
    }
    override val description = "${data.name}, a ${kind.word.lowercase()} circle's island. " +
        "${data.faces.size} ${if (data.faces.size == 1) "person" else "people"} here" +
        (if (data.unread > 0) ", ${data.unread} new posts" else "") +
        (data.event?.let { ". Next: ${it.title}" } ?: "")

    override val ground = Ground(
        height = island(),
        colour = when (kind) {
            CircleKind.FAITH -> earth(0x78a84a, 0xa9c15c)
            CircleKind.LEARNING -> earth(0x5faa52, 0x93c862)
            CircleKind.WORK -> earth(0x72ab63, 0x9cc377)
            CircleKind.GENERAL -> earth(0x74b04a, 0xb4cf5e)
        },
        grass = if (kind == CircleKind.FAITH) intArrayOf(0x6b9a3c, 0xd9d97a) else intArrayOf(0x55973f, 0xc0dd72),
        hills = intArrayOf(0x8fbf7e, 0x8cb3a0, 0xa3b9c4),
        hillsAt = -26f,
        water = Water(-.35f, 0f, -2f, 34f, 34f),
        avoid = { x, z -> SPOTS.any { hypot(x - it.first, z - it.second) < 1.15f } || (abs(x) < .4f && z > -2.4f && z < 2.6f) }
    )

    override fun build(s: Stage) = with(s) {
        path(listOf(0f to 2.9f, -.15f to 1.6f, .15f to .4f, 0f to -1.2f, 0f to -2.3f), .34f)
        path(listOf(.1f to .2f, -1.1f to -.7f, -1.9f to -1.5f), .28f)
        path(listOf(.1f to .2f, 1.2f to -.7f, 2.1f to -1.7f), .28f)
        for (i in 0 until 40) {
            val a = i / 40f * TAU
            rock(cos(a) * 5.9f, -.4f + sin(a) * 5.5f, rnd(.14f, .32f), -.42f, rnd.pick(listOf(0xc9c2b4, 0xb7b0a6, 0xd8cfbd)))
        }
        when (kind) {
            CircleKind.FAITH -> {
                tree(Tree.ACACIA, 3.7f, -1f, 1.15f); tree(Tree.BAOBAB, -4f, -3.4f, .9f); tree(Tree.BLOSSOM, 3.9f, 2f, .8f); tree(Tree.OAK, -4.2f, 1f, .85f)
                border(-2.6f, 1.6f, .8f, .5f, 24, listOf(Bloom.GOLD, Bloom.DAISY, Bloom.TULIP))
                border(2.7f, .9f, .7f, .5f, 20, listOf(Bloom.LAVENDER, Bloom.DAISY))
            }
            CircleKind.LEARNING -> {
                tree(Tree.VIOLET, 3.9f, -2.4f, 1.15f); tree(Tree.FRUIT, -4.1f, -.6f, 1f); tree(Tree.OAK, 4f, 1.4f, .9f); tree(Tree.BLOSSOM, -3.8f, 2.4f, .8f)
                border(-2.7f, 1.3f, .8f, .5f, 24, listOf(Bloom.BLUE, Bloom.DAISY, Bloom.LAVENDER))
                border(2.6f, 1.8f, .7f, .5f, 20, listOf(Bloom.BLUE, Bloom.TULIP))
                // a stack of books by the path
                for ((i, c) in intArrayOf(0xc0604a, 0x5a86b0, 0x6da34a).withIndex()) D(Shapes.box, M(null, 1.9f, .07f + i * .13f, .9f, 0f, i * .35f, 0f, .3f, .065f, .22f), c)
            }
            CircleKind.WORK -> {
                tree(Tree.PALM, 4f, .8f, 1.1f); tree(Tree.PALM, -4.1f, -2.6f, 1f); tree(Tree.OAK, -4.2f, 1.8f, .85f); tree(Tree.ACACIA, 4.1f, -3.2f, .9f)
                bush(-2.8f, 1.5f, .45f); bush(2.9f, 1.3f, .4f)
                for (i in 0 until 3) D(Shapes.box, M(null, 2.2f + i * .34f, .18f + (i % 2) * .08f, 1.3f - i * .2f, 0f, .5f * i, 0f, .17f, .17f, .17f), 0xc08a58)
            }
            CircleKind.GENERAL -> {
                tree(Tree.FRUIT, 3.8f, -.8f, 1.1f); tree(Tree.BLOSSOM, -4f, -2.8f, 1.1f); tree(Tree.OAK, -4.1f, 1.4f, .9f); tree(Tree.VIOLET, 4.1f, 2.2f, .8f)
                border(-2.6f, 1.5f, .8f, .5f, 26, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.GOLD))
                border(2.7f, 1.1f, .8f, .5f, 26, listOf(Bloom.TULIP, Bloom.LAVENDER, Bloom.DAISY))
            }
        }
        bush(-3.4f, -.4f, .4f); bush(3.3f, -3.1f, .45f)
        buildUpdates(); buildChat(); buildHouse(); buildScreen(); buildLights()
        // stones for the people
        for (i in 0 until 20) {
            val a = i / 19f * PI
            D(Shapes.pebble, M(null, PEOPLE_AT.first + cos(a) * 2.1f, .02f, PEOPLE_AT.second - .3f + sin(a) * .7f, 0f, -a, 0f, .17f, .035f, .14f), 0xe4d6b4, noCast = true)
        }
    }

    private fun Stage.buildUpdates() {
        val (x, z) = UPDATES_AT
        when (kind) {
            CircleKind.FAITH -> tree(Tree.ACACIA, x - .15f, z - .35f, .92f)
            CircleKind.LEARNING -> tree(Tree.OAK, x - .2f, z - .35f, 1f)
            CircleKind.WORK -> {
                for (side in floatArrayOf(-1f, 1f)) D(Shapes.cylinder, M(null, x + side * .95f, 0f, z, sx = .07f, sy = 2.2f, sz = .07f), 0x70492c)
                D(Shapes.box, M(null, x, 1.35f, z - .05f, sx = 1.05f, sy = .75f, sz = .05f), 0x8a5a36)
                D(Shapes.box, M(null, x, 1.35f, z, sx = .97f, sy = .67f, sz = .02f), 0xd8b98a)
                D(Shapes.box, M(null, x, 2.16f, z, 0f, 0f, 0f, 1.12f, .05f, .12f), 0x2f5573)
            }
            CircleKind.GENERAL -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    D(Shapes.cylinder, M(null, x + side * 1.05f, 0f, z, sx = .06f, sy = 1.75f, sz = .06f), 0x70492c)
                    ball(null, x + side * 1.05f, 1.8f, z, .09f, .09f, .09f, 0xd9a441, gloss = .8f)
                }
                rod(null, v(x - 1.05f, 1.68f, z), v(x + 1.05f, 1.68f, z), .012f, 0xc9b183)
            }
        }
    }

    private fun Stage.buildChat() {
        val (x, z) = CHAT_AT
        if (kind == CircleKind.FAITH) {
            for (i in 0 until 3) {
                val a = PI * .25f + i * PI * .5f + PI * .5f
                D(Shapes.cylinder, M(null, x + cos(a) * 1.05f - .35f, .14f, z - sin(a) * .85f, PI / 2, a, 0f, .13f, .7f, .13f), 0x7a5238)
            }
            return
        }
        if (kind == CircleKind.GENERAL) {
            D(Shapes.box, M(null, x, .55f, z, sx = 1.05f, sy = .05f, sz = .42f), 0xc08a58, gloss = .2f)
            for (side in floatArrayOf(-1f, 1f)) {
                D(Shapes.box, M(null, x, .3f, z + side * .66f, sx = 1.05f, sy = .04f, sz = .12f), 0xa9744a)
                D(Shapes.box, M(null, x + side * .8f, .27f, z, sx = .07f, sy = .27f, sz = .3f), 0x8a5a36)
            }
        } else {
            D(Shapes.cylinder, M(null, x, 0f, z, sx = .12f, sy = .55f, sz = .12f), 0x70492c)
            D(Shapes.cylinder, M(null, x, .55f, z, sx = .85f, sy = .07f, sz = .85f), if (kind == CircleKind.WORK) 0xb98a55 else 0xe9d9b0, gloss = .25f)
            for (i in 0 until 4) {
                val a = PI * .25f + i * PI / 2
                D(Shapes.cylinder, M(null, x + cos(a) * 1.15f, 0f, z + sin(a) * .95f, sx = .19f, sy = .3f, sz = .19f), 0x9a8a74)
            }
        }
        if (kind == CircleKind.LEARNING) for ((i, c) in intArrayOf(0xc0604a, 0x5a86b0, 0x6da34a).withIndex())
            D(Shapes.box, M(null, x - .4f + i * .4f, .66f, z + (i - 1) * .12f, 0f, i * .7f, 0f, .15f, .035f, .11f), c)
        if (kind == CircleKind.WORK) {
            // a laptop on the deck
            D(Shapes.box, M(null, x, .64f, z, sx = .22f, sy = .012f, sz = .16f), 0x35455a, gloss = .6f)
            D(Shapes.box, M(null, x, .78f, z - .16f, -.2f, 0f, 0f, .22f, .14f, .012f), 0x9fd6ff, em = .6f)
        }
    }

    private fun Stage.buildHouse() {
        val (x, z) = EVENT_AT
        when (kind) {
            CircleKind.FAITH -> {
                D(Shapes.box, M(null, x, .55f, z - .3f, sx = .62f, sy = .55f, sz = .5f), 0xfbe3bd)
                D(Shapes.cone, M(null, x, 1.08f, z - .3f, 0f, PI / 4, 0f, 1f, .65f, .85f), 0xc0604a)
                D(Shapes.box, M(null, x, 1.95f, z - .3f, sx = .035f, sy = .22f, sz = .035f), 0xf2bc55, gloss = 1f)
                D(Shapes.box, M(null, x, 2.02f, z - .3f, sx = .13f, sy = .035f, sz = .035f), 0xf2bc55, gloss = 1f)
                D(Shapes.box, M(null, x, .36f, z + .21f, sx = .16f, sy = .36f, sz = .02f), 0x6d4526)
            }
            CircleKind.LEARNING -> hut(x, z - .3f, .9f, 0x3b4a82)
            CircleKind.WORK -> {
                D(Shapes.cylinder, M(null, x, 0f, z - .3f, sx = .36f, sy = 1.8f, sz = .36f), 0xf7f4ea)
                for (y in floatArrayOf(.45f, 1.15f)) D(Shapes.cylinder, M(null, x, y, z - .3f, sx = .37f, sy = .26f, sz = .37f), 0xd9534a)
                D(Shapes.cylinder, M(null, x, 1.8f, z - .3f, sx = .26f, sy = .3f, sz = .26f), 0xffe9a0, em = .9f)
                D(Shapes.cone, M(null, x, 2.1f, z - .3f, sx = .36f, sy = .32f, sz = .36f), 0x2f5573)
            }
            CircleKind.GENERAL -> {
                D(Shapes.box, M(null, x, .48f, z - .35f, sx = .72f, sy = .48f, sz = .5f), 0xf6d9a6)
                D(Shapes.cone, M(null, x, .94f, z - .35f, 0f, PI / 4, 0f, 1.12f, .62f, .9f), 0xd9704e)
                D(Shapes.box, M(null, x, .3f, z + .16f, sx = .15f, sy = .3f, sz = .02f), 0x6d4526)
                for (a in floatArrayOf(-.42f, .42f)) D(Shapes.box, M(null, x + a, .55f, z + .16f, sx = .13f, sy = .13f, sz = .02f), 0xcdeeff, gloss = 1f, em = .25f)
            }
        }
    }

    /* ---------- the living part ---------- */

    /** Where the [i]th hanging thing is. */
    internal fun hangAt(i: Int): V3 {
        val (x, z) = UPDATES_AT
        return when (kind) {
            CircleKind.WORK -> v(x - .58f + (i % 3) * .58f, 1.76f - (i / 3) * .42f, z + .06f)
            CircleKind.GENERAL -> v(x - .78f + (i % 4) * .52f, 1.4f - (i / 4) * .55f, z + .02f + (i / 4) * .12f)
            else -> {
                val (dx, dy) = BOUGHS[i % BOUGHS.size]
                v(x + dx, dy, z + .55f)
            }
        }
    }

    private fun Stage.drawHanging() {
        hanging.forEachIndexed { i, item ->
            val at = hangAt(i)
            // Pops into place when it is new, so a post you just sent arrives where you can see it.
            val grown = spring("hang-${item.id}", 1f, from = 0f, k = 120f, d = 9f)
            val swing = if (reduced) 0f else sin(t * 1.2f + i * 1.7f) * .05f
            val colour = colourOf(item)
            val glowing = item.lit || item.fresh
            if (kind == CircleKind.FAITH || kind == CircleKind.LEARNING) {
                rod(null, v(at.x, at.y + .5f, at.z), v(at.x + swing * .3f, at.y + .14f, at.z), .008f, 0x8a6a48)
                D(Shapes.sphere, M(null, at.x + swing * .3f, at.y, at.z, sx = .15f * grown, sy = .18f * grown, sz = .15f * grown), colour, em = if (glowing) .85f else .25f, rim = .5f)
                for (y in floatArrayOf(-.18f, .17f)) D(Shapes.cylinder, M(null, at.x + swing * .3f, at.y + y * grown, at.z, sx = .06f * grown, sy = .03f, sz = .06f * grown), 0x70492c)
            } else {
                val m = M(null, at.x, at.y, at.z + .01f, 0f, 0f, swing * .5f, grown)
                D(Shapes.box, M(m, sx = .22f, sy = .17f, sz = .012f), colour, em = if (glowing) .5f else .12f)
                for (row in 0 until 3) D(Shapes.box, M(m, -.02f, .07f - row * .07f, .016f, 0f, 0f, 0f, .15f - (row % 2) * .04f, .012f, .004f), 0x6b5a48)
                D(Shapes.dot, M(m, 0f, .18f, .02f, sx = .035f), 0xd9453b)
            }
            if (item.done) D(Shapes.dot, M(null, at.x + .13f, at.y - .1f, at.z + .16f, sx = .06f), 0x4caf6a, em = .6f)
            if (item.lit) glow(at, 0xffd27a, .55f, .4f, 2)
            else if (item.fresh) glow(at, 0xff9a7a, .4f + .2f * sin(tm * 3f + i), .34f, 2)
        }
    }

    private fun colourOf(item: HangItem): Int = when (item.kind) {
        HangKind.PRAYER -> 0xffc46b
        HangKind.PRAISE -> 0xff8fb3
        HangKind.QUESTION -> 0x8fb4ff
        HangKind.TASK -> 0xfff4c2
        HangKind.BLOCKER -> 0xffb4a4
        HangKind.DECISION -> 0xcfd6ff
        HangKind.NOTE -> if (kind == CircleKind.FAITH) 0xfff0cf else if (kind == CircleKind.LEARNING) 0xbfe8ff else 0xfffaf0
    }

    /* ---------- the crowd: each person is in one place, and walks to where things are happening ---------- */

    /** Everyone drawn: the first faces, and whoever's words are on the screen. */
    private val crowd: List<FaceItem> get() {
        val speaker = data.faces.firstOrNull { it.id == look.speaker && it.id != data.me }
        return if (speaker == null || speaker in shownFaces) shownFaces else shownFaces.dropLast(1) + speaker
    }

    /** Who has a seat at the table, in seat order; nobody while the page is about people. */
    private val atTable: List<FaceItem> get() = when (data.spot) {
        CircleSpot.CHAT -> seated
        CircleSpot.HOME -> seated.take(3)
        else -> emptyList()
    }

    /** Where person [id] is heading. */
    private fun placeOf(id: String): V3 {
        val seat = atTable.indexOfFirst { it.id == id }
        if (seat >= 0) return seatAt(seat)
        val i = crowd.indexOfFirst { it.id == id }
        // The next gathering on the screen: a few walk over to the house.
        if (data.spot == CircleSpot.HOME && data.event != null && look.screen?.id == data.event.id && i in 0..3) {
            val (x, z) = EVENT_AT
            return v(x - 1.15f + i * .55f, 0f, z + 1.15f - (i % 2) * .2f)
        }
        if (data.spot == CircleSpot.UPDATES) {
            val (x, z) = UPDATES_AT
            if (look.reader != null) {
                if (id == look.reader) return v(x + 1.05f, 0f, z + .75f)
            } else if (i in 0..1) return v(x + .95f + i * .7f, 0f, z + 1.6f + i * .15f)
        }
        return arcAt(if (i < 0) 0 else i)
    }

    private fun arcAt(i: Int): V3 {
        val n = crowd.size
        val k = if (n > 1) i.toFloat() / (n - 1) else .5f
        val a = lerp(PI * .9f, PI * .1f, k)
        val (x, z) = PEOPLE_AT
        return v(x + cos(a) * 2f, 0f, z - .35f + sin(a) * .65f)
    }

    private fun Stage.drawPeople() {
        val (x, z) = PEOPLE_AT
        val (chatX, _) = CHAT_AT
        crowd.forEachIndexed { i, f ->
            // Walking over from the jetty, so not yet standing here.
            if (flights.any { it.kind == "walk" && it.then == f.id }) return@forEachIndexed
            val to = placeOf(f.id)
            val px = spring("walk-x-${f.id}", to.x, k = 9f, d = 6f)
            val pz = spring("walk-z-${f.id}", to.z, k = 9f, d = 6f)
            val walking = hypot(to.x - px, to.z - pz) > .12f
            val at = v(px, 0f, pz)
            val seat = atTable.indexOfFirst { it.id == f.id }
            val greeted = bounce("face-${f.id}")
            // Whoever just spoke stands up with their phone.
            val since = since("actor-${f.id}")
            val up = if (since == null || reduced || since > 3f) 0f else minOf(1f, since * 4f) * minOf(1f, (3f - since) * 2f)
            val bob = if (up > 0f) abs(sin(since!! * 9f)) * .1f * up else 0f
            val step = if (walking) abs(sin(t * 9f + i)) * .1f else 0f
            val facing = if (walking) kotlin.math.atan2(to.x - px, to.z - pz) else if (seat >= 0) (chatX - at.x) * .7f * (1f - up * .8f) else (x - at.x) * .2f
            val s = if (seat >= 0) .68f + up * .12f else .72f
            person(null, at.x, at.z, y = up * .3f + bob, ry = facing, s = s, dress = f.colour, band = if (f.leader) 0xffd15c else 0xfff4e0, wrap = WRAPS[i % WRAPS.size], wave = up > 0f || greeted > 0f, hop = maxOf(step, jump("face-${f.id}")))
            if (up > 0f) {
                val y = up * .3f + bob + .6f
                D(Shapes.box, M(null, at.x - .22f, y, at.z + .3f, -.3f, 0f, 0f, .085f, .13f, .015f), 0x2a2a3a)
                D(Shapes.box, M(null, at.x - .22f, y, at.z + .318f, -.3f, 0f, 0f, .068f, .11f, .004f), 0xbfe6ff, em = 1f, noCast = true)
            }
            if (data.spot == CircleSpot.CHAT) {
                val speaking = look.speaker == f.id
                if (speaking) D(Shapes.ring, M(null, at.x, .05f, at.z, PI / 2, 0f, 0f, .42f, .42f, .6f), 0xffd15c, em = 1f, noCast = true)
                if (seat >= 0) board(null, at.x, 1.15f + up * .5f + (i % 2) * .22f, at.z + .1f, .6f, .22f, listOf(Line(f.name.take(9), 120f)), bg = if (speaking) 0xffd15c else 0xfffdf6)
            }
            if (data.spot == CircleSpot.PEOPLE) {
                if (look.person == f.id) {
                    D(Shapes.ring, M(null, at.x, .06f, at.z, PI / 2, 0f, 0f, .46f, .46f, .6f), 0xffd15c, em = 1f, noCast = true)
                    D(Shapes.cone, M(null, at.x, 1.85f + if (reduced) 0f else abs(sin(t * 3f)) * .12f, at.z, PI, 0f, 0f, .14f, .26f, .14f), 0xffd15c, em = .8f, noCast = true)
                }
                board(null, at.x, 1.16f + (i % 2) * .26f, at.z, .62f, .22f, listOf(Line(f.name.take(9), 92f)))
            }
        }
        if (data.waiting > 0) {
            person(null, x + 2.25f, z + .55f, ry = -.6f, s = .72f, dress = 0x9aa0a6, wave = true)
            postSign(null, x + 2.25f, z + .9f, .9f, .3f, listOf(Line(if (data.waiting == 1) "1 waiting" else "${data.waiting} waiting", 78f)), lift = .14f)
        }
    }

    internal fun faceAt(i: Int): V3 = shownFaces.getOrNull(i)?.let { placeOf(it.id) } ?: arcAt(i)

    /* ---------- evening lights and prayer lanterns ---------- */

    private fun stringPoint(a: V3, b: V3, k: Float) = v(lerp(a.x, b.x, k), lerp(a.y, b.y, k) - sin(k * PI) * .5f, lerp(a.z, b.z, k))

    private fun Stage.buildLights() {
        for ((a, b) in STRINGS) {
            var from = a
            for (i in 1..8) {
                val to = stringPoint(a, b, i / 8f)
                rod(null, from, to, .012f, 0x3a2f28)
                from = to
            }
        }
        for (side in floatArrayOf(-4.9f, 4.8f)) D(Shapes.cylinder, M(null, side, 0f, -.15f, sx = .055f, sy = 2.05f, sz = .055f), 0x70492c)
    }

    private fun Stage.drawLights() {
        val on = (env.night * 1.6f + .25f).coerceIn(0f, 1f)
        STRINGS.forEachIndexed { s, (a, b) ->
            for (i in 1..7) {
                val p = stringPoint(a, b, i / 8f)
                val twinkle = if (reduced) 1f else .8f + .2f * sin(tm * 2f + i + s * 3f)
                D(Shapes.sphere, M(null, p.x, p.y - .08f, p.z, sx = .07f, sy = .085f, sz = .07f), BULBS[(i + s) % BULBS.size], em = on * twinkle, noCast = true)
            }
        }
        if (kind != CircleKind.FAITH) return
        // Each request I'm praying for floats on the water; each one answered rises into the sky.
        val prayers = data.hanging.filter { it.kind == HangKind.PRAYER || it.kind == HangKind.PRAISE }
        prayers.filter { it.lit && !it.done }.take(6).forEachIndexed { i, _ ->
            val a = -.4f + i * .16f
            val r = 6.35f + (i % 2) * .35f
            val lift = if (reduced) 0f else sin(tm * 1.3f + i) * .03f
            val at = v(sin(a) * r, -.27f + lift, cos(a) * r)
            D(Shapes.cylinder, M(null, at.x, at.y - .17f, at.z, sx = .2f, sy = .06f, sz = .2f), 0x8a5a36)
            D(Shapes.box, M(null, at.x, at.y, at.z, 0f, i.toFloat(), 0f, .12f, .14f, .12f), 0xffc46b, em = .95f, noCast = true)
            glow(at, 0xffb45e, .5f, .5f, 2)
        }
        prayers.filter { it.done }.take(6).forEachIndexed { i, _ ->
            val h = if (reduced) .4f else (t * .045f + i * .31f) % 1f
            val at = v(-3f + i * 1.2f, 2.5f + h * 6f, -5.5f - h * 3f)
            D(Shapes.sphere, M(null, at.x, at.y, at.z, sx = .2f, sy = .26f, sz = .2f), 0xffb45e, em = 1f, noCast = true)
            glow(at, 0xffb45e, .6f, .5f, 2)
        }
    }

    private fun Stage.drawChat() {
        val (x, z) = CHAT_AT
        if (kind == CircleKind.FAITH) fire(x, z)
        data.chainHours?.let { taken ->
            for (h in 0 until 24) {
                val a = h / 24f * TAU - PI / 2
                val px = x + cos(a) * 1.55f; val pz = z + sin(a) * 1.2f
                D(Shapes.cylinder, M(null, px, 0f, pz, sx = .035f, sy = .16f, sz = .035f), 0xf2ead6)
                if (h < taken) {
                    D(Shapes.cone, M(null, px, .17f, pz, sx = .035f, sy = .1f + .02f * sin(tm * 9f + h), sz = .035f), 0xffb347, em = 1f, noCast = true)
                    glow(v(px, .22f, pz), 0xffb347, .4f, .16f)
                }
            }
        }
        if (data.spot == CircleSpot.CHAT) {
            if (data.typing) for (i in 0 until 3) ball(null, x - .22f + i * .22f, 1.35f + abs(sin(tm * 5f + i * .7f)) * .14f, z, .06f, .06f, .06f, 0xfffdf6, em = .8f)
        }
    }

    override fun draw(s: Stage) = with(s) {
        drawScreen()
        drawBoard()
        drawFlights()
        drawHanging()
        drawChat()
        drawPeople()
        drawLights()
        val (ex, ez) = EVENT_AT
        data.event?.let { e ->
            postSign(null, ex + .05f, ez + .75f, 1.25f, .5f, listOf(Line(e.title.take(22), 62f), Line(e.whenLabel, 50f, 0x8a5a36)), lift = .3f)
        }
        // how far this week's actions are, as flags along the front
        if (kind == CircleKind.WORK && data.total > 0) {
            val flags = minOf(8, data.total)
            val ticked = Math.round(data.done.toFloat() / data.total * flags)
            for (i in 0 until flags) {
                val fx = -2.9f + i * .24f; val fz = .4f + i * .1f
                rod(null, v(fx, 0f, fz), v(fx, .62f, fz), .014f, 0x5a4632)
                D(Shapes.box, M(null, fx + .09f, .53f, fz, 0f, if (reduced) 0f else sin(t * 2.4f + i) * .25f, 0f, .09f, .065f, .006f), if (i < ticked) 0x4caf6a else 0xd9d2c4, em = if (i < ticked) .25f else 0f)
            }
        }
        butterfly(-1.6f, 1.2f, 1.1f, 0, 0xffb13c); butterfly(2f, 1.4f, -.6f, 1, 0x8fb4ff)
    }

    override fun flame(s: Stage) = if (kind == CircleKind.FAITH) Flame(v(CHAT_AT.first, .8f, CHAT_AT.second), 0xff9a3c, .45f, 2.6f) else null

    override fun companionAt(): Triple<Float, Float, Float> = Triple(start.first, 0f, start.second)

    override fun shown(s: Stage, previous: WorldScene?) {
        val old = previous as? CircleScene ?: return
        val before = old.data
        for (h in happenings(before, data)) perform(s, h)
        if (before.spot == data.spot) {
            if (old.look.atScreen != look.atScreen || old.look.window != look.window) s.camera.aim(pose)
            return
        }
        s.camera.aim(pose)
        val (x, z) = standing(data.spot)
        s.companion.prop = prop
        s.companion.hopTo(x, 0f, z, s.reduced)
        s.bubble = null
    }

    /** What the pages call for when the person does something: a prayer, a reaction, a welcome. */
    override fun act(s: Stage, action: String) {
        if (action.startsWith("wave:")) return waveAt(s, action.removePrefix("wave:"))
        if (action.startsWith("speak:")) return s.hit("actor-" + action.removePrefix("speak:"))
        val (cx, cz) = CHAT_AT
        val (ux, uz) = UPDATES_AT
        val c = s.companion
        val here = s.camera.let { v(it.tx.x, 1.4f, it.tz.x) }
        when (action) {
            "pray" -> { s.burst(if (kind == CircleKind.FAITH) here else v(ux, 1.6f, uz + .5f), 0xffb45e); s.say("Your light is on the tree.", seconds = 2.4f) }
            "react" -> s.burst(here, 0xff9ecb)
            "done" -> { s.burst(here, 0x8fe39a); s.say("Done. Nice work.", seconds = 2.2f) }
            "welcome" -> { s.burst(v(PEOPLE_AT.first, 1.2f, PEOPLE_AT.second), 0x8fd0ff); c.wave = 2.4f; s.say("Welcome in!", seconds = 2.4f) }
            "wave" -> { c.wave = 2f; c.squash.v += 4f }
            "send" -> { c.squash.v += 3f; c.sprout.v += 3f }
            "celebrate" -> {
                c.wave = 3f
                c.hopTo(c.x, 0f, c.z, s.reduced)
                intArrayOf(0xff6f61, 0xffd15c, 0x7fce8f, 0xc9b0ff).forEachIndexed { i, colour -> s.burst(v(cx - 1f + i * .66f, 1.8f + (i % 2) * .5f, cz), colour) }
                s.say("This calls for a dance!", seconds = 2.8f)
            }
        }
    }

    override fun hits(s: Stage): List<Hit> = buildList {
        if (data.spot == CircleSpot.UPDATES || data.spot == CircleSpot.HOME)
            hanging.forEachIndexed { i, item -> add(Hit(hangAt(i), WorldTap(WorldTap.Kind.POST, item.id), if (data.spot == CircleSpot.UPDATES) 30f else 18f)) }
        shownFaces.forEachIndexed { i, f -> add(Hit(faceAt(i) + v(0f, .55f, 0f), WorldTap(WorldTap.Kind.FACE, f.id), 26f, "face-${f.id}")) }
        data.event?.let { add(Hit(v(EVENT_AT.first, .8f, EVENT_AT.second + .3f), WorldTap(WorldTap.Kind.EVENT, it.id), 46f)) }
        if (data.waiting > 0) add(Hit(v(PEOPLE_AT.first + 2.25f, .6f, PEOPLE_AT.second + .55f), WorldTap(WorldTap.Kind.SPOT, CircleSpot.PEOPLE.name), 34f))
        add(Hit(v(UPDATES_AT.first, 1.3f, UPDATES_AT.second), WorldTap(WorldTap.Kind.SPOT, CircleSpot.UPDATES.name), 52f))
        add(Hit(v(CHAT_AT.first, .6f, CHAT_AT.second), WorldTap(WorldTap.Kind.SPOT, CircleSpot.CHAT.name), 52f))
        if (screenShown && look.screen != null) for (dx in floatArrayOf(-1.2f, 0f, 1.2f))
            add(Hit(v(dx, SCREEN_AT.y, SCREEN_AT.z), WorldTap(WorldTap.Kind.SCREEN, look.screen.id), 40f))
    }

    /* ---------- the big screen, the board and the things that travel (CircleStage.kt) ---------- */

    private fun seatAt(i: Int): V3 {
        val (x, z) = CHAT_AT
        val (dx, dz) = SEAT_AT[i % SEAT_AT.size]
        return v(x + dx, 0f, z + dz)
    }

    private fun Stage.drawScreen() {
        val card = look.screen?.takeIf { screenShown } ?: return
        val pop = 1f + (bounce("screen").takeIf { it > 0f }?.let { sin((1f - it) * 14f) * .09f * it } ?: 0f)
        picture(M(null, SCREEN_AT.x, SCREEN_AT.y, SCREEN_AT.z), "screen|$card", 4.2f * pop, 2.35f * pop, em = .95f, pxWidth = 1024, pxHeight = 573) { screenFace(card) }
        for (k in 0 until 11) {
            val on = pop > 1.01f || ((tm * 3f).toInt() + k) % 3 == 0
            D(Shapes.dot, M(null, -2f + k * .4f, SCREEN_AT.y + 1.43f, SCREEN_AT.z + .02f, sx = if (on) .08f else .05f), if (on) 0xfff2b0 else 0xc7792e, em = if (on) 1f else .4f, noCast = true)
        }
    }

    private fun Stage.drawBoard() {
        val card = look.board ?: return
        if (data.spot != CircleSpot.UPDATES) return
        val (x, z) = UPDATES_AT
        picture(M(null, x + .15f, 3.55f, z + .9f, 0f, .25f, 0f), "post|$card", 2.5f, 1.5f, em = .9f, pxWidth = 900, pxHeight = 540) { boardFace(card) }
        val i = hanging.indexOfFirst { it.id == look.post }
        if (i >= 0) {
            val at = hangAt(i)
            D(Shapes.ring, M(null, at.x, at.y, at.z, 0f, 0f, 0f, .3f, .3f, .5f), 0xfff2b0, em = 1f, noCast = true)
            glow(at, 0xffe69a, .75f + if (reduced) 0f else .2f * sin(tm * 3f), .6f, 2)
        }
    }

    private fun perform(s: Stage, h: Happening) {
        val chatSeat: (String?) -> V3 = { uid ->
            val i = seated.indexOfFirst { it.id == uid }
            if (uid == data.me || uid == null) s.companion.let { v(it.x, 1.1f, it.z) } else seatAt(if (i < 0) 2 else i) + v(0f, 1.2f, 0f)
        }
        val treeAt = v(UPDATES_AT.first, 2.4f, UPDATES_AT.second + .4f)
        fun fly(kind: String, from: V3, to: V3, wait: Float, time: Float, lift: Float, colour: Int = 0xffffff, then: String = "") {
            if (!s.reduced) s.flights.add(Flight(kind, from, to, s.t + wait, time, lift, colour, then))
        }
        when (h) {
            is Happening.Spoke -> {
                s.hit("actor-${h.by}")
                if (h.by == data.me) s.companion.wave = 1.4f
                fly("letter", chatSeat(h.by), SCREEN_AT, .45f, 1.05f, 1.2f)
            }
            is Happening.Posted -> {
                h.by?.let { s.hit("actor-$it") }
                fly("lantern", h.by?.let(chatSeat) ?: v(0f, 1f, .5f), treeAt, .3f, 1.5f, 2.2f)
            }
            is Happening.Joined -> {
                val i = shownFaces.indexOfFirst { it.id == h.who }
                if (i >= 0) {
                    fly("walk", v(0f, 0f, 4.8f), faceAt(i), 0f, 2.6f, 0f, shownFaces[i].colour, h.who)
                    s.say("Welcome, ${shownFaces[i].name}!", v(PEOPLE_AT.first, 1.8f, PEOPLE_AT.second), 3f)
                }
            }
            is Happening.Prayed -> fly("flame", s.companion.let { v(it.x, 1.3f, it.z) }, treeAt, 0f, 1f, 1.4f)
        }
    }

    private fun Stage.drawFlights() {
        for (f in flights) {
            val k = ((t - f.since) / f.time).coerceIn(0f, 1f)
            if (t < f.since) continue
            val x = lerp(f.from.x, f.to.x, k); val z = lerp(f.from.z, f.to.z, k)
            val y = lerp(f.from.y, f.to.y, k) + sin(k * PI) * f.lift
            val m = M(null, x, y, z, 0f, 0f, sin(k * 9f) * .25f)
            when (f.kind) {
                "letter" -> {
                    D(Shapes.box, M(m, sx = .26f, sy = .17f, sz = .02f), 0xfffdf6, em = .85f, noCast = true)
                    for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(m, side * .11f, .04f, .025f, 0f, 0f, side * .55f, .15f, .012f, .005f), 0xe0655f, em = .6f, noCast = true)
                }
                "lantern" -> {
                    D(Shapes.puff, M(m, sx = .2f, sy = .24f, sz = .2f), 0xffd15c, em = 1f, noCast = true)
                    glow(v(x, y, z), 0xffd27a, .6f, .6f, 2)
                }
                "flame" -> {
                    D(Shapes.cone, M(null, x, y, z, sx = .09f, sy = .24f, sz = .09f), 0xffb347, em = 1f, noCast = true)
                    glow(v(x, y + .1f, z), 0xffb347, .7f, .5f)
                }
                "walk" -> person(null, x, z, s = .72f, dress = f.colour, wave = k > .85f, hop = abs(sin(k * PI * 7f)) * .12f)
            }
            if (f.kind != "walk") glow(v(x, y - .08f, z), 0xffe69a, .5f, .2f, 2)
        }
    }

    override fun update(s: Stage, dt: Float) {
        val i = s.flights.iterator()
        val landed = ArrayList<Flight>()
        while (i.hasNext()) {
            val f = i.next()
            if (s.t >= f.since + f.time) { landed.add(f); i.remove() }
        }
        for (f in landed) {
            if (f.kind == "letter") { s.hit("screen"); s.burst(f.to) }
            else s.burst(f.to + v(0f, if (f.kind == "walk") 1.2f else 0f, 0f), if (f.kind == "walk") 0x8fd0ff else 0xffd27a)
        }
    }

    private fun waveAt(s: Stage, uid: String) {
        val i = shownFaces.indexOfFirst { it.id == uid }
        s.companion.wave = 2f
        s.companion.squash.v += 4f
        if (i < 0) return
        s.hit("face-$uid")
        s.say("${shownFaces[i].name} waves back!", faceAt(i) + v(0f, 1.7f, 0f), 2.2f)
        s.burst(faceAt(i) + v(0f, 1.2f, 0f), 0xff9ecb)
    }

    private fun Stage.buildScreen() {
        for (side in floatArrayOf(-1f, 1f)) D(Shapes.cylinder, M(null, side * 1.9f, 0f, SCREEN_AT.z - .1f, sx = .09f, sy = SCREEN_AT.y + 1.3f, sz = .09f), 0x70492c)
        D(Shapes.box, M(null, 0f, SCREEN_AT.y, SCREEN_AT.z - .08f, sx = 2.22f, sy = 1.3f, sz = .06f), 0x8a5a36)
        D(Shapes.box, M(null, 0f, SCREEN_AT.y + 1.36f, SCREEN_AT.z - .04f, sx = 2.34f, sy = .07f, sz = .1f), 0xc7792e)
    }

    companion object {
        const val MAX_FACES = 7
        const val SEATS = 5
        /** The middle of the big screen. */
        val SCREEN_AT = V3(0f, 3.4f, -4.9f)
        val SCREEN_POSE = Pose(tz = -4.8f, ty = 3f, dist = 10.5f, pitch = .2f)
        private val SEAT_AT = listOf(-1.45f to .05f, -.8f to -.95f, 0f to -1.15f, .8f to -.95f, 1.45f to .05f)
        const val MAX_HANGING = 7

        val UPDATES_AT = -2f to -1.7f
        val CHAT_AT = 0f to -2.9f
        val EVENT_AT = 2.15f to -1.85f
        val PEOPLE_AT = 0f to 2.5f
        private val SPOTS = listOf(UPDATES_AT, CHAT_AT, EVENT_AT, 0f to .5f)
        /** Where lanterns hang under the tree: across and up. */
        private val BOUGHS = listOf(-.55f to 1.5f, .45f to 1.65f, -.05f to 2.05f, .8f to 1.25f, -.85f to 1.95f, .15f to 1.2f, .7f to 2.15f)
        private val BULBS = intArrayOf(0xffd98a, 0xff9f7a, 0xffe9b0, 0xa9d8ff, 0xc9f0a8)
        private val STRINGS = listOf(
            v(-2.35f, 4.3f, -4.5f) to v(-4.2f, 2.7f, -3.6f), v(2.35f, 4.3f, -4.5f) to v(4.1f, 2.9f, -3.4f),
            v(-4.2f, 2.7f, -3.6f) to v(-4.9f, 1.95f, -.15f), v(4.1f, 2.9f, -3.4f) to v(4.8f, 2f, -.15f)
        )
        private val WRAPS = intArrayOf(0x2f8f6b, 0xd9704e, 0x4a5aa8, 0xc9922e, 0x8a4f9e)

        fun poseOf(spot: CircleSpot): Pose = when (spot) {
            CircleSpot.HOME -> Pose(tz = .15f, ty = .8f, dist = 16.4f, pitch = .66f)
            CircleSpot.UPDATES -> Pose(tx = UPDATES_AT.first * .92f, tz = UPDATES_AT.second, ty = 2.2f, dist = 10.4f, pitch = .26f, yaw = .2f)
            CircleSpot.CHAT -> Pose(tz = CHAT_AT.second - .3f, ty = 2.05f, dist = 12.8f, pitch = .24f)
            CircleSpot.PEOPLE -> Pose(tz = PEOPLE_AT.second - .2f, ty = .7f, dist = 10.2f, pitch = .44f)
        }

        fun standing(spot: CircleSpot): Pair<Float, Float> = when (spot) {
            CircleSpot.HOME -> 0f to .7f
            CircleSpot.UPDATES -> -.85f to -.75f
            CircleSpot.CHAT -> .15f to -1.55f
            CircleSpot.PEOPLE -> -.1f to 3.3f
        }

        private fun hatOf(kind: CircleKind) = when (kind) {
            CircleKind.FAITH -> 0x8a5fc0
            CircleKind.LEARNING -> 0x3b4a82
            CircleKind.WORK -> 0xf2c94c
            CircleKind.GENERAL -> 0xe0655f
        }

        /** Flat in the middle, sloping into the water all round. */
        private fun island(): (Float, Float) -> Float = { x, z ->
            val r = hypot(x, (z + .4f) * 1.07f)
            -(maxOf(0f, r - 5.4f) * .55f).coerceAtMost(1.6f)
        }
    }
}
