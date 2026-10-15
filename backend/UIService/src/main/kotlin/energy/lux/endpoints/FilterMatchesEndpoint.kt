package energy.lux.endpoints

import energy.lux.dto.ValueFilter
import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * The connections that pass a filter on a year figure
 * (`GET /filter-matches?dataset=...&filter=PEAK_ABOVE&threshold=250`).
 */
class FilterMatchesEndpoint : SessionSpecificEndpoint {
    override val route = "/filter-matches" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val filter = ValueFilter.entries.firstOrNull { it.name == request.query("filter") }
            ?: return Response(BAD_REQUEST).body("""{"error":"unknown filter parameter"}""")
        val threshold = request.query("threshold")?.toDoubleOrNull() ?: 0.0
        return Response(OK).body(simulationSession.getFilterMatches(filter, threshold).toJsonString())
    }
}
