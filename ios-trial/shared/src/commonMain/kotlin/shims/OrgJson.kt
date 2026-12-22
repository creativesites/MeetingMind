package org.json

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Android's `org.json`, rebuilt over kotlinx.serialization with the same names and the same rules, so
 * the app's own files compile for iPhone unchanged. Only the methods those files use are here.
 *
 * The rules that matter: `getX` throws when a value is missing or the wrong kind, `optX` falls back
 * instead, `optString` turns any value into text, and putting null removes the key.
 */
class JSONException(message: String, cause: Throwable? = null) : Exception(message, cause)

private val parser = Json

private fun parse(text: String): JsonElement = try {
    parser.parseToJsonElement(text)
} catch (e: SerializationException) {
    throw JSONException(e.message ?: "Unreadable JSON", e)
}

private fun fromElement(e: JsonElement): Any = when (e) {
    is JsonNull -> JSONObject.NULL
    is JsonObject -> JSONObject(e.mapValuesTo(LinkedHashMap()) { fromElement(it.value) })
    is JsonArray -> JSONArray(e.map { fromElement(it) })
    is JsonPrimitive -> when {
        e.isString -> e.content
        e.content == "true" -> true
        e.content == "false" -> false
        else -> e.content.toIntOrNull() ?: e.content.toLongOrNull() ?: e.content.toDoubleOrNull()
            ?: throw JSONException("Unreadable value: ${e.content}")
    }
}

private fun toElement(v: Any?): JsonElement = when (v) {
    null, JSONObject.NULL -> JsonNull
    is JSONObject -> JsonObject(v.values.mapValues { toElement(it.value) })
    is JSONArray -> JsonArray(v.values.map { toElement(it) })
    is Boolean -> JsonPrimitive(v)
    is Double -> if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e15) JsonPrimitive(v.toLong()) else JsonPrimitive(v)
    is Number -> JsonPrimitive(v)
    else -> JsonPrimitive(v.toString())
}

/** Lists and maps handed to a constructor or to `put` become JSON values, as Android does. */
private fun wrap(v: Any?): Any = when (v) {
    null -> JSONObject.NULL
    is Collection<*> -> JSONArray(v)
    is Map<*, *> -> JSONObject(v)
    is Float -> v.toDouble()
    else -> v
}

private fun asInt(v: Any?): Int? = when (v) { is Number -> v.toInt(); is String -> v.toDoubleOrNull()?.toInt(); else -> null }
private fun asLong(v: Any?): Long? = when (v) { is Number -> v.toLong(); is String -> v.toLongOrNull() ?: v.toDoubleOrNull()?.toLong(); else -> null }
private fun asDouble(v: Any?): Double? = when (v) { is Number -> v.toDouble(); is String -> v.toDoubleOrNull(); else -> null }
private fun asBoolean(v: Any?): Boolean? = when (v) { is Boolean -> v; is String -> v.lowercase().toBooleanStrictOrNull(); else -> null }

class JSONObject internal constructor(internal val values: LinkedHashMap<String, Any>) {
    constructor() : this(LinkedHashMap<String, Any>())
    constructor(text: String) : this(
        (fromElement(parse(text)) as? JSONObject ?: throw JSONException("Not a JSON object")).values
    )
    constructor(map: Map<*, *>) : this(map.entries.associateTo(LinkedHashMap<String, Any>()) { (k, v) -> k.toString() to wrap(v) })

    fun put(key: String, value: Any?): JSONObject = apply { if (value == null) values.remove(key) else values[key] = wrap(value) }
    fun putOpt(key: String?, value: Any?): JSONObject = apply { if (key != null && value != null) put(key, value) }
    fun remove(key: String): Any? = values.remove(key)
    fun has(key: String): Boolean = key in values
    fun isNull(key: String): Boolean = values[key].let { it == null || it === NULL }
    fun length(): Int = values.size
    fun keys(): Iterator<String> = values.keys.toList().iterator()

    fun opt(key: String?): Any? = values[key]
    fun get(key: String): Any = values[key] ?: throw JSONException("No value for $key")

    fun optString(key: String, fallback: String = ""): String = values[key]?.toString() ?: fallback
    fun optInt(key: String, fallback: Int = 0): Int = asInt(values[key]) ?: fallback
    fun optLong(key: String, fallback: Long = 0L): Long = asLong(values[key]) ?: fallback
    fun optDouble(key: String, fallback: Double = Double.NaN): Double = asDouble(values[key]) ?: fallback
    fun optBoolean(key: String, fallback: Boolean = false): Boolean = asBoolean(values[key]) ?: fallback
    fun optJSONObject(key: String): JSONObject? = values[key] as? JSONObject
    fun optJSONArray(key: String): JSONArray? = values[key] as? JSONArray

    fun getString(key: String): String = get(key).toString()
    fun getInt(key: String): Int = asInt(get(key)) ?: wrongKind(key)
    fun getLong(key: String): Long = asLong(get(key)) ?: wrongKind(key)
    fun getDouble(key: String): Double = asDouble(get(key)) ?: wrongKind(key)
    fun getBoolean(key: String): Boolean = asBoolean(get(key)) ?: wrongKind(key)
    fun getJSONObject(key: String): JSONObject = get(key) as? JSONObject ?: wrongKind(key)
    fun getJSONArray(key: String): JSONArray = get(key) as? JSONArray ?: wrongKind(key)

    override fun toString(): String = toElement(this).toString()

    companion object {
        val NULL: Any = object { override fun toString() = "null" }
    }
}

class JSONArray internal constructor(internal val values: MutableList<Any>, @Suppress("UNUSED_PARAMETER") owned: Unit) {
    constructor() : this(mutableListOf(), Unit)
    constructor(text: String) : this(
        (fromElement(parse(text)) as? JSONArray ?: throw JSONException("Not a JSON array")).values, Unit
    )
    constructor(items: Collection<*>) : this(items.mapTo(mutableListOf<Any>()) { wrap(it) }, Unit)

    fun put(value: Any?): JSONArray = apply { values += wrap(value) }
    fun length(): Int = values.size
    fun isNull(index: Int): Boolean = values.getOrNull(index).let { it == null || it === JSONObject.NULL }

    fun opt(index: Int): Any? = values.getOrNull(index)
    fun get(index: Int): Any = values.getOrNull(index) ?: throw JSONException("Index $index out of range")

    fun optString(index: Int, fallback: String = ""): String = values.getOrNull(index)?.toString() ?: fallback
    fun optInt(index: Int, fallback: Int = 0): Int = asInt(values.getOrNull(index)) ?: fallback
    fun optLong(index: Int, fallback: Long = 0L): Long = asLong(values.getOrNull(index)) ?: fallback
    fun optDouble(index: Int, fallback: Double = Double.NaN): Double = asDouble(values.getOrNull(index)) ?: fallback
    fun optJSONObject(index: Int): JSONObject? = values.getOrNull(index) as? JSONObject
    fun optJSONArray(index: Int): JSONArray? = values.getOrNull(index) as? JSONArray

    fun getString(index: Int): String = get(index).toString()
    fun getInt(index: Int): Int = asInt(get(index)) ?: wrongKind("$index")
    fun getLong(index: Int): Long = asLong(get(index)) ?: wrongKind("$index")
    fun getDouble(index: Int): Double = asDouble(get(index)) ?: wrongKind("$index")
    fun getJSONObject(index: Int): JSONObject = get(index) as? JSONObject ?: wrongKind("$index")
    fun getJSONArray(index: Int): JSONArray = get(index) as? JSONArray ?: wrongKind("$index")

    override fun toString(): String = toElement(this).toString()
}

private fun wrongKind(key: String): Nothing = throw JSONException("Value at $key is the wrong kind")
