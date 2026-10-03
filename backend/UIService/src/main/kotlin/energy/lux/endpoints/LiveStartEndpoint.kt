package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Start the live clock (`PUT /live/start?dataset=...`).
 *
 * Idempotent: a running simulation keeps its schedule. A freshly loaded session is paused until this
 * is called.
 */
class LiveStartEndpoint : SessionSpecificEndpoint {
    override val route = "/live/start" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        Response(OK).body(simulationSession.liveSimulation.start().toJsonString())
}
