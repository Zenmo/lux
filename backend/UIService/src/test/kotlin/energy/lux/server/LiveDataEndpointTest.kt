package energy.lux.server

import energy.lux.service.FakeLiveSession
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.testing.testSseClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LiveDataEndpointTest {
    private val sessions = testSessionService(FakeLiveSession().em, session = FakeLiveSession())
    private val poly = createPolyHandler(sessions)

    @Test
    fun httpRoutesWorkOnThePolyHandler() {
        val response = poly.http!!(Request(GET, "/datasets"))

        assertEquals(OK, response.status)
    }

    @Test
    fun missingScopeIsABadRequest() {
        assertEquals(BAD_REQUEST, stream("").status)
    }

    @Test
    fun emptyScopeIsABadRequest() {
        assertEquals(BAD_REQUEST, stream("scope=").status)
    }

    @Test
    fun unknownScopeIsABadRequest() {
        assertEquals(BAD_REQUEST, stream("scope=PLANET&direction=DELIVERY").status)
    }

    @Test
    fun missingSeriesIsABadRequest() {
        assertEquals(BAD_REQUEST, stream("scope=ENERGY_MODEL").status)
    }

    @Test
    fun unknownDirectionIsABadRequest() {
        assertEquals(BAD_REQUEST, stream("scope=ENERGY_MODEL&direction=UP").status)
    }

    @Test
    fun missingIdIsABadRequest() {
        assertEquals(BAD_REQUEST, stream("scope=GRID_CONNECTION&direction=DELIVERY").status)
    }

    @Test
    fun aScopeThatIsNotStreamedYetIsNotFound() {
        assertEquals(NOT_FOUND, stream("scope=GRID_CONNECTION&id=GC-1&direction=DELIVERY").status)
    }

    @Test
    fun missingDatasetIsABadRequest() {
        val client = poly.testSseClient(Request(GET, "/live/data?scope=ENERGY_MODEL&direction=DELIVERY"))

        assertEquals(BAD_REQUEST, client.status)
    }

    private fun stream(query: String) =
        poly.testSseClient(Request(GET, "/live/data?dataset=businesspark&$query"))
}
