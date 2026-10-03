package energy.lux.endpoints.live

import energy.lux.endpoints.SessionSpecificEndpoint
import energy.lux.service.SimulationSession
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Start the live simulation (`PUT /live/start?dataset=...`) and answer where it stands.
 *
 * Starting a running simulation changes nothing.
 */
class LiveStartEndpoint : SessionSpecificEndpoint {
    override val route = "/live/start" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        simulationSession.liveSimulation.start()
        return Response(OK).body(simulationSession.liveSimulation.state().toJsonString())
    }
}
