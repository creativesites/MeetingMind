package com.craftflowtechnologies.meetingmind.feature.world.ui

import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import com.craftflowtechnologies.meetingmind.feature.personal.tea.TeaTable
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pin
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily

/** Opens the map from any world place; the navigation graph provides it. */
val LocalOpenWorldMap = compositionLocalOf<(() -> Unit)?> { null }

/** Goes to the sky, already looking up; Personal's places offer it. */
val LocalLookUp = compositionLocalOf<(() -> Unit)?> { null }

/** A button on a place's card. */
class WorldAction(val label: String, val tag: String, val icon: ImageVector? = null, val primary: Boolean = false, val onClick: () -> Unit)

/** What the card over a place says and offers. */
class WorldCard(
    val title: String,
    val line: String,
    val actions: List<WorldAction> = emptyList(),
    /** The way to the whole classic screen; null when there is none. */
    val everything: String? = "Everything here",
    /** Something of the place's own above the buttons: tabs, a pager. */
    val extra: (@Composable () -> Unit)? = null,
    /** A smaller card: the main thing beside the title, the rest as a row of small tools. */
    val slim: Boolean = false,
    /** The quiet places' floating paper card, with their own title over the sky. */
    val paper: Boolean = false,
    val heading: String? = null,
    val subheading: String = ""
)

/** Whether a place is showing its world or its classic screen. */
class WorldPlaceState(private val open: MutableState<Boolean>) {
    var showingClassic: Boolean
        get() = open.value
        private set(value) { open.value = value }

    fun openClassic() { showingClassic = true }
    fun backToWorld() { showingClassic = false }
}

@Composable
fun rememberWorldPlaceState(name: String): WorldPlaceState {
    val open = rememberSaveable(name) { mutableStateOf(false) }
    return remember(open) { WorldPlaceState(open) }
}

/**
 * A place as a world: the scene fills the screen with one card over it, and the card opens the
 * classic screen, unchanged, so nothing a person could do before is lost. Without the world (tests,
 * a GPU that can't draw it) only [classic] shows.
 */
@Composable
fun WorldPlace(
    name: String,
    scene: WorldScene,
    card: WorldCard,
    onTap: (WorldTap) -> Unit,
    modifier: Modifier = Modifier,
    /** True when a bottom bar already sits under this place. */
    aboveBar: Boolean = true,
    onBack: (() -> Unit)? = null,
    menu: (@Composable () -> Unit)? = null,
    handle: WorldHandle? = null,
    state: WorldPlaceState = rememberWorldPlaceState(name),
    /** Zuri's button, remarks, weather and tea, in the places of the garden. */
    zuri: TeaTable? = null,
    /** A name pinned in the world was chosen. */
    onPin: (String) -> Unit = {},
    classic: @Composable () -> Unit
) {
    if (!worldAvailable()) {
        classic()
        return
    }
    val onMap = LocalOpenWorldMap.current
    val lookUp = LocalLookUp.current
    if (state.showingClassic) {
        BackHandler { state.backToWorld() }
        Box(modifier.fillMaxSize()) {
            classic()
            WorldReturn(
                Modifier.align(Alignment.BottomStart).then(if (aboveBar) Modifier else Modifier.navigationBarsPadding())
            ) { state.backToWorld() }
        }
        return
    }
    val moving = handle ?: rememberWorldHandle()
    val panel = zuri?.panel
    val said = zuri?.view?.lines?.lastOrNull { !it.mine }?.text
    LaunchedEffect(zuri?.view?.beat, said) {
        zuri?.view?.let { moving.act("zuri:${it.feel.name}:${if (said == null) 0f else (said.length * .03f).coerceAtMost(3f)}") }
    }
    // The teapot pours as tea begins.
    LaunchedEffect(zuri?.view != null) { if (zuri?.view != null) moving.act("tea-pour") }
    var greeted by remember(name) { mutableStateOf(false) }
    LaunchedEffect(zuri?.aside) {
        val aside = zuri?.aside
        if (!greeted && aside != null) {
            delay(1_300)
            greeted = true
            moving.act("say:${aside.feel.name}:${aside.line}")
        }
    }
    var height by remember { mutableStateOf(1) }
    var cardHeight by remember { mutableStateOf(0) }
    var pins by remember { mutableStateOf(emptyList<Pin>()) }
    Box(modifier.fillMaxSize().onSizeChanged { height = maxOf(1, it.height) }.testTag("world_place_$name")) {
        WorldView(scene, Modifier.fillMaxSize(), cardShare = cardHeight.toFloat() / height, handle = moving, rain = zuri?.rain == true, onPins = { pins = it }) { tap ->
            // Looking up belongs to the slim (Personal) places; the others ignore a long drag down.
            if (tap.kind == WorldTap.Kind.LOOK_UP) { if ((card.slim || card.paper) && !scene.lookingUp) lookUp?.invoke() } else onTap(tap)
        }
        if (card.paper && panel == null) {
            PaperHeading(card.heading, card.subheading)
            WorldPins(pins, bottom = height - cardHeight, onPin = onPin)
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onBack != null) Glass(Icons.AutoMirrored.Rounded.ArrowBack, "Back", "world_back", onBack)
            if (onMap != null) Glass(Icons.Rounded.Map, "World map", "world_map_button", onMap)
            Box(Modifier.weight(1f))
            menu?.let {
                Box(Modifier.size(44.dp).clip(CircleShape).background(MM.colors.surface.copy(alpha = .86f)), contentAlignment = Alignment.Center) { it() }
            }
        }
        if (panel != null) Box(Modifier.align(Alignment.BottomCenter).onSizeChanged { cardHeight = it.height }) { panel() }
        else if (card.paper) PaperCard(
            card, onOpen = state::openClassic,
            modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { cardHeight = it.height },
            aboveBar = aboveBar
        )
        else WorldCardSheet(
            card, onOpen = state::openClassic,
            modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { cardHeight = it.height },
            aboveBar = aboveBar
        )
        if (zuri != null && panel == null) {
            val above = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = with(LocalDensity.current) { cardHeight.toDp() } + 8.dp)
            if (card.paper) ZuriLight(zuri.badge, zuri.open, above) else ZuriButton(zuri.badge, zuri.open, above)
        }
    }
}

/** Zuri, one tap away in every place, saying what is waiting. */
@Composable
internal fun ZuriButton(badge: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MM.colors
    Row(
        modifier.shadow(6.dp, CircleShape).clip(CircleShape).background(colors.surface).border(1.dp, colors.line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Talk to Zuri" + badge?.let { ". $it" }.orEmpty() }
            .heightIn(min = 52.dp).padding(start = if (badge == null) 6.dp else 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp).testTag("zuri_button"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (badge != null) Text(badge, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
        ZuriSlot(page = CompanionPage.HOME, size = 40.dp)
    }
}

/** The way back from a classic screen to its world. */
@Composable
fun WorldReturn(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.padding(12.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(MM.colors.surface)
            .border(1.dp, MM.colors.line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp).padding(horizontal = 16.dp).testTag("world_return"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.Public, contentDescription = null, tint = MM.colors.ink, modifier = Modifier.size(18.dp))
        Text("World", color = MM.colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun Glass(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(MM.colors.surface.copy(alpha = .86f))
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.testTag(tag),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = MM.colors.ink, modifier = Modifier.size(20.dp)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorldCardSheet(card: WorldCard, onOpen: () -> Unit, modifier: Modifier = Modifier, aboveBar: Boolean = true) {
    val colors = MM.colors
    var pulled by remember { mutableStateOf(0f) }
    Column(
        modifier.fillMaxWidth().shadow(12.dp, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(colors.surface)
            .pointerInput(card.everything) {
                if (card.everything != null) detectVerticalDragGestures(
                    onDragStart = { pulled = 0f },
                    onDragEnd = { if (pulled < -48.dp.toPx()) onOpen() }
                ) { change, amount -> change.consume(); pulled += amount }
            }
            .then(if (aboveBar) Modifier else Modifier.navigationBarsPadding())
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 12.dp).testTag("world_card"),
        verticalArrangement = Arrangement.spacedBy(if (card.slim) 8.dp else 10.dp)
    ) {
        if (card.slim) SlimCard(card) else {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                card.title, color = colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 21.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }
            )
            if (card.line.isNotBlank()) Text(card.line, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        card.extra?.invoke()
        if (card.actions.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            card.actions.forEach { WorldButton(it) }
        }
        }
        card.everything?.let { label ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onOpen)
                    .heightIn(min = 40.dp).testTag("world_everything"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(20.dp))
                Text(label, color = colors.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

/** One line, the main button beside it, and the other actions as small tools. */
@Composable
private fun SlimCard(card: WorldCard) {
    val colors = MM.colors
    val main = card.actions.firstOrNull { it.primary }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                card.title, color = colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }
            )
            if (card.line.isNotBlank()) Text(card.line, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        main?.let { WorldButton(it) }
    }
    card.extra?.invoke()
    val tools = card.actions.filter { it !== main }
    // Five fit across a phone; more than that go onto two rows so their names can still be read.
    if (tools.isNotEmpty()) tools.chunked(if (tools.size > 5) (tools.size + 1) / 2 else tools.size).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { WorldTool(it, Modifier.weight(1f)) } }
    }
}

@Composable
private fun WorldTool(action: WorldAction, modifier: Modifier) {
    val colors = MM.colors
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(colors.line.copy(alpha = .35f))
            .clickable(role = Role.Button, onClick = action.onClick)
            .heightIn(min = 50.dp).padding(horizontal = 4.dp, vertical = 5.dp).testTag(action.tag),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        action.icon?.let { Icon(it, contentDescription = null, tint = colors.ink, modifier = Modifier.size(18.dp)) }
        Text(
            action.label, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp,
            lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
        )
    }
}

@Composable
fun WorldButton(action: WorldAction, modifier: Modifier = Modifier) {
    val colors = MM.colors
    val shape = CircleShape
    val ink = if (action.primary) GardenColors.OnGold else colors.ink
    Row(
        modifier.clip(shape)
            .then(if (action.primary) Modifier.background(GardenColors.Gold) else Modifier.border(1.dp, colors.line, shape))
            .clickable(role = Role.Button, onClick = action.onClick)
            .heightIn(min = 44.dp).padding(horizontal = 16.dp).testTag(action.tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        action.icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)) }
        Text(action.label, color = ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}
