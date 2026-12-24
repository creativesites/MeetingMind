package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.ui.test.junit4.createComposeRule
import android.annotation.SuppressLint
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every address the new Work pages build has a page behind it: a wrong one closes the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomRoutesTest {
    @get:Rule val rule = createComposeRule()

    @SuppressLint("RestrictedApi") // the matcher navigate() itself uses
    @Test fun everyAddressHasAPage() {
        lateinit var nav: NavHostController
        rule.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = "start") {
                composable("start") {}
                roomPages(nav)
            }
        }
        rule.waitForIdle()
        // Keys and labels carry slashes, spaces and question marks: they have to survive the trip.
        val routes = listOf(
            RoomRoutes.PROJECTS, RoomRoutes.PROMISES, RoomRoutes.BOARD, RoomRoutes.MEETINGS, RoomRoutes.LIBRARY, RoomRoutes.PEOPLE, RoomRoutes.DECISIONS, RoomRoutes.QUESTIONS, RoomRoutes.DID, RoomRoutes.MORE, RoomRoutes.RISKS, RoomRoutes.SEARCH, RoomRoutes.map("p 1"), RoomRoutes.MEMORY,
            RoomRoutes.promise("task_1"), RoomRoutes.note("note_1"), RoomRoutes.share("p1"),
            RoomRoutes.prepareEvent("cal/12@9:00 ?x"), RoomRoutes.prepare(ContextType.PROJECT, "p1"),
            RoomRoutes.ask(), RoomRoutes.ask(ContextType.PERSON, "ann", "Ann & Tom?")
        )
        routes.forEach { route -> assertTrue(route, nav.graph.any { it.matchRoute(route) != null }) }
        assertTrue("a wrong address is noticed", nav.graph.none { it.matchRoute("room/nowhere") != null })
    }
}
