package energy.lux.endpoints.live

import energy.lux.dto.LiveDataRequest
import energy.lux.dto.dtoJson
import energy.lux.endpoints.SessionSpecificSseEndpoint
import energy.lux.endpoints.sseCorsHeaders
import energy.lux.endpoints.sseError
import energy.lux.service.LiveScopeNotFoundException
import energy.lux.service.SimulationSession
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.http4k.core.Method.QUERY
import org.http4k.core.Request
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.routing.bind
import org.http4k.sse.SseMessage
import org.http4k.sse.SseResponse

/**
 * The live simulation as a stream (`QUERY /live/data?dataset=...`, body a [LiveDataRequest]), one
 * `live-data` event per tick.
 *
 * QUERY rather than GET: a GET has no body, and the request is too many fields for the query string.
 * A QUERY carries the request as JSON, so client and server share one serializer and one DTO.
 *
 * Errors come back as plain HTTP responses before the stream starts: 400 for a malformed request,
 * 404 for a scope this server does not stream (yet). Once connected, an unrecoverable error closes
 * the stream instead.
 */
class LiveDataEndpoint : SessionSpecificSseEndpoint {
    override val route = "/live/data" bind QUERY

    override fun handle(session: SimulationSession, request: Request): SseResponse {
        val liveRequest = try {
            dtoJson.decodeFromString(LiveDataRequest.serializer(), request.bodyString())
        } catch (e: IllegalArgumentException) {
            System.err.println("[LiveDataEndpoint] bad live-data request: ${e.message}")
            return sseError(BAD_REQUEST)
        }
        val flow = try {
            session.liveData(liveRequest)
        } catch (e: LiveScopeNotFoundException) {
            System.err.println("[LiveDataEndpoint] unknown live-data scope: ${e.message}")
            return sseError(NOT_FOUND)
        } catch (e: IllegalArgumentException) {
            System.err.println("[LiveDataEndpoint] bad live-data request: ${e.message}")
            return sseError(BAD_REQUEST)
        }
        return SseResponse(headers = sseCorsHeaders) { sse ->
            val collecting = scope.launch {
                try {
                    flow.collect { event -> sse.send(SseMessage.Event("live-data", event.toJsonString())) }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    if (e is IOException) {
                        // The client went away: quiet close, not a failure.
                        sse.close()
                    } else if (e is LiveScopeNotFoundException) {
                        // The selection is gone from the model, for example after a scenario pick.
                        System.err.println("[LiveDataEndpoint] live-data scope gone, closing: ${e.message}")
                        sse.close()
                    } else {
                        System.err.println("[LiveDataEndpoint] stream failed, closing it")
                        e.printStackTrace()
                        sse.close()
                    }
                }
            }
            sse.onClose { collecting.cancel() }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
