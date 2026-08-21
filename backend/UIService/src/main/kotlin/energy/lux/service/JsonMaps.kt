package energy.lux.service

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Bridge from legacy ordered [Map] payloads to kotlinx [JsonObject] for DTO decoding. */
fun Map<*, *>.toJsonObject(): JsonObject =
    JsonObject(entries.associate { (key, value) -> key.toString() to value.toJsonElement() })

private fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is JsonElement -> this
    is Map<*, *> -> this.toJsonObject()
    is Collection<*> -> JsonArray(map { it.toJsonElement() })
    is BooleanArray -> JsonArray(map { JsonPrimitive(it) })
    is IntArray -> JsonArray(map { JsonPrimitive(it) })
    is LongArray -> JsonArray(map { JsonPrimitive(it) })
    is FloatArray -> JsonArray(map { numberOrNull(it) })
    is DoubleArray -> JsonArray(map { numberOrNull(it) })
    is Array<*> -> JsonArray(map { it.toJsonElement() })
    is Boolean -> JsonPrimitive(this)
    is Number -> numberOrNull(this)
    is String -> JsonPrimitive(this)
    else -> JsonPrimitive(toString())
}

private fun numberOrNull(n: Number): JsonElement {
    val d = n.toDouble()
    return if (d.isFinite()) JsonPrimitive(n) else JsonNull
}
