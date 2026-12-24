package preview

import com.craftflowtechnologies.meetingmind.feature.world.engine.Align
import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.Paint2D
import com.craftflowtechnologies.meetingmind.feature.world.engine.Platform
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Signs painted with Java2D, in the app's own fonts. */
class DesktopPlatform : Platform {
    private val fonts: Map<Face, Font> = run {
        fun load(name: String) = Font.createFont(Font.TRUETYPE_FONT, File("../../app/src/main/res/font/$name.ttf"))
        mapOf(
            Face.SANS to load("inter_500"), Face.SANS_BOLD to load("inter_600"), Face.DISPLAY to load("outfit_600"),
            Face.SERIF to load("fraunces_600"), Face.HAND to load("caveat_500")
        )
    }

    override fun rasterize(width: Int, height: Int, paint: Paint2D.() -> Unit): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        Painter(g, width, height).paint()
        g.dispose()
        val out = ByteArray(width * height * 4)
        val argb = image.getRGB(0, 0, width, height, null, 0, width)
        for (i in argb.indices) {
            val c = argb[i]
            out[i * 4] = (c shr 16).toByte(); out[i * 4 + 1] = (c shr 8).toByte(); out[i * 4 + 2] = c.toByte(); out[i * 4 + 3] = (c ushr 24).toByte()
        }
        return out
    }

    private inner class Painter(val g: Graphics2D, w: Int, h: Int) : Paint2D {
        override val width = w.toFloat()
        override val height = h.toFloat()
        private fun set(c: Int) { g.color = Color(c, true) }
        private fun stroke(w: Float) { g.stroke = BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND) }
        override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) { set(color); g.fill(Rectangle2D.Float(x, y, w, h)) }
        override fun roundRect(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) { set(color); g.fill(RoundRectangle2D.Float(x, y, w, h, radius * 2, radius * 2)) }
        override fun strokeRect(x: Float, y: Float, w: Float, h: Float, color: Int, line: Float) { set(color); stroke(line); g.draw(Rectangle2D.Float(x, y, w, h)) }
        override fun circle(cx: Float, cy: Float, r: Float, color: Int) = ellipse(cx, cy, r, r, color)
        override fun strokeCircle(cx: Float, cy: Float, r: Float, color: Int, line: Float) { set(color); stroke(line); g.draw(Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2)) }
        override fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Int) { set(color); g.fill(Ellipse2D.Float(cx - rx, cy - ry, rx * 2, ry * 2)) }
        private fun path(p: FloatArray) = Path2D.Float().apply {
            moveTo(p[0], p[1])
            for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
        }
        override fun polygon(points: FloatArray, color: Int) { set(color); g.fill(path(points).apply { closePath() }) }
        override fun line(points: FloatArray, color: Int, width: Float) { set(color); stroke(width); g.draw(path(points)) }
        override fun gradient(x: Float, y: Float, w: Float, h: Float, colors: IntArray) {
            val step = h / (colors.size - 1)
            for (i in 0 until colors.size - 1) {
                g.paint = GradientPaint(0f, y + i * step, Color(colors[i], true), 0f, y + (i + 1) * step, Color(colors[i + 1], true))
                g.fill(Rectangle2D.Float(x, y + i * step, w, step + 1))
            }
        }
        private fun font(size: Float, face: Face) = fonts.getValue(face).deriveFont(size)
        override fun text(text: String, x: Float, y: Float, size: Float, color: Int, face: Face, align: Align) {
            g.font = font(size, face)
            set(color)
            val w = measure(text, size, face)
            val left = when (align) { Align.LEFT -> x; Align.CENTER -> x - w / 2; Align.RIGHT -> x - w }
            g.drawString(text, left, y)
        }
        override fun measure(text: String, size: Float, face: Face) =
            font(size, face).getStringBounds(text, g.fontRenderContext).width.toFloat()
        override fun image(path: String, x: Float, y: Float, w: Float, h: Float): Boolean {
            val source = runCatching { ImageIO.read(File(path)) }.getOrNull() ?: return false
            val k = maxOf(w / source.width, h / source.height)
            val clip = g.clip
            g.clip(Rectangle2D.Float(x, y, w, h))
            g.drawImage(source, (x + (w - source.width * k) / 2).toInt(), (y + (h - source.height * k) / 2).toInt(), (source.width * k).toInt(), (source.height * k).toInt(), null)
            g.clip = clip
            return true
        }
    }
}
