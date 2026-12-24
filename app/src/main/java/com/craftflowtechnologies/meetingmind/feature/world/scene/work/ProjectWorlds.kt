package com.craftflowtechnologies.meetingmind.feature.world.scene.work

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
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage

private val TOWN_LOTS = listOf(-1.2f to -2.55f, 1.2f to -2.55f, -2.05f to 0f, 2.05f to 0f)

/**
 * The home: up to four projects as houses, the next meeting on a table under the clock, and the
 * red postbox with what is waiting to be sorted. It is the same town by day and by night; nothing
 * that needs the person goes dark with it.
 */
class TownWorld(
    private val houses: List<HouseItem>,
    private val next: String? = null,
    private val inbox: Int = 0,
    /** What is due today or late, as parcels in the square. */
    private val due: List<ParcelItem> = emptyList(),
    /** Zuri says how to pick things up, until the person has done it once. */
    hint: Boolean = false
) : WorkScene("town") {
    override val greeting = if (hint && due.isNotEmpty()) "Hold a parcel. Drop it on the clock when it's done." else null
    override val pose = pose(14.8f, .62f, .5f, -.7f, near = .6f)
    override val start = .1f to 1.55f
    override val ground = meadowGround(paved(0f, -.4f, 2.1f, 2f, 0xd9bd8c))
    override val description = buildString {
        append(if (houses.isEmpty()) "A town with no houses yet" else "A town: " + houses.joinToString(", ") { it.name })
        next?.let { append(". Next meeting $it") }
        if (inbox > 0) append(". $inbox in the postbox")
        if (due.isNotEmpty()) append(". ${due.size} to do in the square")
    }

    override fun build(s: Stage) = with(s) {
        path(listOf(.1f to 5f, 0f to 2.6f, 0f to .4f, 0f to -2.2f))
        path(listOf(0f to .2f, -1.7f to .6f)); path(listOf(0f to .2f, 1.7f to .6f))
        path(listOf(0f to -.9f, -1.6f to -1.9f)); path(listOf(0f to -.9f, 1.6f to -1.9f))
        around(-4.4f)
        D(Shapes.box, M(null, 0f, 1.35f, -3.4f, sx = .5f, sy = 1.35f, sz = .42f), 0xf0dbb0, rim = .2f)
        D(PYRAMID, M(null, 0f, 2.7f, -3.4f, 0f, PI / 4, 0f, .9f, .85f, .82f), 0xb5562f)
        D(Shapes.box, M(null, 0f, .45f, -2.96f, sx = .18f, sy = .45f, sz = .02f), 0x6d4526)
        lamp(-1f, 1.9f, 1f); lamp(1f, 1.9f, 1f)
    }

    override fun draw(s: Stage) = with(s) {
        D(Shapes.disc, M(null, 0f, 2.15f, -2.96f, PI / 2, 0f, 0f, .32f), 0xfff8e4, em = .45f)
        rod(null, v(0f, 2.15f, -2.93f), v(.17f, 2.25f, -2.93f), .022f, 0x3a2a1a)
        rod(null, v(0f, 2.15f, -2.92f), v(0f, 2.42f, -2.92f), .012f, 0xe5484d)
        houses.take(TOWN_LOTS.size).forEachIndexed { i, p ->
            val (x, z) = TOWN_LOTS[i]
            // Lanterns on the two front houses only, where they are not hidden.
            val top = house(x, z, p, .82f, lanterns = i >= 2)
            val name = p.name.substringBefore(' ').uppercase()
            tag(x, .12f, z + .72f, .95f, name, if (name.length > 7) 84f else 104f)
            if (p.health == Health.LATE) gem(x - .4f, top + .6f, z)
            if (p.clash) gem(x + .4f, top + .5f, z, 0xf2a33a)
        }
        next?.let { time ->
            D(Shapes.cylinder, M(null, 0f, 0f, -.75f, sx = .06f, sy = .55f, sz = .06f), 0x6e4a33)
            D(Shapes.disc, M(null, 0f, .56f, -.75f, sx = .55f), 0xa9794c)
            for (i in 0 until 3) {
                val b = i / 3f * TAU + .5f
                D(Shapes.cylinder, M(null, cos(b) * .75f, 0f, -.75f + sin(b) * .55f, sx = .14f, sy = .28f, sz = .14f), 0x8b5a36)
                paper(cos(b) * .28f, .58f, -.75f + sin(b) * .22f, b, s = .7f)
            }
            tag(0f, 1.15f, -.75f, 1.2f, time.uppercase(), 76f, bg = 0xffd15c)
        }
        D(Shapes.box, M(null, -.95f, .4f, 1.3f, 0f, .3f, 0f, .24f, .3f, .2f), 0xd9453b, gloss = .6f)
        D(Shapes.cylinder, M(null, -.95f, .7f, 1.1f, PI / 2, .3f, 0f, .24f, .4f, .24f), 0xd9453b, gloss = .6f)
        D(Shapes.box, M(null, -.89f, .55f, 1.52f, 0f, .3f, 0f, .14f, .025f, .008f), 0x3a1a1a)
        if (inbox > 0) tag(-.95f, 1.25f, 1.3f, .5f, "$inbox", 140f, .34f, 0xffd15c)
        person(null, 1.05f, 1.15f, ry = -.6f, dress = 0x2f6f9f, hat = 0xd9b46a, wave = true)
        butterfly(-1.8f, 1.6f, -1f, 1, 0xffb13c); butterfly(2f, 1.4f, 1f, 2, 0x8fb4ff)
    }

    override fun hits(s: Stage): List<Hit> = buildList {
        houses.take(TOWN_LOTS.size).forEachIndexed { i, p -> add(open(TOWN_LOTS[i].first, .8f, TOWN_LOTS[i].second, "project:${p.id}")) }
        if (next != null) add(open(0f, .6f, -.75f, "next", 42f))
        add(open(0f, 2.1f, -3.2f, "meetings", 40f))
        add(open(-.95f, .6f, 1.3f, "inbox", 36f))
        add(open(1.05f, .9f, 1.15f, "add", 34f))
    }

    override fun things(s: Stage): List<Thing> = due.take(3).mapIndexed { i, p -> carried(p, -.42f + i * .42f, .5f + (i % 2) * .16f, .8f, i * .4f) }

    /** The clock keeps what is finished. */
    override fun zones(s: Stage, thing: String): List<Zone> = listOf(Zone("done", v(0f, .5f, -2.6f), "Done", 80f))
}

private val STREET = listOf(-1.75f to -.2f, 0f to -.9f, 1.75f to -.2f)

/** Three projects side by side, with the bare frame that shows what is left of each. */
class ProjectsWorld(private val houses: List<HouseItem>) : WorkScene("projects") {
    override val pose = pose(11.8f, .42f, 1.05f, -.3f, near = .68f)
    override val start = .85f to 1.05f
    override val ground = meadowGround(paved(0f, -.3f, 3f, 1.9f, 0xd6bb8d))
    override val description = "Project houses: " + houses.joinToString(", ") { if (it.locked) "${it.name}, locked" else "${it.name}, ${it.done} of ${it.total} done" }

    override fun build(s: Stage) = with(s) { path(listOf(0f to 5f, 0f to 1.2f)); around(-3.6f) }

    override fun draw(s: Stage) = with(s) {
        houses.take(STREET.size).forEachIndexed { i, p ->
            val (x, z) = STREET[i]
            val top = house(x, z, p, .95f, scaffold = true)
            tag(x, .14f, z + .82f, 1.05f, p.name.substringBefore(' ').uppercase())
            if (p.health == Health.LATE) gem(x, top + 1f, z)
        }
        person(null, -2.6f, 1.4f, ry = .7f, dress = 0xf2a33a, hat = 0xffd12e)
    }

    override fun hits(s: Stage): List<Hit> =
        houses.take(STREET.size).mapIndexed { i, p -> open(STREET[i].first, 1f, STREET[i].second, "project:${p.id}", 52f) }
}

/**
 * One project: its house with a crane beside it, and a signpost while the notes disagree. A new
 * floor drops in when something gets done. A locked project is a house behind a rail.
 */
class ProjectWorld(
    private val project: HouseItem,
    private val clash: ClashSign? = null,
    /** Open tasks, as blocks waiting beside the house. */
    private val blocks: List<ParcelItem> = emptyList()
) : WorkScene("project_${project.id}") {
    override val pose = pose(11.4f, .36f, 1.4f, -.4f)
    override val start = 1.4f to .55f
    override val ground = meadowGround(paved(-.2f, -.4f, 2.3f, 1.8f, 0xd6bb8d))
    override val description = if (project.locked) "${project.name}, locked: a house behind a rail" else buildString {
        append("${project.name}: a house with ${project.done} of ${project.total} floors built")
        clash?.let { append(if (it.picked == null) ". A signpost points to ${it.first} and to ${it.second}" else ". Settled") }
    }

    override fun build(s: Stage) = with(s) {
        around(-3.8f, flowers = false)
        border(-2.6f, 1.8f, .8f, .7f, 20, listOf(Bloom.DAISY, Bloom.TULIP, Bloom.BLUE))
        border(2.7f, 1.6f, .8f, .7f, 18, listOf(Bloom.GOLD, Bloom.LAVENDER))
    }

    override fun draw(s: Stage) = with(s) {
        house(-.35f, -.6f, project, 1.35f, scaffold = true)
        rod(null, v(1.85f, 0f, -1.4f), v(1.85f, 3.5f, -1.4f), .07f, 0xf2bc55)
        rod(null, v(2.3f, 3.4f, -1.4f), v(-.2f, 3.4f, -1.4f), .05f, 0xf2bc55)
        D(Shapes.box, M(null, 2.3f, 3.25f, -1.4f, sx = .18f, sy = .18f, sz = .18f), 0x6d4526)
        val hook = 2.95f + if (reduced) 0f else sin(t * 1.3f) * .08f
        rod(null, v(.35f, 3.4f, -1.4f), v(.35f, hook, -1.4f), .01f, 0x3a2a1a)
        D(Shapes.box, M(null, .35f, hook - .1f, -1.4f, sx = .22f, sy = .12f, sz = .16f), project.colour, em = .2f)
        when {
            project.locked -> {
                D(Shapes.box, M(null, 0f, .5f, 1.1f, sx = 1.6f, sy = .05f, sz = .03f), 0xf2bc55, em = .4f)
                for (x in floatArrayOf(-1.6f, 0f, 1.6f)) rod(null, v(x, 0f, 1.1f), v(x, .7f, 1.1f), .04f, 0x70492c)
            }
            clash != null -> signpost(-1.6f, .55f, clash)
            else -> person(null, -1.5f, .75f, ry = .4f, dress = 0x2f8f6b)
        }
        drawFlights()
    }

    override fun shown(s: Stage, previous: com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene?) {
        val before = (previous as? ProjectWorld)?.project ?: return
        if (project.done > before.done && !s.byHand()) s.fly("block", v(1.6f, 1f, .35f), v(-.35f, 2.6f, -.6f), project.colour)
    }

    override fun hits(s: Stage): List<Hit> =
        if (clash != null && clash.picked == null && !project.locked) listOf(open(-1.6f, 1.2f, .55f, "clash", 48f)) else emptyList()

    override fun things(s: Stage): List<Thing> =
        if (project.locked) emptyList() else blocks.take(4).mapIndexed { i, p -> carried(p, 1.15f + (i % 2) * .58f, .15f + (i / 2) * .55f, 1f, .1f * i, block = true) }

    /** A block set on the house is a task done: the house grows a floor. */
    override fun zones(s: Stage, thing: String): List<Zone> = listOf(Zone("done", v(-.35f, 1f, .1f), "Done", 95f))
}

/** A bare plot: nothing has been made yet, and the sign says so. */
class EmptyWorld : WorkScene("empty") {
    override val pose = pose(10f, .48f, .6f, -.3f)
    override val start = 0f to .8f
    override val ground = meadowGround(paved(0f, -.3f, 1.8f, 1.4f, 0xd9bd8c))
    override val greeting = "Where shall we start?"
    override val description = "An empty plot with a frame for your first project"

    override fun build(s: Stage) = with(s) {
        around(-3.8f); path(listOf(0f to 5f, 0f to 1f))
        D(Shapes.box, M(null, 0f, .05f, -.9f, sx = .9f, sy = .06f, sz = .75f), 0xa89c8e)
    }

    override fun draw(s: Stage) = with(s) {
        for (a in floatArrayOf(-.8f, .8f)) for (b in floatArrayOf(-.65f, .65f)) rod(null, v(a, 0f, -.9f + b), v(a, .55f, -.9f + b), .022f, 0xc9a45a)
        for (b in floatArrayOf(-.65f, .65f)) rod(null, v(-.8f, .55f, -.9f + b), v(.8f, .55f, -.9f + b), .016f, 0xc9a45a)
        tag(0f, 1f, -.2f, 1.6f, "YOUR FIRST PROJECT", 74f)
        person(null, -1.6f, .6f, ry = .6f, dress = 0xf2a33a, hat = 0xffd12e, wave = true)
    }

    override fun hits(s: Stage): List<Hit> = listOf(open(0f, .4f, -.9f, "add", 60f))
}
