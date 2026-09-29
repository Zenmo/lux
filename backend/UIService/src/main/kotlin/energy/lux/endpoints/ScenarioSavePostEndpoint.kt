package energy.lux.endpoints

import energy.lux.dto.SaveScenarioRequest
import energy.lux.dto.dtoJson
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.CONFLICT
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

class ScenarioSavePostEndpoint : SessionSpecificEndpoint {
    override val route = "/save-scenario" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = try {
            val text = request.bodyString()
            if (text.isBlank()) SaveScenarioRequest()
            else dtoJson.decodeFromString(SaveScenarioRequest.serializer(), text)
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        return try {
            Response(OK).body(simulationSession.saveScenario(body).toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        } catch (e: IllegalStateException) {
            Response(CONFLICT).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
