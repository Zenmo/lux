package energy.lux.client

import energy.lux.dto.LiveSpeedRequest
import energy.lux.dto.LiveState
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlin.js.JsExport

/**
 * Controls the live simulation. Opens its own connection; [close] it when done, or let
 * [LuxClient.close] do it.
 */
@JsExport
class LiveClient(
    private val baseUrl: String = "http://localhost:8080",
) {
    private val http = createHttpClient()

    /** See [energy.lux.endpoints.live.LiveStartEndpoint]. */
    suspend fun start(dataset: String): LiveState = putLive(dataset, "start")

    /** See [energy.lux.endpoints.live.LivePauseEndpoint]. */
    suspend fun pause(dataset: String): LiveState = putLive(dataset, "pause")

    /** See [energy.lux.endpoints.live.LiveSpeedEndpoint]. */
    suspend fun setSpeed(dataset: String, request: LiveSpeedRequest): LiveState =
        putLive(dataset, "speed") {
            contentType(ContentType.Application.Json)
            setBody(request.toJsonString())
        }

    /** See [energy.lux.endpoints.live.LiveStateEndpoint]. */
    suspend fun fetchState(dataset: String): LiveState {
        val response = http.request("$baseUrl/live/state") {
            parameter("dataset", dataset)
        }
        return response.decodeOrThrow(LiveState.serializer())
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
        return response.decodeOrThrow(LiveState.serializer())
    }

    fun close() {
        http.close()
    }
}
