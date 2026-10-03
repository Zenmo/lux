package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * The live clock's current state (`GET /live/state?dataset=...`): running or paused, the pace in
 * wall-clock seconds per simulated day, the simulation time it stands at, and the model's time step.
 *
 * Poll it between frames: `GET /live/data` streams the data, this answers "where is the model now".
 */
class LiveStateEndpoint : SessionSpecificEndpoint {
    override val route = "/live/state" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        Response(OK).body(simulationSession.liveSimulation.state().toJsonString())
}
