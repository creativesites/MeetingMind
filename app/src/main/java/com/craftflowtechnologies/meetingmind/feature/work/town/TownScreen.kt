package com.craftflowtechnologies.meetingmind.feature.work.town

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/** Where a tap in the town leads. */
sealed interface TownTarget {
    data class Project(val id: String) : TownTarget
    data class Task(val id: String) : TownTarget
    data class Person(val id: String) : TownTarget
    data class Note(val id: String) : TownTarget
    data class Add(val projectId: String?) : TownTarget
    data class WrapUp(val meetingId: String) : TownTarget
    data object Write : TownTarget
    data object Record : TownTarget
    data object Search : TownTarget
    data object Promises : TownTarget
    data object Friday : TownTarget
    data object ListView : TownTarget

    companion object {
        /** The route names the town's page sends. Anything it does not know opens the list view. */
        fun of(route: String, arg: String): TownTarget {
            val id = arg.takeIf { it.isNotBlank() }
            return when (route) {
                "project" -> id?.let(::Project) ?: ListView
                "task" -> id?.let(::Task) ?: ListView
                "person" -> id?.takeIf { it != "someone" }?.let(::Person) ?: Promises
                "note" -> id?.let(::Note) ?: ListView
                "add" -> Add(id)
                "wrap" -> id?.let(::WrapUp) ?: ListView
                "write" -> Write
                "record" -> Record
                "search", "library" -> Search
                "owe" -> Promises
                "friday" -> Friday
                else -> ListView
            }
        }
    }
}

/** Whether the person asked for Work to open as the list instead of the town. */
object TownPreference {
    private const val FILE = "work_town"
    private const val AS_LIST = "open_as_list"
    fun asList(context: Context): Boolean = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(AS_LIST, false)
    fun setAsList(context: Context, value: Boolean) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(AS_LIST, value).apply()
}

private class TownHost(private val open: (TownTarget) -> Unit) {
    @Volatile var json: String = "{}"
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface fun data(): String = json
    /** Set once the page has drawn something with a size. */
    @Volatile var drawn = false

    @JavascriptInterface fun open(route: String, arg: String) {
        if (route == "drawn") { drawn = true; return }
        main.post { open(TownTarget.of(route, arg)) }
    }
}

private const val PAGE = "file:///android_asset/town/index.html"
private const val GIVE_UP_MS = 8_000L

/** The town's WebView as it must be made. */
internal fun townWebView(context: Context): WebView = WebView(context).apply {
    // Without a size of its own a WebView is told its page is zero pixels tall, and draws nothing.
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    settings.javaScriptEnabled = true
}

/**
 * The Work town: the approved 3D scenery, bundled with the app, drawn from the person's own projects.
 * The page is offline: network loads are blocked and it can only ask the app to open a screen.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TownScreen(onOpen: (TownTarget) -> Unit) {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onOpen)
    val host = remember { TownHost { latest(it) } }
    var ready by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }
    val scope = rememberCoroutineScope()

    // Read again on every return, so a house shows what was filed while you were away.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            val json = runCatching { TownSnapshot.load(MeetMindDatabase.getInstance(context)).toString() }.getOrDefault("{}")
            host.json = json
            if (ready) web?.evaluateJavascript("townRefresh()", null) else ready = true
            web?.onResume()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { web?.onPause() }

    Box(Modifier.fillMaxSize().background(MM.colors.background).statusBarsPadding().navigationBarsPadding(), contentAlignment = Alignment.Center) {
        if (!ready) CircularProgressIndicator(color = MM.colors.accent)
        else AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                townWebView(ctx).apply {
                    settings.blockNetworkLoads = true
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
                        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                            latest(TownTarget.ListView)
                            return true
                        }
                    }
                    addJavascriptInterface(host, "TownHost")
                    loadUrl(PAGE)
                    web = this
                    // A phone that cannot draw the town may never say so: give up and show the list.
                    postDelayed({ if (!host.drawn && web === this) latest(TownTarget.ListView) }, GIVE_UP_MS)
                }
            },
            onRelease = {
                it.destroy()
                web = null
            }
        )
    }
}
