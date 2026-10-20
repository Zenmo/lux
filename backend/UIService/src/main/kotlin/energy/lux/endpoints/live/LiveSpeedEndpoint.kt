package energy.lux.endpoints.live

import energy.lux.dto.LiveSpeedRequest
import energy.lux.dto.dtoJson
import energy.lux.endpoints.SessionSpecificEndpoint
import energy.lux.service.LiveSimulationSpeed
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Set how fast the live simulation runs (`PUT /live/speed?dataset=...`, body [LiveSpeedRequest]) and answer
 * where it stands. The new speed applies from the next tick.
 */
class LiveSpeedEndpoint : SessionSpecificEndpoint {
    override val route = "/live/speed" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return try {
            val body = dtoJson.decodeFromString(LiveSpeedRequest.serializer(), request.bodyString())
            simulationSession.liveSimulation.speed = LiveSimulationSpeed(body.simulationTimePerSecond)
            Response(OK).body(simulationSession.liveSimulation.state().toJsonString())
        } catch (e: IllegalArgumentException) {
            // kotlinx' SerializationException is an IllegalArgumentException too
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
