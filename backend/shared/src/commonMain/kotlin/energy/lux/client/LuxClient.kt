package energy.lux.client

import energy.lux.dto.DatasetList
import energy.lux.dto.RapidRunResult
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlin.js.JsExport
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json

/**
 * API Client that is compiled to JavaScript to connect the front-end
 * to the backend.
 */
@JsExport
abstract class LuxClient<T : RapidRunResult>(
    private val deserializer: DeserializationStrategy<T>,
    private val baseUrl: String = "http://localhost:8080",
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

    suspend fun fetchDatasets(): DatasetList {
        val response = http.request("$baseUrl/datasets")
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(DatasetList.serializer(), response.bodyAsText())
    }

    fun close() {
        http.close()
    }
}
