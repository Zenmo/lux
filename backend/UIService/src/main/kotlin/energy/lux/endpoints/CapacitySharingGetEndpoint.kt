package energy.lux.endpoints

import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/** The hub configurator's control metadata and contract state (`GET /capacity-sharing?dataset=...`). */
class CapacitySharingGetEndpoint : SessionSpecificEndpoint {
    override val route = "/capacity-sharing" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return try {
            Response(OK).body(simulationSession.getCapacitySharing().toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
