package com.craftflowtechnologies.meetingmind.feature.work.town

import android.app.Application
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.feature.learn.world.LearningWorldView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Both web-drawn worlds were blank on a phone: a WebView with no size of its own reports a page zero
 * pixels tall. Robolectric draws no pages, so this holds the one thing that caused it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorldWebViewSizeTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun fills(view: WebView) {
        assertEquals(MATCH_PARENT, view.layoutParams?.width)
        assertEquals(MATCH_PARENT, view.layoutParams?.height)
    }

    @Test fun theTownFillsItsScreen() = fills(townWebView(app))

    @Test fun theStudyIslandFillsItsScreen() {
        val view = LearningWorldView(app, "map") { _, _ -> }
        fills(view)
        view.destroy()
    }
}
