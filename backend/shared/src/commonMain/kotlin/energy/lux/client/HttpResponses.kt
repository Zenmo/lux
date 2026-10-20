package energy.lux.client

import energy.lux.dto.dtoJson
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.DeserializationStrategy

/** Decode a successful response with the shared JSON, or throw with its status. */
suspend fun <T> HttpResponse.decodeOrThrow(deserializer: DeserializationStrategy<T>): T {
    if (!status.isSuccess()) {
        throw Exception("HTTP error! status: $status")
    }
    return dtoJson.decodeFromString(deserializer, bodyAsText())
}
