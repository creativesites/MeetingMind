package com.craftflowtechnologies.meetingmind.ai.pipeline

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.Executor

/** A redo really queues a finished or failed recording again (work is queued, never executed here). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TranscriptRedoSchedulingTest {

    private lateinit var context: Context
    private lateinit var database: MeetMindDatabase
    private lateinit var audio: File

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(Executor { }).setTaskExecutor(Executor { it.run() }).build()
        )
        database = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        MeetMindDatabase.setInstanceForTest(database)
        audio = File(context.filesDir, "redo.wav").apply { writeBytes(ByteArray(10)) }
    }

    @After
    fun tearDown() {
        MeetMindDatabase.setInstanceForTest(null)
        database.close()
    }

    private fun meeting(id: String, status: MeetingStatus, path: String = audio.path) = runBlocking {
        database.meetingDao().insertMeeting(
            MeetingEntity(id, "Team sync", 0L, 60_000L, "LOCAL_RECORDING", path, status.name, 1, "en", null)
        )
    }

    private fun workCount(id: String) = runBlocking {
        WorkManager.getInstance(context).getWorkInfosByTagFlow(MeetingProcessingWorker.meetingWorkTag(id)).first().size
    }

    @Test
    fun `a finished recording is queued again on the phone`() = runBlocking {
        meeting("done", MeetingStatus.READY)
        assertNull(TranscriptRedo.start(context, "done", TranscriptRedo.Engine.THIS_PHONE))
        assertEquals(1, workCount("done"))
        assertEquals(MeetingStatus.PROCESSING.name, database.meetingDao().getMeetingById("done")!!.status)
    }

    @Test
    fun `a failed recording is queued again`() = runBlocking {
        meeting("failed", MeetingStatus.ERROR)
        assertNull(TranscriptRedo.start(context, "failed", TranscriptRedo.Engine.THIS_PHONE))
        assertEquals(1, workCount("failed"))
    }

    @Test
    fun `a second redo while the first is queued is refused`() = runBlocking {
        meeting("twice", MeetingStatus.READY)
        assertNull(TranscriptRedo.start(context, "twice", TranscriptRedo.Engine.THIS_PHONE))
        assertEquals(TranscriptRedo.Blocked.ALREADY_RUNNING, TranscriptRedo.start(context, "twice", TranscriptRedo.Engine.THIS_PHONE))
        assertEquals(1, workCount("twice"))
    }

    @Test
    fun `a recording whose audio is gone is not queued`() = runBlocking {
        meeting("gone", MeetingStatus.READY, path = File(context.filesDir, "missing.wav").path)
        assertEquals(TranscriptRedo.Blocked.NO_AUDIO, TranscriptRedo.start(context, "gone", TranscriptRedo.Engine.THIS_PHONE))
        assertEquals(0, workCount("gone"))
    }
}
