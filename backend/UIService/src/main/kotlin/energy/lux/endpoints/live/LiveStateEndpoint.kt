package energy.lux.endpoints.live

import energy.lux.endpoints.SessionSpecificEndpoint
import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Where the live simulation stands (`GET /live/state?dataset=...`).
 */
class LiveStateEndpoint : SessionSpecificEndpoint {
    override val route = "/live/state" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return Response(OK).body(simulationSession.liveSimulation.state().toJsonString())
    }
}
