package energy.lux.endpoints

import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.CONFLICT
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Serves the list of scenarios and the input controls.
 *
 * `?hub=true` serves the same document for the energy hub this session holds: the same sliders over the
 * hub's members, with the pages the hub has no connection for absent. A hub is asked for explicitly rather
 * than inferred from "one exists", so this endpoint keeps meaning one thing and both scopes stay readable
 * at any time. Asking for a hub there is none is a 409 — the caller's state and the server's have drifted
 * apart, which is a conflict rather than a malformed request.
 */
class CatalogEndpoint : SessionSpecificEndpoint {
    override val route = "/catalog" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val energyHub = request.query("hub") == "true"
        return try {
            Response(OK).body(simulationSession.getCatalog(energyHub).toJsonString())
        } catch (e: IllegalStateException) {
            Response(CONFLICT).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
