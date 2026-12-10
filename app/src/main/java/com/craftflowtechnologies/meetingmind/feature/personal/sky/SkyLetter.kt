package com.craftflowtechnologies.meetingmind.feature.personal.sky

import android.text.format.DateUtils
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * While Zuri reads: a few stars rise from the sky and drift into an envelope, its flap folds shut
 * and a wax seal presses on. Loops until the letter is written. Still (envelope sealed) when motion is off.
 */
@Composable
internal fun ZuriEnvelope(animate: Boolean, modifier: Modifier = Modifier) {
    val t = if (animate) {
        val v by rememberInfiniteTransition(label = "envelope").animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "envelope_t")
        v
    } else 1f
    Canvas(modifier.size(width = 132.dp, height = 96.dp)) { drawEnvelope(t) }
}

private fun DrawScope.drawEnvelope(t: Float) {
    val w = size.width
    val h = size.height
    val body = Size(w * 0.7f, h * 0.5f)
    val left = (w - body.width) / 2f
    val top = h - body.height - 4f
    // Stars, 0 to 0.55: each rises from below the frame and falls into the open envelope.
    val starsIn = (t / 0.55f).coerceIn(0f, 1f)
    for (i in 0 until 5) {
        val k = ((starsIn * 1.4f) - i * 0.1f).coerceIn(0f, 1f)
        if (k <= 0f || k >= 1f) continue
        val sx = w * (0.15f + 0.17f * i)
        val start = Offset(sx, h * 0.05f)
        val end = Offset(w / 2f, top + body.height * 0.3f)
        val p = start + (end - start) * k
        val a = sin(PI.toFloat() * k)
        drawCircle(GardenColors.Ember.copy(alpha = 0.35f * a), radius = 6.dp.toPx(), center = p)
        drawCircle(GardenColors.Star.copy(alpha = a), radius = 1.8f.dp.toPx(), center = p)
    }
    // The envelope.
    drawRoundRect(JournalColors.Envelope, Offset(left, top), body, androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
    val fold = Path().apply {
        moveTo(left, top + body.height); lineTo(w / 2f, top + body.height * 0.45f); lineTo(left + body.width, top + body.height)
    }
    drawPath(fold, JournalColors.PaperEdge, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    // The flap: open (pointing up) until 0.6, folds shut by 0.75.
    val close = ((t - 0.6f) / 0.15f).coerceIn(0f, 1f)
    val tipY = top - body.height * 0.55f * (1f - close) + body.height * 0.5f * close
    val flap = Path().apply { moveTo(left, top); lineTo(w / 2f, tipY); lineTo(left + body.width, top); close() }
    drawPath(flap, if (close < 0.5f) JournalColors.PaperEdge else JournalColors.Envelope)
    drawPath(flap, JournalColors.PaperShade, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    // The seal presses on at 0.8 with a little overshoot.
    val seal = ((t - 0.78f) / 0.1f).coerceIn(0f, 1f)
    if (seal > 0f) {
        val s = if (seal < 1f) 1.4f - 0.4f * seal else 1f
        val c = Offset(w / 2f, top + body.height * 0.48f)
        val r = 8.dp.toPx() * s
        drawCircle(JournalColors.WaxDeep, radius = r * 1.08f, center = c + Offset(0f, 1.dp.toPx()))
        drawCircle(JournalColors.Wax, radius = r, center = c)
        drawCircle(JournalColors.WaxDeep, radius = r * 0.55f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f.dp.toPx()))
    }
}

/**
 * Zuri's read as a letter, over the sky: ruled journal paper that unfolds, a wax seal, the theme,
 * the letter, Zuri's name, the nights it was written from (each opens its page), where it was
 * written, and "Keep it in my journal" / "Ask again".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ZuriLetter(
    theme: String,
    text: String,
    cloud: Boolean,
    nights: List<ReflectionEntry>,
    kept: Boolean,
    animate: Boolean,
    onOpenNote: (String) -> Unit,
    onKeep: () -> Unit,
    onAskAgain: () -> Unit,
    onClose: () -> Unit
) {
    val unfold = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { if (animate) unfold.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val context = LocalContext.current
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.82f), Color.Black.copy(alpha = 0.9f))))
            // Taps on the dim sky go nowhere; the letter has its own way back.
            // (A pointer handler, not clickable: clickable would merge the letter into one button for TalkBack.)
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding().navigationBarsPadding()
            .testTag("sky_letter")
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                val close = stringResource(R.string.sky_letter_close)
                Box(
                    Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose)
                        .semantics { contentDescription = close }.testTag("sky_letter_close"),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Close, contentDescription = null, tint = GardenColors.Star) }
            }
            Spacer(Modifier.height(18.dp))
            Box {
                Column(
                    Modifier.fillMaxWidth()
                        .then(
                            // Unfolds from the top, like a folded sheet opening down; no layer once open.
                            if (unfold.value < 1f) Modifier.graphicsLayer {
                                val k = unfold.value
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                rotationX = (1f - k) * -70f
                                scaleY = 0.35f + 0.65f * k
                                alpha = (k * 2f).coerceAtMost(1f)
                                cameraDistance = 16f * density
                            } else Modifier
                        )
                        .shadow(10.dp, RoundedCornerShape(6.dp))
                        .clip(RoundedCornerShape(6.dp))
                        .background(JournalColors.Paper)
                        .drawBehind { ruled() }
                        .padding(start = 40.dp, end = 22.dp, top = 34.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.sky_letter_kicker, theme.uppercase(Locale.getDefault())),
                        color = JournalColors.SealInk, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp
                    )
                    Text(
                        stringResource(R.string.sky_letter_title), color = JournalColors.Ink, fontFamily = FrauncesFamily,
                        fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 32.sp, modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text, color = JournalColors.Ink, fontFamily = FrauncesFamily, fontSize = 17.sp, lineHeight = 26.sp,
                        modifier = Modifier.testTag("sky_zuri_text")
                    )
                    Text(
                        "— " + stringResource(R.string.sky_letter_sign), color = JournalColors.Indigo, fontFamily = CaveatFamily, fontSize = 26.sp,
                        modifier = Modifier.align(Alignment.End).padding(end = 6.dp)
                    )
                    if (nights.isNotEmpty()) {
                        Text(
                            stringResource(R.string.sky_letter_nights), color = JournalColors.InkSoft, fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            nights.forEach { e ->
                                val date = DateUtils.formatDateTime(context, e.createdAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR)
                                Text(
                                    date, color = JournalColors.Ink, fontFamily = InterFamily, fontSize = 13.sp,
                                    modifier = Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp)).border(1.dp, JournalColors.PaperEdge, RoundedCornerShape(18.dp))
                                        .clickable(role = Role.Button, onClickLabel = "Open the reflection") { onOpenNote(e.id) }
                                        .padding(horizontal = 12.dp, vertical = 9.dp).testTag("sky_letter_night_${e.id}")
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(if (cloud) R.string.sky_source_cloud else R.string.sky_source_device),
                        color = JournalColors.InkSoft, fontFamily = InterFamily, fontSize = 12.sp
                    )
                }
                // The wax seal on the letter's top edge.
                Canvas(Modifier.align(Alignment.TopCenter).size(44.dp).graphicsLayer { translationY = -20.dp.toPx(); alpha = unfold.value }) {
                    val c = center
                    drawCircle(JournalColors.WaxDeep, radius = size.minDimension * 0.47f, center = c + Offset(0f, 2.dp.toPx()))
                    drawCircle(JournalColors.Wax, radius = size.minDimension * 0.44f, center = c)
                    drawCircle(JournalColors.WaxDeep, radius = size.minDimension * 0.27f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f.dp.toPx()))
                    // A small star pressed into the wax.
                    val r = size.minDimension * 0.12f
                    val star = Path().apply {
                        for (i in 0 until 10) {
                            val a = -PI / 2 + i * PI / 5
                            val rr = if (i % 2 == 0) r else r * 0.45f
                            val p = Offset(c.x + (rr * kotlin.math.cos(a)).toFloat(), c.y + (rr * kotlin.math.sin(a)).toFloat())
                            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                        }
                        close()
                    }
                    drawPath(star, JournalColors.WaxDeep)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                        .background(if (kept) GardenColors.GoldDeep else GardenColors.Gold)
                        .clickable(role = Role.Button, enabled = !kept, onClick = onKeep).testTag("sky_letter_keep"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(if (kept) R.string.sky_letter_kept else R.string.sky_letter_keep),
                        color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                    )
                }
                Box(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).border(1.dp, GardenColors.Star.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                        .clickable(role = Role.Button, onClick = onAskAgain).testTag("sky_zuri").padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) { Text(stringResource(R.string.sky_letter_again), color = GardenColors.Star, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Journal paper: blue rules and a red margin. */
private fun DrawScope.ruled() {
    val step = 26.dp.toPx()
    var y = 60.dp.toPx()
    while (y < size.height - 8.dp.toPx()) {
        drawLine(JournalColors.Rule, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        y += step
    }
    val m = 28.dp.toPx()
    drawLine(JournalColors.Margin, Offset(m, 0f), Offset(m, size.height), 1.dp.toPx())
}
