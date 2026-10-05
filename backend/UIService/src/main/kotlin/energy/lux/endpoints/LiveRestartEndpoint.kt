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
 * Reset the live simulation of a dataset to the run start — Jan 1st 00:00 — and start ticking
 * (`PUT /live/restart?dataset=...`): "play from the start".
 *
 * The live clock, the time variables and every scope's live window reset; the year's rapid-run
 * results the results column draws stay as they are, and asset states (batteries and the like)
 * carry across the reset — the same reset the engine's own year-end loop performs. Answers with
 * the live state, like every `/live` control route.
 */
class LiveRestartEndpoint : SessionSpecificEndpoint {
    override val route = "/live/restart" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        try {
            Response(OK).body(simulationSession.restartLiveSimulation().toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
}
