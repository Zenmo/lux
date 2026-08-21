package energy.lux.endpoints

import energy.lux.dto.CoopRequest
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/** Aggregates several grid connections into a temporary energy coop (`POST /coop` body `{ids:[...]}`). */
class CoopPostEndpoint : SessionSpecificEndpoint {
    override val route = "/coop" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val ids = try {
            val text = request.bodyString()
            if (text.isBlank()) emptyList()
            else Json.decodeFromString(CoopRequest.serializer(), text).ids
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        return try {
            Response(OK).body(simulationSession.getCoop(ids).toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
