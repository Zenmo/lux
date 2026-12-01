package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Request
import org.http4k.core.Status
import org.http4k.routing.PathMethod
import org.http4k.sse.SseResponse

interface SessionSpecificSseEndpoint {
    val route: PathMethod
    fun handle(session: SimulationSession, request: Request): SseResponse
}

/**
 * An error before the stream starts. `handled` stays true, so the server answers the status instead
 * of falling through to the HTTP routes (which would 404). An [SseResponse] cannot carry a body,
 * so callers log the message themselves.
 */
internal fun sseError(status: Status): SseResponse =
    SseResponse(status) { it.close() }
