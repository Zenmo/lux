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
 * Apply ONE change to ONE company connection, without running the rapid run (`POST /company?dataset=...` body
 * `{id, inputId, value}` or `{id, tripConfig}`). Answers the re-read catalogue.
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
        // The body carries the id; `?id=` is accepted as a fallback.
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
