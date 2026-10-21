package energy.lux.server

import energy.lux.dto.Direction
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveDataScope
import energy.lux.service.FakeLiveSession
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Method.QUERY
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
    fun missingDatasetIsABadRequest() {
        val client = poly.testSseClient(request(""))

        assertEquals(BAD_REQUEST, client.status)
    }

    @Test
    fun malformedBodyIsABadRequest() {
        val client = poly.testSseClient(request("dataset=businesspark").body("not json"))

        assertEquals(BAD_REQUEST, client.status)
    }

    @Test
    fun missingSeriesIsABadRequest() {
        // Raw JSON: the DTO constructor itself refuses a series-less request, but the wire can
        // still carry one and the endpoint must answer 400.
        val client = poly.testSseClient(request("dataset=businesspark").body("""{"scope":{"kind":"model"}}"""))

        assertEquals(BAD_REQUEST, client.status)
    }

    @Test
    fun aScopeThatIsNotStreamedYetIsNotFound() {
        val request = LiveDataRequest(LiveDataScope.GridConnectionScope("GC-1"), carrierSeries = LiveDataRequest.CarrierSeries(directions = setOf(Direction.DELIVERY)))
        val client = poly.testSseClient(request("dataset=businesspark").body(request.toJsonString()))

        assertEquals(NOT_FOUND, client.status)
    }

    private fun request(query: String): Request =
        Request(QUERY, "/live/data?$query").header("Accept", "text/event-stream")
}
