package energy.lux.endpoints

import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Start the live clock of a dataset's model (`PUT /live/start?dataset=...`).
 *
 * Ticking resumes from the current simulated position; a clock already running is left alone.
 * Answers with the live state, like every `/live` control route.
 *
 * A dataset whose model is not loaded for live simulation (no time parameters) is refused
 * rather than started into an error loop.
 */
class LiveStartEndpoint : SessionSpecificEndpoint {
    override val route = "/live/start" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        try {
            Response(OK).body(simulationSession.startLiveSimulation().toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
}
