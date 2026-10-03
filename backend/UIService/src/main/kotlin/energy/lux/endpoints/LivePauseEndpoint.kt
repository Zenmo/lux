package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Pause the live clock (`PUT /live/pause?dataset=...`).
 *
 * Idempotent, and returns only once any in-flight tick has finished, so the model stands still when
 * the answer arrives.
 */
class LivePauseEndpoint : SessionSpecificEndpoint {
    override val route = "/live/pause" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        Response(OK).body(simulationSession.liveSimulation.pause().toJsonString())
}
