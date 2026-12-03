package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.absoluteValue

/**
 * The pages kept, as a book on the desk: newest first, turned like paper (each page lifts from the
 * spine, casts a shadow on the next and catches the light as it goes). Month tabs jump through the
 * year; a page from a year ago today wears a ribbon.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JournalPagesScreen(
    pages: List<JournalPageUi>,
    today: LocalDate,
    animate: Boolean,
    time: State<Float>,
    onOpen: (String) -> Unit,
    onWrite: () -> Unit,
    onClose: () -> Unit,
    pager: PagerState = rememberPagerState { pages.size }
) {
    val desk = JournalColors.desk(MM.colors.isDark)
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().drawBehind { drawDesk(desk, time.value) }.testTag("journal_pages")) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            JournalTopBar(desk, onClose, null)
            Text(
                stringResource(R.string.journal_pages), color = desk.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 28.sp,
                modifier = Modifier.padding(horizontal = 22.dp).semantics { heading() }
            )
            if (pages.isEmpty()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.journal_pages_empty), color = desk.ink, fontFamily = FrauncesFamily, fontSize = 22.sp)
                    Text(stringResource(R.string.journal_pages_empty_line), color = desk.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
                    GoldPill(stringResource(R.string.journal_write_today), "journal_pages_write", onClick = onWrite)
                }
                return@Column
            }
            MonthTabs(pages, today, pager, desk.ink, desk.inkSoft) { scope.launch { if (animate) pager.animateScrollToPage(it) else pager.scrollToPage(it) } }
            HorizontalPager(
                state = pager, modifier = Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1,
                key = { pages[it].noteId }
            ) { i ->
                val offset = (pager.currentPage - i) + pager.currentPageOffsetFraction
                Box(
                    Modifier.fillMaxSize()
                        .zIndex(if (offset > 0f) 2f else 1f - offset.absoluteValue)
                        .graphicsLayer {
                            // Pages stack in place: the one leaving turns over from the spine;
                            // the next lies still beneath it.
                            translationX = offset * size.width
                            if (offset > 0f) {
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                rotationY = -178f * offset.coerceAtMost(1f)
                                cameraDistance = 16f * density
                                alpha = if (offset > 0.5f) 0f else 1f
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    JournalPageCard(
                        pages[i], today,
                        Modifier.fillMaxSize().drawWithContent {
                            drawContent()
                            // The page beneath darkens under the turning one; the turning one catches the light.
                            if (offset < 0f) drawRect(Color.Black.copy(alpha = 0.18f * (1f + offset).coerceIn(0f, 1f) * offset.absoluteValue.coerceAtMost(1f) * 2f))
                            if (offset > 0f) drawRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.35f * offset), Color.White.copy(alpha = 0f))))
                        },
                        onOpen = onOpen
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                QuietPill(stringResource(R.string.journal_newer), "journal_newer", desk) {
                    scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) }
                }
                Text(
                    if (pager.currentPage == 0 && pages.size > 1) stringResource(R.string.journal_turn_hint) else "${pager.currentPage + 1} / ${pages.size}",
                    color = desk.inkSoft, fontFamily = InterFamily, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                QuietPill(stringResource(R.string.journal_older), "journal_older", desk) {
                    scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(pages.size - 1)) }
                }
            }
        }
    }
}

/** One tab per month that has pages, newest first; tapping one turns to its first page. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthTabs(pages: List<JournalPageUi>, today: LocalDate, pager: PagerState, ink: Color, inkSoft: Color, onJump: (Int) -> Unit) {
    val months = pages.mapIndexed { i, p -> (p.date.year to p.date.monthValue) to i }.distinctBy { it.first }
    if (months.size < 2) return
    val thisYear = today.year
    val current = pages.getOrNull(pager.currentPage)?.date?.let { it.year to it.monthValue }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        months.forEach { (ym, index) ->
            val month = java.time.Month.of(ym.second).getDisplayName(TextStyle.SHORT, Locale.getDefault())
            // Another year's month carries its year, so two Decembers read apart.
            val name = if (ym.first == thisYear) month else "$month ${ym.first}"
            val chosen = ym == current
            val label = stringResource(R.string.journal_month_jump, name)
            Box(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .background(if (chosen) JournalColors.Paper else JournalColors.Paper.copy(alpha = 0.35f))
                    .clickable(role = Role.Tab, onClickLabel = label) { onJump(index) }
                    .padding(horizontal = 14.dp).testTag("journal_month_${ym.first}_${ym.second}"),
                contentAlignment = Alignment.Center
            ) { Text(name.uppercase(), color = if (chosen) JournalColors.Ink else inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp) }
        }
    }
}

/** A kept page: its date, the mood circled, the words, and what was tucked in. */
@Composable
internal fun JournalPageCard(page: JournalPageUi, today: LocalDate, modifier: Modifier, onOpen: (String) -> Unit) {
    val whenLabel = page.date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))
    Box(
        modifier.clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 12.dp, bottomEnd = 12.dp)).paper()
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.journal_page_open, whenLabel)) { onOpen(page.noteId) }
            .testTag("journal_page_${page.noteId}")
    ) {
        Column(Modifier.fillMaxSize().padding(start = 26.dp, end = 20.dp, top = 22.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(JournalDates.weekday(page.date), color = JournalColors.Ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 24.sp)
            Text(whenLabel.uppercase(), color = JournalColors.InkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.4.sp)
            page.mood?.let {
                Text(
                    it.label.uppercase(), color = JournalColors.Ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp,
                    modifier = Modifier.border(1.2.dp, JournalColors.Pencil, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Text(page.excerpt, color = JournalColors.Ink, fontFamily = FrauncesFamily, fontSize = 16.sp, lineHeight = 26.sp, maxLines = 9, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                page.bloom?.let { PressedBloom(it, small = true) }
                page.marginQuestion?.let {
                    Text(
                        it, color = JournalColors.Indigo, fontFamily = CaveatFamily, fontSize = 19.sp, lineHeight = 22.sp, maxLines = 3,
                        modifier = Modifier.weight(1f).graphicsLayer { rotationZ = -2f }
                    )
                }
            }
        }
        if (JournalDates.yearAgo(page.date, today)) Text(
            stringResource(R.string.journal_year_ago), color = JournalColors.Paper, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.2.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 18.dp).background(JournalColors.Ribbon).padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
