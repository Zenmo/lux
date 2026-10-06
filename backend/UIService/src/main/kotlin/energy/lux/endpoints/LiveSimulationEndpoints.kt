package energy.lux.endpoints

import energy.lux.dto.LiveStateDto
import energy.lux.dto.SpeedRequest
import energy.lux.dto.dtoJson
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.PathMethod
import org.http4k.routing.bind

/**
 * Start or resume the live simulation (`PUT /live/start?dataset=...`).
 */
class LiveStartEndpoint : SessionSpecificEndpoint {
    override val route: PathMethod = "/live/start" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        simulationSession.liveSimulation.start()
        val json = dtoJson.encodeToString(LiveStateDto.serializer(), simulationSession.liveSimulation.getState())
        return Response(OK).body(json)
    }
}

/**
 * Pause the live simulation (`PUT /live/pause?dataset=...`).
 */
class LivePauseEndpoint : SessionSpecificEndpoint {
    override val route: PathMethod = "/live/pause" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        simulationSession.liveSimulation.pause()
        val json = dtoJson.encodeToString(LiveStateDto.serializer(), simulationSession.liveSimulation.getState())
        return Response(OK).body(json)
    }
}

/**
 * Update the speed of the live simulation in seconds per simulated day (`PUT /live/speed?dataset=...`).
 *
 * Accepts either `?secondsPerDay=5.0` query parameter or a JSON body `{"secondsPerDay": 5.0}`.
 */
class LiveSpeedEndpoint : SessionSpecificEndpoint {
    override val route: PathMethod = "/live/speed" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val querySpeed = request.query("secondsPerDay")?.toDoubleOrNull()
        val speed = if (querySpeed != null) {
            querySpeed
        } else {
            val bodyText = request.bodyString()
            if (bodyText.isNotBlank()) {
                try {
                    dtoJson.decodeFromString(SpeedRequest.serializer(), bodyText).secondsPerDay
                } catch (e: Exception) {
                    return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
                }
            } else {
                return Response(BAD_REQUEST).body("""{"error":"missing secondsPerDay in query or body"}""")
            }
        }

        return try {
            simulationSession.liveSimulation.setSpeed(speed)
            val json = dtoJson.encodeToString(LiveStateDto.serializer(), simulationSession.liveSimulation.getState())
            Response(OK).body(json)
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}

/**
 * Reset the simulation state to January 1st (time step 0) (`PUT /live/restart?dataset=...`).
 */
class LiveRestartEndpoint : SessionSpecificEndpoint {
    override val route: PathMethod = "/live/restart" bind PUT

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        simulationSession.liveSimulation.restart()
        val json = dtoJson.encodeToString(LiveStateDto.serializer(), simulationSession.liveSimulation.getState())
        return Response(OK).body(json)
    }
}

/**
 * Return the current live simulation state (`GET /live/state?dataset=...`).
 */
class LiveStateEndpoint : SessionSpecificEndpoint {
    override val route: PathMethod = "/live/state" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val json = dtoJson.encodeToString(LiveStateDto.serializer(), simulationSession.liveSimulation.getState())
        return Response(OK).body(json)
    }
}
