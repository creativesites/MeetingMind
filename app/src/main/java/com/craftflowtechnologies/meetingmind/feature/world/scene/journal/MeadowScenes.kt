package com.craftflowtechnologies.meetingmind.feature.world.scene.journal

import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.engine.wrap
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.JournalData
import com.craftflowtechnologies.meetingmind.feature.world.scene.PageItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import kotlin.math.abs

/** 0 heavy, 1 tired, 2 okay, 3 light. */
private val MOOD_COLOURS = intArrayOf(0x6f7fc4, 0xa98bd0, 0x7fc08a, 0xffb648)
private const val NO_MOOD = 0xb9a98a

/** A month as a meadow: a flower for every day written, in its mood's colour. */
class DaysScene(data: JournalData) : JournalScene(data) {
    override val pose = Pose(ty = 0f, tz = .1f, dist = 11f, pitch = 1.02f)
    override val turn = .9f
    override val tilt = .25f
    override val fixedTime = DayTime.DAY
    override val companionScale = .42f
    override val start = -1.6f to 2.5f
    override val ground = stageGround()
    override fun companionAt() = Triple(-1.6f, -.11f, 2.5f)

    private class Day(val number: Int, val key: String, val x: Float, val z: Float, val page: PageItem?)

    private val days: List<Day> = run {
        val year = data.month.take(4).toIntOrNull() ?: 2000
        val month = data.month.drop(5).take(2).toIntOrNull() ?: 1
        val calendar = java.util.GregorianCalendar(year, month - 1, 1)
        val first = (calendar.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
        val count = calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
        val byDate = data.pages.asReversed().associateBy { it.date }
        val rows = (first + count + 6) / 7
        List(count) { i ->
            val cell = first + i
            val key = "${data.month}-${(i + 1).toString().padStart(2, '0')}"
            Day(i + 1, key, (cell % 7 - 3) * .66f, (cell / 7 - (rows - 1) / 2f) * .74f, byDate[key])
        }
    }
    override val description = "The month as a meadow: ${days.count { it.page != null }} days written"

    override fun build(s: Stage) = with(s) { stageScenery() }

    override fun draw(s: Stage) = with(s) {
        "MTWTFSS".forEachIndexed { i, letter ->
            picture(M(null, (i - 3) * .66f, 0f, -2.45f, -PI / 2, 0f, 0f), "weekday|$i$letter", .4f, .4f, pxWidth = 128, pxHeight = 128) {
                text(letter.toString(), width / 2, 90f, 80f, argb(0x6b5230))
            }
        }
        for (d in days) {
            val today = d.key == data.today; val future = d.key > data.today
            D(Shapes.cylinder, M(null, d.x, -.09f, d.z, sx = .31f, sy = .06f, sz = .31f), if (today) 0xffd15c else if (future) 0xc9b291 else 0xefe6d2, rim = .2f, em = if (today) .35f else 0f)
            picture(M(null, d.x, -.026f, d.z + if (d.page != null) .19f else .02f, -PI / 2, 0f, 0f), "day|${d.number}", .34f, .24f, em = .2f, pxWidth = 128, pxHeight = 90) {
                text(d.number.toString(), width / 2, 74f, 74f, argb(0x5a4a30))
            }
            val p = d.page ?: continue
            val colour = p.mood?.let { MOOD_COLOURS.getOrNull(it) } ?: NO_MOOD
            val sway = if (reduced) 0f else sin(t * 1.5f + d.number) * .015f
            val top = v(d.x + sway, .07f, d.z - .09f)
            for (i in 0 until 6) {
                val a = i / 6f * TAU + d.number
                ball(null, top.x + cos(a) * .11f, top.y, top.z + sin(a) * .11f, .09f, .04f, .09f, colour, em = .3f, rim = .5f)
            }
            ball(null, top.x, top.y + .04f, top.z, .07f, .06f, .07f, 0xffe27a, em = .45f)
            if (p.sealed) ball(null, top.x, top.y + .16f, top.z, .08f, .08f, .08f, 0xa63f2c, gloss = 1f)
        }
        butterfly(-2f, 1f, 1.5f, 0, 0xffb13c); butterfly(2.2f, 1.2f, -1f, 1, 0xc99bff)
    }

    override fun hits(s: Stage): List<Hit> = days.map {
        Hit(v(it.x, .15f, it.z), WorldTap(WorldTap.Kind.DAY, it.key), 24f)
    }
}

/** Photos and doodles from pages, pegged on a line; sealed pages hang as envelopes. */
class PhotosScene(data: JournalData) : JournalScene(data) {
    override val pose = Pose(ty = 1.35f, tz = 0f, dist = 11.4f, pitch = .16f)
    override val turn = .9f
    override val tilt = .25f
    override val fixedTime = DayTime.DAY
    override val companionScale = .55f
    override val start = -1.55f to 1.6f
    override val ground = stageGround()
    override fun companionAt() = Triple(-1.55f, -.11f, 1.6f)

    private class Peg(val page: PageItem, val photo: String?)

    private val pegs: List<Peg> = run {
        val photos = data.pages.filter { !it.sealed }.flatMap { p -> p.photos.map { Peg(p, it) } }.take(6)
        (photos + data.pages.filter { it.sealed }.map { Peg(it, null) }).take(9)
    }
    override val description = when (val n = pegs.count { it.photo != null }) {
        0 -> "A line waiting for your first photo"
        1 -> "One picture pegged on a line"
        else -> "$n pictures pegged on a line"
    }

    private fun spot(i: Int): V3 {
        val row = i / 3; val column = i % 3
        return v((column - 1) * 1.42f, 2.75f - row * 1.25f - if (column == 1) .14f else 0f, -.2f + row * .45f)
    }

    override fun build(s: Stage) = with(s) { stageScenery() }

    override fun draw(s: Stage) = with(s) {
        D(Shapes.box, M(null, 0f, -.135f, .8f, sx = 2.9f, sy = .02f, sz = 1.6f), 0xf2e6cc, rim = .04f)
        val rows = maxOf(2, (pegs.size + 2) / 3)
        for (row in 0 until rows) {
            val y = 3.45f - row * 1.25f; val z = -.2f + row * .45f
            for (side in floatArrayOf(-1f, 1f)) {
                D(Shapes.cylinder, M(null, side * 2.35f, 0f, z, sx = .05f, sy = y + .1f, sz = .05f), 0x70492c)
                D(Shapes.dot, M(null, side * 2.35f, y + .12f, z, sx = .1f), 0xd9a441, gloss = 1f)
            }
            var previous = v(-2.35f, y, z)
            for (i in 1..12) {
                val p = v(-2.35f + i * 4.7f / 12, y - sin(i / 12f * PI) * .16f, z)
                rod(null, previous, p, .01f, 0xe9dcc0)
                previous = p
            }
        }
        pegs.forEachIndexed { i, peg ->
            val at = spot(i)
            val swing = if (reduced) 0f else sin(t * 1.3f + i * 1.7f) * .05f
            val m = M(null, at.x, at.y + .6f, at.z, 0f, 0f, swing)
            D(Shapes.box, M(m, 0f, -.02f, 0f, sx = .05f, sy = .09f, sz = .04f), 0xc9a06a)
            D(Shapes.box, M(m, 0f, -.55f, 0f, sx = .55f, sy = .52f, sz = .02f), if (peg.photo == null) 0xefe4cc else 0xffffff, em = .15f)
            if (peg.photo == null) {
                D(Shapes.sphere, M(m, 0f, -.55f, .04f, sx = .16f, sy = .16f, sz = .05f), 0xa63f2c, gloss = .6f, em = .2f)
                return@forEachIndexed
            }
            picture(M(m, 0f, -.5f, .025f), "photo|${peg.photo}", .96f, .82f, em = .4f, pxWidth = 256, pxHeight = 220) {
                rect(0f, 0f, width, height, argb(0xd8d2c4))
                image(peg.photo, 0f, 0f, width, height)
            }
            picture(M(m, 0f, -1f, .025f), "caption|${peg.page.id}|${peg.page.dateLabel}", .96f, .17f, pxWidth = 256, pxHeight = 46) {
                text(peg.page.dateLabel, width / 2, 34f, 34f, argb(0x4a4038), Face.HAND)
            }
        }
        butterfly(-2.6f, 1.4f, 1f, 3, 0xff8fc4); butterfly(2.6f, 2.4f, .5f, 1, 0xffb13c)
    }

    override fun hits(s: Stage): List<Hit> = pegs.mapIndexed { i, peg ->
        val at = spot(i)
        Hit(v(at.x, at.y, at.z), WorldTap(WorldTap.Kind.PAGE, peg.page.id), 46f)
    }
}

/** The books on two shelves: a tap on a spine opens it. */
class ShelfScene(data: JournalData) : JournalScene(data) {
    override val pose = Pose(ty = 1.4f, tz = 0f, dist = 11.4f, pitch = .2f)
    override val turn = .9f
    override val tilt = .25f
    override val fixedTime = DayTime.DAY
    override val companionScale = .55f
    override val start = -1.5f to 1.1f
    override val ground = stageGround()
    override fun companionAt() = Triple(-1.5f, -.11f, 1.1f)
    override val description = "Your shelf: " + data.books.joinToString { "${it.name}, ${it.pages} pages" }.ifEmpty { "no books yet" }

    private val books = data.books.take(12)

    private fun spot(i: Int): V3 {
        val row = i / 6; val inRow = minOf(6, books.size - row * 6)
        return v((i % 6 - (inRow - 1) / 2f) * .62f, if (row == 0) 1.72f else .16f, -.18f)
    }

    override fun build(s: Stage) = with(s) { stageScenery() }

    override fun draw(s: Stage) = with(s) {
        D(Shapes.box, M(null, 0f, -.135f, .4f, sx = 2.9f, sy = .02f, sz = 1.7f), 0xf2e6cc, rim = .04f)
        for (y in floatArrayOf(.04f, 1.6f, 3.24f)) D(Shapes.box, M(null, 0f, y, -.3f, sx = 2.2f, sy = .08f, sz = .52f), 0x9d6a42, gloss = .3f)
        for (x in floatArrayOf(-2.2f, 2.2f)) D(Shapes.box, M(null, x, 1.6f, -.3f, sx = .09f, sy = 1.72f, sz = .54f), 0x8a5a36, gloss = .3f)
        D(Shapes.box, M(null, 0f, 1.6f, -.82f, sx = 2.2f, sy = 1.72f, sz = .04f), 0x6e4a33)
        books.forEachIndexed { i, book ->
            val at = spot(i)
            val colour = COVERS[Math.floorMod(book.cover, COVERS.size)]
            val h = 1.18f + Math.floorMod(book.name.hashCode(), 3) * .06f
            val pulled = since("book-${book.id}")?.let { if (reduced) 0f else maxOf(0f, .4f - it) * .4f } ?: 0f
            val m = M(null, at.x, at.y + pulled, at.z)
            D(Shapes.box, M(m, 0f, h / 2, 0f, sx = .25f, sy = h / 2, sz = .36f), colour, gloss = .3f, rim = .3f)
            D(Shapes.box, M(m, 0f, h - .03f, .005f, sx = .21f, sy = .035f, sz = .34f), 0xf4ecd8)
            for (k in floatArrayOf(.12f, .86f)) D(Shapes.box, M(m, 0f, h * k, .365f, sx = .25f, sy = .018f, sz = .008f), 0xd9b66a, gloss = 1f)
            val tall = (128 * h * .66f / .44f).toInt()
            // Spines read downwards, one word or so to a line.
            picture(M(m, 0f, h * .49f, .372f), "spine|${book.name}|${book.cover}", .44f, h * .66f, em = .4f, pxWidth = 128, pxHeight = tall) {
                val lines = wrap(book.name, 30f, Face.SERIF, width - 8f, 5)
                lines.forEachIndexed { line, words ->
                    val size = if (measure(words, 30f, Face.SERIF) > width - 8f) 30f * (width - 8f) / measure(words, 30f, Face.SERIF) else 30f
                    text(words, width / 2, height / 2 + (line - (lines.size - 1) / 2f) * 36f + 10f, size, argb(0xf3dfae), Face.SERIF)
                }
            }
        }
        D(Shapes.cylinder, M(null, 1.65f, 3.32f, -.3f, sx = .18f, sy = .4f, sz = .18f), 0xc9744f)
        stamp(proto("shelf-plant") { canopy(0f, 0f, 0f, .3f, intArrayOf(0x4a9446, 0x5ca94c), 30, .8f, .09f) }, M(null, 1.65f, 3.9f, -.3f))
        D(Shapes.box, M(null, -1.3f, 3.42f, -.3f, 0f, .2f, 0f, .4f, .1f, .3f), 0x4f7fb8)
        D(Shapes.sphere, M(null, -1.3f, 3.66f, -.3f, sx = .16f), 0xffe39a, em = .6f + env.night * .4f)
        butterfly(2.4f, 1.4f, .9f, 0, 0xffb13c)
    }

    override fun hits(s: Stage): List<Hit> = books.flatMapIndexed { i, book ->
        val at = spot(i)
        floatArrayOf(.25f, .65f, 1.05f).map { Hit(v(at.x, at.y + it, .2f), WorldTap(WorldTap.Kind.SPINE, book.id), 26f, id = "book-${book.id}") }
    }

    private companion object {
        val COVERS = intArrayOf(0x3c7059, 0x3e5a8a, 0xb9925f, 0x3d3558, 0xb56a4a)
    }
}
