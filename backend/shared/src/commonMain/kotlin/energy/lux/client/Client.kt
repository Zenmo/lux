package energy.lux.client

import energy.lux.dto.RapidRunResult
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json

abstract class Client<T : RapidRunResult>(
    private val deserializer: DeserializationStrategy<T>,
    private val baseUrl: String = "http://localhost:8081",
) {
    private val http = createHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchSimulationResult(): T {
        val response = http.request("$baseUrl/simulation-result")
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(deserializer, response.bodyAsText())
    }

    fun close() {
        http.close()
    }
}
