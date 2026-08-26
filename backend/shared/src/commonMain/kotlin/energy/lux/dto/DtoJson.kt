package energy.lux.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

val dtoJson = Json {
    encodeDefaults = true
    explicitNulls = true
    ignoreUnknownKeys = true
    allowSpecialFloatingPointValues = true
}

fun <T> T.encodeDto(serializer: KSerializer<T>): String =
    dtoJson.encodeToString(serializer, this)

fun <T> decodeDto(serializer: KSerializer<T>, element: JsonElement): T =
    dtoJson.decodeFromJsonElement(serializer, element)
