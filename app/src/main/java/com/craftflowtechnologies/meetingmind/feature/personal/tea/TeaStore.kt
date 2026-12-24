package com.craftflowtechnologies.meetingmind.feature.personal.tea

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** What tea remembers, on this phone only: the choices, what is off limits and the lines waiting. */
class TeaStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var reads: TeaReads
        get() = TeaReads.entries.firstOrNull { it.name == prefs.getString("reads", null) } ?: TeaReads.UNASKED
        set(value) = prefs.edit().putString("reads", value.name).apply()

    var voice: TeaVoice
        get() = TeaVoice.entries.firstOrNull { it.name == prefs.getString("voice", null) } ?: TeaVoice.BESTIE
        set(value) = prefs.edit().putString("voice", value.name).apply()

    var off: List<String>
        get() = list("off")
        set(value) {
            prefs.edit().putString("off", JSONArray(value).toString()).apply()
            // Lines written before something went off limits must not wait to be said.
            pack = pack.filterNot { Tea.offLimits((it.lines + it.title + it.who.orEmpty()).joinToString(" "), value) }
        }

    var pack: List<TeaItem>
        get() {
            val json = prefs.getString("pack", null) ?: return emptyList()
            // TeaTalk checks the quotes again against the pages as they are now before saying any line.
            return runCatching { stored(json) }.getOrDefault(emptyList())
        }
        set(value) = prefs.edit().putString("pack", Tea.packToJson(value)).apply()

    /** The day the lines were last written: at most once a day. */
    var packDay: String
        get() = prefs.getString("packDay", "").orEmpty()
        set(value) = prefs.edit().putString("packDay", value).apply()

    /** The newest page the lines were written from. */
    var packPage: String
        get() = prefs.getString("packPage", "").orEmpty()
        set(value) = prefs.edit().putString("packPage", value).apply()

    /** Whether it rains in the garden after a heavy page. */
    var rain: Boolean
        get() = prefs.getBoolean("rain", true)
        set(value) = prefs.edit().putBoolean("rain", value).apply()

    /** Whether the week is written up without being asked, on the first visit of the week. */
    var weekly: Boolean
        get() = prefs.getBoolean("weekly", false)
        set(value) = prefs.edit().putBoolean("weekly", value).apply()

    /** The week's paper as printed: the week it is for, its kind and its stories. */
    var paperWeek: String
        get() = prefs.getString("paperWeek", "").orEmpty()
        set(value) = prefs.edit().putString("paperWeek", value).apply()
    var paperKind: String
        get() = prefs.getString("paperKind", "").orEmpty()
        set(value) = prefs.edit().putString("paperKind", value).apply()
    var paper: String
        get() = prefs.getString("paper", "").orEmpty()
        set(value) = prefs.edit().putString("paper", value).apply()
    var paperRead: Boolean
        get() = prefs.getBoolean("paperRead", false)
        set(value) = prefs.edit().putBoolean("paperRead", value).apply()
    /** The day the unasked paper was last tried, so a failure isn't retried all day. */
    var paperTried: String
        get() = prefs.getString("paperTried", "").orEmpty()
        set(value) = prefs.edit().putString("paperTried", value).apply()

    fun forgetPaper() = prefs.edit().remove("paperWeek").remove("paperKind").remove("paper").remove("paperRead").apply()

    fun told(id: String, today: String) = "$today:$id" in list("told")
    fun tell(id: String, today: String) =
        prefs.edit().putString("told", JSONArray((list("told").filter { it.startsWith("$today:") } + "$today:$id").distinct()).toString()).apply()

    private fun list(key: String): List<String> = runCatching {
        val a = JSONArray(prefs.getString(key, "[]"))
        (0 until a.length()).map { a.getString(it) }
    }.getOrDefault(emptyList())

    private fun stored(json: String): List<TeaItem> {
        val items = JSONObject(json).getJSONArray("items")
        fun lines(a: JSONArray) = (0 until a.length()).map { a.getString(it) }
        fun feel(name: String) = TeaFeel.entries.firstOrNull { it.name == name } ?: TeaFeel.WONDER
        return (0 until items.length()).map { i ->
            val o = items.getJSONObject(i)
            val replies = o.getJSONArray("replies")
            TeaItem(
                id = o.getString("title").lowercase(), title = o.getString("title"), who = o.getString("who").ifEmpty { null },
                feel = feel(o.getString("feel")), lines = lines(o.getJSONArray("say")),
                replies = (0 until replies.length()).map { r ->
                    val reply = replies.getJSONObject(r)
                    TeaReply(reply.getString("label"), feel(reply.getString("feel")), lines(reply.getJSONArray("say")))
                }
            )
        }
    }

    private companion object {
        const val FILE = "tea_with_zuri"
    }
}
