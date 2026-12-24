package com.craftflowtechnologies.meetingmind.feature.world.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import androidx.core.content.res.ResourcesCompat
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.feature.world.engine.Align
import com.craftflowtechnologies.meetingmind.feature.world.engine.Face
import com.craftflowtechnologies.meetingmind.feature.world.engine.Paint2D
import com.craftflowtechnologies.meetingmind.feature.world.engine.Platform

/** Words and pictures for the world, painted with android.graphics in the app's own faces. */
internal class AndroidPlatform(private val context: Context) : Platform {
    private val faces = HashMap<Face, Typeface>()

    private fun typeface(face: Face): Typeface = faces.getOrPut(face) {
        val id = when (face) {
            Face.SANS -> R.font.inter_500
            Face.SANS_BOLD -> R.font.inter_600
            Face.DISPLAY -> R.font.outfit_600
            Face.SERIF -> R.font.fraunces_600
            Face.HAND -> R.font.caveat_500
        }
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: Typeface.DEFAULT
    }

    override fun rasterize(width: Int, height: Int, paint: Paint2D.() -> Unit): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Painter(Canvas(bitmap), width, height).paint()
        val pixels = IntArray(width * height)
        // getPixels gives straight (not premultiplied) alpha, which is what the sign shader blends.
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        bitmap.recycle()
        val out = ByteArray(width * height * 4)
        for (i in pixels.indices) {
            val c = pixels[i]
            out[i * 4] = (c shr 16).toByte(); out[i * 4 + 1] = (c shr 8).toByte(); out[i * 4 + 2] = c.toByte(); out[i * 4 + 3] = (c ushr 24).toByte()
        }
        return out
    }

    private inner class Painter(private val canvas: Canvas, w: Int, h: Int) : Paint2D {
        override val width = w.toFloat()
        override val height = h.toFloat()
        private val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.FILTER_BITMAP_FLAG)

        private fun fill(color: Int) = brush.apply { shader = null; style = Paint.Style.FILL; this.color = color }
        private fun stroke(color: Int, line: Float) = brush.apply {
            shader = null; style = Paint.Style.STROKE; this.color = color; strokeWidth = line
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }

        override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) = canvas.drawRect(x, y, x + w, y + h, fill(color))
        override fun roundRect(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) = canvas.drawRoundRect(RectF(x, y, x + w, y + h), radius, radius, fill(color))
        override fun strokeRect(x: Float, y: Float, w: Float, h: Float, color: Int, line: Float) = canvas.drawRect(x, y, x + w, y + h, stroke(color, line))
        override fun circle(cx: Float, cy: Float, r: Float, color: Int) = canvas.drawCircle(cx, cy, r, fill(color))
        override fun strokeCircle(cx: Float, cy: Float, r: Float, color: Int, line: Float) = canvas.drawCircle(cx, cy, r, stroke(color, line))
        override fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Int) = canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), fill(color))

        private fun path(p: FloatArray) = Path().apply {
            moveTo(p[0], p[1])
            for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
        }

        override fun polygon(points: FloatArray, color: Int) = canvas.drawPath(path(points).apply { close() }, fill(color))
        override fun line(points: FloatArray, color: Int, width: Float) = canvas.drawPath(path(points), stroke(color, width))

        override fun gradient(x: Float, y: Float, w: Float, h: Float, colors: IntArray) {
            val p = fill(colors[0])
            p.shader = LinearGradient(0f, y, 0f, y + h, colors, null, Shader.TileMode.CLAMP)
            canvas.drawRect(x, y, x + w, y + h, p)
            p.shader = null
        }

        private fun words(size: Float, face: Face, color: Int) = fill(color).apply { typeface = typeface(face); textSize = size }

        override fun text(text: String, x: Float, y: Float, size: Float, color: Int, face: Face, align: Align) {
            val p = words(size, face, color)
            p.textAlign = when (align) { Align.LEFT -> Paint.Align.LEFT; Align.CENTER -> Paint.Align.CENTER; Align.RIGHT -> Paint.Align.RIGHT }
            canvas.drawText(text, x, y, p)
        }

        override fun measure(text: String, size: Float, face: Face): Float = words(size, face, 0).measureText(text)

        override fun image(path: String, x: Float, y: Float, w: Float, h: Float): Boolean = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            // Decode no bigger than twice the box.
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= w * 2 && bounds.outHeight / (sample * 2) >= h * 2) sample *= 2
            val source = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return false
            val turned = upright(source, path)
            val k = maxOf(w / turned.width, h / turned.height)
            val saved = canvas.save()
            canvas.clipRect(x, y, x + w, y + h)
            val dw = turned.width * k; val dh = turned.height * k
            canvas.drawBitmap(turned, null, RectF(x + (w - dw) / 2, y + (h - dh) / 2, x + (w + dw) / 2, y + (h + dh) / 2), fill(-1))
            canvas.restoreToCount(saved)
            turned.recycle()
            true
        }.getOrDefault(false)

        /** Camera pictures record their turn beside the pixels. */
        private fun upright(bitmap: Bitmap, path: String): Bitmap {
            val degrees = runCatching {
                when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
            if (degrees == 0f) return bitmap
            val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
            if (out !== bitmap) bitmap.recycle()
            return out
        }
    }
}
