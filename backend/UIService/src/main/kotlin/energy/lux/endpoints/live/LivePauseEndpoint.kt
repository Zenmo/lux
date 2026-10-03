package energy.lux.endpoints.live

import energy.lux.endpoints.SessionSpecificEndpoint
import energy.lux.service.SimulationSession
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Pause the live simulation (`PUT /live/pause?dataset=...`) and answer where it stands.
 *
 * Answers after the tick in progress has finished, so the answered time does not move anymore.
 */
class LivePauseEndpoint : SessionSpecificEndpoint {
    override val route = "/live/pause" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        simulationSession.liveSimulation.pause()
        return Response(OK).body(simulationSession.liveSimulation.state().toJsonString())
    }
}
