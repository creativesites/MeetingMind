package com.craftflowtechnologies.meetingmind.feature.world.kit

import com.craftflowtechnologies.meetingmind.feature.world.engine.Env
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin

/** The three skies, blended into each other as the day goes. */
enum class DayTime {
    DAY, DUSK, NIGHT;

    fun env(): Env = when (this) {
        DAY -> env(0x3f95e0, 0x8fcaf0, 0xf7e3bd, 0xffe9b0, 0xa0845a, 0x647c9c, 0x55432f, 0xe0cc9c, 0f, V3(.45f, .72f, .52f), 0x2f7f97)
        DUSK -> env(0x2b2a66, 0xa2497a, 0xff9d52, 0xffb45e, 0xd8743f, 0x6a548a, 0x3a2830, 0xff9a62, .35f, V3(-.55f, .34f, .6f), 0x2c2f5c)
        NIGHT -> env(0x04041a, 0x151550, 0x3f3474, 0x000000, 0x4a5c99, 0x3b4a82, 0x1c1c34, 0x7f8dff, 1f, V3(.35f, .7f, .55f), 0x0e1440)
    }

    private fun env(top: Int, mid: Int, hor: Int, sunC: Int, lit: Int, sky: Int, gnd: Int, rim: Int, night: Float, dir: V3, water: Int) =
        Env(rgb(top), rgb(mid), rgb(hor), rgb(sunC), rgb(lit), rgb(sky), rgb(gnd), rgb(rim), night, dir, rgb(water))

    companion object {
        /** Day from 07:00, dusk from 17:30, night from 19:30. */
        fun at(minuteOfDay: Int): DayTime = when (minuteOfDay) {
            in 7 * 60 until 17 * 60 + 30 -> DAY
            in 17 * 60 + 30 until 19 * 60 + 30 -> DUSK
            in 5 * 60 until 7 * 60 -> DUSK
            else -> NIGHT
        }
    }
}

/** A direction in the sky from an azimuth and elevation in degrees. */
fun skyDirection(azimuth: Float, elevation: Float): V3 {
    val a = azimuth * PI / 180f
    val e = elevation * PI / 180f
    return V3(sin(a) * cos(e), sin(e), -cos(a) * cos(e))
}
