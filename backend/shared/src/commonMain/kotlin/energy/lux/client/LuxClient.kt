package energy.lux.client

import energy.lux.dto.DatasetList
import energy.lux.dto.RapidRunResult
import energy.lux.dto.ResultsData
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLParameter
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

    // allowSpecialFloatingPointValues: the results payload carries raw engine series. Scalars are already
    // nulled when non-finite (RapidRunSerializer.putD), but a stray NaN inside a series must not turn a chart
    // read into a 500 — both ends of this wire are kotlinx, so the dialect is ours to widen.
    private val json = Json {
        ignoreUnknownKeys = true
        allowSpecialFloatingPointValues = true
    }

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

    /**
     * Everything the results column draws for THE WHOLE AREA of one dataset, as of the last rapid run. Read
     * after every recompute — the model behind this and behind the legacy catalog server is the same object,
     * so the numbers here are the ones the sliders just produced.
     */
    suspend fun fetchResultsData(dataset: String): ResultsData =
        results("$baseUrl/results-data?dataset=${dataset.encodeURLParameter()}")

    /**
     * The same payload for ONE GRID CONNECTION — the map-click scope. Same shape, same charts; the `scope`
     * block on the way back says which of them a single connection cannot answer.
     */
    suspend fun fetchConnectionResultsData(dataset: String, gridConnectionId: String): ResultsData =
        results(
            "$baseUrl/results-data?dataset=${dataset.encodeURLParameter()}" +
                "&scope=gc&id=${gridConnectionId.encodeURLParameter()}",
        )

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
        val ids = memberIds.joinToString(",").encodeURLParameter()
        val building = buildingId?.let { "&id=${it.encodeURLParameter()}" } ?: ""
        return results("$baseUrl/results-data?dataset=${dataset.encodeURLParameter()}&scope=coop$building&ids=$ids")
    }

    private suspend fun results(url: String): ResultsData {
        val response = http.request(url)
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ResultsData.serializer(), response.bodyAsText())
    }

    fun close() {
        http.close()
    }
}
