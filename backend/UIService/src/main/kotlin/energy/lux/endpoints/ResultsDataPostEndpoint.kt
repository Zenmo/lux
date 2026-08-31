package energy.lux.endpoints

import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsDataRequest
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * `POST /results-data` with body `{scope, id?, ids?}` — [ResultsDataEndpoint]'s three scopes with the
 * parameters in a body instead of on the query string.
 *
 * WHY IT EXISTS, measured rather than anticipated. A `coop` read names every member connection. On the query
 * string that is fine for a building total — two or three ids — and breaks for an ENERGY HUB: a hub built by
 * picking "Bedrijfspanden" in the filter is 221 connections on the business park, and their ids are BAG
 * address uids (`addressuid.0505010000050506`), so `GET /results-data?…&ids=…` came to about 9 600
 * characters and the server answered 404. Nothing in the frontend showed an error — the results column simply
 * kept the payload it already had, which on screen reads as "the results went back to the whole model".
 *
 * A hub's membership has no upper bound, so it belongs in a body. [CoopPostEndpoint] is the same decision for
 * the same reason, and the two now sit next to each other.
 *
 * The GET form is deliberately kept: it is readable in a log or a browser bar and correct for `model`, `gc`
 * and a small coop. Both call [scopeRequest], so the two forms cannot answer the same question differently.
 */
class ResultsDataPostEndpoint : SessionSpecificEndpoint {
    override val route = "/results-data" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val scopeRequest = try {
            val text = request.bodyString()
            if (text.isBlank()) throw IllegalArgumentException("POST /results-data needs a JSON body")
            val parsed = Json.decodeFromString(ResultsDataRequest.serializer(), text)
            scopeRequest(parsed.scope, parsed.id, parsed.ids.ifEmpty { null })
        } catch (e: IllegalArgumentException) {
            return Response(BAD_REQUEST).body(e.message ?: "bad scope")
        } catch (e: Exception) {
            // A malformed body is the caller's mistake, not a server fault — same 400, with the reason.
            return Response(BAD_REQUEST).body(e.message ?: "bad request body")
        }
        val body = try {
            simulationSession.getResultsData(scopeRequest)
        } catch (e: IllegalArgumentException) {
            // The session throws this for an unknown connection id and for a coop that cannot be built.
            return Response(NOT_FOUND).body(e.message ?: "unknown scope")
        }
        return Response(OK).body(resultsJson.encodeToString(ResultsData.serializer(), body))
    }
}
