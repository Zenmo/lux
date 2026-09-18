package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * WHICH connections the energy hub this session holds is made of (`GET /energy-hub?dataset=...`).
 *
 * Membership only. The sliders the hub's tabs serve are `GET /catalog?hub=true` — the SAME sliders the main
 * screen has, over these connections instead of the whole model — so there is no second catalogue here to
 * drift from the first.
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
