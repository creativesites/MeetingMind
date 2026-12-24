package com.craftflowtechnologies.meetingmind.feature.learn.world

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

private const val PAGE = "file:///android_asset/learning_world/index.html"

/**
 * The island itself: a WebView that draws the bundled 3D page (assets/learning_world). The page has no
 * network, no file or content access, and can only send the short messages handled by [onAction].
 */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
internal class LearningWorldView(
    context: Context,
    private val startAt: String,
    private val onAction: (action: String, arg: String) -> Unit
) : WebView(context) {

    private var ready = false
    private var pending: String? = null
    private val main = Handler(Looper.getMainLooper())

    private val giveUp = Runnable { if (!ready) onAction("failed", "not ready") }

    init {
        // Without a size of its own a WebView is told its page is zero pixels tall, and draws nothing.
        layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.rgb(0x14, 0x20, 0x2a))
        settings.javaScriptEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.blockNetworkLoads = true
        settings.textZoom = (context.resources.configuration.fontScale * 100).toInt().coerceIn(100, 150)
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                onAction("failed", "renderer")
                return true
            }
        }
        addJavascriptInterface(Bridge(), "MMWorld")
        loadUrl(PAGE)
        // A phone that cannot draw it may never say so: give up and show the list.
        main.postDelayed(giveUp, 8_000)
    }

    override fun destroy() {
        main.removeCallbacksAndMessages(null)
        super.destroy()
    }

    private inner class Bridge {
        @JavascriptInterface
        fun act(action: String, arg: String) {
            main.post {
                if (action == "ready") {
                    ready = true
                    pending?.let(::send)
                    if (startAt != "map") run("window.world.go(${JSONObject.quote(startAt)})")
                } else {
                    onAction(action, arg)
                }
            }
        }
    }

    /** Hands the page what to show. Kept until the page is ready. */
    fun show(snapshot: String) {
        if (snapshot == pending && ready) return
        pending = snapshot
        if (ready) send(snapshot)
    }

    private fun send(snapshot: String) = run("window.world.setData(${JSONObject.quote(snapshot)})")

    fun back() = run("window.world.back()")

    fun setPaused(paused: Boolean) {
        run("window.world&&window.world.setPaused($paused)")
        if (paused) onPause() else onResume()
    }

    private fun run(script: String) = evaluateJavascript(script, null)
}
