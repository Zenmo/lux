package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/** Serves geographic topology for the map layer (`GET /geo`). */
class GeoEndpoint : SessionSpecificEndpoint {
    override val route = "/geo" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return Response(OK).body(simulationSession.getGeo().toJsonString())
    }
}
