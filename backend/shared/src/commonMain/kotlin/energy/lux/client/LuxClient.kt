package energy.lux.client

import energy.lux.dto.AssetDataResponse
import energy.lux.dto.Buildings3dResponse
import energy.lux.dto.CatalogResponse
import energy.lux.dto.CompanyRequest
import energy.lux.dto.FilterCoopRequest
import energy.lux.dto.FilterCoopState
import energy.lux.dto.CompanyResponse
import energy.lux.dto.CompanyUpdateResponse
import energy.lux.dto.CapacitySharingMutation
import energy.lux.dto.CapacitySharingPostResponse
import energy.lux.dto.CapacitySharingRefusal
import energy.lux.dto.CapacitySharingRequest
import energy.lux.dto.CapacitySharingState
import energy.lux.dto.CoopRequest
import energy.lux.dto.CoopResponse
import energy.lux.dto.CustomGcRequest
import energy.lux.dto.CustomGcResponse
import energy.lux.dto.DatasetList
import energy.lux.dto.EnergyHubRequest
import energy.lux.dto.EnergyHubState
import energy.lux.dto.GeoResponse
import energy.lux.dto.LiveDataEvent
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveSpeedRequest
import energy.lux.dto.LiveState
import energy.lux.dto.TripConfigRequest
import energy.lux.dto.RapidRunResult
import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsResponse
import energy.lux.dto.SaveScenarioRequest
import energy.lux.dto.SaveScenarioResponse
import energy.lux.dto.ScopeResponse
import energy.lux.dto.ValuesAppliedResponse
import energy.lux.dto.ValuesRequest
import energy.lux.dto.dtoJson
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.plugins.sse.sse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.js.JsExport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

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

    suspend fun fetchSimulationResult(dataset: String): T {
        val response = http.request("$baseUrl/simulation-result") {
            parameter("dataset", dataset)
        }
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

    suspend fun fetchCatalog(dataset: String, coopId: String? = null): CatalogResponse {
        val response = http.request("$baseUrl/catalog") {
            parameter("dataset", dataset)
            if (coopId != null) parameter("coop", coopId)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(CatalogResponse.serializer(), response.bodyAsText())
    }

    /**
     * Apply slider values and/or a scenario, recompute the year, and return the fresh results.
     * See [energy.lux.endpoints.ValuesEndpoint].
     *
     * `controlIds`/`values` are parallel arrays (not a `Map`) so plain JS arrays work — see
     * [fetchCoopResultsData] for why. Both may be empty; a scenario UUID alone is a scenario change.
     * Callers that already hold a [ValuesRequest] use [postValuesRequest] instead.
     */
    suspend fun postValues(
        dataset: String,
        scenarioUUID: String? = null,
        controlIds: Array<String> = emptyArray(),
        values: Array<Double> = emptyArray(),
        coopId: String? = null,
    ): ResultsResponse =
        postValuesRequest(dataset, ValuesRequest(scenarioUUID, valuesMap(controlIds, values), coopId))

    /**
     * The same write as [postValues], for a request the caller built itself — the frontend does, because
     * its `id -> value` record does not cross the Kotlin/JS boundary as a `Map`.
     */
    suspend fun postValuesRequest(dataset: String, request: ValuesRequest): ResultsResponse {
        val response = http.request("$baseUrl/values") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(request.toJsonString())
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ResultsResponse.serializer(), response.bodyAsText())
    }

    suspend fun applyValues(
        dataset: String,
        controlIds: Array<String> = emptyArray(),
        values: Array<Double> = emptyArray(),
        coopId: String? = null,
    ): ValuesAppliedResponse =
        applyValuesRequest(dataset, ValuesRequest(values = valuesMap(controlIds, values), coopId = coopId))

    /** The same write as [applyValues], for a request the caller built itself. */
    suspend fun applyValuesRequest(dataset: String, request: ValuesRequest): ValuesAppliedResponse =
        postWithoutRecompute(dataset, request)

    /**
     * Apply a scenario without recomputing the year, and return the slider standings it left behind.
     *
     * A scenario replaces the model, and the replacement has not been run yet. The rapid run is a separate,
     * empty [postValues], which the interface sends only when the Calculate button is pressed.
     */
    suspend fun applyScenario(dataset: String, scenarioUUID: String): ValuesAppliedResponse =
        postWithoutRecompute(dataset, ValuesRequest(scenarioUUID = scenarioUUID))

    suspend fun saveScenario(dataset: String, name: String, overwrite: Boolean): SaveScenarioResponse {
        val response = http.request("$baseUrl/save-scenario") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(SaveScenarioRequest(name, overwrite).toJsonString())
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val error = try {
                json.parseToJsonElement(text).jsonObject["error"]?.jsonPrimitive?.contentOrNull
            } catch (_: Exception) {
                null
            }
            throw Exception(error ?: "HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(SaveScenarioResponse.serializer(), text)
    }

    private suspend fun postWithoutRecompute(dataset: String, request: ValuesRequest): ValuesAppliedResponse {
        val response = http.request("$baseUrl/values") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            parameter("recompute", "false")
            contentType(ContentType.Application.Json)
            setBody(request.toJsonString())
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(ValuesAppliedResponse.serializer(), response.bodyAsText())
    }

    private fun valuesMap(controlIds: Array<String>, values: Array<Double>): Map<String, Double> =
        controlIds.indices
            .filter { it < values.size }
            .associate { controlIds[it] to values[it] }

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
    ): ResultsData = fetchResultsData {
        parameter("dataset", dataset)
        parameter("scope", "coop")
        parameter("id", buildingId)
        parameter("ids", memberIds.joinToString(","))
    }

    suspend fun fetchHeldCoopResultsData(dataset: String, coopId: String): ResultsData =
        fetchResultsData {
            parameter("dataset", dataset)
            parameter("scope", "coop")
            parameter("coop", coopId)
        }

    /**
     * The same payload for ONE TRANSFORMER/STATION. Same shape, same column — but a grid node has no
     * rapid-run object, so it fills only the two blocks its own metering answers: its net balance over the
     * year and the duration curves off it. The `scope` block on the way back names the rest in
     * `notApplicable`, and carries the node's type and carrier.
     */
    suspend fun fetchNodeResultsData(dataset: String, gridNodeId: String): ResultsData =
        fetchResultsData {
            parameter("dataset", dataset)
            parameter("scope", "node")
            parameter("id", gridNodeId)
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

    suspend fun checkCustomGcShape(dataset: String, polygon: Array<Double>): CustomGcResponse = postCustomGc(
        dataset,
        CustomGcRequest(action = "check", polygon = polygon.toList().chunked(2).filter { it.size == 2 }),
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

    /** See [energy.lux.endpoints.AssetDataEndpoint]. */
    suspend fun fetchAssetData(dataset: String): AssetDataResponse {
        val response = http.request("$baseUrl/asset-data") {
            parameter("dataset", dataset)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(AssetDataResponse.serializer(), response.bodyAsText())
    }

    /**
     * The company screen's per-connection control catalogue.
     * See [energy.lux.endpoints.CompanyGetEndpoint].
     */
    suspend fun fetchCompany(dataset: String, id: String): CompanyResponse {
        val response = http.request("$baseUrl/company") {
            parameter("dataset", dataset)
            parameter("id", id)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }

        return json.decodeFromString(CompanyResponse.serializer(), response.bodyAsText())
    }

    /**
     * Apply one company-control value to ONE connection, without running the rapid run.
     * See [energy.lux.endpoints.CompanyPostEndpoint].
     */
    suspend fun applyCompanyValue(dataset: String, id: String, inputId: String, value: Double): CompanyUpdateResponse =
        postCompany(dataset, CompanyRequest(id = id, inputId = inputId, value = value))

    /**
     * The trip configurator's write for ONE connection, without running the rapid run: a week grid for
     * [tripVehicleType], or with `tripReset = true` every vehicle back on its original trip tracker.
     * The grid is an array of arrays rather than a `List` so plain JS arrays work — see [fetchCoopResultsData].
     */
    suspend fun applyCompanyTripConfig(
        dataset: String,
        id: String,
        tripVehicleType: String? = null,
        tripMatrix: Array<Array<Boolean>>? = null,
        tripWeeklyKm: Double? = null,
        tripDailyDistinction: Boolean? = null,
        tripActiveDays: Array<String>? = null,
        tripReset: Boolean? = null,
    ): CompanyUpdateResponse {
        val tripConfig = if (tripReset == true) {
            TripConfigRequest(reset = true)
        } else {
            TripConfigRequest(
                vehicleType = tripVehicleType,
                matrix = tripMatrix?.map { it.toList() },
                weeklyTravelDistance_km = tripWeeklyKm,
                dailyDistinction = tripDailyDistinction,
                activeDays = tripActiveDays?.toList(),
            )
        }
        return applyCompanyTripConfigRequest(dataset, id, tripConfig)
    }

    /** The same write as [applyCompanyTripConfig], for a request the caller built itself. */
    suspend fun applyCompanyTripConfigRequest(
        dataset: String,
        id: String,
        request: TripConfigRequest,
    ): CompanyUpdateResponse =
        postCompany(dataset, CompanyRequest(id = id, tripConfig = request))

    private suspend fun postCompany(dataset: String, request: CompanyRequest): CompanyUpdateResponse {
        val response = http.request("$baseUrl/company") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(request.toJsonString())
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(CompanyUpdateResponse.serializer(), response.bodyAsText())
    }

    /**
     * The hub configurator's control metadata and contract state.
     * See [energy.lux.endpoints.CapacitySharingGetEndpoint].
     */
    suspend fun fetchCapacitySharing(dataset: String): CapacitySharingState {
        val response = http.request("$baseUrl/capacity-sharing") {
            parameter("dataset", dataset)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }

        return json.decodeFromString(CapacitySharingState.serializer(), response.bodyAsText())
    }

    /**
     * Set up a capacity-sharing contract: check the form and create the contract, then one rapid run.
     * See [energy.lux.endpoints.CapacitySharingPostEndpoint].
     *
     * Takes the whole [CapacitySharingRequest] instead of one parameter per field. From JavaScript,
     * build it with `createCapacitySharingRequest` (see `shared/jsMain`), which reads a plain object —
     * a plain object passed straight in would not survive the Kotlin/JS boundary.
     *
     * Unlike the other POST methods, this one does NOT throw when the engine rejects the request
     * (400/422). The rejection travels back as data — `ok:false` with the engine's own `kind` and
     * sentence — so the caller can show it directly.
     */
    suspend fun createCapacitySharingContract(
        dataset: String,
        request: CapacitySharingRequest,
    ): CapacitySharingPostResponse = postCapacitySharing(dataset, request.copy(action = "create"))

    /**
     * Remove every capacity-sharing contract, then one recompute.
     * See [energy.lux.endpoints.CapacitySharingPostEndpoint].
     */
    suspend fun clearCapacitySharingContracts(dataset: String): CapacitySharingPostResponse =
        postCapacitySharing(dataset, CapacitySharingRequest(action = "clear"))

    private suspend fun postCapacitySharing(
        dataset: String,
        body: CapacitySharingRequest,
    ): CapacitySharingPostResponse {
        val response = http.request("$baseUrl/capacity-sharing") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(body.toJsonString())
        }
        val text = response.bodyAsText()
        if (response.status.isSuccess()) {
            val mutation = json.decodeFromString(CapacitySharingMutation.serializer(), text)
            return CapacitySharingPostResponse(
                ok = true,
                status = response.status.value,
                state = mutation.state,
                contract = mutation.contract,
                results = mutation.results,
            )
        }
        val refusal = try {
            json.decodeFromString(CapacitySharingRefusal.serializer(), text)
        } catch (_: Exception) {
            null
        }
        return CapacitySharingPostResponse(
            ok = false,
            status = response.status.value,
            kind = refusal?.kind ?: "unknown",
            error = refusal?.error ?: "HTTP error! status: ${response.status}",
        )
    }

    suspend fun fetchEnergyHub(dataset: String): EnergyHubState {
        val response = http.request("$baseUrl/energy-hub") {
            parameter("dataset", dataset)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(EnergyHubState.serializer(), response.bodyAsText())
    }

    suspend fun configureEnergyHub(dataset: String, memberIds: Array<String>): EnergyHubState =
        postEnergyHub(dataset, EnergyHubRequest(action = "configure", ids = memberIds.toList()))

    suspend fun clearEnergyHub(dataset: String): EnergyHubState =
        postEnergyHub(dataset, EnergyHubRequest(action = "clear"))

    private suspend fun postEnergyHub(dataset: String, body: EnergyHubRequest): EnergyHubState {
        val response = http.request("$baseUrl/energy-hub") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(body.toJsonString())
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(EnergyHubState.serializer(), response.bodyAsText())
    }

    suspend fun configureFilterCoop(dataset: String, memberIds: Array<String>): FilterCoopState =
        postFilterCoop(dataset, FilterCoopRequest(action = "configure", ids = memberIds.toList()))

    suspend fun clearFilterCoop(dataset: String): FilterCoopState =
        postFilterCoop(dataset, FilterCoopRequest(action = "clear"))

    private suspend fun postFilterCoop(dataset: String, body: FilterCoopRequest): FilterCoopState {
        val response = http.request("$baseUrl/filter-coop") {
            method = HttpMethod.Post
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(body.toJsonString())
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(FilterCoopState.serializer(), response.bodyAsText())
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

    /** See [energy.lux.endpoints.LiveStartEndpoint]. */
    suspend fun startLive(dataset: String): LiveState = putLive(dataset, "start")

    /** See [energy.lux.endpoints.LivePauseEndpoint]. */
    suspend fun pauseLive(dataset: String): LiveState = putLive(dataset, "pause")

    /** See [energy.lux.endpoints.LiveSpeedEndpoint]. */
    suspend fun setLiveSpeed(dataset: String, request: LiveSpeedRequest): LiveState =
        putLive(dataset, "speed") {
            contentType(ContentType.Application.Json)
            setBody(request.toJsonString())
        }

    /** See [energy.lux.endpoints.LiveStateEndpoint]. */
    suspend fun fetchLiveState(dataset: String): LiveState {
        val response = http.request("$baseUrl/live/state") {
            parameter("dataset", dataset)
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(LiveState.serializer(), response.bodyAsText())
    }

    /**
     * The live simulation as a stream. See [energy.lux.endpoints.LiveDataEndpoint].
     *
     * Not exported to JS yet: a Kotlin `Flow` is not a convenient JavaScript API. Cancelling the
     * collecting coroutine stops the stream and closes the connection.
     */
    @JsExport.Ignore
    fun liveData(dataset: String, request: LiveDataRequest): Flow<LiveDataEvent> = flow {
        http.sse("$baseUrl/live/data", {
            parameter("dataset", dataset)
            parameter("scope", request.scope.name)
            request.id?.let { parameter("id", it) }
            request.directions.forEach { parameter("direction", it.name) }
            request.energyCarriers?.forEach { parameter("energyCarrier", it.name) }
            parameter("groupByEnergyCarrier", request.groupByEnergyCarrier.toString())
            request.assetFlowCategories.forEach { parameter("assetFlowCategory", it.name) }
            parameter("groupByAssetFlowCategory", request.groupByAssetFlowCategory.toString())
            request.fromDateTime?.let { parameter("fromDateTime", it.toString()) }
        }) {
            incoming.collect { event ->
                if (event.event == "live-data") {
                    emit(json.decodeFromString(LiveDataEvent.serializer(), event.data ?: ""))
                }
            }
        }
    }

    private suspend fun putLive(
        dataset: String,
        action: String,
        block: HttpRequestBuilder.() -> Unit = {},
    ): LiveState {
        val response = http.request("$baseUrl/live/$action") {
            method = HttpMethod.Put
            parameter("dataset", dataset)
            block()
        }
        if (!response.status.isSuccess()) {
            throw Exception("HTTP error! status: ${response.status}")
        }
        return json.decodeFromString(LiveState.serializer(), response.bodyAsText())
    }

    fun close() {
        http.close()
    }
}
