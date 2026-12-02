package com.craftflowtechnologies.meetingmind.ai.llm

/**
 * Fixes the bracket mistakes small on-device models make in otherwise good JSON. Gemma 4 E2B, for
 * example, writes an extra `}` after each list (`"decisions":[…]}, "actionItems":[…]`), which
 * closes the object early: a parser then kept the summary and dropped every later list.
 *
 * Drops a closing bracket that matches nothing open, that doesn't match the innermost open
 * bracket, or that would close the outermost object while more fields follow. Valid JSON is
 * returned unchanged. Pure, for tests.
 */
object JsonRepair {

    fun dropStrayClosers(json: String): String {
        val out = StringBuilder(json.length)
        val open = ArrayDeque<Char>()
        var inString = false
        var escaped = false
        for ((i, c) in json.withIndex()) {
            if (inString) {
                out.append(c)
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> { inString = true; out.append(c) }
                '{', '[' -> { open.addLast(c); out.append(c) }
                '}', ']' -> {
                    val expected = if (c == '}') '{' else '['
                    val closesRootEarly = open.size == 1 && nextNonSpace(json, i + 1) == ','
                    if (open.lastOrNull() == expected && !closesRootEarly) {
                        open.removeLast()
                        out.append(c)
                    }
                }
                else -> out.append(c)
            }
        }
        return out.toString()
    }

    private fun nextNonSpace(s: String, from: Int): Char? {
        for (j in from until s.length) if (!s[j].isWhitespace()) return s[j]
        return null
    }
}
