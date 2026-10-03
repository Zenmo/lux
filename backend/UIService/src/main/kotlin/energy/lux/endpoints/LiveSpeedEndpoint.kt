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
 * Set the live clock's pace (`PUT /live/speed?dataset=...&secondsPerDay=5`).
 *
 * `secondsPerDay` is wall-clock seconds per simulated day; the default is 5. Re-arms a running
 * schedule, so the new pace applies from the next tick.
 */
class LiveSpeedEndpoint : SessionSpecificEndpoint {
    override val route = "/live/speed" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val secondsPerDay = request.query("secondsPerDay")?.toDoubleOrNull()
            ?: return Response(BAD_REQUEST).body("""{"error":"missing or invalid secondsPerDay"}""")
        val state = try {
            simulationSession.liveSimulation.setSpeed(secondsPerDay)
        } catch (e: IllegalArgumentException) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        return Response(OK).body(state.toJsonString())
    }
}
