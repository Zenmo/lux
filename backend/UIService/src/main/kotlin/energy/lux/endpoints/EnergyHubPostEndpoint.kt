package energy.lux.endpoints

import energy.lux.dto.EnergyHubRequest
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

/**
 * The energy hub's three actions (`POST /energy-hub?dataset=...`).
 *
 * `{action:"configure", ids:[...]}` puts a hub together from the connections a user picked and returns the
 * catalogue its tabs serve. `{action:"values", values:{...}}` applies slider values TO THAT HUB — the same
 * slider ids `POST /values` takes for the whole model, which is precisely why this is its own route and not a
 * `?scope=` on that one: a value aimed at three buildings must not be able to reach two hundred by accident.
 * `{action:"clear"}` takes the hub down.
 *
 * Neither of the first two recomputes the year. One `POST /values` does that for everything at once, the way
 * the released-knob path already works on the main screen.
 */
class EnergyHubPostEndpoint : SessionSpecificEndpoint {
    override val route = "/energy-hub" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = try {
            val text = request.bodyString()
            if (text.isBlank()) EnergyHubRequest()
            else dtoJson.decodeFromString(EnergyHubRequest.serializer(), text)
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        return try {
            val state = when (body.action) {
                "configure" -> simulationSession.configureEnergyHub(body.ids)
                "values" -> simulationSession.applyEnergyHubValues(body.values)
                "clear" -> simulationSession.clearEnergyHub()
                else -> throw IllegalArgumentException(
                    "unknown action: ${body.action} (use configure|values|clear)"
                )
            }
            Response(OK).body(state.toJsonString())
        } catch (e: IllegalStateException) {
            // "values" without a hub: the caller's state and the server's have drifted apart, which is a
            // conflict rather than a malformed request — re-configure and try again.
            Response(CONFLICT).body("""{"error":${Json.encodeToString(e.message)}}""")
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
