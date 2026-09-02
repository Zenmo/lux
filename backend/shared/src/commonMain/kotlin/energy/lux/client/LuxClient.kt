package energy.lux.client

import energy.lux.dto.Buildings3dResponse
import energy.lux.dto.CoopRequest
import energy.lux.dto.CoopResponse
import energy.lux.dto.CustomGcRequest
import energy.lux.dto.CustomGcResponse
import energy.lux.dto.DatasetList
import energy.lux.dto.GeoResponse
import energy.lux.dto.RapidRunResult
import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsDataRequest
import energy.lux.dto.ResultsScope
import energy.lux.dto.ResultsResponse
import energy.lux.dto.ScopeResponse
import energy.lux.dto.dtoJson
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.js.JsExport
import kotlinx.serialization.DeserializationStrategy

/**
 * `HttpMethod.Post` read as a companion PROPERTY throws at runtime on the JVM:
 * `IllegalAccessError: class LuxClient tried to access private field io.ktor.http.HttpMethod.Post`.
 * `parse` is an ordinary public function, so this holds the same value without reaching for that field.
 *
 * NOTE for whoever touches [LuxClient.fetchCoop]: it still reads that property directly and carries the same
 * latent fault. It has never been exercised from the JVM client — only from the JS build, where this does not
 * arise — so it has never thrown. Left alone here rather than fixed blind, since #155 has no way to test it.
 */
private val POST = HttpMethod.parse("POST")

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
        val response = http.request("$baseUrl/results") {
            parameter("dataset", dataset)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ResultsResponse.serializer(), response.bodyAsText())
    }

    /**
     * Everything the results column draws for THE WHOLE AREA of one dataset, as of the last rapid run. Read
     * after every recompute — the model behind this and behind the legacy catalog server is the same object,
     * so the numbers here are the ones the sliders just produced.
     */
    suspend fun fetchResultsData(dataset: String): ResultsData =
        fetchResultsData {
            parameter("dataset", dataset)
        }

    /**
     * The same payload for ONE GRID CONNECTION — the map-click scope. Same shape, same charts; the `scope`
     * block on the way back says which of them a single connection cannot answer.
     */
    suspend fun fetchConnectionResultsData(dataset: String, gridConnectionId: String): ResultsData =
        fetchResultsData {
            parameter("dataset", dataset)
            parameter("scope", "gc")
            parameter("id", gridConnectionId)
        }

    /**
     * The same payload for A BUILDING TOTAL over several connections. The engine aggregates them into a
     * temporary coop, reads it and removes it again, so nothing is recomputed and the model is left as found.
     *
     * [memberIds] is an `Array`, not a `List`: Kotlin/JS exports `List` as a `KtList`, which a plain JS array
     * does not implement — passing one from the frontend throws `i1 is not a function` at the first
     * `joinToString`. `Array<String>` is a plain JS array on that side and a normal array on this one. The
     * JVM round-trip test cannot catch that difference, since `listOf(...)` is natural there.
     *
     * @param buildingId the BAG pand id, for the column's heading — the aggregate itself is keyed by members
     * @param memberIds  at least two connection ids
     */
    suspend fun fetchCoopResultsData(
        dataset: String,
        buildingId: String?,
        memberIds: Array<String>,
    ): ResultsData {
        // POST, not GET: the member list has no upper bound and a query string does. Measured on the business
        // park — an energy hub of 221 connections whose ids are BAG address uids made a ~9 600-character URL
        // and the server answered 404, which the results column showed as "the whole model came back". See
        // ResultsDataPostEndpoint.
        //
        // `http.post(…)` rather than `http.request(…) { method = HttpMethod.Post }`. The latter compiles and
        // then throws at runtime on the JVM: `IllegalAccessError: class LuxClient tried to access private
        // field io.ktor.http.HttpMethod.Post` — reading that companion property from this module does not get
        // an accessor generated. `fetchCoop` below is written the same way and carries the same latent fault;
        // it has simply never been exercised from the JVM client, only from the JS build where this does not
        // arise. The `post` extension takes the method itself, so there is no field to reach for.
        val payload = ResultsDataRequest(
            scope = ResultsScope.COOP,
            id = buildingId,
            ids = memberIds.toList(),
        ).toJsonString()
        val response = http.request("$baseUrl/results-data") {
            method = POST
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ResultsData.serializer(), response.bodyAsText())
    }

    private suspend fun fetchResultsData(block: HttpRequestBuilder.() -> Unit): ResultsData {
        val response = http.request("$baseUrl/results-data", block)
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ResultsData.serializer(), response.bodyAsText())
    }

    /** See [energy.lux.endpoints.ScopeEndpoint]. */
    suspend fun fetchScope(dataset: String, type: String, id: String): ScopeResponse {
        val response = http.request("$baseUrl/scope") {
            parameter("dataset", dataset)
            parameter("type", type)
            parameter("id", id)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ScopeResponse.serializer(), response.bodyAsText())
    }

    /** See [energy.lux.endpoints.CoopPostEndpoint]. */
    suspend fun fetchCoop(dataset: String, ids: Array<String>): CoopResponse {
        val payload = CoopRequest(ids.toList()).toJsonString()
        val response = http.request("$baseUrl/coop") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(CoopResponse.serializer(), response.bodyAsText())
    }

    suspend fun fetchCustomGcs(dataset: String, gridConnectionId: String? = null): CustomGcResponse {
        val response = http.request("$baseUrl/custom-gc") {
            parameter("dataset", dataset)
            if (gridConnectionId != null) parameter("id", gridConnectionId)
        }
        return decodeCustomGc(response)
    }

    suspend fun addCustomGc(
        dataset: String,
        kind: String,
        gridNodeId: String,
        polygon: Array<Double> = emptyArray(),
        lat: Double? = null,
        lon: Double? = null,
    ): CustomGcResponse = postCustomGc(
        dataset,
        CustomGcRequest(
            action = "add",
            kind = kind,
            gridNodeId = gridNodeId,
            polygon = polygon.toList().chunked(2).filter { it.size == 2 },
            lat = lat,
            lon = lon,
        ),
    )

    suspend fun removeCustomGc(dataset: String, gridConnectionId: String): CustomGcResponse =
        postCustomGc(dataset, CustomGcRequest(action = "remove", id = gridConnectionId))

    suspend fun removeAllCustomGcs(dataset: String): CustomGcResponse =
        postCustomGc(dataset, CustomGcRequest(action = "removeAll"))

    suspend fun applyCustomGcValues(
        dataset: String,
        gridConnectionId: String,
        controlIds: Array<String>,
        values: Array<Double>,
    ): CustomGcResponse = postCustomGc(
        dataset,
        CustomGcRequest(
            action = "apply",
            id = gridConnectionId,
            values = controlIds.indices
                .filter { it < values.size }
                .associate { controlIds[it] to values[it] },
        ),
    )

    private suspend fun postCustomGc(dataset: String, body: CustomGcRequest): CustomGcResponse {
        val response = http.request("$baseUrl/custom-gc") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(body.toJsonString())
        }
        return decodeCustomGc(response)
    }

    private suspend fun decodeCustomGc(response: HttpResponse): CustomGcResponse {
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(CustomGcResponse.serializer(), response.bodyAsText())
    }

    /** See [energy.lux.endpoints.GeoEndpoint]. */
    suspend fun fetchGeo(dataset: String): GeoResponse {
        val response = http.request("$baseUrl/geo") {
            parameter("dataset", dataset)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(GeoResponse.serializer(), response.bodyAsText())
    }

    /** See [energy.lux.endpoints.Buildings3dEndpoint]. Only call this when the 3D view is actually on. */
    suspend fun fetchBuildings3d(dataset: String): Buildings3dResponse {
        val response = http.request("$baseUrl/buildings-3d") {
            parameter("dataset", dataset)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(Buildings3dResponse.serializer(), response.bodyAsText())
    }

    fun close() {
        http.close()
    }
}
