package com.craftflowtechnologies.meetingmind.feature.today

import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.OnSky
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.forTheme
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.FormatQuote
import com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import com.craftflowtechnologies.meetingmind.core.usage.AiActivity
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.ui.mm.glow.GlowButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.glow.GlowPeekCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.glow.rememberAiTime
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.craftflowtechnologies.meetingmind.core.ui.coachTarget
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.identity.AppIdentity
import com.craftflowtechnologies.meetingmind.core.identity.Avatar
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppLook
import com.craftflowtechnologies.meetingmind.core.timeline.TimeOfDaySky
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionVolume
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionVisible
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

val InterFamily = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold)
)
val OutfitFamily = FontFamily(
    Font(R.font.outfit_500, FontWeight.Medium),
    Font(R.font.outfit_600, FontWeight.SemiBold)
)

private val InkNavy: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = Ink
private val Slate: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = InkMuted
private val Hairline: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = Line

/** The companion's size in the hero sky: large enough for its 3D look to read. */
private val HeroCompanionSize = 150.dp

/**
 * The greeting's share of the card's width. The sun or moon takes the rest of the card, so the
 * greeting never runs under it. The companion takes the top end, so the greeting keeps less width then.
 */
internal const val GreetingWidthWithCompanion = 0.58f
internal const val GreetingWidthAlone = 0.62f

/** The sun or moon's radius, as a share of the card's shorter side. Sized to fit its column at 360 dp. */
private const val SkyBodyRadius = 0.085f

/** How far the sun or moon sweeps across its column, as a share of the card's width. */
private const val SkyBodySweep = 0.10f

/** The sun or moon on a card: its centre and radius in the same pixels the drawing uses. */
internal data class SkyBodyPlacement(val center: Offset, val radius: Float) {
    /** The body and its ring. Text must never overlap this. The halo is a soft glow and sits outside it. */
    val bounds: Rect
        get() = Rect(center.x - radius * 1.55f, center.y - radius, center.x + radius * 1.55f, center.y + radius)
}

/**
 * Where the sun or moon sits on a card of [size]. It rises low on the left of the column that the
 * greeting leaves free, peaks high, and sets low on the right. The greeting uses the first
 * [textFraction] of the width, so the body stays clear of it at any font scale.
 */
internal fun skyBodyPlacement(size: Size, sky: TimeOfDaySky, textFraction: Float, bobPx: Float = 0f): SkyBodyPlacement {
    val textEdge = size.width * textFraction
    val columnCenter = textEdge + (size.width - textEdge) / 2f
    val x = columnCenter + size.width * SkyBodySweep * (sky.arc - 0.5f)
    // The companion sits lower on the right (84 dp down), so the body rides the top of the right column,
    // above it. Its centre stays high enough that the body clears the companion.
    val horizon = size.height * 0.19f
    val peak = size.height * 0.10f
    val y = horizon - (horizon - peak) * sky.elevation
    return SkyBodyPlacement(Offset(x, y + bobPx), size.minDimension * SkyBodyRadius)
}

/** What the floating tile under the hero shows. */
data class HeroTile(val label: String, val title: String, val subtitle: String, val icon: ImageVector, val accent: Color, val onClick: () -> Unit)

object DailyInspirations {
    data class DailyVerse(val reference: String, val text: String)
    data class DailyQuote(val text: String, val author: String)

    val verses = listOf(
        DailyVerse("Joshua 1:9", "Be strong and courageous. Do not be afraid; do not be discouraged, for the Lord your God is with you."),
        DailyVerse("Philippians 4:13", "I can do all things through Christ who strengthens me."),
        DailyVerse("Jeremiah 29:11", "For I know the plans I have for you, plans to give you hope and a future."),
        DailyVerse("Proverbs 3:5-6", "Trust in the Lord with all your heart and lean not on your own understanding."),
        DailyVerse("Isaiah 40:31", "Those who hope in the Lord will renew their strength. They will soar on wings like eagles."),
        DailyVerse("Romans 8:28", "In all things God works for the good of those who love him."),
        DailyVerse("Psalm 23:1", "The Lord is my shepherd, I lack nothing. He leads me beside quiet waters.")
    )

    val quotes = listOf(
        DailyQuote("Faith does not eliminate questions. But faith knows where to take them.", "Elisabeth Elliot"),
        DailyQuote("Never be afraid to trust an unknown future to a known God.", "Corrie ten Boom"),
        DailyQuote("God never made a promise that was too good to be true.", "D.L. Moody"),
        DailyQuote("Prayer does not fit us for the greater work; prayer is the greater work.", "Oswald Chambers"),
        DailyQuote("Grace is not part of the way; grace is all of the way.", "C.S. Lewis"),
        DailyQuote("When you cannot trace His hand, you can always trust His heart.", "Charles Spurgeon"),
        DailyQuote("Let your life be shaped by the promises of God, not the problems of the day.", "A.W. Tozer")
    )
}

/**
 * Home's immersive header (PLAN_V2 F1), after the design the user supplied.
 *
 * It scrolls with the page. The hero is a lit, floating stage whose sky and orb follow the real
 * time of day — a sun rising, arcing and setting, a moon and stars at night:
 * - press and hold tilts the card toward your finger, then it springs back;
 * - the orb bobs over its cast shadow, and layers shift at different rates;
 * - as the page scrolls, the card recedes (tilts back, shrinks, fades);
 * - the "Up next" tile floats over the card's edge on its own plane.
 */
@Composable
fun HomeHeroHeader(
    identity: AppIdentity,
    greeting: String,
    contextLine: String?,
    streakLabel: String,
    weekLabel: String,
    inboxCount: Int,
    showSwitch: Boolean,
    switchLabel: String,
    tile: HeroTile,
    listState: LazyListState,
    /** Shows the "Up next" tile floating under the card. A home with its own next-up card turns it off. */
    showTile: Boolean = true,
    onAvatar: () -> Unit,
    onSearch: () -> Unit,
    onInbox: () -> Unit,
    onSwitch: () -> Unit,
    modifier: Modifier = Modifier,
    displayMode: HomeHeroDisplayMode = HomeHeroDisplayMode.DAILY_SCRIPTURE,
    scriptureReference: String? = null,
    scriptureText: String? = null,
    quoteText: String? = null,
    quoteAuthor: String? = null,
    onToggleMode: () -> Unit = {},
    onOpenDevotional: () -> Unit = {},
    /** Fixes the sky to a moment (previews and screenshots); null follows the clock. */
    at: Calendar? = null,
    /** Replaces the scripture, quote or stats line at the foot of the sky (the Personal home's question). */
    banner: (@Composable () -> Unit)? = null,
    /** The AI time the Glow button shows. The default reads the live usage state. */
    aiTime: AiTime = rememberAiTime(),
    /** Opens "Your AI time" (the peek card's "See where it went"). */
    onOpenAiTime: () -> Unit = {}
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        TopRow(identity, inboxCount, showSwitch, switchLabel, onAvatar, onSearch, onInbox, onSwitch, aiTime, onOpenAiTime)
        Spacer(Modifier.height(18.dp))
        HeroStage(
            greeting = greeting,
            contextLine = contextLine,
            streakLabel = streakLabel,
            weekLabel = weekLabel,
            identity = identity,
            tile = tile,
            showTile = showTile,
            listState = listState,
            at = at,
            displayMode = displayMode,
            scriptureReference = scriptureReference,
            scriptureText = scriptureText,
            quoteText = quoteText,
            quoteAuthor = quoteAuthor,
            onToggleMode = onToggleMode,
            onOpenDevotional = onOpenDevotional,
            banner = banner
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TopRow(
    identity: AppIdentity,
    inboxCount: Int,
    showSwitch: Boolean,
    switchLabel: String,
    onAvatar: () -> Unit,
    onSearch: () -> Unit,
    onInbox: () -> Unit,
    onSwitch: () -> Unit,
    aiTime: AiTime,
    onOpenAiTime: () -> Unit
) {
    val look = LocalAppLook.current
    val dateLabel = remember { SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date()) }
    val job by AiActivity.job.collectAsState()
    var peekOpen by remember { mutableStateOf(false) }
    // "Switch home" lives in the menu and on a long-press of the avatar, where the switch button was.
    val switchHome: (() -> Unit)? = if (showSwitch) onSwitch else null

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(50.dp)
                .border(1.dp, Hairline, CircleShape)
                .padding(3.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp)
                    .clip(CircleShape)
                    .combinedClickable(onClick = onAvatar, onLongClick = switchHome)
                    .semantics { contentDescription = "Your profile and menu" + (if (switchHome != null) ". Long-press to switch home" else "") }
                    .testTag("home_avatar")
            ) {
                Avatar(identity, 44.dp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(dateLabel, color = InkNavy, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape, color = SurfaceBase.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, Brush.verticalGradient(listOf(OnSky, Hairline))), shadowElevation = 10.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(4.dp)) {
                // The app menu: every space and feature, and Settings (core/navigation/AppMenu.kt).
                val appMenu = com.craftflowtechnologies.meetingmind.core.navigation.LocalAppMenu.current
                DockButton(Color.Transparent, "home_menu_button", { appMenu.open(null, switchHome = switchHome) }) {
                    Icon(Icons.Outlined.Apps, contentDescription = "Menu: every space and feature, and Settings", tint = InkNavy, modifier = Modifier.size(19.dp))
                }
                DockButton(Color.Transparent, "home_search_button", onSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search everything", tint = InkNavy, modifier = Modifier.size(19.dp))
                }
                DockButton(Color.Transparent, "home_inbox_button", onInbox) {
                    BadgedBox(badge = {
                        if (inboxCount > 0) Badge(containerColor = look.accent) { Text("$inboxCount", color = OnSky, fontSize = 10.sp) }
                    }) { Icon(Icons.Outlined.Notifications, contentDescription = "Inbox", tint = InkNavy, modifier = Modifier.size(19.dp)) }
                }
                // Glow: the AI time orb. Tap opens the peek card anchored under it; outside tap closes it.
                Box(Modifier.wrapContentSize()) {
                    val aiSheet = com.craftflowtechnologies.meetingmind.feature.aitime.LocalAiTimeSheet.current
                    GlowButton(time = aiTime, working = job != null, onClick = {
                        // Resting: the orb explains the refill straight away; otherwise a quick peek first.
                        if (aiTime.mood == com.craftflowtechnologies.meetingmind.core.usage.GlowMood.RESTING && aiSheet != null) aiSheet.orbTapped(aiTime)
                        else peekOpen = !peekOpen
                    })
                    if (peekOpen) Popup(
                        alignment = Alignment.TopEnd,
                        offset = IntOffset(0, with(LocalDensity.current) { 56.dp.roundToPx() }),
                        onDismissRequest = { peekOpen = false },
                        properties = PopupProperties(focusable = true)
                    ) {
                        GlowPeekCard(
                            time = aiTime,
                            working = job != null,
                            onSeeWhereItWent = { peekOpen = false; onOpenAiTime(); aiSheet?.showAiTime() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockButton(background: Color, tag: String, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.coachTarget(tag).size(38.dp).clip(CircleShape).background(background).clickable(onClick = onClick).testTag(tag),
        content = content
    )
}

@Composable
private fun HeroStage(
    greeting: String,
    contextLine: String?,
    streakLabel: String,
    weekLabel: String,
    identity: AppIdentity,
    tile: HeroTile,
    showTile: Boolean,
    listState: LazyListState,
    at: Calendar?,
    displayMode: HomeHeroDisplayMode = HomeHeroDisplayMode.DAILY_SCRIPTURE,
    scriptureReference: String? = null,
    scriptureText: String? = null,
    quoteText: String? = null,
    quoteAuthor: String? = null,
    onToggleMode: () -> Unit = {},
    onOpenDevotional: () -> Unit = {},
    banner: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val look = LocalAppLook.current
    val scope = rememberCoroutineScope()
    // The companion leads the greeting (§5.3); when it is filtered out the greeting keeps its old width.
    val companionShown = rememberCompanionVisible(CompanionPage.HOME)
    val greetingFraction = if (companionShown) GreetingWidthWithCompanion else GreetingWidthAlone
    val rotX = remember { Animatable(0f) }
    val rotY = remember { Animatable(0f) }
    val reducedMotion = remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }

    // The sky for this minute.
    val now = at ?: Calendar.getInstance()
    val sky = remember(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE) / 5, identity.look) {
        TimeOfDaySky.at(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), warm = identity.look == com.craftflowtechnologies.meetingmind.core.identity.LookAndFeel.SANCTUARY)
    }

    val idle = rememberInfiniteTransition(label = "hero_idle")
    val float = idle.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(3800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "orb_float"
    )
    val twinkle = idle.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "twinkle")
    val still = remember { mutableStateOf(0f) }
    val bob: State<Float> = if (reducedMotion) still else float
    val sparkle: State<Float> = if (reducedMotion) still else twinkle

    // How far the page has scrolled past the hero: 0 at rest, 1 once it's gone.
    val scroll by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 900f).coerceIn(0f, 1f)
        }
    }

    val cardShape = RoundedCornerShape(36.dp)
    val top = Color(sky.skyTop)
    val bottom = Color(sky.skyBottom)
    val stars = remember { List(28) { Triple(Random(it * 31 + 7).nextFloat(), Random(it * 17 + 3).nextFloat() * 0.7f, Random(it).nextFloat()) } }

    // The 38 dp under the card is for the floating Up next tile; without it the card sits flush.
    Box(Modifier.fillMaxWidth().height(if (showTile) 338.dp else 300.dp)) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(300.dp)
                .graphicsLayer {
                    rotationX = rotX.value + scroll * 14f
                    rotationY = rotY.value
                    cameraDistance = 14f * density
                    val s = 1f - scroll * 0.06f
                    scaleX = s; scaleY = s
                    alpha = 1f - scroll * 0.35f
                    translationY = scroll * 120f
                }
                .shadow(28.dp, cardShape, ambientColor = bottom.copy(alpha = 0.35f), spotColor = bottom.copy(alpha = 0.6f))
                .clip(cardShape)
                .drawBehind { drawSky(top, bottom, sky, stars, sparkle.value, greetingFraction) }
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.04f))), cardShape)
                .pointerInput(Unit) {
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    detectTapGestures(onPress = { touch ->
                        val nx = (touch.x / w - 0.5f) * 2f
                        val ny = (touch.y / h - 0.5f) * 2f
                        scope.launch { rotY.animateTo(nx * 9f, spring(stiffness = Spring.StiffnessMedium)) }
                        scope.launch { rotX.animateTo(-ny * 7f, spring(stiffness = Spring.StiffnessMedium)) }
                        tryAwaitRelease()
                        scope.launch { rotY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                        scope.launch { rotX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                    })
                }
                .testTag("home_hero")
        ) {
            // The sun or moon travels its arc through the day, in the column the greeting leaves free.
            Canvas(
                Modifier.fillMaxSize().graphicsLayer {
                    translationX = -rotY.value * 2.2f * density
                    translationY = scroll * 60f + rotX.value * 2f * density
                }
            ) { drawOrb(sky, bob.value, greetingFraction) }

            val lateNight = now.get(Calendar.HOUR_OF_DAY).let { it >= 22 || it < 5 }
            Column(Modifier.align(Alignment.TopStart).fillMaxWidth(greetingFraction).padding(start = 24.dp, top = 30.dp)) {
                Text(
                    greeting, color = OnSky, fontFamily = if (identity.faithFirst) look.headingFont else OutfitFamily,
                    fontWeight = FontWeight.Medium, fontSize = 27.sp, lineHeight = 32.sp, letterSpacing = (-0.6).sp, maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (contextLine != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(contextLine, color = Color.White.copy(alpha = 0.78f), fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }

            // The companion, large and in the sky: it leans toward a touch or the phone's tilt (the 3D layer).
            Box(Modifier.align(Alignment.TopEnd).padding(top = 84.dp, end = 6.dp)) {
                CompositionLocalProvider(LocalCompanionVolume provides true) {
                    ZuriSlot(
                        CompanionPage.HOME, HeroCompanionSize,
                        state = if (lateNight) CompanionState.SLEEPY else CompanionState.IDLE,
                        offerShow = true
                    )
                }
            }

            // From the same clock as the sky, so a fixed [at] (previews, goldens) gives a fixed verse and quote.
            val dayOfYear = now.get(Calendar.DAY_OF_YEAR)
            val fallbackVerse = remember(dayOfYear) { DailyInspirations.verses[dayOfYear % DailyInspirations.verses.size] }
            val fallbackQuote = remember(dayOfYear) { DailyInspirations.quotes[dayOfYear % DailyInspirations.quotes.size] }

            val refToUse = scriptureReference?.ifBlank { null } ?: fallbackVerse.reference
            val textToUse = scriptureText?.ifBlank { null } ?: fallbackVerse.text
            val quoteToUse = quoteText?.ifBlank { null } ?: fallbackQuote.text
            val authorToUse = quoteAuthor?.ifBlank { null } ?: fallbackQuote.author

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 48.dp)
            ) {
                // Scripture and the devotional quote belong to Faith; without it the hero shows the day's stats.
                if (banner != null) banner() else when (if (identity.showsFaith) displayMode else HomeHeroDisplayMode.STATS) {
                    HomeHeroDisplayMode.DAILY_SCRIPTURE -> {
                        HeroScriptureBanner(
                            reference = refToUse,
                            verseText = textToUse,
                            accent = Color(sky.orbBody),
                            onToggle = onToggleMode,
                            onClick = onOpenDevotional
                        )
                    }
                    HomeHeroDisplayMode.DAILY_QUOTE -> {
                        HeroQuoteBanner(
                            quote = quoteToUse,
                            author = authorToUse,
                            accent = Color(sky.orbBody),
                            onClick = onOpenDevotional
                        )
                    }
                    HomeHeroDisplayMode.STATS -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassChip(Icons.Outlined.LocalFireDepartment, streakLabel, Color(sky.orbBody), onClick = onToggleMode)
                            GlassChip(if (identity.faithFirst) Icons.Outlined.AutoStories else Icons.Outlined.EditNote, weekLabel, Color(sky.orbBody), onClick = onToggleMode)
                        }
                    }
                }
            }
        }

        // Up next, floating over the card's lower edge.
        if (showTile) Surface(
            onClick = tile.onClick, shape = RoundedCornerShape(26.dp), color = SurfaceBase,
            border = BorderStroke(1.dp, Hairline), shadowElevation = 16.dp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).fillMaxWidth().height(76.dp)
                .graphicsLayer {
                    translationX = rotY.value * -2.6f * density
                    translationY = -rotX.value * 2.2f * density
                }
                .coachTarget("tile")
                .testTag("home_up_next_tile")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(tile.accent, lerp(tile.accent, InkNavy, 0.6f))))
                ) { Icon(tile.icon, contentDescription = null, tint = OnSky, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tile.label, color = Slate, fontFamily = InterFamily, fontSize = 11.5.sp, maxLines = 1)
                    Text(tile.title, color = InkNavy, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(tile.subtitle, color = Slate, fontFamily = InterFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).clip(CircleShape).background(InkNavy)) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = OnInk, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun HeroScriptureBanner(
    reference: String,
    verseText: String,
    accent: Color,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = SurfaceBase.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_scripture_banner")
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onToggle,
                shape = CircleShape,
                color = accent.copy(alpha = 0.25f),
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.AutoStories,
                        contentDescription = "Switch to quote or stats",
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    reference,
                    color = accent,
                    fontSize = 11.5.sp,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    verseText,
                    color = OnSky,
                    fontSize = 12.sp,
                    fontFamily = InterFamily,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HeroQuoteBanner(
    quote: String,
    author: String?,
    accent: Color,
    onClick: () -> Unit
) {
    // The quote belongs to the sky, not inside another card. Its entire surface remains tappable
    // while the visual treatment stays intentionally typographic and quiet.
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp).testTag("hero_quote_banner")
    ) {
        if (author != null) {
            Text(
                author.uppercase(), color = accent, fontSize = 10.5.sp, letterSpacing = 0.7.sp,
                fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, maxLines = 1
            )
        }
        Text(
            "“$quote”", color = OnSky, fontSize = 14.sp, fontFamily = InterFamily,
            fontWeight = FontWeight.Medium, lineHeight = 19.sp, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = if (author == null) 0.dp else 3.dp)
        )
    }
}

@Composable
private fun GlassChip(icon: ImageVector, label: String, tint: Color, onClick: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(CircleShape).background(SurfaceBase.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = OnSky, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, maxLines = 1)
    }
}

/** Icons and labels for the tile, by what's next. */
object HeroTiles {
    fun eventIcon() = Icons.Outlined.Event
    fun recordIcon() = Icons.Outlined.Mic
    fun noteIcon() = Icons.Outlined.EditNote
    fun faithIcon() = Icons.Outlined.AutoStories
}

// ─────────────────────────────────────────────────────────────────────────────
// Drawing: the sky and the orb
// ─────────────────────────────────────────────────────────────────────────────

private fun DrawScope.drawSky(top: Color, bottom: Color, sky: TimeOfDaySky, stars: List<Triple<Float, Float, Float>>, twinkle: Float, textFraction: Float) {
    drawRect(Brush.linearGradient(listOf(top, lerp(top, bottom, 0.6f), bottom), start = Offset.Zero, end = Offset(size.width * 0.6f, size.height)))

    // Stars at night, each twinkling on its own phase.
    if (sky.stars > 0f) {
        stars.forEach { (x, y, phase) ->
            val t = ((twinkle + phase) % 1f)
            val a = sky.stars * (0.35f + 0.65f * kotlin.math.abs(t * 2f - 1f))
            drawCircle(Color.White.copy(alpha = a.coerceIn(0f, 1f)), radius = (0.8f + phase * 1.4f).dp.toPx(), center = Offset(x * size.width, y * size.height))
        }
    }

    // Light pooling around where the orb is.
    val orb = skyBodyPlacement(size, sky, textFraction).center
    drawCircle(
        Brush.radialGradient(listOf(Color(sky.glow).copy(alpha = if (sky.isMoon) 0.22f else 0.38f), Color.Transparent), center = orb, radius = size.width * 0.55f),
        radius = size.width * 0.55f, center = orb
    )

    // Faint arcs from the lower left give the plane depth.
    val origin = Offset(size.width * 0.05f, size.height * 1.02f)
    listOf(0.35f, 0.55f, 0.78f).forEachIndexed { i, f ->
        drawCircle(Color.White.copy(alpha = 0.06f - i * 0.015f), radius = size.width * f, center = origin, style = Stroke(1.dp.toPx()))
    }
    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), endY = size.height * 0.45f))
}

private fun DrawScope.drawOrb(sky: TimeOfDaySky, bob: Float, textFraction: Float) {
    val placement = skyBodyPlacement(size, sky, textFraction, bob * 6.dp.toPx())
    val r = placement.radius
    val c = placement.center
    val light = Color(sky.orbLight)
    val body = Color(sky.orbBody)
    val deep = Color(sky.orbDeep)

    // Cast shadow on the "floor", shrinking as the orb rises.
    val shadowCenter = Offset(c.x, size.height * 0.86f)
    val shadowRadius = r * 1.5f * (1f + 0.08f * bob) * (1f - 0.4f * sky.elevation)
    scale(1f, 0.22f, pivot = shadowCenter) {
        drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent), center = shadowCenter, radius = shadowRadius), shadowRadius, shadowCenter)
    }

    val ringW = r * 3.1f
    val ringH = ringW * 0.26f
    val ringTopLeft = Offset(c.x - ringW / 2f, c.y - ringH / 2f)
    val ringSize = Size(ringW, ringH)
    val ringStroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
    if (!sky.isMoon) rotate(-16f, pivot = c) {
        drawArc(Color.White.copy(alpha = 0.28f), 180f, 180f, false, ringTopLeft, ringSize, style = ringStroke)
    }

    // Ambient glow (a halo for the moon).
    drawCircle(Brush.radialGradient(listOf(Color(sky.glow).copy(alpha = if (sky.isMoon) 0.35f else 0.5f), Color.Transparent), center = c, radius = r * 2.1f), r * 2.1f, c)

    // Body, lit from the upper left.
    drawCircle(Brush.radialGradient(0f to light, 0.45f to body, 1f to deep, center = Offset(c.x - r * 0.35f, c.y - r * 0.40f), radius = r * 1.55f), r, c)

    if (sky.isMoon) {
        // Soft craters.
        listOf(Triple(0.30f, -0.20f, 0.22f), Triple(-0.25f, 0.28f, 0.16f), Triple(0.05f, 0.45f, 0.10f), Triple(-0.38f, -0.30f, 0.09f)).forEach { (dx, dy, rr) ->
            drawCircle(deep.copy(alpha = 0.28f), radius = r * rr, center = Offset(c.x + r * dx, c.y + r * dy))
        }
    }

    // Terminator: darkens the lower right so it reads as a sphere.
    drawCircle(Brush.radialGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.30f), center = Offset(c.x - r * 0.2f, c.y - r * 0.25f), radius = r * 1.35f), r, c)

    // Specular highlight.
    val hl = Offset(c.x - r * 0.42f, c.y - r * 0.48f)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = if (sky.isMoon) 0.6f else 0.9f), Color.Transparent), center = hl, radius = r * 0.38f), r * 0.38f, hl)

    if (!sky.isMoon) rotate(-16f, pivot = c) {
        drawArc(Color.White.copy(alpha = 0.9f), 0f, 180f, false, ringTopLeft, ringSize, style = ringStroke)
    }
}
