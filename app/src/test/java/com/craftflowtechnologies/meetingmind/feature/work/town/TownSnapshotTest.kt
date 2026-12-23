package com.craftflowtechnologies.meetingmind.feature.work.town

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.work.WorkRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** What the town is told, and where its taps lead. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TownSnapshotTest {
    private lateinit var db: MeetMindDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Application>(), MeetMindDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    @Test fun projectsAndTasksReachTheTown() = runBlocking {
        db.notebookDao().upsert(NotebookEntity("p", "Atlas booking", "WORK", null, null, 1, 1, null, 0, kind = "PROJECT"))
        WorkRepository(db).addTask("Send the quote")
        val json = TownSnapshot.load(db)
        val project = json.getJSONArray("projects").getJSONObject(0)
        assertEquals("ATLAS", project.getString("short"))
        assertEquals("good", project.getString("health"))
        assertEquals("Send the quote", json.getJSONArray("tasks").getJSONObject(0).getString("title"))
    }

    @Test fun aStreakEndsAtTheFirstEmptyDay() {
        val today = LocalDate.of(2026, 12, 23)
        assertEquals(2, TownSnapshot.streak(setOf(today.minusDays(1), today.minusDays(2), today.minusDays(4)), today))
        assertEquals(0, TownSnapshot.streak(emptySet(), today))
    }

    @Test fun everyRouteThePageSendsGoesSomewhere() {
        assertEquals(TownTarget.Project("p"), TownTarget.of("project", "p"))
        assertEquals(TownTarget.Add(null), TownTarget.of("add", ""))
        assertEquals(TownTarget.Promises, TownTarget.of("person", "someone"))
        assertEquals(TownTarget.ListView, TownTarget.of("plan", ""))
    }
}
