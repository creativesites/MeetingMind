package com.craftflowtechnologies.meetingmind.feature.importing

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * "Notes from a YouTube video" looks the same on every home: each one draws the shared
 * core/ui YouTubeNotesCard, with its own tag, and none keeps a look of its own.
 */
class HomeYouTubeCardGuardTest {

    private val root = File("src/main/java/com/craftflowtechnologies/meetingmind")
    private fun source(path: String) = File(root, path).readText()

    /** Each home that can be chosen (plus Faith's space home) and the tag its card carries. */
    private val homes = mapOf(
        "feature/today/home/CalmHome.kt" to "calm_youtube",
        "feature/work/ProfessionalHome.kt" to "work_youtube",
        "feature/faith/FaithHome.kt" to "faith_youtube_sermon"
    )

    @Test fun `every home draws the shared card with its own tag`() {
        val problems = homes.flatMap { (path, tag) ->
            val text = source(path)
            listOfNotNull(
                "$path doesn't draw YouTubeNotesCard".takeIf { "YouTubeNotesCard(" !in text },
                "$path has no \"$tag\" tag".takeIf { "\"$tag\"" !in text }
            )
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun `the Learning and Personal homes carry the shared card too`() {
        val more = mapOf(
            "feature/learn/mainhome/MainHomeScreen.kt" to "learn_youtube",
            "feature/learn/ui/home/LearningHomeScreen.kt" to "learn_youtube",
            "feature/personal/PersonalHomeScreen.kt" to "personal_youtube"
        )
        more.forEach { (path, tag) ->
            val text = source(path)
            assertTrue("$path doesn't draw YouTubeNotesCard", "YouTubeNotesCard(" in text && "\"$tag\"" in text)
        }
    }

    @Test fun `the shared card shows a copied video itself, so every home offers it`() {
        val card = source("core/ui/YouTubeNotesCard.kt")
        assertTrue("rememberCopiedVideo()" in card && "CopiedVideoCard(" in card)
    }

    @Test fun `Horizon, the default home, offers notes from a YouTube video`() {
        val horizon = source("feature/today/horizon/HorizonHome.kt")
        assertTrue("Horizon should show YouTubeHomeCard", "YouTubeHomeCard(" in horizon)
    }

    @Test fun `Today's card is the shared card too`() {
        assertTrue("TodayScreen no longer shows YouTubeHomeCard", "YouTubeHomeCard(" in source("feature/today/TodayScreen.kt"))
        val link = source("feature/importing/YouTubeLink.kt")
        val body = link.substringAfter("fun YouTubeHomeCard(").substringBefore("\n}\n")
        assertTrue("YouTubeHomeCard should draw the shared YouTubeNotesCard", "YouTubeNotesCard(" in body)
    }

    /**
     * The Learn home style (feature/learn/mainhome, 2026-12-02) offers the video as a "Video link" tile in
     * "Add to your learning", not the shared card; the tile starts the video way, which opens YouTube.
     */
    @Test fun `the Learning home offers the video link as its tile`() {
        val components = source("feature/learn/mainhome/MainHomeComponents.kt")
        val screen = source("feature/learn/mainhome/MainHomeScreen.kt")
        val routes = source("feature/learn/mainhome/MainHomeRoutes.kt")
        assertTrue("Learn home should draw the video tile", "learning_tile_video" in components)
        assertTrue("the tile row should get the video action", "cb.onVideoLink" in screen)
        assertTrue("the tile should start the video way", "onVideoLink = { start(StartWay.VIDEO" in routes && "startNewSession(" in routes)
        val start = source("feature/learn/home/LearningHomeRoutes.kt").substringAfter("StartWay.VIDEO ->").substringBefore("\n    }")
        assertTrue("the video way should open YouTube", "actions.onOpenYouTube()" in start)
    }

    @Test fun `no home keeps an old YouTube row of its own`() {
        val problems = homes.keys.filter { path ->
            // The old Faith entry was a ListRow with a SmartDisplay icon; any such row means a second look.
            Regex("""ListRow\([^)]*YouTube""", RegexOption.DOT_MATCHES_ALL).containsMatchIn(source(path))
        }
        assertTrue("these homes still draw their own YouTube row: $problems", problems.isEmpty())
    }
}
