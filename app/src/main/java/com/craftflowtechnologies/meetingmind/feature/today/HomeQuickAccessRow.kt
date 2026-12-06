package com.craftflowtechnologies.meetingmind.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppLook
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.ui.EntryPoints
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted

data class QuickAccessItem(val id: String, val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** A quiet, single-accent set of shortcuts for lower-priority Home actions. */
@Composable
fun HomeQuickAccessRow(
    onOpenFaith: () -> Unit,
    onOpenWork: () -> Unit,
    onOpenDevotional: () -> Unit,
    onOpenPrayer: () -> Unit,
    onOpenWord: () -> Unit,
    onOpenTestimonies: (() -> Unit)? = null,
    onOpenCreate: (() -> Unit)? = null,
    onOpenLearn: (() -> Unit)? = null,
    showWork: Boolean = true,
    showLearn: Boolean = true,
    modifier: Modifier = Modifier,
    /** Personal's garden; by default from the app's nav, so every home's row offers it. */
    onOpenPersonal: (() -> Unit)? = com.craftflowtechnologies.meetingmind.feature.personal.LocalPersonalNav.current?.onOpenGarden
) {
    // Only the spaces the person uses (Settings › What it's for). The row checks this itself, so
    // every home that shows it hides a turned-off space without each caller remembering to.
    // Verticals lead, in the bar's order, so Work and Learning are as visible as Faith.
    val identity = LocalAppIdentity.current
    val work = showWork && NotebookSpace.WORK in identity.spaces
    val learn = showLearn && onOpenLearn != null && NotebookSpace.LEARNING in identity.spaces
    val faith = identity.showsFaith
    val items = buildList {
        if (work) add(QuickAccessItem(EntryPoints.quickWork.id, EntryPoints.quickWork.label, Icons.Filled.Work, onOpenWork))
        if (learn) add(QuickAccessItem(EntryPoints.quickLearn.id, EntryPoints.quickLearn.label, Icons.Filled.School, onOpenLearn!!))
        if (faith) add(QuickAccessItem(EntryPoints.quickFaith.id, EntryPoints.quickFaith.label, Icons.Filled.Church, onOpenFaith))
        if (onOpenPersonal != null && NotebookSpace.PERSONAL in identity.spaces) add(QuickAccessItem("quick_personal", "Personal", Icons.Filled.LocalFlorist, onOpenPersonal))
        onOpenCreate?.let { add(QuickAccessItem(EntryPoints.quickCreate.id, EntryPoints.quickCreate.label, Icons.Filled.Palette, it)) }
        if (faith) {
            add(QuickAccessItem(EntryPoints.quickPrayer.id, EntryPoints.quickPrayer.label, Icons.Filled.Favorite, onOpenPrayer))
            add(QuickAccessItem(EntryPoints.quickDevotional.id, EntryPoints.quickDevotional.label, Icons.AutoMirrored.Filled.MenuBook, onOpenWord))
            onOpenTestimonies?.let { add(QuickAccessItem(EntryPoints.quickTestimonies.id, EntryPoints.quickTestimonies.label, Icons.Filled.Celebration, it)) }
        }
    }
    if (items.isEmpty()) return
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 2.dp)
    ) {
        items(items, key = { it.id }) { QuickAccessButton(it) }
    }
}

@Composable
private fun QuickAccessButton(item: QuickAccessItem, modifier: Modifier = Modifier) {
    val look = LocalAppLook.current
    Column(
        modifier.width(60.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = item.onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(look.accentSoft), contentAlignment = Alignment.Center) {
            Icon(item.icon, item.label, tint = look.accent, modifier = Modifier.size(22.dp))
        }
        Text(
            item.label, color = InkMuted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
