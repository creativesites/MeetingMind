package com.craftflowtechnologies.meetingmind.feature.personal.sky

import android.app.Application
import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Zuri's read follows the journal: the cloud when "Where Zuri thinks" is "Like your notes" and the
 * notes use the internet, else the phone's own model. A cloud that can't answer hands over to the phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SkyReadRouteTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before fun noSeparateProcess() {
        // Robolectric has no second process: the phone's read runs "here", in the fallback.
        shadowOf(app).declareComponentUnbindable(ComponentName(app, SkyReadService::class.java))
    }

    private class Fake(private val route: SkyRoute, private val outcome: SkyReadOutcome) : SkyReader {
        val asked = mutableListOf<String>()
        override suspend fun route() = route
        override suspend fun read(name: String, entries: List<String>): SkyReadOutcome { asked += name; return outcome }
    }

    private class Model(private val reply: AiResult<String>) : LanguageModel {
        val prompts = mutableListOf<String>()
        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> { prompts += prompt; return reply }
    }

    @Test fun `the cloud writes the read when the journal's settings allow it`() = runBlocking {
        val cloud = Fake(SkyRoute.CLOUD, SkyReadOutcome.Written("You rest best after walks.", cloud = true))
        val phone = Fake(SkyRoute.ON_DEVICE, SkyReadOutcome.Written("phone"))
        val reader = IsolatedSkyReader(app, phone, cloud)
        assertEquals(SkyRoute.CLOUD, reader.route())
        assertEquals(SkyReadOutcome.Written("You rest best after walks.", cloud = true), reader.read("Rest", listOf("Walked.")))
        assertEquals(listOf("Rest"), cloud.asked)
        assertTrue(phone.asked.isEmpty())
    }

    @Test fun `when the cloud can't answer, the phone's model tries`() = runBlocking {
        val cloud = Fake(SkyRoute.CLOUD, SkyReadOutcome.Failed(ModelSkyReader.FAILED))
        val phone = Fake(SkyRoute.ON_DEVICE, SkyReadOutcome.Written("From the phone."))
        val outcome = IsolatedSkyReader(app, phone, cloud).read("Rest", listOf("Walked."))
        assertEquals(SkyReadOutcome.Written("From the phone."), outcome)
        assertEquals(listOf("Rest"), phone.asked)
    }

    @Test fun `when the cloud can't answer and there is no phone model, an honest failure, not Setup`() = runBlocking {
        val cloud = Fake(SkyRoute.CLOUD, SkyReadOutcome.Failed(ModelSkyReader.FAILED))
        val phone = Fake(SkyRoute.NONE, SkyReadOutcome.NoModel)
        assertEquals(SkyReadOutcome.Failed(ModelSkyReader.FAILED), IsolatedSkyReader(app, phone, cloud).read("Rest", listOf("x")))
        assertTrue(phone.asked.isEmpty())
    }

    @Test fun `phone only keeps the read on the phone`() = runBlocking {
        val cloud = Fake(SkyRoute.NONE, SkyReadOutcome.NoModel)
        val phone = Fake(SkyRoute.ON_DEVICE, SkyReadOutcome.Written("phone"))
        val reader = IsolatedSkyReader(app, phone, cloud)
        assertEquals(SkyRoute.ON_DEVICE, reader.route())
        assertEquals(SkyReadOutcome.Written("phone"), reader.read("Rest", listOf("x")))
        assertTrue(cloud.asked.isEmpty())
    }

    @Test fun `the cloud reader sends every chosen reflection and marks the read as cloud`() = runBlocking {
        val model = Model(AiResult.Success("You keep returning to the river."))
        val reader = CloudSkyReader { model }
        assertEquals(SkyRoute.CLOUD, reader.route())
        val out = reader.read("River", listOf("The river at dusk.", "Walked by the river again."))
        assertEquals(SkyReadOutcome.Written("You keep returning to the river.", cloud = true), out)
        assertTrue(model.prompts.single().contains("Walked by the river again."))
    }

    @Test fun `the cloud reader fails honestly and offers nothing made up`() = runBlocking {
        assertEquals(SkyReadOutcome.Failed(ModelSkyReader.FAILED), CloudSkyReader { Model(AiResult.Failed("offline")) }.read("River", listOf("x")))
        assertEquals(SkyRoute.NONE, CloudSkyReader { null }.route())
    }

    @Test fun `out of the box (notes on the phone) the app's cloud model stays off`() = runBlocking {
        assertEquals(null, AppCloudSkyModel(app).resolve())
    }
}
