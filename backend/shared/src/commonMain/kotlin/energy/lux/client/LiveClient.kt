package energy.lux.client

import energy.lux.dto.LiveDataEvent
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveDataScope
import energy.lux.dto.LiveSpeedRequest
import energy.lux.dto.LiveState
import energy.lux.dto.dtoJson
import io.ktor.client.plugins.sse.sse
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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

    /**
     * The live simulation as a stream. See [energy.lux.endpoints.live.LiveDataEndpoint].
     *
     * Not exported to JS yet: a Kotlin `Flow` is not a convenient JavaScript API. Cancelling the
     * collecting coroutine stops the stream and closes the connection.
     */
    @JsExport.Ignore
    fun liveData(dataset: String, request: LiveDataRequest): Flow<LiveDataEvent> = flow {
        http.sse("$baseUrl/live/data", {
            method = HttpMethod.Query
            parameter("dataset", dataset)
            contentType(ContentType.Application.Json)
            setBody(request.toJsonString())
        }) {
            incoming.collect { event ->
                if (event.event == "live-data") {
                    emit(dtoJson.decodeFromString(LiveDataEvent.serializer(), event.data ?: ""))
                }
            }
        }
    }

    fun close() {
        http.close()
    }
}
