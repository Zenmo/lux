package energy.lux.server

import energy.lux.dto.LiveState
import energy.lux.dto.dtoJson
import energy.lux.service.FakeLiveSession
import energy.lux.service.LiveSimulationSpeed
import energy.lux.service.testSessionService
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import org.http4k.core.Method.GET
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiveEndpointsTest {
    private val session = FakeLiveSession()
    private val handler = createHandler(testSessionService(session.em, session = session))
    private val defaultSpeed = LiveSimulationSpeed.defaultFor(session.liveModel.timeStep).simulationTimePerSecond

    @AfterEach
    fun pause() {
        session.liveSimulation.pause()
    }

    @Test
    fun stateOfANewSession() {
        val state = liveState(handler(Request(GET, "/live/state?dataset=businesspark")))

        assertFalse(state.running)
        assertEquals(session.liveModel.currentTime, state.timeStamp)
        assertEquals(session.liveModel.timeStep, state.timeStep)
        // Nobody set a speed yet, so it is the default for the model's time step.
        assertEquals(defaultSpeed, state.simulationTimePerSecond)
    }

    @Test
    fun startAndPause() {
        assertTrue(liveState(handler(Request(PUT, "/live/start?dataset=businesspark"))).running)
        assertTrue(session.liveSimulation.state().running)

        assertFalse(liveState(handler(Request(PUT, "/live/pause?dataset=businesspark"))).running)
        assertFalse(session.liveSimulation.state().running)
    }

    @Test
    fun speed() {
        val response = handler(
            Request(PUT, "/live/speed?dataset=businesspark").body("""{"simulationTimePerSecond":"PT2H"}""")
        )

        assertEquals(2.hours, liveState(response).simulationTimePerSecond)
        assertEquals(2.hours, session.liveSimulation.speed.simulationTimePerSecond)
    }

    @Test
    fun aNegativeSpeedIsABadRequest() {
        val response = handler(
            Request(PUT, "/live/speed?dataset=businesspark").body("""{"simulationTimePerSecond":"-PT1S"}""")
        )

        assertEquals(BAD_REQUEST, response.status)
        assertTrue(response.bodyString().contains("must not be negative"), response.bodyString())
        assertEquals(defaultSpeed, session.liveSimulation.speed.simulationTimePerSecond)
    }

    @Test
    fun aMalformedSpeedIsABadRequest() {
        val response = handler(Request(PUT, "/live/speed?dataset=businesspark").body("""{"speed":5}"""))

        assertEquals(BAD_REQUEST, response.status)
    }

    @Test
    fun aMissingDatasetIsABadRequest() {
        assertEquals(BAD_REQUEST, handler(Request(PUT, "/live/start")).status)
    }

    private fun liveState(response: Response): LiveState {
        assertEquals(OK, response.status, response.bodyString())
        return dtoJson.decodeFromString(LiveState.serializer(), response.bodyString())
    }
}
