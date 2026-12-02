package com.craftflowtechnologies.meetingmind.ai.modelmanagement

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.repository.ModelRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the real (non-simulated) model-management architecture: catalog seeding reflects
 * actual on-disk install state, and — for a model whose downloader isn't configured — install
 * honestly fails instead of faking success with delay() calls. Tests here never hit the live
 * internet: [OkHttpModelDownloader] network behavior is covered separately by
 * [OkHttpModelDownloaderTest] against a local MockWebServer.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: MeetMindDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `catalog seeding reflects the known model candidates with none installed`() = runBlocking {
        // No network involved in seeding, so the real default downloader is fine here.
        val repository = ModelRepository(database, LocalModelStorage(context))
        repository.ensureCatalogSeeded()
        val models = repository.models.first()

        // Retired models are listed only once installed; with nothing installed, every other entry shows.
        assertEquals(
            ModelCatalog.entries.count { it.id !in ModelCatalog.retiredLlmIds && com.craftflowtechnologies.meetingmind.ai.llm.LocalLanguageModels.runsOnThisPhone(it.id) },
            models.size
        )
        assertFalse("A retired model must not be offered", models.any { it.id in ModelCatalog.retiredLlmIds })
        assertFalse("No model should be pre-marked installed", models.any { it.isInstalled })
    }

    @Test
    fun `installing with no downloader configured honestly reports failure, not fake success`() = runBlocking {
        val repository = ModelRepository(
            database = database,
            modelStorage = LocalModelStorage(context),
            modelDownloader = UnconfiguredModelDownloader()
        )
        val modelId = ModelCatalog.entries.first().id

        val result = repository.installModel(modelId)

        // Either honest failure is acceptable here (ModelUnavailable from the downloader, or
        // InsufficientStorage if the test environment's simulated free space is exhausted) —
        // what matters is that it is never AiResult.Success.
        assertFalse("Install must not silently succeed with no configured downloader", result is AiResult.Success)
        assertTrue(
            "Expected an honest failure variant, got $result",
            result is AiResult.ModelUnavailable || result is AiResult.InsufficientStorage
        )
    }

    @Test
    fun `unknown model id is reported as unavailable, not silently ignored`() = runBlocking {
        val repository = ModelRepository(database, LocalModelStorage(context))
        val result = repository.installModel("does-not-exist")
        assertTrue(result is AiResult.ModelUnavailable)
    }

    @Test
    fun `deleteModel is rejected when background processing jobs are active`() = runBlocking {
        val repository = ModelRepository(database, LocalModelStorage(context))
        val job = com.craftflowtechnologies.meetingmind.core.database.ProcessingJobEntity(
            id = "test_job_1",
            meetingId = "meeting_1",
            meetingTitle = "Strategy Call",
            currentStep = "Transcribing",
            progressPercent = 40,
            isCompleted = false,
            isFailed = false,
            errorMessage = null,
            startedAt = System.currentTimeMillis()
        )
        database.processingJobDao().insertOrUpdateJob(job)

        val result = repository.deleteModel(ModelCatalog.parakeetTdtV3Int8.id)
        assertTrue(result is AiResult.Failed)
        assertEquals("Cannot delete model while background processing is active.", (result as AiResult.Failed).message)
    }

    @Test
    fun `deleteModel resets user preference to default when selected active model is deleted`() = runBlocking {
        val prefs = com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context)
        prefs.setSelectedAsrModel(ModelCatalog.omnilingualAsr300mInt8.id)
        prefs.setSelectedLlmModel(ModelCatalog.qwen25_0_5bInstruct.id)

        val repository = ModelRepository(
            database = database,
            modelStorage = LocalModelStorage(context),
            userPreferencesManager = prefs
        )

        val asrResult = repository.deleteModel(ModelCatalog.omnilingualAsr300mInt8.id)
        assertTrue(asrResult is AiResult.Success)
        val afterAsr = prefs.preferencesFlow.first()
        assertEquals(ModelCatalog.parakeetTdtV3Int8.id, afterAsr.selectedAsrModelId)

        val llmResult = repository.deleteModel(ModelCatalog.qwen25_0_5bInstruct.id)
        assertTrue(llmResult is AiResult.Success)
        val afterLlm = prefs.preferencesFlow.first()
        assertEquals(ModelCatalog.qwen25_1_5bInstruct.id, afterLlm.selectedLlmModelId)
    }

    @Test
    fun `deleting the selected speech model hands the selection to another installed speech model`() = runBlocking {
        val storage = LocalModelStorage(context)
        storage.markInstalled(ModelCatalog.whisperTurboInt8.id)
        val prefs = com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context)
        prefs.setSelectedAsrModel(ModelCatalog.omnilingualAsr300mInt8.id)
        try {
            val repository = ModelRepository(database = database, modelStorage = storage, userPreferencesManager = prefs)

            assertTrue(repository.deleteModel(ModelCatalog.omnilingualAsr300mInt8.id) is AiResult.Success)
            assertEquals(ModelCatalog.whisperTurboInt8.id, prefs.preferencesFlow.first().selectedAsrModelId)
        } finally {
            storage.delete(ModelCatalog.whisperTurboInt8.id)
        }
    }
}
