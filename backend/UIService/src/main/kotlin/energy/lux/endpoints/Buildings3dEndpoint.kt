package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Serves LoD2.2 building shells for the 3D map view (`GET /buildings-3d`).
 *
 * Separate from [GeoEndpoint] on purpose: the payload is large and only the 3D view needs it. See
 * [energy.lux.dto.Buildings3dResponse].
 */
class Buildings3dEndpoint : SessionSpecificEndpoint {
    override val route = "/buildings-3d" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return Response(OK).body(simulationSession.getBuildings3d().toJsonString())
    }
}
