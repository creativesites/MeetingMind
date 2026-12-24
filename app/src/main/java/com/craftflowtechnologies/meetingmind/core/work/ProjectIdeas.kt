package com.craftflowtechnologies.meetingmind.core.work

/** Notes with no project that keep naming the same thing. Works on the phone, from the words alone, and only ever suggests. */
object ProjectIdeas {
    data class Loose(val id: String, val title: String, val text: String)
    data class Idea(val name: String, val noteIds: List<String>) { val key: String get() = name.lowercase() }

    const val MIN_NOTES = 3
    private val WORD = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N}'’-]*")
    private val COMMON = (
        "the a an and or of for to in on at with from by about my our your their his her its is are was be this that these those new old next last first second " +
            "meeting meetings note notes call calls sync standup weekly daily monthly catch catchup up review update updates plan plans planning idea ideas todo list task tasks project work " +
            "recording untitled voice memo draft summary minutes agenda follow followup chat email question questions answer thing things " +
            "monday tuesday wednesday thursday friday saturday sunday january february march april may june july august september october november december today tomorrow week month"
        ).split(' ').toSet()

    /** The best single suggestion, or null. [projects] are the names already in use; [dismissed] the keys turned down. */
    fun find(notes: List<Loose>, projects: List<String> = emptyList(), dismissed: Set<String> = emptySet()): Idea? {
        val taken = projects.map { it.trim().lowercase() }
        val named = LinkedHashMap<String, MutableList<String>>()
        val spelled = HashMap<String, String>()
        for (n in notes) {
            val words = WORD.findAll(n.title).map { it.value }.toList()
            val phrases = words.windowed(2).filter { p -> p.none { it.lowercase() in COMMON } }.map { it.joinToString(" ") } +
                words.filter { it.length > 3 && it.lowercase() !in COMMON && !it[0].isDigit() }
            phrases.distinctBy { it.lowercase() }.forEach { p -> named.getOrPut(p.lowercase()) { mutableListOf() } += n.id; spelled.putIfAbsent(p.lowercase(), p) }
        }
        return named.entries.asSequence()
            // The name has to head at least two notes; one more may only mention it.
            .filter { (key, ids) -> ids.size >= 2 && key !in dismissed && taken.none { it.contains(key) || key.contains(it) } }
            .map { (key, ids) ->
                val whole = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(key) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                key to (ids + notes.filter { it.id !in ids && whole.containsMatchIn(it.text) }.map { it.id })
            }
            .filter { it.second.size >= MIN_NOTES }
            .sortedWith(compareByDescending<Pair<String, List<String>>> { it.second.size }.thenByDescending { it.first.length })
            .firstOrNull()?.let { (key, ids) -> Idea(spelled.getValue(key).replaceFirstChar { it.uppercase() }, ids) }
    }
}
