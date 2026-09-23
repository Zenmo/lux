package energy.lux.endpoints

import energy.lux.dto.EnergyHubRequest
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
 * The energy hub's two actions (`POST /energy-hub?dataset=...`).
 *
 * `{action:"configure", ids:[...]}` puts a hub together from the connections a user picked, as an
 * [energy.lux.engine.actors.EnergyCoop]; `{action:"clear"}` takes both down again. Both answer with the
 * hub's membership and the `coopId` that names it on the other routes.
 *
 * Slider values are NOT one of them: the hub serves the same sliders as the main screen, so they are written
 * where all the others are, with `POST /values` carrying that `coopId`. Neither action recomputes the year
 * — one `POST /values` does that for everything at once, the way the released-knob path already works.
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
                "clear" -> simulationSession.clearEnergyHub()
                else -> throw IllegalArgumentException(
                    "unknown action: ${body.action} (use configure|clear)"
                )
            }
            Response(OK).body(state.toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
