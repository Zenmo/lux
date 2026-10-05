package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Stop the live clock of a dataset's model (`PUT /live/pause?dataset=...`).
 *
 * The simulated position stays where it is; `PUT /live/start` resumes from it. Quiet when the
 * clock was not running — pausing is a state, not an error. Answers with the live state, like
 * every `/live` control route.
 */
class LivePauseEndpoint : SessionSpecificEndpoint {
    override val route = "/live/pause" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        Response(OK).body(simulationSession.pauseLiveSimulation().toJsonString())
}
