package com.craftflowtechnologies.meetingmind.feature.work.room

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.feature.world.ui.LocalWorldEnabled
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldSupport
import com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The two ways Work can look. The pages, their words and what they can do are the same in both. */
enum class WorkView(val label: String) { WORLD("3D"), PROFESSIONAL("Professional") }

/** Which one the person chose. It changes every open page at once and is remembered on this phone. */
object WorkViews {
    private const val FILE = "work_town"
    private const val VIEW = "view"
    private const val AS_LIST = "open_as_list" // what the older "open as a list" switch wrote
    private const val TOLD = "told_two_views"
    private const val HELD = "held_a_thing"
    private var chosen: MutableStateFlow<WorkView>? = null

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun read(context: Context): WorkView {
        val p = prefs(context)
        return WorkView.entries.firstOrNull { it.name == p.getString(VIEW, null) }
            ?: if (p.getBoolean(AS_LIST, false)) WorkView.PROFESSIONAL else WorkView.WORLD
    }

    private fun flow(context: Context): MutableStateFlow<WorkView> = synchronized(this) { chosen ?: MutableStateFlow(read(context)).also { chosen = it } }

    fun of(context: Context): StateFlow<WorkView> = flow(context)

    fun set(context: Context, view: WorkView) {
        prefs(context).edit().putString(VIEW, view.name).apply()
        flow(context).value = view
    }

    /** Whether to say, once, that there is a plain view too. */
    fun told(context: Context): Boolean = prefs(context).getBoolean(TOLD, false)
    /** Whether the person has picked something up in a scene yet. */
    fun held(context: Context): Boolean = prefs(context).getBoolean(HELD, false)
    fun setHeld(context: Context) = prefs(context).edit().putBoolean(HELD, true).apply()
    fun setTold(context: Context) = prefs(context).edit().putBoolean(TOLD, true).apply()
}

/** Set in tests and previews; otherwise the person's choice counts. */
val LocalWorkView = staticCompositionLocalOf<WorkView?> { null }

/** How Work looks now. A phone that can't draw the 3D scenes gets Professional, with nothing missing. */
@Composable
fun workView(): WorkView {
    LocalWorkView.current?.let { return it }
    if (!worldAvailable()) return WorkView.PROFESSIONAL
    val view by WorkViews.of(LocalContext.current).collectAsState()
    return view
}

/** Whether Work shows its new pages. The app always does; older screens' own tests don't ask for them. */
@Composable
fun workRooms(): Boolean = LocalWorldEnabled.current

/** 3D or Professional: at the top of Work's first page and in its settings, the same in both. */
@Composable
internal fun ViewSwitch(modifier: Modifier = Modifier) {
    val c = room
    val context = LocalContext.current
    val now = workView()
    val outer = if (c.pro) RoundedCornerShape(10.dp) else CircleShape
    val inner = if (c.pro) RoundedCornerShape(8.dp) else CircleShape
    Row(
        modifier.then(if (c.pro) Modifier else Modifier.shadow(4.dp, outer)).clip(outer).background(if (c.pro) c.line.copy(alpha = .6f) else c.card).padding(3.dp).testTag("room_view_switch"),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        WorkView.entries.forEach { v ->
            val on = v == now
            Box(
                Modifier.heightIn(min = 42.dp).clip(inner).background(if (on) (if (c.pro) c.card else c.ink) else Color.Transparent)
                    .clickable(role = Role.Tab, onClickLabel = "Show Work in ${v.label}") {
                        if (v == WorkView.WORLD && WorldSupport.failed) android.widget.Toast.makeText(context, "This phone can't draw the 3D view.", android.widget.Toast.LENGTH_SHORT).show()
                        else WorkViews.set(context, v)
                    }
                    .semantics { selected = on }.testTag("room_view_${v.name.lowercase()}")
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) { Text(v.label, style = inter(14, FontWeight.SemiBold), color = if (!on) c.soft else if (c.pro) c.ink else c.paper, maxLines = 1) }
        }
    }
}
