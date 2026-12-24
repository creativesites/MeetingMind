package com.craftflowtechnologies.meetingmind.feature.world

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.feature.world.android.AndroidPlatform
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.ScreenCard
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.TalkLine
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.screenFace
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The big screen's conversation, painted to a file. All people and words are made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class BigScreenShotTest {
    @Test fun conversation() {
        val card = ScreenCard(
            "m3", "Chat", "I can give two people a lift from town.", index = 11, count = 12,
            talk = listOf(
                TalkLine("Olive", "Good evening everyone. Are we still on for Tuesday?", 0xc05a7a),
                TalkLine("Ann", "Yes, I'll bring the soup.", 0x3f7fbf, mine = true),
                TalkLine("Grace", "I can give two people a lift from town.", 0x7a9a3a)
            ),
            draft = "Could you pick me up by the library?", note = "Ben is typing…"
        )
        val bytes = AndroidPlatform(ApplicationProvider.getApplicationContext()).rasterize(1024, 573) { screenFace(card) }
        val bmp = Bitmap.createBitmap(1024, 573, Bitmap.Config.ARGB_8888)
        // The bytes are red, green, blue, alpha, the order the GL texture takes.
        val pixels = IntArray(1024 * 573) { i ->
            fun at(k: Int) = bytes[i * 4 + k].toInt() and 0xff
            (at(3) shl 24) or (at(0) shl 16) or (at(1) shl 8) or at(2)
        }
        bmp.setPixels(pixels, 0, 1024, 0, 0, 1024, 573)
        File("build/outputs/roborazzi").mkdirs()
        File("build/outputs/roborazzi/big_screen.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
