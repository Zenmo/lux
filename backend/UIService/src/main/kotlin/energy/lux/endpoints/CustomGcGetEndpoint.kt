package energy.lux.endpoints

import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

class CustomGcGetEndpoint : SessionSpecificEndpoint {
    override val route = "/custom-gc" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val id = request.query("id")?.takeIf { it.isNotBlank() }
        return try {
            Response(OK).body(simulationSession.getCustomGcs(id).toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(NOT_FOUND).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
