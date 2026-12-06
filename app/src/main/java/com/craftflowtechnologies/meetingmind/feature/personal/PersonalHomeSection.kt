package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenWindowTile
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily

/** What the Personal home (HomeStyle.PERSONAL) shows from the garden, and where its taps go. */
data class PersonalHomeData(
    val state: PersonalUiState,
    val onAnswerAloud: () -> Unit,
    val onOpenGarden: () -> Unit,
    val onOpenPractices: () -> Unit,
    val onPlantNew: () -> Unit,
    val onTend: (id: String, done: Boolean) -> Unit,
    val onOpenSeedJar: () -> Unit,
    val onOpenSky: () -> Unit,
    val onOpenNote: (String) -> Unit
)

/**
 * The day's question at the foot of the home's sky, in place of the verse or the stats: glass on
 * the sky, with a gold mic that answers it out loud.
 */
@Composable
fun PersonalHeroQuestion(label: String, question: String, onAnswer: () -> Unit, glass: Color, ink: Color, inkSoft: Color) {
    Surface(
        onClick = onAnswer, shape = RoundedCornerShape(18.dp), color = glass,
        border = BorderStroke(1.dp, ink.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().testTag("hero_question_banner")
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, color = inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.sp)
                Text(question, color = ink, fontFamily = OutfitFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(38.dp).clip(CircleShape).background(GardenColors.Gold), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Mic, contentDescription = stringResource(R.string.garden_answer_aloud), tint = GardenColors.OnGold, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * The Personal home's own part, under the hero: the garden at this hour, what to tend today,
 * the seed jar and the sky, and what was added lately. The rest of the home (spaces, plan,
 * faith and work tiles) is the Today home's, so every home feels like one app.
 */
@Composable
fun PersonalHomeSection(data: PersonalHomeData, modifier: Modifier = Modifier) {
    val tiles = GardenColors.tiles(com.craftflowtechnologies.meetingmind.ui.theme.MM.colors.isDark)
    val s = data.state
    Column(modifier.fillMaxWidth().testTag("personal_home_section")) {
        val growing = s.plants.count { !it.bloomed }
        val line = if (growing == 0) stringResource(R.string.garden_home_line_empty)
            else androidx.compose.ui.res.pluralStringResource(R.plurals.garden_home_line, growing, growing)
        GardenWindowTile(onClick = data.onOpenGarden, modifier = Modifier.padding(horizontal = 16.dp), height = 200.dp, line = line)
        ToTend(s, tiles, onOpenPlant = { id -> GardenRequests.openPlant.value = id; data.onOpenGarden() }, onPlantNew = data.onPlantNew, onOpenPractices = data.onOpenPractices, onTend = data.onTend)
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            JarTile(s, tiles, data.onOpenSeedJar, Modifier.weight(1f))
            SkyTile(s, tiles, data.onOpenSky, Modifier.weight(1f))
        }
        if (s.recent.isNotEmpty()) Recent(s.recent.take(3), data.onOpenNote)
    }
}
