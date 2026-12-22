package java.net

// The two java.net calls the reused code makes, with Java's rules: form encoding, UTF-8, space as '+'.

object URLEncoder {
    private const val SAFE = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.-*_"

    fun encode(text: String, charset: String): String = buildString {
        require(charset.equals("UTF-8", ignoreCase = true)) { "Only UTF-8 is supported" }
        for (byte in text.encodeToByteArray()) {
            val value = byte.toInt() and 0xFF
            when {
                value < 128 && value.toChar() in SAFE -> append(value.toChar())
                value == ' '.code -> append('+')
                else -> append('%').append(value.toString(16).uppercase().padStart(2, '0'))
            }
        }
    }
}

object URLDecoder {
    fun decode(text: String, charset: String): String {
        require(charset.equals("UTF-8", ignoreCase = true)) { "Only UTF-8 is supported" }
        val bytes = ArrayList<Byte>(text.length)
        var i = 0
        while (i < text.length) {
            when (val c = text[i]) {
                '+' -> { bytes += ' '.code.toByte(); i++ }
                '%' -> {
                    require(i + 3 <= text.length) { "Incomplete % sequence" }
                    bytes += requireNotNull(text.substring(i + 1, i + 3).toIntOrNull(16)) { "Bad % sequence" }.toByte()
                    i += 3
                }
                else -> {
                    val end = if (c.isHighSurrogate() && i + 1 < text.length) i + 2 else i + 1
                    text.substring(i, end).encodeToByteArray().forEach { bytes += it }
                    i = end
                }
            }
        }
        return bytes.toByteArray().decodeToString()
    }
}
