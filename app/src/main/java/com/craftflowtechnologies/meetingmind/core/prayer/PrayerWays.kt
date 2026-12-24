package com.craftflowtechnologies.meetingmind.core.prayer

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** One step of a short way to pray. "{who}" is filled with the name the person gave. */
sealed interface PrayStep {
    /** Words to pray, with an optional prompt for your own. */
    data class Say(val words: String, val ask: String = "") : PrayStep
    /** A line of your own. [who] marks the step that asks for a name. */
    data class Write(val label: String, val placeholder: String, val ask: String = "", val who: Boolean = false) : PrayStep
    /** A passage, fetched from the app's Bible so no verse text is typed out here. */
    data class Passage(val reference: String, val ask: String = "") : PrayStep
    /** Hold a button to let it go. */
    data class Hold(val label: String, val ask: String) : PrayStep
    /** One line in, one line out. */
    data class Breathe(val breatheIn: String, val breatheOut: String, val ask: String) : PrayStep
    data class Quiet(val ask: String) : PrayStep
}

data class PrayerWay(val id: String, val name: String, val line: String, val time: String, val steps: List<PrayStep>)

/** Ten ways to pray that need no companion and no internet (design/faith-world-v5). */
object PrayerWays {
    private fun say(words: String, ask: String = "") = PrayStep.Say(words, ask)
    private fun write(label: String, placeholder: String, ask: String = "", who: Boolean = false) = PrayStep.Write(label, placeholder, ask, who)
    private fun ref(reference: String, ask: String = "") = PrayStep.Passage(reference, ask)

    val all: List<PrayerWay> = listOf(
        PrayerWay("father", "The Lord’s Prayer", "A line at a time, with room for your own words", "3 to 10 min", listOf(
            say("Our Father, who art in heaven, hallowed be thy name.", "Who is he to you today?"),
            say("Thy kingdom come, thy will be done, on earth as it is in heaven.", "Where do you long to see that?"),
            say("Give us this day our daily bread.", "What do you need today? Say it plainly."),
            say("And forgive us our trespasses, as we forgive those who trespass against us.", "What needs forgiving? Who needs it from you?"),
            say("And lead us not into temptation, but deliver us from evil.", "Where do you need his help to stand?"),
            say("For thine is the kingdom, the power and the glory, for ever and ever. Amen.", "Rest here a moment.")
        )),
        PrayerWay("give", "Give it over", "Name what is heavy, and lay it down", "2 min", listOf(
            write("What are you carrying?", "Say it as it is"),
            ref("1 Peter 5:7", "Read it once more, slowly."),
            PrayStep.Hold("Hold to lay it down", "When you’re ready, set it down at the water’s edge."),
            say("Lord, this is yours now. I will need to give it to you again tomorrow, and you will still be here. Amen.")
        )),
        PrayerWay("thanks", "Five thanks", "Send five small lights over the water", "2 min", listOf(
            "Something small from today", "Someone", "Something you can see, hear or taste", "Something that was hard, and is behind you", "Something about God"
        ).map { write(it, "Thank you for…") } + say("Thank you, Lord, for all of it, and for what I forgot to mention. Amen.")),
        PrayerWay("someone", "For someone", "Raise a lantern with their name on it", "2 min", listOf(
            write("Who is on your heart?", "Their name", who = true),
            say("Lord, you know {who} better than I do. You see what they need tonight.", "What do you want to ask for them?"),
            ref("Numbers 6:24-26", "Pray this over {who}."),
            PrayStep.Hold("Hold to lift them up", "Leave {who} with God.")
        )),
        PrayerWay("breath", "Breath prayer", "One line in, one line out", "1 min", listOf(
            PrayStep.Breathe("Lord Jesus,", "I rest in you.", "Breathe with the light.")
        )),
        PrayerWay("psalm", "Pray a psalm", "Borrow words when you have none", "3 min",
            listOf("Psalm 121", "Psalm 23", "Psalm 131", "Psalm 13", "Psalm 63:1-8", "Psalm 103:1-5").map { ref(it, "Read it aloud, or let it be read to you.") }),
        PrayerWay("evening", "Look back on today", "In the evening, look back on the day with God", "4 min", listOf(
            say("Lord, here is my day. Help me see it with you.", "Be still for a breath or two."),
            write("Good", "If you like, write it", "What was good? Thank him for one thing, however small."),
            write("Hard", "If you like, write it", "Where did you feel far away, or fall short?"),
            say("Forgive me, Lord, for what I did and for what I left undone.", "Then let it go. The day is over."),
            write("Tomorrow", "If you like, write it", "What does tomorrow hold? Put it in his hands."),
            ref("Psalm 4:8", "Sleep well.")
        )),
        PrayerWay("morning", "Begin the day", "Before the phone, before the noise", "1 min", listOf(
            ref("Psalm 118:24"),
            say("Good morning, Lord. This day is yours before it is mine.", "Tell him one thing that’s ahead."),
            say("Go before me. Slow me down. Let me be kind. Amen.")
        )),
        PrayerWay("acts", "ACTS", "Praise, confess, thank, ask", "5 min", listOf(
            say("Lord, you are good.", "Adoration: praise him for who he is."),
            say("Lord, I am sorry.", "Confession: be honest. He knows already."),
            say("Lord, thank you.", "Thanksgiving: name what he has done."),
            say("Lord, please.", "Supplication: ask, for others and for yourself."),
            say("In Jesus’ name, Amen.")
        )),
        PrayerWay("quiet", "Just be quiet", "No words at all. The lamp stays lit", "As long as you like", listOf(
            PrayStep.Quiet("You don’t have to say anything.")
        ))
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    fun fill(text: String, who: String) = text.replace("{who}", who.ifBlank { "them" })
}

/** Words that mean a prayer should stop and point to help. The same boundary the live companion is given. */
object PrayerCare {
    private val DANGER = Regex("\\b(kill myself|hurt myself|harm myself|suicid\\w*|end my life|end it all|want to die|abus(ed|ing|e me)|hits me)\\b", RegexOption.IGNORE_CASE)
    fun needsHelp(text: String) = DANGER.containsMatchIn(text)
    const val MESSAGE = "I’m stopping the prayer here, because you matter. If you are in danger or thinking of harming yourself, please call your " +
        "emergency number now. In the US call or text 988; in the UK and Ireland call Samaritans on 116 123; elsewhere, findahelpline.com lists " +
        "free, confidential lines. Please also tell someone you trust."
}

/** A prayer that was prayed: one flower. Only its name is kept, never what was written during it. */
data class PrayedPrayer(val id: String, val title: String, val way: String, val at: Long, val answer: String? = null) {
    val answered get() = answer != null
}

/** The garden, newest first. Lives in the app's files, so backups carry it. */
class PrayerGarden(private val file: File) {
    fun all(): List<PrayedPrayer> = runCatching {
        val a = JSONArray(file.readText())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            PrayedPrayer(o.getString("id"), o.getString("title"), o.getString("way"), o.getLong("at"), o.optString("answer").takeIf { o.has("answer") })
        }
    }.getOrDefault(emptyList())

    fun add(title: String, way: String, at: Long = System.currentTimeMillis()): PrayedPrayer {
        val p = PrayedPrayer(UUID.randomUUID().toString(), title.trim().take(80).ifBlank { way }, way, at)
        save(listOf(p) + all())
        return p
    }

    fun answer(id: String, how: String) = save(all().map { if (it.id == id) it.copy(answer = how.trim()) else it })

    fun remove(id: String) = save(all().filter { it.id != id })

    private fun save(list: List<PrayedPrayer>) {
        val a = JSONArray()
        list.forEach { p -> a.put(JSONObject().put("id", p.id).put("title", p.title).put("way", p.way).put("at", p.at).apply { p.answer?.let { put("answer", it) } }) }
        file.parentFile?.mkdirs()
        val part = File(file.path + ".part")
        part.writeText(a.toString())
        part.renameTo(file)
    }

    companion object {
        fun inFilesDir(files: File) = PrayerGarden(File(files, "garden/prayers.json"))
    }
}
