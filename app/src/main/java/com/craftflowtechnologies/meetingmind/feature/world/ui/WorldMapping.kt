package com.craftflowtechnologies.meetingmind.feature.world.ui

import com.craftflowtechnologies.meetingmind.core.personal.GrowthEnrollment
import com.craftflowtechnologies.meetingmind.core.personal.PersonalRoutine
import com.craftflowtechnologies.meetingmind.core.personal.RoutineCompletion
import com.craftflowtechnologies.meetingmind.feature.personal.GardenPlantUi
import com.craftflowtechnologies.meetingmind.feature.personal.PersonalUiState
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalEntry
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalShelf
import com.craftflowtechnologies.meetingmind.feature.personal.seeds.SeedIdeaUi
import com.craftflowtechnologies.meetingmind.feature.personal.sky.SkyUiState
import com.craftflowtechnologies.meetingmind.feature.world.scene.BookItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.CapsuleItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.GardenData
import com.craftflowtechnologies.meetingmind.feature.world.scene.JourneyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.KeepsakesData
import com.craftflowtechnologies.meetingmind.feature.world.scene.PageItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlantItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.PracticesData
import com.craftflowtechnologies.meetingmind.feature.world.scene.RitualItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.RitualsData
import com.craftflowtechnologies.meetingmind.feature.world.scene.SeedItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.SeedsData
import com.craftflowtechnologies.meetingmind.feature.world.scene.SkyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.ThemeStars
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * View-model state to the world's data. Pure, so it is tested on the JVM. Nothing is invented
 * here: an empty list stays empty, and a sealed page or capsule hands over no words.
 */

/** How grown a practice looks: its leaves, then a bud, then its bloom. */
internal fun GardenPlantUi.toItem() = PlantItem(
    id = id, title = title,
    grown = (look.leaves / 4f + (if (look.bud) .2f else 0f) + (if (look.bloom) .4f else 0f)).coerceIn(0f, 1.5f),
    tendedToday = tendedToday, bloomed = bloomed, resting = resting
)

fun gardenData(state: PersonalUiState) = GardenData(state.plants.map { it.toItem() }, state.lights, state.ideas)

fun practicesData(state: PersonalUiState, selectedId: String?) = PracticesData(state.plants.map { it.toItem() }, selectedId)

fun seedsData(ideas: List<SeedIdeaUi>, selectedId: String?) = SeedsData(ideas.map { SeedItem(it.id, it.title, it.waters) }, selectedId)

fun ritualsData(routines: List<PersonalRoutine>, today: Map<String, RoutineCompletion>) = RitualsData(
    routines.filterNot { it.isArchived }.map { RitualItem(it.id, it.title, today[it.id]?.status?.isDone == true) }
)

/** The journey under way, else the challenge under way. */
fun journeyData(journeys: List<GrowthEnrollment>, challenges: List<GrowthEnrollment>): JourneyData =
    (journeys.firstOrNull() ?: challenges.firstOrNull())?.let { JourneyData(it.id, it.title, it.currentStepOrDay, it.targetStepsOrDays) }
        ?: JourneyData.NONE

/** A capsule before its day shows only that it is waiting: never its name. */
fun keepsakesData(capsules: List<Triple<String, String, Long>>, now: Long) = KeepsakesData(
    capsules.map { (id, title, unlockAt) ->
        val ready = now >= unlockAt
        CapsuleItem(id, if (ready) title.ifBlank { "Ready to open" } else "Sealed", ready)
    }
)

fun skyData(state: SkyUiState, today: LocalDate, zone: ZoneId) = SkyData(
    themes = state.constellations.map { ThemeStars(it.name, it.entryIds.size) },
    answeredToday = state.entries.any { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() == today },
    selected = state.constellations.indexOfFirst { it.name == state.selected?.name }
)

// Lazy: the garden's mapping lives in this file too, and must not need java.time to load.
private val PAGE_DATE by lazy { DateTimeFormatter.ofPattern("EEE d MMM") }
private val OLD_PAGE_DATE by lazy { DateTimeFormatter.ofPattern("d MMM yyyy") }

/** A page as the world shows it. A sealed page carries no title, words or pictures. */
fun pageItem(e: JournalEntry, today: LocalDate): PageItem {
    val sealed = e.isSealed(today)
    return PageItem(
        id = e.id,
        date = e.date.toString(),
        dateLabel = e.date.format(if (e.date.year == today.year) PAGE_DATE else OLD_PAGE_DATE),
        title = if (sealed) "" else e.title,
        text = if (sealed) "" else e.text,
        mood = if (sealed) null else e.shownMood?.ordinal,
        sealed = sealed,
        photos = if (sealed) emptyList() else e.pictures.map { it.path }
    )
}

/** Which pages a shelf spine holds: a year of the main journal, or a book for one thing. */
fun pagesOf(entries: List<JournalEntry>, spine: String?): List<JournalEntry> = when {
    spine == null -> entries.filter { it.book == null }
    spine.startsWith("year:") -> entries.filter { it.book == null && it.date.year == spine.removePrefix("year:").toIntOrNull() }
    else -> entries.filter { it.book == spine.removePrefix("book:") }
}

/** The shelf's spines: the last years of the journal, then the books for one thing. */
fun shelfBooks(entries: List<JournalEntry>, shelf: JournalShelf, today: LocalDate): List<BookItem> {
    val years = entries.filter { it.book == null }.map { it.date.year }.toSortedSet().toList().takeLast(6).ifEmpty { listOf(today.year) }
    return years.mapIndexed { i, year ->
        BookItem("year:$year", year.toString(), entries.count { it.book == null && it.date.year == year }, if (year == today.year) shelf.cover.ordinal else (i + 4) % 5)
    } + shelf.books.take(6).map { b -> BookItem("book:${b.id}", b.name, entries.count { it.book == b.id }, b.cover.ordinal) }
}
