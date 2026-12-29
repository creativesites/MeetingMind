package com.craftflowtechnologies.meetingmind.feature.world.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.SurfaceTexture
import android.opengl.GLES20
import android.os.Build
import android.view.Surface
import com.craftflowtechnologies.meetingmind.BuildConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * For testing in apksim only (agents/SIMULATOR.md), which never shows the frames an app's own GL
 * swaps into a TextureView. There the world is drawn off screen, read back, and painted onto the
 * TextureView with a Canvas, which apksim does show. Phones and release builds never come here.
 */
internal class SimulatorMirror(texture: SurfaceTexture, private val width: Int, private val height: Int) {
    private val target = Surface(texture)
    private val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
    private val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    // apksim keeps bitmaps blue first, unlike a phone, so red and blue change places on the way out.
    private val copy = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
        colorFilter = ColorMatrixColorFilter(
            floatArrayOf(
                0f, 0f, 1f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                1f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    /** Call with the off-screen surface current, after the frame is drawn. */
    fun present() {
        pixels.rewind()
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        pixels.rewind()
        bitmap.copyPixelsFromBuffer(pixels)
        val canvas: Canvas = target.lockCanvas(null) ?: return
        // GL rows run bottom to top.
        canvas.scale(1f, -1f, 0f, height / 2f)
        canvas.drawBitmap(bitmap, 0f, 0f, copy)
        target.unlockCanvasAndPost(canvas)
    }

    fun release() {
        target.release()
        bitmap.recycle()
    }

    companion object {
        val needed: Boolean get() = BuildConfig.DEBUG && Build.HARDWARE == "droidsim"
    }
}
