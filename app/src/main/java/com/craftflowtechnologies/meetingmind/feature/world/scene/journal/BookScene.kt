package com.craftflowtechnologies.meetingmind.feature.world.scene.journal

import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.Mat
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Paint2D
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.ease
import com.craftflowtechnologies.meetingmind.feature.world.engine.lerp
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.engine.wrap
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.JournalData
import com.craftflowtechnologies.meetingmind.feature.world.scene.PageItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap

/** The open book. Each page stands up off the paper; swiping turns it. */
class BookScene(data: JournalData) : PageScene(data) {
    override val pose = Pose(ty = 1.2f, tz = 0f, dist = 11.7f, pitch = .46f)
    override val turn = .9f
    override val tilt = .25f
    override val shadowSize = 5.5f
    override val companionScale = .55f
    override val start = .1f to 1.25f
    override val ground = stageGround()
    override val description = page?.let {
        if (it.sealed) "A sealed page from ${it.dateLabel}" else "The book open at “${it.title}”, ${it.dateLabel}"
    } ?: "Your journal, waiting for its first page"

    override fun companionAt() = Triple(.1f, .07f, 1.25f)
    override val swipes = true

    private var turnedFrom: PageItem? = null
    private var turnDirection = 1
    private var openedAt = 0f

    override fun shown(s: Stage, previous: WorldScene?) {
        super.shown(s, previous)
        val before = previous as? BookScene
        if (before == null) { openedAt = s.t; return }
        openedAt = before.openedAt
        if (before.page?.id == page?.id) { turnedFrom = before.turnedFrom; turnDirection = before.turnDirection }
        else if (before.page != null && !s.reduced) {
            turnedFrom = before.page
            turnDirection = if (data.index > before.data.index) 1 else -1
            s.hit("turn")
        }
    }

    override fun build(s: Stage) = with(s) { stageScenery() }

    override fun draw(s: Stage) = with(s) {
        val since = since("turn")
        val turning = if (turnedFrom != null && since != null && since < .95f && !reduced) since / .95f else null
        // While the page turns, the old one is shown until half way.
        val showing = if (turning != null && turning < .5f) turnedFrom else page
        val opened = spring("open", if (reduced || t - openedAt > .35f) 1f else 0f, from = 0f, k = 13f * 5f, d = 9f)
        val up = 95f * PI / 180f

        // a picnic blanket
        D(Shapes.box, M(null, 0f, -.135f, .3f, sx = 3.1f, sy = .02f, sz = 2.6f), 0xf2e6cc, rim = .04f)
        for (k in -3..3) {
            D(Shapes.box, M(null, k * 3.1f / 3.4f, -.112f, .3f, sx = .09f, sy = .004f, sz = 2.6f), 0xe2857a, noCast = true, rim = 0f)
            D(Shapes.box, M(null, 0f, -.108f, .3f + k * 2.6f / 3.4f, sx = 3.1f, sy = .004f, sz = .09f), 0xe8a08f, noCast = true, rim = 0f)
        }

        fun hinge(a: Float, y: Float = 0f): Mat = M(null, 0f, .02f + y, -1.45f, -a, 0f, 0f)
        val lift = lerp(.13f, -.02f, minOf(opened, 1f))
        val cover = COVERS[Math.floorMod(data.cover, COVERS.size)]
        // the covers and the pages still to be read
        D(Shapes.box, M(null, 0f, -.055f, .3f, sx = 2.42f, sy = .04f, sz = 1.86f), cover.second, gloss = .35f)
        for (i in 0 until 4) D(Shapes.box, M(null, 0f, -.012f + i * .014f, .3f, sx = 2.3f - i * .004f, sy = .006f, sz = 1.77f + (i % 2) * .012f), if (i % 2 != 0) 0xe9dfc8 else 0xf6efdd)
        D(Shapes.box, M(null, 0f, .052f, .3f, sx = 2.27f, sy = .012f, sz = 1.73f), 0xfbf6ea, rim = .04f)
        val back = hinge(minOf(opened, 1f) * up, lift)
        D(Shapes.box, M(back, 0f, .035f, 1.89f, sx = 2.42f, sy = .035f, sz = 1.97f), cover.second, gloss = .35f)
        D(Shapes.box, M(back, 0f, -.02f, 1.88f, sx = 2.27f, sy = .018f, sz = 1.91f), 0xfbf6ea, rim = .04f)
        D(Shapes.box, M(null, 1.55f, .06f, 2.12f, .5f, 0f, 0f, .11f, .012f, .3f), 0xc8553d)
        for (x in floatArrayOf(-2.3f, 2.3f)) D(Shapes.cylinder, M(null, x, .04f, -1.45f, 0f, 0f, PI / 2, .05f, .1f, .05f), 0xd9b66a, gloss = 1f)

        if (opened > .6f) {
            val inner = M(back, 0f, -.045f, 1.88f, PI / 2, 0f, 0f)
            picture(inner, "page|${showing?.id}|${showing?.title}|${showing?.text?.take(160)}|${showing?.sealed}|${showing?.mood}|${data.pages.size}", 4.34f, 3.6f, em = .7f, pxWidth = 640, pxHeight = 530, paint = backdrop(showing))
        } else {
            val owner = data.owner.ifBlank { "yours" }
            picture(M(back, 0f, .075f, 1.75f, -PI / 2, 0f, 0f), "cover|$owner", 3.6f, 2.9f, em = .4f, pxWidth = 600, pxHeight = 484) {
                strokeRect(14f, 14f, width - 28f, height - 28f, argb(0xd9b66a), 8f)
                text("Journal", width / 2, height * .45f, 100f, argb(0xd9b66a), Face.SERIF)
                text(owner, width / 2, height * .66f, 52f, argb(0xd9b66a), Face.HAND)
            }
        }
        for (i in 0 until 6) D(Shapes.box, M(null, 0f, .066f, .15f + i * .3f, sx = 1.95f, sy = .001f, sz = .008f), 0xcdd6e6, noCast = true, rim = 0f)

        // a page in the middle of turning curls as it goes
        if (turning != null) {
            val e = ease(clamp(turning, 0f, 1f))
            val a = (if (turnDirection > 0) e else 1 - e) * up
            val curl = sin(e * PI) * .13f * turnDirection
            var segment = hinge(a, .06f + sin(e * PI) * .05f)
            for (i in 0 until 6) {
                segment = M(segment, 0f, 0f, 0f, if (i > 0) curl else 0f, 0f, 0f)
                D(Shapes.box, M(segment, 0f, 0f, .29f, sx = 2.26f, sy = .007f, sz = .3f), 0xfffaf0, em = .14f)
                D(Shapes.box, M(segment, 0f, .011f, .29f, sx = 1.9f, sy = .002f, sz = .01f), 0xcfc6b4, noCast = true)
                segment = M(segment, 0f, 0f, .575f)
            }
        }
        if (opened > .5f) popups(inside = false, folded = turning != null && turning < .6f || opened < .55f)
        val posy = proto("book-posy") { border(0f, 0f, .4f, .4f, 9, listOf(Bloom.DAISY, Bloom.GOLD, Bloom.LAVENDER)) }
        stamp(posy, M(null, -2.95f, -.1f, 1.5f)); stamp(posy, M(null, 3f, -.1f, -.9f))
        butterfly(-2.6f, 1.6f, .5f, 0, 0xffb13c); butterfly(2.6f, 2.3f, -.8f, 1, 0x8fb4ff)
    }

    /** The scene painted behind the pop-ups: the day's sky, its name and the first words. */
    private fun backdrop(p: PageItem?): Paint2D.() -> Unit = {
        val sky = skyOf(p)
        val colours = when (sky) {
            DayTime.DAY -> intArrayOf(0x7cc0ee, 0xcfeaf6, 0xfdeec4)
            DayTime.DUSK -> intArrayOf(0x57518f, 0xc9729a, 0xffc184)
            DayTime.NIGHT -> intArrayOf(0x141a4a, 0x35356f, 0x6f5a92)
        }
        val w = width; val h = height
        gradient(0f, 0f, w, h, intArrayOf(argb(colours[0]), argb(colours[1]), argb(colours[2])))
        if (sky == DayTime.NIGHT) for (i in 0 until 60) circle((i * 137) % w, (i * 71) % (h * .65f), 1f + (i % 3) * .7f, argb(0xffffff, .3f + (i % 5) * .14f))
        circle(w * .9f, h * .11f, w * .034f, argb(if (sky == DayTime.NIGHT) 0xf4efd0 else if (sky == DayTime.DUSK) 0xffd590 else 0xfff3b8))
        val tones = when (sky) {
            DayTime.NIGHT -> intArrayOf(0x2b3566, 0x1f2a50)
            DayTime.DUSK -> intArrayOf(0x8a5f8f, 0x5f4a72)
            DayTime.DAY -> intArrayOf(0xa5cf8e, 0x7db46c)
        }
        val seed = Math.floorMod((p?.id ?: "").hashCode(), 7)
        listOf(floatArrayOf(.72f, .13f, 1.7f, 0f), floatArrayOf(.84f, .1f, 2.9f, 2f)).forEachIndexed { i, hill ->
            val (y, amp, frequency, phase) = hill
            val points = ArrayList<Float>()
            points += 0f; points += h
            var x = 0f
            while (x <= w) { points += x; points += h * y - kotlin.math.sin(x / w * frequency * PI + phase + seed) * h * amp; x += 8f }
            points += w; points += h
            polygon(points.toFloatArray(), argb(tones[i]))
        }
        val ink = argb(if (sky == DayTime.DAY) 0x233a3f else 0xfdf6e4)
        val title = when { p == null -> "Your first page"; p.sealed -> "Sealed"; else -> p.title.ifBlank { "Untitled" } }
        text((p?.dateLabel ?: "").uppercase(), w / 2, 44f, 26f, ink, Face.SANS)
        val titleLines = wrap(title, 54f, Face.SERIF, w - 60f, 2)
        titleLines.forEachIndexed { i, line -> text(line, w / 2, 102f + i * 56, 54f, ink, Face.SERIF) }
        val words = when {
            p == null -> "Write or speak, and watch it stand up off the paper."
            p.sealed -> "It will wait for you."
            else -> p.text.replace('\n', ' ')
        }
        val top = 106f + titleLines.size * 54
        val photo = p?.takeIf { !it.sealed }?.photos?.firstOrNull()
        val hasPhoto = photo != null && run {
            roundRect(34f, h * .42f - 8f, 186f, 172f, 4f, argb(0xffffff))
            image(photo, 42f, h * .42f, 170f, 126f)
        }
        val lines = wrap(words, 40f, Face.HAND, w - if (hasPhoto) 270f else 130f, if (p?.sealed == true) 2 else if (titleLines.size > 1) 2 else 3)
        lines.forEachIndexed { i, line -> text(line, w / 2 + if (hasPhoto) 100f else 0f, (if (p?.sealed == true) top + 232 else top) + i * 38, 40f, ink, Face.HAND) }
        if (p?.sealed == true) {
            circle(w / 2, h * .62f, 52f, argb(0xa63f2c))
            strokeRect(w / 2 - 20, h * .62f - 4, 40f, 30f, argb(0xf6d6c8), 7f)
            line(floatArrayOf(w / 2 - 14, h * .62f - 6, w / 2 - 12, h * .62f - 17, w / 2, h * .62f - 22, w / 2 + 12, h * .62f - 17, w / 2 + 14, h * .62f - 6), argb(0xf6d6c8), 7f)
        }
    }

    override fun update(s: Stage, dt: Float) {
        val since = s.since("turn")
        if (since == null || since > 1f) weather(s, dt, wide = false)
    }

    override fun hits(s: Stage): List<Hit> {
        val p = page
        val sheet = if (p == null) Hit(v(0f, 1.6f, -1.6f), WorldTap(WorldTap.Kind.BOOK), 120f)
        else Hit(v(0f, 2.5f, -1.6f), WorldTap(WorldTap.Kind.PAGE, p.id), 96f)
        return motifHits(inside = false) + sheet
    }

    private companion object {
        val COVERS = listOf(0x3c7059 to 0x24493a, 0x3e5a8a to 0x243656, 0xb9925f to 0x8a6a3f, 0x3d3558 to 0x221d36, 0xb56a4a to 0x8a4730)
    }
}

/** Stepped inside a page: what it spoke of stands all around, under that day's sky. */
class InsideScene(data: JournalData) : PageScene(data) {
    override val pose = Pose(ty = 1.1f, tz = -1.3f, dist = 12f, pitch = .27f)
    override val tilt = .75f
    override val turn = .9f
    override val start = 0f to .9f
    override val ground = memoryGround()
    override val description = page?.let { "Inside “${it.title}”, ${it.dateLabel}" } ?: "Inside an empty page"

    override fun build(s: Stage) = with(s) {
        tree(Tree.OAK, -6.5f, -7f, 1.3f); tree(Tree.ACACIA, 6.5f, -8f, 1.4f); tree(Tree.FRUIT, 8f, -3f, 1f)
    }

    override fun draw(s: Stage) = with(s) {
        butterfly(-2f, 1.4f, .5f, 0, 0xffb13c); butterfly(2.2f, 1.7f, -1f, 1, 0x8fb4ff)
        popups(inside = true, folded = false)
    }

    override fun update(s: Stage, dt: Float) {
        weather(s, dt, wide = true)
        if (motifs.none { it.motif.weather != null } && s.rnd() < dt * 5f)
            s.emit(v(s.rnd(-4f, 4f), s.rnd(.2f, 2f), s.rnd(-4f, 2f)), v(s.rnd(-.1f, .1f), s.rnd(.05f, .2f), 0f), 0f, 3f, if (fixedTime == DayTime.DAY) 0xfff3b0 else 0xffd45e, .09f, 1)
    }

    override fun hits(s: Stage) = motifHits(inside = true)
}
