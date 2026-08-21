package energy.lux.endpoints

import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/** Aggregates several grid connections into a temporary energy coop (`GET /coop?ids=a,b`). */
class CoopGetEndpoint : SessionSpecificEndpoint {
    override val route = "/coop" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val idsParam = request.query("ids").orEmpty()
        val ids = idsParam.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return try {
            Response(OK).body(simulationSession.getCoop(ids).toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
