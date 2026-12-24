package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.FoundMotif
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Weather
import com.craftflowtechnologies.meetingmind.feature.world.kit.motifsIn
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.PageScene

/** A little island that stands on a full page: something to look at, turn and touch, over the words. */
abstract class Vignette(private val wide: Float, private val tall: Float, private val lift: Float, private val tiltDown: Float) : WorldScene() {
    override val turn = 1.1f
    override val tilt = 0f
    override val finishing = false
    override val shadowSize get() = wide + 1.6f
    override val start = .05f to .62f

    override val pose get() = poseFor(1.7f)

    /** Stands far enough back that [wide] by [tall] fits whatever the view's shape. */
    override fun poseFor(aspect: Float): Pose {
        val fov = .62f
        val th = kotlin.math.tan(fov / 2)
        return Pose(tx = 0f, ty = lift, tz = 0f, dist = maxOf(wide / (th * aspect), tall / th), pitch = tiltDown, fov = fov)
    }

    internal fun Draw.island(rx: Float, rz: Float = rx * .62f) {
        D(ISLE, M(null, 0f, 0f, 0f, sx = rx, sy = .75f, sz = rz), 0xb57f54, rim = .3f)
        D(Shapes.disc, M(null, 0f, .006f, 0f, sx = rx * .99f, sy = 1f, sz = rz * .99f), 0x8dbf55, rim = .03f, noCast = true)
        val flecks = intArrayOf(0xffd23c, 0xff8fb3, 0xffffff, 0xb7a0ff)
        for (i in 0 until 22) {
            val a = i * 2.4f; val k = .55f + (i % 5) * .09f
            D(Shapes.pebble, M(null, cos(a) * rx * k, .02f, sin(a) * rz * k, 0f, i.toFloat(), 0f, .05f, .028f, .045f), flecks[i % 4], em = .3f, noCast = true)
        }
    }

    /** A wobble just after [id] was touched. */
    internal fun Stage.poked(id: String): Float {
        val since = since(id) ?: return 0f
        return if (reduced || since > .62f) 0f else (1 - since * 1.6f) * sin(since * 20f) * .16f
    }

    internal fun Stage.grow(id: String): Float = spring("grow-$id", 1f, from = 0f, k = 66f, d = 8.4f)

    internal fun Stage.standUp(motifs: List<FoundMotif>, size: Float, flatSize: Float) {
        val slots = SLOTS[motifs.count { !it.motif.flat }.coerceIn(1, 5) - 1]
        var next = 0
        for (found in motifs) {
            val m = found.motif
            val grown = grow(m.id)
            val at = if (m.flat) 0f to .3f else slots[next++ % slots.size]
            val s = if (m.flat) flatSize else size
            if (grown < .02f) continue
            val wide = if (m.flat) s * grown else s
            m.build.invoke(this, M(null, at.first, .01f, at.second, 0f, 0f, poked("motif-${m.id}"), wide, s * maxOf(.02f, grown), wide))
        }
    }

    internal fun motifHits(motifs: List<FoundMotif>, size: Float, flatSize: Float): List<Hit> {
        val slots = SLOTS[motifs.count { !it.motif.flat }.coerceIn(1, 5) - 1]
        var next = 0
        return motifs.map { found ->
            val m = found.motif
            val at = if (m.flat) 0f to .3f else slots[next++ % slots.size]
            val s = if (m.flat) flatSize else size
            val up = if (m.flat) .1f else (if (m.sky) 1.3f else .55f) * s
            val line = found.line
            val says = if (line.isEmpty()) m.name else "“" + (if (line.length > 80) line.take(79).trimEnd() + "…" else line) + "”"
            Hit(v(at.first, up, at.second), radius = 44f, id = "motif-${m.id}", says = listOf(says))
        }
    }

    internal fun air(s: Stage, dt: Float, weather: Weather?, night: Boolean) {
        if (s.reduced) return
        if (weather == Weather.RAIN && s.rnd() < dt * 26f) s.emit(v(s.rnd(-2.2f, 2.2f), 2.8f, s.rnd(-1f, 1f)), v(0f, -3.2f, 0f), -1f, .8f, 0x8fd3ff, .06f, 1)
        if (weather == Weather.SNOW && s.rnd() < dt * 14f) s.emit(v(s.rnd(-2.2f, 2.2f), 2.6f, s.rnd(-1f, 1f)), v(s.rnd(-.2f, .2f), -.55f, 0f), 0f, 4.4f, 0xffffff, .07f, 1)
        if (night && s.rnd() < dt * 4f) s.emit(v(s.rnd(-2f, 2f), s.rnd(.4f, 1.8f), s.rnd(-1f, 1f)), v(s.rnd(-.1f, .1f), s.rnd(-.02f, .12f), 0f), 0f, 3f, 0xffd45e, .11f, 1)
    }

    companion object {
        private val ISLE = Shapes.lathe(listOf(.02f to -1f, .34f to -.8f, .55f to -.5f, .86f to -.3f, .97f to -.1f, 1f to 0f), 44)
        private val SLOTS = listOf(
            listOf(-.95f to -.05f),
            listOf(-1.15f to -.05f, 1.15f to -.1f),
            listOf(-1.3f to .05f, 1.3f to 0f, 0f to -.75f),
            listOf(-1.45f to .05f, 1.45f to 0f, -.55f to -.72f, .65f to -.72f),
            listOf(-1.65f to .1f, 1.65f to .05f, -.8f to -.72f, .85f to -.72f, 0f to -.95f)
        )
    }
}

/** The top of a journal page: everything it speaks of, standing on one island. */
class PageVignette(private val page: PageItem) : Vignette(wide = widthFor(page), tall = 1.15f, lift = .65f, tiltDown = .3f) {
    private val motifs = PageScene.motifsOf(page)
    private val few = motifs.count { !it.motif.flat } < 3
    override val key = "vignette-page-${page.id}"
    override val fixedTime: DayTime = PageScene.skyOf(page)
    override val description = "A small 3D scene of this page: " + motifs.joinToString { it.motif.name.lowercase() }

    override fun draw(s: Stage) = with(s) {
        island(if (few) 1.85f else 2.3f)
        standUp(motifs, if (few) 1.15f else 1.05f, 1.3f)
    }

    override val companionScale = .56f
    override fun companionAt() = Triple(.05f, 0f, .62f)
    override fun update(s: Stage, dt: Float) = air(s, dt, motifs.firstNotNullOfOrNull { it.motif.weather }, fixedTime == DayTime.NIGHT)
    override fun hits(s: Stage) = motifHits(motifs, if (few) 1.15f else 1.05f, 1.3f)

    private companion object {
        fun widthFor(page: PageItem) = if (PageScene.motifsOf(page).count { !it.motif.flat } < 3) 1.9f else 2.35f
    }
}

/** Between two paragraphs: the thing just spoken of. Show it only when [found] is not empty. */
class ParagraphVignette(private val found: List<FoundMotif>, id: String, private val mood: DayTime) : Vignette(wide = 1.95f, tall = 1.05f, lift = .55f, tiltDown = .3f) {
    override val key = "vignette-para-$id"
    override val fixedTime: DayTime = mood
    override val description = "A small 3D scene: " + found.joinToString { it.motif.name.lowercase() }
    override val companionScale = .42f
    private val beside = if (found.count { !it.motif.flat } > 1) .02f else .55f
    override val start = beside to .42f
    override fun companionAt() = Triple(beside, 0f, .42f)

    override fun draw(s: Stage) = with(s) {
        island(1.85f, 1.1f)
        standUp(found, 1f, 1.05f)
    }

    override fun update(s: Stage, dt: Float) = air(s, dt, found.firstNotNullOfOrNull { it.motif.weather }, fixedTime == DayTime.NIGHT)
    override fun hits(s: Stage) = motifHits(found, 1f, 1.05f)

    companion object {
        /**
         * Which paragraphs of a long page get their own little scene: the first that names something
         * not yet shown, at most [limit]. A page of one paragraph has only the scene at its top.
         */
        fun choose(paragraphs: List<String>, limit: Int = 2): Map<Int, List<FoundMotif>> {
            if (paragraphs.size < 2) return emptyMap()
            val used = HashSet<String>()
            val out = LinkedHashMap<Int, List<FoundMotif>>()
            paragraphs.forEachIndexed { i, paragraph ->
                if (out.size >= limit) return@forEachIndexed
                val found = motifsIn(paragraph, 2)
                if (found.isNotEmpty() && used.add(found.first().motif.id)) out[i] = found
            }
            return out
        }
    }
}

/** A seed in its pot: taller and fuller each time it is watered. */
class SeedVignette(private val id: String, private val title: String, private val waters: Int, private val words: String = "") :
    Vignette(wide = 1.75f, tall = 1.35f, lift = .95f, tiltDown = .26f) {
    override val key = "vignette-seed-$id"
    override val description = "$title in its pot, " + when (waters) { 0 -> "planted, waiting for a first thought"; 1 -> "watered once"; else -> "watered $waters times" }
    override val prop = Prop.CAN
    override val companionScale = .5f
    override val start = .78f to .55f
    override fun companionAt() = Triple(.78f, 0f, .55f)
    private val beside = motifsIn("$title. $words", 3).filter { !it.motif.flat }.take(2)
    private var wateredAt = -10f

    override fun draw(s: Stage) = with(s) {
        island(2.05f, 1.25f)
        val pot = M(null, 0f, 0f, 0f, 0f, 0f, poked("pot"))
        D(POT, pot, 0xc9744f, gloss = .3f, rim = .4f)
        D(Shapes.ring, M(pot, 0f, .36f, 0f, PI / 2, 0f, 0f, .43f, .43f, .5f), 0xf4ead8)
        D(Shapes.disc, M(pot, 0f, .715f, 0f, sx = .45f), 0x5a3a22, noCast = true)
        plant(M(pot, 0f, .71f, 0f), if (waters == 0) 1 else minOf(5, 1 + waters), grow("plant"))
        beside.forEachIndexed { i, found ->
            val x = if (i > 0) 1.35f else -1.35f
            val grown = grow(found.motif.id)
            found.motif.build.invoke(this, M(null, x, .01f, -.1f, 0f, 0f, poked("motif-${found.motif.id}"), .85f, .85f * maxOf(.02f, grown), .85f))
        }
    }

    private fun Stage.plant(m: com.craftflowtechnologies.meetingmind.feature.world.engine.Mat, stage: Int, grown: Float) {
        val h = (.18f + stage * .27f) * grown
        val sway = sin(tm * 1.3f) * .03f
        rod(m, v(0f, 0f, 0f), v(sway, h, 0f), .035f, 0x4f9a57)
        for (i in 0 until minOf(6, stage + 1)) {
            val leaf = M(m, 0f, h * (.3f + i * .12f), 0f, 0f, i * 2.4f, .5f + sin(tm * 1.6f + i) * .07f)
            D(Shapes.sphere, M(leaf, .2f * grown, 0f, 0f, sx = .21f * grown, sy = .045f, sz = .11f * grown), if (i % 2 != 0) 0x72bd78 else 0x5aa862, rim = .5f)
        }
        val top = M(m, sway, h, 0f)
        if (stage >= 4) {
            for (i in 0 until 8) {
                val a = i * TAU / 8 + tm * .2f
                D(Shapes.sphere, M(top, cos(a) * .17f * grown, sin(a) * .17f * grown, 0f, 0f, 0f, a, .13f * grown, .06f * grown, .04f), 0xff7f9a, em = .25f, rim = .5f)
            }
            ball(top, 0f, 0f, .04f, .09f * grown, .09f * grown, .06f, 0xffd23c, em = .5f)
        } else for (a in floatArrayOf(-1f, 1f))
            D(Shapes.sphere, M(top, a * .09f * grown, .05f, 0f, 0f, 0f, a * .6f, .13f * grown, .05f, .08f * grown), 0x8ddc9d, rim = .5f)
    }

    /** "water" pours the can, wherever the request came from. */
    override fun act(s: Stage, action: String) {
        if (action != "water") return
        wateredAt = s.t
        s.hit("pot")
        s.kick("grow-plant", 2.5f)
        s.companion.squash.v += 5f
        s.burst(v(0f, 1.3f, 0f), 0xbfe8ff)
    }

    override fun update(s: Stage, dt: Float) {
        if (s.t - wateredAt < 2.2f && s.rnd() < dt * 70f)
            s.emit(v(.55f + s.rnd(-.1f, .05f), 1.75f, .3f), v(s.rnd(-.8f, -.4f), s.rnd(-.4f, .3f), s.rnd(-.4f, 0f)), -4f, .6f, 0x8fd3ff, .09f, 1)
    }

    override fun hits(s: Stage): List<Hit> {
        val says = if (waters == 0) "Planted. Water it with a note and it sprouts."
        else "Watered $waters ${if (waters == 1) "time" else "times"}. Every note adds a leaf."
        return listOf(Hit(v(0f, 1f, 0f), id = "pot", says = listOf(says))) + beside.mapIndexed { i, found ->
            Hit(v(if (i > 0) 1.35f else -1.35f, .5f, -.1f), id = "motif-${found.motif.id}", says = listOf(found.motif.name))
        }
    }

    private companion object {
        val POT = Shapes.lathe(listOf(.02f to 0f, .3f to 0f, .46f to .56f, .55f to .58f, .55f to .72f, .45f to .72f, .02f to .66f), 30)
    }
}
