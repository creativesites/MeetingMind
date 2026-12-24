package com.craftflowtechnologies.meetingmind.feature.world.scene.faith

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.fire
import com.craftflowtechnologies.meetingmind.feature.world.kit.hut
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.kit.postSign
import com.craftflowtechnologies.meetingmind.feature.world.kit.rock
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.Water
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.signLines
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling

/** One place of the Faith world: shared land, trees and its name board. */
abstract class FaithScene(val place: FaithPlace, protected val data: FaithWorldData) : WorldScene() {
    override val key = "faith_${place.name.lowercase()}"
    override val pose = Pose(ty = .8f, tz = -.7f, dist = 11.2f, pitch = .43f)
    override val companionScale = .85f

    override val ground = Ground(
        height = rolling(.7f, 7f),
        colour = earth(0x8dbb52, 0xa6cb5f, path = { x, z -> if (z > -1.6f) 1f - kotlin.math.abs(x + .15f * sin(z * 2f)) * 1.8f else 0f }),
        grass = intArrayOf(0x6fa33e, 0xc7e27a),
        hills = intArrayOf(0x6f9f72, 0x7d93a8, 0xa99bc4),
        water = if (place == FaithPlace.BIBLE) Water(.02f, 2.7f, .3f, 1.1f, 1.3f) else null,
        avoid = { x, z -> place == FaithPlace.BIBLE && kotlin.math.hypot((x - 2.7f) / 1.1f, (z - .3f) / 1.3f) < 1f }
    )

    override fun build(s: Stage) = with(s) {
        tree(Tree.OAK, -4.4f, -3.4f, 1.1f); tree(Tree.BLOSSOM, 4.2f, -4.2f, 1.15f); tree(Tree.FRUIT, 5.4f, -1.2f, .85f); tree(Tree.VIOLET, -5.8f, -1f, .8f)
        border(-2.9f, 2.4f, .7f, 1f, 20, listOf(Bloom.DAISY, Bloom.LAVENDER, Bloom.GOLD))
        border(2.9f, 2.4f, .7f, 1f, 20, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.BLUE))
        bush(-3.6f, .3f, .5f); bush(3.8f, -.6f, .45f)
    }

    /** The name board at the back of every place. */
    protected fun Stage.sign(lift: Float = 1.15f) = crest(0f, -2.9f, place.title.uppercase(), place.line, 2.2f, lift)

    protected fun open(x: Float, y: Float, z: Float, door: FaithDoor, id: String, radius: Float = 56f) =
        Hit(v(x, y, z), WorldTap(WorldTap.Kind.OPEN, door.name), radius, id = id)

    protected fun Stage.notice(x: Float, z: Float, text: String, perLine: Int = 16) {
        val (a, b) = signLines(text, perLine)
        postSign(null, x, z, 1.5f, .56f, listOfNotNull(Line(a, 74f), b.takeIf { it.isNotEmpty() }?.let { Line(it, 74f) }), lift = .5f)
    }
}

/** An archway with the week's seven lamps: lit where something was kept, unlit otherwise, never a count to lose. */
class FaithGateScene(data: FaithWorldData) : FaithScene(FaithPlace.FAITH, data) {
    override val greeting = "Peace to you. Where shall we begin?"
    override val description = "An archway with a lamp for each of the last seven days"

    override fun draw(s: Stage) = with(s) {
        for (x in floatArrayOf(-1.5f, 1.5f)) D(Shapes.cylinder, M(null, x, 0f, -1.4f, sx = .17f, sy = 2.1f, sz = .17f), 0xd8ccb6)
        for (k in 0..14) {
            val a = PI * k / 14f
            D(Shapes.low, M(null, cos(a) * 1.5f, 2.1f + sin(a) * .7f, -1.4f, 0f, 0f, a, .19f, .17f, .19f), 0xd8ccb6)
        }
        for (i in 0 until 7) {
            val lit = data.week.getOrNull(i) == true
            val side = if (i < 4) -1f else 1f; val step = if (i < 4) i else i - 4
            val x = side * (1.95f - step * .12f); val z = -.7f + step * .75f
            rod(null, v(x, 0f, z), v(x, .55f, z), .03f, 0x5a4632)
            D(Shapes.puff, M(null, x, .68f + jump("lamp$i"), z, sx = .13f, sy = .16f, sz = .13f), if (lit) 0xffd98a else 0x9a93a8, em = if (lit) .95f else .1f)
            if (lit) glow(v(x, .68f, z), 0xffb347, .5f, .55f)
        }
        data.verse?.let { notice(0f, -1.35f, it) }
        for (m in LANDMARKS) {
            val hop = jump("mark_${m.title}")
            rod(null, v(m.x, 0f, m.z), v(m.x, .42f + hop, m.z), .035f, 0x7a5230)
            board(null, m.x, .56f + hop, m.z + .02f, .72f, .26f, listOf(Line(m.title, 84f)), bg = 0xfff4d8, rx = -.12f)
            glow(v(m.x, .12f, m.z + .15f), 0xffe08a, .16f, .6f)
        }
        sign()
    }

    private class Landmark(val title: String, val door: FaithDoor, val x: Float, val z: Float)

    override fun hits(s: Stage) = listOf(open(0f, 1.1f, -1.35f, if (data.verse != null) FaithDoor.VERSE else FaithDoor.HOME, "verse", 70f)) +
        LANDMARKS.map { open(it.x, .56f, it.z, it.door, "mark_${it.title}", 34f) } +
        (0 until 7).map { i ->
            val side = if (i < 4) -1f else 1f; val step = if (i < 4) i else i - 4
            Hit(v(side * (1.95f - step * .12f), .7f, -.7f + step * .75f), id = "lamp$i", radius = 30f,
                says = listOf(if (data.week.getOrNull(i) == true) "You kept something that day." else "A quiet day. That’s all right."))
        }

    private companion object {
        /** Ways in from the first place, for someone who never finds the place chips or the menu. */
        val LANDMARKS = listOf(
            Landmark("Pray", FaithDoor.PRAY, -1.3f, .15f), Landmark("Bible", FaithDoor.BIBLE, -.78f, .95f),
            Landmark("Plan", FaithDoor.PLANS, 1.3f, .15f), Landmark("Sermons", FaithDoor.SERMONS, .78f, .95f),
            Landmark("Be still", FaithDoor.STILL, 0f, .25f)
        )
    }
}

/** A great open book on a stone, beside still water. */
class FaithBibleScene(data: FaithWorldData) : FaithScene(FaithPlace.BIBLE, data) {
    override val prop = Prop.BOOK
    override val start = -.9f to 1.9f
    override val greeting = "Read a little, or stay long."
    override val description = "A great open book beside still water" + (data.reading?.let { ", open at $it" } ?: "")

    override fun draw(s: Stage) = with(s) {
        D(Shapes.puff, M(null, 0f, .25f, -.9f, sx = 1.1f, sy = .4f, sz = .7f), 0xb9b3a6)
        val lift = .72f + jump("book")
        for (side in floatArrayOf(-1f, 1f)) {
            D(Shapes.box, M(null, side * .5f, lift, -.9f, .45f, 0f, side * -.1f, .5f, .05f, .62f), 0x7a3f33)
            D(Shapes.box, M(null, side * .48f, lift + .07f, -.89f, .45f, 0f, side * -.1f, .45f, .045f, .56f), 0xfff6e2, em = .15f)
            for (k in 0 until 5) D(Shapes.box, M(null, side * .48f, lift + .24f - k * .085f, -1.11f + k * .19f, .45f, 0f, side * -.1f, .32f, .004f, .014f), 0xa89880)
        }
        data.reading?.let { notice(1.55f, -1.5f, it) }
        sign()
    }

    override fun hits(s: Stage) = listOf(open(0f, .9f, -.9f, FaithDoor.BIBLE, "book", 80f))
}

/** A table set with bread and a cup under a vine: today's devotional. */
class FaithDevotionalScene(data: FaithWorldData) : FaithScene(FaithPlace.DEVOTIONAL, data) {
    override val start = -.9f to 1.9f
    override val outfit = Outfit(hat = 0xd9b46a)
    override val greeting = "Today’s bread is on the table."
    override val description = "A table under a vine" + (data.devotional?.let { " with today’s devotional, $it" } ?: "")

    override fun draw(s: Stage) = with(s) {
        for (x in floatArrayOf(-1.5f, 1.5f)) for (z in floatArrayOf(-1.7f, -.4f)) rod(null, v(x, 0f, z), v(x, 2f, z), .05f, 0x7a5230)
        for (z in floatArrayOf(-1.7f, -.4f)) rod(null, v(-1.6f, 2f, z), v(1.6f, 2f, z), .045f, 0x7a5230)
        for (i in 0 until 16) {
            val x = -1.45f + i * .19f
            D(Shapes.puff, M(null, x, 2.02f + sin(i * 2.3f) * .06f, -.4f - (i % 3) * .1f, sx = .14f, sy = .08f, sz = .14f), if (i % 2 == 0) 0x5aa64c else 0x77bd58)
            if (i % 4 == 1) for (k in 0 until 3) ball(null, x + (k - 1) * .05f, 1.86f - k % 2 * .07f, -.4f, .05f, .05f, .05f, 0x7b4f9a, gloss = .6f)
        }
        D(Shapes.box, M(null, 0f, .62f, -1f, sx = 1.15f, sy = .06f, sz = .48f), 0x9a6a44)
        for (x in floatArrayOf(-1f, 1f)) for (z in floatArrayOf(-1.35f, -.65f)) rod(null, v(x, 0f, z), v(x, .6f, z), .06f, 0x7a5230)
        D(Shapes.puff, M(null, -.6f, .77f + jump("bread"), -.95f, sx = .26f, sy = .14f, sz = .18f), 0xd99a4e)
        D(Shapes.cylinder, M(null, .62f, .68f + jump("cup"), -.95f, sx = .1f, sy = .24f, sz = .1f), 0xb0562f, gloss = .4f)
        for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, side * .19f, .72f, -.95f, .15f, 0f, side * -.1f, .19f, .02f, .24f), 0xfff6e2, em = .25f)
        person(null, 2.2f, -.8f, ry = -.6f, dress = 0xc0413b)
        data.devotional?.let { notice(-2.2f, -.6f, it) }
        sign(2.25f)
    }

    override fun hits(s: Stage) = listOf(
        open(0f, .8f, -.95f, FaithDoor.DEVOTIONAL, "book", 70f),
        Hit(v(2.2f, 1f, -.8f), id = "friend", says = listOf("Sit. Read it slowly."))
    )
}

/** A fire with a lantern for each thing being prayed for; the fire leads into Pray with me. */
class FaithPrayerScene(data: FaithWorldData) : FaithScene(FaithPlace.PRAYER, data) {
    override val start = -.9f to 1.9f
    override val greeting = "Sit by the light and pray with me."
    override val description = "A fire with a lantern for each open prayer request"
    private val shown = data.requests.take(4)
    private val spots = listOf(-1.5f to -.6f, 1.5f to -.6f, -1.1f to .5f, 1.1f to .5f)

    override fun draw(s: Stage) = with(s) {
        fire(0f, -.6f)
        glow(v(0f, .8f, -.6f), 0xff9a3c, .55f, 2f)
        shown.forEachIndexed { i, title ->
            val (x, z) = spots[i]
            val y = .5f + jump("lamp$i")
            rod(null, v(x, 0f, z), v(x, y, z), .025f, 0x5a4632)
            D(Shapes.cylinder, M(null, x, y, z, sx = .11f, sy = .24f, sz = .11f), 0xffc66a, em = .9f)
            for (dy in floatArrayOf(-.02f, .24f)) D(Shapes.cylinder, M(null, x, y + dy, z, sx = .13f, sy = .035f, sz = .13f), 0x6e4a33)
            glow(v(x, y + .12f, z), 0xffcf6a, .45f, .5f)
            board(null, x, .26f, z + .16f, .95f, .24f, listOf(Line(if (title.length > 18) title.take(17).trimEnd() + "…" else title, 80f)), bg = 0xfff4d8)
        }
        sign()
    }

    override fun hits(s: Stage) = listOf(open(0f, .6f, -.6f, FaithDoor.PRAY, "fire", 64f)) +
        shown.indices.map { i -> val (x, z) = spots[i]; open(x, .62f, z, FaithDoor.PRAYER_LIST, "lamp$i", 36f) }
}

/** A path of stepping stones: the reading plan, walked as far as it has been read. */
class FaithPlansScene(data: FaithWorldData) : FaithScene(FaithPlace.PLANS, data) {
    override val start = -.9f to 1.9f
    override val prop = Prop.LANTERN
    override val greeting = "One step, then another."
    override val description = "A path of stepping stones" + (data.plan?.let { " for $it, ${data.planPercent} percent read" } ?: ", with no reading plan yet")
    private fun stone(i: Int) = (sin(i * 1.15f) * .95f) to (1.2f - i * .5f)

    override fun draw(s: Stage) = with(s) {
        val walked = if (data.plan == null) 0 else (data.planPercent * STEPS + 50) / 100
        for (i in 0 until STEPS) {
            val (x, z) = stone(i)
            val done = i < walked
            D(Shapes.puff, M(null, x, .08f + jump("step$i"), z, sx = .3f, sy = .09f, sz = .22f), if (done) 0xf2bc55 else 0xc9c2b4, em = if (done) .35f else 0f)
        }
        val (fx, fz) = stone(maxOf(0, walked - 1))
        if (data.plan != null) {
            rod(null, v(fx + .35f, 0f, fz), v(fx + .35f, .9f, fz), .025f, 0x7a5230)
            D(Shapes.box, M(null, fx + .57f, .76f, fz, 0f, sin(tm * 3f) * .15f, 0f, .2f, .12f, .012f), 0xd9453b)
        }
        data.plan?.let { notice(-1.9f, -1.2f, it) }
        sign()
    }

    override fun hits(s: Stage) = (0 until STEPS step 2).map { val (x, z) = stone(it); open(x, .2f, z, FaithDoor.PLANS, "step$it", 34f) }

    private companion object { const val STEPS = 8 }
}

/** Standing stones, one for each answered prayer kept, up to nine. */
class FaithRemembranceScene(data: FaithWorldData) : FaithScene(FaithPlace.REMEMBRANCE, data) {
    override val start = -.9f to 1.9f
    override val greeting = "Remember what has happened here."
    override val description = if (data.answered == 0) "An empty place waiting for the first stone" else "Standing stones for ${data.answered} answered prayers"
    private val stones = minOf(data.answered, 9)
    private fun at(i: Int) = ((i % 5) * .85f - 1.7f + (i / 5) * .42f) to (-1.5f + (i / 5) * .95f)

    override fun draw(s: Stage) = with(s) {
        for (i in 0 until stones) {
            val (x, z) = at(i)
            D(Shapes.puff, M(null, x, .42f + jump("stone$i"), z, 0f, i * .7f, 0f, .24f, .52f - (i % 3) * .06f, .18f), intArrayOf(0xb9b3a6, 0xa89c8e, 0xc9bda8)[i % 3], rim = .5f)
            D(Shapes.sphere, M(null, x, .06f, z + .26f, sx = .05f), 0xffd15c, em = .9f)
        }
        if (stones == 0) {
            rock(0f, -1.2f, .34f)
            notice(1.6f, -1.4f, "The first stone waits")
        }
        sign()
    }

    override fun hits(s: Stage) =
        if (stones == 0) listOf(open(0f, .4f, -1.2f, FaithDoor.REMEMBRANCE, "rock", 56f))
        else (0 until stones).map { val (x, z) = at(it); open(x, .55f, z, FaithDoor.REMEMBRANCE, "stone$it", 32f) }
}

/** A little chapel with its door open: record a sermon and keep it. */
class FaithSermonScene(data: FaithWorldData) : FaithScene(FaithPlace.SERMON, data) {
    override val start = -.9f to 1.9f
    override val greeting = "Shall we keep what you hear?"
    override val description = "A small chapel with its door open, and a microphone to record"

    override fun draw(s: Stage) = with(s) {
        hut(-1.9f, -1.9f, .7f)
        D(Shapes.box, M(null, .2f, .8f, -1.9f, sx = 1.05f, sy = .8f, sz = .7f), 0xf2e6cc)
        for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, .2f + side * .55f, 1.92f, -1.9f, 0f, 0f, side * -.55f, .68f, .06f, .82f), 0xa8503c)
        D(Shapes.box, M(null, .2f, .52f, -1.19f, sx = .3f, sy = .52f, sz = .02f), 0xffc66a, em = .8f)
        D(Shapes.box, M(null, .2f, 2.55f, -1.9f, sx = .04f, sy = .24f, sz = .04f), 0xd9b46a, gloss = .6f)
        D(Shapes.box, M(null, .2f, 2.62f, -1.9f, sx = .15f, sy = .04f, sz = .04f), 0xd9b46a, gloss = .6f)
        glow(v(.2f, .6f, -1.1f), 0xffb347, .5f, 1.2f)
        rod(null, v(1.6f, 0f, -.4f), v(1.6f, .85f, -.4f), .03f, 0x333844)
        D(Shapes.puff, M(null, 1.6f, .98f + jump("mic"), -.4f, sx = .11f, sy = .16f, sz = .11f), 0x4a5064, gloss = .7f)
        crest(-.2f, -3.4f, place.title.uppercase(), place.line, 2.2f, 2.3f)
    }

    // The door goes inside, to every sermon kept; the microphone records.
    override fun hits(s: Stage) = listOf(open(.2f, .7f, -1.2f, FaithDoor.SERMONS, "door", 60f), open(1.6f, .95f, -.4f, FaithDoor.SERMON, "mic", 40f))
}

/** Friends round a fire. */
class FaithCirclesScene(data: FaithWorldData) : FaithScene(FaithPlace.CIRCLES, data) {
    override val start = 0f to 1.1f
    override val greeting = "Come and sit with your people."
    override val description = "A ring of friends round a fire"

    override fun draw(s: Stage) = with(s) {
        fire(0f, -.6f)
        val dresses = intArrayOf(0xc0413b, 0x2f8f6b, 0x3b6fb6, 0xd98a2b)
        for (i in 0 until 4) {
            val a = .5f + i * (TAU - 1f) / 3f + PI / 2
            val x = cos(a) * 1.45f; val z = -.6f + sin(a) * 1.15f
            person(null, x, z, ry = kotlin.math.atan2(-x, -.6f - z), dress = dresses[i], wave = bounce("p$i") > 0f)
        }
        sign()
    }

    override fun hits(s: Stage) = listOf(open(0f, .6f, -.6f, FaithDoor.CIRCLES, "fire", 70f)) +
        (0 until 4).map { i ->
            val a = .5f + i * (TAU - 1f) / 3f + PI / 2
            open(cos(a) * 1.45f, .9f, -.6f + sin(a) * 1.15f, FaithDoor.CIRCLES, "p$i", 34f)
        }
}

fun faithScene(place: FaithPlace, data: FaithWorldData): FaithScene = when (place) {
    FaithPlace.FAITH -> FaithGateScene(data)
    FaithPlace.BIBLE -> FaithBibleScene(data)
    FaithPlace.DEVOTIONAL -> FaithDevotionalScene(data)
    FaithPlace.PRAYER -> FaithPrayerScene(data)
    FaithPlace.PLANS -> FaithPlansScene(data)
    FaithPlace.REMEMBRANCE -> FaithRemembranceScene(data)
    FaithPlace.SERMON -> FaithSermonScene(data)
    FaithPlace.CIRCLES -> FaithCirclesScene(data)
}
