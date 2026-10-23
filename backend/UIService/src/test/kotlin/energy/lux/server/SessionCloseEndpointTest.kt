package energy.lux.server

import energy.lux.service.FakeLiveSession
import energy.lux.service.SessionRegistry
import energy.lux.service.testSessionService
import org.http4k.core.Method.DELETE
import org.http4k.core.Request
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NO_CONTENT
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class SessionCloseEndpointTest {

    @Test
    fun closingASessionLetsGoOfIt() {
        val session = FakeLiveSession()
        val sessions = testSessionService(session.em, session = session)
        session.liveSimulation.start()

        val response = createHandler(sessions)(Request(DELETE, "/session?dataset=businesspark"))

        assertEquals(NO_CONTENT, response.status)
        assertFalse(session.liveSimulation.state().running, "the live simulation of the closed session still runs")
        // The registry forgot the session: asking for it again means loading it, and this one has nothing to load.
        assertThrows(Exception::class.java) { sessions.getSession("businesspark") }
    }

    @Test
    fun closingAModelThatIsNotOpenIsFine() {
        val response = createHandler(SessionRegistry())(Request(DELETE, "/session?dataset=woonwijk"))

        assertEquals(NO_CONTENT, response.status)
    }

    @Test
    fun aMissingDatasetIsABadRequest() {
        val response = createHandler(SessionRegistry())(Request(DELETE, "/session"))

        assertEquals(BAD_REQUEST, response.status)
    }
}
