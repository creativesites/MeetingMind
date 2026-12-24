package com.craftflowtechnologies.meetingmind.feature.world.scene.circles

import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.Paint2D
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.argb
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.wrap

/* What just happened on the island, and the faces of the big screen and the board above the tree. */

/** Something someone did since the last look. [Posted.by] is null for an anonymous post. */
sealed interface Happening {
    data class Spoke(val by: String) : Happening
    data class Posted(val by: String?) : Happening
    data class Joined(val who: String) : Happening
    data object Prayed : Happening
}

/** Only for the same circle, and never for what arrives while it is first loading. */
fun happenings(before: CircleSceneData, after: CircleSceneData): List<Happening> = buildList {
    if (before.id != after.id) return@buildList
    val said = after.lastSaid
    if (said?.by != null && before.lastSaid != null && before.lastSaid.id != said.id) add(Happening.Spoke(said.by))
    val post = after.lastPost
    if (post != null && before.lastPost != null && before.lastPost.id != post.id && before.hanging.none { it.id == post.id }) add(Happening.Posted(post.by))
    if (before.faces.isNotEmpty()) {
        val here = before.faces.map { it.id }.toSet()
        val new = after.faces.filter { it.id !in here }
        // Several at once is a list catching up, not someone walking in.
        if (new.size <= 2) new.forEach { add(Happening.Joined(it.id)) }
    }
    if (after.prayed > before.prayed) add(Happening.Prayed)
}

/** A little face: hair wrap, skin, two eyes and a smile. */
private fun Paint2D.portrait(colour: Int, cx: Float, cy: Float, r: Float) {
    circle(cx, cy, r, argb(0xfff3d6))
    circle(cx, cy + r * .52f, r * .42f, argb(colour))
    circle(cx, cy - r * .06f, r * .5f, argb(0x8a5636))
    val wrapped = FloatArray(26)
    for (i in 0 until 13) {
        val a = PI + i / 12f * PI
        wrapped[i * 2] = cx + cos(a) * r * .54f; wrapped[i * 2 + 1] = cy - r * .16f + sin(a) * r * .5f
    }
    polygon(wrapped, argb(0x2f8f6b))
    for (s in floatArrayOf(-1f, 1f)) circle(cx + s * r * .18f, cy - r * .02f, r * .065f, argb(0x1b1020))
    line(floatArrayOf(cx - r * .16f, cy + r * .2f, cx, cy + r * .28f, cx + r * .16f, cy + r * .2f), argb(0x4a1f20), r * .05f)
}

/** The biggest size at which [text] fits the box, and its lines. */
private fun Paint2D.fit(text: String, w: Float, h: Float, max: Float, min: Float): Pair<Float, List<String>> {
    var size = max
    while (true) {
        val room = maxOf(1, (h / (size * 1.22f)).toInt())
        val lines = wrap(text, size, Face.SANS_BOLD, w, room)
        if (size <= min || !lines.lastOrNull().orEmpty().endsWith("…")) return size to lines
        size -= 4f
    }
}

/** The conversation itself: the last few bubbles, mine on the right, then my unsent words dashed underneath. */
private fun Paint2D.talkFace(card: ScreenCard) {
    val left = com.craftflowtechnologies.meetingmind.feature.world.engine.Align.LEFT
    val right = com.craftflowtechnologies.meetingmind.feature.world.engine.Align.RIGHT
    text("Chat", 44f, 62f, 40f, argb(0xffd98a), Face.SANS_BOLD, left)
    if (card.count > 1) text("${card.index + 1} of ${card.count}", width - 44f, 62f, 32f, argb(0xffffff, .55f), Face.SANS, right)
    var bottom = height - 24f
    // Who is typing sits beside the title, so it costs the talk no room.
    if (card.note.isNotEmpty()) text(card.note, 160f, 60f, 30f, argb(0xffffff, .75f), Face.SANS, left)
    if (card.draft.isNotEmpty()) {
        val line = wrap(card.draft, 36f, Face.SANS_BOLD, width - 180f, 1).firstOrNull().orEmpty()
        roundRect(60f, bottom - 100f, width - 104f, 96f, 30f, argb(0xffd15c, .2f))
        text("Only you can see this until you send", 92f, bottom - 66f, 26f, argb(0xffd98a), Face.SANS, left)
        text(line, 92f, bottom - 24f, 36f, argb(0xffffff), Face.SANS_BOLD, left)
        bottom -= 116f
    }
    // Newest at the bottom; older ones drop off the top when there is no room for them.
    for (i in card.talk.indices.reversed()) {
        val t = card.talk[i]
        val newest = i == card.talk.lastIndex
        val size = if (newest) 42f else 32f
        var lines = wrap(t.line, size, Face.SANS_BOLD, width - 300f, if (newest && card.talk.size < 3) 3 else 2)
        val named = if (t.mine) 0f else 32f
        // An older message is cut to one line before it is left out altogether.
        if (!newest && bottom - (named + lines.size * size * 1.22f + 26f) < 84f) lines = wrap(t.line, size, Face.SANS_BOLD, width - 300f, 1)
        val h = named + lines.size * size * 1.22f + 26f
        if (bottom - h < 84f) break
        val w = minOf(width - 200f, maxOf(lines.maxOfOrNull { measure(it, size, Face.SANS_BOLD) } ?: 0f, if (t.mine) 0f else measure(t.who, 28f, Face.SANS_BOLD)) + 64f)
        val x = if (t.mine) width - 44f - w else 140f
        val top = bottom - h
        val ground = if (t.mine) argb(0xffd15c) else argb(0xffffff, if (newest) 1f else .9f)
        roundRect(x, top, w, h, 34f, ground)
        if (!t.mine) {
            portrait(t.colour, 80f, bottom - 46f, 44f)
            text(t.who, x + 32f, top + 36f, 28f, argb(0x8a5a12), Face.SANS_BOLD, left)
        }
        var y = top + 13f + named + size
        for (l in lines) { text(l, x + 32f, y, size, argb(if (t.mine) 0x2a1f0e else 0x201c16), Face.SANS_BOLD, left); y += size * 1.22f }
        bottom = top - 12f
    }
}

internal fun Paint2D.screenFace(card: ScreenCard) {
    gradient(0f, 0f, width, height, intArrayOf(argb(0x2b2f5e), argb(0x1b1d3d)))
    if ((card.talk.isNotEmpty() || card.draft.isNotEmpty()) && card.poll.isEmpty() && card.hours.isEmpty()) return talkFace(card)
    var x = 44f
    if (card.colour != null) { portrait(card.colour, 118f, 128f, 78f); x = 224f }
    text(card.by.ifEmpty { card.kicker }, x, 120f, 62f, argb(0xffffff), Face.SANS_BOLD, com.craftflowtechnologies.meetingmind.feature.world.engine.Align.LEFT)
    val under = listOf(if (card.by.isEmpty()) "" else card.kicker, card.meta).filter { it.isNotEmpty() }.joinToString(" · ")
    text(under, x, 174f, 36f, argb(0xffd98a), Face.SANS, com.craftflowtechnologies.meetingmind.feature.world.engine.Align.LEFT)
    if (card.count > 1) text("${card.index + 1} of ${card.count}", width - 44f, 80f, 34f, argb(0xffffff, .55f), Face.SANS, com.craftflowtechnologies.meetingmind.feature.world.engine.Align.RIGHT)
    val bx = 44f; val by = 230f; val bw = width - 88f; val bh = height - by - 44f
    val left = com.craftflowtechnologies.meetingmind.feature.world.engine.Align.LEFT
    if (card.poll.isNotEmpty()) {
        text(wrap(card.body, 46f, Face.SANS_BOLD, bw, 1).firstOrNull().orEmpty(), bx, by + 40f, 46f, argb(0xffffff), Face.SANS_BOLD, left)
        val total = maxOf(1, card.poll.sumOf { it.second })
        card.poll.take(3).forEachIndexed { i, (option, votes) ->
            val y = by + 70f + i * 76f
            roundRect(bx, y, bw, 62f, 31f, argb(0xffffff, .14f))
            if (votes > 0) roundRect(bx, y, maxOf(62f, bw * votes / total), 62f, 31f, argb(0xffd15c))
            text("$option  ·  $votes", bx + 26f, y + 43f, 34f, argb(if (votes > 0) 0x2a1f0e else 0xffffff), Face.SANS_BOLD, left)
        }
        return
    }
    val bubble = if (card.mine) argb(0x2f7d4a) else argb(0xffffff)
    val ink = argb(if (card.mine) 0xffffff else 0x201c16)
    roundRect(bx, by, bw, bh, 44f, bubble)
    if (card.colour != null) polygon(floatArrayOf(100f, by + 4f, 132f, by - 30f, 168f, by + 4f), bubble)
    val below = if (card.hours.isEmpty()) 0f else 80f
    val (size, lines) = fit(card.body, bw - 92f, bh - 48f - below, 80f, 40f)
    var y = by + (bh - below - lines.size * size * 1.22f) / 2f + size
    for (l in lines) { text(l, bx + 46f, y, size, ink, Face.SANS_BOLD, left); y += size * 1.22f }
    if (card.hours.isNotEmpty()) {
        val step = (bw - 80f) / card.hours.size
        card.hours.forEachIndexed { i, taken -> roundRect(bx + 40f + i * step, by + bh - 70f, step * .75f, 44f, 10f, argb(if (taken) 0xf29a2e else 0xe8e0d0)) }
    }
}

internal fun Paint2D.boardFace(card: ScreenCard) {
    val left = com.craftflowtechnologies.meetingmind.feature.world.engine.Align.LEFT
    rect(0f, 0f, width, height, argb(0xfffaf0))
    strokeRect(8f, 8f, width - 16f, height - 16f, argb(0x7a5230), 16f)
    var x = 48f
    if (card.colour != null) { portrait(card.colour, 104f, 108f, 62f); x = 190f }
    text(card.by, x, 104f, 52f, argb(0x2a1f0e), Face.SANS_BOLD, left)
    text(listOf(card.kicker, card.meta).filter { it.isNotEmpty() }.joinToString(" · "), x, 150f, 34f, argb(0x8a5a12), Face.SANS, left)
    val (size, lines) = fit(card.body, width - 100f, height - 250f, 64f, 34f)
    var y = 200f + size
    for (l in lines) { text(l, 50f, y, size, argb(0x2a1f0e), Face.SANS_BOLD, left); y += size * 1.22f }
}
