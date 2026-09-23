package energy.lux.endpoints

import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Serves the list of scenarios and the input controls.
 *
 * `?coop=<id>` serves the same document read over one coop's members instead of the whole model — what an
 * energy hub's screen asks for, with the id it got back from `POST /energy-hub`. Naming the scope rather
 * than inferring it from "a hub exists" keeps this endpoint meaning one thing and both readable at any
 * time. A coop id this session does not hold is a 404: the caller's state and the server's have drifted.
 */
class CatalogEndpoint : SessionSpecificEndpoint {
    override val route = "/catalog" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return try {
            Response(OK).body(simulationSession.getCatalog(request.query("coop")).toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(NOT_FOUND).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
