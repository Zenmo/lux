package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Serves the list of scenarios and the input controls.
 */
class CatalogEndpoint : SessionSpecificEndpoint {
    override val route = "/catalog" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return Response(OK).body(simulationSession.getCatalog().toJsonString())
    }
}
