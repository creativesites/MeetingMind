package com.craftflowtechnologies.meetingmind.core.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** What is shown about a video before it is read. */
data class YouTubePreview(val videoId: String, val title: String, val channel: String?) {
    val thumbnailUrl: String get() = YouTubePreviews.thumbnailUrl(videoId)
}

/**
 * A video's title and channel from YouTube's public oEmbed address, so the person can see it is
 * the right one before anything is spent. No key, no account; a failure just means no preview.
 */
object YouTubePreviews {

    fun thumbnailUrl(videoId: String): String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

    /** The preview in an oEmbed reply, or null when it has no title. Pure. */
    fun parse(videoId: String, body: String): YouTubePreview? = runCatching {
        val o = JSONObject(body)
        val title = o.optString("title").trim()
        if (title.isEmpty()) null else YouTubePreview(videoId, title, o.optString("author_name").trim().ifBlank { null })
    }.getOrNull()

    private val client by lazy { OkHttpClient.Builder().callTimeout(8, TimeUnit.SECONDS).build() }

    suspend fun fetch(parsed: ParsedYouTubeUrl): YouTubePreview? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://www.youtube.com/oembed?format=json&url=" + URLEncoder.encode(parsed.canonicalWatchUrl, "UTF-8")
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (r.isSuccessful) parse(parsed.videoId, r.body?.string().orEmpty()) else null
            }
        }.getOrNull()
    }
}
