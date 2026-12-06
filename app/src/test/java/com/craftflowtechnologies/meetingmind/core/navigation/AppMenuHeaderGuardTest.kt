package com.craftflowtechnologies.meetingmind.core.navigation

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every primary screen's header carries the full app menu (the Apps grid button), so a person is
 * never stuck on a page with no way to every space and feature. A header either draws
 * [AppMenuButton] or opens the menu through [LocalAppMenu]. The Apps button replaces the old "M"
 * letter avatar that only opened the menu.
 */
class AppMenuHeaderGuardTest {

    private val root = File("src/main/java/com/craftflowtechnologies/meetingmind")

    private val primaryScreens = listOf(
        // Homes (the hero avatar's menu lives in ModeHomeHeader / EverydayHome / TodayScreen)
        "feature/today/TodayScreen.kt",
        "feature/today/home/ModeHomeHeader.kt",
        "feature/today/EverydayHome.kt",
        "feature/today/horizon/HorizonHome.kt",
        "feature/learn/mainhome/MainHomeScreen.kt",
        "feature/learn/ui/home/LearningHomeScreen.kt",
        "feature/faith/FaithHome.kt",
        // Notes, Tasks, Search, Create, Import, Models
        "feature/notes/NotesScreen.kt",
        "feature/notes/NotesHome.kt",
        "feature/tasks/TasksScreen.kt",
        "feature/tasks/ListPage.kt",
        "feature/tasks/PlanMyDay.kt",
        "feature/search/SearchScreen.kt",
        "feature/create/CreateEntry.kt",
        "feature/importing/ImportScreen.kt",
        "feature/phoneai/PhoneAiContent.kt",
        "feature/stories/StoriesScreen.kt",
        // Settings and its group pages
        "feature/settings/SettingsScreen.kt",
        "feature/settings/AppearanceScreen.kt",
        "feature/settings/LanguageSelectionScreen.kt",
        "feature/settings/DataBackupScreen.kt",
        "feature/settings/IntegrationsScreen.kt",
        "feature/settings/RecipesScreen.kt",
        "feature/settings/companion/CompanionSettingsScreen.kt",
        // Faith, Bible, devotional, prayer, testimonies
        "feature/faith/FaithScreens.kt",
        "feature/faith/PlansAndPrayer.kt",
        "feature/faith/TestimoniesFeedScreen.kt",
        "feature/bible/BibleHomeScreen.kt",
        "feature/bible/BibleScreen.kt",
        "feature/bible/StudyJournalScreen.kt",
        "feature/devotional/DevotionalScreen.kt",
        "feature/devotional/DevotionalArchiveScreen.kt",
        "feature/prayer/PrayWithMeScreen.kt",
        // Work space
        "feature/work/WorkPageUi.kt",
        "feature/work/WorkSettingsScreen.kt",
        "feature/work/InboxScreen.kt",
        "feature/work/WeeklyReviewScreen.kt",
        "feature/work/WorkAllScreen.kt",
        "feature/work/ContextScreen.kt",
        "feature/work/BriefScreen.kt",
        "feature/work/WrapUpScreen.kt",
        // Learning course
        "feature/learn/ui/course/CourseScreen.kt",
        // Personal pages
        "feature/personal/PersonalHost.kt",
        "feature/personal/GardenPlaceScreen.kt",
        "feature/personal/PracticesScreen.kt",
        "feature/personal/seeds/SeedJarScreen.kt",
        "feature/personal/sky/SkyScreen.kt",
        "feature/personal/journal/JournalBook.kt",
        "feature/personal/journal/JournalHomeScreen.kt",
        // Circles
        "feature/circles2/CirclesListScreen.kt",
        "feature/circles2/CircleHomeScreen.kt",
        "feature/circles2/CreateCircleScreen.kt",
    )

    @Test fun `every primary screen header draws the app menu button`() {
        val problems = primaryScreens.mapNotNull { path ->
            val file = File(root, path)
            if (!file.exists()) return@mapNotNull "$path does not exist"
            val source = file.readText()
            // Work's shared AliveTopBar draws the menu itself unless a screen passes showMenu = false.
            val viaAliveTopBar = "AliveTopBar(" in source && "showMenu = false" !in source
            "$path has no AppMenuButton( or LocalAppMenu.current".takeIf { "AppMenuButton(" !in source && "LocalAppMenu.current" !in source && !viaAliveTopBar }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun `Work's shared top bar draws the app menu by default`() {
        val bar = File(root, "feature/work/alive/AliveParts.kt").readText().substringAfter("fun AliveTopBar(").substringBefore("\n}")
        assertTrue("AliveTopBar should default showMenu to true", "showMenu: Boolean = true" in bar)
        assertTrue("AliveTopBar should draw AppMenuButton", "AppMenuButton(" in bar)
    }

    @Test fun `the Apps menu button is 48dp and tinted, never the AutoAwesome icon`() {
        val menu = File(root, "core/navigation/AppMenu.kt").readText()
        val button = menu.substringAfter("fun AppMenuButton(").substringBefore("\n}")
        assertTrue("the menu button should use the Apps icon", "Icons.Rounded.Apps" in button)
        assertTrue("the menu button should keep the 48dp IconButton target", "IconButton(" in button)
        assertTrue("the menu button should take a tint from the header", "tint: Color" in menu)
    }
}
