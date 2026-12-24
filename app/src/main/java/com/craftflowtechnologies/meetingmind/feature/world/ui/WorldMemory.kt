package com.craftflowtechnologies.meetingmind.feature.world.ui

import com.craftflowtechnologies.meetingmind.feature.world.scene.starsFromText
import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.WildFlower
import com.craftflowtechnologies.meetingmind.feature.world.scene.wildFromText

/** Where the person last was, so the map can point at it. */
object WorldMemory {
    var here: PlaceId = PlaceId.GARDEN

    /** Set on the way to the sky, so it opens already looking up. */
    var lookUp = false

    fun takeLookUp(): Boolean = lookUp.also { lookUp = false }
}

/** "Look up" as a card button: the same as a long drag down, for anyone who can't make it. */
@Composable
internal fun lookUpAction(): WorldAction? = LocalLookUp.current?.let {
    WorldAction("Look up", "world_look_up", Icons.Rounded.NightsStay, onClick = it)
}

@Composable
internal fun Here(place: PlaceId) = LaunchedEffect(place) { WorldMemory.here = place }

/** What the person made by playing: kept on this phone, and holding nothing about them. */
internal object WorldToys {
    private const val PREFS = "world_toys"

    fun wild(context: Context): List<WildFlower> = wildFromText(prefs(context).getString("wild", "").orEmpty())
    fun saveWild(context: Context, text: String) = prefs(context).edit().putString("wild", text).apply()

    fun stars(context: Context): List<Pair<Float, Float>> = starsFromText(prefs(context).getString("stars", "").orEmpty())
    fun saveStars(context: Context, text: String) = prefs(context).edit().putString("stars", text).apply()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
