package energy.lux.endpoints

import energy.lux.dto.FilterCoopRequest
import energy.lux.dto.FilterCoopState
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
 * A committed map filter's two actions (`POST /filter-coop?dataset=...`).
 *
 * `{action:"configure", ids:[...]}` makes the current selection STAND — the engine gets an
 * [energy.lux.engine.actors.EnergyCoop] over it and answers with the id that names it;
 * `{action:"clear"}` drops it again.
 *
 * <b>Why a route at all, when the results read could just carry the ids?</b> Because the selection outlives
 * the read. The results column refreshes after every recompute, and rebuilding the same aggregate from the
 * same 200-odd ids each time repeated work the engine had already done — and put the whole membership in a
 * query string. A selection that stands gets a coop that stands, named by one short id.
 *
 * <b>And why not `/energy-hub`?</b> The two scope different things. A hub narrows the SLIDERS and the
 * results; a filter narrows only the results, because it is a way of looking at the model rather than of
 * editing part of it. They can stand at the same time, and the engine holds both: every loop walks
 * `pop_energyCoops` and a connection's `c_parentCoops` is a collection.
 *
 * Neither action recomputes the year: nothing here changes the model's assets, only what is summed.
 */
class FilterCoopPostEndpoint : SessionSpecificEndpoint {
    override val route = "/filter-coop" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = try {
            val text = request.bodyString()
            if (text.isBlank()) FilterCoopRequest() else dtoJson.decodeFromString(FilterCoopRequest.serializer(), text)
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        return try {
            val state = when (body.action) {
                "configure" -> FilterCoopState(
                    coopId = simulationSession.configureFilterCoop(body.ids),
                    memberIds = body.ids.distinct(),
                )
                "clear" -> {
                    simulationSession.clearFilterCoop()
                    FilterCoopState()
                }
                else -> throw IllegalArgumentException("unknown action: ${body.action} (use configure|clear)")
            }
            Response(OK).body(state.toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
