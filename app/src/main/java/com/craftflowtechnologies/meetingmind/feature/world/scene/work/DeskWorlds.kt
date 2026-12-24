package com.craftflowtechnologies.meetingmind.feature.world.scene.work

import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.Zone
import com.craftflowtechnologies.meetingmind.feature.world.scene.Thing
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.fence
import com.craftflowtechnologies.meetingmind.feature.world.kit.hut
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene

private val PAGES = intArrayOf(0xffe08a, 0xbfe6ff, 0xffc4da, 0xd9f2dd, 0xfbf6ec)

private fun Stage.flowers(x: Float, z: Float) {
    border(-x, z, .6f, .6f, 14, listOf(Bloom.DAISY, Bloom.TULIP, Bloom.BLUE))
    border(x, z - .2f, .6f, .6f, 14, listOf(Bloom.GOLD, Bloom.LAVENDER))
}

/** The reading machine: the paste goes in the funnel while it is read, and pages come out. */
class AddWorld(private val reading: Boolean, private val found: Int = 0) : WorkScene("add") {
    override val pose = pose(8.8f, .45f, .85f, -.2f)
    override val start = -1.55f to 1f
    override val ground = meadowGround(paved(0f, -.1f, 2.4f, 1.7f, 0xd6b488))
    override val description = when {
        reading -> "A machine reading your paste"
        found > 0 -> "A machine with $found pages ready beside it"
        else -> "A machine waiting for something to read"
    }

    override fun build(s: Stage) = with(s) {
        around(-3.6f, flowers = false)
        border(-2.8f, 1.6f, .6f, .6f, 14, listOf(Bloom.DAISY, Bloom.TULIP))
        D(Shapes.box, M(null, .35f, .7f, -.65f, sx = .75f, sy = .7f, sz = .5f), 0xe9d3a8, rim = .3f)
        D(Shapes.box, M(null, .35f, 1.45f, -.65f, sx = .82f, sy = .06f, sz = .56f), 0xb5562f)
        D(Shapes.box, M(null, .35f, .75f, -.13f, sx = .45f, sy = .32f, sz = .02f), 0x3a2f4f)
        D(Shapes.cone, M(null, -.05f, 2f, -.65f, PI, 0f, 0f, .42f, .52f, .42f), 0xd9a441, gloss = .8f)
        D(Shapes.cylinder, M(null, .8f, 1.48f, -.65f, sx = .08f, sy = .5f, sz = .08f), 0x8a8f9c)
    }

    override fun draw(s: Stage) = with(s) {
        val wheels = intArrayOf(0xffd15c, 0x8f91f4, 0x6fc3a5)
        for (i in 0 until 3) D(Shapes.ring, M(null, .1f + i * .28f, .75f, -.1f, 0f, 0f, (if (reading) tm * (if (i % 2 != 0) -5f else 5f) else tm * .4f) + i, .11f, .11f, .2f), wheels[i], em = .7f)
        if (reading) {
            val k = (tm * 1.4f) % 1f
            paper(-.05f, 2.55f - k * .9f, -.65f, k * 3f, s = 1.2f)
            if (!reduced && rnd() < .12f) puff(v(.8f, 2.05f, -.65f), 3, .2f, .8f, .6f, 1f, 0xffffff, .22f)
        } else if (found == 0) envelope(-.05f, 2.25f + if (reduced) 0f else sin(t * 2f) * .08f, -.55f, 0f, -.2f, 1.1f)
        for (i in 0 until found.coerceAtMost(5)) paper(1.45f + (i % 2) * .5f, .05f + i * .015f, .05f + i * .22f, .3f * (if (i % 2 != 0) 1 else -1), PAGES[i], 1.2f)
        D(Shapes.box, M(null, -1.9f, .4f, -.4f, 0f, .4f, 0f, .26f, .32f, .22f), 0xd9453b, gloss = .6f)
        D(Shapes.cylinder, M(null, -1.9f, .72f, -.62f, PI / 2, .4f, 0f, .26f, .44f, .26f), 0xd9453b, gloss = .6f)
    }
}

/** The mailbox: an envelope over it for each thing still to sort. */
class InboxWorld(
    private val count: Int,
    private val letters: List<ParcelItem> = emptyList(),
    /** Project id, name and colour: a box for each, up to three. */
    private val boxes: List<Triple<String, String, Int>> = emptyList()
) : WorkScene("inbox") {
    override val pose = pose(7.6f, .4f, .9f, -.2f)
    override val start = -.95f to 1.05f // beside the boxes, never in front of one
    override val ground = meadowGround(paved(0f, 0f, 1.9f, 1.5f, 0xd6b488))
    override val description = if (count == 0) "An empty mailbox" else "A mailbox with $count waiting"

    override fun build(s: Stage) = with(s) { around(-3.4f, flowers = false); flowers(3.4f, 1.5f) }

    override fun draw(s: Stage) = with(s) {
        D(Shapes.cylinder, M(null, -.3f, 0f, -.4f, sx = .09f, sy = .8f, sz = .09f), 0x70492c)
        D(Shapes.box, M(null, -.3f, 1.05f, -.4f, sx = .55f, sy = .34f, sz = .4f), 0xd9453b, gloss = .7f)
        D(Shapes.cylinder, M(null, -.3f, 1.38f, -.8f, PI / 2, 0f, 0f, .55f, .8f, .55f), 0xd9453b, gloss = .7f)
        D(Shapes.box, M(null, -.3f, 1.2f, .02f, sx = .3f, sy = .035f, sz = .01f), 0x3a1a1a)
        if (letters.isEmpty()) for (i in 0 until count.coerceAtMost(3)) envelope(-.62f + i * .34f, 1.62f + if (reduced) 0f else sin(t * 2f + i) * .05f, -.15f + i * .04f, (i - 1) * -.3f, -.15f, .8f)
        rod(null, v(.28f, 1.2f, -.4f), v(.28f, 1.8f, -.4f), .02f, 0xf2bc55)
        if (count > 0) D(Shapes.box, M(null, .42f, 1.72f, -.4f, sx = .14f, sy = .09f, sz = .01f), 0xf2bc55, em = .5f)
        boxes.take(BOXES.size).forEachIndexed { i, (_, name, colour) ->
            val (x, z) = BOXES[i]
            D(Shapes.box, M(null, x, .3f, z, sx = .4f, sy = .3f, sz = .26f), colour, rim = .3f)
            D(Shapes.box, M(null, x, .61f, z, sx = .3f, sy = .012f, sz = .06f), 0x2a1f1a)
            tag(x, .3f, z + .28f, .74f, name.substringBefore(' ').take(9).uppercase(), 96f, .22f)
        }
    }

    override fun things(s: Stage): List<Thing> = letters.take(3).mapIndexed { i, l ->
        Thing(l.id, v(-.62f + i * .34f, 1.62f, -.1f + i * .05f), WorldTap(WorldTap.Kind.OPEN, "item:${l.id}")) { at, held ->
            envelope(at.x, at.y + if (reduced || held) 0f else sin(t * 2f + i) * .05f, at.z, if (held) 0f else (i - 1) * -.3f, -.15f, if (held) 1f else .8f)
        }
    }

    /** Dropping a letter in a project's box files it there. */
    override fun zones(s: Stage, thing: String): List<Zone> = boxes.take(BOXES.size).mapIndexed { i, b -> Zone(b.first, v(BOXES[i].first, .62f, BOXES[i].second), boxName(b.second), 66f) }

    /** Short enough to stand beside its neighbour, unless another box starts with the same word. */
    private fun boxName(name: String): String = name.substringBefore(' ').let { first ->
        if (first.length >= 3 && boxes.count { it.second.substringBefore(' ') == first } == 1) first.take(10) else name.take(12)
    }
}

private val BOXES = listOf(-2.1f to .3f, .95f to .3f, 2.25f to .3f)

/** Two bookcases, a shelf for each of up to three projects. */
class LibraryWorld(private val shelves: List<Pair<String, Int>>) : WorkScene("library") {
    override val pose = pose(9f, .34f, .85f, -.6f)
    override val start = .1f to .9f
    override val ground = meadowGround(paved(0f, -.2f, 2.6f, 1.7f, 0xd9bd8c))
    override val prop = Prop.BOOK
    override val description = if (shelves.isEmpty()) "Two bookcases" else "Bookcases with a shelf for " + shelves.joinToString(", ") { it.first }

    override fun build(s: Stage) = with(s) {
        around(-4f, flowers = false)
        border(-2.8f, 1.3f, .5f, .6f, 12, listOf(Bloom.DAISY, Bloom.TULIP))
        border(2.8f, 1.3f, .5f, .6f, 12, listOf(Bloom.GOLD, Bloom.BLUE))
        for (x in floatArrayOf(-1.15f, 1.15f)) {
            D(Shapes.box, M(null, x, 1.15f, -1.22f, sx = 1f, sy = 1.15f, sz = .05f), 0x6d4526)
            for (r in 0 until 4) D(Shapes.box, M(null, x, .06f + r * .72f, -.98f, sx = 1.02f, sy = .035f, sz = .28f), 0x8a5a36)
            for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, x + side, 1.15f, -.98f, sx = .05f, sy = 1.15f, sz = .28f), 0x8a5a36)
            D(Shapes.box, M(null, x, 2.34f, -.98f, sx = 1.08f, sy = .05f, sz = .34f), 0x8a5a36)
        }
        rnd.seed = 9
        val other = intArrayOf(0xf2bc55, 0xfbf1d8, 0x6fc3a5)
        for (r in 0 until 3) {
            val colour = shelves.getOrNull(r)?.second ?: other[r]
            for (bx in floatArrayOf(-1.15f, 1.15f)) {
                var x = bx - .88f
                while (x < bx + .82f) {
                    val w = rnd(.05f, .09f); val h = rnd(.22f, .3f)
                    if (rnd() < .8f) D(Shapes.box, M(null, x + w, .1f + r * .72f + h, -.95f, sx = w, sy = h, sz = .2f), if (rnd() < .75f) colour else other[(rnd(0f, 3f).toInt()) % 3], rim = .35f)
                    x += w * 2.2f
                }
            }
        }
    }

    override fun draw(s: Stage) = with(s) {
        shelves.take(3).forEachIndexed { r, (name, _) -> tag(-1.15f, .61f + r * .72f, -.66f, .85f, name.substringBefore(' ').uppercase(), 100f, .19f) }
        lamp(2.45f, -.3f, 1.3f)
    }
}

/** An open book on a desk, with one line marked: what became of it is written beside the text. */
class NoteWorld(private val marked: Boolean, private val id: String = "") : WorkScene("note_$id") {
    override val pose = pose(6.2f, .5f, .8f, 0f, near = .86f)
    override val start = 1.05f to .45f
    override val ground = meadowGround(paved(0f, 0f, 1.7f, 1.3f, 0xd9bd8c))
    override val description = if (marked) "An open book with a line marked in gold" else "An open book on a desk"

    override fun build(s: Stage) = with(s) { around(-3.4f, flowers = false); flowers(2f, 1f) }

    override fun draw(s: Stage) = with(s) {
        table(0f, .7f, -.1f, 1f, .6f)
        val m = M(null, 0f, .78f, -.05f)
        for (side in floatArrayOf(-1f, 1f)) {
            D(Shapes.box, M(m, side * .3f, .03f, 0f, 0f, 0f, side * .07f, .3f, .015f, .4f), 0xfbf6ec, em = .2f)
            for (i in 0 until 6) D(Shapes.box, M(m, side * .3f, .06f, -.28f + i * .11f, 0f, 0f, side * .07f, .22f, .002f, .014f), if (marked && i == 2 && side > 0) 0xf2bc55 else 0x9a94b8, em = .3f, noCast = true)
        }
        lamp(-1.6f, -.5f, 1.35f)
        D(POT, M(null, .75f, .76f, -.45f, sx = .16f), 0xc9744f)
    }
}

/** A balance: the pan with more in it hangs lower. */
class PersonWorld(private val person: PersonSpot, private val mine: List<Int>, private val theirs: List<Int>) : WorkScene("person_${person.id}") {
    override val pose = pose(8.2f, .34f, .72f, -.2f)
    override val start = 0f to 1.2f
    override val ground = meadowGround(paved(0f, -.1f, 2.2f, 1.5f, 0xd9bd8c))
    private val first = person.name.substringBefore(' ')
    override val description = "A balance: ${mine.size} you owe $first, ${theirs.size} $first owes you"

    override fun build(s: Stage) = with(s) { around(-3.6f, flowers = false); flowers(2.6f, 1.2f) }

    override fun draw(s: Stage) = with(s) {
        val lean = spring("lean", ((mine.size - theirs.size) * .09f).coerceIn(-.22f, .22f), 0f, 30f, 4f) + if (reduced) 0f else sin(t * 1.2f) * .015f
        D(PYRAMID, M(null, 0f, 0f, -.5f, sx = .4f, sy = 1.55f, sz = .4f), 0xd9a441, gloss = .7f)
        val beam = M(null, 0f, 1.55f, -.5f, 0f, 0f, lean)
        D(Shapes.box, M(beam, sx = 1.35f, sy = .04f, sz = .06f), 0xd9a441, gloss = .8f)
        ball(beam, 0f, .02f, 0f, .11f, .11f, .11f, 0xd9a441, gloss = 1f)
        listOf(-1f to mine, 1f to theirs).forEach { (side, list) ->
            val x = side * 1.3f * cos(lean); val y = 1.55f + side * 1.3f * sin(lean) - .55f
            rod(null, v(x, y + .55f, -.5f), v(x - .3f, y, -.5f), .01f, 0x8a8f9c)
            rod(null, v(x, y + .55f, -.5f), v(x + .3f, y, -.5f), .01f, 0x8a8f9c)
            D(Shapes.cylinder, M(null, x, y - .04f, -.5f, sx = .45f, sy = .05f, sz = .45f), 0xe9d3a8, gloss = .6f)
            list.take(3).forEachIndexed { i, c -> parcel(x - .17f + i * .19f, y, -.5f + (i % 2) * .1f, c, .62f, i.toFloat()) }
        }
        tag(-1.1f, .16f, .55f, .9f, "YOU ${mine.size}", 110f)
        tag(1.1f, .16f, .55f, .9f, "${first.uppercase()} ${theirs.size}", 100f)
        person(null, -1.75f, -1f, ry = .6f, dress = person.colour)
    }
}

private val STANDING = listOf(-1.85f to .25f, -1f to -1.7f, 1f to -1.7f, 1.85f to .25f)

/** The people in your work round a fountain, a marker over anyone who owes you something. */
class PeopleWorld(private val people: List<PersonSpot>) : WorkScene("people") {
    override val pose = pose(10f, .55f, .6f, -.4f)
    override val start = 0f to 1.4f
    override val ground = meadowGround(paved(0f, -.3f, 2.6f, 2f, 0xd9bd8c))
    override val description = if (people.isEmpty()) "A fountain" else "Round a fountain: " + people.take(4).joinToString(", ") { it.name }

    override fun build(s: Stage) = with(s) {
        around(-4f)
        D(Shapes.cylinder, M(null, 0f, 0f, -.5f, sx = .66f, sy = .18f, sz = .66f), 0xcfc8ba)
        D(Shapes.disc, M(null, 0f, .19f, -.5f, sx = .5f), 0x7cc4e8, em = .3f, gloss = .8f)
        D(Shapes.cylinder, M(null, 0f, .18f, -.5f, sx = .1f, sy = .55f, sz = .1f), 0xcfc8ba)
        D(Shapes.disc, M(null, 0f, .75f, -.5f, sx = .28f), 0xcfc8ba)
    }

    override fun draw(s: Stage) = with(s) {
        if (!reduced && rnd() < .5f) puff(v(0f, .82f, -.5f), 2, .35f, 1.2f, -3f, .8f, 0xbfe6ff, .08f)
        people.take(4).forEachIndexed { i, p ->
            val (x, z) = STANDING[i]
            person(null, x, z, ry = -x * .3f, dress = p.colour, wave = i == 0)
            tag(x, .12f, z + .55f, .8f, p.name.substringBefore(' ').uppercase(), 110f)
            if (p.open > 0) gem(x, 1.6f, z, 0x4f8fd8)
        }
    }

    override fun hits(s: Stage): List<Hit> = people.take(4).mapIndexed { i, p -> open(STANDING[i].first, .8f, STANDING[i].second, "person:${p.id}", 38f) }
}

/** A standing stone for each decision: a marker while it waits to be confirmed, a tick once it is. */
class DecisionsWorld(private val confirmed: List<Boolean>) : WorkScene("decisions") {
    override val pose = pose(9.6f, .42f, .6f, -.4f)
    override val start = 0f to .95f
    override val ground = meadowGround(paved(0f, -.3f, 2.7f, 1.5f, 0xcfc3a8))
    override val description = "Standing stones: ${confirmed.count { it }} confirmed, ${confirmed.count { !it }} to confirm"

    override fun build(s: Stage) = with(s) { around(-4f); path(listOf(-3f to .9f, 0f to .4f, 3f to .9f), .45f) }

    override fun draw(s: Stage) = with(s) {
        confirmed.take(4).forEachIndexed { i, ok ->
            val x = -1.8f + i * 1.2f; val z = -.6f - (i % 2) * .35f; val turned = (i - 1.5f) * -.08f
            D(Shapes.box, M(null, x, .55f, z, 0f, turned, 0f, .42f, .55f, .11f), 0xd8d2c4, rim = .3f)
            D(Shapes.cylinder, M(null, x, 1.1f, z + .11f, -PI / 2, turned, 0f, .42f, .22f, .42f), 0xd8d2c4)
            for (k in 0 until 3) D(Shapes.box, M(null, x, .82f - k * .14f, z + .125f, 0f, turned, 0f, .26f - k * .03f, .018f, .005f), 0x8a8472)
            if (ok) {
                D(Shapes.disc, M(null, x, .33f, z + .135f, PI / 2, 0f, 0f, .15f), 0x3f9a52, em = .5f)
                rod(null, v(x - .07f, .33f, z + .15f), v(x - .02f, .28f, z + .15f), .018f, 0xffffff, em = 1f)
                rod(null, v(x - .02f, .28f, z + .15f), v(x + .08f, .39f, z + .15f), .018f, 0xffffff, em = 1f)
            } else gem(x, 1.45f, z, 0xf2a33a)
        }
    }
}

/** Pages circling a question. */
class AskWorld(private val thinking: Boolean = false) : WorkScene("ask") {
    override val pose = pose(7f, .3f, .95f, 0f)
    override val start = 0f to .35f
    override val ground = meadowGround(paved(0f, 0f, 2f, 1.4f, 0xd9bd8c))
    override val prop = Prop.LANTERN
    override val description = "Pages circling a lantern"

    override fun build(s: Stage) = with(s) { around(-3.4f, flowers = false); flowers(2.2f, .9f) }

    override fun draw(s: Stage) = with(s) {
        val dots = intArrayOf(0x5b5bd6, 0x1f9d8b, 0xe8833a)
        val speed = if (thinking) 1.6f else .35f
        for (i in 0 until 5) {
            val a = tm * speed + i * TAU / 5
            val m = M(null, sin(a) * 1.45f, 1.35f + sin(tm * 1.4f + i) * .12f, cos(a) * .7f - .25f, -.1f, sin(a) * -.4f, 0f)
            D(Shapes.box, M(m, sx = .2f, sy = .27f, sz = .008f), 0xfbf6ec, em = .45f)
            for (k in 0 until 4) D(Shapes.box, M(m, 0f, .14f - k * .09f, .012f, sx = .13f, sy = .01f, sz = .002f), 0x9a94b8, em = .4f)
            ball(m, .13f, .2f, .02f, .05f, .05f, .02f, dots[i % 3], em = .7f)
        }
    }
}

/** A sealed stack on a table: the brief, ready to send. */
class BriefWorld(private val title: String = "") : WorkScene("brief") {
    override val pose = pose(6.4f, .55f, .75f, 0f, near = .86f)
    override val start = 1.1f to .4f
    override val ground = meadowGround(paved(0f, 0f, 1.7f, 1.3f, 0xd9bd8c))
    override val description = "A sealed document on a table" + if (title.isEmpty()) "" else ": $title"

    override fun build(s: Stage) = with(s) { around(-3.4f, flowers = false); border(-2f, 1f, .6f, .5f, 12, listOf(Bloom.DAISY, Bloom.TULIP)) }

    override fun draw(s: Stage) = with(s) {
        table(0f, .7f, -.1f, 1f, .6f)
        for (i in 0 until 5) paper(-.15f + sin(i * 9f) * .02f, .77f + i * .025f, -.1f, sin(i * 5f) * .06f, s = 1.5f)
        D(Shapes.disc, M(null, .02f, .9f, .1f, sx = .09f), 0xd9453b, em = .5f)
        lamp(-1.6f, -.6f, 1.3f)
        D(POT, M(null, .75f, .76f, -.4f, sx = .17f), 0x8a66cc)
        D(Shapes.leaf, M(null, .75f, 1f, -.4f, 1.3f, tm * .2f, 0f, .12f, .1f, .2f), 0x5aa64c)
    }
}

private val DAYS = listOf("MON", "TUE", "WED", "THU", "FRI")
private val DAY_COLOURS = intArrayOf(0x5b5bd6, 0x1f9d8b, 0xe8833a, 0xf2bc55, 0xc2417a)

/** The week as five stacks, one block for each thing finished that day. */
class WeekWorld(private val done: List<Int>) : WorkScene("week") {
    override val pose = pose(9.2f, .42f, .8f, -.3f)
    override val start = -2.35f to .8f
    override val ground = meadowGround(paved(0f, -.3f, 2.7f, 1.4f, 0xd9bd8c))
    override val description = "The week: " + DAYS.indices.joinToString(", ") { "${DAYS[it]} ${done.getOrElse(it) { 0 }}" } + " finished"

    override fun build(s: Stage) = with(s) { around(-4f) }

    override fun draw(s: Stage) = with(s) {
        DAYS.forEachIndexed { i, day ->
            val x = -1.5f + i * .75f
            for (k in 0 until done.getOrElse(i) { 0 }.coerceAtMost(8)) D(Shapes.box, M(null, x, .14f + k * .27f, -.5f, sx = .26f, sy = .12f, sz = .24f), DAY_COLOURS[i], rim = .4f)
            tag(x, .14f, .05f, .6f, day, 120f, .2f)
        }
        rod(null, v(2.45f, 0f, -.7f), v(2.45f, 2f, -.7f), .03f, 0x70492c)
        D(Shapes.box, M(null, 2.72f, 1.82f, -.7f, 0f, if (reduced) 0f else sin(t * 3f) * .2f, 0f, .27f, .16f, .008f), 0x3f9a52, em = .4f)
    }
}

/** The booking board and its clock: gold squares are free. */
class ScheduleWorld(private val slots: Int, private val picked: Int) : WorkScene("schedule") {
    override val pose = pose(8.6f, .3f, .95f, -.5f)
    override val start = 1.2f to .6f
    override val ground = meadowGround(paved(0f, -.1f, 2.1f, 1.4f, 0xd9bd8c))
    override val description = if (slots == 0) "A booking board with no free times" else "A booking board with $slots free times"

    override fun build(s: Stage) = with(s) {
        around(-3.8f, flowers = false); border(-2.5f, 1f, .6f, .6f, 12, listOf(Bloom.DAISY, Bloom.TULIP))
        for (x in floatArrayOf(-1.5f, .6f)) rod(null, v(x, 0f, -.9f), v(x, 2.3f, -.9f), .06f, 0x70492c)
        D(Shapes.box, M(null, -.45f, 1.5f, -.9f, sx = 1.15f, sy = .85f, sz = .05f), 0xc99a63)
    }

    override fun draw(s: Stage) = with(s) {
        val free = listOf(6, 2, 13, 19, 9, 16)
        for (c in 0 until 5) for (r in 0 until 4) {
            val cell = c * 4 + r
            val index = free.indexOf(cell).takeIf { it in 0 until slots }
            val colour = when { index != null && index == picked -> 0x3f9a52; index != null -> 0xffd15c; (c + r * 2) % 3 != 0 -> 0xfbf6ec; else -> 0xb9b3d6 }
            D(Shapes.box, M(null, -1.25f + c * .4f, 2.05f - r * .36f, -.83f, sx = .17f, sy = .15f, sz = .01f), colour, em = if (index != null) .6f else .15f)
        }
        D(Shapes.disc, M(null, 1.45f, 1.9f, -.7f, PI / 2, 0f, 0f, .42f), 0xfff8e4, em = .4f)
        D(Shapes.ring, M(null, 1.45f, 1.9f, -.69f, sx = .43f, sy = .43f, sz = .4f), 0xb5562f)
        rod(null, v(1.45f, 1.9f, -.66f), v(1.45f, 2.18f, -.66f), .02f, 0xe5484d)
        val a = if (reduced) 1f else t * .4f
        rod(null, v(1.45f, 1.9f, -.65f), v(1.45f + sin(a) * .3f, 1.9f + cos(a) * .3f, -.65f), .018f, 0x3a2a1a)
    }
}

/** A notice board with the page pinned up: what the other person will see. */
class ShareWorld(private val title: String, private val colour: Int = 0x5b5bd6) : WorkScene("share") {
    override val pose = pose(7.6f, .28f, 1.2f, -.5f)
    override val start = 1.15f to .9f
    override val ground = meadowGround(paved(0f, -.1f, 2.1f, 1.4f, 0xd9bd8c))
    override val description = "A notice board headed $title"

    override fun build(s: Stage) = with(s) {
        around(-3.8f, flowers = false)
        border(-2.3f, .9f, .6f, .6f, 12, listOf(Bloom.DAISY, Bloom.TULIP)); border(2.4f, .9f, .6f, .6f, 12, listOf(Bloom.GOLD, Bloom.BLUE))
        for (x in floatArrayOf(-1.25f, 1.25f)) rod(null, v(x, 0f, -.8f), v(x, 2.35f, -.8f), .065f, 0x70492c)
        D(Shapes.box, M(null, 0f, 1.55f, -.8f, sx = 1.35f, sy = .85f, sz = .05f), 0xc99a63)
        D(Shapes.box, M(null, 0f, 2.48f, -.8f, sx = 1.45f, sy = .08f, sz = .1f), 0x8b4a3a)
    }

    override fun draw(s: Stage) = with(s) {
        tag(0f, 2.05f, -.73f, 1.95f, title, 84f, .36f, 0xfbf6ec)
        val pins = listOf(-.75f to 1.45f, 0f to 1.45f, .75f to 1.45f, -.38f to 1.02f, .38f to 1.02f)
        pins.forEachIndexed { i, (x, y) ->
            val swing = if (reduced) 0f else sin(t * 1.1f + i * 1.7f) * .07f
            D(Shapes.box, M(null, x, y, -.73f, 0f, 0f, swing, .31f, .18f, .008f), PAGES[i], em = .25f)
            for (k in 0 until 3) D(Shapes.box, M(null, x, y + .07f - k * .07f, -.718f, 0f, 0f, swing, .2f, .01f, .002f), 0x8a8472)
            ball(null, x, y + .17f, -.71f, .035f, .035f, .03f, colour, em = .4f)
        }
    }
}

/** Home: a hut behind a fence. */
class SettingsWorld : WorkScene("settings") {
    override val pose = pose(8.4f, .42f, .9f, -.4f)
    override val start = 1.4f to .9f
    override val ground = meadowGround(paved(0f, -.2f, 2.2f, 1.5f, 0xd9bd8c))
    override val description = "A small house behind a fence"

    override fun build(s: Stage) = with(s) {
        around(-3.8f); hut(-.4f, -1.2f, 1.1f)
        fence(-3f, -1.9f, .6f); fence(1.6f, 3f, .6f)
    }

    override fun draw(s: Stage) = with(s) { person(null, -1.45f, .8f, ry = .5f, dress = 0xc9744f, hat = 0xd9b46a) }
}
