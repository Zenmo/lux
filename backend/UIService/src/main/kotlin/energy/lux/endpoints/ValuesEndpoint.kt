package energy.lux.endpoints

import energy.lux.dto.ValuesRequest
import energy.lux.dto.dtoJson
import energy.lux.service.SimulationSession
import energy.lux.service.ValuesResult
import kotlinx.serialization.json.Json
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.CONFLICT
import org.http4k.core.Status.Companion.INTERNAL_SERVER_ERROR
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Applies a batch of slider values and/or a scenario selection (`POST /values?dataset=...`).
 *
 * The whole batch is applied before the single recompute, so a request carrying twenty changes runs
 * the year once. `?recompute=false` skips that run and answers the engine's own standings instead —
 * a released slider uses that cheap route to see the real fleet without paying for a year.
 *
 * `?hub=true` aims the same slider ids at the energy hub's members instead of the whole model, and answers
 * the hub's standings. A value for a slider the hub is not served cannot move anything: the catalogue skips
 * it. Asking for a hub there is none is a 409, as on `GET /catalog?hub=true`.
 */
class ValuesEndpoint : SessionSpecificEndpoint {
    override val route = "/values" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = try {
            val text = request.bodyString()
            if (text.isBlank()) ValuesRequest()
            else dtoJson.decodeFromString(ValuesRequest.serializer(), text)
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        val recompute = request.query("recompute") != "false"
        val energyHub = request.query("hub") == "true"
        return try {
            val json = when (val result = simulationSession.updateValues(body, recompute, energyHub)) {
                is ValuesResult.Applied -> result.response.toJsonString()
                is ValuesResult.Recomputed -> result.results.toJsonString()
            }
            Response(OK).body(json)
        } catch (e: IllegalStateException) {
            Response(CONFLICT).body("""{"error":${Json.encodeToString(e.message)}}""")
        } catch (e: Exception) {
            Response(INTERNAL_SERVER_ERROR).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
