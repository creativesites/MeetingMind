package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM

// ---------------------------------------------------------------------------------------------
// The editorial sections under the First Light hero (design/home-first-light): sections set off by
// a small label and a hairline, the way a magazine does it, instead of one more rounded card.
//  - Today: the day's events and captures as one thread of times (what the hero's lanterns were).
//  - From your notes: one real line from one real note, and the plays it can start.
//  - For someone new: three reasons, then the other ways to begin.
// Stateless. Callers pad nothing: each section pads its own side margin (HorizonMargin).
// ---------------------------------------------------------------------------------------------

/** Today as one thread: each event or capture is a time and a title on a line that runs through the day. */
@Composable
fun HorizonDayThread(stops: List<HorizonStop>, modifier: Modifier = Modifier) {
    if (stops.isEmpty()) return
    val colors = MM.colors
    Column(modifier.fillMaxWidth().testTag("horizon_thread")) {
        HorizonSectionHeader("Today", Modifier.padding(horizontal = HorizonMargin))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = HorizonMargin, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            stops.forEachIndexed { i, stop ->
                Column(
                    Modifier
                        .widthIn(min = 112.dp, max = 168.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = stop.onClick)
                        .semantics { contentDescription = "${stop.time}, ${stop.title}" }
                        .padding(top = 10.dp, bottom = 10.dp, end = 16.dp)
                ) {
                    // The thread: a dot in the stop's colour, and the line running on to the next.
                    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                        val y = size.height / 2f
                        val r = 4.dp.toPx()
                        if (i < stops.lastIndex) drawLine(colors.line, Offset(r * 2.6f, y), Offset(size.width + 16.dp.toPx(), y), strokeWidth = 1.dp.toPx())
                        drawCircle(if (stop.past) stop.color.copy(alpha = 0.45f) else stop.color, radius = r, center = Offset(r, y))
                    }
                    Text(
                        stop.time, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp,
                        color = if (stop.past) colors.inkMuted else colors.ink, modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        stop.title, fontSize = 14.sp, lineHeight = 19.sp, color = if (stop.past) colors.inkMuted else colors.inkSecondary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

/** One real line from one real note, set as a pull quote, with the plays it can start on the companion's stage. */
@Composable
fun HorizonSparkSection(spark: HorizonSpark, modifier: Modifier = Modifier) {
    val colors = MM.colors
    Column(modifier.fillMaxWidth().padding(horizontal = HorizonMargin).testTag("horizon_spark")) {
        HorizonSectionHeader("From your notes")
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = "Open note", onClick = spark.onOpen)
                .padding(top = 16.dp, bottom = 8.dp)
        ) {
            Text(
                "“${spark.quote}”", fontFamily = FrauncesFamily, fontStyle = FontStyle.Italic,
                fontSize = 21.sp, lineHeight = 29.sp, color = colors.ink
            )
            Text(spark.source, fontSize = 13.sp, color = colors.inkMuted, modifier = Modifier.padding(top = 10.dp))
        }
        if (spark.plays.isNotEmpty()) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            spark.plays.forEachIndexed { i, (label, onClick) ->
                Box(
                    Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .then(if (i == 0) Modifier.background(colors.accent) else Modifier.border(1.dp, colors.line, RoundedCornerShape(22.dp)))
                        .clickable(role = Role.Button, onClick = onClick)
                        .padding(horizontal = 16.dp)
                        .testTag("horizon_spark_play_$i"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (i == 0) colors.onAccent else colors.ink, maxLines = 1)
                }
            }
        }
    }
}

/** For someone new: what makes the app different, then the other ways to begin. */
@Composable
fun HorizonFirstSteps(reasons: List<HorizonReason>, starts: List<HorizonStart>, modifier: Modifier = Modifier) {
    val colors = MM.colors
    Column(modifier.fillMaxWidth().padding(horizontal = HorizonMargin).testTag("horizon_first_steps")) {
        HorizonSectionHeader("What makes it different")
        reasons.forEachIndexed { i, reason ->
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.Top) {
                Text("${i + 1}", fontFamily = FrauncesFamily, fontSize = 24.sp, lineHeight = 26.sp, color = colors.inkMuted, modifier = Modifier.width(36.dp))
                Column(Modifier.weight(1f)) {
                    Text(reason.title, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp, color = colors.ink)
                    Text(reason.line, fontSize = 15.sp, lineHeight = 22.sp, color = colors.inkSecondary, modifier = Modifier.padding(top = 4.dp))
                }
            }
            if (i < reasons.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.lineSoft))
        }

        if (starts.isNotEmpty()) {
            HorizonSectionHeader("Or start another way", Modifier.padding(top = 16.dp))
            starts.forEachIndexed { i, start ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable(role = Role.Button, onClick = start.onClick)
                        .padding(vertical = 12.dp)
                        .testTag("horizon_start_${start.key}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(start.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                        Text(start.line, fontSize = 14.sp, lineHeight = 20.sp, color = colors.inkMuted, modifier = Modifier.padding(top = 2.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(32.dp).clip(CircleShape).background(colors.surfaceSunk), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = colors.ink, modifier = Modifier.size(16.dp))
                    }
                }
                if (i < starts.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.lineSoft))
            }
        }
    }
}
