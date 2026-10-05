package energy.lux.server

import energy.lux.engine.EnergyModel
import energy.lux.service.liveTickingModel
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The `/live` control routes (plan 04, slice 1): wiring, validation and the state body every
 * route answers with. The clock itself has its own test
 * (`energy.lux.service.LiveSimulationTest`); what is pinned here is what travels.
 */
class LiveEndpointsTest {

    @Test
    fun stateAnswersTheHonestBodyOnAnUnloadedSession() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/live/state?dataset=businesspark"))

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"running\":false"), body)
        assertTrue(body.contains("\"timestamp\":null"), body)
        assertTrue(body.contains("\"timeStep\":null"), body)
        assertTrue(body.contains("\"secondsPerSimulatedDay\":5.0"), body)
    }

    @Test
    fun startAndRestartRefuseAnUnloadedSession() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val start = handler(Request(PUT, "/live/start?dataset=businesspark"))
        assertEquals(BAD_REQUEST, start.status)
        assertTrue(start.bodyString().contains("not loaded"), start.bodyString())

        val restart = handler(Request(PUT, "/live/restart?dataset=businesspark"))
        assertEquals(BAD_REQUEST, restart.status)
    }

    @Test
    fun pauseIsQuietOnAnUnloadedSession() {
        val handler = createHandler(testSessionService(EnergyModel()))

        // Pausing is a state, not an error — the interface can send it unconditionally.
        val response = handler(Request(PUT, "/live/pause?dataset=businesspark"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("\"running\":false"), response.bodyString())
    }

    @Test
    fun speedValidatesItsParameter() {
        val handler = createHandler(testSessionService(EnergyModel()))

        assertEquals(BAD_REQUEST, handler(Request(PUT, "/live/speed?dataset=businesspark")).status)
        assertEquals(
            BAD_REQUEST,
            handler(Request(PUT, "/live/speed?dataset=businesspark&secondsPerSimulatedDay=fast")).status,
        )
        assertEquals(
            BAD_REQUEST,
            handler(Request(PUT, "/live/speed?dataset=businesspark&secondsPerSimulatedDay=-1")).status,
        )
    }

    /**
     * The full control round on a session whose model can tick: an absurdly slow pace first, so
     * no tick can land inside the test and the asserted timestamp stays the run start — the
     * pace is not what is on trial here.
     */
    @Test
    fun theControlRoundAnswersTheLiveState() {
        val handler = createHandler(testSessionService(liveTickingModel()))

        val slowed = handler(
            Request(PUT, "/live/speed?dataset=businesspark&secondsPerSimulatedDay=1000000000000")
        )
        assertEquals(OK, slowed.status)

        val started = handler(Request(PUT, "/live/start?dataset=businesspark"))
        assertEquals(OK, started.status)
        val body = started.bodyString()
        // Jan 1st 00:00 Europe/Amsterdam 2026 as an instant: the engine's hour offsets never
        // reach the wire.
        assertTrue(body.contains("\"running\":true"), body)
        assertTrue(body.contains("\"timestamp\":\"2025-12-31T23:00:00Z\""), body)
        assertTrue(body.contains("\"timeStep\":\"PT15M\""), body)

        val paused = handler(Request(PUT, "/live/pause?dataset=businesspark"))
        assertTrue(paused.bodyString().contains("\"running\":false"), paused.bodyString())
    }

    @Test
    fun everyLiveRouteCarriesTheCorsHeader() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/live/state?dataset=businesspark"))

        assertEquals("*", response.header("access-control-allow-origin"))
    }

    @Test
    fun aLiveRouteWithoutADatasetIsRefused() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/live/state"))

        assertEquals(BAD_REQUEST, response.status)
        assertTrue(response.bodyString().contains("missing dataset"), response.bodyString())
    }
}
