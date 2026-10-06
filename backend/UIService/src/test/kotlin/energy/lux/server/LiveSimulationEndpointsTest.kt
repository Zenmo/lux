package energy.lux.server

import energy.lux.dto.LiveStateDto
import energy.lux.dto.dtoJson
import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.dataclasses.J_TimeVariables
import energy.lux.service.testSession
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class LiveSimulationEndpointsTest {

    private lateinit var energyModel: EnergyModel
    private lateinit var handler: org.http4k.core.HttpHandler

    @BeforeEach
    fun setUp() {
        energyModel = EnergyModel()
        energyModel.p_timeParameters = J_TimeParameters(
            0.25,
            2026,
            0.0,
            8760.0,
            27,
            3,
        )
        energyModel.p_timeVariables = J_TimeVariables()

        val session = testSession(energyModel, dataset = "businesspark")
        val sessions = testSessionService(energyModel, dataset = "businesspark", session = session)
        handler = createHandler(sessions)
    }

    @Test
    fun getStateReturnsInitialPausedState() {
        val response = handler(Request(GET, "/live/state?dataset=businesspark"))
        assertEquals(OK, response.status)

        val state = dtoJson.decodeFromString(LiveStateDto.serializer(), response.bodyString())
        assertEquals("PAUSED", state.state)
        assertEquals(5.0, state.secondsPerDay)
        assertEquals(0, state.timeStepsElapsed)
    }

    @Test
    fun startAndPauseEndpointsChangeState() {
        val startResponse = handler(Request(PUT, "/live/start?dataset=businesspark"))
        assertEquals(OK, startResponse.status)
        val startedState = dtoJson.decodeFromString(LiveStateDto.serializer(), startResponse.bodyString())
        assertEquals("RUNNING", startedState.state)

        val pauseResponse = handler(Request(PUT, "/live/pause?dataset=businesspark"))
        assertEquals(OK, pauseResponse.status)
        val pausedState = dtoJson.decodeFromString(LiveStateDto.serializer(), pauseResponse.bodyString())
        assertEquals("PAUSED", pausedState.state)
    }

    @Test
    fun setSpeedViaQueryParamAndJsonBody() {
        val queryResponse = handler(Request(PUT, "/live/speed?dataset=businesspark&secondsPerDay=2.5"))
        assertEquals(OK, queryResponse.status)
        val state1 = dtoJson.decodeFromString(LiveStateDto.serializer(), queryResponse.bodyString())
        assertEquals(2.5, state1.secondsPerDay)

        val bodyResponse = handler(
            Request(PUT, "/live/speed?dataset=businesspark")
                .header("Content-Type", "application/json")
                .body("""{"secondsPerDay":3.5}""")
        )
        assertEquals(OK, bodyResponse.status)
        val state2 = dtoJson.decodeFromString(LiveStateDto.serializer(), bodyResponse.bodyString())
        assertEquals(3.5, state2.secondsPerDay)

        val invalidResponse = handler(Request(PUT, "/live/speed?dataset=businesspark&secondsPerDay=-1.0"))
        assertEquals(BAD_REQUEST, invalidResponse.status)
    }

    @Test
    fun restartResetsSimulationState() {
        energyModel.v_timeStepsElapsed = 50
        val restartResponse = handler(Request(PUT, "/live/restart?dataset=businesspark"))
        assertEquals(OK, restartResponse.status)

        val state = dtoJson.decodeFromString(LiveStateDto.serializer(), restartResponse.bodyString())
        assertEquals(0, state.timeStepsElapsed)
    }

    @Test
    fun missingOrUnknownDatasetReturnsExpectedErrors() {
        val missing = handler(Request(GET, "/live/state"))
        assertEquals(BAD_REQUEST, missing.status)

        val unknown = handler(Request(GET, "/live/state?dataset=non-existent"))
        assertEquals(NOT_FOUND, unknown.status)
    }
}
