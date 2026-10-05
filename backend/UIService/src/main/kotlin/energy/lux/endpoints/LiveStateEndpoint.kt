package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * The live clock's state of a dataset (`GET /live/state?dataset=...`): running or paused, the
 * pace, the current simulated time and step, how often the clock was reset, and the error that
 * parked it, if any. What the interface polls to draw the live controls; the same body every
 * `PUT /live/...` control route answers with.
 *
 * A dataset whose model is not loaded for live simulation answers `running: false` with null
 * time fields — an ordinary state, not a 404.
 */
class LiveStateEndpoint : SessionSpecificEndpoint {
    override val route = "/live/state" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        Response(OK).body(simulationSession.getLiveSimulationState().toJsonString())
}
