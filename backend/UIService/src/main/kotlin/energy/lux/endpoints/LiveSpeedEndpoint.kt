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
 * Set the pace of a dataset's live clock (`PUT /live/speed?dataset=...&secondsPerSimulatedDay=5`).
 *
 * Wall-clock seconds per simulated day; smaller is faster. The default is 5; the new pace
 * applies from the next tick on. Answers with the live state, like every `/live` control route.
 */
class LiveSpeedEndpoint : SessionSpecificEndpoint {
    override val route = "/live/speed" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val raw = request.query("secondsPerSimulatedDay")
            ?: return Response(BAD_REQUEST).body("""{"error":"missing secondsPerSimulatedDay parameter"}""")
        val secondsPerSimulatedDay = raw.toDoubleOrNull()
            ?: return Response(BAD_REQUEST).body(
                """{"error":${Json.encodeToString("secondsPerSimulatedDay must be a number, got '$raw'")}}"""
            )
        return try {
            Response(OK).body(simulationSession.setLiveSimulationSpeed(secondsPerSimulatedDay).toJsonString())
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
