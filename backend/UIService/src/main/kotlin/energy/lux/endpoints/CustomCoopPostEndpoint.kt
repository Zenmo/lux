package energy.lux.endpoints

import energy.lux.dto.CustomCoopRequest
import energy.lux.dto.CustomCoopState
import energy.lux.dto.dtoJson
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * The two actions of a selection that stands as a coop: a committed map filter, or a selected building
 * (`POST /custom-coop?dataset=...`).
 *
 * `{action:"configure", ids:[...]}` makes the current selection STAND: the engine gets an
 * [energy.lux.engine.actors.EnergyCoop] over it and answers with the id that names it.
 * `{action:"remove"}` drops it again.
 *
 * A route of its own, rather than ids on the results read, because the selection outlives the read: the
 * results column refreshes after every recompute, and rebuilding the same aggregate from the same 200-odd
 * ids each time both repeated the engine's work and put the whole membership in a query string.
 *
 * Neither action recomputes the year: nothing here changes assets, only what is summed.
 */
class CustomCoopPostEndpoint : SessionSpecificEndpoint {
    override val route = "/custom-coop" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = try {
            val text = request.bodyString()
            if (text.isBlank()) CustomCoopRequest() else dtoJson.decodeFromString(CustomCoopRequest.serializer(), text)
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        return try {
            val state = when (body.action) {
                "configure" -> CustomCoopState(coopId = simulationSession.configureCustomCoop(body.ids))
                "remove" -> {
                    simulationSession.removeCustomCoop()
                    CustomCoopState()
                }
                else -> throw IllegalArgumentException("unknown action: ${body.action} (use configure|remove)")
            }
            Response(OK).body(state.toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
