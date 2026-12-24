package com.craftflowtechnologies.meetingmind.core.documents

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/** The words of a web page someone shared, so a link is worth as much as the text behind it. */
object WebText {
    data class Page(val title: String, val text: String)

    private const val MAX_BYTES = 3_000_000L
    const val MAX_CHARS = 200_000

    /** Only public addresses: a shared link must not make the phone read something on its own network. */
    private fun private(a: InetAddress) = a.isLoopbackAddress || a.isSiteLocalAddress || a.isLinkLocalAddress || a.isAnyLocalAddress || a.isMulticastAddress ||
        a.address.let { it.size == 16 && (it[0].toInt() and 0xfe) == 0xfc }

    fun client(allowPrivate: Boolean = false): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).callTimeout(45, TimeUnit.SECONDS)
        // Checked on the connection itself, so a redirect is held to it too.
        .addNetworkInterceptor { chain ->
            val to = chain.connection()?.route()?.socketAddress?.address
            if (!allowPrivate && (to == null || private(to))) throw IOException("Not a public address")
            chain.proceed(chain.request())
        }.build()

    /** Null when there is no page to read: not a web address, not a page of text, or nothing on it. */
    suspend fun fetch(url: String, client: OkHttpClient = client()): Page? = withContext(Dispatchers.IO) {
        val address = url.trim().toHttpUrlOrNull()?.takeIf { it.username.isEmpty() && it.password.isEmpty() } ?: return@withContext null
        client.newCall(Request.Builder().url(address).header("Accept", "text/html,text/plain").header("User-Agent", "Mozilla/5.0 (Android)").build()).execute().use { r ->
            if (r.code >= 500) throw IOException("The page answered ${r.code}")
            val body = r.body?.takeIf { r.isSuccessful } ?: return@withContext null
            val type = body.contentType()
            if (type != null && type.type != "text" && type.subtype != "xhtml+xml") return@withContext null
            val bytes = body.source().let { src -> src.request(MAX_BYTES); src.buffer.readByteArray(minOf(src.buffer.size, MAX_BYTES)) }
            val raw = String(bytes, type?.charset(null) ?: Charsets.UTF_8)
            (if (type?.subtype == "plain") Page("", raw.trim().take(MAX_CHARS)) else read(raw)).takeIf { it.text.length >= 40 }
        }
    }

    private val ANY = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    private val NOISE = listOf("script", "style", "noscript", "svg", "nav", "footer", "aside", "form", "button", "iframe", "template", "head").map { Regex("<$it\\b[^>]*>.*?</$it\\s*>", ANY) }
    private val COMMENT = Regex("<!--.*?-->", ANY)
    private val TITLE = Regex("<title\\b[^>]*>(.*?)</title\\s*>", ANY)
    private val MAIN = listOf("article", "main", "body").map { Regex("<$it\\b[^>]*>(.*)</$it\\s*>", ANY) }
    private val HEADING = Regex("<h[1-6]\\b[^>]*>(.*?)</h[1-6]\\s*>", ANY)
    private val ITEM = Regex("<li\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val BREAK = Regex("</?(p|div|section|br|tr|ul|ol|table|blockquote|li|pre|header|figure|h[1-6])\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val TAG = Regex("<[^>]+>")
    private val ENTITY = Regex("&(#x[0-9a-fA-F]+|#\\d+|\\w+);")
    private val NAMED = mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "ndash" to "–", "mdash" to "—", "rsquo" to "’", "lsquo" to "‘", "rdquo" to "”", "ldquo" to "“", "hellip" to "…", "euro" to "€", "pound" to "£", "copy" to "©", "bull" to "•")

    fun read(html: String): Page {
        val title = TITLE.find(html)?.groupValues?.get(1)?.let { plain(it).replace(Regex("\\s+"), " ").trim() }.orEmpty()
        var s = COMMENT.replace(html, " ")
        NOISE.forEach { s = it.replace(s, " ") }
        // The article when it holds most of a page's worth; a stub of one is passed over.
        s = MAIN.firstNotNullOfOrNull { m -> m.find(s)?.groupValues?.get(1)?.takeIf { TAG.replace(it, " ").trim().length > 200 } } ?: s
        s = s.replace(Regex("\\s+"), " ")
        s = HEADING.replace(s) { "\n\n## ${TAG.replace(it.groupValues[1], " ").trim()}\n\n" }
        s = ITEM.replace(s, "\n- ")
        s = BREAK.replace(s, "\n")
        val text = plain(s).lines().map { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }.filter { it != "-" && it != "##" }
            .joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
        return Page(title.take(200), text.take(MAX_CHARS))
    }

    private fun plain(s: String): String = ENTITY.replace(TAG.replace(s, "")) { m ->
        val e = m.groupValues[1]
        when {
            e.startsWith("#x") -> e.drop(2).toIntOrNull(16)?.let(::letter)
            e.startsWith("#") -> e.drop(1).toIntOrNull()?.let(::letter)
            else -> NAMED[e]
        } ?: m.value
    }

    private fun letter(code: Int): String? = if (Character.isValidCodePoint(code) && code > 0) String(Character.toChars(code)) else null
}
