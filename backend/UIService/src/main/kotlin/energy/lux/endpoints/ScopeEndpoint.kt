package energy.lux.endpoints

import energy.lux.dto.ScopeType
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/** Serves on-demand per-connection or per-node detail (`GET /scope?type=gc|node&id=...`). */
class ScopeEndpoint : SessionSpecificEndpoint {
    override val route = "/scope" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val id = request.query("id")
        if (id.isNullOrBlank()) {
            return Response(BAD_REQUEST).body("""{"error":"missing id parameter"}""")
        }
        val typeName = request.query("type") ?: "gc"
        val type = try {
            ScopeType.valueOf(typeName)
        } catch (_: IllegalArgumentException) {
            return Response(NOT_FOUND).body("""{"error":"unknown scope type: $typeName (use gc|node)"}""")
        }
        return try {
            Response(OK).body(simulationSession.getScope(type, id).toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(NOT_FOUND).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
