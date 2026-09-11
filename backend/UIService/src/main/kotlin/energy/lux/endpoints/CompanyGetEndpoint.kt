package energy.lux.endpoints

import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/** The per-company control catalogue of one grid connection (`GET /company?dataset=...&id=...`). */
class CompanyGetEndpoint : SessionSpecificEndpoint {
    override val route = "/company" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val id = request.query("id")
        if (id.isNullOrBlank()) {
            return Response(BAD_REQUEST).body("""{"error":"missing id parameter"}""")
        }
        return try {
            Response(OK).body(simulationSession.getCompany(id).toJsonString())
        } catch (e: IllegalArgumentException) {
            if ((e.message ?: "").startsWith("unknown gridConnection")) {
                Response(NOT_FOUND).body("""{"error":${Json.encodeToString(e.message)}}""")
            } else {
                Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
            }
        }
    }
}
