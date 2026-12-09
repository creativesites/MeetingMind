package com.craftflowtechnologies.meetingmind.feature.personal.sky

import android.app.Application
import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/**
 * Zuri's read runs the on-device model in its own process, so a native crash there cannot close
 * the app. These check the wiring that keeps it there.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IsolatedSkyReaderTest {

    @Test fun `the read service runs in its own process`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val service = Regex("""<service[^>]*SkyReadService[^>]*/>""", RegexOption.DOT_MATCHES_ALL).find(manifest)?.value
        assertTrue("SkyReadService is declared", service != null)
        assertTrue("in the :zuri process", service!!.contains("""android:process=":zuri""""))
        assertTrue("not exported", service.contains("""android:exported="false""""))
    }

    @Test fun `the sky uses the isolated reader by default`() {
        val source = File("src/main/java/com/craftflowtechnologies/meetingmind/feature/personal/sky/SkyViewModel.kt").readText()
        assertTrue(source.contains("reader: SkyReader = IsolatedSkyReader(app)"))
    }

    @Test fun `when the process cannot be bound the read still happens, here`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).declareComponentUnbindable(ComponentName(app, SkyReadService::class.java))
        val asked = mutableListOf<String>()
        val here = object : SkyReader {
            override suspend fun route() = SkyRoute.ON_DEVICE
            override suspend fun read(name: String, entries: List<String>): SkyReadOutcome {
                asked += name
                return SkyReadOutcome.Written("You keep coming back to rest.")
            }
        }
        val outcome = IsolatedSkyReader(app, here).read("Rest", listOf("Slept early."))
        assertEquals(SkyReadOutcome.Written("You keep coming back to rest."), outcome)
        assertEquals(listOf("Rest"), asked)
        assertEquals(SkyRoute.ON_DEVICE, IsolatedSkyReader(app, here).route())
    }

    @Test fun `a stopped read says so plainly`() {
        assertTrue(IsolatedSkyReader.STOPPED.contains("Your reflections are unchanged"))
        assertTrue(IsolatedSkyReader.READ_TIMEOUT_MS > ModelSkyReader.DEVICE_TIMEOUT_MS)
    }
}
