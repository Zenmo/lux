package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Restart the live simulation from Jan 1 (`PUT /live/restart?dataset=...`).
 *
 * A full fresh-year reset: the clock goes back to Jan 1 00:00, live datasets are cleared and every
 * asset returns to the state a rapid run starts from. The running/paused state does not change, and
 * the last rapid-run results are left alone.
 */
class LiveRestartEndpoint : SessionSpecificEndpoint {
    override val route = "/live/restart" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        Response(OK).body(simulationSession.liveSimulation.restart().toJsonString())
}
