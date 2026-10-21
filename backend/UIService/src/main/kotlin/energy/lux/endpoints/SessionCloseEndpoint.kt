package energy.lux.endpoints

import energy.lux.service.SessionRegistry
import org.http4k.core.Method.DELETE
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NO_CONTENT
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.bind

/**
 * Close the session of a dataset (`DELETE /session?dataset=...`), so the server lets go of its model and the
 * memory it holds.
 *
 * The interface calls this for the model it leaves when it switches to another one. Not a session-specific
 * endpoint: those open the model first, and a model that is not open has nothing to close.
 */
class SessionCloseEndpoint(
    private val sessions: SessionRegistry,
) {
    val route: RoutingHttpHandler = "/session" bind DELETE to ::handle

    fun handle(request: Request): Response {
        val dataset = request.query("dataset")
        if (dataset.isNullOrBlank()) {
            return Response(BAD_REQUEST).body("""{"error":"missing dataset parameter"}""")
        }
        sessions.closeSession(dataset)
        return Response(NO_CONTENT)
    }
}
