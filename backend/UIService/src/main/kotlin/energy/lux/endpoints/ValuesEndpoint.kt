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
import org.http4k.core.Status.Companion.INTERNAL_SERVER_ERROR
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Applies a batch of slider values and/or a scenario selection (`POST /values?dataset=...`).
 *
 * The whole batch is applied before the single recompute, so a request carrying twenty changes runs
 * the year once. `?recompute=false` skips that run and answers the engine's own standings instead —
 * every control uses that cheap route when its value is final (a released slider, a ticked checkbox, a
 * picked option) to see the real fleet without paying for a rapid run, and so does a scenario pick, to
 * show the scenario's presets.
 *
 * A `coopId` in the body aims the same slider ids at that coop's members instead of the whole model, and
 * answers its standings — what an energy hub's screen sends. What a value can reach is bounded by the
 * connections the coop holds. A coop id this session does not hold is a 404.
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
        return try {
            val json = when (val result = simulationSession.updateValues(body, recompute, body.coopId)) {
                is ValuesResult.Applied -> result.response.toJsonString()
                is ValuesResult.Recomputed -> result.results.toJsonString()
            }
            Response(OK).body(json)
        } catch (e: IllegalArgumentException) {
            Response(NOT_FOUND).body("""{"error":${Json.encodeToString(e.message)}}""")
        } catch (e: Exception) {
            Response(INTERNAL_SERVER_ERROR).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
