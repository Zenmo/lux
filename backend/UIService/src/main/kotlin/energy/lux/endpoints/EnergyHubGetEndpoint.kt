package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * The energy hub this session holds, with the slider catalogue its tabs serve
 * (`GET /energy-hub?dataset=...`).
 *
 * Answers `configured: false` and nothing else when there is no hub — a session without one is an ordinary
 * state, not a 404.
 */
class EnergyHubGetEndpoint : SessionSpecificEndpoint {
    override val route = "/energy-hub" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return Response(OK).body(simulationSession.getEnergyHub().toJsonString())
    }
}
