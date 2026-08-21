package energy.lux.client

import energy.lux.dto.CoopRequest
import energy.lux.dto.CoopResponse
import energy.lux.dto.DatasetList
import energy.lux.dto.GeoResponse
import energy.lux.dto.RapidRunResult
import energy.lux.dto.ResultsResponse
import energy.lux.dto.ScopeResponse
import energy.lux.dto.dtoJson
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.js.JsExport
import kotlinx.serialization.DeserializationStrategy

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
    private val json = dtoJson

    suspend fun fetchSimulationResult(): T {
        val response = http.request("$baseUrl/simulation-result")
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(deserializer, response.bodyAsText())
    }

    /** See [energy.lux.endpoints.DatasetsEndpoint]. */
    suspend fun fetchDatasets(): DatasetList {
        val response = http.request("$baseUrl/datasets")
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(DatasetList.serializer(), response.bodyAsText())
    }

    /** See [energy.lux.endpoints.ResultsEndpoint]. */
    suspend fun fetchResults(dataset: String): ResultsResponse {
        val response = http.request("$baseUrl/results?dataset=${encode(dataset)}")
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ResultsResponse.serializer(), response.bodyAsText())
    }

    /** See [energy.lux.endpoints.ScopeEndpoint]. */
    suspend fun fetchScope(dataset: String, type: String, id: String): ScopeResponse {
        val response = http.request(
            "$baseUrl/scope?dataset=${encode(dataset)}&type=${encode(type)}&id=${encode(id)}",
        )
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ScopeResponse.serializer(), response.bodyAsText())
    }

    /** See [energy.lux.endpoints.CoopPostEndpoint]. */
    suspend fun fetchCoop(dataset: String, ids: Array<String>): CoopResponse {
        val payload = CoopRequest(ids.toList()).toJsonString()
        val response = http.request("$baseUrl/coop?dataset=${encode(dataset)}") {
            method = HttpMethod.Post
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(CoopResponse.serializer(), response.bodyAsText())
    }

    /** See [energy.lux.endpoints.GeoEndpoint]. */
    suspend fun fetchGeo(dataset: String): GeoResponse {
        val response = http.request("$baseUrl/geo?dataset=${encode(dataset)}")
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(GeoResponse.serializer(), response.bodyAsText())
    }

    fun close() {
        http.close()
    }

    private fun encode(value: String): String =
        value.encodeURLParameter()
}

private fun String.encodeURLParameter(): String = buildString(length) {
    for (ch in this@encodeURLParameter) {
        when {
            ch.isLetterOrDigit() || ch in "-_.~" -> append(ch)
            else -> {
                val bytes = ch.toString().encodeToByteArray()
                for (b in bytes) {
                    append('%')
                    append(((b.toInt() shr 4) and 0xF).toString(16).uppercase())
                    append((b.toInt() and 0xF).toString(16).uppercase())
                }
            }
        }
    }
}
