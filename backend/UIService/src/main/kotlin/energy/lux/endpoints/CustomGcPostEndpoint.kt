package energy.lux.endpoints

import energy.lux.dto.CustomGcRequest
import energy.lux.dto.dtoJson
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Issue #156 — the mutating half of the custom-asset flow (`POST /custom-gc`): add one, remove one, remove
 * them all, or apply its settings page. See [CustomGcRequest] for the body.
 *
 * Nothing here recomputes the year; the response is the fresh standings and the frontend's "Jaar doorrekenen"
 * spends them, exactly as it does after a released slider.
 */
class CustomGcPostEndpoint : SessionSpecificEndpoint {
    override val route = "/custom-gc" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = try {
            dtoJson.decodeFromString(CustomGcRequest.serializer(), request.bodyString())
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        return try {
            Response(OK).body(simulationSession.mutateCustomGcs(body).toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
