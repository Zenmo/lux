package energy.lux.endpoints

import energy.lux.dto.CompanyRequest
import energy.lux.dto.dtoJson
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Apply company-control values to ONE connection (`POST /company?dataset=...` body
 * `{id, values:{controlId:number}, tripConfig?}`).
 *
 * Same batch discipline as the legacy path: one rapid run, then the fresh bulk results plus the
 * re-read catalogue and the applied ids.
 */
class CompanyPostEndpoint : SessionSpecificEndpoint {
    override val route = "/company" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = try {
            val text = request.bodyString()
            if (text.isBlank()) CompanyRequest()
            else dtoJson.decodeFromString(CompanyRequest.serializer(), text)
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        // The legacy body carries the id; accept `?id=` as a fallback so a bare-values POST still routes.
        val effective = if (body.id.isNullOrBlank()) body.copy(id = request.query("id")) else body
        return try {
            Response(OK).body(simulationSession.updateCompany(effective).toJsonString())
        } catch (e: IllegalArgumentException) {
            val message = e.message ?: ""
            if (message.startsWith("unknown gridConnection")) {
                Response(NOT_FOUND).body("""{"error":${Json.encodeToString(e.message)}}""")
            } else {
                Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
            }
        }
    }
}
