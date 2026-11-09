package energy.lux.endpoints

import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Body
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind
import java.nio.ByteBuffer

private const val XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

class ScenarioExportPostEndpoint : SessionSpecificEndpoint {
    override val route = "/scenario-export" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        try {
            val exportFile = simulationSession.createScenarioExport(request.query("name").orEmpty(), parseResultsScope(request))
            Response(OK).header("Content-Type", XLSX_CONTENT_TYPE).body(Body(ByteBuffer.wrap(exportFile)))
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
}

class ScenarioExportClearPostEndpoint : SessionSpecificEndpoint {
    override val route = "/scenario-export/clear" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        simulationSession.clearScenarioExport()
        return Response(OK)
    }
}
