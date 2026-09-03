package energy.lux.endpoints

import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsScope
import energy.lux.service.ResultsScopeRequest
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * `GET /results-data?dataset=…&scope=…` — everything the results column draws, as one typed [ResultsData].
 *
 * Four scopes, one shape, one route:
 * ```
 * /results-data                                  the whole area (the default)
 * /results-data?scope=gc&id=SF1                  one grid connection
 * /results-data?scope=coop&id=<pand>&ids=A,B,C   a building total over several connections
 * /results-data?scope=node&id=SF-TR1             one transformer/station
 * ```
 * They are one route rather than four because they are one screen: the results column redraws itself around
 * whichever scope was last picked, and the charts, the key figures and the selector are identical in all
 * four. What differs is which rapid-run object the engine reads and which blocks that scope can produce —
 * and the payload says both, in its `scope` block. A grid node has no rapid-run object at all, which is why
 * it is the scope with the shortest answer and the longest `notApplicable`.
 *
 * One endpoint per chart would also have been wrong for the same reason as before: the column re-reads after
 * every recompute, and its selector has to know which blocks carry data before the user picks anything.
 *
 * No recompute happens at any scope. The model behind this server and behind the legacy catalog server is the
 * same object in the same process, so a `POST /values` there is already visible to the next read here.
 */
class ResultsDataEndpoint : SessionSpecificEndpoint {
    override val route = "/results-data" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val scopeRequest = try {
            parseScope(request)
        } catch (e: IllegalArgumentException) {
            return Response(BAD_REQUEST).body(e.message ?: "bad scope")
        }
        val body = try {
            simulationSession.getResultsData(scopeRequest)
        } catch (e: IllegalArgumentException) {
            // The session throws this for an unknown connection or node id, and for a coop that cannot be
            // built.
            return Response(NOT_FOUND).body(e.message ?: "unknown scope")
        }
        return Response(OK).body(resultsJson.encodeToString(ResultsData.serializer(), body))
    }

    /** Reads `scope`, `id` and `ids` into the sealed request the session takes. Absent `scope` = the area. */
    private fun parseScope(request: Request): ResultsScopeRequest =
        when (val kind = request.query("scope") ?: ResultsScope.MODEL) {
            ResultsScope.MODEL -> ResultsScopeRequest.Model
            ResultsScope.GC -> ResultsScopeRequest.Connection(
                request.query("id") ?: throw IllegalArgumentException("scope=gc needs 'id'"),
            )
            ResultsScope.COOP -> {
                val ids = request.query("ids")
                    ?.split(',')
                    ?.map(String::trim)
                    ?.filter(String::isNotEmpty)
                    ?: throw IllegalArgumentException("scope=coop needs 'ids'")
                if (ids.size < 2) throw IllegalArgumentException("scope=coop needs at least 2 ids, got ${ids.size}")
                ResultsScopeRequest.Coop(request.query("id"), ids)
            }
            ResultsScope.NODE -> ResultsScopeRequest.Node(
                request.query("id") ?: throw IllegalArgumentException("scope=node needs 'id'"),
            )
            else -> throw IllegalArgumentException("unknown scope: $kind")
        }
}

/**
 * Mirrors the client's reader (`LuxClient.json`). `encodeDefaults` keeps every key on the wire even when it
 * holds its default, so a reader that is not this client still sees the whole shape;
 * `allowSpecialFloatingPointValues` keeps a stray NaN inside a raw engine series from turning a chart read
 * into a 500.
 */
internal val resultsJson = Json {
    encodeDefaults = true
    allowSpecialFloatingPointValues = true
}
