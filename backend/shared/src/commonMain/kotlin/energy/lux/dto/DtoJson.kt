package energy.lux.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

val dtoJson = Json {
    encodeDefaults = true
    // The sealed [ResultsScope] rides on the wire as one object with a `kind` field, the way it always
    // has. Without this kotlinx would name the discriminator `type` and both ends would have to change.
    classDiscriminator = "kind"
    explicitNulls = true
    ignoreUnknownKeys = true
    allowSpecialFloatingPointValues = true
}

fun <T> T.encodeDto(serializer: KSerializer<T>): String =
    dtoJson.encodeToString(serializer, this)

fun <T> decodeDto(serializer: KSerializer<T>, element: JsonElement): T =
    dtoJson.decodeFromJsonElement(serializer, element)
